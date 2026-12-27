package com.example.data.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class FfvLanguage(val code: String, val displayName: String) {
    HU("hu", "Magyar"),
    EN("en", "English")
}

enum class BackGestureType(val labelHu: String, val labelEn: String, val descriptionHu: String) {
    FIST(
        labelHu = "Ököl",
        labelEn = "Fist",
        descriptionHu = "Csukd ökölbe a kezed 0,5 mp-re"
    ),
    VICTORY(
        labelHu = "V-jel (béke)",
        labelEn = "Victory sign",
        descriptionHu = "Tartsd fel a mutató- és középső ujjad"
    ),
    THUMB_UP(
        labelHu = "Hüvelykujj fel",
        labelEn = "Thumb up",
        descriptionHu = "Mutass hüvelykujjal felfelé"
    ),
    SWIPE_LEFT(
        labelHu = "Balra legyintés",
        labelEn = "Swipe left",
        descriptionHu = "Gyors vízszintes kézmozdulat balra"
    );

    fun label(lang: FfvLanguage): String = if (lang == FfvLanguage.HU) labelHu else labelEn
}

enum class FfvAppId(
    val titleHu: String,
    val titleEn: String,
    val subtitleHu: String,
    val defaultWidthDp: Float,
    val defaultHeightDp: Float,
    val minWidthDp: Float,
    val minHeightDp: Float
) {
    BROWSER("Böngésző", "Browser", "Valós webes böngészés", 440f, 520f, 290f, 320f),
    NOTES("Jegyzetek", "Notes", "Helyi jegyzetfüzet", 340f, 440f, 260f, 280f),
    CALCULATOR("Számológép", "Calculator", "Térbeli számítás", 300f, 430f, 250f, 350f),
    CLOCK("Óra", "Clock", "Idő, stopper, időzítő", 320f, 400f, 260f, 300f),
    FILES("Fájlkezelő", "Files", "Helyi tárhely", 360f, 460f, 270f, 300f),
    MUSIC("Zenelejátszó", "Music", "Térhangzás és zene", 340f, 440f, 270f, 320f),
    CAMERA("Kamera", "Camera", "Hátlapi fotózás", 340f, 440f, 260f, 320f),
    SETTINGS("Beállítások", "Settings", "FFV rendszer", 380f, 520f, 280f, 340f);

    fun title(lang: FfvLanguage): String = if (lang == FfvLanguage.HU) titleHu else titleEn
}

@Immutable
data class RearCameraInfo(
    val cameraId: String,
    val label: String,
    val lensType: String,
    val focalLengthMm: Float? = null,
    val isDefault: Boolean = false
)

@Immutable
data class CalibrationConfig(
    val minX: Float = 0.08f,
    val maxX: Float = 0.92f,
    val minY: Float = 0.08f,
    val maxY: Float = 0.92f,
    val pinchThreshold: Float = 0.055f,
    val mirrorX: Boolean = false
)

@Immutable
data class FfvSettings(
    val selectedCameraId: String = "",
    val handTrackingEnabled: Boolean = true,
    val showHandSkeleton: Boolean = true,
    val cursorSensitivity: Float = 1.25f,
    val cursorSmoothing: Float = 0.35f,
    val backGesture: BackGestureType = BackGestureType.FIST,
    val windowTransparency: Float = 0.80f,
    val uiBrightness: Float = 1.0f,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val language: FfvLanguage = FfvLanguage.HU,
    val calibration: CalibrationConfig = CalibrationConfig(),
    val headsetGuideEnabled: Boolean = false
)

enum class TrackingStatus {
    DISABLED,
    INITIALIZING,
    SEARCHING,
    TRACKING,
    ERROR
}

enum class DetectedGesture(val labelHu: String, val labelEn: String) {
    NONE("Nincs", "None"),
    POINT("Mutatás", "Point"),
    PINCH_CLICK("Csippentés", "Pinch Click"),
    PINCH_DRAG("Húzás", "Drag"),
    TWO_FINGER_SCROLL("Görgetés", "Scroll"),
    OPEN_PALM("Nyitott tenyér", "Open Palm"),
    BACK_GESTURE("Vissza", "Back");

    fun label(lang: FfvLanguage): String = if (lang == FfvLanguage.HU) labelHu else labelEn
}

@Immutable
data class NormalizedPoint(val x: Float, val y: Float, val z: Float = 0f)

@Immutable
data class HandTrackingUiState(
    val status: TrackingStatus = TrackingStatus.INITIALIZING,
    val errorMessage: String? = null,
    val handsDetected: Int = 0,
    val handedness: String = "",
    val landmarks: List<NormalizedPoint> = emptyList(),
    val cursorNormalized: Offset = Offset(0.5f, 0.5f),
    val cursorVisible: Boolean = true,
    val isPinching: Boolean = false,
    val pinchStrength: Float = 0f,
    val currentGesture: DetectedGesture = DetectedGesture.NONE,
    val lastClickTimestamp: Long = 0L,
    val lastClickPosition: Offset = Offset.Zero,
    val scrollDeltaY: Float = 0f,
    val fps: Int = 0,
    val inferenceTimeMs: Long = 0L
)

@Immutable
data class FloatingWindowState(
    val id: String,
    val appId: FfvAppId,
    val xDp: Float,
    val yDp: Float,
    val widthDp: Float,
    val heightDp: Float,
    val zIndex: Int,
    val isMinimized: Boolean = false,
    val isMaximized: Boolean = false,
    val prevX: Float = xDp,
    val prevY: Float = yDp,
    val prevWidth: Float = widthDp,
    val prevHeight: Float = heightDp
)

@Immutable
data class BrowserTab(
    val id: String,
    val title: String,
    val url: String,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val zoomPercent: Int = 100
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val content: String,
    val colorIndex: Int = 0,
    val isPinned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
data class AudioTrackItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val isBuiltInAmbient: Boolean,
    val ambientFreqHz: Float = 0f,
    val uriString: String? = null
)

@Immutable
data class LocalFileEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val mimeType: String,
    val contentUri: String? = null
)

@Immutable
data class BatteryStatus(
    val percent: Int = 100,
    val isCharging: Boolean = false
)
