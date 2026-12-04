package com.alandaitch.wiflash.ui

import android.graphics.Bitmap
import androidx.annotation.StringRes
import com.alandaitch.wiflash.AiStatus
import com.alandaitch.wiflash.ReadingEngine
import com.alandaitch.wiflash.WiFiCredentials

/** Fases de la pantalla: cámara, lectura, revisión, conexión y listo. */
enum class Phase { CAMERA, READING, REVIEW, CONNECTING, CONNECTED }

/** Permiso de cámara. UNKNOWN mientras el sistema pregunta. */
enum class CameraPermission { UNKNOWN, GRANTED, DENIED }

/** Red detectada en vivo, antes de sacar la foto. */
data class Suggestion(
    val credentials: WiFiCredentials,
    val engine: ReadingEngine,
    val frame: Bitmap,
)

/** Acción extra junto a un aviso. */
enum class NoticeAction { OPEN_WIFI_SETTINGS }

/** Aviso para el usuario. Guarda el recurso de texto para respetar el idioma. */
data class Notice(
    @param:StringRes val text: Int,
    val action: NoticeAction? = null,
)

/** Progreso de la descarga de Gemini Nano. */
sealed interface AiDownload {
    /** [fraction] vale null mientras el sistema no informa el tamaño. */
    data class Running(val fraction: Float?) : AiDownload

    data object Failed : AiDownload
}

/**
 * Estado y acciones que la pantalla necesita.
 * La app usa AppModel. La build de debug usa datos de ejemplo para las capturas.
 */
interface WiflashUi {
    val phase: Phase
    val photo: Bitmap?
    var ssid: String
    var password: String
    val engine: ReadingEngine?
    val notice: Notice?
    val suggestion: Suggestion?
    val cameraPermission: CameraPermission
    val canAskCamera: Boolean
    val aiStatus: AiStatus
    val aiDownload: AiDownload?

    fun shoot()
    fun acceptSuggestion()
    fun connect()
    fun retake()
    fun startAiDownload()
}
