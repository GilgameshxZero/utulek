package com.gilgamesh.cardem

import java.io.File
import java.util.concurrent.TimeUnit

data class CardProfile(
    val id: String,
    val name: String,
    val uid: String,
    val atqa: String,
    val sak: String,
)

data class ProfileState(
    val activeId: String,
    val profiles: List<CardProfile>,
)

object CardCtl {
    private const val CARDCTL = "/data/adb/nfc_cards/cardctl"
    private val suCandidates = listOf(
        "/system_ext/bin/su",
        "/system/bin/su",
        "/debug_ramdisk/su",
        "/su/bin/su",
        "su",
    )

    private fun findSu(): String {
        for (candidate in suCandidates) {
            if (!candidate.contains('/') || File(candidate).exists()) return candidate
        }
        return "su"
    }

    private fun quote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"

    private fun runRoot(command: String, timeoutSeconds: Long = 75): String {
        val su = findSu()
        val process = try {
            ProcessBuilder(su, "-c", command)
                .redirectErrorStream(true)
                .start()
        } catch (e: Exception) {
            throw IllegalStateException("Cannot run su: ${e.message}", e)
        }
        val output = StringBuilder()
        val reader = Thread {
            try {
                process.inputStream.bufferedReader().use { input ->
                    val buffer = CharArray(2048)
                    while (true) {
                        val n = input.read(buffer)
                        if (n <= 0) break
                        output.append(buffer, 0, n)
                    }
                }
            } catch (_: Exception) {
            }
        }
        reader.start()
        val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        if (!finished) {
            process.destroy()
            throw IllegalStateException("Timed out")
        }
        reader.join(1000)
        val text = output.toString().trim()
        if (process.exitValue() != 0) {
            throw IllegalStateException(text.ifBlank { "exit ${process.exitValue()}" })
        }
        return text
    }

    fun loadState(): ProfileState {
        val output = runRoot("$CARDCTL dump", timeoutSeconds = 20)
        var active = "default"
        val profiles = mutableListOf<CardProfile>()
        for (line in output.lineSequence()) {
            val parts = line.split('\t')
            when (parts.firstOrNull()) {
                "active" -> if (parts.size >= 2) active = parts[1]
                "profile" -> if (parts.size >= 6) {
                    profiles += CardProfile(
                        id = parts[1],
                        name = parts[2].ifBlank { parts[1] },
                        uid = parts[3],
                        atqa = parts[4],
                        sak = parts[5],
                    )
                }
            }
        }
        return ProfileState(active, profiles.sortedBy { it.name.lowercase() })
    }

    fun ensureWeWork(): Boolean {
        val state = loadState()
        if (state.profiles.any { it.id == "WeWork" }) return false
        runRoot("$CARDCTL add WeWork 3C536508 0400 28", timeoutSeconds = 20)
        return true
    }

    fun useProfile(id: String) {
        runRoot("$CARDCTL use ${quote(id)}", timeoutSeconds = 75)
    }

    fun addProfile(name: String, uid: String, atqa: String, sak: String) {
        runRoot(
            "$CARDCTL add ${quote(name)} ${quote(uid)} ${quote(atqa)} ${quote(sak)}",
            timeoutSeconds = 20,
        )
    }
}
