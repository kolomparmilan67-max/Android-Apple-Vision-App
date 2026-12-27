package com.example.vision

import android.content.ContentValues
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.model.RearCameraInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Manages real CameraX rear-camera passthrough, rear lens enumeration & selection,
 * throttled ImageAnalysis for MediaPipe, and real ImageCapture for the FFV Camera app.
 */
class CameraController(private val context: Context) {

    private val analyzerExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    private var boundCamera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null

    @OptIn(ExperimentalCamera2Interop::class)
    fun enumerateRearCameras(provider: ProcessCameraProvider): List<RearCameraInfo> {
        val list = mutableListOf<RearCameraInfo>()
        for (info in provider.availableCameraInfos) {
            if (info.lensFacing != CameraSelector.LENS_FACING_BACK) continue
            val c2 = runCatching { Camera2CameraInfo.from(info) }.getOrNull() ?: continue
            val cameraId = c2.cameraId
            val focalLengths = runCatching {
                c2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
            }.getOrNull()
            val primaryFocal = focalLengths?.firstOrNull()
            val lensType = when {
                primaryFocal == null -> "Hátlapi kamera"
                primaryFocal < 2.6f -> "Ultraszéles látószög"
                primaryFocal > 6.5f -> "Telefotó"
                else -> "Fő hátlapi kamera"
            }
            val focalSuffix = primaryFocal?.let { String.format(Locale.US, " (%.1f mm)", it) } ?: ""
            list.add(
                RearCameraInfo(
                    cameraId = cameraId,
                    label = "$lensType #$cameraId$focalSuffix",
                    lensType = lensType,
                    focalLengthMm = primaryFocal,
                    isDefault = list.isEmpty()
                )
            )
        }
        return list
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        selectedCameraId: String,
        handAnalysisEnabled: Boolean,
        onFrame: (androidx.camera.core.ImageProxy) -> Unit,
        onCamerasDiscovered: (List<RearCameraInfo>) -> Unit,
        onError: (String) -> Unit
    ) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider

                val rearCameras = enumerateRearCameras(provider)
                onCamerasDiscovered(rearCameras)

                val selector = if (selectedCameraId.isNotBlank() && rearCameras.any { it.cameraId == selectedCameraId }) {
                    CameraSelector.Builder()
                        .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                        .addCameraFilter { infos ->
                            infos.filter { info ->
                                runCatching { Camera2CameraInfo.from(info).cameraId == selectedCameraId }.getOrDefault(false)
                            }.ifEmpty { infos }
                        }
                        .build()
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                if (!provider.hasCamera(selector)) {
                    onError("Nem található elérhető hátlapi kamera ezen az eszközön.")
                    return@addListener
                }

                provider.unbindAll()

                val preview = Preview.Builder()
                    .build()
                    .also { it.surfaceProvider = previewView.surfaceProvider }

                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                imageCapture = capture

                val useCases = mutableListOf<androidx.camera.core.UseCase>(preview, capture)

                if (handAnalysisEnabled) {
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .setResolutionSelector(
                            ResolutionSelector.Builder()
                                .setResolutionStrategy(
                                    ResolutionStrategy(
                                        Size(480, 360),
                                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                    )
                                )
                                .build()
                        )
                        .build()
                    analysis.setAnalyzer(analyzerExecutor) { proxy ->
                        onFrame(proxy)
                    }
                    imageAnalysis = analysis
                    useCases.add(analysis)
                } else {
                    imageAnalysis = null
                }

                boundCamera = provider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    *useCases.toTypedArray()
                )
            } catch (e: Throwable) {
                onError("Kamera indítási hiba: ${e.localizedMessage ?: "Ismeretlen hiba"}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun setTorchEnabled(enabled: Boolean): Boolean {
        val cam = boundCamera ?: return false
        if (!cam.cameraInfo.hasFlashUnit()) return false
        cam.cameraControl.enableTorch(enabled)
        return true
    }

    fun setLinearZoom(zoom: Float) {
        boundCamera?.cameraControl?.setLinearZoom(zoom.coerceIn(0f, 1f))
    }

    fun hasFlashUnit(): Boolean = boundCamera?.cameraInfo?.hasFlashUnit() == true

    fun capturePhotoToGallery(
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val capture = imageCapture ?: run {
            onError("A kamera még nem áll készen a fényképezéshez.")
            return
        }
        val name = "FFV_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg"
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FFV")
            }
        }
        val outputOptions = ImageCapture.OutputFileOptions.Builder(
            context.contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            contentValues
        ).build()

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val uri = outputFileResults.savedUri?.toString() ?: name
                    onSuccess(uri)
                }

                override fun onError(exception: ImageCaptureException) {
                    onError("Fotó mentési hiba: ${exception.localizedMessage ?: "Sikertelen mentés"}")
                }
            }
        )
    }

    fun unbind() {
        runCatching { cameraProvider?.unbindAll() }
        boundCamera = null
        imageAnalysis = null
        imageCapture = null
    }

    fun shutdown() {
        unbind()
        runCatching { analyzerExecutor.shutdownNow() }
    }
}
