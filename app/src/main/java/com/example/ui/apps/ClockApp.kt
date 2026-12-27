package com.example.ui.apps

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.model.FfvLanguage
import com.example.ui.theme.FfvGreen
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvRed
import com.example.ui.theme.FfvVoidBlack
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft
import com.example.window.spatialClickTarget
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ClockApp(
    language: FfvLanguage,
    windowZOrder: Int,
    onTimerFinished: () -> Unit
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Clock, 1 = Stopwatch, 2 = Timer

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Segmented tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val labels = if (language == FfvLanguage.HU) {
                listOf("Óra", "Stopper", "Időzítő")
            } else {
                listOf("Clock", "Stopwatch", "Timer")
            }
            labels.forEachIndexed { idx, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (mode == idx) FfvIceBlue.copy(alpha = 0.28f) else Color.Transparent)
                        .spatialClickTarget("clock_tab_$idx", windowZOrder + 5) { mode = idx }
                        .clickable { mode = idx },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (mode == idx) FfvIceBlue else FfvWhiteSoft
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        when (mode) {
            0 -> LiveSpatialClockPane()
            1 -> StopwatchPane(language, windowZOrder)
            else -> TimerPane(language, windowZOrder, onTimerFinished)
        }
    }
}

@Composable
private fun LiveSpatialClockPane() {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val cal = remember(nowMs) { Calendar.getInstance().apply { timeInMillis = nowMs } }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("yyyy. MMMM dd., EEEE", Locale.forLanguageTag("hu-HU")) }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(164.dp)) {
            val r = size.minDimension / 2f - 8f
            val c = Offset(size.width / 2f, size.height / 2f)

            drawCircle(color = Color.White.copy(alpha = 0.08f), radius = r, center = c)
            drawCircle(
                color = FfvIceBlue.copy(alpha = 0.45f),
                radius = r,
                center = c,
                style = Stroke(width = 3f)
            )

            // Hour ticks
            for (i in 0 until 12) {
                val angle = (i * 30 - 90) * PI / 180.0
                val start = Offset(c.x + (r - 16f) * cos(angle).toFloat(), c.y + (r - 16f) * sin(angle).toFloat())
                val end = Offset(c.x + (r - 6f) * cos(angle).toFloat(), c.y + (r - 6f) * sin(angle).toFloat())
                drawLine(FfvWhiteSoft.copy(alpha = 0.7f), start, end, strokeWidth = if (i % 3 == 0) 4f else 2f)
            }

            val sec = cal.get(Calendar.SECOND)
            val min = cal.get(Calendar.MINUTE) + sec / 60f
            val hr = (cal.get(Calendar.HOUR) % 12) + min / 60f

            fun drawHand(angleDeg: Float, lenRatio: Float, width: Float, color: Color) {
                val rad = (angleDeg - 90f) * PI / 180.0
                val end = Offset(
                    c.x + r * lenRatio * cos(rad).toFloat(),
                    c.y + r * lenRatio * sin(rad).toFloat()
                )
                drawLine(color, c, end, strokeWidth = width, cap = StrokeCap.Round)
            }

            drawHand(hr * 30f, 0.50f, 6f, FfvWhite)
            drawHand(min * 6f, 0.72f, 4f, FfvWhiteSoft)
            drawHand(sec * 6f, 0.80f, 2.5f, FfvIceBlue)
            drawCircle(color = FfvIceBlue, radius = 6f, center = c)
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = timeFmt.format(Date(nowMs)),
            style = MaterialTheme.typography.displayMedium,
            color = FfvWhite
        )
        Text(
            text = dateFmt.format(Date(nowMs)),
            style = MaterialTheme.typography.bodySmall,
            color = FfvMuted
        )
    }
}

@Composable
private fun StopwatchPane(language: FfvLanguage, windowZOrder: Int) {
    var running by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    val laps = remember { mutableStateListOf<Long>() }

    LaunchedEffect(running) {
        if (running) {
            var last = System.currentTimeMillis()
            while (running) {
                delay(40L)
                val now = System.currentTimeMillis()
                elapsedMs += (now - last)
                last = now
            }
        }
    }

    fun fmt(ms: Long): String {
        val totalSec = ms / 1000
        val min = totalSec / 60
        val sec = totalSec % 60
        val tenths = (ms % 1000) / 100
        return String.format(Locale.US, "%02d:%02d.%d", min, sec, tenths)
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = fmt(elapsedMs),
            style = MaterialTheme.typography.displayLarge,
            color = FfvIceBlue
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { running = !running },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (running) FfvRed else FfvGreen,
                    contentColor = FfvVoidBlack
                ),
                modifier = Modifier
                    .height(48.dp)
                    .spatialClickTarget("sw_start", windowZOrder + 5) { running = !running }
            ) {
                Text(
                    if (running) (if (language == FfvLanguage.HU) "Szünet" else "Pause")
                    else (if (language == FfvLanguage.HU) "Indít" else "Start")
                )
            }
            OutlinedButton(
                onClick = {
                    if (running) laps.add(0, elapsedMs)
                    else {
                        elapsedMs = 0L
                        laps.clear()
                    }
                },
                modifier = Modifier
                    .height(48.dp)
                    .spatialClickTarget("sw_lap", windowZOrder + 5) {
                        if (running) laps.add(0, elapsedMs) else { elapsedMs = 0L; laps.clear() }
                    }
            ) {
                Text(
                    if (running) (if (language == FfvLanguage.HU) "Kör" else "Lap")
                    else (if (language == FfvLanguage.HU) "Nulláz" else "Reset"),
                    color = FfvWhite
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            itemsIndexed(laps) { idx, lap ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp, horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("#${laps.size - idx}", style = MaterialTheme.typography.labelMedium, color = FfvMuted)
                    Text(fmt(lap), style = MaterialTheme.typography.labelMedium, color = FfvWhite)
                }
            }
        }
    }
}

@Composable
private fun TimerPane(
    language: FfvLanguage,
    windowZOrder: Int,
    onTimerFinished: () -> Unit
) {
    var totalSeconds by remember { mutableIntStateOf(60) }
    var remainingSeconds by remember { mutableIntStateOf(60) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
            if (remainingSeconds == 0) {
                running = false
                onTimerFinished()
            }
        }
    }

    val progress = if (totalSeconds > 0) remainingSeconds.toFloat() / totalSeconds else 0f

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(150.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = Color.White.copy(alpha = 0.12f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 10f, cap = StrokeCap.Round),
                    topLeft = Offset(10f, 10f),
                    size = Size(size.width - 20f, size.height - 20f)
                )
                drawArc(
                    color = if (remainingSeconds <= 5 && running) FfvRed else FfvIceBlue,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = Stroke(width = 10f, cap = StrokeCap.Round),
                    topLeft = Offset(10f, 10f),
                    size = Size(size.width - 20f, size.height - 20f)
                )
            }
            Text(
                text = String.format(Locale.US, "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60),
                style = MaterialTheme.typography.displayMedium,
                color = FfvWhite
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(30 to "30 mp", 60 to "1 p", 300 to "5 p").forEach { (sec, label) ->
                OutlinedButton(
                    onClick = {
                        running = false
                        totalSeconds = sec
                        remainingSeconds = sec
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(label, color = FfvWhiteSoft, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                if (remainingSeconds == 0) remainingSeconds = totalSeconds
                running = !running
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (running) FfvRed else FfvIceBlue,
                contentColor = FfvVoidBlack
            ),
            modifier = Modifier
                .height(48.dp)
                .spatialClickTarget("timer_toggle", windowZOrder + 5) {
                    if (remainingSeconds == 0) remainingSeconds = totalSeconds
                    running = !running
                }
        ) {
            Text(
                if (running) (if (language == FfvLanguage.HU) "Leállítás" else "Stop")
                else (if (language == FfvLanguage.HU) "Indítás" else "Start")
            )
        }
    }
}
