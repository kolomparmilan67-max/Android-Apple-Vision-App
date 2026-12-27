package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FfvBorderActive
import com.example.ui.theme.FfvGlassDark
import com.example.ui.theme.FfvGlassMid
import com.example.ui.theme.LocalWindowOpacity

/**
 * Translucent spatial frosted-glass container with specular rim border and soft depth shadow.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    alphaMultiplier: Float = 1.0f,
    isFocused: Boolean = false,
    elevation: Dp = 14.dp,
    tintColor: Color = FfvGlassDark,
    content: @Composable BoxScope.() -> Unit
) {
    val baseOpacity = (LocalWindowOpacity.current * alphaMultiplier).coerceIn(0.28f, 0.96f)
    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            FfvGlassMid.copy(alpha = (baseOpacity + 0.06f).coerceAtMost(0.97f)),
            tintColor.copy(alpha = baseOpacity)
        )
    )
    val borderBrush = if (isFocused) {
        Brush.linearGradient(
            colors = listOf(
                FfvBorderActive,
                Color.White.copy(alpha = 0.42f),
                FfvBorderActive.copy(alpha = 0.55f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.20f)
            )
        )
    }

    Box(
        modifier = modifier
            .shadow(elevation = elevation, shape = shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(brush = fillBrush, shape = shape)
            .border(width = if (isFocused) 1.3.dp else 1.dp, brush = borderBrush, shape = shape),
        content = content
    )
}
