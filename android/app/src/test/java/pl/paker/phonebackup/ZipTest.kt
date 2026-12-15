package pl.paker.phonebackup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test fun zipSlipEntriesAreSkipped() {
        val d = tmp(); val out = File(d, "out")
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            z.putNextEntry(ZipEntry("../evil.txt")); z.write(1); z.closeEntry()
            z.putNextEntry(ZipEntry("ok.txt")); z.write(2); z.closeEntry()
        }
        val n = unzipTo(ByteArrayInputStream(bos.toByteArray()), out)
        assertEquals(1, n)
        assertFalse(File(d, "evil.txt").exists())
        assertTrue(File(out, "ok.txt").exists())
    }
}
