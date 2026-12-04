package com.alandaitch.wiflash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Une renglones del OCR y lee la respuesta JSON de Gemini Nano. */
class TextAndModelTest {
    @Test
    fun joinsFragmentsOnTheSameRow() {
        val rows = TextRows.join(
            listOf(
                TextFragment("Clave:", left = 300f, midY = 100f, height = 40f),
                TextFragment("Red: Oficina 5G", left = 10f, midY = 105f, height = 40f),
                TextFragment("oficina2026", left = 12f, midY = 180f, height = 40f),
            ),
        )
        assertEquals(listOf("Red: Oficina 5G Clave:", "oficina2026"), rows)
    }

    @Test
    fun ordersRowsTopToBottomAndDropsBlanks() {
        val rows = TextRows.join(
            listOf(
                TextFragment("Clave: mate2024!", left = 0f, midY = 300f, height = 50f),
                TextFragment("   ", left = 0f, midY = 200f, height = 50f),
                TextFragment(" WiFi: CasaPerez ", left = 0f, midY = 100f, height = 50f),
            ),
        )
        assertEquals(listOf("WiFi: CasaPerez", "Clave: mate2024!"), rows)
    }

    @Test
    fun readsModelJson() {
        assertEquals(
            WiFiCredentials("CasaPerez", "mate2024!"),
            GeminiNanoModel.parse("""```json
                {"ssid": " CasaPerez ", "password": "mate2024!"}
                ```"""),
        )
    }

    @Test
    fun modelAnswerWithoutPassword() {
        assertEquals(WiFiCredentials("Biblioteca", ""), GeminiNanoModel.parse("""{"ssid":"Biblioteca","password":null}"""))
        assertEquals(WiFiCredentials("Biblioteca", ""), GeminiNanoModel.parse("""{"ssid":"Biblioteca"}"""))
    }

    @Test
    fun invalidModelAnswerReturnsNull() {
        assertNull(GeminiNanoModel.parse(null))
        assertNull(GeminiNanoModel.parse("I can't read it"))
        assertNull(GeminiNanoModel.parse("""{"ssid": "", "password": "x"}"""))
        assertNull(GeminiNanoModel.parse("""{"ssid": "A", """))
    }

    @Test
    fun promptMatchesIos() {
        assertEquals("OCR text from the note, one line per row:\na\nb", GeminiNanoModel.prompt(listOf("a", "b")))
        assertEquals("OCR text from the note, one line per row:\n(no text detected)", GeminiNanoModel.prompt(emptyList()))
        assertTrue(GeminiNanoModel.INSTRUCTIONS.startsWith("You read OCR text from a photo of a note"))
    }
}
