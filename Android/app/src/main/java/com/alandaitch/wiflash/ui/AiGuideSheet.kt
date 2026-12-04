package com.alandaitch.wiflash.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.alandaitch.wiflash.AiStatus
import com.alandaitch.wiflash.R
import kotlin.math.roundToInt

/**
 * Explica cómo dejar lista la IA del teléfono.
 * Si el modelo se puede descargar, ofrece la descarga. AICore la hace en segundo plano.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiGuideSheet(ui: WiflashUi, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val appName = stringResource(R.string.app_name)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_sparkle),
                contentDescription = null,
                tint = WiflashColors.Teal,
                modifier = Modifier.size(44.dp),
            )
            when {
                ui.aiStatus == AiStatus.READY -> {
                    Title(stringResource(R.string.ai_ready_title))
                    Body(stringResource(R.string.ai_ready_body, appName))
                    Primary(stringResource(R.string.got_it), onClick = onDismiss)
                }
                ui.aiStatus == AiStatus.DOWNLOADING && ui.aiDownload == null -> {
                    Title(stringResource(R.string.ai_downloading_title))
                    Body(stringResource(R.string.ai_downloading_body, appName))
                    Primary(stringResource(R.string.got_it), onClick = onDismiss)
                }
                else -> {
                    Title(stringResource(R.string.ai_download_title))
                    Body(stringResource(R.string.ai_download_body, appName))
                    Body(stringResource(R.string.ai_download_note, appName))
                    when (val download = ui.aiDownload) {
                        is AiDownload.Running -> {
                            val fraction = download.fraction
                            if (fraction == null) {
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                                Body(stringResource(R.string.ai_download_starting))
                            } else {
                                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                                Body(stringResource(R.string.ai_download_progress, (fraction * 100).roundToInt()))
                            }
                        }
                        AiDownload.Failed -> Text(
                            stringResource(R.string.ai_download_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = WiflashColors.Orange,
                        )
                        null -> Unit
                    }
                    Primary(
                        text = stringResource(R.string.ai_download_button),
                        enabled = ui.aiDownload !is AiDownload.Running,
                        onClick = ui::startAiDownload,
                    )
                    TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.not_now))
                    }
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = WiflashColors.Secondary)
}

@Composable
private fun Primary(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}
