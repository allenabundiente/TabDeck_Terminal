package com.tabdeck.omarchy.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tabdeck.omarchy.model.FileBrowserState
import com.tabdeck.omarchy.model.GitPanelState
import com.tabdeck.omarchy.viewmodel.FilesViewModel
import com.tabdeck.omarchy.viewmodel.GitViewModel

private sealed interface PromptRequest {
    data class Create(val directory: Boolean) : PromptRequest
    data class Rename(val path: String, val currentName: String) : PromptRequest
}

@Composable
fun InspectorScreen(
    filesVm: FilesViewModel,
    files: FileBrowserState,
    gitVm: GitViewModel,
    git: GitPanelState,
) {
    val colors = LocalDeckColors.current
    var prompt by remember { mutableStateOf<PromptRequest?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) filesVm.importUris(uris)
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val selected = files.selectedPath
        if (uri != null && selected != null) filesVm.exportTo(uri, selected)
    }

    Row(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HudPanel(
            title = "FILES // WORKSPACE",
            modifier = Modifier.weight(1f).fillMaxSize(),
            trailing = files.currentPath,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DeckButton("UP", { filesVm.up() })
                DeckButton("NEW DIR", { prompt = PromptRequest.Create(true) })
                DeckButton("NEW FILE", { prompt = PromptRequest.Create(false) })
                DeckButton("IMPORT", { importLauncher.launch(arrayOf("*/*")) })
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DeckButton(
                    label = "EXPORT",
                    onClick = {
                        files.selectedPath?.let { path ->
                            exportLauncher.launch(path.substringAfterLast('/'))
                        }
                    },
                    enabled = files.selectedPath != null,
                    accent = colors.accentSecondary,
                )
                DeckButton(
                    label = "RENAME",
                    onClick = {
                        files.selectedPath?.let { path ->
                            prompt = PromptRequest.Rename(path, path.substringAfterLast('/'))
                        }
                    },
                    enabled = files.selectedPath != null,
                )
                DeckButton(
                    label = "DELETE",
                    onClick = { files.selectedPath?.let { filesVm.delete(it) } },
                    enabled = files.selectedPath != null,
                    accent = colors.warning,
                )
            }
            Spacer(Modifier.height(6.dp))
            PromptField(
                value = files.query,
                placeholder = "filter current folder...",
                onValueChange = { filesVm.setQuery(it) },
            )
            files.error?.let { error ->
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "! $error (tap to dismiss)",
                    style = deckText(colors.warning, sizeSp = 10f),
                    modifier = Modifier.fillMaxWidth().clickable { filesVm.clearError() },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()),
                ) {
                    if (files.entries.isEmpty()) {
                        Text(
                            text = if (files.query.isBlank()) "Empty folder" else "No matches",
                            style = deckText(colors.textMuted, sizeSp = 11f),
                        )
                    }
                    files.entries.forEach { entry ->
                        val selected = files.selectedPath == entry.path
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selected) colors.accentPrimary.copy(alpha = 0.14f) else Color.Transparent,
                                )
                                .clickable { filesVm.select(entry.path) }
                                .padding(vertical = 5.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (entry.isDirectory) "▸" else "·",
                                style = deckText(colors.accentPrimary, sizeSp = 11f, bold = true),
                            )
                            Text(
                                text = " ${entry.name}",
                                style = deckText(
                                    if (selected) colors.accentPrimary else colors.textPrimary,
                                    sizeSp = 11f,
                                    bold = selected,
                                ),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (entry.isDirectory) "DIR" else formatBytes(entry.sizeBytes),
                                style = deckText(colors.textMuted, sizeSp = 10f),
                                maxLines = 1,
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .border(1.dp, colors.border, RectangleShape)
                        .padding(6.dp),
                ) {
                    val preview = files.preview
                    if (preview == null) {
                        Text(
                            text = "PREVIEW\n\nTap a file to preview it.\nImage previews also show in Deck view.",
                            style = deckText(colors.textMuted, sizeSp = 10f),
                        )
                    } else {
                        Text(
                            text = preview.path,
                            style = deckText(colors.accentSecondary, sizeSp = 10f, bold = true),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        PreviewBody(preview, modifier = Modifier.fillMaxWidth().weight(1f))
                    }
                }
            }
        }

        HudPanel(
            title = "GIT // REPOSITORY",
            modifier = Modifier.weight(1f).fillMaxSize(),
            trailing = git.status.branch ?: "no branch",
        ) {
            GitPanel(
                vm = gitVm,
                state = git,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }

    when (val request = prompt) {
        is PromptRequest.Create -> PromptOverlay(
            title = if (request.directory) "NEW FOLDER" else "NEW FILE",
            initial = "",
            confirmLabel = "CREATE",
            onConfirm = { name ->
                filesVm.create(name, request.directory)
                prompt = null
            },
            onDismiss = { prompt = null },
        )
        is PromptRequest.Rename -> PromptOverlay(
            title = "RENAME ${request.path}",
            initial = request.currentName,
            confirmLabel = "RENAME",
            onConfirm = { name ->
                filesVm.rename(request.path, name)
                prompt = null
            },
            onDismiss = { prompt = null },
        )
        null -> Unit
    }
}
