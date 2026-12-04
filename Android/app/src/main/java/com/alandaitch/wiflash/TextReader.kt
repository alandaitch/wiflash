package com.alandaitch.wiflash

import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

/**
 * Lee el texto de una foto o de un cuadro de la cámara con ML Kit.
 * El APK de descarga directa incluye el modelo. La versión de Play lo obtiene de Play Services.
 */
object TextReader {
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    /** El modelo todavía no está instalado o no se puede usar. */
    class NotReady(cause: Throwable) : Exception(cause)

    /** Devuelve los renglones en orden de lectura. Lanza [NotReady] si el lector no está listo. */
    suspend fun lines(image: InputImage): List<String> {
        val text = try {
            recognizer.process(image).await()
        } catch (e: MlKitException) {
            // UNAVAILABLE: Play todavía descarga el modelo ("Waiting for the text optional module…").
            if (e.errorCode == MlKitException.UNAVAILABLE) throw NotReady(e)
            throw e
        }
        val fragments = text.textBlocks.flatMap { it.lines }.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            TextFragment(
                text = line.text,
                left = box.left.toFloat(),
                midY = box.exactCenterY(),
                height = box.height().toFloat(),
            )
        }
        return TextRows.join(fragments)
    }
}
