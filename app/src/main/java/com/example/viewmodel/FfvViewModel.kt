package com.example.viewmodel

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import androidx.camera.view.PreviewView
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import com.example.data.audio.SpatialFeedbackManager
import com.example.data.db.FfvDatabase
import com.example.data.db.NoteRepository
import com.example.data.model.BatteryStatus
import com.example.data.model.FfvAppId
import com.example.data.model.FfvSettings
import com.example.data.model.FloatingWindowState
import com.example.data.model.HandTrackingUiState
import com.example.data.model.NoteEntity
import com.example.data.model.RearCameraInfo
import com.example.data.model.TrackingStatus
import com.example.data.preferences.SettingsStore
import com.example.vision.CameraController
import com.example.vision.GestureEngine
import com.example.vision.HandLandmarkerHelper
import com.example.window.VirtualPointerDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class FfvViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = SettingsStore(application)
    private val noteRepository = NoteRepository(FfvDatabase.getInstance(application).noteDao())

    val feedbackManager = SpatialFeedbackManager(application)
    val cameraController = CameraController(application)
    val pointerDispatcher = VirtualPointerDispatcher()
    private val gestureEngine = GestureEngine()

    private val _settings = MutableStateFlow(FfvSettings())
    val settings: StateFlow<FfvSettings> = _settings.asStateFlow()

    val notes: StateFlow<List<NoteEntity>> = noteRepository.allNotes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _availableCameras = MutableStateFlow<List<RearCameraInfo>>(emptyList())
    val availableCameras: StateFlow<List<RearCameraInfo>> = _availableCameras.asStateFlow()

    private val _cameraError = MutableStateFlow<String?>(null)
    val cameraError: StateFlow<String?> = _cameraError.asStateFlow()

    private val _cameraActive = MutableStateFlow(false)
    val cameraActive: StateFlow<Boolean> = _cameraActive.asStateFlow()

    private val _handState = MutableStateFlow(HandTrackingUiState())
    val handState: StateFlow<HandTrackingUiState> = _handState.asStateFlow()

    private val _windows = MutableStateFlow<List<FloatingWindowState>>(emptyList())
    val windows: StateFlow<List<FloatingWindowState>> = _windows.asStateFlow()

    private val _launcherOpen = MutableStateFlow(false)
    val launcherOpen: StateFlow<Boolean> = _launcherOpen.asStateFlow()

    private val _calibrationOpen = MutableStateFlow(false)
    val calibrationOpen: StateFlow<Boolean> = _calibrationOpen.asStateFlow()

    private val _battery = MutableStateFlow(BatteryStatus())
    val battery: StateFlow<BatteryStatus> = _battery.asStateFlow()

    private val _backBannerMessage = MutableStateFlow<String?>(null)
    val backBannerMessage: StateFlow<String?> = _backBannerMessage.asStateFlow()

    private var viewportWidthPx = 1080f
    private var viewportHeightPx = 1920f
    private var viewportWidthDp = 400f
    private var viewportHeightDp = 800f
    private var zCounter = 1

    private var frameCounter = 0
    private var fpsWindowStartMs = SystemClock.uptimeMillis()
    private var currentFps = 0

    private val handLandmarkerHelper = HandLandmarkerHelper(
        context = application,
        onResult = { payload ->
            val now = payload.timestampMs
            frameCounter++
            if (now - fpsWindowStartMs >= 1000L) {
                currentFps = frameCounter
                frameCounter = 0
                fpsWindowStartMs = now
            }

            val cfg = _settings.value
            if (payload.landmarks.isEmpty()) {
                gestureEngine.resetTrackingLost()
                _handState.update {
                    it.copy(
                        status = if (cfg.handTrackingEnabled) TrackingStatus.SEARCHING else TrackingStatus.DISABLED,
                        handsDetected = 0,
                        landmarks = emptyList(),
                        isPinching = false,
                        pinchStrength = 0f,
                        fps = currentFps,
                        inferenceTimeMs = payload.inferenceTimeMs
                    )
                }
                return@HandLandmarkerHelper
            }

            val out = gestureEngine.processLandmarks(
                landmarks = payload.landmarks,
                timestampMs = now,
                sensitivity = cfg.cursorSensitivity,
                smoothing = cfg.cursorSmoothing,
                calibration = cfg.calibration,
                backGestureType = cfg.backGesture
            )

            val screenPosPx = Offset(
                x = out.cursorNormalized.x * viewportWidthPx,
                y = out.cursorNormalized.y * viewportHeightPx
            )

            // Real touchless pointer dispatch onto main thread
            if (out.clickTriggered && out.cursorVisible && !_calibrationOpen.value) {
                viewModelScope.launch {
                    val hit = pointerDispatcher.dispatchClick(screenPosPx)
                    if (hit) feedbackManager.playClick()
                }
            }
            if (out.dragStarted && out.cursorVisible && !_calibrationOpen.value) {
                viewModelScope.launch { pointerDispatcher.startDrag(screenPosPx) }
            }
            if (out.dragDeltaNormalized != Offset.Zero && out.cursorVisible && !_calibrationOpen.value) {
                val deltaPx = Offset(
                    out.dragDeltaNormalized.x * viewportWidthPx,
                    out.dragDeltaNormalized.y * viewportHeightPx
                )
                viewModelScope.launch { pointerDispatcher.updateDrag(deltaPx) }
            }
            if (out.dragEnded) {
                viewModelScope.launch { pointerDispatcher.endDrag() }
            }
            if (out.scrollDeltaY != 0f && out.cursorVisible && !_calibrationOpen.value) {
                val dyPx = out.scrollDeltaY * viewportHeightPx * 0.45f
                viewModelScope.launch { pointerDispatcher.dispatchScroll(screenPosPx, dyPx) }
            }
            if (out.openPalmToggled) {
                feedbackManager.playToggle()
            }
            if (out.backTriggered && !_calibrationOpen.value) {
                viewModelScope.launch { performBackGestureAction() }
            }

            _handState.update {
                it.copy(
                    status = TrackingStatus.TRACKING,
                    errorMessage = null,
                    handsDetected = payload.handsCount,
                    handedness = payload.handedness,
                    landmarks = payload.landmarks,
                    cursorNormalized = out.cursorNormalized,
                    cursorVisible = out.cursorVisible,
                    isPinching = out.isPinching,
                    pinchStrength = out.pinchStrength,
                    currentGesture = out.gesture,
                    lastClickTimestamp = if (out.clickTriggered) now else it.lastClickTimestamp,
                    lastClickPosition = if (out.clickTriggered) out.cursorNormalized else it.lastClickPosition,
                    scrollDeltaY = out.scrollDeltaY,
                    fps = currentFps,
                    inferenceTimeMs = payload.inferenceTimeMs
                )
            }
        },
        onError = { message ->
            _handState.update {
                it.copy(
                    status = TrackingStatus.ERROR,
                    errorMessage = message
                )
            }
        }
    )

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent ?: return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val pct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            _battery.value = BatteryStatus(percent = pct, isCharging = charging)
        }
    }

    init {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { loaded ->
                _settings.value = loaded
                feedbackManager.configure(loaded.soundEnabled, loaded.hapticsEnabled)
                if (!loaded.handTrackingEnabled) {
                    _handState.update { it.copy(status = TrackingStatus.DISABLED, landmarks = emptyList()) }
                }
            }
        }

        runCatching {
            application.registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }
    }

    fun updateViewport(widthPx: Float, heightPx: Float, widthDp: Float, heightDp: Float) {
        viewportWidthPx = widthPx.coerceAtLeast(1f)
        viewportHeightPx = heightPx.coerceAtLeast(1f)
        viewportWidthDp = widthDp.coerceAtLeast(240f)
        viewportHeightDp = heightDp.coerceAtLeast(320f)
    }

    fun bindCameraSession(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val currentSettings = _settings.value
        _cameraError.value = null

        if (currentSettings.handTrackingEnabled) {
            _handState.update { it.copy(status = TrackingStatus.INITIALIZING, errorMessage = null) }
            val ok = handLandmarkerHelper.setup()
            if (ok) {
                _handState.update { it.copy(status = TrackingStatus.SEARCHING) }
            }
        } else {
            handLandmarkerHelper.close()
            _handState.update { it.copy(status = TrackingStatus.DISABLED, landmarks = emptyList()) }
        }

        cameraController.bindCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            selectedCameraId = currentSettings.selectedCameraId,
            handAnalysisEnabled = currentSettings.handTrackingEnabled,
            onFrame = { proxy: ImageProxy ->
                if (_settings.value.handTrackingEnabled) {
                    handLandmarkerHelper.detectAsync(proxy)
                } else {
                    proxy.close()
                }
            },
            onCamerasDiscovered = { list -> _availableCameras.value = list },
            onError = { err ->
                _cameraActive.value = false
                _cameraError.value = err
            }
        )
        _cameraActive.value = true
    }

    fun pauseCameraSession() {
        _cameraActive.value = false
        cameraController.unbind()
        handLandmarkerHelper.close()
    }

    fun updateSettings(transform: (FfvSettings) -> FfvSettings) {
        viewModelScope.launch {
            settingsStore.update(transform)
        }
    }

    fun toggleCursorVisibility() {
        val next = !_handState.value.cursorVisible
        gestureEngine.setCursorVisible(next)
        _handState.update { it.copy(cursorVisible = next) }
        feedbackManager.playToggle()
    }

    fun toggleLauncher() {
        _launcherOpen.value = !_launcherOpen.value
        feedbackManager.playClick()
    }

    fun closeLauncher() {
        _launcherOpen.value = false
    }

    fun openCalibration() {
        _launcherOpen.value = false
        _calibrationOpen.value = true
        feedbackManager.playClick()
    }

    fun closeCalibration() {
        _calibrationOpen.value = false
        feedbackManager.playBack()
    }

    fun performBackGestureAction() {
        feedbackManager.playBack()
        when {
            _calibrationOpen.value -> _calibrationOpen.value = false
            _launcherOpen.value -> _launcherOpen.value = false
            else -> {
                val top = _windows.value.filter { !it.isMinimized }.maxByOrNull { it.zIndex }
                if (top != null) {
                    minimizeWindow(top.id)
                    _backBannerMessage.value = "${top.appId.title(_settings.value.language)} kis méretre téve"
                    viewModelScope.launch {
                        kotlinx.coroutines.delay(1400L)
                        _backBannerMessage.value = null
                    }
                }
            }
        }
    }

    // Window Manager Operations
    fun launchOrFocusApp(appId: FfvAppId) {
        feedbackManager.playClick()
        _launcherOpen.value = false
        val existing = _windows.value.firstOrNull { it.appId == appId }
        if (existing != null) {
            bringToFront(existing.id, restoreIfMinimized = true)
            return
        }

        val cascade = (_windows.value.size % 4) * 18f
        val maxW = (viewportWidthDp - 24f).coerceAtLeast(240f)
        val maxH = (viewportHeightDp - 170f).coerceAtLeast(260f)
        val w = appId.defaultWidthDp.coerceAtMost(maxW)
        val h = appId.defaultHeightDp.coerceAtMost(maxH)
        val startX = (((viewportWidthDp - w) / 2f) + cascade - 18f).coerceIn(8f, (viewportWidthDp - w - 8f).coerceAtLeast(8f))
        val startY = (78f + cascade).coerceIn(68f, (viewportHeightDp - h - 92f).coerceAtLeast(68f))

        zCounter++
        val newWin = FloatingWindowState(
            id = UUID.randomUUID().toString(),
            appId = appId,
            xDp = startX,
            yDp = startY,
            widthDp = w,
            heightDp = h,
            zIndex = zCounter
        )
        _windows.update { it + newWin }
    }

    fun bringToFront(windowId: String, restoreIfMinimized: Boolean = false) {
        zCounter++
        _windows.update { list ->
            list.map { win ->
                if (win.id == windowId) {
                    win.copy(
                        zIndex = zCounter,
                        isMinimized = if (restoreIfMinimized) false else win.isMinimized
                    )
                } else win
            }
        }
    }

    fun moveWindowByDp(windowId: String, dxDp: Float, dyDp: Float) {
        _windows.update { list ->
            list.map { win ->
                if (win.id == windowId && !win.isMaximized) {
                    val nx = (win.xDp + dxDp).coerceIn(-win.widthDp * 0.4f, viewportWidthDp - 80f)
                    val ny = (win.yDp + dyDp).coerceIn(58f, viewportHeightDp - 110f)
                    win.copy(xDp = nx, yDp = ny)
                } else win
            }
        }
    }

    fun resizeWindowByDp(windowId: String, dwDp: Float, dhDp: Float) {
        _windows.update { list ->
            list.map { win ->
                if (win.id == windowId && !win.isMaximized) {
                    val nw = (win.widthDp + dwDp).coerceIn(win.appId.minWidthDp, (viewportWidthDp - 12f).coerceAtLeast(win.appId.minWidthDp))
                    val nh = (win.heightDp + dhDp).coerceIn(win.appId.minHeightDp, (viewportHeightDp - 140f).coerceAtLeast(win.appId.minHeightDp))
                    win.copy(widthDp = nw, heightDp = nh)
                } else win
            }
        }
    }

    fun minimizeWindow(windowId: String) {
        feedbackManager.playClick()
        _windows.update { list ->
            list.map { if (it.id == windowId) it.copy(isMinimized = true) else it }
        }
    }

    fun toggleMaximizeWindow(windowId: String) {
        feedbackManager.playClick()
        zCounter++
        _windows.update { list ->
            list.map { win ->
                if (win.id == windowId) {
                    if (win.isMaximized) {
                        win.copy(
                            isMaximized = false,
                            xDp = win.prevX,
                            yDp = win.prevY,
                            widthDp = win.prevWidth,
                            heightDp = win.prevHeight,
                            zIndex = zCounter
                        )
                    } else {
                        win.copy(
                            isMaximized = true,
                            prevX = win.xDp,
                            prevY = win.yDp,
                            prevWidth = win.widthDp,
                            prevHeight = win.heightDp,
                            zIndex = zCounter
                        )
                    }
                } else win
            }
        }
    }

    fun closeWindow(windowId: String) {
        feedbackManager.playBack()
        _windows.update { list -> list.filterNot { it.id == windowId } }
    }

    fun saveNote(note: NoteEntity) {
        viewModelScope.launch { noteRepository.save(note) }
    }

    fun deleteNote(id: Int) {
        viewModelScope.launch { noteRepository.delete(id) }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { getApplication<Application>().unregisterReceiver(batteryReceiver) }
        handLandmarkerHelper.close()
        cameraController.shutdown()
        feedbackManager.release()
    }
}
