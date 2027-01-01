package com.tabdeck.omarchy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Sharp-edged HUD panel. Tokens come from DeckTheme only. */
@Composable
fun HudPanel(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val theme = LocalDeckTheme.current
    val colors = LocalDeckColors.current
    Box(
        modifier = modifier
            .background(colors.surface, RectangleShape)
            .border(theme.chrome.borderStrokeDp.dp, colors.border, RectangleShape)
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "▸ $title",
                    style = deckText(colors.accentPrimary, sizeSp = 11f, bold = true, letterSpacingSp = 1.2f),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (trailing != null) {
                    Text(
                        text = trailing,
                        style = deckText(colors.textMuted, sizeSp = 10f),
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

/** Label / value row used inside HUD panels. */
@Composable
fun StatRow(
    label: String,
    value: String,
    valueColor: Color = LocalDeckColors.current.textPrimary,
) {
    val colors = LocalDeckColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = deckText(colors.textMuted, sizeSp = 11f),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = deckText(valueColor, sizeSp = 11f, bold = true),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Touch-friendly HUD button. Works without a hardware keyboard. */
@Composable
fun DeckButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accent: Color = LocalDeckColors.current.accentPrimary,
) {
    val colors = LocalDeckColors.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 38.dp)
            .background(
                if (selected) accent.copy(alpha = 0.18f) else colors.surface,
                RectangleShape,
            )
            .border(1.dp, if (selected) accent else colors.border, RectangleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = deckText(if (selected) accent else colors.textPrimary, sizeSp = 11f, bold = true),
            maxLines = 1,
        )
    }
}

@Composable
fun Separator(width: Int = 12) {
    Spacer(Modifier.width(width.dp))
}
