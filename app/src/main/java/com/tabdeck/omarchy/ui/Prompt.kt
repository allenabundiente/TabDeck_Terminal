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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Sharp-edged single-line text field styled with DeckTheme tokens. */
@Composable
fun PromptField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    password: Boolean = false,
    onGo: (() -> Unit)? = null,
) {
    val colors = LocalDeckColors.current
    val base = Modifier
        .fillMaxWidth()
        .background(colors.background, RectangleShape)
        .border(1.dp, colors.border, RectangleShape)
        .padding(horizontal = 8.dp, vertical = 7.dp)
    val fieldModifier = if (focusRequester != null) base.focusRequester(focusRequester) else base
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(imeAction = if (onGo != null) ImeAction.Go else ImeAction.Default),
        keyboardActions = KeyboardActions(onGo = { onGo?.invoke() }),
        textStyle = deckText(colors.textPrimary, sizeSp = 11f),
        cursorBrush = SolidColor(colors.accentPrimary),
        modifier = modifier.then(fieldModifier),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) {
                    Text(text = placeholder, style = deckText(colors.textMuted, sizeSp = 11f))
                }
                inner()
            }
        },
    )
}

/** Modal text prompt over the whole deck. */
@Composable
fun PromptOverlay(
    title: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    password: Boolean = false,
) {
    val colors = LocalDeckColors.current
    var value by remember { mutableStateOf(initial) }
    val focusRequester = remember { FocusRequester() }
    val backdrop = remember { MutableInteractionSource() }
    val panel = remember { MutableInteractionSource() }

    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(interactionSource = backdrop, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(0.6f)
                .background(colors.surface, RectangleShape)
                .border(1.dp, colors.accentPrimary, RectangleShape)
                .clickable(interactionSource = panel, indication = null) { }
                .padding(14.dp),
        ) {
            Text(
                text = "▸ $title",
                style = deckText(colors.accentPrimary, sizeSp = 12f, bold = true, letterSpacingSp = 1.2f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            PromptField(
                value = value,
                placeholder = if (password) "token" else "name",
                onValueChange = { value = it },
                focusRequester = focusRequester,
                password = password,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DeckButton(
                    label = confirmLabel,
                    onClick = { if (value.isNotBlank()) onConfirm(value) },
                    enabled = value.isNotBlank(),
                )
                DeckButton(label = "CANCEL", onClick = onDismiss, accent = colors.textMuted)
            }
        }
    }
}
