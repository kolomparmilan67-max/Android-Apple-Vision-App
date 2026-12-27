package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.model.FfvLanguage
import com.example.data.model.FloatingWindowState
import com.example.ui.theme.FfvAmber
import com.example.ui.theme.FfvGreen
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvRed
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft
import com.example.window.spatialClickTarget
import com.example.window.spatialDragTarget
import kotlin.math.roundToInt

/**
 * VisionOS-inspired floating spatial window supporting touch & hand-tracking move,
 * corner resize, minimize, maximize/restore, close, and bring-to-front z-ordering.
 */
@Composable
fun FloatingWindowFrame(
    windowState: FloatingWindowState,
    appIcon: ImageVector,
    language: FfvLanguage,
    isFocused: Boolean,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    safeTopDp: Float,
    safeBottomDp: Float,
    onBringToFront: () -> Unit,
    onMoveByDp: (Float, Float) -> Unit,
    onResizeByDp: (Float, Float) -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current

    val targetX = if (windowState.isMaximized) 8.dp else windowState.xDp.dp
    val targetY = if (windowState.isMaximized) (safeTopDp + 8f).dp else windowState.yDp.dp
    val targetW = if (windowState.isMaximized) (viewportWidthDp - 16f).coerceAtLeast(240f).dp else windowState.widthDp.dp
    val targetH = if (windowState.isMaximized) {
        (viewportHeightDp - safeTopDp - safeBottomDp - 16f).coerceAtLeast(220f).dp
    } else {
        windowState.heightDp.dp
    }

    val animX by animateDpAsState(targetX, spring(stiffness = Spring.StiffnessMediumLow), label = "wx")
    val animY by animateDpAsState(targetY, spring(stiffness = Spring.StiffnessMediumLow), label = "wy")
    val animW by animateDpAsState(targetW, spring(stiffness = Spring.StiffnessMediumLow), label = "ww")
    val animH by animateDpAsState(targetH, spring(stiffness = Spring.StiffnessMediumLow), label = "wh")

    AnimatedVisibility(
        visible = !windowState.isMinimized,
        enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) + scaleIn(initialScale = 0.90f),
        exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) + scaleOut(targetScale = 0.88f),
        modifier = Modifier
            .zIndex(windowState.zIndex.toFloat())
            .offset {
                IntOffset(
                    x = with(density) { animX.roundToPx() },
                    y = with(density) { animY.roundToPx() }
                )
            }
            .width(animW)
            .height(animH)
    ) {
        val windowBaseZ = windowState.zIndex * 10
        GlassSurface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("window_${windowState.appId.name.lowercase()}")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onBringToFront
                ),
            shape = RoundedCornerShape(24.dp),
            isFocused = isFocused,
            elevation = if (isFocused) 20.dp else 10.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Draggable Glass Titlebar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .background(
                            if (isFocused) FfvIceBlue.copy(alpha = 0.11f)
                            else Color.White.copy(alpha = 0.04f)
                        )
                        .spatialDragTarget(
                            id = "win_drag_${windowState.id}",
                            zOrder = windowBaseZ + 2,
                            onDragDelta = { deltaPx ->
                                if (!windowState.isMaximized) {
                                    onBringToFront()
                                    val dxDp = deltaPx.x / density.density
                                    val dyDp = deltaPx.y / density.density
                                    onMoveByDp(dxDp, dyDp)
                                }
                            }
                        )
                        .pointerInput(windowState.id, windowState.isMaximized) {
                            detectDragGestures(
                                onDragStart = { onBringToFront() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (!windowState.isMaximized) {
                                        onMoveByDp(dragAmount.x / density.density, dragAmount.y / density.density)
                                    }
                                }
                            )
                        }
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(FfvIceBlue.copy(alpha = if (isFocused) 0.24f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = appIcon,
                            contentDescription = windowState.appId.title(language),
                            tint = if (isFocused) FfvIceBlue else FfvWhiteSoft,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Text(
                        text = windowState.appId.title(language),
                        style = MaterialTheme.typography.titleMedium,
                        color = FfvWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    // Window controls (48dp touch target preserved via unsized IconButton)
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier
                            .testTag("window_minimize_${windowState.appId.name.lowercase()}")
                            .spatialClickTarget("win_min_${windowState.id}", windowBaseZ + 5, onMinimize)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(FfvAmber.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Minimize,
                                contentDescription = if (language == FfvLanguage.HU) "Kis méretre" else "Minimize",
                                tint = FfvAmber,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleMaximize,
                        modifier = Modifier
                            .testTag("window_maximize_${windowState.appId.name.lowercase()}")
                            .spatialClickTarget("win_max_${windowState.id}", windowBaseZ + 5, onToggleMaximize)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(FfvGreen.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (windowState.isMaximized) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                                contentDescription = if (windowState.isMaximized) "Visszaállítás" else "Teljes méret",
                                tint = FfvGreen,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .testTag("window_close_${windowState.appId.name.lowercase()}")
                            .spatialClickTarget("win_close_${windowState.id}", windowBaseZ + 5, onClose)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(FfvRed.copy(alpha = 0.26f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (language == FfvLanguage.HU) "Bezárás" else "Close",
                                tint = FfvRed,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // Hairline divider
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = if (isFocused) 0.16f else 0.08f))
                )

                // Window Body
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    content()
                }
            }

            // Corner Resize Handle (active when not maximized)
            if (!windowState.isMaximized) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(48.dp)
                        .spatialDragTarget(
                            id = "win_resize_${windowState.id}",
                            zOrder = windowBaseZ + 6,
                            onDragDelta = { deltaPx ->
                                onBringToFront()
                                onResizeByDp(deltaPx.x / density.density, deltaPx.y / density.density)
                            }
                        )
                        .pointerInput(windowState.id) {
                            detectDragGestures(
                                onDragStart = { onBringToFront() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    onResizeByDp(dragAmount.x / density.density, dragAmount.y / density.density)
                                }
                            )
                        },
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = if (language == FfvLanguage.HU) "Átméretezés" else "Resize",
                        tint = FfvWhiteSoft.copy(alpha = 0.55f),
                        modifier = Modifier
                            .padding(6.dp)
                            .size(16.dp)
                    )
                }
            }
        }
    }
}
