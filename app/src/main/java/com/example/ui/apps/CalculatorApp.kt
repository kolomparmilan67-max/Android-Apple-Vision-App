package com.example.ui.apps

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FfvAmber
import com.example.ui.theme.FfvIceBlue
import com.example.ui.theme.FfvMuted
import com.example.ui.theme.FfvRed
import com.example.ui.theme.FfvVoidBlack
import com.example.ui.theme.FfvWhite
import com.example.ui.theme.FfvWhiteSoft
import com.example.window.spatialClickTarget
import java.text.DecimalFormat
import kotlin.math.sqrt

@Composable
fun CalculatorApp(
    windowZOrder: Int,
    onFeedbackClick: () -> Unit
) {
    var display by remember { mutableStateOf("0") }
    var expression by remember { mutableStateOf("") }
    var operand by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var clearNext by remember { mutableStateOf(false) }

    val fmt = remember { DecimalFormat("0.########") }

    fun formatValue(v: Double): String = if (v.isNaN() || v.isInfinite()) "Hiba" else fmt.format(v)

    fun compute(a: Double, b: Double, op: String): Double = when (op) {
        "+" -> a + b
        "−" -> a - b
        "×" -> a * b
        "÷" -> if (b == 0.0) Double.NaN else a / b
        else -> b
    }

    fun onKey(key: String) {
        onFeedbackClick()
        when (key) {
            "C" -> {
                display = "0"
                expression = ""
                operand = null
                pendingOp = null
                clearNext = false
            }
            "⌫" -> {
                display = if (clearNext || display.length <= 1) "0" else display.dropLast(1)
            }
            "±" -> {
                val v = display.toDoubleOrNull() ?: return
                display = formatValue(-v)
            }
            "%" -> {
                val v = display.toDoubleOrNull() ?: return
                display = formatValue(v / 100.0)
            }
            "√" -> {
                val v = display.toDoubleOrNull() ?: return
                expression = "√($display)"
                display = if (v < 0) "Hiba" else formatValue(sqrt(v))
                clearNext = true
            }
            "x²" -> {
                val v = display.toDoubleOrNull() ?: return
                expression = "($display)²"
                display = formatValue(v * v)
                clearNext = true
            }
            "+", "−", "×", "÷" -> {
                val current = display.toDoubleOrNull() ?: 0.0
                if (operand != null && pendingOp != null && !clearNext) {
                    val result = compute(operand!!, current, pendingOp!!)
                    operand = result
                    display = formatValue(result)
                } else {
                    operand = current
                }
                pendingOp = key
                expression = "${formatValue(operand!!)} $key"
                clearNext = true
            }
            "=" -> {
                val current = display.toDoubleOrNull() ?: return
                val a = operand
                val op = pendingOp
                if (a != null && op != null) {
                    val result = compute(a, current, op)
                    expression = "${formatValue(a)} $op ${formatValue(current)} ="
                    display = formatValue(result)
                    operand = null
                    pendingOp = null
                    clearNext = true
                }
            }
            "." -> {
                if (clearNext) {
                    display = "0."
                    clearNext = false
                } else if (!display.contains('.')) {
                    display += "."
                }
            }
            else -> {
                if (clearNext || display == "0" || display == "Hiba") {
                    display = key
                    clearNext = false
                } else if (display.length < 14) {
                    display += key
                }
            }
        }
    }

    val rows = remember {
        listOf(
            listOf("C", "√", "x²", "⌫"),
            listOf("7", "8", "9", "÷"),
            listOf("4", "5", "6", "×"),
            listOf("1", "2", "3", "−"),
            listOf("±", "0", ".", "+"),
            listOf("%", "=")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Readout
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black.copy(alpha = 0.28f))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = expression.ifEmpty { " " },
                style = MaterialTheme.typography.labelMedium,
                color = FfvMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = display,
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 32.sp),
                color = FfvWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.testTag("calculator_display")
            )
        }

        // Keys
        rows.forEachIndexed { rIdx, row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    val isOp = key in listOf("÷", "×", "−", "+")
                    val isEq = key == "="
                    val isClear = key == "C"
                    val bg = when {
                        isEq -> FfvIceBlue
                        isOp -> FfvIceBlue.copy(alpha = 0.24f)
                        isClear -> FfvRed.copy(alpha = 0.25f)
                        key in listOf("√", "x²", "⌫", "%", "±") -> Color.White.copy(alpha = 0.14f)
                        else -> Color.White.copy(alpha = 0.08f)
                    }
                    val fg = when {
                        isEq -> FfvVoidBlack
                        isOp -> FfvIceBlue
                        isClear -> FfvRed
                        key == "⌫" -> FfvAmber
                        else -> FfvWhiteSoft
                    }
                    Box(
                        modifier = Modifier
                            .weight(if (isEq) 3f else 1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(bg)
                            .testTag("calc_key_$key")
                            .spatialClickTarget("calc_${rIdx}_$key", windowZOrder + 5) { onKey(key) }
                            .clickable { onKey(key) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = key,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                            color = fg
                        )
                    }
                }
            }
        }
    }
}
