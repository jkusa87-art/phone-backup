package pl.paker.phonebackup

import org.junit.Assert.assertEquals
import org.junit.Test
import javax.xml.parsers.DocumentBuilderFactory

class XmlTest {
    private fun roundtrip(s: String): String {
        val xml = "<?xml version='1.0' encoding='UTF-8'?><smses><sms body=\"${xmlEsc(s)}\" /></smses>"
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream(Charsets.UTF_8))
        return doc.getElementsByTagName("sms").item(0).attributes.getNamedItem("body").nodeValue
    }

    @Test fun plain() = assertEquals("Zażółć gęślą jaźń", roundtrip("Zażółć gęślą jaźń"))
    @Test fun specials() = assertEquals("a<b>&\"c\"'d'", roundtrip("a<b>&\"c\"'d'"))
    @Test fun emoji() = assertEquals("Hej 😀 👍!", roundtrip("Hej 😀 👍!"))
    @Test fun newlines() = assertEquals("l1\nl2\tx\r", roundtrip("l1\nl2\tx\r"))
    @Test fun controlAndLoneSurrogateDropped() = assertEquals("ab", roundtrip("a\u0001\uD83Db"))
    @Test fun nullIsNullString() = assertEquals("null", xmlEsc(null))
}
