package com.tabdeck.omarchy.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

// ============================================================ ICE-BREAKER

/** Typing/decryption game. Pure state machine; UI only calls the methods. */
class IceBreakerEngine(private val random: Random = Random.Default) {

    val durationSec = 45f
    var started = false
        private set
    var finished = false
        private set
    var elapsed = 0f
        private set
    var score = 0
        private set
    var combo = 0
        private set
    var bestCombo = 0
        private set
    var correctChars = 0
        private set
    var mistakes = 0
        private set
    var wordsCompleted = 0
        private set
    var currentWord = ""
        private set
    var typed = ""
        private set
    var finalWpm = 0
        private set
    var finalAccuracy = 0f
        private set

    private val queue = ArrayDeque<String>()

    init {
        repeat(6) { queue.addLast(nextWord()) }
        currentWord = queue.removeFirst()
    }

    private fun nextWord(): String = WORD_BANK[random.nextInt(WORD_BANK.size)]

    fun elapsedWpm(): Int {
        val minutes = elapsed / 60f
        if (minutes <= 0.01f) return 0
        return (correctChars / 5f / minutes).toInt()
    }

    fun accuracy(): Float {
        val total = correctChars + mistakes
        return if (total == 0) 100f else correctChars * 100f / total
    }

    fun comboMultiplier(): Int = (1 + combo / 5).coerceAtMost(5)

    fun progress(): Float = (elapsed / durationSec).coerceIn(0f, 1f)

    fun typeChar(c: Char) {
        if (finished || c == '\n' || c == '\r') return
        if (!started) started = true
        val candidate = typed + c
        if (currentWord.startsWith(candidate)) {
            typed = candidate
            correctChars++
            if (typed == currentWord) {
                wordsCompleted++
                combo++
                if (combo > bestCombo) bestCombo = combo
                score += currentWord.length * 10 * comboMultiplier()
                typed = ""
                if (queue.size < 5) queue.addLast(nextWord())
                currentWord = queue.removeFirst()
            }
        } else {
            mistakes++
            combo = 0
        }
    }

    fun backspace() {
        if (!finished && typed.isNotEmpty()) typed = typed.dropLast(1)
    }

    fun tick(dt: Float) {
        if (!started || finished) return
        elapsed += dt
        if (elapsed >= durationSec) {
            elapsed = durationSec
            finished = true
            finalWpm = elapsedWpm()
            finalAccuracy = accuracy()
        }
    }

    fun upcoming(count: Int = 4): List<String> = queue.take(count)

    companion object {
        private val WORD_BANK = listOf(
            "neural", "firewall", "daemon", "kernel", "cipher", "packet", "socket", "payload",
            "sudo", "chmod", "grep -r", "ls -la", "git status", "git commit", "git diff",
            "ssh relay-09", "cat core.log", "scp vault.key", "tail -f", "ps aux", "kill -9",
            "crypto", "proxy", "ghost", "syntax", "vector", "signal", "matrix", "override",
            "handshake", "decrypt", "breach", "ice", "turbo", "buffer", "overflow", "compile",
            "regex", "token", "vault", "archive", "sector", "uplink", "protocol", "subroutine",
            "ssh ops@10.0.4.21", "chmod 600 vault.key", "git push origin main", "grep FLAG -r .",
            "netstat -tulpn", "tar -xzf archive.tar", "echo access granted", "whoami", "uname -a",
        )
    }
}

// ============================================================ ORBITAL VECTOR

/** Character-grid space shooter. 60x24 cells. */
class OrbitalEngine(seed: Long = System.nanoTime()) {

    val cols = 60
    val rows = 24
    val playerRow = rows - 2

    var playerX = 30.0
        private set
    var score = 0
        private set
    var lives = 3
        private set
    var time = 0f
        private set
    var gameOver = false
        private set
    var kills = 0
        private set

    private var fireCooldown = 0f
    private var spawnTimer = 0.6f
    private val random = Random(seed)

    class Bullet(var x: Double, var y: Double)
    class Enemy(
        var x: Double,
        var y: Double,
        val baseX: Double,
        val asteroid: Boolean,
        val speed: Double,
        val phase: Double,
    )

    val bullets = mutableListOf<Bullet>()
    val enemies = mutableListOf<Enemy>()

    fun reset() {
        playerX = cols / 2.0
        score = 0
        lives = 3
        time = 0f
        gameOver = false
        kills = 0
        fireCooldown = 0f
        spawnTimer = 0.6f
        bullets.clear()
        enemies.clear()
    }

    fun moveLeft() {
        if (!gameOver) playerX = max(2.0, playerX - 2.5)
    }

    fun moveRight() {
        if (!gameOver) playerX = (playerX + 2.5).coerceAtMost(cols - 3.0)
    }

    fun fire() {
        if (gameOver || fireCooldown > 0f) return
        bullets += Bullet(playerX, playerRow - 1.0)
        fireCooldown = 0.16f
    }

    fun tick(dt: Float) {
        if (gameOver) return
        time += dt
        fireCooldown = max(0f, fireCooldown - dt)

        bullets.forEach { it.y -= 30.0 * dt }
        bullets.removeAll { it.y < 1.0 }

        spawnTimer -= dt
        if (spawnTimer <= 0f) {
            spawnTimer = max(0.32f, 0.95f - time * 0.011f)
            val asteroid = random.nextFloat() < 0.32f
            val x = 2.0 + random.nextDouble() * (cols - 4)
            val speed = if (asteroid) 6.0 + random.nextDouble() * 2.5 else 2.0 + time * 0.035 + random.nextDouble()
            enemies += Enemy(
                x = x,
                y = 1.0,
                baseX = x,
                asteroid = asteroid,
                speed = speed,
                phase = random.nextDouble() * 6.28,
            )
        }

        val iterator = enemies.iterator()
        while (iterator.hasNext()) {
            val enemy = iterator.next()
            enemy.y += enemy.speed * dt
            enemy.x = if (enemy.asteroid) {
                enemy.x
            } else {
                (enemy.baseX + sin(time * 2.2 + enemy.phase) * 3.2).coerceIn(1.0, cols - 2.0)
            }
            // Bullet hits.
            val hit = bullets.firstOrNull { b ->
                abs(b.x - enemy.x) < 1.4 && abs(b.y - enemy.y) < 1.2
            }
            if (hit != null) {
                bullets.remove(hit)
                iterator.remove()
                kills++
                score += if (enemy.asteroid) 25 else 15
                continue
            }
            // Player hit.
            if (enemy.y >= playerRow - 0.6 && abs(enemy.x - playerX) < 1.8) {
                iterator.remove()
                lives--
                if (lives <= 0) {
                    lives = 0
                    gameOver = true
                    return
                }
                continue
            }
            if (enemy.y > rows - 1) iterator.remove()
        }
    }

    fun render(): List<String> {
        val grid = Array(rows) { CharArray(cols) { ' ' } }
        for (r in 2 until rows) {
            for (c in 0 until cols) {
                if (((r * 37 + c * 19 + (r * c) % 7) % 113) < 2) grid[r][c] = '·'
            }
        }
        for (b in bullets) {
            val r = b.y.toInt()
            val c = b.x.toInt()
            if (r in 0 until rows && c in 0 until cols) grid[r][c] = '║'
        }
        for (e in enemies) {
            val r = e.y.toInt()
            val c = e.x.toInt()
            if (r in 0 until rows && c in 0 until cols) grid[r][c] = if (e.asteroid) '▓' else '▼'
        }
        val pr = playerRow.toInt()
        val pc = playerX.toInt()
        if (pr in 0 until rows && pc in 0 until cols) {
            grid[pr][pc] = '▲'
        }

        val hud = "SCORE ${score.toString().padStart(6, '0')}  LIVES ${"▲".repeat(lives).padEnd(3, ' ')}  KILLS $kills  T ${time.toInt()}s"
        for (c in 0 until cols) grid[0][c] = if (c < hud.length) hud[c] else ' '
        grid[1][0] = '─'
        for (c in 1 until cols) grid[1][c] = '─'

        if (gameOver) {
            val lines = listOf(
                "GAME OVER",
                "SCORE ${score.toString().padStart(6, '0')}  /  KILLS $kills",
                "ACTION = RETRY   ESC = EXIT",
            )
            lines.forEachIndexed { index, text ->
                val r = 10 + index
                val start = ((cols - text.length) / 2).coerceAtLeast(0)
                text.forEachIndexed { i, ch ->
                    if (start + i < cols) grid[r][start + i] = ch
                }
            }
        }
        return grid.map { String(it) }
    }
}

// ============================================================ BLOCK STACK

/** ASCII/symbol Tetris. 10x20 playfield plus side HUD. */
class BlockStackEngine(seed: Long = System.nanoTime()) {

    val cols = 10
    val rows = 20

    var board: Array<BooleanArray> = Array(rows) { BooleanArray(cols) }
        private set
    var piece: Array<CharArray> = SHAPES[0]
        private set
    var pieceX = 3
        private set
    var pieceY = -1
        private set
    var nextPiece: Array<CharArray> = SHAPES[1]
        private set
    var score = 0
        private set
    var lines = 0
        private set
    var level = 1
        private set
    var gameOver = false
        private set
    var ghostY = -1
        private set

    private var dropTimer = 0f
    private val random = Random(seed)

    fun reset() {
        board = Array(rows) { BooleanArray(cols) }
        score = 0
        lines = 0
        level = 1
        gameOver = false
        dropTimer = 0f
        nextPiece = randomPiece()
        spawn()
    }

    private fun randomPiece(): Array<CharArray> = SHAPES[random.nextInt(SHAPES.size)].map { it.copyOf() }.toTypedArray()

    private fun spawn() {
        piece = nextPiece
        nextPiece = randomPiece()
        pieceX = 3
        pieceY = -1
        updateGhost()
        if (collides(piece, pieceX, pieceY)) {
            gameOver = true
        }
    }

    private fun collides(cells: Array<CharArray>, px: Int, py: Int): Boolean {
        for (r in 0 until 4) {
            for (c in 0 until 4) {
                if (cells[r][c] != 'X') continue
                val bx = px + c
                val by = py + r
                if (bx < 0 || bx >= cols || by >= rows) return true
                if (by >= 0 && board[by][bx]) return true
            }
        }
        return false
    }

    private fun updateGhost() {
        var y = pieceY
        while (!collides(piece, pieceX, y + 1)) y++
        ghostY = y
    }

    private fun lockPiece() {
        for (r in 0 until 4) {
            for (c in 0 until 4) {
                if (piece[r][c] != 'X') continue
                val bx = pieceX + c
                val by = pieceY + r
                if (by in 0 until rows && bx in 0 until cols) board[by][bx] = true
            }
        }
        var cleared = 0
        var r = rows - 1
        while (r >= 0) {
            if (board[r].all { it }) {
                for (k in r downTo 1) board[k] = board[k - 1].copyOf()
                board[0] = BooleanArray(cols)
                cleared++
            } else {
                r--
            }
        }
        if (cleared > 0) {
            lines += cleared
            val points = when (cleared) { 1 -> 100; 2 -> 300; 3 -> 500; else -> 800 }
            score += points * level
            level = 1 + lines / 10
        }
        spawn()
    }

    fun moveLeft() {
        if (gameOver) return
        if (!collides(piece, pieceX - 1, pieceY)) {
            pieceX--
            updateGhost()
        }
    }

    fun moveRight() {
        if (gameOver) return
        if (!collides(piece, pieceX + 1, pieceY)) {
            pieceX++
            updateGhost()
        }
    }

    fun softDrop() {
        if (gameOver) return
        if (!collides(piece, pieceX, pieceY + 1)) {
            pieceY++
            dropTimer = 0f
            updateGhost()
        } else {
            lockPiece()
        }
    }

    fun rotate() {
        if (gameOver) return
        val rotated = Array(4) { CharArray(4) { '.' } }
        for (r in 0 until 4) {
            for (c in 0 until 4) {
                rotated[r][c] = piece[3 - c][r]
            }
        }
        for (kick in intArrayOf(0, -1, 1, -2, 2)) {
            if (!collides(rotated, pieceX + kick, pieceY)) {
                piece = rotated
                pieceX += kick
                updateGhost()
                return
            }
        }
    }

    fun hardDrop() {
        if (gameOver) return
        while (!collides(piece, pieceX, pieceY + 1)) pieceY++
        lockPiece()
    }

    fun tick(dt: Float) {
        if (gameOver) return
        dropTimer += dt
        val interval = max(0.09f, 0.80f - level * 0.07f)
        while (dropTimer >= interval) {
            dropTimer -= interval
            if (!collides(piece, pieceX, pieceY + 1)) {
                pieceY++
                updateGhost()
            } else {
                lockPiece()
                if (gameOver) return
            }
        }
    }

    private fun cellChar(row: Int, col: Int): String {
        if (row in 0 until rows && board[row][col]) return "██"
        for (r in 0 until 4) {
            for (c in 0 until 4) {
                if (piece[r][c] == 'X' && pieceY + r == row && pieceX + c == col) return "██"
            }
        }
        for (r in 0 until 4) {
            for (c in 0 until 4) {
                if (piece[r][c] == 'X' && ghostY + r == row && pieceX + c == col) return "░░"
            }
        }
        return "  "
    }

    fun render(): List<String> {
        val hud = Array(rows) { StringBuilder() }
        hud[1].append("NEXT")
        for (r in 0 until 4) {
            for (c in 0 until 4) {
                hud[2 + r].append(if (nextPiece[r][c] == 'X') "██" else "  ")
            }
        }
        hud[8].append("LEVEL  $level")
        hud[9].append("LINES  $lines")
        hud[10].append("SCORE  $score")
        hud[14].append("◀ ▶ MOVE")
        hud[15].append("▲ ROTATE")
        hud[16].append("▼ SOFT DROP")
        hud[17].append("ACTION HARD DROP")

        val output = ArrayList<String>(rows)
        for (r in 0 until rows) {
            val line = StringBuilder("║")
            for (c in 0 until cols) line.append(cellChar(r, c))
            line.append("║  ")
            line.append(hud[r])
            output += line.toString()
        }
        val footer = "═".repeat(cols * 2 + 2)
        output += footer
        if (gameOver) {
            output += "GAME OVER // SCORE $score // LINES $lines // ACTION = RETRY // ESC = EXIT"
        }
        return output
    }

    companion object {
        private val SHAPES: List<Array<CharArray>> = listOf(
            listOf("....", "XXXX", "....", "...."),
            listOf(".XX.", ".XX.", "....", "...."),
            listOf(".X..", "XXX.", "....", "...."),
            listOf(".XX.", "XX..", "....", "...."),
            listOf("XX..", ".XX.", "....", "...."),
            listOf("X...", "XXX.", "....", "...."),
            listOf("..X.", "XXX.", "....", "...."),
        ).map { rows -> rows.map { it.toCharArray() }.toTypedArray() }
    }
}

// ============================================================ SSH TRAINER

/** Story-driven simulated SSH trainer. No network: fictional hosts only. */
class SshTrainerEngine(initialChapter: Int) {

    private class SimFile(var name: String, var mode: String, val content: String)
    private class Host(val address: String, val user: String, val files: MutableMap<String, SimFile> = linkedMapOf())

    private val relay = Host("relay-09", "runner")
    private val nodeOps = Host("10.0.4.21", "ops")
    private val nodeHub = Host("10.0.4.22", "hub")
    private val nodeRoot = Host("10.0.9.7", "root")
    private val hosts = listOf(relay, nodeOps, nodeHub, nodeRoot)

    var chapter = initialChapter.coerceIn(0, 3)
        private set
    private var scpDone = chapter >= 3
    private var current: Host = relay
    private val log = ArrayList<String>()

    init {
        relay.files["briefing.txt"] = SimFile(
            "briefing.txt", "r--r--r--",
            "OMARCHY DECK BRIEFING: Jump to ops@10.0.4.21, recover vault.key, then follow its route. Commands: ssh, ls -la, cat, grep, chmod, scp, exit, help.",
        )
        nodeOps.files["vault.key"] = SimFile(
            "vault.key", "---------",
            "KEY=ALPHA-7 // ROUTE TO hub@10.0.4.22 // Fix permissions to read.",
        )
        nodeHub.files["notes.txt"] = SimFile(
            "notes.txt", "r--r--r--",
            "Encrypted archive archive.enc. If permissions block you: chmod 640 archive.enc. Then send it to root@10.0.9.7 with scp.",
        )
        nodeHub.files["archive.enc"] = SimFile(
            "archive.enc", "---------",
            "ARCHIVE // SECTOR 10.0.9.7 // PASS=OMEGA",
        )
        nodeRoot.files["core.log"] = SimFile(
            "core.log", "r--r--r--",
            "CORE // DECRYPTED // STORY COMPLETE. You defeated the ICE. The archive is yours, runner.",
        )

        log += "╔══════════════════════════════════════════════════════╗"
        log += "║  SSH TRAINER // FICTIONAL NETWORK // NO REAL HOSTS   ║"
        log += "╚══════════════════════════════════════════════════════╝"
        if (chapter >= 3) {
            log += "Story already complete. Replay: read every file again if you want."
        }
        log += "Connected to relay-09 as runner."
        log += "Type 'help' for commands, 'ls -la' to list files."
    }

    fun lines(): List<String> = log.takeLast(14)
    fun prompt(): String = "${current.user}@${current.address}:~$ "

    fun execute(raw: String) {
        val input = raw.trim()
        if (input.isEmpty()) return
        log += prompt() + input
        val parts = input.split(Regex("\\s+"))
        when (parts[0]) {
            "help" -> {
                log += "ssh <user>@<host>     jump to a node"
                log += "ls -la                list files with permissions"
                log += "cat <file>            print a readable file"
                log += "grep <word> [file]    search readable files"
                log += "chmod <mode> <file>   change permissions, e.g. chmod 600 file"
                log += "scp <file> <user>@<host>:<path>   copy a file to another node"
                log += "exit                  disconnect from current node"
                log += "clear                 clear the screen"
            }
            "whoami" -> log += current.user
            "clear" -> {
                repeat(14) { log.removeAt(0) }
                return
            }
            "ls" -> {
                val all = parts.contains("-la") || parts.contains("-l")
                if (current.files.isEmpty()) {
                    log += "(empty)"
                } else {
                    current.files.values.forEach { f ->
                        log += if (all) "${f.mode}  ${current.user}  ${f.name}" else f.name
                    }
                }
            }
            "cat" -> {
                val name = parts.getOrNull(1)
                if (name == null) {
                    log += "cat: missing file operand"
                    return
                }
                val file = current.files[name]
                if (file == null) {
                    log += "cat: $name: No such file"
                } else if (!readable(file)) {
                    log += "cat: $name: Permission denied (mode ${file.mode})"
                } else {
                    log += file.content.split(" // ").map { it.trim() }.filter { it.isNotEmpty() }
                    onRead(name)
                }
            }
            "grep" -> {
                val pattern = parts.getOrNull(1)
                if (pattern == null) {
                    log += "grep: missing pattern"
                    return
                }
                val target = parts.getOrNull(2)
                val candidates = if (target != null) listOfNotNull(current.files[target]) else current.files.values.toList()
                var hits = 0
                for (file in candidates) {
                    if (!readable(file)) continue
                    if (file.content.contains(pattern, ignoreCase = true)) {
                        log += "${file.name}: ${file.content}"
                        hits++
                        onRead(file.name)
                    }
                }
                if (hits == 0) log += "grep: no readable matches (locked files are skipped)"
            }
            "chmod" -> {
                val mode = parts.getOrNull(1)
                val name = parts.getOrNull(2)
                val file = if (name != null) current.files[name] else null
                if (mode == null || name == null) {
                    log += "chmod: usage: chmod <mode> <file>"
                } else if (file == null) {
                    log += "chmod: $name: No such file"
                } else {
                    file.mode = modeFromOctal(mode) ?: file.mode
                    log += "mode of '$name' changed to ${file.mode}"
                }
            }
            "ssh" -> handleSsh(parts.getOrNull(1))
            "scp" -> handleScp(parts)
            "exit", "logout" -> {
                if (current === relay) {
                    log += "Already on relay-09. Press ESC to return to the deck."
                } else {
                    current = relay
                    log += "Disconnected. Back on relay-09."
                }
            }
            else -> log += "${parts[0]}: command not found (try help)"
        }
    }

    private fun readable(file: SimFile): Boolean = file.mode.isNotEmpty() && file.mode[0] == 'r'

    private fun modeFromOctal(raw: String): String? {
        val digits = raw.trim().toIntOrNull() ?: return null
        val text = digits.toString().padStart(3, '0').takeLast(3)
        val chars = CharArray(9)
        text.forEachIndexed { index, ch ->
            val value = ch - '0'
            chars[index * 3] = if (value and 4 != 0) 'r' else '-'
            chars[index * 3 + 1] = if (value and 2 != 0) 'w' else '-'
            chars[index * 3 + 2] = if (value and 1 != 0) 'x' else '-'
        }
        return String(chars)
    }

    private fun handleSsh(target: String?) {
        if (target == null || !target.contains('@')) {
            log += "ssh: usage: ssh <user>@<host>"
            return
        }
        val user = target.substringBefore('@')
        val address = target.substringAfter('@')
        val host = hosts.firstOrNull { it.address == address }
        if (host == null) {
            log += "ssh: connect to host $address port 22: Connection refused"
            return
        }
        val allowed = when (address) {
            "relay-09" -> true
            "10.0.4.21" -> user == "ops" && (current === relay || chapter >= 0)
            "10.0.4.22" -> user == "hub" && chapter >= 1
            "10.0.9.7" -> user == "root" && scpDone
            else -> false
        }
        if (!allowed) {
            val hint = when (address) {
                "10.0.4.22" -> " (recover vault.key on 10.0.4.21 first)"
                "10.0.9.7" -> " (send the archive with scp first)"
                else -> ""
            }
            log += "${user}@${address}: Permission denied (publickey)$hint"
            return
        }
        current = host
        log += "Connected to $address as $user."
        when (address) {
            "10.0.4.21" -> log += "Something here is locked down. Run 'ls -la'."
            "10.0.4.22" -> log += "Archive node. Inspect with 'ls -la'."
            "10.0.9.7" -> log += "Root core reached. Read core.log to finish the story."
            else -> log += "Back at the relay."
        }
    }

    private fun handleScp(parts: List<String>) {
        val file = parts.getOrNull(1)
        val dest = parts.getOrNull(2)
        if (file == null || dest == null || !dest.contains('@') || !dest.contains(':')) {
            log += "scp: usage: scp <file> <user>@<host>:<path>"
            return
        }
        val source = current.files[file]
        if (source == null) {
            log += "scp: $file: No such file"
            return
        }
        if (!readable(source)) {
            log += "scp: $file: Permission denied"
            return
        }
        val user = dest.substringBefore('@')
        val address = dest.substringAfter('@').substringBefore(':')
        val path = dest.substringAfter(':')
        if (current === nodeHub && address == "10.0.9.7" && user == "root" && file == "archive.enc") {
            nodeRoot.files[file] = SimFile(file, "r--r--r--", source.content)
            scpDone = true
            log += "$file  100%  128KB  0.4s  sent to $user@$address:$path"
            log += "Now jump: ssh root@10.0.9.7"
            advanceChapter(2)
        } else {
            log += "scp: $dest: Permission denied (only hub@10.0.4.22 can send archive.enc to root@10.0.9.7:/tmp/)"
        }
    }

    private fun onRead(name: String) {
        when {
            current === nodeOps && name == "vault.key" -> {
                advanceChapter(1)
                log += ">> KEY RECOVERED. Next: ssh hub@10.0.4.22"
            }
            current === nodeHub && name == "archive.enc" -> {
                advanceChapter(2)
                log += ">> ARCHIVE UNLOCKED. Next: scp archive.enc root@10.0.9.7:/tmp/"
            }
            current === nodeRoot && name == "core.log" -> {
                advanceChapter(3)
                log += "★★★ SUBROUTINE COMPLETE ★★★ Archive decrypted. ESC = exit, or keep exploring."
            }
        }
    }

    private fun advanceChapter(next: Int) {
        if (next > chapter) chapter = next.coerceAtMost(3)
    }
}
