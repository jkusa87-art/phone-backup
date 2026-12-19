package pl.paker.phonebackup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipTest {
    private fun tmp(): File = java.nio.file.Files.createTempDirectory("pbk").toFile()

    @Test fun roundTripKeepsPathsAndContent() {
        val d = tmp(); val z = File(d, "k.zip")
        val sink = ZipSink(z)
        sink.open("", "sms.xml").use { it.write("<smses/>".toByteArray()) }
        sink.open("whatsapp/com.whatsapp/Databases", "msgstore.db.crypt14").use { it.write(ByteArray(1000) { i -> i.toByte() }) }
        sink.finish()
        val out = File(d, "out")
        val n = z.inputStream().use { unzipTo(it, out) }
        assertEquals(2, n)
        assertEquals("<smses/>", File(out, "sms.xml").readText())
        assertEquals(1000, File(out, "whatsapp/com.whatsapp/Databases/msgstore.db.crypt14").length())
        assertTrue(FileSource(out).exists("sms.xml"))
    }

    @Test fun zipSlipRejectsArchive() {
        val d = tmp(); val out = File(d, "out")
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            z.putNextEntry(ZipEntry("../evil.txt")); z.write(1); z.closeEntry()
            z.putNextEntry(ZipEntry("ok.txt")); z.write(2); z.closeEntry()
        }
        try { unzipTo(ByteArrayInputStream(bos.toByteArray()), out); fail("unsafe archive accepted") }
        catch (_: java.io.IOException) { }
        assertFalse(File(d, "evil.txt").exists())
        assertFalse(File(out, "ok.txt").exists())
    }

    @Test fun existingDirectoryIsNotDeleted() {
        val d = tmp(); val out = File(d, "out").apply { mkdir() }; val file = File(out, "keep.txt").apply { writeText("keep") }
        try { unzipTo(ByteArrayInputStream(byteArrayOf()), out); fail("existing destination accepted") } catch (_: java.io.IOException) { }
        assertEquals("keep", file.readText())
    }

    @Test fun invalidPaths() {
        for (path in listOf("../x", "/x", "a/../x", "a//b", "C:/x", "a\\b", "a/.", "a/")) assertFalse(path, safeRelative(path))
        assertTrue(safeRelative("whatsapp/com.whatsapp/Databases/file.crypt14"))
    }

    @Test fun smsIdentityIncludesAddressAndFullText() {
        // Aa and BB have identical Java hashCode; they must not be treated as duplicates.
        assertEquals("Aa".hashCode(), "BB".hashCode())
        assertFalse(smsIdentity(123,1,"111","Aa") == smsIdentity(123,1,"111","BB"))
        assertFalse(smsIdentity(123,1,"111","Aa") == smsIdentity(123,1,"222","Aa"))
        assertEquals(smsIdentity(123,1,"111","Aa"), smsIdentity(123,1,"111","Aa"))
    }
}
