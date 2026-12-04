package com.alandaitch.wiflash

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.alandaitch.wiflash.ui.CameraPermission
import com.alandaitch.wiflash.ui.CameraPreview
import com.alandaitch.wiflash.ui.WiflashScreen
import com.alandaitch.wiflash.ui.WiflashTheme

/** Abre directo en la cámara. */
class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    private val cameraRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        updateCamera(granted)
    }

    private val wifiRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        model.connector.deliver(result)
    }

    private val nearbyRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        model.connector.deliverPermission(it)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        hideStatusBar()
        model.connector.launcher = wifiRequest
        model.connector.permissionLauncher = nearbyRequest
        setContent {
            WiflashTheme {
                WiflashScreen(
                    ui = model,
                    onCameraPermission = ::onCameraPermission,
                    onOpenWifiSettings = ::openWifiSettings,
                    background = { CameraPreview(model) },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        model.keepState = false
        model.foreground()
        checkCamera()
        model.resume()
    }

    override fun onResume() {
        super.onResume()
        hideStatusBar()
    }

    /** Volvé a esconder la barra de estado después de un diálogo del sistema. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusBar()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) model.background()
    }

    override fun onDestroy() {
        if (model.connector.launcher === wifiRequest) model.connector.launcher = null
        if (model.connector.permissionLauncher === nearbyRequest) model.connector.permissionLauncher = null
        super.onDestroy()
    }

    /** Pide el permiso una sola vez por sesión. Después muestra la tarjeta de permiso. */
    private fun checkCamera() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        when {
            granted -> updateCamera(true)
            !model.cameraAsked -> {
                model.cameraAsked = true
                cameraRequest.launch(Manifest.permission.CAMERA)
            }
            else -> updateCamera(false)
        }
    }

    private fun updateCamera(granted: Boolean) {
        model.cameraPermission = if (granted) CameraPermission.GRANTED else CameraPermission.DENIED
        model.canAskCamera = shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
    }

    /** Vuelve a pedir el permiso. Si Android ya no deja, abre los ajustes de la app. */
    private fun onCameraPermission() {
        if (model.canAskCamera) {
            cameraRequest.launch(Manifest.permission.CAMERA)
        } else {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
            )
        }
    }

    /** Abre el panel de WiFi. Conserva los datos de la tarjeta mientras tanto. */
    private fun openWifiSettings() {
        model.keepState = true
        val opened = runCatching { startActivity(Intent(Settings.Panel.ACTION_WIFI)) }.isSuccess ||
            runCatching { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }.isSuccess
        if (!opened) model.keepState = false
    }

    private fun hideStatusBar() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
