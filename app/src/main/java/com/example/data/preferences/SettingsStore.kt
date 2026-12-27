package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BackGestureType
import com.example.data.model.CalibrationConfig
import com.example.data.model.FfvLanguage
import com.example.data.model.FfvSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ffvDataStore: DataStore<Preferences> by preferencesDataStore(name = "ffv_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val SELECTED_CAMERA_ID = stringPreferencesKey("selected_camera_id")
        val HAND_TRACKING_ENABLED = booleanPreferencesKey("hand_tracking_enabled")
        val SHOW_HAND_SKELETON = booleanPreferencesKey("show_hand_skeleton")
        val CURSOR_SENSITIVITY = floatPreferencesKey("cursor_sensitivity")
        val CURSOR_SMOOTHING = floatPreferencesKey("cursor_smoothing")
        val BACK_GESTURE = stringPreferencesKey("back_gesture")
        val WINDOW_TRANSPARENCY = floatPreferencesKey("window_transparency")
        val UI_BRIGHTNESS = floatPreferencesKey("ui_brightness")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val LANGUAGE = stringPreferencesKey("language")
        val HEADSET_GUIDE = booleanPreferencesKey("headset_guide")
        val CAL_MIN_X = floatPreferencesKey("cal_min_x")
        val CAL_MAX_X = floatPreferencesKey("cal_max_x")
        val CAL_MIN_Y = floatPreferencesKey("cal_min_y")
        val CAL_MAX_Y = floatPreferencesKey("cal_max_y")
        val CAL_PINCH_THRESHOLD = floatPreferencesKey("cal_pinch_threshold")
        val CAL_MIRROR_X = booleanPreferencesKey("cal_mirror_x")
    }

    val settingsFlow: Flow<FfvSettings> = context.ffvDataStore.data.map { prefs ->
        val backGesture = runCatching {
            BackGestureType.valueOf(prefs[Keys.BACK_GESTURE] ?: BackGestureType.FIST.name)
        }.getOrDefault(BackGestureType.FIST)

        val language = runCatching {
            FfvLanguage.valueOf(prefs[Keys.LANGUAGE] ?: FfvLanguage.HU.name)
        }.getOrDefault(FfvLanguage.HU)

        FfvSettings(
            selectedCameraId = prefs[Keys.SELECTED_CAMERA_ID] ?: "",
            handTrackingEnabled = prefs[Keys.HAND_TRACKING_ENABLED] ?: true,
            showHandSkeleton = prefs[Keys.SHOW_HAND_SKELETON] ?: true,
            cursorSensitivity = prefs[Keys.CURSOR_SENSITIVITY] ?: 1.25f,
            cursorSmoothing = prefs[Keys.CURSOR_SMOOTHING] ?: 0.35f,
            backGesture = backGesture,
            windowTransparency = prefs[Keys.WINDOW_TRANSPARENCY] ?: 0.80f,
            uiBrightness = prefs[Keys.UI_BRIGHTNESS] ?: 1.0f,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            language = language,
            headsetGuideEnabled = prefs[Keys.HEADSET_GUIDE] ?: false,
            calibration = CalibrationConfig(
                minX = prefs[Keys.CAL_MIN_X] ?: 0.08f,
                maxX = prefs[Keys.CAL_MAX_X] ?: 0.92f,
                minY = prefs[Keys.CAL_MIN_Y] ?: 0.08f,
                maxY = prefs[Keys.CAL_MAX_Y] ?: 0.92f,
                pinchThreshold = prefs[Keys.CAL_PINCH_THRESHOLD] ?: 0.055f,
                mirrorX = prefs[Keys.CAL_MIRROR_X] ?: false
            )
        )
    }

    suspend fun update(transform: (FfvSettings) -> FfvSettings) {
        context.ffvDataStore.edit { prefs ->
            val current = FfvSettings(
                selectedCameraId = prefs[Keys.SELECTED_CAMERA_ID] ?: "",
                handTrackingEnabled = prefs[Keys.HAND_TRACKING_ENABLED] ?: true,
                showHandSkeleton = prefs[Keys.SHOW_HAND_SKELETON] ?: true,
                cursorSensitivity = prefs[Keys.CURSOR_SENSITIVITY] ?: 1.25f,
                cursorSmoothing = prefs[Keys.CURSOR_SMOOTHING] ?: 0.35f,
                backGesture = runCatching {
                    BackGestureType.valueOf(prefs[Keys.BACK_GESTURE] ?: BackGestureType.FIST.name)
                }.getOrDefault(BackGestureType.FIST),
                windowTransparency = prefs[Keys.WINDOW_TRANSPARENCY] ?: 0.80f,
                uiBrightness = prefs[Keys.UI_BRIGHTNESS] ?: 1.0f,
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                language = runCatching {
                    FfvLanguage.valueOf(prefs[Keys.LANGUAGE] ?: FfvLanguage.HU.name)
                }.getOrDefault(FfvLanguage.HU),
                headsetGuideEnabled = prefs[Keys.HEADSET_GUIDE] ?: false,
                calibration = CalibrationConfig(
                    minX = prefs[Keys.CAL_MIN_X] ?: 0.08f,
                    maxX = prefs[Keys.CAL_MAX_X] ?: 0.92f,
                    minY = prefs[Keys.CAL_MIN_Y] ?: 0.08f,
                    maxY = prefs[Keys.CAL_MAX_Y] ?: 0.92f,
                    pinchThreshold = prefs[Keys.CAL_PINCH_THRESHOLD] ?: 0.055f,
                    mirrorX = prefs[Keys.CAL_MIRROR_X] ?: false
                )
            )
            val next = transform(current)
            prefs[Keys.SELECTED_CAMERA_ID] = next.selectedCameraId
            prefs[Keys.HAND_TRACKING_ENABLED] = next.handTrackingEnabled
            prefs[Keys.SHOW_HAND_SKELETON] = next.showHandSkeleton
            prefs[Keys.CURSOR_SENSITIVITY] = next.cursorSensitivity.coerceIn(0.6f, 2.4f)
            prefs[Keys.CURSOR_SMOOTHING] = next.cursorSmoothing.coerceIn(0.1f, 0.85f)
            prefs[Keys.BACK_GESTURE] = next.backGesture.name
            prefs[Keys.WINDOW_TRANSPARENCY] = next.windowTransparency.coerceIn(0.35f, 0.96f)
            prefs[Keys.UI_BRIGHTNESS] = next.uiBrightness.coerceIn(0.45f, 1.0f)
            prefs[Keys.SOUND_ENABLED] = next.soundEnabled
            prefs[Keys.HAPTICS_ENABLED] = next.hapticsEnabled
            prefs[Keys.LANGUAGE] = next.language.name
            prefs[Keys.HEADSET_GUIDE] = next.headsetGuideEnabled
            prefs[Keys.CAL_MIN_X] = next.calibration.minX.coerceIn(0f, 0.45f)
            prefs[Keys.CAL_MAX_X] = next.calibration.maxX.coerceIn(0.55f, 1f)
            prefs[Keys.CAL_MIN_Y] = next.calibration.minY.coerceIn(0f, 0.45f)
            prefs[Keys.CAL_MAX_Y] = next.calibration.maxY.coerceIn(0.55f, 1f)
            prefs[Keys.CAL_PINCH_THRESHOLD] = next.calibration.pinchThreshold.coerceIn(0.025f, 0.12f)
            prefs[Keys.CAL_MIRROR_X] = next.calibration.mirrorX
        }
    }
}
