package com.example.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.FfvLanguage
import com.example.data.model.RearCameraInfo
import com.example.ui.theme.FfvAmber
import com.example.ui.theme.FfvGreen
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvRed
import com.example.ui.theme.FfvVoidBlack
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft
import com.example.window.spatialClickTarget

/**
 * Floating Camera control app hooked to the real live rear CameraX session.
 * Captures real JPEGs into Pictures/FFV via MediaStore without requesting broad storage permissions.
 */
@Composable
fun CameraApp(
    cameraActive: Boolean,
    availableCameras: List<RearCameraInfo>,
    selectedCameraId: String,
    language: FfvLanguage,
    windowZOrder: Int,
    onSelectCamera: (String) -> Unit,
    onToggleTorch: (Boolean) -> Boolean,
    onZoomChanged: (Float) -> Unit,
    onCapturePhoto: (onSuccess: (String) -> Unit, onError: (String) -> Unit) -> Unit
) {
    var torchOn by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(0f) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    val capturedUris = remember { mutableStateListOf<String>() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Active viewfinder status readout (transparent window lets real camera shine right behind it!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black.copy(alpha = if (cameraActive) 0.14f else 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(12.dp)) {
                Text(
                    text = if (cameraActive) {
                        if (language == FfvLanguage.HU) "Élő hátlapi kamera aktív" else "Live rear camera active"
                    } else {
                        if (language == FfvLanguage.HU) "Kamera nincs engedélyezve" else "Camera inactive"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (cameraActive) FfvGreen else FfvRed
                )
                val activeInfo = availableCameras.firstOrNull { it.cameraId == selectedCameraId }
                    ?: availableCameras.firstOrNull()
                if (activeInfo != null) {
                    Text(
                        text = activeInfo.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = FfvWhiteSoft
                    )
                }
                if (statusMessage != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) FfvRed else FfvIceBlue
                    )
                }
            }
        }

        // Zoom Slider
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Zoom", style = MaterialTheme.typography.labelSmall, color = FfvMuted)
            Slider(
                value = zoom,
                onValueChange = {
                    zoom = it
                    onZoomChanged(it)
                },
                colors = SliderDefaults.colors(
                    thumbColor = FfvIceBlue,
                    activeTrackColor = FfvIceBlue
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            )
            Text(
                text = String.format("%.1fx", 1f + zoom * 3f),
                style = MaterialTheme.typography.labelSmall,
                color = FfvWhite
            )
        }

        // Shutter + Torch + Switch Lens Controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            IconButton(
                onClick = {
                    val next = !torchOn
                    val ok = onToggleTorch(next)
                    if (ok) torchOn = next
                    else {
                        isError = true
                        statusMessage = "Nincs vaku ezen a lencsén."
                    }
                },
                modifier = Modifier.spatialClickTarget("cam_torch", windowZOrder + 5) {
                    val next = !torchOn
                    if (onToggleTorch(next)) torchOn = next
                }
            ) {
                Icon(
                    imageVector = if (torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    contentDescription = "Vaku",
                    tint = if (torchOn) FfvAmber else FfvWhiteSoft
                )
            }

            // Big Shutter Button
            Box(
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .background(FfvWhite.copy(alpha = 0.25f))
                    .padding(5.dp)
                    .clip(CircleShape)
                    .background(if (cameraActive) FfvWhite else FfvMuted)
                    .testTag("camera_shutter_button")
                    .spatialClickTarget("cam_shutter", windowZOrder + 6) {
                        if (cameraActive) {
                            onCapturePhoto(
                                { uri ->
                                    capturedUris.add(0, uri)
                                    isError = false
                                    statusMessage = "Fotó mentve: Pictures/FFV"
                                },
                                { err ->
                                    isError = true
                                    statusMessage = err
                                }
                            )
                        }
                    }
                    .clickable(enabled = cameraActive) {
                        onCapturePhoto(
                            { uri ->
                                capturedUris.add(0, uri)
                                isError = false
                                statusMessage = "Fotó mentve: Pictures/FFV"
                            },
                            { err ->
                                isError = true
                                statusMessage = err
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "Fotó készítése",
                    tint = FfvVoidBlack,
                    modifier = Modifier.size(28.dp)
                )
            }

            if (availableCameras.size > 1) {
                IconButton(
                    onClick = {
                        val idx = availableCameras.indexOfFirst { it.cameraId == selectedCameraId }
                        val next = availableCameras[(idx + 1) % availableCameras.size]
                        onSelectCamera(next.cameraId)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = "Hátlapi lencse váltás",
                        tint = FfvIceBlue
                    )
                }
            }
        }

        // Thumbnails of photos captured this session
        if (capturedUris.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(capturedUris, key = { it }) { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = "Mentett fotó",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        }
    }
}
