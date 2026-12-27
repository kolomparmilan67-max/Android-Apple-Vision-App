package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Provides crisp spatial UI feedback (click ticks, back chimes, timer alerts)
 * and a real-time synthesized AudioTrack generator for built-in ambient focus soundscapes.
 */
class SpatialFeedbackManager(context: Context) {

    private val appContext = context.applicationContext
    private var soundEnabled = true
    private var hapticsEnabled = true

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_SYSTEM, 38)
    }.getOrNull()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var ambientJob: Job? = null
    private var ambientTrack: AudioTrack? = null
    @Volatile
    private var ambientVolume: Float = 0.55f

    fun configure(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        this.soundEnabled = soundEnabled
        this.hapticsEnabled = hapticsEnabled
    }

    fun playClick() {
        if (hapticsEnabled) vibrate(16L, 120)
        if (soundEnabled) {
            runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 28) }
        }
    }

    fun playBack() {
        if (hapticsEnabled) vibrate(26L, 150)
        if (soundEnabled) {
            runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_NACK, 45) }
        }
    }

    fun playToggle() {
        if (hapticsEnabled) vibrate(20L, 100)
        if (soundEnabled) {
            runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 35) }
        }
    }

    fun playTimerDone() {
        if (hapticsEnabled) vibrate(350L, 220)
        if (soundEnabled) {
            runCatching { toneGenerator?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 420) }
        }
    }

    private fun vibrate(durationMs: Long, amplitude: Int) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        }
    }

    fun startAmbientTone(baseFreqHz: Float) {
        stopAmbientTone()
        val sampleRate = 22050
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        ambientTrack = track
        track.play()

        ambientJob = scope.launch {
            val buffer = ShortArray(1024)
            var phase1 = 0.0
            var phase2 = 0.0
            var phaseLfo = 0.0
            val inc1 = 2.0 * PI * baseFreqHz / sampleRate
            val inc2 = 2.0 * PI * (baseFreqHz * 1.5) / sampleRate
            val incLfo = 2.0 * PI * 0.18 / sampleRate
            while (isActive) {
                val vol = ambientVolume.coerceIn(0f, 1f) * 0.22f
                for (i in buffer.indices) {
                    val lfo = 0.72 + 0.28 * sin(phaseLfo)
                    val sample = (sin(phase1) * 0.65 + sin(phase2) * 0.35) * lfo * vol
                    buffer[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    phase1 += inc1
                    phase2 += inc2
                    phaseLfo += incLfo
                }
                val written = runCatching { track.write(buffer, 0, buffer.size) }.getOrDefault(-1)
                if (written < 0) break
            }
        }
    }

    fun setAmbientVolume(volume: Float) {
        ambientVolume = volume.coerceIn(0f, 1f)
    }

    fun stopAmbientTone() {
        ambientJob?.cancel()
        ambientJob = null
        ambientTrack?.let {
            runCatching {
                it.pause()
                it.flush()
                it.stop()
                it.release()
            }
        }
        ambientTrack = null
    }

    fun release() {
        stopAmbientTone()
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}
