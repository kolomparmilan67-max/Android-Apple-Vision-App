package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FfvAppId
import com.example.data.model.FfvLanguage
import com.example.data.model.TrackingStatus
import com.example.ui.apps.BrowserApp
import com.example.ui.apps.CalculatorApp
import com.example.ui.apps.CameraApp
import com.example.ui.apps.ClockApp
import com.example.ui.apps.FileManagerApp
import com.example.ui.apps.MusicPlayerApp
import com.example.ui.apps.NotesApp
import com.example.ui.apps.SettingsApp
import com.example.ui.components.FloatingDockLauncher
import com.example.ui.components.FloatingWindowFrame
import com.example.ui.components.GlassSurface
import com.example.ui.components.HandCursorOverlay
import com.example.ui.components.SpatialAppLauncherOverlay
import com.example.ui.components.SystemStatusBar
import com.example.ui.components.ffvAppAccent
import com.example.ui.components.ffvAppIcon
import com.example.ui.theme.FfvDeepBlue
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvRed
import com.example.ui.theme.FfvTheme
import com.example.ui.theme.FfvVoidBlack
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft
import com.example.viewmodel.FfvViewModel
import com.example.window.LocalVirtualPointer
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FfvHomeScreen(viewModel: FfvViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val handState by viewModel.handState.collectAsStateWithLifecycle()
    val windows by viewModel.windows.collectAsStateWithLifecycle()
    val availableCameras by viewModel.availableCameras.collectAsStateWithLifecycle()
    val cameraError by viewModel.cameraError.collectAsStateWithLifecycle()
    val cameraActive by viewModel.cameraActive.collectAsStateWithLifecycle()
    val launcherOpen by viewModel.launcherOpen.collectAsStateWithLifecycle()
    val calibrationOpen by viewModel.calibrationOpen.collectAsStateWithLifecycle()
    val battery by viewModel.battery.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val backBanner by viewModel.backBannerMessage.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var touchFallbackAccepted by remember { mutableStateOf(false) }
    var permanentlyDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) permanentlyDenied = true
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    // Rebind CameraX whenever camera permission, selected rear lens, or hand tracking toggle changes
    LaunchedEffect(hasCameraPermission, settings.selectedCameraId, settings.handTrackingEnabled) {
        if (hasCameraPermission) {
            viewModel.bindCameraSession(lifecycleOwner, previewView)
        } else {
            viewModel.pauseCameraSession()
        }
    }

    // Handle app pause/resume gracefully so camera & MediaPipe release battery/memory cleanly
    DisposableEffect(lifecycleOwner, hasCameraPermission) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    hasCameraPermission = granted
                    if (granted) viewModel.bindCameraSession(lifecycleOwner, previewView)
                }
                Lifecycle.Event.ON_PAUSE -> viewModel.pauseCameraSession()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = launcherOpen || calibrationOpen) {
        when {
            calibrationOpen -> viewModel.closeCalibration()
            launcherOpen -> viewModel.closeLauncher()
        }
    }

    FfvTheme(windowOpacity = settings.windowTransparency) {
        CompositionLocalProvider(LocalVirtualPointer provides viewModel.pointerDispatcher) {
            if (!hasCameraPermission && !touchFallbackAccepted) {
                CameraPermissionOverlay(
                    permanentlyDenied = permanentlyDenied,
                    errorText = cameraError,
                    onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onOpenSettings = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    },
                    onContinueWithoutCamera = { touchFallbackAccepted = true }
                )
            } else {
                val topInsetDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding().value
                val bottomInsetDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().value

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(FfvVoidBlack)
                        .onSizeChanged { sz ->
                            viewModel.updateViewport(
                                widthPx = sz.width.toFloat(),
                                heightPx = sz.height.toFloat(),
                                widthDp = sz.width / density.density,
                                heightDp = sz.height / density.density
                            )
                        }
                ) {
                    val vw = maxWidth.value
                    val vh = maxHeight.value

                    // Layer 1: REAL Rear Camera Passthrough OR Subtle Spatial Fallback Backdrop
                    if (hasCameraPermission) {
                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(FfvDeepBlue, FfvVoidBlack)
                                    )
                                )
                        )
                    }

                    // Adaptive UI Brightness Veil
                    val dimAlpha = (1f - settings.uiBrightness).coerceIn(0f, 0.55f)
                    if (dimAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = dimAlpha))
                        )
                    }

                    // Optional DIY Headset Center Alignment Guide
                    if (settings.headsetGuideEnabled) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            drawLine(FfvIceBlue.copy(alpha = 0.28f), Offset(cx, 0f), Offset(cx, size.height), 1.5f)
                            drawCircle(FfvIceBlue.copy(alpha = 0.45f), radius = 14f, center = Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                        }
                    }

                    // Layer 2: Ambient Spatial Clock & Welcome Quick-Launch when desktop is empty
                    val anyVisibleWindow = windows.any { !it.isMinimized }
                    if (!anyVisibleWindow && !launcherOpen && !calibrationOpen) {
                        SpatialEmptyWorkspaceHub(
                            language = settings.language,
                            onLaunchApp = { viewModel.launchOrFocusApp(it) },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    // Layer 3: Floating Multi-Window System
                    val maxZ = windows.filter { !it.isMinimized }.maxOfOrNull { it.zIndex } ?: -1
                    windows.forEach { win ->
                        FloatingWindowFrame(
                            windowState = win,
                            appIcon = ffvAppIcon(win.appId),
                            language = settings.language,
                            isFocused = win.zIndex == maxZ,
                            viewportWidthDp = vw,
                            viewportHeightDp = vh,
                            safeTopDp = topInsetDp + 58f,
                            safeBottomDp = bottomInsetDp + 84f,
                            onBringToFront = { viewModel.bringToFront(win.id) },
                            onMoveByDp = { dx, dy -> viewModel.moveWindowByDp(win.id, dx, dy) },
                            onResizeByDp = { dw, dh -> viewModel.resizeWindowByDp(win.id, dw, dh) },
                            onMinimize = { viewModel.minimizeWindow(win.id) },
                            onToggleMaximize = { viewModel.toggleMaximizeWindow(win.id) },
                            onClose = { viewModel.closeWindow(win.id) }
                        ) {
                            when (win.appId) {
                                FfvAppId.BROWSER -> BrowserApp(
                                    language = settings.language,
                                    windowZOrder = win.zIndex * 10,
                                    onFeedbackClick = { viewModel.feedbackManager.playClick() }
                                )
                                FfvAppId.NOTES -> NotesApp(
                                    notes = notes,
                                    language = settings.language,
                                    windowZOrder = win.zIndex * 10,
                                    onSaveNote = viewModel::saveNote,
                                    onDeleteNote = viewModel::deleteNote
                                )
                                FfvAppId.CALCULATOR -> CalculatorApp(
                                    windowZOrder = win.zIndex * 10,
                                    onFeedbackClick = { viewModel.feedbackManager.playClick() }
                                )
                                FfvAppId.CLOCK -> ClockApp(
                                    language = settings.language,
                                    windowZOrder = win.zIndex * 10,
                                    onTimerFinished = { viewModel.feedbackManager.playTimerDone() }
                                )
                                FfvAppId.FILES -> FileManagerApp(
                                    language = settings.language,
                                    windowZOrder = win.zIndex * 10
                                )
                                FfvAppId.MUSIC -> MusicPlayerApp(
                                    language = settings.language,
                                    windowZOrder = win.zIndex * 10,
                                    feedbackManager = viewModel.feedbackManager
                                )
                                FfvAppId.CAMERA -> CameraApp(
                                    cameraActive = cameraActive && hasCameraPermission,
                                    availableCameras = availableCameras,
                                    selectedCameraId = settings.selectedCameraId,
                                    language = settings.language,
                                    windowZOrder = win.zIndex * 10,
                                    onSelectCamera = { id -> viewModel.updateSettings { it.copy(selectedCameraId = id) } },
                                    onToggleTorch = { on -> viewModel.cameraController.setTorchEnabled(on) },
                                    onZoomChanged = { z -> viewModel.cameraController.setLinearZoom(z) },
                                    onCapturePhoto = { ok, err -> viewModel.cameraController.capturePhotoToGallery(ok, err) }
                                )
                                FfvAppId.SETTINGS -> SettingsApp(
                                    settings = settings,
                                    availableCameras = availableCameras,
                                    windowZOrder = win.zIndex * 10,
                                    onUpdateSettings = viewModel::updateSettings,
                                    onOpenCalibration = viewModel::openCalibration
                                )
                            }
                        }
                    }

                    // Layer 4: Top Floating System Status Bar
                    SystemStatusBar(
                        battery = battery,
                        cameraActive = cameraActive && hasCameraPermission,
                        handState = handState,
                        language = settings.language,
                        onToggleCursor = viewModel::toggleCursorVisibility,
                        onOpenCalibration = viewModel::openCalibration,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 8.dp, start = 10.dp, end = 10.dp)
                    )

                    // Hand Tracking / Camera Error Toast Pill (keeps touch controls always usable)
                    val activeError = cameraError ?: handState.errorMessage.takeIf { handState.status == TrackingStatus.ERROR }
                    if (activeError != null && !calibrationOpen) {
                        GlassSurface(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(top = 64.dp, start = 16.dp, end = 16.dp)
                                .widthIn(max = 460.dp),
                            shape = RoundedCornerShape(16.dp),
                            alphaMultiplier = 0.92f
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = FfvRed, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "$activeError (Érintésvezérlés aktív)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FfvWhiteSoft
                                )
                            }
                        }
                    }

                    // Back Gesture Confirmation Banner
                    AnimatedVisibility(
                        visible = backBanner != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 66.dp)
                    ) {
                        GlassSurface(shape = RoundedCornerShape(18.dp), alphaMultiplier = 0.92f) {
                            Text(
                                text = backBanner ?: "",
                                style = MaterialTheme.typography.labelMedium,
                                color = FfvIceBlue,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Layer 5: Floating App Launcher Overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 86.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        SpatialAppLauncherOverlay(
                            visible = launcherOpen,
                            language = settings.language,
                            onLaunchApp = viewModel::launchOrFocusApp,
                            onDismiss = viewModel::closeLauncher
                        )
                    }

                    // Layer 6: Bottom Floating Dock Launcher
                    if (!calibrationOpen) {
                        FloatingDockLauncher(
                            openWindows = windows,
                            language = settings.language,
                            launcherOpen = launcherOpen,
                            onToggleLauncher = viewModel::toggleLauncher,
                            onLaunchApp = viewModel::launchOrFocusApp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 12.dp, start = 10.dp, end = 10.dp)
                        )
                    }

                    // Layer 7: Interactive Calibration Screen Overlay
                    if (calibrationOpen) {
                        CalibrationScreen(
                            settings = settings,
                            handState = handState,
                            onUpdateSettings = viewModel::updateSettings,
                            onClose = viewModel::closeCalibration
                        )
                    }

                    // Layer 8: Real MediaPipe Virtual Hand Cursor & Skeleton Overlay (always on top)
                    if (settings.handTrackingEnabled && hasCameraPermission) {
                        HandCursorOverlay(
                            handState = handState,
                            showSkeleton = settings.showHandSkeleton,
                            mirrorX = settings.calibration.mirrorX,
                            language = settings.language
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpatialEmptyWorkspaceHub(
    language: FfvLanguage,
    onLaunchApp: (FfvAppId) -> Unit,
    modifier: Modifier = Modifier
) {
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val tFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dFmt = SimpleDateFormat("MMMM dd., EEEE", Locale.forLanguageTag("hu-HU"))
        while (true) {
            val now = Date()
            timeText = tFmt.format(now)
            dateText = dFmt.format(now)
            delay(15_000L)
        }
    }

    GlassSurface(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .widthIn(max = 390.dp),
        shape = RoundedCornerShape(30.dp),
        alphaMultiplier = 0.72f
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge,
                color = FfvWhite
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodySmall,
                color = FfvIceBlue
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (language == FfvLanguage.HU)
                    "Mutass a mutatóujjaddal, csippents a kattintáshoz"
                else
                    "Point with index finger, pinch to click",
                style = MaterialTheme.typography.labelSmall,
                color = FfvMuted
            )
            Spacer(Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(FfvAppId.BROWSER, FfvAppId.NOTES, FfvAppId.SETTINGS).forEach { app ->
                    val accent = ffvAppAccent(app)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .clickable { onLaunchApp(app) }
                            .padding(vertical = 12.dp, horizontal = 6.dp)
                    ) {
                        Icon(
                            imageVector = ffvAppIcon(app),
                            contentDescription = app.title(language),
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = app.title(language),
                            style = MaterialTheme.typography.labelSmall,
                            color = FfvWhite,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
