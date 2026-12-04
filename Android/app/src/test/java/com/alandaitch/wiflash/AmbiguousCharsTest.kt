package com.alandaitch.wiflash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AmbiguousCharsTest {
    @Test
    fun findsConfusableCharacters() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6), AmbiguousChars.indices("0O1lI5S"))
        assertEquals(listOf(0, 1, 2, 3), AmbiguousChars.indices("8B2Z"))
    }

    @Test
    fun ignoresClearCharacters() {
        assertFalse(AmbiguousChars.hasAny("mate#7!"))
        assertFalse(AmbiguousChars.hasAny("casa"))
        assertEquals(emptyList<Int>(), AmbiguousChars.indices(""))
    }

    @Test
    fun marksOnlyTheDoubtfulPositions() {
        assertTrue(AmbiguousChars.hasAny("casa1234"))
        assertEquals(listOf(4, 5), AmbiguousChars.indices("casa1234"))
    }

    /**
     * Los avisos de los 6 idiomas nombran justo los caracteres que se resaltan.
     * Reporte de José (1.1): se resaltaban los 5 pero el aviso solo hablaba de 0/O y 1/l.
     * "|" no se nombra: se ve igual que la l.
     */
    @Test
    fun hintsNameExactlyTheHighlightedCharacters() {
        val res = File("src/main/res")
        val files = res.listFiles { f -> f.name.startsWith("values") }!!
            .map { File(it, "strings.xml") }
            .filter { it.exists() }
        assertEquals(6, files.size)
        val expected = "0O1lI5S8B2Z".toSet()
        for (file in files) {
            val xml = file.readText()
            for (name in listOf("ambiguous_hint", "error_not_joined_ambiguous")) {
                val text = Regex("""<string name="$name">([^<]*)</string>""").find(xml)!!.groupValues[1]
                val listed = Regex("""\(([^)]*)\)""").find(text)!!.groupValues[1]
                val chars = listed.filter { it != ',' && it != '/' && !it.isWhitespace() }.toSet()
                assertEquals("$name en ${file.parentFile.name}", expected, chars)
                chars.forEach { assertTrue("$it en ${file.parentFile.name}", AmbiguousChars.isAmbiguous(it)) }
            }
        }
    }
}
