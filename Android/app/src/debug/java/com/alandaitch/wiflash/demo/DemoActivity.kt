package com.alandaitch.wiflash.demo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.alandaitch.wiflash.AiStatus
import com.alandaitch.wiflash.R
import com.alandaitch.wiflash.ReadingEngine
import com.alandaitch.wiflash.WiFiCredentials
import com.alandaitch.wiflash.ui.AiDownload
import com.alandaitch.wiflash.ui.CameraPermission
import com.alandaitch.wiflash.ui.Notice
import com.alandaitch.wiflash.ui.Phase
import com.alandaitch.wiflash.ui.Suggestion
import com.alandaitch.wiflash.ui.WiflashScreen
import com.alandaitch.wiflash.ui.WiflashTheme
import com.alandaitch.wiflash.ui.WiflashUi

/**
 * Solo en debug. Muestra la pantalla real con datos de ejemplo, sin cámara.
 * Sirve para las capturas de Google Play. Elegí el estado con el extra "state":
 * camera, suggestion, reading, review, review_basic, error, connected, ai_chip.
 *
 * adb shell am start -n com.alandaitch.wiflash/.demo.DemoActivity --es state suggestion
 */
class DemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).hide(WindowInsetsCompat.Type.statusBars())

        val note = BitmapFactory.decodeResource(resources, R.drawable.demo_note)
        val credentials = WiFiCredentials(getString(R.string.demo_ssid), getString(R.string.demo_password))
        val ui = DemoUi(intent.getStringExtra("state") ?: "suggestion", credentials, note)
        val background = note.asImageBitmap()
        setContent {
            WiflashTheme {
                WiflashScreen(
                    ui = ui,
                    onCameraPermission = {},
                    onOpenWifiSettings = {},
                    background = {
                        Image(background, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    },
                )
            }
        }
    }
}

/** Estado fijo para cada captura. Los botones cambian de estado como en la app. */
private class DemoUi(state: String, private val credentials: WiFiCredentials, private val note: Bitmap) : WiflashUi {
    override var phase by mutableStateOf(Phase.CAMERA)
    override var photo by mutableStateOf<Bitmap?>(null)
    override var ssid by mutableStateOf("")
    override var password by mutableStateOf("")
    override var engine by mutableStateOf<ReadingEngine?>(null)
    override var notice by mutableStateOf<Notice?>(null)
    override var suggestion by mutableStateOf<Suggestion?>(null)
    override val cameraPermission = CameraPermission.GRANTED
    override val canAskCamera = true
    override var aiStatus by mutableStateOf(AiStatus.UNSUPPORTED)
    override var aiDownload by mutableStateOf<AiDownload?>(null)

    init {
        when (state) {
            "suggestion" -> suggestion = Suggestion(credentials, ReadingEngine.AI, note)
            "reading" -> phase = Phase.READING
            "review" -> review(ReadingEngine.AI)
            "review_basic" -> {
                aiStatus = AiStatus.DOWNLOADABLE
                review(ReadingEngine.BASIC)
            }
            "error" -> {
                review(ReadingEngine.AI)
                notice = Notice(R.string.error_not_joined)
            }
            "connected" -> {
                review(ReadingEngine.AI)
                phase = Phase.CONNECTED
            }
            "ai_chip" -> aiStatus = AiStatus.DOWNLOADABLE
        }
    }

    private fun review(engine: ReadingEngine) {
        phase = Phase.REVIEW
        photo = note
        ssid = credentials.ssid
        password = credentials.password
        this.engine = engine
    }

    override fun shoot() = review(ReadingEngine.AI)

    override fun acceptSuggestion() {
        suggestion = null
        review(ReadingEngine.AI)
        phase = Phase.CONNECTED
    }

    override fun connect() {
        phase = Phase.CONNECTED
    }

    override fun retake() {
        phase = Phase.CAMERA
        photo = null
        notice = null
    }

    override fun startAiDownload() {
        aiDownload = AiDownload.Running(0.42f)
    }
}
