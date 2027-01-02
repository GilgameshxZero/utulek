package com.gilgamesh.vibepakt

import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class WriteResult(
    val ok: Boolean,
    val path: String? = null,
    val error: String? = null,
)

object Maildir {
    private val LOCAL_PART = Regex("^[A-Za-z0-9!#$%&'*+/=?^_`{|}~.-]+$")
    private val CONTROL_CHARS = Regex("[\\r\\n]+")
    private val DOMAIN = Regex("^[A-Za-z0-9](?:[A-Za-z0-9.-]*[A-Za-z0-9])?$")
    private val HOST_CLEAN = Regex("[^A-Za-z0-9._-]")
    private val hostName by lazy {
        val host = runCatching { InetAddress.getLocalHost().hostName }.getOrNull().orEmpty()
        host.replace(HOST_CLEAN, "_").trim('.').ifEmpty { "localhost" }
    }

    fun buildMessage(
        senderRaw: String,
        body: String,
        timestampMs: Long,
        toNumber: String,
        senderDomain: String = DEFAULT_SENDER_DOMAIN,
    ): ByteArray {
        val sender = senderRaw.trim().ifEmpty { "unknown" }
        val domain = domainFor(senderDomain)
        val from = formatMailbox(sender, domain, "unknown", "sms")
        val to = formatMailbox(toNumber, domain, "sms2maildir", "sms2maildir")
        val subject = encodeHeader("SMS from $sender")
        val date = formatDate(timestampMs)
        val id = "<$timestampMs.${UUID.randomUUID()}@sms2maildir.local>"
        val headers = buildString {
            append("From: ").append(from).append("\r\n")
            append("To: ").append(headerValue(to)).append("\r\n")
            append("Subject: ").append(subject).append("\r\n")
            append("Date: ").append(date).append("\r\n")
            append("Message-ID: ").append(id).append("\r\n")
            append("MIME-Version: 1.0\r\n")
            append("Content-Type: text/plain; charset=UTF-8\r\n")
            append("Content-Transfer-Encoding: 8bit\r\n")
            append("X-SMS-Sender: ").append(headerValue(sender)).append("\r\n")
            append("X-SMS-Timestamp: ").append(timestampMs).append("\r\n")
            append("\r\n")
        }
        val normalizedBody = body
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace("\n", "\r\n")
        return headers.toByteArray(Charsets.UTF_8) + normalizedBody.toByteArray(Charsets.UTF_8)
    }

    fun deliver(
        rootPath: String,
        bytes: ByteArray,
        timestampMs: Long,
        nameOverride: String? = null,
    ): WriteResult {
        val root = rootPath.trim()
        if (root.isEmpty()) return WriteResult(false, error = "No maildir configured")
        return try {
            ensureDirs(File(root))?.let { return WriteResult(false, error = it) }
            val rootDir = File(root)
            val tmpDir = File(rootDir, "tmp")
            val newDir = File(rootDir, "new")
            val name = sanitizeName(nameOverride ?: uniqueName(timestampMs))
            val tmpFile = File(tmpDir, name)
            FileOutputStream(tmpFile).use { out ->
                out.write(bytes)
                out.flush()
                out.fd.sync()
            }
            tmpFile.setReadable(true, true)
            tmpFile.setWritable(true, true)
            val dest = File(newDir, name)
            if (!tmpFile.renameTo(dest)) {
                tmpFile.delete()
                return WriteResult(false, error = "Cannot move message into new/")
            }
            WriteResult(true, path = dest.absolutePath)
        } catch (e: Exception) {
            WriteResult(false, error = e.message ?: e.javaClass.simpleName)
        }
    }

    fun uniqueName(timestampMs: Long): String {
        val sec = (timestampMs / 1000).coerceAtLeast(0)
        val nanos = UUID.randomUUID().toString().replace("-", "").take(16)
        val host = hostName
        return "$sec.M${nanos}P$host"
    }

    private fun ensureDirs(root: File): String? {
        if (!root.exists() && !root.mkdirs()) return "Cannot create maildir ${root.path}"
        if (!root.isDirectory) return "${root.path} is not a directory"
        for (sub in listOf("tmp", "new", "cur")) {
            val dir = File(root, sub)
            if (!dir.exists() && !dir.mkdirs()) return "Cannot create $sub/"
            if (!dir.isDirectory) return "$sub/ is not a directory"
        }
        if (!File(root, "tmp").canWrite()) return "tmp/ is not writable"
        if (!File(root, "new").canWrite()) return "new/ is not writable"
        return null
    }

    private fun sanitizeName(raw: String): String {
        val out = StringBuilder(raw.length)
        for (ch in raw) {
            out.append(
                if (ch == '/' || ch == '\\' || ch.code < 0x20 || ch.code == 0x7f) '_' else ch,
            )
        }
        val cleaned = out.toString().trim('.')
        return cleaned.ifEmpty { uniqueName(System.currentTimeMillis()) }
    }

    private fun formatMailbox(
        value: String,
        domain: String,
        fallbackDisplay: String,
        fallbackLocal: String,
    ): String {
        val address = addressFor(value, domain, fallbackLocal)
        val displayValue = value.trim().ifEmpty { fallbackDisplay }
        val display = if (displayValue.all { it.code in 0x20..0x7e }) {
            "\"" + displayValue.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
        } else {
            encodeHeader(displayValue)
        }
        return "$display <$address>"
    }

    private fun addressFor(value: String, domain: String, fallback: String): String {
        val candidate = value.trim().trim('.')
        val local = if (candidate.isNotEmpty() && candidate.length <= 64 &&
            LOCAL_PART.matches(candidate) && !candidate.startsWith(".") && !candidate.endsWith(".")
        ) {
            candidate
        } else {
            fallback
        }
        return "$local@$domain"
    }

    private fun domainFor(raw: String): String {
        val domain = raw.trim().removePrefix("@")
        return if (domain.isNotEmpty() && domain.length <= 253 && DOMAIN.matches(domain)) {
            domain
        } else {
            DEFAULT_SENDER_DOMAIN
        }
    }

    private fun encodeHeader(value: String): String {
        val printable = value.all { it.code in 0x20..0x7e }
        if (printable && !value.contains("=?")) return value
        val encoded = Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))
        return "=?UTF-8?B?$encoded?="
    }

    private fun headerValue(value: String): String =
        value.replace(CONTROL_CHARS, " ")

    private fun formatDate(timestampMs: Long): String {
        val format = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)
        format.timeZone = TimeZone.getDefault()
        return format.format(Date(timestampMs))
    }
}
