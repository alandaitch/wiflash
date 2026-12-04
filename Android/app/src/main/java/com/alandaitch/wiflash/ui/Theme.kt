package com.alandaitch.wiflash.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Colores del ícono: azul arriba, turquesa abajo. */
object WiflashColors {
    val Blue = Color(0xFF1A73FE)
    val Teal = Color(0xFF05C6CB)
    val Orange = Color(0xFFFF9F0A)
    val Green = Color(0xFF30D158)
    val Glass = Color(0xD91C1C1E)
    val GlassEdge = Color(0x24FFFFFF)
    val Field = Color(0x59000000)
    val Secondary = Color(0xB3FFFFFF)
}

private val scheme = darkColorScheme(
    primary = WiflashColors.Blue,
    onPrimary = Color.White,
    primaryContainer = WiflashColors.Blue,
    onPrimaryContainer = Color.White,
    secondary = WiflashColors.Teal,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF2C2C2E),
    onSecondaryContainer = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF1C1C1E),
    onSurface = Color.White,
    surfaceContainerLow = Color(0xFF1C1C1E),
    onSurfaceVariant = WiflashColors.Secondary,
    error = WiflashColors.Orange,
)

/** Tema oscuro fijo. La cámara se ve mejor con controles oscuros. Texto e íconos van en blanco. */
@Composable
fun WiflashTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalContentColor provides Color.White, content = content)
    }
}

/** Superficie translúcida sobre la cámara. Imita el vidrio de iOS. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(28.dp)): Modifier =
    this
        .background(WiflashColors.Glass, shape)
        .border(1.dp, WiflashColors.GlassEdge, shape)
