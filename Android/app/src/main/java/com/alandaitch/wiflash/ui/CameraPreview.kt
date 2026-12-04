package com.alandaitch.wiflash.ui

import android.view.Surface
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.alandaitch.wiflash.AppModel

/** Muestra lo que ve la cámara. Prende la cámara solo cuando hace falta. */
@Composable
fun CameraPreview(model: AppModel) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }
    AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())

    val active = model.cameraActive
    LaunchedEffect(active) {
        if (active) {
            val rotation = view.display?.rotation ?: Surface.ROTATION_0
            if (!model.camera.bind(owner, view.surfaceProvider, rotation)) model.cameraFailed()
        } else {
            model.camera.unbind()
        }
    }
    DisposableEffect(Unit) {
        onDispose { model.camera.unbind() }
    }
}
