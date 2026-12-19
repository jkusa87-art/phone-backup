package pl.paker.phonebackup

import android.content.ContentProviderOperation
import android.content.ContentValues
import android.content.Context
import android.provider.CallLog
import android.provider.Telephony
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.io.File
import java.io.IOException

/** Wczytywanie sms.xml i calls.xml (nasz format = format SMS Backup & Restore). Pomija duplikaty. */
object Restore {
    private fun attr(p: XmlPullParser, n: String): String? = p.getAttributeValue(null, n)?.takeIf { it != "null" }

    /** Stage and validate the entire XML before the first provider write. */
    private fun <T> validated(ctx: Context, input: InputStream, root: String, element: String, action: (InputStream) -> T): T {
        val file = File.createTempFile("restore-", ".xml", ctx.cacheDir)
        try {
            var bytes = 0L
            val limit = 64L * 1024 * 1024
            file.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    bytes += n
                    if (bytes > limit) throw IOException("XML exceeds size limit")
                    out.write(buf, 0, n)
                }
            }
            file.inputStream().use { stream ->
                val p = Xml.newPullParser()
                p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
                p.setInput(stream, "UTF-8")
                var count = 0
                var rootSeen = false
                var expected: Int? = null
                while (true) {
                    val event = p.nextToken()
                    if (event == XmlPullParser.END_DOCUMENT) break
                    if (event == XmlPullParser.DOCDECL) throw IOException("DOCTYPE is not allowed")
                    if (event != XmlPullParser.START_TAG) continue
                    if (p.depth == 1 && p.name == root && !rootSeen) {
                        rootSeen = true
                        val raw = attr(p, "count")
                        expected = raw?.toIntOrNull()
                        if (raw != null && (expected == null || expected !in 0..200_000)) throw IOException("Invalid record count")
                    } else if (p.depth == 2 && p.name == element && rootSeen) {
                        if (++count > 200_000 || p.attributeCount > 64) throw IOException("Too many records or attributes")
                        val date = attr(p, "date")?.toLongOrNull() ?: throw IOException("Invalid record date")
                        val type = attr(p, "type")?.toIntOrNull() ?: throw IOException("Invalid record type")
                        if (date < 0 || type !in (if (element == "sms") 1..6 else 1..7)) throw IOException("Invalid record fields")
                        if (element == "sms" && p.getAttributeValue(null, "body") == null) throw IOException("Missing SMS body")
                        for (i in 0 until p.attributeCount) if (p.getAttributeValue(i).length > 262_144) throw IOException("Oversized attribute")
                    } else throw IOException("Unexpected XML element")
                }
                if (!rootSeen || (expected != null && expected != count)) throw IOException("Incomplete or invalid backup XML")
            }
            return file.inputStream().use(action)
        } finally { file.delete() }
    }

    fun calls(ctx: Context, input: InputStream, tick: (Int) -> Unit): RestoreStats =
        validated(ctx, input, "calls", "call") { callsValidated(ctx, it, tick) }

    fun sms(ctx: Context, input: InputStream, tick: (Int) -> Unit): RestoreStats =
        validated(ctx, input, "smses", "sms") { smsValidated(ctx, it, tick) }

    private fun callsValidated(ctx: Context, input: InputStream, tick: (Int) -> Unit): RestoreStats {
        val cr = ctx.contentResolver
        val existing = HashSet<String>()
        cr.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.DATE, CallLog.Calls.NUMBER, CallLog.Calls.TYPE), null, null, null)?.use {
            while (it.moveToNext()) existing.add("${it.getLong(0)}|${it.getString(1)}|${it.getInt(2)}")
        } ?: throw IOException("Unable to read existing records")
        val p = Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        p.setInput(input, "UTF-8")
        var added = 0
        var skipped = 0
        var unconfirmed = 0
        val ops = ArrayList<ContentProviderOperation>()
        fun flush() {
            if (ops.isEmpty()) return
            try {
                val results = cr.applyBatch("call_log", ops)
                val success = results.count { it.uri != null }
                added += success
                unconfirmed += ops.size - success
            } catch (_: Exception) {
                // A failed batch may have been partly committed; do not retry blindly.
                unconfirmed += ops.size
            }
            ops.clear()
        }
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && p.name == "call") {
                val number = attr(p, "number") ?: ""
                val date = attr(p, "date")?.toLongOrNull() ?: 0L
                val type = attr(p, "type")?.toIntOrNull() ?: 1
                if (!existing.add("$date|$number|$type")) {
                    skipped++
                } else {
                    val name = attr(p, "contact_name")?.takeIf { it != "(Unknown)" }
                    val b = ContentProviderOperation.newInsert(CallLog.Calls.CONTENT_URI)
                        .withValue(CallLog.Calls.NUMBER, number)
                        .withValue(CallLog.Calls.DATE, date)
                        .withValue(CallLog.Calls.DURATION, attr(p, "duration")?.toLongOrNull() ?: 0L)
                        .withValue(CallLog.Calls.TYPE, type)
                        .withValue(CallLog.Calls.NUMBER_PRESENTATION, attr(p, "presentation")?.toIntOrNull() ?: 1)
                        .withValue(CallLog.Calls.NEW, 0)
                    if (name != null) b.withValue(CallLog.Calls.CACHED_NAME, name)
                    ops.add(b.build())
                    if (ops.size >= 200) { flush(); tick(added + skipped + unconfirmed) }
                }
            }
            ev = p.next()
        }
        flush()
        return RestoreStats(added, skipped, unconfirmed)
    }

    private fun smsValidated(ctx: Context, input: InputStream, tick: (Int) -> Unit): RestoreStats {
        val cr = ctx.contentResolver
        val existing = HashSet<String>()
        cr.query(Telephony.Sms.CONTENT_URI, arrayOf("date", "type", "body", "address"), null, null, null)?.use {
            while (it.moveToNext()) existing.add(smsIdentity(it.getLong(0), it.getInt(1), it.getString(3) ?: "", it.getString(2) ?: ""))
        } ?: throw IOException("Unable to read existing records")
        val p = Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        p.setInput(input, "UTF-8")
        var added = 0
        var skipped = 0
        var unconfirmed = 0
        val ops = ArrayList<ContentProviderOperation>()
        fun flush() {
            if (ops.isEmpty()) return
            try {
                val results = cr.applyBatch("sms", ops)
                val success = results.count { it.uri != null }
                added += success
                unconfirmed += ops.size - success
            } catch (_: Exception) {
                // A failed batch may have been partly committed; do not retry blindly.
                unconfirmed += ops.size
            }
            ops.clear()
        }
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && p.name == "sms") {
                val body = p.getAttributeValue(null, "body") ?: ""
                val date = attr(p, "date")?.toLongOrNull() ?: 0L
                val type = attr(p, "type")?.toIntOrNull() ?: 1
                if (!existing.add(smsIdentity(date, type, attr(p, "address") ?: "", body))) {
                    skipped++
                } else {
                    val b = ContentProviderOperation.newInsert(Telephony.Sms.CONTENT_URI)
                        .withValue("address", attr(p, "address") ?: "")
                        .withValue("date", date)
                        .withValue("date_sent", attr(p, "date_sent")?.toLongOrNull() ?: 0L)
                        .withValue("type", type)
                        .withValue("body", body)
                        .withValue("read", attr(p, "read")?.toIntOrNull() ?: 1)
                        .withValue("status", attr(p, "status")?.toIntOrNull() ?: -1)
                        .withValue("locked", attr(p, "locked")?.toIntOrNull() ?: 0)
                    attr(p, "protocol")?.toIntOrNull()?.let { b.withValue("protocol", it) }
                    attr(p, "subject")?.let { b.withValue("subject", it) }
                    attr(p, "service_center")?.let { b.withValue("service_center", it) }
                    ops.add(b.build())
                    if (ops.size >= 200) { flush(); tick(added + skipped + unconfirmed) }
                }
            }
            ev = p.next()
        }
        flush()
        return RestoreStats(added, skipped, unconfirmed)
    }
}
