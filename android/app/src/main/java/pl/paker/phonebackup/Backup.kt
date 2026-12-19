package pl.paker.phonebackup

import android.content.Context
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Telephony
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Eksport do formatow zgodnych z popularna aplikacja "SMS Backup & Restore" (sms.xml, calls.xml)
 * oraz do standardowego pliku kontaktow vCard (contacts.vcf).
 */
object Backup {
    private val readableFormat = ThreadLocal.withInitial { SimpleDateFormat("MMM d, yyyy h:mm:ss a", Locale.US) }
    private fun readable(date: Long) = readableFormat.get()!!.format(Date(date))

    fun contacts(ctx: Context, out: OutputStream, tick: (Int) -> Unit): Int {
        val cr = ctx.contentResolver
        val keys = ArrayList<String>()
        (cr.query(ContactsContract.Contacts.CONTENT_URI, arrayOf(ContactsContract.Contacts.LOOKUP_KEY), null, null, null)
            ?: throw java.io.IOException("Cannot read contacts")).use {
            while (it.moveToNext()) it.getString(0)?.let { k -> keys.add(k) }
        }
        var done = 0
        for (key in keys) {
            val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_VCARD_URI, Uri.encode(key))
            val afd = cr.openAssetFileDescriptor(uri, "r") ?: throw java.io.IOException("Cannot export contact")
            afd.use { it.createInputStream().use { input -> if (input.copyTo(out) == 0L) throw java.io.IOException("Empty vCard") } }
            done++
            tick(done)
        }
        out.flush()
        return done
    }

    private class NameCache(val ctx: Context) {
        private val map = HashMap<String, String>()
        fun name(number: String?): String {
            if (number.isNullOrBlank()) return "(Unknown)"
            return map.getOrPut(number) {
                try {
                    val u = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
                    ctx.contentResolver.query(u, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    } ?: "(Unknown)"
                } catch (_: Exception) {
                    "(Unknown)"
                }
            }
        }
    }

    fun calls(ctx: Context, out: OutputStream, tick: (Int) -> Unit): Int {
        val cr = ctx.contentResolver
        val w = out.bufferedWriter(Charsets.UTF_8)
        val total = cr.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls._ID), null, null, null)?.use { it.count } ?: throw java.io.IOException("Cannot count calls")
        w.write("<?xml version='1.0' encoding='UTF-8' standalone='yes' ?>\n")
        w.write("<?xml-stylesheet type=\"text/xsl\" href=\"calls.xsl\"?>\n")
        w.write("<calls count=\"$total\" backup_set=\"${java.util.UUID.randomUUID()}\" backup_date=\"${System.currentTimeMillis()}\" type=\"full\">\n")
        var n = 0
        cr.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(
                CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.TYPE,
                CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER_PRESENTATION
            ),
            null, null, CallLog.Calls.DATE + " ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                val date = c.getLong(1)
                val name = c.getString(4).let { if (it.isNullOrBlank()) "(Unknown)" else it }
                w.write(
                    "  <call number=\"${xmlEsc(c.getString(0) ?: "")}\" duration=\"${c.getLong(2)}\" date=\"$date\" " +
                        "type=\"${c.getInt(3)}\" presentation=\"${c.getInt(5)}\" subscription_id=\"-1\" " +
                        "readable_date=\"${xmlEsc(readable(date))}\" contact_name=\"${xmlEsc(name)}\" />\n"
                )
                n++
                if (n % 500 == 0) tick(n)
            }
        } ?: throw java.io.IOException("Cannot read calls")
        w.write("</calls>\n")
        w.flush()
        if (n != total) throw java.io.IOException("Call count changed during backup; repeat the backup")
        return n
    }

    fun sms(ctx: Context, out: OutputStream, tick: (Int) -> Unit): Int {
        val cr = ctx.contentResolver
        val names = NameCache(ctx)
        val total = cr.query(Telephony.Sms.CONTENT_URI, arrayOf("_id"), null, null, null)?.use { it.count } ?: throw java.io.IOException("Cannot count SMS")
        val w = out.bufferedWriter(Charsets.UTF_8)
        w.write("<?xml version='1.0' encoding='UTF-8' standalone='yes' ?>\n")
        w.write("<?xml-stylesheet type=\"text/xsl\" href=\"sms.xsl\"?>\n")
        w.write("<smses count=\"$total\" backup_set=\"${java.util.UUID.randomUUID()}\" backup_date=\"${System.currentTimeMillis()}\" type=\"full\">\n")
        var n = 0
        cr.query(
            Telephony.Sms.CONTENT_URI,
            arrayOf("address", "date", "date_sent", "type", "body", "read", "status", "protocol", "subject", "service_center", "locked"),
            null, null, "date ASC"
        )?.use { c ->
            while (c.moveToNext()) {
                val addr = c.getString(0)
                val date = c.getLong(1)
                fun s(i: Int) = if (c.isNull(i)) "null" else xmlEsc(c.getString(i))
                w.write(
                    "  <sms protocol=\"${s(7)}\" address=\"${xmlEsc(addr ?: "")}\" date=\"$date\" type=\"${c.getInt(3)}\" " +
                        "subject=\"${s(8)}\" body=\"${xmlEsc(c.getString(4) ?: "")}\" toa=\"null\" sc_toa=\"null\" " +
                        "service_center=\"${s(9)}\" read=\"${c.getInt(5)}\" status=\"${c.getInt(6)}\" locked=\"${c.getInt(10)}\" " +
                        "date_sent=\"${c.getLong(2)}\" sub_id=\"-1\" readable_date=\"${xmlEsc(readable(date))}\" " +
                        "contact_name=\"${xmlEsc(names.name(addr))}\" />\n"
                )
                n++
                if (n % 500 == 0) tick(n)
            }
        } ?: throw java.io.IOException("Cannot read SMS")
        w.write("</smses>\n")
        w.flush()
        if (n != total) throw java.io.IOException("SMS count changed during backup; repeat the backup")
        return n
    }
}
