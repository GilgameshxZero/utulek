package com.gilgamesh.sms2maildir

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaildirTest {
    @Test
    fun buildMessageWritesHeadersAndCrLfBody() {
        val ts = 1798310079000L
        val message = Maildir.buildMessage(
            senderRaw = "+15559876543",
            body = "line one\nline two",
            timestampMs = ts,
            toAddress = "inbox@example.test",
        ).toString(Charsets.UTF_8)
        assertTrue(message.contains("From: \"+15559876543\" <+15559876543@sms.local>\r\n"))
        assertTrue(message.contains("To: inbox@example.test\r\n"))
        assertTrue(message.contains("Subject: SMS from +15559876543\r\n"))
        assertTrue(message.contains("Message-ID: <1798310079000."))
        assertTrue(message.contains("X-SMS-Sender: +15559876543\r\n"))
        assertTrue(message.contains("\r\n\r\nline one\r\nline two"))
        assertFalse(message.contains("\n\nline one\nline two"))
    }

    @Test
    fun buildMessageSanitizesSenderAddressAndEncodesUnicode() {
        val message = Maildir.buildMessage(
            senderRaw = "Alice Smith",
            body = "héllo",
            timestampMs = 1000L,
            toAddress = "",
        ).toString(Charsets.UTF_8)
        assertTrue(message.contains("From: \"Alice Smith\" <sms@sms.local>\r\n"))
        assertTrue(message.contains("To: sms2maildir@localhost\r\n"))
        assertTrue(message.contains("X-SMS-Sender: Alice Smith\r\n"))
        assertTrue(message.contains("\r\n\r\nhéllo"))
    }

    @Test
    fun buildMessageUsesConfiguredSenderDomain() {
        val message = Maildir.buildMessage(
            senderRaw = "+15559876543",
            body = "hi",
            timestampMs = 1000L,
            toAddress = "inbox@example.test",
            senderDomain = "sms.gilgamesh.cc",
        ).toString(Charsets.UTF_8)
        assertTrue(message.contains("From: \"+15559876543\" <+15559876543@sms.gilgamesh.cc>\r\n"))
    }

    @Test
    fun buildMessageFallsBackForInvalidSenderDomain() {
        val message = Maildir.buildMessage(
            senderRaw = "5551234",
            body = "hi",
            timestampMs = 1000L,
            toAddress = "inbox@example.test",
            senderDomain = "bad domain!",
        ).toString(Charsets.UTF_8)
        assertTrue(message.contains("From: \"5551234\" <5551234@sms.local>\r\n"))
    }

    @Test
    fun deliverCreatesMaildirAndMovesMessageFromTmpToNew() {
        val root = Files.createTempDirectory("sms2maildir-test").toFile()
        val ts = 1798310079000L
        val bytes = "Subject: test\r\n\r\nbody".toByteArray()
        val result = Maildir.deliver(root.absolutePath, bytes, ts)
        assertTrue(result.error ?: "", result.ok)
        assertTrue(File(root, "tmp").isDirectory)
        assertTrue(File(root, "cur").isDirectory)
        assertTrue(File(root, "new").isDirectory)
        assertEquals(0, File(root, "tmp").listFiles()?.size ?: 0)
        val files = File(root, "new").listFiles()?.filter { it.isFile }.orEmpty()
        assertEquals(1, files.size)
        assertTrue(files[0].name.startsWith("1798310079."))
        assertEquals(bytes.toList(), files[0].readBytes().toList())
    }

    @Test
    fun deliverFailsWhenTargetIsNotDirectory() {
        val file = Files.createTempFile("sms2maildir-file", ".tmp").toFile()
        val result = Maildir.deliver(File(file, "inbox.maildir").absolutePath, byteArrayOf(1), 1000L)
        assertFalse(result.ok)
        assertTrue(result.error != null)
        file.delete()
    }

    @Test
    fun testWriteCreatesDirsAndLeavesNoProbe() {
        val root = Files.createTempDirectory("sms2maildir-tw").toFile()
        val target = File(root, "inbox.maildir")
        val result = Maildir.testWrite(target.absolutePath)
        assertTrue(result.error ?: "", result.ok)
        assertTrue(File(target, "new").isDirectory)
        assertEquals(0, File(target, "tmp").listFiles()?.size ?: 0)
    }

    @Test
    fun uniqueNamesAreUniqueAndSafe() {
        val a = Maildir.uniqueName(1798310079000L)
        val b = Maildir.uniqueName(1798310079000L)
        assertNotEquals(a, b)
        assertTrue(a.startsWith("1798310079."))
        assertFalse(a.contains('/'))
        assertFalse(a.contains('\\'))
    }
}
