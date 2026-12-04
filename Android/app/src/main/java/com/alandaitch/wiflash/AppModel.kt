package com.alandaitch.wiflash

import android.app.Application
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alandaitch.wiflash.ui.AiDownload
import com.alandaitch.wiflash.ui.CameraPermission
import com.alandaitch.wiflash.ui.Notice
import com.alandaitch.wiflash.ui.Phase
import com.alandaitch.wiflash.ui.Suggestion
import com.alandaitch.wiflash.ui.WiflashUi
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.vision.common.InputImage
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Estado de la app: cámara, lectura, revisión y conexión. */
class AppModel(app: Application) : AndroidViewModel(app), WiflashUi {
    override var phase by mutableStateOf(Phase.CAMERA)
        private set
    override var photo by mutableStateOf<Bitmap?>(null)
        private set
    override var ssid by mutableStateOf("")
    override var password by mutableStateOf("")
    override var engine by mutableStateOf<ReadingEngine?>(null)
        private set
    override var notice by mutableStateOf<Notice?>(null)
        private set
    override var suggestion by mutableStateOf<Suggestion?>(null)
        private set
    override var cameraPermission by mutableStateOf(CameraPermission.UNKNOWN)
    override var canAskCamera by mutableStateOf(true)
    override var aiStatus by mutableStateOf(AiStatus.UNSUPPORTED)
        private set
    override var aiDownload by mutableStateOf<AiDownload?>(null)
        private set

    /** Evita pedir el permiso de cámara más de una vez sola por sesión. */
    var cameraAsked = false

    val camera = Camera(app)
    val connector = WiFiConnector(app)
    private val nano = GeminiNanoModel()
    private val extractor = CredentialExtractor(nano)
    private val scanner = LiveScanner()
    private var refining = false
    private var download: Job? = null

    /** La cámara queda prendida en la fase de cámara y hasta tener la foto. */
    val cameraActive: Boolean
        get() = cameraPermission == CameraPermission.GRANTED &&
            (phase == Phase.CAMERA || (phase == Phase.READING && photo == null))

    init {
        camera.onFrame = scanner::process
        scanner.onDetect = { lines, frame -> viewModelScope.launch { offer(lines, frame) } }
        scanner.onLost = { suggestion = null }
    }

    /** Actualiza el estado de la IA cuando la app queda en pantalla. */
    fun resume() {
        viewModelScope.launch {
            refreshAi()
            if (phase == Phase.CAMERA) nano.prepare()
        }
    }

    /** Conserva la tarjeta mientras el usuario está en el panel de WiFi. */
    var keepState = false

    /** Momento en que la app pasó a segundo plano con datos sin conectar. */
    private var backgroundSince: Long? = null

    /**
     * Al salir de la app, vuelve a la cámara solo si no hay nada que perder.
     * Conserva la foto y la clave corregida en la lectura y la revisión. Respeta el diálogo y el panel de WiFi.
     */
    fun background() {
        if (phase == Phase.CONNECTING || keepState) return
        when (phase) {
            Phase.READING, Phase.REVIEW -> backgroundSince = SystemClock.elapsedRealtime()
            else -> reset()
        }
    }

    /** Al volver, descarta la revisión si pasaron más de [STALE_AFTER_MILLIS] afuera. */
    fun foreground() {
        val since = backgroundSince ?: return
        backgroundSince = null
        val stale = SystemClock.elapsedRealtime() - since >= STALE_AFTER_MILLIS
        if (stale && phase != Phase.CONNECTING) reset()
    }

    /** Avisa que la cámara no arrancó. */
    fun cameraFailed() {
        notice = Notice(R.string.camera_unavailable)
    }

    /** Refina la detección en vivo con la IA y la ofrece. */
    private suspend fun offer(lines: List<String>, frame: Bitmap) {
        if (phase != Phase.CAMERA || refining) return
        refining = true
        try {
            val result = extractor.extract(lines, frame)
            if (phase != Phase.CAMERA || result == null) return
            suggestion = Suggestion(result.first, result.second, frame)
        } finally {
            refining = false
        }
    }

    /** Conecta con la red detectada en vivo. Si falla, deja los datos para corregir. */
    override fun acceptSuggestion() {
        val found = suggestion ?: return
        if (phase != Phase.CAMERA) return
        suggestion = null
        photo = found.frame
        ssid = found.credentials.ssid
        password = found.credentials.password
        engine = found.engine
        connect()
    }

    override fun shoot() {
        if (phase != Phase.CAMERA) return
        phase = Phase.READING
        notice = null
        suggestion = null
        viewModelScope.launch {
            val bitmap = try {
                camera.capture()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (phase == Phase.READING) {
                    phase = Phase.CAMERA
                    notice = Notice(R.string.photo_failed)
                }
                return@launch
            }
            if (phase != Phase.READING) return@launch
            photo = bitmap
            var readerMissing = false
            val lines = try {
                TextReader.lines(InputImage.fromBitmap(bitmap, 0))
            } catch (e: CancellationException) {
                throw e
            } catch (_: TextReader.NotReady) {
                readerMissing = true
                emptyList()
            } catch (_: Exception) {
                emptyList()
            }
            val result = extractor.extract(lines, bitmap)
            // Descartá el resultado si la app volvió a la cámara mientras leía.
            if (phase != Phase.READING) return@launch
            if (result != null) {
                ssid = result.first.ssid
                password = result.first.password
                engine = result.second
            } else {
                notice = Notice(if (readerMissing) R.string.reader_not_ready else R.string.not_found)
            }
            phase = Phase.REVIEW
        }
    }

    override fun connect() {
        val network = ssid.trim()
        val key = password.trim()
        if (network.isEmpty() || phase == Phase.CONNECTING) return
        phase = Phase.CONNECTING
        notice = null
        viewModelScope.launch {
            try {
                // El nombre real puede tener otras mayúsculas que el cartel.
                ssid = connector.connect(network, key)
                phase = Phase.CONNECTED
            } catch (e: WiFiConnector.Error) {
                phase = Phase.REVIEW
                // Si no conectó y la clave tiene caracteres dudosos, sugerí revisarlos.
                val ambiguous = e.failure == WiFiConnector.Failure.NOT_JOINED && AmbiguousChars.hasAny(key)
                notice = if (ambiguous) {
                    Notice(R.string.error_not_joined_ambiguous)
                } else {
                    Notice(e.failure.message, e.failure.action)
                }
            }
        }
    }

    /** Vuelve a la cámara y descarta la foto. */
    override fun retake() {
        reset()
        resume()
    }

    fun reset() {
        backgroundSince = null
        phase = Phase.CAMERA
        photo = null
        ssid = ""
        password = ""
        engine = null
        notice = null
        suggestion = null
        scanner.reset()
    }

    /** Descarga Gemini Nano. La descarga la hace el sistema y puede seguir sin la app. */
    override fun startAiDownload() {
        if (download?.isActive == true) return
        aiDownload = AiDownload.Running(null)
        download = viewModelScope.launch {
            var total = 0L
            try {
                nano.download().collect { status ->
                    when (status) {
                        is DownloadStatus.DownloadStarted -> {
                            total = status.bytesToDownload
                            aiDownload = AiDownload.Running(0f)
                        }
                        is DownloadStatus.DownloadProgress -> {
                            val fraction = if (total > 0) status.totalBytesDownloaded.toFloat() / total else null
                            aiDownload = AiDownload.Running(fraction?.coerceIn(0f, 1f))
                        }
                        is DownloadStatus.DownloadCompleted -> aiDownload = null
                        is DownloadStatus.DownloadFailed -> aiDownload = AiDownload.Failed
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                aiDownload = AiDownload.Failed
            }
            if (aiDownload is AiDownload.Running) aiDownload = null
            refreshAi()
        }
    }

    private suspend fun refreshAi() {
        aiStatus = nano.status()
        Log.i(TAG, "Gemini Nano: $aiStatus")
    }

    private companion object {
        const val TAG = "Wiflash"

        /** Después de 10 minutos afuera, la foto y la clave ya no sirven. */
        const val STALE_AFTER_MILLIS = 10 * 60 * 1000L
    }
}
