package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BatteryStatus
import com.example.data.model.FfvLanguage
import com.example.data.model.HandTrackingUiState
import com.example.data.model.TrackingStatus
import com.example.ui.theme.FfvAmber
import com.example.ui.theme.FfvGreen
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvRed
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft
import com.example.window.spatialClickTarget
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Compact floating spatial status bar showing live time, battery, camera state,
 * hand-tracking indicator, cursor toggle, and calibration button.
 */
@Composable
fun SystemStatusBar(
    battery: BatteryStatus,
    cameraActive: Boolean,
    handState: HandTrackingUiState,
    language: FfvLanguage,
    onToggleCursor: () -> Unit,
    onOpenCalibration: () -> Unit,
    modifier: Modifier = Modifier
) {
    var timeText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            timeText = fmt.format(Date())
            delay(15_000L)
        }
    }

    val trackingDotColor by animateColorAsState(
        targetValue = when (handState.status) {
            TrackingStatus.TRACKING -> FfvGreen
            TrackingStatus.SEARCHING -> FfvIceBlue
            TrackingStatus.INITIALIZING -> FfvAmber
            TrackingStatus.ERROR -> FfvRed
            TrackingStatus.DISABLED -> FfvMuted
        },
        label = "trackingDot"
    )

    val statusShort = when (handState.status) {
        TrackingStatus.TRACKING -> handState.currentGesture.label(language)
        TrackingStatus.SEARCHING -> if (language == FfvLanguage.HU) "Kéz…" else "Hand…"
        TrackingStatus.INITIALIZING -> if (language == FfvLanguage.HU) "Indítás" else "Init"
        TrackingStatus.ERROR -> if (language == FfvLanguage.HU) "Hiba" else "Error"
        TrackingStatus.DISABLED -> if (language == FfvLanguage.HU) "Ki" else "Off"
    }

    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(32.dp),
        alphaMultiplier = 0.88f,
        elevation = 10.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // FFV Brand Badge
            Text(
                text = "FFV",
                style = MaterialTheme.typography.titleMedium,
                color = FfvIceBlue
            )

            // Live Clock
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelMedium,
                color = FfvWhite
            )

            // Camera Live Icon
            Icon(
                imageVector = if (cameraActive) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                contentDescription = if (cameraActive) "Kamera aktív" else "Kamera inaktív",
                tint = if (cameraActive) FfvGreen else FfvRed,
                modifier = Modifier.size(16.dp)
            )

            // Hand tracking status pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(trackingDotColor)
                )
                Icon(
                    imageVector = Icons.Rounded.PanTool,
                    contentDescription = "Kézkövetés állapot",
                    tint = FfvWhiteSoft,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = statusShort,
                    style = MaterialTheme.typography.labelSmall,
                    color = FfvWhite,
                    maxLines = 1
                )
            }

            // Battery indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = when {
                        battery.isCharging -> Icons.Rounded.BatteryChargingFull
                        battery.percent >= 80 -> Icons.Rounded.BatteryFull
                        else -> Icons.Rounded.BatteryStd
                    },
                    contentDescription = "Akkumulátor",
                    tint = when {
                        battery.isCharging -> FfvGreen
                        battery.percent <= 20 -> FfvRed
                        else -> FfvWhiteSoft
                    },
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${battery.percent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = FfvWhiteSoft
                )
            }

            // Quick cursor show/hide toggle
            IconButton(
                onClick = onToggleCursor,
                modifier = Modifier
                    .testTag("status_toggle_cursor")
                    .spatialClickTarget("status_cursor", 990, onToggleCursor)
            ) {
                Icon(
                    imageVector = if (handState.cursorVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = if (language == FfvLanguage.HU) "Kurzor mutatása/elrejtése" else "Toggle cursor",
                    tint = if (handState.cursorVisible) FfvIceBlue else FfvMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Calibration quick button
            IconButton(
                onClick = onOpenCalibration,
                modifier = Modifier
                    .testTag("status_calibration_button")
                    .spatialClickTarget("status_calibration", 990, onOpenCalibration)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CenterFocusWeak,
                    contentDescription = if (language == FfvLanguage.HU) "Kalibrálás" else "Calibration",
                    tint = FfvWhiteSoft,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
