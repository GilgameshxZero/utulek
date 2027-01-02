package com.gilgamesh.vibepakt

import java.io.File
import java.util.concurrent.TimeUnit

object RootShell {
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

    fun quote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"

    fun run(command: String, timeoutSeconds: Long = 75): String {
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
        if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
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
}
