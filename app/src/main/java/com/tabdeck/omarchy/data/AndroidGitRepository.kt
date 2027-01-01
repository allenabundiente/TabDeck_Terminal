package com.tabdeck.omarchy.data

import com.tabdeck.omarchy.domain.GitRepository
import com.tabdeck.omarchy.model.GitCommit
import com.tabdeck.omarchy.model.GitFileChange
import com.tabdeck.omarchy.model.GitPanelState
import com.tabdeck.omarchy.model.GitStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.diff.DiffFormatter
import org.eclipse.jgit.dircache.DirCacheIterator
import org.eclipse.jgit.lib.PersonIdent
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.revwalk.RevWalk
import org.eclipse.jgit.transport.RefSpec
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider
import org.eclipse.jgit.treewalk.AbstractTreeIterator
import org.eclipse.jgit.treewalk.CanonicalTreeParser
import org.eclipse.jgit.treewalk.EmptyTreeIterator
import org.eclipse.jgit.treewalk.FileTreeIterator
import org.eclipse.jgit.treewalk.filter.PathFilter
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * JGit backend over the app-private workspace. HTTPS only. The token is read
 * from SecretStore (Android Keystore AES-GCM) and never stored in plain text.
 */
class AndroidGitRepository(
    private val workDir: File,
    private val settings: DeckSettingsStore,
    private val secrets: SecretStore,
) : GitRepository {

    // JGit is a big native-like dependency: a LinkageError (for example
    // NoSuchMethodError on an old Android version) must never kill the process.
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> },
    )

    private val _status = MutableStateFlow(GitStatus(error = "No repository yet. Tap INIT."))
    override val status: StateFlow<GitStatus> = _status.asStateFlow()

    private val _state = MutableStateFlow(GitPanelState())
    override val state: StateFlow<GitPanelState> = _state.asStateFlow()

    init {
        scope.launch { refreshInternal() }
    }

    private fun hasRepo(): Boolean = File(workDir, ".git").exists()

    private suspend fun refreshInternal() {
        val remote = settings.gitRemote.orEmpty()
        val hasToken = secrets.hasToken()
        if (!hasRepo()) {
            val status = GitStatus(error = "No repository yet. Tap INIT.")
            _status.value = status
            _state.update {
                it.copy(
                    status = status,
                    initialized = false,
                    changes = emptyList(),
                    log = emptyList(),
                    selectedPath = null,
                    diff = "",
                    remoteUrl = remote,
                    hasToken = hasToken,
                )
            }
            return
        }
        try {
            Git.open(workDir).use { git ->
                val repo = git.repository
                val st = git.status().call()
                val changes = mutableListOf<GitFileChange>()
                st.added.forEach { changes += GitFileChange(it, "A", true) }
                st.changed.forEach { changes += GitFileChange(it, "M", true) }
                st.removed.forEach { changes += GitFileChange(it, "D", true) }
                st.modified.forEach { changes += GitFileChange(it, "M", false) }
                st.missing.forEach { changes += GitFileChange(it, "D", false) }
                st.untracked.forEach { changes += GitFileChange(it, "U", false) }
                changes.sortWith(compareBy({ it.path }, { !it.staged }))

                val status = GitStatus(
                    branch = repo.branch,
                    isDirty = !st.isClean,
                    stagedCount = st.added.size + st.changed.size + st.removed.size,
                    modifiedCount = st.modified.size + st.missing.size,
                    untrackedCount = st.untracked.size,
                )
                val log = git.log().setMaxCount(20).call().map { commit ->
                    GitCommit(
                        id = commit.name.take(7),
                        message = commit.shortMessage,
                        author = commit.authorIdent.name,
                        timeMillis = commit.commitTime * 1000L,
                    )
                }
                val selected = _state.value.selectedPath?.takeIf { path -> changes.any { it.path == path } }
                _status.value = status
                _state.update {
                    it.copy(
                        status = status,
                        initialized = true,
                        changes = changes,
                        log = log,
                        selectedPath = selected,
                        remoteUrl = remote,
                        hasToken = hasToken,
                        diff = if (selected == null) "" else it.diff,
                    )
                }
            }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            val status = GitStatus(error = e.message ?: "Git error")
            _status.value = status
            _state.update {
                it.copy(
                    status = status,
                    initialized = false,
                    changes = emptyList(),
                    log = emptyList(),
                    message = "Error: ${e.message ?: e.javaClass.simpleName}",
                    remoteUrl = remote,
                    hasToken = hasToken,
                )
            }
        }
    }

    override suspend fun refresh() = withContext(Dispatchers.IO) { refreshInternal() }

    private fun launchAction(block: suspend () -> String?) {
        scope.launch {
            _state.update { it.copy(busy = true, message = null) }
            val message = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                "Error: ${e.message ?: e.javaClass.simpleName}"
            }
            _state.update { it.copy(busy = false, message = message) }
            refreshInternal()
        }
    }

    override suspend fun initialize() = launchAction {
        val replaced = if (hasRepo()) {
            val readable = try {
                Git.open(workDir).use { true }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                false
            }
            if (readable) return@launchAction "Repository already exists"
            // A broken or half-written .git (for example from a failed init)
            // would block every later start, so replace it.
            File(workDir, ".git").deleteRecursively()
            true
        } else {
            false
        }
        workDir.mkdirs()
        try {
            Git.init().setDirectory(workDir).call().close()
        } catch (e: Throwable) {
            // Do not leave a partial .git behind if init fails.
            File(workDir, ".git").deleteRecursively()
            throw e
        }
        if (replaced) {
            "Replaced unreadable .git with a new empty repository"
        } else {
            "Initialized empty repository in workspace"
        }
    }

    override suspend fun stage(path: String) = launchAction {
        if (!hasRepo()) return@launchAction "No repository yet. Tap INIT."
        Git.open(workDir).use { git ->
            val file = File(workDir, path)
            if (file.exists()) {
                git.add().addFilepattern(path).call()
                "Staged $path"
            } else {
                // Tracked file deleted from the working tree: stage the deletion.
                git.add().addFilepattern(path).setUpdate(true).call()
                "Staged deletion of $path"
            }
        }
    }

    override suspend fun unstage(path: String) = launchAction {
        if (!hasRepo()) return@launchAction "No repository yet. Tap INIT."
        Git.open(workDir).use { git ->
            val head = git.repository.resolve("HEAD")
            if (head == null) {
                // Unborn branch: remove from index only.
                git.rm().setCached(true).addFilepattern(path).call()
            } else {
                git.reset().addPath(path).call()
            }
            "Unstaged $path"
        }
    }

    override suspend fun commit(message: String) = launchAction {
        if (!hasRepo()) return@launchAction "No repository yet. Tap INIT."
        val text = message.trim()
        if (text.isEmpty()) return@launchAction "Commit message is empty"
        Git.open(workDir).use { git ->
            val st = git.status().call()
            if (st.added.isEmpty() && st.changed.isEmpty() && st.removed.isEmpty()) {
                return@launchAction "Nothing staged. Stage files first."
            }
            val person = identity(git.repository)
            val commit = git.commit()
                .setMessage(text)
                .setAuthor(person)
                .setCommitter(person)
                .call()
            "Committed ${commit.name.take(7)}: ${commit.shortMessage}"
        }
    }

    override suspend fun showDiff(path: String) = withContext(Dispatchers.IO) {
        _state.update { it.copy(selectedPath = path, diff = "Building diff...") }
        val text = try {
            if (hasRepo()) computeDiff(path) else "No repository"
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            "Diff failed: ${e.message ?: e.javaClass.simpleName}"
        }
        _state.update { it.copy(diff = text) }
    }

    private fun computeDiff(path: String): String {
        val out = ByteArrayOutputStream()
        Git.open(workDir).use { git ->
            val repo = git.repository
            val headTree = treeParser(repo, "HEAD^{tree}") ?: EmptyTreeIterator()

            // Staged changes: HEAD tree -> index.
            val stagedFormatter = DiffFormatter(out)
            stagedFormatter.setRepository(repo)
            stagedFormatter.setContext(3)
            stagedFormatter.setPathFilter(PathFilter.create(path))
            stagedFormatter.format(headTree, DirCacheIterator(repo.readDirCache()))
            stagedFormatter.flush()

            // Unstaged changes: index -> working tree.
            val unstagedFormatter = DiffFormatter(out)
            unstagedFormatter.setRepository(repo)
            unstagedFormatter.setContext(3)
            unstagedFormatter.setPathFilter(PathFilter.create(path))
            unstagedFormatter.format(DirCacheIterator(repo.readDirCache()), FileTreeIterator(repo))
            unstagedFormatter.flush()
        }
        var result = out.toString("UTF-8")
        if (result.isBlank()) {
            val file = File(workDir, path)
            result = if (file.exists() && file.isFile) {
                val bytes = file.inputStream().use { input ->
                    val buffer = ByteArray(32 * 1024)
                    var read = 0
                    while (read < buffer.size) {
                        val n = input.read(buffer, read, buffer.size - read)
                        if (n <= 0) break
                        read += n
                    }
                    buffer.copyOf(read)
                }
                val body = bytes.toString(Charsets.UTF_8)
                if (body.isBlank()) "(empty file)" else body.lineSequence().take(300).joinToString("\n") { "+$it" }
            } else {
                "(no diff for $path)"
            }
        }
        if (result.length > 60_000) result = result.take(60_000) + "\n… diff truncated"
        return result
    }

    private fun treeParser(repo: Repository, rev: String): AbstractTreeIterator? {
        val id = repo.resolve(rev) ?: return null
        val parser = CanonicalTreeParser()
        RevWalk(repo).use { walk ->
            val tree = walk.parseTree(id) ?: return null
            repo.newObjectReader().use { reader -> parser.reset(reader, tree.id) }
        }
        return parser
    }

    private fun identity(repo: Repository): PersonIdent {
        val cfg = repo.config
        val name = cfg.getString("user", null, "name")?.takeIf { it.isNotBlank() } ?: "Omarchy-Tab"
        val email = cfg.getString("user", null, "email")?.takeIf { it.isNotBlank() } ?: "deck@localhost"
        return PersonIdent(name, email)
    }

    override suspend fun setRemote(url: String) {
        val clean = url.trim()
        withContext(Dispatchers.IO) {
            settings.gitRemote = clean
            if (hasRepo() && clean.isNotEmpty()) {
                try {
                    Git.open(workDir).use { git ->
                        val cfg = git.repository.config
                        cfg.setString("remote", "origin", "url", clean)
                        cfg.save()
                    }
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    // Remote is still saved in app settings; JGit can push to the URL directly.
                }
            }
            refreshInternal()
        }
    }

    override suspend fun saveToken(token: String) = withContext(Dispatchers.IO) {
        secrets.saveToken(token.trim())
        refreshInternal()
    }

    override suspend fun clearToken() = withContext(Dispatchers.IO) {
        secrets.clearToken()
        refreshInternal()
    }

    override suspend fun push() = launchAction {
        if (!hasRepo()) return@launchAction "No repository yet. Tap INIT."
        val url = settings.gitRemote?.takeIf { it.isNotBlank() }
            ?: return@launchAction "Set a remote URL first"
        Git.open(workDir).use { git ->
            val branch = git.repository.branch
                ?: return@launchAction "Cannot resolve current branch"
            val command = git.push()
                .setRemote(url)
                .setRefSpecs(RefSpec("refs/heads/$branch:refs/heads/$branch"))
            secrets.loadToken()?.let { token ->
                command.setCredentialsProvider(UsernamePasswordCredentialsProvider("x-access-token", token))
            }
            val results = command.call()
            val remoteMessages = results.joinToString(" ") { result ->
                result.messages.orEmpty()
            }.trim()
            when {
                results.any { it.remoteUpdates.any { u -> u.status.name.contains("REJECTED") } } ->
                    "Push rejected. Pull first or check the token.$remoteMessages"
                else -> "Pushed $branch to origin / $branch"
            }
        }
    }

    override suspend fun pull() = launchAction {
        if (!hasRepo()) return@launchAction "No repository yet. Tap INIT."
        val url = settings.gitRemote?.takeIf { it.isNotBlank() }
            ?: return@launchAction "Set a remote URL first"
        Git.open(workDir).use { git ->
            val branch = git.repository.branch
                ?: return@launchAction "Cannot resolve current branch"
            val command = git.pull()
                .setRemote(url)
                .setRemoteBranchName(branch)
            secrets.loadToken()?.let { token ->
                command.setCredentialsProvider(UsernamePasswordCredentialsProvider("x-access-token", token))
            }
            val result = command.call()
            if (result.isSuccessful) {
                "Pulled origin/$branch"
            } else {
                "Pull failed: ${result.mergeResult?.mergeStatus ?: "see message"}"
            }
        }
    }
}
