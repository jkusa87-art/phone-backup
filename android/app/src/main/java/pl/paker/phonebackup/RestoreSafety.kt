package pl.paker.phonebackup

import java.security.MessageDigest

/** Exact record identity includes correspondent and body; no 32-bit hashCode collisions. */
fun smsIdentity(date: Long, type: Int, address: String, body: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    fun part(s: String) {
        val b = s.toByteArray(Charsets.UTF_8)
        digest.update(java.nio.ByteBuffer.allocate(4).putInt(b.size).array())
        digest.update(b)
    }
    part(date.toString()); part(type.toString()); part(address); part(body)
    return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

data class RestoreStats(val added: Int, val duplicates: Int, val unconfirmed: Int)
