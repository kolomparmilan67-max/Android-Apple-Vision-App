package com.example.ui.apps

import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.audio.SpatialFeedbackManager
import com.example.data.model.AudioTrackItem
import com.example.data.model.FfvLanguage
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvPurple
import com.example.ui.theme.FfvVoidBlack
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft
import com.example.window.spatialClickTarget
import kotlin.math.sin

/**
 * Spatial music player combining real Android MediaPlayer playback for user-selected audio files
 * (via SAF) with real-time AudioTrack-synthesized ambient focus soundscapes.
 */
@Composable
fun MusicPlayerApp(
    language: FfvLanguage,
    windowZOrder: Int,
    feedbackManager: SpatialFeedbackManager
) {
    val context = LocalContext.current
    val tracks = remember {
        mutableStateListOf(
            AudioTrackItem("amb1", "Mélyűr Fókusz", "Valós idejű szintetizált hang · 174 Hz", true, 174f),
            AudioTrackItem("amb2", "Kék Horizont", "Térbeli nyugalom · 220 Hz", true, 220f),
            AudioTrackItem("amb3", "Kristály Alfa", "Meditatív rezonancia · 285 Hz", true, 285f)
        )
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(0.65f) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stopAll() {
        feedbackManager.stopAmbientTone()
        mediaPlayer?.let {
            runCatching {
                it.stop()
                it.release()
            }
        }
        mediaPlayer = null
        isPlaying = false
    }

    fun playTrackAt(idx: Int) {
        if (tracks.isEmpty()) return
        val safeIdx = ((idx % tracks.size) + tracks.size) % tracks.size
        currentIndex = safeIdx
        val track = tracks[safeIdx]
        stopAll()
        if (track.isBuiltInAmbient) {
            feedbackManager.setAmbientVolume(volume)
            feedbackManager.startAmbientTone(track.ambientFreqHz)
            isPlaying = true
        } else if (track.uriString != null) {
            val mp = runCatching {
                MediaPlayer().apply {
                    setDataSource(context, Uri.parse(track.uriString))
                    setVolume(volume, volume)
                    setOnCompletionListener { playTrackAt(currentIndex + 1) }
                    prepare()
                    start()
                }
            }.getOrNull()
            if (mp != null) {
                mediaPlayer = mp
                isPlaying = true
            }
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: "Helyi hangfájl"
            tracks.add(
                AudioTrackItem(
                    id = "uri_${System.currentTimeMillis()}",
                    title = name.substringBeforeLast('.'),
                    subtitle = "Helyi audiofájl",
                    isBuiltInAmbient = false,
                    uriString = uri.toString()
                )
            )
            playTrackAt(tracks.lastIndex)
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopAll() }
    }

    val activeTrack = tracks.getOrNull(currentIndex)
    val inf = rememberInfiniteTransition(label = "eq")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Now Playing Visual Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(FfvPurple.copy(alpha = 0.16f))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Animated Spatial Waveform Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                val barCount = 18
                val gap = 6f
                val barW = (size.width - gap * (barCount - 1)) / barCount
                for (i in 0 until barCount) {
                    val level = if (isPlaying) {
                        (0.28f + 0.68f * ((sin(phase + i * 0.55f) + 1f) / 2f)) * volume.coerceAtLeast(0.25f)
                    } else 0.16f
                    val bh = (size.height * level).coerceAtLeast(8f)
                    drawRoundRect(
                        color = if (i % 2 == 0) FfvIceBlue else FfvPurple.copy(alpha = 0.9f),
                        topLeft = Offset(i * (barW + gap), (size.height - bh) / 2f),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = activeTrack?.title ?: "Nincs kiválasztott zene",
                style = MaterialTheme.typography.titleMedium,
                color = FfvWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = activeTrack?.subtitle ?: "",
                style = MaterialTheme.typography.labelSmall,
                color = FfvMuted,
                maxLines = 1
            )

            Spacer(Modifier.height(8.dp))

            // Transport Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = { playTrackAt(currentIndex - 1) },
                    modifier = Modifier.spatialClickTarget("music_prev", windowZOrder + 5) {
                        playTrackAt(currentIndex - 1)
                    }
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Előző", tint = FfvWhite)
                }

                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(FfvIceBlue)
                        .spatialClickTarget("music_play", windowZOrder + 6) {
                            if (isPlaying) stopAll() else playTrackAt(currentIndex)
                        }
                        .clickable {
                            if (isPlaying) stopAll() else playTrackAt(currentIndex)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Szünet" else "Lejátszás",
                        tint = FfvVoidBlack,
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(
                    onClick = { playTrackAt(currentIndex + 1) },
                    modifier = Modifier.spatialClickTarget("music_next", windowZOrder + 5) {
                        playTrackAt(currentIndex + 1)
                    }
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Következő", tint = FfvWhite)
                }
            }

            // Volume Slider
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = "Hangerő", tint = FfvMuted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Slider(
                    value = volume,
                    onValueChange = {
                        volume = it
                        feedbackManager.setAmbientVolume(it)
                        mediaPlayer?.setVolume(it, it)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = FfvIceBlue,
                        activeTrackColor = FfvIceBlue
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Tracklist Header + Add Audio Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (language == FfvLanguage.HU) "Hangtár" else "Library",
                style = MaterialTheme.typography.titleSmall,
                color = FfvWhiteSoft
            )
            IconButton(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                modifier = Modifier.spatialClickTarget("music_add", windowZOrder + 5) {
                    audioPicker.launch(arrayOf("audio/*"))
                }
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Zene hozzáadása", tint = FfvIceBlue)
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            itemsIndexed(tracks, key = { _, t -> t.id }) { idx, track ->
                val selected = idx == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) FfvIceBlue.copy(alpha = 0.20f)
                            else Color.White.copy(alpha = 0.06f)
                        )
                        .clickable { playTrackAt(idx) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (track.isBuiltInAmbient) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = if (selected) FfvIceBlue else FfvMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.bodyMedium, color = FfvWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.subtitle, style = MaterialTheme.typography.labelSmall, color = FfvMuted, maxLines = 1)
                    }
                }
            }
        }
    }
}
