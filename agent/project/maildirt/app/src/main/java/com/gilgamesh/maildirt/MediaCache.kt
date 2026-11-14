package com.gilgamesh.maildirt

import android.content.Context
import android.util.LruCache
import java.io.File
import java.security.MessageDigest

data class CachedImage(val bytes: ByteArray, val mimeType: String)

/**
 * Disk cache for remote images rendered in the message WebView. Files are
 * keyed by URL hash, access updates the file timestamp, and inserting past the
 * configured limit evicts the least recently accessed entries first.
 */
class MediaCache(context: Context) {
    private val dir = File(context.cacheDir, "images")

    @Volatile
    var maxBytes: Long = DEFAULT_MAX_BYTES

    private var knownBytes = -1L
    private val memory = object : LruCache<String, CachedImage>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: CachedImage): Int = value.bytes.size
    }

    @Synchronized
    fun sizeBytes(): Long {
        if (knownBytes < 0) knownBytes = files().sumOf { it.length() }
        return knownBytes
    }

    @Synchronized
    fun get(url: String): CachedImage? {
        memory.get(url)?.let { return it }
        val file = bodyFile(url)
        if (!file.isFile) return null
        val mime = typeFile(url).takeIf { it.isFile }
            ?.let { runCatching { it.readText() }.getOrNull() }
            ?.takeIf { it.startsWith("image/") }
            ?: "image/*"
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        file.setLastModified(System.currentTimeMillis())
        val image = CachedImage(bytes, mime)
        memory.put(url, image)
        return image
    }

    @Synchronized
    fun put(url: String, bytes: ByteArray, mimeType: String) {
        if (maxBytes <= 0 || !mimeType.startsWith("image/", ignoreCase = true)) return
        if (bytes.size > MAX_ONE_IMAGE) return
        val file = bodyFile(url)
        val previous = if (file.isFile) file.length() else 0L
        val tmp = File(dir, file.name + ".tmp")
        runCatching {
            dir.mkdirs()
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(file)) {
                file.writeBytes(bytes)
                tmp.delete()
            }
            typeFile(url).writeText(mimeType)
        }.onFailure { tmp.delete(); return }
        knownBytes = if (knownBytes < 0) -1 else knownBytes + bytes.size - previous
        memory.put(url, CachedImage(bytes, mimeType))
        evict()
    }

    @Synchronized
    fun clear() {
        memory.evictAll()
        runCatching { dir.deleteRecursively() }
        dir.mkdirs()
        knownBytes = 0
    }

    /** Applies a new limit immediately, evicting LRU entries if needed. */
    @Synchronized
    fun applyLimit(value: Long) {
        maxBytes = value.coerceAtLeast(0)
        evict()
    }

    @Synchronized
    fun evict() {
        if (maxBytes <= 0) {
            clear()
            return
        }
        sizeBytes()
        if (knownBytes <= maxBytes) return
        val ordered = files().sortedBy { it.lastModified() }
        for (file in ordered) {
            if (knownBytes <= maxBytes) break
            val length = file.length()
            if (file.delete()) knownBytes -= length
        }
        // Drop orphan type sidecars and stale temp files.
        val now = System.currentTimeMillis()
        dir.listFiles()?.forEach { file ->
            when {
                file.name.endsWith(".type") && !bodyFileForName(file).exists() -> file.delete()
                file.name.endsWith(".tmp") && now - file.lastModified() > 10 * 60_000L -> file.delete()
            }
        }
    }

    private fun files(includeTypes: Boolean = false): List<File> =
        dir.listFiles()
            ?.filter { it.isFile && (includeTypes || it.name.endsWith(".img")) }
            .orEmpty()

    private fun bodyFile(url: String): File = File(dir, hash(url) + ".img")

    private fun typeFile(url: String): File = File(dir, hash(url) + ".type")

    private fun bodyFileForName(file: File): File =
        File(dir, file.name.removeSuffix(".type").removeSuffix(".tmp") + ".img")

    private fun hash(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val DEFAULT_MAX_BYTES = 64L * 1024 * 1024
        const val MAX_ONE_IMAGE = 10L * 1024 * 1024
    }
}
