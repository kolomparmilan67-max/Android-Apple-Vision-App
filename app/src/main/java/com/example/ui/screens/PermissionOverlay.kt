package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassSurface
import com.example.ui.theme.FfvDeepBlue
import com.example.ui.theme.FfvGreen
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvVoidBlack
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft

@Composable
fun CameraPermissionOverlay(
    permanentlyDenied: Boolean,
    errorText: String?,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onContinueWithoutCamera: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(FfvDeepBlue, FfvVoidBlack)
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            modifier = Modifier.widthIn(max = 420.dp),
            shape = RoundedCornerShape(30.dp),
            alphaMultiplier = 0.94f,
            isFocused = true
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(FfvIceBlue.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = FfvIceBlue,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = "FFV – Future Floating Vision",
                    style = MaterialTheme.typography.headlineSmall,
                    color = FfvWhite,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = errorText
                        ?: "A vegyes valóságú hátlapi átengedéshez és a helyi MediaPipe kézkövetéshez kamerahozzáférés szükséges.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FfvWhiteSoft,
                    textAlign = TextAlign.Center
                )

                // Local privacy badge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(FfvGreen.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = FfvGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "100% helyi feldolgozás • Nincs szerveres feltöltés",
                            style = MaterialTheme.typography.labelSmall,
                            color = FfvGreen,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = if (permanentlyDenied) onOpenSettings else onRequestPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FfvIceBlue,
                        contentColor = FfvVoidBlack
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("grant_camera_button")
                ) {
                    Text(
                        if (permanentlyDenied) "Rendszerbeállítások megnyitása"
                        else "Kamera engedélyezése"
                    )
                }

                OutlinedButton(
                    onClick = onContinueWithoutCamera,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("continue_touch_only_button")
                ) {
                    Text("Folytatás érintésvezérléssel", color = FfvWhiteSoft)
                }

                Text(
                    text = "A kamera nélkül a lebegő ablakok és alkalmazások érintőképernyővel továbbra is működnek.",
                    style = MaterialTheme.typography.labelSmall,
                    color = FfvMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
