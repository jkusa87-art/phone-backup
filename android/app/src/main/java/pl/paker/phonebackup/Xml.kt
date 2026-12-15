package pl.paker.phonebackup

/** Zapis tekstu do atrybutu XML: znaki spoza BMP jako &#N;, znaki sterujace pomijane. */
fun xmlEsc(s: String?): String {
    if (s == null) return "null"
    val sb = StringBuilder(s.length + 16)
    var i = 0
    while (i < s.length) {
        val cp = s.codePointAt(i)
        i += Character.charCount(cp)
        when {
            cp == '&'.code -> sb.append("&amp;")
            cp == '<'.code -> sb.append("&lt;")
            cp == '>'.code -> sb.append("&gt;")
            cp == '"'.code -> sb.append("&quot;")
            cp == '\''.code -> sb.append("&apos;")
            cp == 10 -> sb.append("&#10;")
            cp == 13 -> sb.append("&#13;")
            cp == 9 -> sb.append("&#9;")
            cp < 0x20 -> {}
            cp in 0xD800..0xDFFF -> {}
            cp == 0xFFFE || cp == 0xFFFF -> {}
            cp > 0xFFFF -> sb.append("&#").append(cp).append(';')
            else -> sb.appendCodePoint(cp)
        }
    }
    return sb.toString()
}
