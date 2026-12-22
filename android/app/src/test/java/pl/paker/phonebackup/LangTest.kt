package pl.paker.phonebackup

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LangTest {
    @After fun back() = Lang.choose(null)

    @Test fun everyRowHasAllLanguagesAndKeepsPlaceholders() {
        for ((en, row) in Lang.table) {
            assertEquals(en, 12, row.size)
            for (s in row) { assertTrue(en, s.isNotBlank()); for (i in 0..2) assertEquals(en, "{$i}" in en, "{$i}" in s) }
        }
    }

    @Test fun languageAndNumbers() {
        Lang.choose("de"); assertEquals("Geladen (7 Dateien).", tr("Wczytano ({0} plików).", "Loaded ({0} files).", 7))
        Lang.choose("pl"); assertEquals("Wczytano (7 plików).", tr("Wczytano ({0} plików).", "Loaded ({0} files).", 7))
        Lang.choose("xx"); assertTrue(Lang.code() in Lang.NAMES.map { it.first })
    }
}
