package com.alandaitch.wiflash

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Busca una red escrita mientras la cámara está abierta, sin apretar el disparador.
 * Lee un cuadro por vez, cada 0,4 s como mínimo. Descarta el resto.
 */
class LiveScanner {
    /** Avisa cuando la misma red aparece en dos lecturas seguidas. Corre en el hilo principal. */
    var onDetect: ((lines: List<String>, frame: Bitmap) -> Unit)? = null

    /** Avisa cuando la red deja de verse. Corre en el hilo principal. */
    var onLost: (() -> Unit)? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private val throttle = FrameThrottle(intervalMillis = 400)
    private val detector = LiveDetector(missesToLose = 4)

    /** Recibe cada cuadro de la cámara. Cierra el cuadro al terminar. */
    @OptIn(ExperimentalGetImage::class)
    fun process(image: ImageProxy) {
        val ready = synchronized(lock) { throttle.tryBegin(SystemClock.elapsedRealtime()) }
        val media = image.image
        if (!ready || media == null) {
            image.close()
            if (ready) synchronized(lock) { throttle.finish(SystemClock.elapsedRealtime()) }
            return
        }
        val input = InputImage.fromMediaImage(media, image.imageInfo.rotationDegrees)
        scope.launch {
            try {
                val lines = runCatching { TextReader.lines(input) }.getOrDefault(emptyList())
                val candidate = HeuristicParser.parse(lines, requireLabel = true)
                when (synchronized(lock) { detector.update(candidate) }) {
                    LiveDetector.Event.DETECTED -> {
                        val frame = image.toUprightBitmap()
                        withContext(Dispatchers.Main) { onDetect?.invoke(lines, frame) }
                    }
                    LiveDetector.Event.LOST -> withContext(Dispatchers.Main) { onLost?.invoke() }
                    null -> Unit
                }
            } finally {
                image.close()
                synchronized(lock) { throttle.finish(SystemClock.elapsedRealtime()) }
            }
        }
    }

    /** Olvida lo detectado. Sirve al volver a la cámara. */
    fun reset() {
        synchronized(lock) { detector.reset() }
    }
}
