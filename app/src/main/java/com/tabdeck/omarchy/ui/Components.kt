package com.tabdeck.omarchy.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
                        overflow = TextOverflow.Ellipsis,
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
    enabled: Boolean = true,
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
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = deckText(
                if (!enabled) colors.textMuted else if (selected) accent else colors.textPrimary,
                sizeSp = 11f,
                bold = true,
            ),
            maxLines = 1,
        )
    }
}

/** Lightweight line graph for RSSI / latency history. */
@Composable
fun Sparkline(
    values: List<Float>,
    modifier: Modifier = Modifier,
    label: String? = null,
    color: Color = LocalDeckColors.current.accentPrimary,
) {
    val colors = LocalDeckColors.current
    Column(modifier = modifier) {
        if (label != null) {
            Text(
                text = label,
                style = deckText(colors.textMuted, sizeSp = 10f),
                maxLines = 1,
            )
        }
        Canvas(Modifier.fillMaxWidth().height(28.dp)) {
            val stroke = 1.5.dp.toPx()
            if (values.size < 2) {
                drawLine(
                    color = colors.border,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = stroke,
                )
                return@Canvas
            }
            val min = values.min()
            val max = values.max()
            val span = (max - min).takeIf { it > 0.0001f } ?: 1f
            val pad = 3.dp.toPx()
            val w = size.width
            val h = size.height
            val path = Path()
            values.forEachIndexed { index, value ->
                val x = index * (w / (values.size - 1))
                val y = pad + (1f - (value - min) / span) * (h - pad * 2)
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = color, style = Stroke(width = stroke))
            val lastX = w
            val lastY = pad + (1f - (values.last() - min) / span) * (h - pad * 2)
            drawCircle(color = color, radius = 2.5.dp.toPx(), center = Offset(lastX, lastY))
        }
    }
}

@Composable
fun Separator(width: Int = 12) {
    Spacer(Modifier.width(width.dp))
}
