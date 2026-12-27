package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CalibrationConfig
import com.example.data.model.FfvLanguage
import com.example.data.model.FfvSettings
import com.example.data.model.HandTrackingUiState
import com.example.data.model.TrackingStatus
import com.example.ui.components.GlassSurface
import com.example.ui.theme.FfvAmber
import com.example.ui.theme.FfvGreen
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvRed
import com.example.ui.theme.FfvVoidBlack
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft

/**
 * Interactive Camera & Hand-Gesture Calibration Screen overlaid directly on the live rear camera.
 * Displays the active tracking safe-zone frame, live MediaPipe telemetry (FPS, latency, pinch meter),
 * bounding box sliders, pinch threshold tuning, and mirror toggle.
 */
@Composable
fun CalibrationScreen(
    settings: FfvSettings,
    handState: HandTrackingUiState,
    onUpdateSettings: ((FfvSettings) -> FfvSettings) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val hu = settings.language == FfvLanguage.HU
    val cal = settings.calibration

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Active Hand-Tracking Calibration Bounding Box overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val left = cal.minX * size.width
            val top = cal.minY * size.height
            val w = (cal.maxX - cal.minX) * size.width
            val h = (cal.maxY - cal.minY) * size.height

            drawRect(
                color = FfvIceBlue.copy(alpha = 0.72f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                style = Stroke(width = 3f)
            )
            // Center reticle
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawLine(FfvWhite.copy(alpha = 0.45f), Offset(cx - 24f, cy), Offset(cx + 24f, cy), 2f)
            drawLine(FfvWhite.copy(alpha = 0.45f), Offset(cx, cy - 24f), Offset(cx, cy + 24f), 2f)
        }

        // Calibration Controls Glass Card
        GlassSurface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            alphaMultiplier = 0.94f,
            isFocused = true
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = if (hu) "Kamera és kézkövetés kalibrálása" else "Camera & Gesture Calibration",
                            style = MaterialTheme.typography.titleMedium,
                            color = FfvWhite
                        )
                        Text(
                            text = if (hu)
                                "Tartsd a kezed a kék kereten belül és próbálj csippenteni"
                            else
                                "Keep your hand inside the blue zone and test pinching",
                            style = MaterialTheme.typography.labelSmall,
                            color = FfvMuted
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("calibration_close_button")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Bezárás", tint = FfvWhiteSoft)
                    }
                }

                // Live MediaPipe Telemetry Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryChip(
                        label = if (hu) "Állapot" else "Status",
                        value = when (handState.status) {
                            TrackingStatus.TRACKING -> if (hu) "OK" else "OK"
                            TrackingStatus.SEARCHING -> if (hu) "Keresés" else "Search"
                            TrackingStatus.ERROR -> if (hu) "Hiba" else "Error"
                            TrackingStatus.DISABLED -> if (hu) "Ki" else "Off"
                            TrackingStatus.INITIALIZING -> "Init"
                        },
                        color = when (handState.status) {
                            TrackingStatus.TRACKING -> FfvGreen
                            TrackingStatus.ERROR -> FfvRed
                            else -> FfvAmber
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryChip(
                        label = "FPS",
                        value = "${handState.fps}",
                        color = FfvIceBlue,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryChip(
                        label = if (hu) "Késés" else "Latency",
                        value = "${handState.inferenceTimeMs} ms",
                        color = FfvWhite,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Pinch Threshold + Live Strength Meter
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (hu) "Csippentési küszöbérték" else "Pinch threshold",
                            style = MaterialTheme.typography.bodySmall,
                            color = FfvWhite
                        )
                        Text(
                            String.format("%.3f", cal.pinchThreshold),
                            style = MaterialTheme.typography.labelSmall,
                            color = FfvIceBlue
                        )
                    }
                    Slider(
                        value = cal.pinchThreshold,
                        onValueChange = { v ->
                            onUpdateSettings { it.copy(calibration = it.calibration.copy(pinchThreshold = v)) }
                        },
                        valueRange = 0.025f..0.115f,
                        colors = SliderDefaults.colors(thumbColor = FfvIceBlue, activeTrackColor = FfvIceBlue)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(handState.pinchStrength.coerceIn(0f, 1f))
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (handState.isPinching) FfvGreen else FfvIceBlue)
                        )
                    }
                }

                // Horizontal & Vertical margin sliders
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (hu) "X tartomány (${(cal.minX * 100).toInt()}–${(cal.maxX * 100).toInt()}%)" else "X margin",
                            style = MaterialTheme.typography.labelSmall,
                            color = FfvWhiteSoft
                        )
                        Slider(
                            value = cal.minX,
                            onValueChange = { m ->
                                onUpdateSettings {
                                    it.copy(calibration = it.calibration.copy(minX = m, maxX = 1f - m))
                                }
                            },
                            valueRange = 0.0f..0.28f
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (hu) "Y tartomány (${(cal.minY * 100).toInt()}–${(cal.maxY * 100).toInt()}%)" else "Y margin",
                            style = MaterialTheme.typography.labelSmall,
                            color = FfvWhiteSoft
                        )
                        Slider(
                            value = cal.minY,
                            onValueChange = { m ->
                                onUpdateSettings {
                                    it.copy(calibration = it.calibration.copy(minY = m, maxY = 1f - m))
                                }
                            },
                            valueRange = 0.0f..0.28f
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        if (hu) "Vízszintes tükrözés (szemüveg/tükör)" else "Horizontal mirror",
                        style = MaterialTheme.typography.bodySmall,
                        color = FfvWhite
                    )
                    Switch(
                        checked = cal.mirrorX,
                        onCheckedChange = { m ->
                            onUpdateSettings { it.copy(calibration = it.calibration.copy(mirrorX = m)) }
                        }
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            onUpdateSettings { it.copy(calibration = CalibrationConfig()) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(if (hu) "Alapérték" else "Reset", color = FfvWhiteSoft)
                    }
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(containerColor = FfvIceBlue, contentColor = FfvVoidBlack),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("calibration_done_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.padding(start = 4.dp))
                        Text(if (hu) "Kész" else "Done")
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryChip(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = FfvMuted)
        Text(value, style = MaterialTheme.typography.labelMedium, color = color)
    }
}
