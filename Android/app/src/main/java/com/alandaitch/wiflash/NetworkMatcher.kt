package com.alandaitch.wiflash

import java.text.Normalizer
import java.util.Locale

/**
 * Busca entre las redes cercanas la que corresponde al nombre leído o escrito.
 * Android conecta solo con el nombre exacto. Si el cartel dice "casa perez" y la red es "Casa Perez",
 * hay que usar el nombre real de la red.
 *
 * Orden: nombre exacto, sin mayúsculas, sin acentos ni espacios de más, y por último
 * sin espacios, guiones, guiones bajos ni puntos. En cada paso gana la red con mejor señal.
 */
object NetworkMatcher {
    /** Una red vista en el escaneo. [level] es la señal en dBm: más alto es mejor. */
    data class Nearby(val ssid: String, val level: Int)

    /** Devuelve el nombre real de la red que coincide, o null si ninguna coincide. */
    fun find(wanted: String, networks: List<Nearby>): String? {
        if (wanted.isBlank()) return null
        val visible = networks.filter { it.ssid.isNotEmpty() }
        val steps: List<(String) -> Boolean> = listOf(
            { it == wanted },
            { it.trim() == wanted.trim() },
            { it.trim().equals(wanted.trim(), ignoreCase = true) },
            { normalize(it) == normalize(wanted) },
            { loose(it).isNotEmpty() && loose(it) == loose(wanted) },
        )
        for (step in steps) {
            val match = visible.filter { step(it.ssid) }.maxByOrNull { it.level }
            if (match != null) return match.ssid
        }
        return null
    }

    /** Sin mayúsculas, sin acentos y con los espacios de más recortados. */
    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFKD)
            .replace(MARKS, "")
            .lowercase(Locale.ROOT)
            .trim()
            .replace(SPACES, " ")

    /** Como [normalize], pero ignora espacios, guiones, guiones bajos y puntos. */
    fun loose(text: String): String = normalize(text).replace(SEPARATORS, "")

    private val MARKS = Regex("\\p{Mn}+")
    private val SPACES = Regex("\\s+")
    private val SEPARATORS = Regex("[\\s_\\-.·]+")
}
