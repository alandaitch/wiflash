package com.alandaitch.wiflash

/**
 * Caracteres que se confunden al leer una clave, sobre todo escrita a mano: 0/O, 1/l/I, 5/S, 8/B, 2/Z.
 * La app solo los resalta para que el usuario los revise. Nunca los corrige sola.
 * No usa Android. Por eso se prueba con tests JVM.
 */
object AmbiguousChars {
    /** Solo mayúsculas en S, Z y O: la s, la z y la o minúsculas se confunden poco y llenarían la clave de marcas. */
    private val ambiguous = setOf('0', 'O', '1', 'l', 'I', '|', '5', 'S', '8', 'B', '2', 'Z')

    fun isAmbiguous(char: Char): Boolean = char in ambiguous

    /** Posiciones de los caracteres dudosos de [text]. */
    fun indices(text: String): List<Int> = text.indices.filter { isAmbiguous(text[it]) }

    fun hasAny(text: String): Boolean = text.any(::isAmbiguous)
}
