package pl.paker.phonebackup

import android.content.ContentProviderOperation
import android.content.ContentValues
import android.content.Context
import android.provider.CallLog
import android.provider.Telephony
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream

/** Wczytywanie sms.xml i calls.xml (nasz format = format SMS Backup & Restore). Pomija duplikaty. */
object Restore {
    private fun attr(p: XmlPullParser, n: String): String? = p.getAttributeValue(null, n)?.takeIf { it != "null" }

    fun calls(ctx: Context, input: InputStream, tick: (Int) -> Unit): Pair<Int, Int> {
        val cr = ctx.contentResolver
        val existing = HashSet<String>()
        cr.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.DATE, CallLog.Calls.NUMBER, CallLog.Calls.TYPE), null, null, null)?.use {
            while (it.moveToNext()) existing.add("${it.getLong(0)}|${it.getString(1)}|${it.getInt(2)}")
        }
        val p = Xml.newPullParser()
        p.setInput(input, "UTF-8")
        var added = 0
        var skipped = 0
        val ops = ArrayList<ContentProviderOperation>()
        fun flush() {
            if (ops.isEmpty()) return
            try {
                cr.applyBatch("call_log", ops)
            } catch (_: Exception) {
                for (op in ops) try { cr.applyBatch("call_log", arrayListOf(op)) } catch (_: Exception) { added-- }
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
                    added++
                    if (ops.size >= 200) { flush(); tick(added + skipped) }
                }
            }
            ev = p.next()
        }
        flush()
        return added to skipped
    }

    fun sms(ctx: Context, input: InputStream, tick: (Int) -> Unit): Pair<Int, Int> {
        val cr = ctx.contentResolver
        val existing = HashSet<String>()
        cr.query(Telephony.Sms.CONTENT_URI, arrayOf("date", "type", "body"), null, null, null)?.use {
            while (it.moveToNext()) existing.add("${it.getLong(0)}|${it.getInt(1)}|${(it.getString(2) ?: "").hashCode()}")
        }
        val p = Xml.newPullParser()
        p.setInput(input, "UTF-8")
        var added = 0
        var skipped = 0
        val ops = ArrayList<ContentProviderOperation>()
        fun flush() {
            if (ops.isEmpty()) return
            try {
                cr.applyBatch("sms", ops)
            } catch (_: Exception) {
                for (op in ops) try { cr.applyBatch("sms", arrayListOf(op)) } catch (_: Exception) { added-- }
            }
            ops.clear()
        }
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && p.name == "sms") {
                val body = p.getAttributeValue(null, "body") ?: ""
                val date = attr(p, "date")?.toLongOrNull() ?: 0L
                val type = attr(p, "type")?.toIntOrNull() ?: 1
                if (!existing.add("$date|$type|${body.hashCode()}")) {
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
                    added++
                    if (ops.size >= 200) { flush(); tick(added + skipped) }
                }
            }
            ev = p.next()
        }
        flush()
        return added to skipped
    }
}
