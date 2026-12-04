package com.alandaitch.wiflash

import kotlin.math.abs
import kotlin.math.min

/** Texto leído con su posición. El origen está arriba a la izquierda. */
data class TextFragment(
    val text: String,
    val left: Float,
    val midY: Float,
    val height: Float,
)

/** Une los fragmentos que comparten renglón. Devuelve los renglones en orden de lectura. */
object TextRows {
    fun join(fragments: List<TextFragment>): List<String> {
        val rows = mutableListOf<MutableList<TextFragment>>()
        val clean = fragments
            .map { it.copy(text = it.text.trim()) }
            .filter { it.text.isNotEmpty() }
            .sortedBy { it.midY }
        for (fragment in clean) {
            val row = rows.firstOrNull { row ->
                abs(row[0].midY - fragment.midY) < min(row[0].height, fragment.height) / 2
            }
            if (row != null) row.add(fragment) else rows.add(mutableListOf(fragment))
        }
        return rows.map { row -> row.sortedBy { it.left }.joinToString(" ") { it.text } }
    }
}
