package com.alandaitch.wiflash

import android.graphics.Bitmap
import androidx.core.graphics.scale
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.GenerateContentRequest
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.max
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/** Estado de Gemini Nano en este teléfono. */
enum class AiStatus {
    READY,
    DOWNLOADABLE,
    DOWNLOADING,
    UNSUPPORTED;

    /** Solo vale la pena avisar cuando el usuario puede hacer algo. */
    val needsGuide: Boolean get() = this == DOWNLOADABLE || this == DOWNLOADING
}

/**
 * Interpreta el texto con Gemini Nano mediante ML Kit GenAI (Prompt API).
 * Corre en el teléfono, sin internet. Atiende un pedido por vez.
 */
class GeminiNanoModel : CredentialModel {
    override val engine = ReadingEngine.AI

    private val client: GenerativeModel? by lazy { runCatching { Generation.getClient() }.getOrNull() }
    private val mutex = Mutex()
    private var systemPrompt: Boolean? = null

    @Volatile
    private var ready = false

    fun isReady(): Boolean = ready

    /** Consulta el estado del modelo. Un error cuenta como "no soportado". */
    suspend fun status(): AiStatus {
        val status = try {
            when (client?.checkStatus()) {
                FeatureStatus.AVAILABLE -> AiStatus.READY
                FeatureStatus.DOWNLOADABLE -> AiStatus.DOWNLOADABLE
                FeatureStatus.DOWNLOADING -> AiStatus.DOWNLOADING
                else -> AiStatus.UNSUPPORTED
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            AiStatus.UNSUPPORTED
        }
        ready = status == AiStatus.READY
        return status
    }

    /** Descarga el modelo. La descarga la hace el sistema (AICore). */
    fun download(): Flow<DownloadStatus> = client?.download() ?: emptyFlow()

    /** Cargá el modelo antes de la foto para responder más rápido. */
    suspend fun prepare() {
        if (!ready) return
        try {
            client?.warmup()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    override suspend fun extract(lines: List<String>, image: Bitmap?): WiFiCredentials? = mutex.withLock {
        val client = client ?: return null
        withTimeoutOrNull(TIMEOUT_MILLIS) {
            val text = prompt(lines)
            // Mandá la foto para corregir errores del OCR. Si falla, probá solo con texto.
            if (image != null) {
                ask(client, "$text\n$PHOTO_HINT", image)?.let { return@withTimeoutOrNull it }
            }
            if (lines.isEmpty()) return@withTimeoutOrNull null
            ask(client, text, null)
        }
    }

    private suspend fun ask(client: GenerativeModel, text: String, image: Bitmap?): WiFiCredentials? {
        return try {
            val response = client.generateContent(request(client, text, image))
            parse(response.candidates.firstOrNull()?.text)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /** Usá instrucciones de sistema si el modelo las acepta. Si no, sumalas al pedido. */
    private suspend fun request(client: GenerativeModel, text: String, image: Bitmap?): GenerateContentRequest {
        val system = systemPrompt ?: runCatching { client.isSystemPromptAvailable() }.getOrDefault(false)
            .also { systemPrompt = it }
        val body = if (system) "$text\n\n$FORMAT" else "$INSTRUCTIONS\n\n$text\n\n$FORMAT"
        val instruction = SystemInstruction(INSTRUCTIONS)
        val part = TextPart(body)
        val photo = image?.let { ImagePart(it.limitedTo(MAX_IMAGE_SIDE)) }
        return when {
            system && photo != null -> generateContentRequest(instruction, photo, part) { greedy() }
            system -> generateContentRequest(instruction, part) { greedy() }
            photo != null -> generateContentRequest(photo, part) { greedy() }
            else -> generateContentRequest(part) { greedy() }
        }
    }

    /** Respuesta estable: siempre la opción más probable. */
    private fun GenerateContentRequest.Builder.greedy() {
        temperature = 0f
        topK = 1
        candidateCount = 1
        maxOutputTokens = 256
    }

    companion object {
        private const val TIMEOUT_MILLIS = 20_000L
        private const val MAX_IMAGE_SIDE = 1024

        /** Mismas instrucciones que la app iOS. */
        const val INSTRUCTIONS = """You read OCR text from a photo of a note where someone handwrote the credentials of a Wi-Fi network.
Find the network name (SSID) and the password.
Rules:
- Copy both values exactly as written. Keep uppercase, lowercase, digits, symbols and inner spaces.
- Never translate, fix spelling, or complete a value.
- Remove labels such as Red, WiFi, Wi-Fi, SSID, Nombre, Network, Usuario, Clave, Contraseña, Pass, Password, Key, PW, and the separators after them.
- Ignore unrelated text such as greetings, prices, dates, menu items or URLs.
- Without labels, the network name usually comes first and the password second.
- If there is no password, return an empty password."""

        /** Reemplaza el esquema @Generable de iOS. Usa las mismas descripciones. */
        const val FORMAT = """Answer only with a JSON object with these two keys:
"ssid": Wi-Fi network name (SSID), copied exactly as written, without labels.
"password": Wi-Fi password, copied exactly character by character, without labels. Empty if there is none."""

        const val PHOTO_HINT = "Photo of the note. Use it to fix OCR mistakes such as 0/O, 1/l/I or 5/S."

        fun prompt(lines: List<String>): String {
            val body = if (lines.isEmpty()) "(no text detected)" else lines.joinToString("\n")
            return "OCR text from the note, one line per row:\n$body"
        }

        /** Toma el primer objeto JSON de la respuesta. Devuelve null si no hay red. */
        fun parse(answer: String?): WiFiCredentials? {
            if (answer == null) return null
            val start = answer.indexOf('{')
            val end = answer.lastIndexOf('}')
            if (start < 0 || end <= start) return null
            val json = runCatching { JSONObject(answer.substring(start, end + 1)) }.getOrNull() ?: return null
            val ssid = json.text("ssid")
            if (ssid.isEmpty()) return null
            return WiFiCredentials(ssid = ssid, password = json.text("password"))
        }

        /** Devuelve "" si falta la clave o vale null. */
        private fun JSONObject.text(key: String): String = if (isNull(key)) "" else optString(key).trim()

        private fun Bitmap.limitedTo(side: Int): Bitmap {
            val longest = max(width, height)
            if (longest <= side) return this
            val ratio = side.toFloat() / longest
            return scale((width * ratio).toInt(), (height * ratio).toInt())
        }
    }
}
