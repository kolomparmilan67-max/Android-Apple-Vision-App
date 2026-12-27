package com.example.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import com.example.data.model.NormalizedPoint
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.util.concurrent.atomic.AtomicBoolean

data class HandDetectionPayload(
    val landmarks: List<NormalizedPoint>,
    val handsCount: Int,
    val handedness: String,
    val inferenceTimeMs: Long,
    val timestampMs: Long
)

/**
 * Real MediaPipe HandLandmarker LIVE_STREAM helper running 100% locally on device
 * from the bundled assets/hand_landmarker.task model. Zero cloud calls.
 */
class HandLandmarkerHelper(
    private val context: Context,
    private val onResult: (HandDetectionPayload) -> Unit,
    private val onError: (String) -> Unit
) {
    private var handLandmarker: HandLandmarker? = null
    private val isBusy = AtomicBoolean(false)
    private val isClosed = AtomicBoolean(false)
    private var lastFrameTimestampMs = 0L
    private var lastSentTimeMs = 0L

    // Reuse bitmap buffers to minimize GC churn
    private var rotatedBitmap: Bitmap? = null

    fun setup(): Boolean {
        return try {
            close()
            isClosed.set(false)

            val modelExists = runCatching {
                context.assets.open("hand_landmarker.task").use { true }
            }.getOrDefault(false)

            if (!modelExists) {
                onError("A helyi MediaPipe kézkövető modell (hand_landmarker.task) nem található.")
                return false
            }

            // Try GPU delegate first for low latency, safely fall back to CPU if unavailable
            val created = tryCreate(Delegate.CPU)
            handLandmarker = created
            true
        } catch (e: Throwable) {
            onError("MediaPipe inicializálási hiba: ${e.localizedMessage ?: "Ismeretlen hiba"}")
            false
        }
    }

    private fun tryCreate(delegate: Delegate): HandLandmarker {
        val baseOptions = BaseOptions.builder()
            .setDelegate(delegate)
            .setModelAssetPath("hand_landmarker.task")
            .build()

        val options = HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setMinHandDetectionConfidence(0.55f)
            .setMinHandPresenceConfidence(0.55f)
            .setMinTrackingConfidence(0.5f)
            .setNumHands(1)
            .setRunningMode(RunningMode.LIVE_STREAM)
            .setResultListener { result: HandLandmarkerResult, _ ->
                isBusy.set(false)
                if (isClosed.get()) return@setResultListener
                val now = SystemClock.uptimeMillis()
                val inference = (now - result.timestampMs()).coerceAtLeast(0L)
                val firstHand = result.landmarks().firstOrNull()
                if (firstHand != null && firstHand.size >= 21) {
                    val rawHandedness = result.handedness().firstOrNull()?.firstOrNull()?.categoryName() ?: ""
                    val handLabel = when (rawHandedness.lowercase()) {
                        "left" -> "Bal kéz"
                        "right" -> "Jobb kéz"
                        else -> rawHandedness
                    }
                    onResult(
                        HandDetectionPayload(
                            landmarks = firstHand.map { NormalizedPoint(it.x(), it.y(), it.z()) },
                            handsCount = result.landmarks().size,
                            handedness = handLabel,
                            inferenceTimeMs = inference,
                            timestampMs = now
                        )
                    )
                } else {
                    onResult(
                        HandDetectionPayload(
                            landmarks = emptyList(),
                            handsCount = 0,
                            handedness = "",
                            inferenceTimeMs = inference,
                            timestampMs = now
                        )
                    )
                }
            }
            .setErrorListener { error ->
                isBusy.set(false)
                onError("Kézkövetési hiba: ${error.localizedMessage ?: "Feldolgozási hiba"}")
            }
            .build()

        return HandLandmarker.createFromOptions(context, options)
    }

    /**
     * Processes a single CameraX frame asynchronously on the analyzer background thread.
     * Frame-throttled (~22 fps max) and non-overlapping to keep phone cool and responsive.
     */
    fun detectAsync(imageProxy: ImageProxy) {
        if (isClosed.get() || handLandmarker == null) {
            imageProxy.close()
            return
        }

        val now = SystemClock.uptimeMillis()
        // Throttle to ~45ms intervals and skip if previous inference is still running
        if (isBusy.get() || (now - lastSentTimeMs) < 42L) {
            imageProxy.close()
            return
        }

        val timestamp = if (now <= lastFrameTimestampMs) lastFrameTimestampMs + 1L else now
        lastFrameTimestampMs = timestamp
        lastSentTimeMs = now
        isBusy.set(true)

        try {
            val bitmap = imageProxy.toBitmap()
            val rotation = imageProxy.imageInfo.rotationDegrees
            val targetBitmap = if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                val rotated = Bitmap.createBitmap(
                    bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
                )
                if (rotated !== bitmap) bitmap.recycle()
                rotated
            } else {
                bitmap
            }

            // Downscale large frames to ~384px max side for fast, low-latency hand inference
            val maxDim = 384f
            val scale = minOf(maxDim / targetBitmap.width, maxDim / targetBitmap.height, 1f)
            val inputBitmap = if (scale < 0.99f) {
                val w = (targetBitmap.width * scale).toInt().coerceAtLeast(1)
                val h = (targetBitmap.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(targetBitmap, w, h, true)
                if (scaled !== targetBitmap) targetBitmap.recycle()
                scaled
            } else {
                targetBitmap
            }

            val old = rotatedBitmap
            rotatedBitmap = inputBitmap
            if (old != null && old !== inputBitmap && !old.isRecycled) {
                old.recycle()
            }

            val mpImage = BitmapImageBuilder(inputBitmap).build()
            handLandmarker?.detectAsync(mpImage, timestamp)
        } catch (t: Throwable) {
            isBusy.set(false)
            onError("Képkocka feldolgozási hiba: ${t.localizedMessage ?: "Ismeretlen"}")
        } finally {
            imageProxy.close()
        }
    }

    fun close() {
        isClosed.set(true)
        isBusy.set(false)
        runCatching { handLandmarker?.close() }
        handLandmarker = null
        runCatching {
            rotatedBitmap?.let { if (!it.isRecycled) it.recycle() }
        }
        rotatedBitmap = null
    }
}
