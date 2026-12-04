package com.alandaitch.wiflash

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Maneja la cámara trasera con CameraX: vista previa, lectura en vivo y foto.
 * Vive en el ViewModel. La pantalla la conecta y la desconecta según la fase.
 */
class Camera(private val context: Context) {
    /** Recibe cada cuadro en vivo. Debe cerrar el cuadro. */
    var onFrame: ((ImageProxy) -> Unit)? = null

    private val frameExecutor = Executors.newSingleThreadExecutor()
    private val photoExecutor = Executors.newSingleThreadExecutor()
    private var provider: ProcessCameraProvider? = null

    private val preview = Preview.Builder()
        .setResolutionSelector(selector(Size(1920, 1440)))
        .build()

    /** Cuadros medianos. Alcanzan para leer y no gastan batería de más. */
    private val analysis = ImageAnalysis.Builder()
        .setResolutionSelector(selector(Size(1280, 960)))
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .build()
        .also { analysis ->
            analysis.setAnalyzer(frameExecutor) { image ->
                onFrame?.invoke(image) ?: image.close()
            }
        }

    /**
     * Foto de unos 5 MP. Lee bien la letra y no llena la memoria.
     * Usa el modo de máxima calidad: tarda un poco más, pero lee mejor la letra a mano.
     */
    private val capture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
        .setResolutionSelector(selector(Size(2560, 1920)))
        .build()

    /** Conecta la cámara a la pantalla. Devuelve false si no hay cámara trasera. */
    suspend fun bind(owner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider, rotation: Int): Boolean {
        val provider = provider ?: providerInstance().also { provider = it }
        preview.setSurfaceProvider(surfaceProvider)
        preview.targetRotation = rotation
        analysis.targetRotation = rotation
        capture.targetRotation = rotation
        return try {
            provider.unbindAll()
            provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis, capture)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Apaga la cámara. Cuida la batería mientras se ve la foto. */
    fun unbind() {
        provider?.unbindAll()
    }

    /** Saca una foto y la devuelve derecha. */
    suspend fun capture(): Bitmap = suspendCancellableCoroutine { continuation ->
        capture.takePicture(photoExecutor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val result = runCatching { image.toUprightBitmap() }
                image.close()
                result.onSuccess { continuation.resume(it) }
                    .onFailure { continuation.resumeWithException(it) }
            }

            override fun onError(exception: ImageCaptureException) {
                continuation.resumeWithException(exception)
            }
        })
    }

    /** Espera el proveedor de CameraX sin bloquear el hilo principal. */
    private suspend fun providerInstance(): ProcessCameraProvider = suspendCancellableCoroutine { continuation ->
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching { future.get() }
                .onSuccess { continuation.resume(it) }
                .onFailure { continuation.resumeWithException(it) }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun selector(target: Size) = ResolutionSelector.Builder()
        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
        .setResolutionStrategy(
            ResolutionStrategy(target, ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER),
        )
        .build()
}

/** Convierte el cuadro en un Bitmap derecho. Los cuadros llegan acostados. */
fun ImageProxy.toUprightBitmap(): Bitmap {
    val bitmap = toBitmap()
    val degrees = imageInfo.rotationDegrees
    if (degrees == 0) return bitmap
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
