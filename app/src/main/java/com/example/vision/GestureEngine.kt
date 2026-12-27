package com.example.vision

import androidx.compose.ui.geometry.Offset
import com.example.data.model.BackGestureType
import com.example.data.model.CalibrationConfig
import com.example.data.model.DetectedGesture
import com.example.data.model.NormalizedPoint
import kotlin.math.abs
import kotlin.math.hypot

data class GestureFrameOutput(
    val cursorNormalized: Offset,
    val cursorVisible: Boolean,
    val isPinching: Boolean,
    val pinchStrength: Float,
    val pinchDistance: Float,
    val gesture: DetectedGesture,
    val clickTriggered: Boolean,
    val dragStarted: Boolean,
    val dragDeltaNormalized: Offset,
    val dragEnded: Boolean,
    val scrollDeltaY: Float,
    val openPalmToggled: Boolean,
    val backTriggered: Boolean
)

/**
 * Converts real 21-point MediaPipe hand landmarks into smoothed virtual cursor movement,
 * debounced pinch clicks, hold-to-drag deltas, two-finger scroll, open-palm cursor toggle,
 * and a configurable back gesture.
 */
class GestureEngine {

    private var smoothedCursor = Offset(0.5f, 0.5f)
    private var hasInitialCursor = false

    private var wasPinching = false
    private var pinchStartTimeMs = 0L
    private var pinchStartCursor = Offset.Zero
    private var lastPinchCursor = Offset.Zero
    private var isDragging = false
    private var lastClickTimeMs = 0L

    private var prevTwoFingerY: Float? = null

    private var openPalmStartMs = 0L
    private var openPalmCooldownUntilMs = 0L
    private var cursorVisible = true

    private var backHoldStartMs = 0L
    private var backCooldownUntilMs = 0L

    private var swipeHistory = ArrayDeque<Pair<Long, Float>>()

    fun resetTrackingLost() {
        prevTwoFingerY = null
        openPalmStartMs = 0L
        backHoldStartMs = 0L
        swipeHistory.clear()
        if (wasPinching || isDragging) {
            wasPinching = false
            isDragging = false
        }
    }

    fun setCursorVisible(visible: Boolean) {
        cursorVisible = visible
    }

    fun processLandmarks(
        landmarks: List<NormalizedPoint>,
        timestampMs: Long,
        sensitivity: Float,
        smoothing: Float,
        calibration: CalibrationConfig,
        backGestureType: BackGestureType
    ): GestureFrameOutput {
        if (landmarks.size < 21) {
            resetTrackingLost()
            return GestureFrameOutput(
                cursorNormalized = smoothedCursor,
                cursorVisible = cursorVisible,
                isPinching = false,
                pinchStrength = 0f,
                pinchDistance = 1f,
                gesture = DetectedGesture.NONE,
                clickTriggered = false,
                dragStarted = false,
                dragDeltaNormalized = Offset.Zero,
                dragEnded = false,
                scrollDeltaY = 0f,
                openPalmToggled = false,
                backTriggered = false
            )
        }

        val wrist = landmarks[0]
        val thumbTip = landmarks[4]
        val indexMcp = landmarks[5]
        val indexPip = landmarks[6]
        val indexTip = landmarks[8]
        val middlePip = landmarks[10]
        val middleTip = landmarks[12]
        val ringPip = landmarks[14]
        val ringTip = landmarks[16]
        val pinkyPip = landmarks[18]
        val pinkyTip = landmarks[20]

        // Scale-invariant palm reference size so gestures work at near/far hand distances
        val palmSize = dist(wrist, indexMcp).coerceAtLeast(0.08f)

        // Map index tip through calibration bounding box + sensitivity around center
        val rawX = if (calibration.mirrorX) 1f - indexTip.x else indexTip.x
        val rawY = indexTip.y
        val spanX = (calibration.maxX - calibration.minX).coerceAtLeast(0.15f)
        val spanY = (calibration.maxY - calibration.minY).coerceAtLeast(0.15f)
        val normX = ((rawX - calibration.minX) / spanX - 0.5f) * sensitivity + 0.5f
        val normY = ((rawY - calibration.minY) / spanY - 0.5f) * sensitivity + 0.5f
        val clampedTarget = Offset(normX.coerceIn(0f, 1f), normY.coerceIn(0f, 1f))

        // Exponential moving average smoothing (higher smoothing = silkier cursor)
        val alpha = (1f - smoothing.coerceIn(0.05f, 0.88f)).coerceIn(0.12f, 0.92f)
        smoothedCursor = if (!hasInitialCursor) {
            hasInitialCursor = true
            clampedTarget
        } else {
            Offset(
                x = smoothedCursor.x + (clampedTarget.x - smoothedCursor.x) * alpha,
                y = smoothedCursor.y + (clampedTarget.y - smoothedCursor.y) * alpha
            )
        }

        // Finger extension checks (tip further from wrist than PIP joint)
        val indexExtended = dist(wrist, indexTip) > dist(wrist, indexPip) * 1.12f
        val middleExtended = dist(wrist, middleTip) > dist(wrist, middlePip) * 1.12f
        val ringExtended = dist(wrist, ringTip) > dist(wrist, ringPip) * 1.08f
        val pinkyExtended = dist(wrist, pinkyTip) > dist(wrist, pinkyPip) * 1.08f
        val thumbExtended = dist(thumbTip, indexMcp) > palmSize * 0.55f

        val isOpenPalm = indexExtended && middleExtended && ringExtended && pinkyExtended && thumbExtended
        val isFist = !indexExtended && !middleExtended && !ringExtended && !pinkyExtended
        val isTwoFingerPose = indexExtended && middleExtended && !ringExtended && !pinkyExtended
        val isVictoryPose = isTwoFingerPose && dist(indexTip, middleTip) > palmSize * 0.42f
        val isThumbUp = thumbExtended && !indexExtended && !middleExtended && !ringExtended && !pinkyExtended &&
            thumbTip.y < wrist.y - palmSize * 0.3f

        // Pinch distance normalized by palm size (scale invariant)
        val rawPinchDist = dist(thumbTip, indexTip)
        val normalizedPinchDist = rawPinchDist / (palmSize * 2.2f)
        val engageThreshold = calibration.pinchThreshold * 2.2f
        val releaseThreshold = engageThreshold * 1.48f

        val isPinching = if (wasPinching) {
            normalizedPinchDist < releaseThreshold
        } else {
            normalizedPinchDist < engageThreshold
        }
        val pinchStrength = (1f - (normalizedPinchDist - engageThreshold) / (engageThreshold * 1.8f))
            .coerceIn(0f, 1f)

        var clickTriggered = false
        var dragStarted = false
        var dragEnded = false
        var dragDelta = Offset.Zero

        if (isPinching && !wasPinching) {
            pinchStartTimeMs = timestampMs
            pinchStartCursor = smoothedCursor
            lastPinchCursor = smoothedCursor
            isDragging = false
        } else if (isPinching && wasPinching) {
            val heldMs = timestampMs - pinchStartTimeMs
            val movedDist = hypot(
                smoothedCursor.x - pinchStartCursor.x,
                smoothedCursor.y - pinchStartCursor.y
            )
            if (!isDragging && (heldMs > 230L && movedDist > 0.018f)) {
                isDragging = true
                dragStarted = true
            }
            if (isDragging) {
                dragDelta = Offset(
                    smoothedCursor.x - lastPinchCursor.x,
                    smoothedCursor.y - lastPinchCursor.y
                )
            }
            lastPinchCursor = smoothedCursor
        } else if (!isPinching && wasPinching) {
            val heldMs = timestampMs - pinchStartTimeMs
            if (isDragging) {
                dragEnded = true
                isDragging = false
            } else if (heldMs in 20L..550L && (timestampMs - lastClickTimeMs) > 360L) {
                clickTriggered = true
                lastClickTimeMs = timestampMs
            }
        }
        wasPinching = isPinching

        // Two-finger vertical scroll (only when not pinching or doing victory hold)
        var scrollDeltaY = 0f
        if (!isPinching && isTwoFingerPose && dist(indexTip, middleTip) <= palmSize * 0.55f) {
            val midY = (indexTip.y + middleTip.y) * 0.5f
            val prev = prevTwoFingerY
            if (prev != null) {
                val dy = midY - prev
                if (abs(dy) > 0.0025f && abs(dy) < 0.14f) {
                    scrollDeltaY = dy * 2.1f * sensitivity
                }
            }
            prevTwoFingerY = midY
        } else {
            prevTwoFingerY = null
        }

        // Open palm held 950ms toggles cursor visibility
        var openPalmToggled = false
        if (isOpenPalm && !isPinching && timestampMs > openPalmCooldownUntilMs) {
            if (openPalmStartMs == 0L) {
                openPalmStartMs = timestampMs
            } else if (timestampMs - openPalmStartMs > 950L) {
                cursorVisible = !cursorVisible
                openPalmToggled = true
                openPalmStartMs = 0L
                openPalmCooldownUntilMs = timestampMs + 1800L
            }
        } else {
            openPalmStartMs = 0L
        }

        // Configurable Back Gesture
        var backTriggered = false
        if (timestampMs > backCooldownUntilMs && !isPinching) {
            val backCondition = when (backGestureType) {
                BackGestureType.FIST -> isFist
                BackGestureType.VICTORY -> isVictoryPose
                BackGestureType.THUMB_UP -> isThumbUp
                BackGestureType.SWIPE_LEFT -> {
                    swipeHistory.addLast(timestampMs to wrist.x)
                    while (swipeHistory.isNotEmpty() && timestampMs - swipeHistory.first().first > 420L) {
                        swipeHistory.removeFirst()
                    }
                    val first = swipeHistory.firstOrNull()
                    if (first != null && (first.second - wrist.x) > 0.28f && (timestampMs - first.first) in 120L..420L) {
                        swipeHistory.clear()
                        true
                    } else false
                }
            }
            if (backGestureType == BackGestureType.SWIPE_LEFT) {
                if (backCondition) {
                    backTriggered = true
                    backCooldownUntilMs = timestampMs + 1200L
                }
            } else if (backCondition) {
                if (backHoldStartMs == 0L) {
                    backHoldStartMs = timestampMs
                } else if (timestampMs - backHoldStartMs > 520L) {
                    backTriggered = true
                    backHoldStartMs = 0L
                    backCooldownUntilMs = timestampMs + 1400L
                }
            } else {
                backHoldStartMs = 0L
            }
        } else {
            backHoldStartMs = 0L
        }

        val detected = when {
            backTriggered -> DetectedGesture.BACK_GESTURE
            openPalmToggled -> DetectedGesture.OPEN_PALM
            isDragging -> DetectedGesture.PINCH_DRAG
            clickTriggered || isPinching -> DetectedGesture.PINCH_CLICK
            scrollDeltaY != 0f -> DetectedGesture.TWO_FINGER_SCROLL
            isOpenPalm -> DetectedGesture.OPEN_PALM
            indexExtended -> DetectedGesture.POINT
            else -> DetectedGesture.NONE
        }

        return GestureFrameOutput(
            cursorNormalized = smoothedCursor,
            cursorVisible = cursorVisible,
            isPinching = isPinching,
            pinchStrength = pinchStrength,
            pinchDistance = rawPinchDist,
            gesture = detected,
            clickTriggered = clickTriggered,
            dragStarted = dragStarted,
            dragDeltaNormalized = dragDelta,
            dragEnded = dragEnded,
            scrollDeltaY = scrollDeltaY,
            openPalmToggled = openPalmToggled,
            backTriggered = backTriggered
        )
    }

    private fun dist(a: NormalizedPoint, b: NormalizedPoint): Float {
        return hypot(a.x - b.x, a.y - b.y)
    }
}
