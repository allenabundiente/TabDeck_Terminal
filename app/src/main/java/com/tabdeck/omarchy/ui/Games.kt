package com.tabdeck.omarchy.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.tabdeck.omarchy.game.BlockStackEngine
import com.tabdeck.omarchy.game.IceBreakerEngine
import com.tabdeck.omarchy.game.OrbitalEngine
import com.tabdeck.omarchy.game.SshTrainerEngine
import com.tabdeck.omarchy.model.Subroutine
import com.tabdeck.omarchy.model.VaultState
import com.tabdeck.omarchy.viewmodel.ShellUiState
import com.tabdeck.omarchy.viewmodel.VaultViewModel
import kotlinx.coroutines.isActive

// ============================================================ Vault / router

@Composable
fun SubroutineScreen(
    state: ShellUiState,
    vault: VaultState,
    activeGame: Subroutine?,
    lastHash: String?,
    hashError: String?,
    vaultVm: VaultViewModel,
    onExit: () -> Unit,
) {
    val colors = LocalDeckColors.current
    if (activeGame == null) {
        VaultHome(vault, lastHash, hashError, vaultVm)
        return
    }
    Column(Modifier.fillMaxSize().padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "▸ SUBROUTINE // ${activeGame.title}",
                style = deckText(colors.accentPrimary, sizeSp = 12f, bold = true, letterSpacingSp = 1.5f),
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Text(
                text = "ESC = exit   ",
                style = deckText(colors.textMuted, sizeSp = 10f),
                maxLines = 1,
            )
            DeckButton(label = "EXIT", onClick = onExit, accent = colors.warning)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when (activeGame) {
                Subroutine.SSH_TRAINER -> SshTrainerGame(
                    initialChapter = vault.sshChapter,
                    onProgress = { vaultVm.recordSshChapter(it) },
                )
                Subroutine.ICE_BREAKER -> IceBreakerGame(
                    bestWpm = vault.bestWpm,
                    onBest = { vaultVm.recordWpm(it) },
                )
                Subroutine.ORBITAL_VECTOR -> OrbitalGame(
                    highScore = vault.orbitalHighScore,
                    onHigh = { vaultVm.recordOrbitalScore(it) },
                )
                Subroutine.BLOCK_STACK -> BlockStackGame(
                    bestLines = vault.blockStackLines,
                    onLines = { vaultVm.recordBlockStackLines(it) },
                )
            }
        }
    }
}

@Composable
private fun VaultHome(
    vault: VaultState,
    lastHash: String?,
    hashError: String?,
    vaultVm: VaultViewModel,
) {
    val colors = LocalDeckColors.current
    var selected by remember { mutableStateOf(Subroutine.entries.first()) }
    var phrase by remember { mutableStateOf("") }

    Row(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HudPanel(
            title = "SUBROUTINE VAULT",
            modifier = Modifier.weight(1.15f).fillMaxSize(),
            trailing = "${vault.unlocked.size} / ${Subroutine.entries.size} UNLOCKED",
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Secret phrases typed into the Command Hub (or raw query) unlock these subroutines. " +
                        "Only SHA-256 hashes are stored in .deck/hashes.json; progress lives in .deck/vault.json.",
                    style = deckText(colors.textMuted, sizeSp = 10.5f),
                )
                Subroutine.entries.forEach { sub ->
                    val unlocked = sub in vault.unlocked
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.background, RectangleShape)
                            .border(1.dp, if (unlocked) colors.accentPrimary else colors.border, RectangleShape)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = sub.title,
                                style = deckText(if (unlocked) colors.accentPrimary else colors.textMuted, sizeSp = 12f, bold = true, letterSpacingSp = 1f),
                                maxLines = 1,
                            )
                            Text(
                                text = "${subtagline(sub)}  ·  ${progressLabel(sub, vault)}",
                                style = deckText(colors.textMuted, sizeSp = 10f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (unlocked) {
                            DeckButton(
                                label = "LAUNCH",
                                onClick = {
                                    vaultVm.clearHashTool()
                                    vaultVm.setActiveGame(sub)
                                },
                                accent = colors.accentPrimary,
                            )
                        } else {
                            Text(
                                text = "LOCKED",
                                style = deckText(colors.warning, sizeSp = 10f, bold = true),
                            )
                        }
                    }
                }
            }
        }
        HudPanel(
            title = "HASH TOOL // SHA-256",
            modifier = Modifier.weight(0.85f).fillMaxSize(),
            trailing = "OFFLINE",
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "1. Pick a subroutine.  2. Type a secret phrase.  3. Generate and save its hash. " +
                        "Then type the same phrase in the Command Hub and press Enter to unlock.",
                    style = deckText(colors.textMuted, sizeSp = 10.5f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Subroutine.entries.forEach { sub ->
                        DeckButton(
                            label = sub.title.substringBefore(" "),
                            onClick = {
                                selected = sub
                                vaultVm.clearHashTool()
                            },
                            selected = selected == sub,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Text(
                    text = "TARGET: ${selected.title}",
                    style = deckText(colors.accentSecondary, sizeSp = 11f, bold = true),
                )
                PromptField(
                    value = phrase,
                    placeholder = "secret phrase for ${selected.title}",
                    onValueChange = { phrase = it },
                    onGo = {
                        if (phrase.isNotBlank()) {
                            vaultVm.generateHash(selected, phrase)
                            phrase = ""
                        }
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeckButton(
                        label = "GENERATE + SAVE HASH",
                        onClick = {
                            if (phrase.isNotBlank()) {
                                vaultVm.generateHash(selected, phrase)
                                phrase = ""
                            }
                        },
                        enabled = phrase.isNotBlank(),
                    )
                }
                if (hashError != null) {
                    Text(
                        text = "ERROR: $hashError",
                        style = deckText(colors.warning, sizeSp = 10.5f),
                    )
                }
                if (lastHash != null) {
                    Text(
                        text = "SHA-256 (${selected.title})",
                        style = deckText(colors.textMuted, sizeSp = 10f),
                    )
                    Text(
                        text = lastHash,
                        style = deckText(colors.success, sizeSp = 11f, bold = true),
                    )
                    Text(
                        text = "Saved to .deck/hashes.json (hash only, no plaintext). " +
                            "Now type the phrase in the Command Hub to unlock ${selected.title}.",
                        style = deckText(colors.textMuted, sizeSp = 10f),
                    )
                }
            }
        }
    }
}

private fun subtagline(sub: Subroutine): String = when (sub) {
    Subroutine.SSH_TRAINER -> "Simulated SSH story · ssh / chmod / grep / scp"
    Subroutine.ICE_BREAKER -> "Typing decryption sprint · 45 s"
    Subroutine.ORBITAL_VECTOR -> "60x24 vector shooter · arrows / space"
    Subroutine.BLOCK_STACK -> "10x20 block stacker · arrows / space"
}

private fun progressLabel(sub: Subroutine, vault: VaultState): String = when (sub) {
    Subroutine.SSH_TRAINER -> "CH ${vault.sshChapter}/3"
    Subroutine.ICE_BREAKER -> "BEST ${vault.bestWpm} WPM"
    Subroutine.ORBITAL_VECTOR -> "HIGH ${vault.orbitalHighScore}"
    Subroutine.BLOCK_STACK -> "BEST ${vault.blockStackLines} LINES"
}

/** Full-screen ACCESS GRANTED flash shown over the deck on unlock. */
@Composable
fun AccessGrantedOverlay(text: String) {
    val colors = LocalDeckColors.current
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.66f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .background(colors.surface, RectangleShape)
                .border(2.dp, colors.accentPrimary, RectangleShape)
                .padding(horizontal = 28.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "ACCESS GRANTED",
                style = deckText(colors.accentPrimary, sizeSp = 20f, bold = true, letterSpacingSp = 3f),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = text,
                style = deckText(colors.success, sizeSp = 12f, bold = true, letterSpacingSp = 1.5f),
            )
        }
    }
}

// ============================================================ Shared helpers

/** Frame loop that only runs while the app is RESUMED, so games pause in background. */
@Composable
private fun rememberGameLoop(tick: (Float) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentTick by rememberUpdatedState(tick)
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = withFrameNanos { it }
            while (isActive) {
                val now = withFrameNanos { it }
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                last = now
                currentTick(dt)
            }
        }
    }
}

/** Focusable surface that routes hardware keys (arrows / WASD / space / enter) to a game. */
@Composable
private fun GameFocus(
    onKey: (KeyEvent) -> Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    Box(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) onKey(event) else false
            },
    ) {
        content()
    }
}

/** Monospace character grid text, tinted only by DeckTheme tokens. */
@Composable
private fun CharGrid(
    lines: List<String>,
    modifier: Modifier = Modifier,
    fontSize: Float = 15f,
    color: Color = LocalDeckColors.current.accentPrimary,
) {
    val text = lines.joinToString("\n")
    Text(
        text = text,
        style = TextStyle(
            fontFamily = DeckFontFamily,
            fontSize = fontSize.sp,
            lineHeight = (fontSize * 1.08f).sp,
            letterSpacing = 0.sp,
            color = color,
        ),
        modifier = modifier,
        softWrap = false,
        overflow = TextOverflow.Visible,
    )
}

/** Touch D-pad + action bar, shown only when no hardware keyboard is attached. */
@Composable
private fun TouchPad(
    actionLabel: String,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onUp: () -> Unit,
    onDown: (() -> Unit)?,
    onAction: () -> Unit,
    onRestart: (() -> Unit)? = null,
) {
    val colors = LocalDeckColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeckButton(label = "◀", onClick = onLeft)
        DeckButton(label = "▲", onClick = onUp)
        if (onDown != null) DeckButton(label = "▼", onClick = onDown)
        DeckButton(label = "▶", onClick = onRight)
        DeckButton(label = actionLabel, onClick = onAction, accent = colors.accentSecondary)
        if (onRestart != null) DeckButton(label = "RETRY", onClick = onRestart, accent = colors.warning)
    }
}

@Composable
private fun noHardwareKeyboard(): Boolean =
    LocalConfiguration.current.keyboard == Configuration.KEYBOARD_NOKEYS

// ============================================================ SSH TRAINER

@Composable
private fun SshTrainerGame(initialChapter: Int, onProgress: (Int) -> Unit) {
    val colors = LocalDeckColors.current
    val engine = remember { SshTrainerEngine(initialChapter) }
    var frame by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var reportedChapter by remember { mutableIntStateOf(engine.chapter) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    fun submit() {
        if (input.isBlank()) return
        engine.execute(input)
        input = ""
        frame++
        if (engine.chapter > reportedChapter) {
            reportedChapter = engine.chapter
            onProgress(engine.chapter)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(colors.background, RectangleShape)
                .border(1.dp, colors.border, RectangleShape)
                .padding(10.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            val logText = remember(frame) { engine.lines().joinToString("\n") }
            Text(
                text = logText,
                style = TextStyle(
                    fontFamily = DeckFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    letterSpacing = 0.sp,
                    color = colors.accentPrimary,
                ),
                softWrap = false,
                overflow = TextOverflow.Visible,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val prompt = remember(frame) { engine.prompt() }
            Text(
                text = prompt,
                style = deckText(colors.accentSecondary, sizeSp = 12f, bold = true),
                maxLines = 1,
            )
            PromptField(
                value = input,
                placeholder = "type a command and press Enter",
                onValueChange = { input = it },
                onGo = { submit() },
                focusRequester = focusRequester,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            DeckButton(label = "RUN", onClick = { submit() }, enabled = input.isNotBlank())
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "CHAPTER $reportedChapter/3  ·  commands: help, ls -la, cat <file>, chmod 600 <file>, grep <word>, ssh user@host, scp <file> user@host:/tmp/, exit  ·  ESC = exit",
            style = deckText(colors.textMuted, sizeSp = 9.5f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ============================================================ ICE-BREAKER

@Composable
private fun IceBreakerGame(bestWpm: Int, onBest: (Int) -> Unit) {
    val colors = LocalDeckColors.current
    var seed by remember { mutableIntStateOf(0) }
    val engine = remember(seed) { IceBreakerEngine() }
    var frame by remember { mutableIntStateOf(0) }
    var saved by remember(seed) { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    rememberGameLoop { dt ->
        engine.tick(dt)
        if (engine.started && !engine.finished) frame++
    }
    LaunchedEffect(seed, engine.finished) {
        if (engine.finished && !saved) {
            saved = true
            onBest(engine.finalWpm)
        }
    }
    LaunchedEffect(seed) { runCatching { focusRequester.requestFocus() } }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        val barWidth = 36
        val stats = remember(frame, seed) {
            val filled = (engine.progress() * barWidth).toInt().coerceIn(0, barWidth)
            val bar = "▮".repeat(filled) + "▯".repeat(barWidth - filled)
            Triple(bar, engine.elapsedWpm(), engine.accuracy())
        }
        val queued = remember(frame, seed) { engine.upcoming(4).joinToString("   ") }
        val typedNow = remember(frame, seed) { engine.typed }
        val restNow = remember(frame, seed) { engine.currentWord.removePrefix(engine.typed) }

        Text(
            text = "ICE-BREAKER // DECRYPTION SPRINT",
            style = deckText(colors.accentPrimary, sizeSp = 12f, bold = true, letterSpacingSp = 1.5f),
        )
        Spacer(Modifier.height(8.dp))
        Text(text = stats.first, style = deckText(colors.accentSecondary, sizeSp = 16f, bold = true, letterSpacingSp = 0f))
        Spacer(Modifier.height(4.dp))
        Text(
            text = "WPM ${stats.second}   ACC ${"%.0f".format(stats.third)}%   COMBO x${engine.comboMultiplier()} (best ${engine.bestCombo})   " +
                "SCORE ${engine.score}   BEST WPM $bestWpm   ${"%.1f".format(engine.elapsed)}s / ${engine.durationSec.toInt()}s",
            style = deckText(colors.textMuted, sizeSp = 11f),
            maxLines = 1,
        )
        Spacer(Modifier.height(18.dp))
        if (engine.finished) {
            Text(
                text = "DECRYPTION COMPLETE",
                style = deckText(colors.success, sizeSp = 22f, bold = true, letterSpacingSp = 2f),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "WPM ${engine.finalWpm}   ACC ${"%.0f".format(engine.finalAccuracy)}%   SCORE ${engine.score}   WORDS ${engine.wordsCompleted}",
                style = deckText(colors.accentPrimary, sizeSp = 14f, bold = true),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "BEST WPM ${maxOf(bestWpm, engine.finalWpm)}   ·   ACTION / ENTER = retry   ·   ESC = exit",
                style = deckText(colors.textMuted, sizeSp = 11f),
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = typedNow, style = deckText(colors.accentSecondary, sizeSp = 28f, bold = true, letterSpacingSp = 0f))
                Text(text = restNow, style = deckText(colors.textPrimary, sizeSp = 28f, bold = true, letterSpacingSp = 0f))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "NEXT  $queued",
                style = deckText(colors.textMuted, sizeSp = 12f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(16.dp))
        PromptField(
            value = typedNow,
            placeholder = "type the word shown above to decrypt...",
            onValueChange = { next ->
                if (engine.finished) return@PromptField
                if (next.length > engine.typed.length) {
                    next.substring(engine.typed.length).forEach { engine.typeChar(it) }
                } else {
                    repeat(engine.typed.length - next.length) { engine.backspace() }
                }
                frame++
            },
            onGo = { if (engine.finished) seed++ },
            focusRequester = focusRequester,
            modifier = Modifier.fillMaxWidth(0.7f),
        )
        Spacer(Modifier.height(8.dp))
        if (engine.finished) {
            DeckButton(label = "RETRY", onClick = { seed++ }, accent = colors.accentSecondary)
        } else {
            Text(
                text = "Timer starts on your first keystroke. ESC = exit.",
                style = deckText(colors.textMuted, sizeSp = 10f),
            )
        }
    }
}

// ============================================================ ORBITAL VECTOR

@Composable
private fun OrbitalGame(highScore: Int, onHigh: (Int) -> Unit) {
    val colors = LocalDeckColors.current
    val engine = remember { OrbitalEngine() }
    var frame by remember { mutableIntStateOf(0) }
    var best by remember { mutableStateOf(highScore) }
    var saved by remember { mutableStateOf(false) }
    val showTouch = noHardwareKeyboard()

    rememberGameLoop { dt ->
        if (!engine.gameOver) {
            engine.tick(dt)
            frame++
        }
    }
    LaunchedEffect(frame) {
        if (engine.gameOver && !saved) {
            saved = true
            best = maxOf(best, engine.score)
            onHigh(engine.score)
        }
    }

    fun fire() {
        engine.fire()
        frame++
    }

    fun restart() {
        engine.reset()
        saved = false
        frame++
    }

    GameFocus(
        onKey = { event ->
            when (event.key) {
                Key.DirectionLeft, Key.A -> {
                    engine.moveLeft()
                    frame++
                    true
                }
                Key.DirectionRight, Key.D -> {
                    engine.moveRight()
                    frame++
                    true
                }
                Key.DirectionUp, Key.W -> {
                    fire()
                    true
                }
                Key.Spacebar, Key.Enter -> {
                    if (engine.gameOver) restart() else fire()
                    true
                }
                else -> false
            }
        },
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            val rendered = remember(frame) { engine.render() }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CharGrid(rendered, fontSize = 15f)
            }
            Text(
                text = "ORBITAL VECTOR  ·  HIGH SCORE ${maxOf(best, engine.score)}  ·  ← → / A D move  ·  SPACE fire  ·  ESC exit",
                style = deckText(colors.textMuted, sizeSp = 10.5f),
                maxLines = 1,
            )
            if (showTouch) {
                TouchPad(
                    actionLabel = "FIRE",
                    onLeft = { engine.moveLeft(); frame++ },
                    onRight = { engine.moveRight(); frame++ },
                    onUp = { fire() },
                    onDown = null,
                    onAction = { if (engine.gameOver) restart() else fire() },
                    onRestart = if (engine.gameOver) ({ restart() }) else null,
                )
            }
        }
    }
}

// ============================================================ BLOCK STACK

@Composable
private fun BlockStackGame(bestLines: Int, onLines: (Int) -> Unit) {
    val colors = LocalDeckColors.current
    val engine = remember { BlockStackEngine() }
    var frame by remember { mutableIntStateOf(0) }
    var best by remember { mutableStateOf(bestLines) }
    var saved by remember { mutableStateOf(false) }
    val showTouch = noHardwareKeyboard()

    rememberGameLoop { dt ->
        if (!engine.gameOver) {
            engine.tick(dt)
            frame++
        }
    }
    LaunchedEffect(frame) {
        if (engine.gameOver && !saved) {
            saved = true
            best = maxOf(best, engine.lines)
            onLines(engine.lines)
        }
    }

    fun restart() {
        engine.reset()
        saved = false
        frame++
    }

    val onKey: (KeyEvent) -> Boolean = { event ->
        when (event.key) {
            Key.DirectionLeft, Key.A -> {
                engine.moveLeft()
                frame++
                true
            }
            Key.DirectionRight, Key.D -> {
                engine.moveRight()
                frame++
                true
            }
            Key.DirectionUp, Key.W -> {
                engine.rotate()
                frame++
                true
            }
            Key.DirectionDown, Key.S -> {
                engine.softDrop()
                frame++
                true
            }
            Key.Spacebar, Key.Enter -> {
                if (engine.gameOver) restart() else {
                    engine.hardDrop()
                    frame++
                }
                true
            }
            else -> false
        }
    }

    GameFocus(onKey = onKey) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            val rendered = remember(frame) { engine.render() }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CharGrid(rendered, fontSize = 13.5f)
            }
            Text(
                text = "BLOCK STACK  ·  BEST $best LINES  ·  ← → move  ·  ▲ rotate  ·  ▼ soft drop  ·  SPACE hard drop  ·  ESC exit",
                style = deckText(colors.textMuted, sizeSp = 10.5f),
                maxLines = 1,
            )
            if (showTouch) {
                TouchPad(
                    actionLabel = "DROP",
                    onLeft = { engine.moveLeft(); frame++ },
                    onRight = { engine.moveRight(); frame++ },
                    onUp = { engine.rotate(); frame++ },
                    onDown = { engine.softDrop(); frame++ },
                    onAction = { if (engine.gameOver) restart() else { engine.hardDrop(); frame++ } },
                    onRestart = if (engine.gameOver) ({ restart() }) else null,
                )
            }
        }
    }
}
