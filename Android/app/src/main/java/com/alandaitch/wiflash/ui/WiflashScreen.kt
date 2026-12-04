package com.alandaitch.wiflash.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alandaitch.wiflash.AiStatus
import com.alandaitch.wiflash.AmbiguousChars
import com.alandaitch.wiflash.R
import com.alandaitch.wiflash.ReadingEngine

/**
 * Pantalla única: cámara, lectura, revisión y conexión.
 * [background] muestra la cámara en la app y una foto de ejemplo en las capturas.
 */
@Composable
fun WiflashScreen(
    ui: WiflashUi,
    onCameraPermission: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    background: @Composable () -> Unit,
) {
    var showGuide by rememberSaveable { mutableStateOf(false) }
    Haptics(ui)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        background()
        ui.photo?.let { photo ->
            val image = remember(photo) { photo.asImageBitmap() }
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Controls(
            ui = ui,
            onCameraPermission = onCameraPermission,
            onOpenWifiSettings = onOpenWifiSettings,
            onShowGuide = { showGuide = true },
        )
    }
    if (showGuide && ui.aiStatus != AiStatus.UNSUPPORTED) {
        AiGuideSheet(ui = ui, onDismiss = { showGuide = false })
    }
}

/** Vibra al sacar la foto, al encontrar una red y al conectar. */
@Composable
private fun Haptics(ui: WiflashUi) {
    val view = LocalView.current
    LaunchedEffect(ui.phase) {
        when (ui.phase) {
            Phase.READING -> view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            Phase.CONNECTED -> view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            else -> Unit
        }
    }
    val found = ui.suggestion?.credentials
    LaunchedEffect(found) {
        if (found != null) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}

@Composable
private fun Controls(
    ui: WiflashUi,
    onCameraPermission: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onShowGuide: () -> Unit,
) {
    // Revisión y conexión comparten tarjeta. Así el teclado y el foco no se pierden.
    val screen = if (ui.phase == Phase.CONNECTING) Phase.REVIEW else ui.phase
    Crossfade(targetState = screen, animationSpec = tween(220), label = "phase") { phase ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (phase) {
                Phase.CAMERA -> CameraControls(ui, onCameraPermission, onShowGuide)
                Phase.READING -> {
                    Spacer(Modifier.weight(1f))
                    ReadingPill()
                    Spacer(Modifier.weight(1f))
                }
                Phase.REVIEW, Phase.CONNECTING -> {
                    // La tarjeta se desplaza si no entra, por ejemplo con el teclado abierto o letra grande.
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier.weight(1f).fillMaxWidth().imePadding(),
                    ) {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            ReviewCard(ui, onOpenWifiSettings, onShowGuide)
                        }
                    }
                }
                Phase.CONNECTED -> {
                    Spacer(Modifier.weight(1f))
                    ConnectedCard(ui)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.CameraControls(ui: WiflashUi, onCameraPermission: () -> Unit, onShowGuide: () -> Unit) {
    when (ui.cameraPermission) {
        CameraPermission.UNKNOWN -> Spacer(Modifier.weight(1f))
        CameraPermission.DENIED -> {
            Spacer(Modifier.weight(1f))
            PermissionCard(canAsk = ui.canAskCamera, onClick = onCameraPermission)
            Spacer(Modifier.weight(1f))
        }
        CameraPermission.GRANTED -> {
            Badge(ui.notice?.let { stringResource(it.text) } ?: stringResource(R.string.hint_aim))
            if (ui.aiStatus.needsGuide) AiChip(ui.aiStatus, onShowGuide)
            Spacer(Modifier.weight(1f))
            SuggestionArea(ui)
            Shutter(onClick = ui::shoot)
        }
    }
}

@Composable
private fun Badge(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .semantics { liveRegion = LiveRegionMode.Polite }
            .glass(RoundedCornerShape(22.dp))
            .padding(horizontal = 18.dp, vertical = 10.dp),
    )
}

@Composable
private fun AiChip(status: AiStatus, onClick: () -> Unit) {
    val text = stringResource(
        if (status == AiStatus.DOWNLOADING) R.string.ai_chip_downloading else R.string.ai_chip_download,
    )
    val shape = RoundedCornerShape(22.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(shape)
            .glass(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_warning),
            contentDescription = null,
            tint = WiflashColors.Orange,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = WiflashColors.Orange)
    }
}

/** Muestra la red detectada en vivo. Guarda la última para animar la salida. */
@Composable
private fun ColumnScope.SuggestionArea(ui: WiflashUi) {
    val current = ui.suggestion
    val last = remember { arrayOfNulls<Suggestion>(1) }
    if (current != null) last[0] = current
    AnimatedVisibility(
        visible = current != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        last[0]?.let { SuggestionCard(it, onConnect = ui::acceptSuggestion) }
    }
}

@Composable
private fun SuggestionCard(suggestion: Suggestion, onConnect: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .glass(RoundedCornerShape(28.dp))
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_wifi),
                contentDescription = null,
                tint = WiflashColors.Secondary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                stringResource(R.string.found_network),
                style = MaterialTheme.typography.labelLarge,
                color = WiflashColors.Secondary,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = suggestion.credentials.ssid,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            Text(
                text = suggestion.credentials.password.ifEmpty { stringResource(R.string.no_password) },
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = FontFamily.Monospace,
                color = WiflashColors.Secondary,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
        }
        Button(
            onClick = onConnect,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text(stringResource(R.string.connect), fontWeight = FontWeight.Bold)
        }
    }
}

/** Disparador redondo. Se achica mientras lo apretás. */
@Composable
private fun Shutter(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, tween(150), label = "shutter")
    val label = stringResource(R.string.take_photo)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(bottom = 24.dp)
            .size(82.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .semantics { contentDescription = label }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .border(5.dp, Color.White, CircleShape),
    ) {
        Box(Modifier.size(66.dp).background(Color.White, CircleShape))
    }
}

@Composable
private fun ReadingPill() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .glass(RoundedCornerShape(28.dp))
            .padding(horizontal = 22.dp, vertical = 14.dp),
    ) {
        CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.5.dp)
        Text(stringResource(R.string.reading), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun ReviewCard(ui: WiflashUi, onOpenWifiSettings: () -> Unit, onShowGuide: () -> Unit) {
    val focus = LocalFocusManager.current
    val connecting = ui.phase == Phase.CONNECTING
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(32.dp))
            .padding(20.dp),
    ) {
        Field(
            label = stringResource(R.string.field_network),
            value = ui.ssid,
            onValueChange = { ui.ssid = it },
            monospaced = false,
            enabled = !connecting,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
        )
        Field(
            label = stringResource(R.string.field_password),
            value = ui.password,
            onValueChange = { ui.password = it },
            monospaced = true,
            enabled = !connecting,
            highlightAmbiguous = true,
            // Usá el teclado de contraseña: no aprende ni corrige. El texto queda visible.
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        )
        if (AmbiguousChars.hasAny(ui.password)) {
            Text(
                text = stringResource(R.string.ambiguous_hint),
                style = MaterialTheme.typography.bodySmall,
                color = WiflashColors.Orange,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        ui.notice?.let { notice ->
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_warning),
                    contentDescription = null,
                    tint = WiflashColors.Orange,
                    modifier = Modifier.padding(top = 2.dp).size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(notice.text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = WiflashColors.Orange,
                )
            }
            if (notice.action == NoticeAction.OPEN_WIFI_SETTINGS) {
                TextButton(onClick = onOpenWifiSettings) {
                    Text(stringResource(R.string.open_wifi_settings))
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(
                onClick = ui::retake,
                enabled = !connecting,
                modifier = Modifier.height(52.dp),
            ) {
                Icon(painterResource(R.drawable.ic_camera), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.retake))
            }
            Button(
                onClick = {
                    focus.clearFocus()
                    ui.connect()
                },
                enabled = !connecting && ui.ssid.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    disabledContainerColor = WiflashColors.Blue.copy(alpha = 0.45f),
                    disabledContentColor = Color.White.copy(alpha = 0.8f),
                ),
                modifier = Modifier.weight(1f).height(52.dp),
            ) {
                if (connecting) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.5.dp)
                } else {
                    Text(stringResource(R.string.connect), fontWeight = FontWeight.Bold)
                }
            }
        }

        ui.engine?.let { engine ->
            Text(
                text = stringResource(if (engine == ReadingEngine.AI) R.string.engine_ai else R.string.engine_basic),
                style = MaterialTheme.typography.bodySmall,
                color = WiflashColors.Secondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (ui.engine == ReadingEngine.BASIC && ui.aiStatus.needsGuide) {
            TextButton(onClick = onShowGuide, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(
                    painter = painterResource(R.drawable.ic_warning),
                    contentDescription = null,
                    tint = WiflashColors.Orange,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.ai_review_link),
                    style = MaterialTheme.typography.labelLarge,
                    color = WiflashColors.Orange,
                )
            }
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    monospaced: Boolean,
    enabled: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    highlightAmbiguous: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // TalkBack lee el nombre del campo desde el TextField. Así no lo repite dos veces.
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = WiflashColors.Secondary,
            modifier = Modifier.clearAndSetSemantics {},
        )
        TextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            visualTransformation = if (highlightAmbiguous) AmbiguousHighlight else VisualTransformation.None,
            placeholder = { Text(label) },
            textStyle = MaterialTheme.typography.titleLarge.copy(
                fontFamily = if (monospaced) FontFamily.Monospace else FontFamily.Default,
            ),
            shape = RoundedCornerShape(14.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = WiflashColors.Field,
                unfocusedContainerColor = WiflashColors.Field,
                disabledContainerColor = WiflashColors.Field,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                disabledTextColor = Color.White.copy(alpha = 0.6f),
                cursorColor = Color.White,
            ),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = label },
        )
    }
}

/**
 * Resalta los caracteres que se confunden (0/O, 1/l/I, 5/S, 8/B, 2/Z) sin cambiarlos.
 * El texto sigue igual: solo cambia cómo se ve. Por eso las posiciones no se mueven.
 */
private object AmbiguousHighlight : VisualTransformation {
    private val style = SpanStyle(
        color = WiflashColors.Orange,
        background = WiflashColors.Orange.copy(alpha = 0.22f),
        textDecoration = TextDecoration.Underline,
    )

    override fun filter(text: AnnotatedString): TransformedText {
        val marked = AmbiguousChars.indices(text.text)
        if (marked.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val styled = buildAnnotatedString {
            append(text)
            marked.forEach { addStyle(style, it, it + 1) }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

@Composable
private fun ConnectedCard(ui: WiflashUi) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(32.dp))
            .padding(24.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check_circle),
            contentDescription = null,
            tint = WiflashColors.Green,
            modifier = Modifier.size(56.dp),
        )
        Text(
            text = stringResource(R.string.connected_to, ui.ssid),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.connected_hint),
            style = MaterialTheme.typography.bodyLarge,
            color = WiflashColors.Secondary,
            textAlign = TextAlign.Center,
        )
        FilledTonalButton(onClick = ui::retake, modifier = Modifier.height(52.dp)) {
            Icon(painterResource(R.drawable.ic_camera), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.scan_another))
        }
    }
}

@Composable
private fun PermissionCard(canAsk: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(32.dp))
            .padding(24.dp),
    ) {
        Icon(painterResource(R.drawable.ic_camera), contentDescription = null, modifier = Modifier.size(40.dp))
        Text(
            text = stringResource(R.string.camera_needed, stringResource(R.string.app_name)),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onClick, modifier = Modifier.height(52.dp)) {
            Text(stringResource(if (canAsk) R.string.allow_camera else R.string.open_settings))
        }
    }
}
