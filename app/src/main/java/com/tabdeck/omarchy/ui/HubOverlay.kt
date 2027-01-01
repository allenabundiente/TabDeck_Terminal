package com.tabdeck.omarchy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tabdeck.omarchy.model.HubAction
import com.tabdeck.omarchy.model.HubActionType
import com.tabdeck.omarchy.viewmodel.HubViewModel
import com.tabdeck.omarchy.viewmodel.ShellUiState

/**
 * Omarchy-style "everything" palette. Type to filter. Enter runs the command
 * in the active PTY, matches an action, or (Phase 7) checks a secret phrase.
 */
@Composable
fun HubOverlay(
    state: ShellUiState,
    query: String,
    actions: List<HubAction>,
    notice: String?,
    onQueryChange: (String) -> Unit,
    onAction: (HubAction) -> Unit,
    onClose: () -> Unit,
) {
    val colors = LocalDeckColors.current
    val backdropInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    val trimmed = query.trim()
    val injectAction = if (trimmed.isNotEmpty()) {
        HubAction(
            id = "inject",
            title = "RUN IN TERMINAL: $trimmed",
            subtitle = "Inject this exact text into the active PTY shell",
            category = "PTY",
            type = HubActionType.INJECT,
            payload = trimmed,
        )
    } else null

    val filtered = if (trimmed.isEmpty()) actions else actions.filter { action ->
        action.title.contains(trimmed, ignoreCase = true) ||
            action.subtitle.contains(trimmed, ignoreCase = true) ||
            action.category.contains(trimmed, ignoreCase = true)
    }
    val visible = buildList {
        if (injectAction != null) add(injectAction)
        addAll(filtered)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(interactionSource = backdropInteraction, indication = null, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth(0.82f)
                .heightIn(max = 560.dp)
                .background(colors.surface, RectangleShape)
                .border(1.dp, colors.accentPrimary, RectangleShape)
                .clickable(interactionSource = panelInteraction, indication = null) { }
                .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "▸ COMMAND HUB",
                    style = deckText(colors.accentPrimary, sizeSp = 12f, bold = true, letterSpacingSp = 1.5f),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${state.theme.displayName}  |  ${actions.size} ACTIONS",
                    style = deckText(colors.textMuted, sizeSp = 10f),
                )
            }
            Spacer(Modifier.height(8.dp))

            PromptField(
                value = query,
                placeholder = "filter actions, run a command, or type a secret phrase...",
                onValueChange = onQueryChange,
                focusRequester = focusRequester,
                onGo = { visible.firstOrNull()?.let(onAction) },
            )

            if (notice != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = notice,
                    style = deckText(colors.success, sizeSp = 11f, bold = true),
                )
            }

            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (visible.isEmpty()) {
                    Text(
                        text = "No matching actions. Enter injects the text into the terminal.",
                        style = deckText(colors.textMuted, sizeSp = 11f),
                    )
                }
                visible.forEach { action ->
                    HubActionRow(action, action.category == "PTY") { onAction(action) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Enter = run  |  ${state.keymap[com.tabdeck.omarchy.input.KeyCommand.CLOSE_OR_EXIT]?.label() ?: "ESC"} = close  |  " +
                    "scripts: /data/data/com.tabdeck.omarchy/files/.deck/scripts/*.sh",
                style = deckText(colors.textMuted, sizeSp = 9.5f),
            )
        }
    }
}

@Composable
private fun HubActionRow(action: HubAction, highlight: Boolean, onClick: () -> Unit) {
    val colors = LocalDeckColors.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (highlight) colors.accentPrimary.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = action.category,
            style = deckText(
                if (highlight) colors.accentPrimary else colors.accentSecondary,
                sizeSp = 9f,
                bold = true,
            ),
            modifier = Modifier.widthIn(min = 64.dp),
            maxLines = 1,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = action.title,
                style = deckText(
                    if (highlight) colors.accentPrimary else colors.textPrimary,
                    sizeSp = 11.5f,
                    bold = highlight,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = action.subtitle,
                style = deckText(colors.textMuted, sizeSp = 9.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        action.shortcut?.let { hint ->
            Text(
                text = hint,
                style = deckText(colors.accentPrimary, sizeSp = 10f, bold = true),
                maxLines = 1,
            )
        }
    }
}
