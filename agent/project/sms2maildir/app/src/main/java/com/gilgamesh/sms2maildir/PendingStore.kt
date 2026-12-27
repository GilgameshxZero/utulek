package com.gilgamesh.sms2maildir

import android.content.Context
import java.io.File
import java.io.FileOutputStream

data class RetryResult(
    val moved: Int,
    val remaining: Int,
    val error: String? = null,
)

object PendingStore {
    private fun dir(context: Context): File =
        File(context.filesDir, "pending").apply { mkdirs() }

    fun list(context: Context): List<File> {
        val files = dir(context).listFiles { file -> file.isFile && file.name.endsWith(".eml") }
            ?: return emptyList()
        return files.sortedBy { it.name }
    }

    fun count(context: Context): Int = list(context).size

    fun save(context: Context, bytes: ByteArray, timestampMs: Long): File {
        val file = File(dir(context), "${Maildir.uniqueName(timestampMs)}.eml")
        FileOutputStream(file).use { out ->
            out.write(bytes)
            out.flush()
            out.fd.sync()
        }
        return file
    }

    fun retry(context: Context, rootPath: String): RetryResult {
        val files = list(context)
        if (files.isEmpty()) return RetryResult(0, 0)
        if (rootPath.isBlank()) return RetryResult(0, files.size, "No maildir configured")
        var moved = 0
        var lastError: String? = null
        for (file in files) {
            val bytes = runCatching { file.readBytes() }.getOrNull()
            if (bytes == null) {
                lastError = "Cannot read pending file"
                continue
            }
            val name = file.name.removeSuffix(".eml")
            val result = Maildir.deliver(rootPath, bytes, file.lastModified(), nameOverride = name)
            if (result.ok) {
                file.delete()
                moved++
            } else {
                lastError = result.error ?: "Write failed"
            }
        }
        return RetryResult(moved, count(context), lastError)
    }
}
