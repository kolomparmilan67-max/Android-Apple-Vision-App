package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.DetectedGesture
import com.example.data.model.FfvLanguage
import com.example.data.model.HandTrackingUiState
import com.example.data.model.TrackingStatus
import com.example.ui.theme.FfvGreen
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvWhite
import kotlin.math.roundToInt

private val HAND_CONNECTIONS = listOf(
    0 to 1, 1 to 2, 2 to 3, 3 to 4,
    0 to 5, 5 to 6, 6 to 7, 7 to 8,
    5 to 9, 9 to 10, 10 to 11, 11 to 12,
    9 to 13, 13 to 14, 14 to 15, 15 to 16,
    13 to 17, 17 to 18, 18 to 19, 19 to 20,
    0 to 17
)

/**
 * Renders the real MediaPipe 21-point hand skeleton (optional), smoothed floating virtual cursor,
 * pinch progress arc, click ripple burst animation, and live gesture feedback badge.
 */
@Composable
fun HandCursorOverlay(
    handState: HandTrackingUiState,
    showSkeleton: Boolean,
    mirrorX: Boolean,
    language: FfvLanguage,
    modifier: Modifier = Modifier
) {
    val rippleProgress = remember { Animatable(1f) }
    val density = LocalDensity.current

    LaunchedEffect(handState.lastClickTimestamp) {
        if (handState.lastClickTimestamp > 0L) {
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(1f, animationSpec = tween(durationMillis = 420))
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Optional real-time MediaPipe 21-point skeleton overlay
            if (showSkeleton && handState.landmarks.size >= 21) {
                fun pt(i: Int): Offset {
                    val p = handState.landmarks[i]
                    val px = if (mirrorX) 1f - p.x else p.x
                    return Offset(px * w, p.y * h)
                }

                for ((a, b) in HAND_CONNECTIONS) {
                    drawLine(
                        color = FfvIceBlue.copy(alpha = 0.42f),
                        start = pt(a),
                        end = pt(b),
                        strokeWidth = 2.5f,
                        cap = StrokeCap.Round
                    )
                }
                for (i in 0 until 21) {
                    val isTip = i == 4 || i == 8 || i == 12 || i == 16 || i == 20
                    drawCircle(
                        color = if (isTip) FfvGreen else FfvWhite.copy(alpha = 0.72f),
                        radius = if (isTip) 7f else 4f,
                        center = pt(i)
                    )
                }
            }

            // Click Ripple Burst Animation
            if (rippleProgress.value < 0.99f) {
                val clickPos = Offset(handState.lastClickPosition.x * w, handState.lastClickPosition.y * h)
                val p = rippleProgress.value
                drawCircle(
                    color = FfvIceBlue.copy(alpha = (1f - p) * 0.85f),
                    radius = 18f + p * 68f,
                    center = clickPos,
                    style = Stroke(width = 4f * (1f - p * 0.6f))
                )
            }

            // Virtual Cursor following smoothed index fingertip
            if (handState.cursorVisible && handState.status == TrackingStatus.TRACKING) {
                val cx = handState.cursorNormalized.x * w
                val cy = handState.cursorNormalized.y * h
                val center = Offset(cx, cy)

                val outerRadius = if (handState.isPinching) 20f else 26f
                val accent = when {
                    handState.currentGesture == DetectedGesture.PINCH_DRAG -> FfvGreen
                    handState.isPinching -> FfvIceBlue
                    handState.currentGesture == DetectedGesture.TWO_FINGER_SCROLL -> Color(0xFFFFD60A)
                    else -> FfvWhite
                }

                // Soft outer halo
                drawCircle(
                    color = accent.copy(alpha = 0.16f),
                    radius = outerRadius + 10f,
                    center = center
                )

                // Ring border
                drawCircle(
                    color = accent.copy(alpha = 0.92f),
                    radius = outerRadius,
                    center = center,
                    style = Stroke(width = if (handState.isPinching) 5f else 3f)
                )

                // Pinch progress arc
                if (handState.pinchStrength > 0.12f) {
                    val arcR = outerRadius + 6f
                    drawArc(
                        color = FfvIceBlue,
                        startAngle = -90f,
                        sweepAngle = 360f * handState.pinchStrength.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = Offset(cx - arcR, cy - arcR),
                        size = Size(arcR * 2, arcR * 2),
                        style = Stroke(width = 4f, cap = StrokeCap.Round)
                    )
                }

                // Precision center dot
                drawCircle(
                    color = if (handState.isPinching) FfvGreen else FfvIceBlue,
                    radius = if (handState.isPinching) 7f else 5f,
                    center = center
                )
            }
        }

        // Subtle gesture tag at top-center while actively gesturing
        if (handState.cursorVisible && handState.status == TrackingStatus.TRACKING &&
            handState.currentGesture != DetectedGesture.NONE &&
            handState.currentGesture != DetectedGesture.POINT
        ) {
            Box(
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.TopCenter)
                    .padding(top = 92.dp)
            ) {
                GlassSurface(shape = RoundedCornerShape(16.dp), alphaMultiplier = 0.90f) {
                    Text(
                        text = buildString {
                            append(handState.currentGesture.label(language))
                            if (handState.handedness.isNotBlank()) {
                                append(" · ")
                                append(handState.handedness)
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = FfvIceBlue,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
