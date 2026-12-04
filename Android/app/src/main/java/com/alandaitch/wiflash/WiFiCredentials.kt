package com.alandaitch.wiflash

/** Red y contraseña leídas de una foto. */
data class WiFiCredentials(
    val ssid: String,
    val password: String,
)

/** Motor que interpretó la foto. */
enum class ReadingEngine {
    /** Gemini Nano, la IA del teléfono. */
    AI,

    /** Reglas fijas, sin IA. */
    BASIC,
}
