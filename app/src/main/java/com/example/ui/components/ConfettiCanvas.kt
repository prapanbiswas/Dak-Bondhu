package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ui.theme.MintGreen
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunnyYellow
import com.example.ui.theme.TomatoRed
import kotlin.math.sin

private data class ConfettiPiece(
    val xFraction: Float,
    val startYOffset: Float,
    val speed: Float,
    val widthDp: Float,
    val heightDp: Float,
    val swayAmplitude: Float,
    val color: Color,
    val spinSpeed: Float
)

@Composable
fun ConfettiCanvas(modifier: Modifier = Modifier) {
    val pieces = remember {
        val colors = listOf(SunnyYellow, TomatoRed, MintGreen, SkyBlue, Color(0xFFFF8A65))
        List(28) { idx ->
            ConfettiPiece(
                xFraction = ((idx * 37) % 100) / 100f,
                startYOffset = ((idx * 53) % 100) / 100f,
                speed = 0.7f + ((idx * 19) % 5) * 0.15f,
                widthDp = 6f + (idx % 4) * 2f,
                heightDp = 10f + (idx % 3) * 3f,
                swayAmplitude = 14f + (idx % 5) * 5f,
                color = colors[idx % colors.size],
                spinSpeed = if (idx % 2 == 0) 360f else -360f
            )
        }
    }

    val infinite = rememberInfiniteTransition(label = "confetti")
    val progress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confetti_progress"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        pieces.forEachIndexed { idx, piece ->
            val t = (progress * piece.speed + piece.startYOffset) % 1f
            val y = t * (h + 40f) - 20f
            val x = piece.xFraction * w + sin((t * 6.28f + idx).toDouble()).toFloat() * piece.swayAmplitude
            val angle = t * piece.spinSpeed
            rotate(degrees = angle, pivot = Offset(x, y)) {
                drawRect(
                    color = piece.color.copy(alpha = 0.88f),
                    topLeft = Offset(x - piece.widthDp / 2f, y - piece.heightDp / 2f),
                    size = Size(piece.widthDp, piece.heightDp)
                )
            }
        }
    }
}
