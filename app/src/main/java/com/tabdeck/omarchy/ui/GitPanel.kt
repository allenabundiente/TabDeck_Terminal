package com.tabdeck.omarchy.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tabdeck.omarchy.model.GitPanelState
import com.tabdeck.omarchy.viewmodel.GitViewModel

private enum class GitPrompt { Token }

/** Inspector git panel: init, status, stage, commit, diff, log, HTTPS remote + token. */
@Composable
fun GitPanel(vm: GitViewModel, state: GitPanelState, modifier: Modifier = Modifier) {
    val colors = LocalDeckColors.current
    var prompt by remember { mutableStateOf<GitPrompt?>(null) }
    var remoteInput by remember(state.remoteUrl) { mutableStateOf(state.remoteUrl) }
    var commitMessage by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { vm.refresh() }

    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        StatRow("BRANCH", state.status.branch ?: "N/A")
        StatRow(
            "STATE",
            when {
                !state.initialized -> "NO REPO"
                state.status.isDirty -> "DIRTY  S${state.status.stagedCount} M${state.status.modifiedCount} U${state.status.untrackedCount}"
                else -> "CLEAN"
            },
            if (state.status.isDirty) colors.warning else colors.success,
        )

        if (!state.initialized) {
            Spacer(Modifier.height(4.dp))
            DeckButton(
                label = "INIT REPOSITORY",
                onClick = { vm.initialize() },
                enabled = !state.busy,
            )
        }

        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            DeckButton(
                label = if (state.busy) "BUSY" else "REFRESH",
                onClick = { vm.refresh() },
                enabled = !state.busy,
            )
            DeckButton("PUSH", { vm.push() }, enabled = !state.busy && state.initialized)
            DeckButton("PULL", { vm.pull() }, enabled = !state.busy && state.initialized)
            DeckButton(
                label = if (state.hasToken) "TOKEN SET" else "TOKEN",
                onClick = { prompt = GitPrompt.Token },
                accent = if (state.hasToken) colors.success else colors.accentPrimary,
            )
            if (state.hasToken) {
                DeckButton("CLEAR", { vm.clearToken() }, accent = colors.warning)
            }
        }

        state.message?.let { message ->
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = deckText(colors.warning, sizeSp = 10f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(8.dp))
        Text("REMOTE // HTTPS + TOKEN (KEYSTORE ENCRYPTED)", style = deckText(colors.textMuted, sizeSp = 9f, bold = true))
        Spacer(Modifier.height(3.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            PromptField(
                value = remoteInput,
                placeholder = "https://github.com/user/repo.git",
                onValueChange = { remoteInput = it },
                modifier = Modifier.weight(1f),
            )
            DeckButton("SET", { vm.setRemote(remoteInput) })
        }

        Spacer(Modifier.height(8.dp))
        Text("CHANGES (${state.changes.size})", style = deckText(colors.accentPrimary, sizeSp = 10f, bold = true))
        if (state.initialized && state.changes.isEmpty()) {
            Text("Working tree clean", style = deckText(colors.textMuted, sizeSp = 10f))
        }
        state.changes.forEach { change ->
            val selected = state.selectedPath == change.path
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = change.code + if (change.staged) "S" else " ",
                    style = deckText(
                        if (change.staged) colors.success else colors.warning,
                        sizeSp = 10f,
                        bold = true,
                    ),
                )
                Text(
                    text = change.path,
                    style = deckText(
                        if (selected) colors.accentPrimary else colors.textPrimary,
                        sizeSp = 10f,
                        bold = selected,
                    ),
                    modifier = Modifier.weight(1f).clickable { vm.showDiff(change.path) },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                DeckButton(
                    label = if (change.staged) "UNSTAGE" else "STAGE",
                    onClick = {
                        if (change.staged) vm.unstage(change.path) else vm.stage(change.path)
                    },
                    accent = if (change.staged) colors.textMuted else colors.success,
                )
            }
        }

        val selectedPath = state.selectedPath
        if (selectedPath != null) {
            Spacer(Modifier.height(6.dp))
            Text("DIFF // $selectedPath", style = deckText(colors.accentPrimary, sizeSp = 10f, bold = true), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 170.dp)
                    .border(1.dp, colors.border, RectangleShape)
                    .padding(6.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Column {
                    state.diff.lineSequence().take(300).forEach { line ->
                        val lineColor = when {
                            line.startsWith("+++") || line.startsWith("---") -> colors.textMuted
                            line.startsWith("+") -> colors.success
                            line.startsWith("-") -> colors.warning
                            line.startsWith("@@") -> colors.accentSecondary
                            line.startsWith("diff ") || line.startsWith("index ") -> colors.textMuted
                            else -> colors.textPrimary
                        }
                        Text(text = line.ifEmpty { " " }, style = deckText(lineColor, sizeSp = 9.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("COMMIT", style = deckText(colors.accentPrimary, sizeSp = 10f, bold = true))
        Spacer(Modifier.height(3.dp))
        PromptField(
            value = commitMessage,
            placeholder = "commit message",
            onValueChange = { commitMessage = it },
        )
        Spacer(Modifier.height(4.dp))
        DeckButton(
            label = "COMMIT STAGED",
            onClick = {
                vm.commit(commitMessage)
                commitMessage = ""
            },
            enabled = commitMessage.isNotBlank() && !state.busy && state.initialized,
        )

        Spacer(Modifier.height(8.dp))
        Text("LOG (${state.log.size})", style = deckText(colors.accentPrimary, sizeSp = 10f, bold = true))
        state.log.forEach { commit ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = commit.id,
                    style = deckText(colors.accentSecondary, sizeSp = 9.5f, bold = true),
                )
                Text(
                    text = "  ${commit.message}",
                    style = deckText(colors.textPrimary, sizeSp = 9.5f),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = commit.author,
                    style = deckText(colors.textMuted, sizeSp = 9f),
                    maxLines = 1,
                )
            }
        }
    }

    when (prompt) {
        GitPrompt.Token -> PromptOverlay(
            title = "GIT TOKEN // STORED WITH KEYSTORE",
            initial = "",
            confirmLabel = "SAVE",
            password = true,
            onConfirm = { token ->
                vm.saveToken(token)
                prompt = null
            },
            onDismiss = { prompt = null },
        )
        null -> Unit
    }
}
