package com.tabdeck.omarchy.data

import com.tabdeck.omarchy.domain.VaultRepository
import com.tabdeck.omarchy.model.Subroutine
import com.tabdeck.omarchy.model.VaultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Local vault and subroutine progress. Only SHA-256 hashes of unlock phrases are
 * stored (in .deck/hashes.json); plaintext phrases are never persisted.
 * Progress lives in .deck/vault.json.
 */
class LocalVaultRepository(private val deckDir: File) : VaultRepository {

    private val vaultFile = File(deckDir, "vault.json")
    private val hashesFile = File(deckDir, "hashes.json")
    private val lock = Any()

    private val _vault = MutableStateFlow(VaultState())
    override val vault: StateFlow<VaultState> = _vault.asStateFlow()

    /** subroutine id -> list of lowercase SHA-256 hex digests. */
    private var hashes: Map<String, List<String>> = emptyMap()

    init {
        deckDir.mkdirs()
        synchronized(lock) { loadAll() }
    }

    private fun loadAll() {
        hashes = readHashes()
        _vault.value = readVault()
    }

    private fun readVault(): VaultState {
        return try {
            if (!vaultFile.isFile) return VaultState()
            val root = JSONObject(vaultFile.readText())
            val unlocked = mutableSetOf<Subroutine>()
            val ids = root.optJSONArray("unlocked") ?: JSONArray()
            for (i in 0 until ids.length()) {
                val id = ids.optString(i)
                Subroutine.entries.firstOrNull { it.id == id }?.let { unlocked += it }
            }
            VaultState(
                unlocked = unlocked,
                sshChapter = root.optInt("sshChapter", 0).coerceIn(0, 3),
                bestWpm = root.optInt("bestWpm", 0).coerceAtLeast(0),
                orbitalHighScore = root.optInt("orbitalHighScore", 0).coerceAtLeast(0),
                blockStackLines = root.optInt("blockStackLines", 0).coerceAtLeast(0),
            )
        } catch (_: Exception) {
            VaultState()
        }
    }

    private fun writeVault(state: VaultState) {
        try {
            val root = JSONObject()
            root.put("unlocked", JSONArray(state.unlocked.map { it.id }))
            root.put("sshChapter", state.sshChapter)
            root.put("bestWpm", state.bestWpm)
            root.put("orbitalHighScore", state.orbitalHighScore)
            root.put("blockStackLines", state.blockStackLines)
            deckDir.mkdirs()
            vaultFile.writeText(root.toString(2))
        } catch (_: Exception) {
            // Best effort; progress stays in memory for this session.
        }
    }

    private fun updateVault(transform: (VaultState) -> VaultState) {
        val next = transform(_vault.value)
        if (next != _vault.value) {
            _vault.value = next
            writeVault(next)
        }
    }

    private fun readHashes(): Map<String, List<String>> {
        return try {
            if (!hashesFile.isFile) return emptyMap()
            val root = JSONObject(hashesFile.readText())
            val result = mutableMapOf<String, List<String>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val array = root.optJSONArray(key) ?: continue
                val list = ArrayList<String>()
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim().lowercase()
                    if (value.isNotEmpty()) list += value
                }
                result[key] = list
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun writeHashes() {
        try {
            val root = JSONObject()
            hashes.forEach { (id, list) -> root.put(id, JSONArray(list)) }
            deckDir.mkdirs()
            hashesFile.writeText(root.toString(2))
        } catch (_: Exception) {
            // Best effort.
        }
    }

    override fun refresh() {
        synchronized(lock) { loadAll() }
    }

    /** Returns the subroutine whose stored hash matches the phrase, or null. */
    override fun unlockedFor(phrase: String): Subroutine? = synchronized(lock) {
        val trimmed = phrase.trim()
        if (trimmed.isEmpty()) return null
        val digest = sha256(trimmed)
        val match = Subroutine.entries.firstOrNull { sub ->
            hashes[sub.id]?.contains(digest) == true
        } ?: return null
        if (match !in _vault.value.unlocked) {
            updateVault { it.copy(unlocked = it.unlocked + match) }
        }
        match
    }

    /** Saves the SHA-256 of a phrase for a subroutine and returns the hex digest. */
    override fun savePhraseHash(subroutine: Subroutine, phrase: String): String = synchronized(lock) {
        val trimmed = phrase.trim()
        require(trimmed.isNotEmpty()) { "Phrase is empty" }
        val digest = sha256(trimmed)
        val existing = hashes[subroutine.id].orEmpty()
        if (digest !in existing) {
            hashes = hashes + (subroutine.id to existing + digest)
            writeHashes()
        }
        digest
    }

    override fun markUnlocked(subroutine: Subroutine) {
        synchronized(lock) { updateVault { it.copy(unlocked = it.unlocked + subroutine) } }
    }

    override fun recordBestWpm(wpm: Int) {
        synchronized(lock) { updateVault { if (wpm > it.bestWpm) it.copy(bestWpm = wpm) else it } }
    }

    override fun recordOrbitalScore(score: Int) {
        synchronized(lock) {
            updateVault { if (score > it.orbitalHighScore) it.copy(orbitalHighScore = score) else it }
        }
    }

    override fun recordBlockStackLines(lines: Int) {
        synchronized(lock) {
            updateVault { if (lines > it.blockStackLines) it.copy(blockStackLines = lines) else it }
        }
    }

    override fun recordSshChapter(chapter: Int) {
        synchronized(lock) {
            updateVault { if (chapter > it.sshChapter) it.copy(sshChapter = chapter.coerceAtMost(3)) else it }
        }
    }

    companion object {
        fun sha256(text: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
