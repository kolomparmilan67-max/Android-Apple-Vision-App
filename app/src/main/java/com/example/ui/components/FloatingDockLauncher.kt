package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FfvAppId
import com.example.data.model.FfvLanguage
import com.example.data.model.FloatingWindowState
import com.example.ui.theme.FfvAmber
import com.example.ui.theme.FfvGreen
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMint
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvPurple
import com.example.ui.theme.FfvRed
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft
import com.example.window.spatialClickTarget

fun ffvAppIcon(appId: FfvAppId): ImageVector = when (appId) {
    FfvAppId.BROWSER -> Icons.Rounded.Language
    FfvAppId.NOTES -> Icons.Rounded.Description
    FfvAppId.CALCULATOR -> Icons.Rounded.Calculate
    FfvAppId.CLOCK -> Icons.Rounded.Schedule
    FfvAppId.FILES -> Icons.Rounded.Folder
    FfvAppId.MUSIC -> Icons.Rounded.MusicNote
    FfvAppId.CAMERA -> Icons.Rounded.PhotoCamera
    FfvAppId.SETTINGS -> Icons.Rounded.Settings
}

fun ffvAppAccent(appId: FfvAppId): Color = when (appId) {
    FfvAppId.BROWSER -> FfvIceBlue
    FfvAppId.NOTES -> FfvAmber
    FfvAppId.CALCULATOR -> FfvMint
    FfvAppId.CLOCK -> FfvWhite
    FfvAppId.FILES -> Color(0xFF5E9BFF)
    FfvAppId.MUSIC -> FfvPurple
    FfvAppId.CAMERA -> FfvGreen
    FfvAppId.SETTINGS -> FfvWhiteSoft
}

/**
 * Floating spatial bottom dock showing quick app launch icons with open/minimized indicators.
 */
@Composable
fun FloatingDockLauncher(
    openWindows: List<FloatingWindowState>,
    language: FfvLanguage,
    launcherOpen: Boolean,
    onToggleLauncher: () -> Unit,
    onLaunchApp: (FfvAppId) -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSurface(
        modifier = modifier.widthIn(max = 620.dp),
        shape = RoundedCornerShape(32.dp),
        alphaMultiplier = 0.90f,
        elevation = 16.dp
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // App Grid Launcher Toggle
            IconButton(
                onClick = onToggleLauncher,
                modifier = Modifier
                    .testTag("dock_launcher_toggle")
                    .spatialClickTarget("dock_launcher", 990, onToggleLauncher)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (launcherOpen) FfvIceBlue.copy(alpha = 0.30f)
                            else Color.White.copy(alpha = 0.12f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = if (language == FfvLanguage.HU) "Alkalmazások" else "Apps",
                        tint = if (launcherOpen) FfvIceBlue else FfvWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(width = 1.dp, height = 28.dp)
                    .background(Color.White.copy(alpha = 0.18f))
            )

            FfvAppId.entries.forEach { appId ->
                val win = openWindows.firstOrNull { it.appId == appId }
                val isOpen = win != null
                val isMinimized = win?.isMinimized == true
                val accent = ffvAppAccent(appId)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .testTag("dock_app_${appId.name.lowercase()}")
                        .spatialClickTarget("dock_${appId.name}", 990) { onLaunchApp(appId) }
                        .clickable { onLaunchApp(appId) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = if (isOpen && !isMinimized) 0.28f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = ffvAppIcon(appId),
                            contentDescription = appId.title(language),
                            tint = if (isOpen && !isMinimized) accent else FfvWhiteSoft,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .size(if (isOpen) 5.dp else 4.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isMinimized -> FfvAmber
                                    isOpen -> FfvIceBlue
                                    else -> Color.Transparent
                                }
                            )
                    )
                }
            }
        }
    }
}

/**
 * VisionOS-inspired floating app launcher grid overlay.
 */
@Composable
fun SpatialAppLauncherOverlay(
    visible: Boolean,
    language: FfvLanguage,
    onLaunchApp: (FfvAppId) -> Unit,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.90f, animationSpec = spring()),
        exit = fadeOut() + scaleOut(targetScale = 0.92f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassSurface(
                modifier = Modifier.widthIn(max = 520.dp),
                shape = RoundedCornerShape(30.dp),
                alphaMultiplier = 0.94f,
                isFocused = true,
                elevation = 24.dp
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Future Floating Vision",
                                style = MaterialTheme.typography.headlineSmall,
                                color = FfvWhite
                            )
                            Text(
                                text = if (language == FfvLanguage.HU)
                                    "Válassz egy lebegő alkalmazást"
                                else
                                    "Launch a spatial app",
                                style = MaterialTheme.typography.bodySmall,
                                color = FfvMuted
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .testTag("launcher_close_button")
                                .spatialClickTarget("launcher_close", 1000, onDismiss)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Bezárás",
                                tint = FfvWhiteSoft
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(270.dp)
                    ) {
                        items(FfvAppId.entries, key = { it.name }) { appId ->
                            val accent = ffvAppAccent(appId)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .testTag("launcher_item_${appId.name.lowercase()}")
                                    .spatialClickTarget("launch_grid_${appId.name}", 1000) {
                                        onLaunchApp(appId)
                                        onDismiss()
                                    }
                                    .clickable {
                                        onLaunchApp(appId)
                                        onDismiss()
                                    }
                                    .padding(vertical = 14.dp, horizontal = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = ffvAppIcon(appId),
                                        contentDescription = appId.title(language),
                                        tint = accent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = appId.title(language),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = FfvWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = appId.subtitleHu,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FfvMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
