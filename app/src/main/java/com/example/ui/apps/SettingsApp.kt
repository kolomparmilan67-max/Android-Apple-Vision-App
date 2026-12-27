package com.example.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BackGestureType
import com.example.data.model.FfvLanguage
import com.example.data.model.FfvSettings
import com.example.data.model.RearCameraInfo
import com.example.ui.theme.FfvGreen
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvVoidBlack
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft
import com.example.window.spatialClickTarget
import com.example.window.spatialScrollTarget
import kotlinx.coroutines.launch

@Composable
fun SettingsApp(
    settings: FfvSettings,
    availableCameras: List<RearCameraInfo>,
    windowZOrder: Int,
    onUpdateSettings: ((FfvSettings) -> FfvSettings) -> Unit,
    onOpenCalibration: () -> Unit
) {
    val lang = settings.language
    val hu = lang == FfvLanguage.HU
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .spatialScrollTarget("settings_list", windowZOrder + 4) { dyPx ->
                scope.launch { listState.scrollBy(dyPx) }
            }
    ) {
        // Calibration CTA
        item {
            Button(
                onClick = onOpenCalibration,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FfvIceBlue,
                    contentColor = FfvVoidBlack
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_calibration_button")
                    .spatialClickTarget("settings_cal", windowZOrder + 5, onOpenCalibration)
            ) {
                Icon(Icons.Rounded.CenterFocusWeak, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (hu) "Kamera és gesztus kalibrálása" else "Calibrate camera & gestures")
            }
        }

        // Hand Tracking Section
        item {
            SettingsCard(title = if (hu) "Kézkövetés (MediaPipe)" else "Hand Tracking (MediaPipe)") {
                SettingsSwitchRow(
                    label = if (hu) "Kézkövetés engedélyezése" else "Enable hand tracking",
                    checked = settings.handTrackingEnabled,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(handTrackingEnabled = enabled) } }
                )
                SettingsSwitchRow(
                    label = if (hu) "Kéz vázrajz megjelenítése" else "Show hand skeleton overlay",
                    checked = settings.showHandSkeleton,
                    onCheckedChange = { show -> onUpdateSettings { it.copy(showHandSkeleton = show) } }
                )
                SettingsSwitchRow(
                    label = if (hu) "Vízszintes tükrözés (X)" else "Mirror X axis",
                    checked = settings.calibration.mirrorX,
                    onCheckedChange = { m -> onUpdateSettings { it.copy(calibration = it.calibration.copy(mirrorX = m)) } }
                )
                SettingsSliderRow(
                    label = if (hu) "Kurzor érzékenység" else "Cursor sensitivity",
                    valueText = String.format("%.2fx", settings.cursorSensitivity),
                    value = settings.cursorSensitivity,
                    range = 0.6f..2.2f,
                    onValueChange = { v -> onUpdateSettings { it.copy(cursorSensitivity = v) } }
                )
                SettingsSliderRow(
                    label = if (hu) "Kurzor simítás" else "Cursor smoothing",
                    valueText = "${(settings.cursorSmoothing * 100).toInt()}%",
                    value = settings.cursorSmoothing,
                    range = 0.1f..0.85f,
                    onValueChange = { v -> onUpdateSettings { it.copy(cursorSmoothing = v) } }
                )
            }
        }

        // Back Gesture Configuration
        item {
            SettingsCard(title = if (hu) "Vissza gesztus" else "Back Gesture") {
                BackGestureType.entries.forEach { gestureType ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUpdateSettings { it.copy(backGesture = gestureType) } }
                            .padding(vertical = 2.dp)
                    ) {
                        RadioButton(
                            selected = settings.backGesture == gestureType,
                            onClick = { onUpdateSettings { it.copy(backGesture = gestureType) } },
                            colors = RadioButtonDefaults.colors(selectedColor = FfvIceBlue)
                        )
                        Column {
                            Text(gestureType.label(lang), style = MaterialTheme.typography.bodyMedium, color = FfvWhite)
                            Text(gestureType.descriptionHu, style = MaterialTheme.typography.labelSmall, color = FfvMuted)
                        }
                    }
                }
            }
        }

        // Rear Camera Selection
        item {
            SettingsCard(title = if (hu) "Hátlapi kamera kiválasztása" else "Rear Camera Selection") {
                if (availableCameras.isEmpty()) {
                    Text(
                        text = if (hu) "Nincs észlelt hátlapi kamera." else "No rear camera detected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FfvMuted
                    )
                } else {
                    availableCameras.forEach { cam ->
                        val selected = settings.selectedCameraId == cam.cameraId ||
                            (settings.selectedCameraId.isBlank() && cam.isDefault)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onUpdateSettings { it.copy(selectedCameraId = cam.cameraId) } }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onUpdateSettings { it.copy(selectedCameraId = cam.cameraId) } },
                                colors = RadioButtonDefaults.colors(selectedColor = FfvIceBlue)
                            )
                            Text(cam.label, style = MaterialTheme.typography.bodySmall, color = FfvWhite)
                        }
                    }
                }
            }
        }

        // Visuals & Display
        item {
            SettingsCard(title = if (hu) "Megjelenítés" else "Display & Glass") {
                SettingsSliderRow(
                    label = if (hu) "Ablak áttetszőség" else "Window opacity",
                    valueText = "${(settings.windowTransparency * 100).toInt()}%",
                    value = settings.windowTransparency,
                    range = 0.35f..0.95f,
                    onValueChange = { v -> onUpdateSettings { it.copy(windowTransparency = v) } }
                )
                SettingsSliderRow(
                    label = if (hu) "Felület fényerő" else "Interface brightness",
                    valueText = "${(settings.uiBrightness * 100).toInt()}%",
                    value = settings.uiBrightness,
                    range = 0.45f..1.0f,
                    onValueChange = { v -> onUpdateSettings { it.copy(uiBrightness = v) } }
                )
                SettingsSwitchRow(
                    label = if (hu) "VR szemüveg középső igazítójel" else "Headset alignment reticle",
                    checked = settings.headsetGuideEnabled,
                    onCheckedChange = { g -> onUpdateSettings { it.copy(headsetGuideEnabled = g) } }
                )
            }
        }

        // Sound & Haptics
        item {
            SettingsCard(title = if (hu) "Hang és rezgés" else "Sound & Haptics") {
                SettingsSwitchRow(
                    label = if (hu) "Rendszerhangok" else "System sounds",
                    checked = settings.soundEnabled,
                    onCheckedChange = { s -> onUpdateSettings { it.copy(soundEnabled = s) } }
                )
                SettingsSwitchRow(
                    label = if (hu) "Rezgő visszajelzés" else "Haptic feedback",
                    checked = settings.hapticsEnabled,
                    onCheckedChange = { h -> onUpdateSettings { it.copy(hapticsEnabled = h) } }
                )
            }
        }

        // Language Selection
        item {
            SettingsCard(title = if (hu) "Nyelv / Language" else "Language / Nyelv") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FfvLanguage.entries.forEach { option ->
                        val active = settings.language == option
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (active) FfvIceBlue.copy(alpha = 0.25f)
                                    else Color.White.copy(alpha = 0.06f)
                                )
                                .clickable { onUpdateSettings { it.copy(language = option) } }
                        ) {
                            if (active) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = FfvIceBlue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(option.displayName, style = MaterialTheme.typography.labelLarge, color = if (active) FfvIceBlue else FfvWhiteSoft)
                        }
                    }
                }
            }
        }

        // Local Privacy Banner
        item {
            SettingsCard(title = if (hu) "Adatvédelem" else "Privacy") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = FfvGreen, modifier = Modifier.size(22.dp))
                    Text(
                        text = if (hu)
                            "Minden kamera- és kézkövetési feldolgozás 100%-ban helyben történik a telefonon. Nincs szerveres feltöltés, nincs fiók vagy API-kulcs."
                        else
                            "All camera frames and MediaPipe hand tracking stay strictly on your device. Zero uploads, zero accounts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FfvWhiteSoft
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = FfvIceBlue)
        content()
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = FfvWhite, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = FfvVoidBlack,
                checkedTrackColor = FfvIceBlue
            )
        )
    }
}

@Composable
private fun SettingsSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = FfvWhite)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = FfvIceBlue)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = FfvIceBlue,
                activeTrackColor = FfvIceBlue
            )
        )
    }
}
