package com.alandaitch.wiflash

import android.graphics.Bitmap

/** Interpreta el texto leído y devuelve la red y la contraseña. */
interface CredentialModel {
    val engine: ReadingEngine

    /** Devuelve null si no encontró una red. */
    suspend fun extract(lines: List<String>, image: Bitmap?): WiFiCredentials?
}

/** Implementación por reglas. Funciona en cualquier teléfono. */
object RulesModel : CredentialModel {
    override val engine = ReadingEngine.BASIC

    override suspend fun extract(lines: List<String>, image: Bitmap?): WiFiCredentials? =
        HeuristicParser.parse(lines)
}

/** Usa la IA si está lista. Si no responde, usa las reglas. */
class CredentialExtractor(
    private val ai: GeminiNanoModel,
    private val rules: CredentialModel = RulesModel,
) {
    suspend fun extract(lines: List<String>, image: Bitmap?): Pair<WiFiCredentials, ReadingEngine>? {
        if (ai.isReady()) {
            ai.extract(lines, image)?.let { return it to ai.engine }
        }
        return rules.extract(lines, image)?.let { it to rules.engine }
    }
}
