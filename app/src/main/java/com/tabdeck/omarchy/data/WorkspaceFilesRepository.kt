package com.tabdeck.omarchy.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.tabdeck.omarchy.domain.FilesRepository
import com.tabdeck.omarchy.model.FileBrowserState
import com.tabdeck.omarchy.model.FileEntry
import com.tabdeck.omarchy.model.FilePreview
import com.tabdeck.omarchy.model.PreviewKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * File manager over the app-private workspace. All paths from the UI are
 * display paths ("/notes.txt"); they are resolved inside the workspace root and
 * can never escape it. SAF URIs are copied in or out (import/export) because
 * SAF folders are not normal file paths.
 */
class WorkspaceFilesRepository(
    context: Context,
    val root: File,
) : FilesRepository {

    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver

    private val _state = MutableStateFlow(FileBrowserState(currentPath = "/"))
    override val state: StateFlow<FileBrowserState> = _state.asStateFlow()

    init {
        root.mkdirs()
        reload()
    }

    private fun resolve(displayPath: String): File? {
        val rel = displayPath.trim().trimStart('/')
        val candidate = if (rel.isEmpty()) root else File(root, rel)
        return try {
            val rootPath = root.canonicalPath
            val canon = candidate.canonicalPath
            if (canon == rootPath || canon.startsWith(rootPath + File.separator)) candidate else null
        } catch (_: Exception) {
            null
        }
    }

    private fun toDisplay(file: File): String {
        val rootPath = root.canonicalPath
        val path = try {
            file.canonicalPath
        } catch (_: Exception) {
            file.absolutePath
        }
        if (path == rootPath) return "/"
        return "/" + path.removePrefix(rootPath).trimStart(File.separatorChar)
    }

    private fun reload(clearPreviewFor: String? = null) {
        val current = _state.value
        val dir = resolve(current.currentPath) ?: root
        val entries = try {
            (dir.listFiles() ?: emptyArray())
                .map {
                    FileEntry(
                        name = it.name,
                        path = toDisplay(it),
                        isDirectory = it.isDirectory,
                        sizeBytes = if (it.isDirectory) 0L else it.length(),
                        lastModifiedMillis = it.lastModified(),
                    )
                }
                .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
        } catch (_: Exception) {
            emptyList()
        }
        val query = current.query.trim()
        val filtered = if (query.isEmpty()) entries else entries.filter {
            it.name.contains(query, ignoreCase = true)
        }
        val preview = current.preview?.takeIf { p ->
            clearPreviewFor == null || p.path != clearPreviewFor
        }
        val selected = current.selectedPath?.takeIf { sel ->
            preview != null && preview.path == sel
        }
        _state.update {
            it.copy(entries = filtered, preview = preview, selectedPath = selected)
        }
    }

    private fun fail(message: String) {
        _state.update { it.copy(error = message) }
    }

    override suspend fun open(path: String) = withContext(Dispatchers.IO) {
        val dir = resolve(path)
        if (dir == null || !dir.isDirectory) {
            fail("Not a folder: $path")
            return@withContext
        }
        _state.update {
            it.copy(
                currentPath = toDisplay(dir),
                selectedPath = null,
                preview = null,
                query = "",
                error = null,
            )
        }
        reload()
    }

    override suspend fun up() = withContext(Dispatchers.IO) {
        val current = resolve(_state.value.currentPath) ?: root
        val parent = current.parentFile
        val target = if (parent == null || !isInsideRoot(parent)) root else parent
        open(toDisplay(target))
    }

    private fun isInsideRoot(file: File): Boolean = try {
        val rootPath = root.canonicalPath
        val path = file.canonicalPath
        path == rootPath || path.startsWith(rootPath + File.separator)
    } catch (_: Exception) {
        false
    }

    override suspend fun setQuery(query: String) = withContext(Dispatchers.IO) {
        _state.update { it.copy(query = query) }
        reload()
    }

    override suspend fun create(name: String, directory: Boolean) = withContext(Dispatchers.IO) {
        val clean = name.trim()
        if (!validName(clean)) {
            fail("Invalid name. Do not use / or ..")
            return@withContext
        }
        val dir = resolve(_state.value.currentPath) ?: root
        val target = File(dir, clean)
        if (target.exists()) {
            fail("$clean already exists")
            return@withContext
        }
        val ok = if (directory) target.mkdirs() else try {
            target.parentFile?.mkdirs()
            target.createNewFile()
        } catch (_: Exception) {
            false
        }
        if (!ok) fail("Could not create $clean")
        reload()
    }

    override suspend fun rename(path: String, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (!validName(clean)) {
            fail("Invalid name. Do not use / or ..")
            return@withContext
        }
        val source = resolve(path)
        if (source == null || !source.exists()) {
            fail("File not found: $path")
            return@withContext
        }
        val target = File(source.parentFile, clean)
        if (target.exists()) {
            fail("$clean already exists")
            return@withContext
        }
        if (!source.renameTo(target)) {
            fail("Rename failed")
            return@withContext
        }
        _state.update {
            if (it.selectedPath == path) it.copy(selectedPath = null, preview = null) else it
        }
        reload(clearPreviewFor = path)
    }

    override suspend fun delete(path: String) = withContext(Dispatchers.IO) {
        val target = resolve(path)
        if (target == null || target == root || !target.exists()) {
            fail("File not found: $path")
            return@withContext
        }
        val ok = target.deleteRecursively()
        if (!ok) fail("Delete failed")
        reload(clearPreviewFor = path)
    }

    override suspend fun select(path: String) = withContext(Dispatchers.IO) {
        val file = resolve(path)
        if (file == null || !file.exists()) {
            fail("File not found: $path")
            return@withContext
        }
        if (file.isDirectory) {
            open(path)
            return@withContext
        }
        val preview = buildPreview(path, file)
        _state.update { it.copy(selectedPath = path, preview = preview, error = null) }
    }

    override suspend fun clearSelection() = withContext(Dispatchers.IO) {
        _state.update { it.copy(selectedPath = null, preview = null) }
    }

    private fun buildPreview(path: String, file: File): FilePreview {
        val size = file.length()
        val ext = file.extension.lowercase()
        return try {
            when {
                ext in IMAGE_EXTENSIONS -> {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    val bitmap = BitmapFactory.decodeFile(file.absolutePath, opts)
                    if (bitmap != null) {
                        FilePreview(path, PreviewKind.IMAGE, bitmap = bitmap)
                    } else {
                        FilePreview(path, PreviewKind.UNAVAILABLE, message = "Image could not be decoded")
                    }
                }
                else -> {
                    val maxBytes = 64 * 1024
                    val stream = file.inputStream()
                    val bytes = stream.use { input ->
                        val buffer = ByteArray(maxBytes)
                        var read = 0
                        while (read < maxBytes) {
                            val n = input.read(buffer, read, maxBytes - read)
                            if (n <= 0) break
                            read += n
                        }
                        buffer.copyOf(read)
                    }
                    val binary = bytes.any { it == 0.toByte() }
                    if (binary) {
                        FilePreview(
                            path = path,
                            kind = PreviewKind.BINARY,
                            message = "Binary file (${file.length()} bytes). No text preview.",
                        )
                    } else {
                        FilePreview(
                            path = path,
                            kind = PreviewKind.TEXT,
                            text = bytes.toString(Charsets.UTF_8),
                            truncated = size > maxBytes,
                        )
                    }
                }
            }
        } catch (e: Exception) {
            FilePreview(path, PreviewKind.UNAVAILABLE, message = "Preview failed: ${e.message ?: "error"}")
        }
    }

    override suspend fun importUris(uris: List<Uri>) = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext
        val dir = resolve(_state.value.currentPath) ?: root
        var imported = 0
        var lastError: String? = null
        for (uri in uris) {
            try {
                val name = displayName(uri) ?: ("import_" + System.currentTimeMillis())
                var target = File(dir, name)
                var suffix = 1
                while (target.exists()) {
                    val dot = name.lastIndexOf('.')
                    val base = if (dot > 0) name.substring(0, dot) else name
                    val ext = if (dot > 0) name.substring(dot) else ""
                    target = File(dir, "$base-$suffix$ext")
                    suffix++
                }
                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                } ?: error("Cannot open source")
                imported++
            } catch (e: Exception) {
                lastError = "Import failed: ${e.message ?: "error"}"
            }
        }
        reload()
        _state.update {
            it.copy(error = lastError ?: if (imported > 0) null else "Nothing imported")
        }
    }

    override suspend fun exportTo(uri: Uri, path: String) = withContext(Dispatchers.IO) {
        val file = resolve(path)
        if (file == null || !file.exists() || file.isDirectory) {
            fail("Select a file to export")
            return@withContext
        }
        try {
            resolver.openOutputStream(uri)?.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            } ?: error("Cannot open destination")
            _state.update { it.copy(error = null) }
        } catch (e: Exception) {
            fail("Export failed: ${e.message ?: "error"}")
        }
    }

    override suspend fun clearError() = withContext(Dispatchers.IO) {
        _state.update { it.copy(error = null) }
    }

    private fun displayName(uri: Uri): String? = try {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) c.getString(idx) else null
            } else null
        }
    } catch (_: Exception) {
        null
    }

    private fun validName(name: String): Boolean =
        name.isNotEmpty() && name != "." && name != ".." && !name.contains('/') && !name.contains('\u0000')

    private companion object {
        val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp")
    }
}
