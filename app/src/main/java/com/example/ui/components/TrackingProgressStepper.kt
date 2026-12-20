package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AirmailIndigo
import com.example.ui.theme.AntiqueBrass
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FadedInk
import com.example.ui.theme.HeritagePostGreen
import com.example.ui.theme.SepiaInk
import com.example.ui.theme.StampedGrey
import com.example.ui.theme.VintageBorder
import com.example.ui.theme.WaxOrange
import com.example.util.TrackingStageLabels

@Composable
fun TrackingProgressStepper(
    currentStepIndex: Int,
    isDelivered: Boolean,
    isProblem: Boolean = false,
    modifier: Modifier = Modifier
) {
    val labelResIds = TrackingStageLabels.stepperLabelRes()

    val infinite = rememberInfiniteTransition(label = "stepper_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val clampedStep = currentStepIndex.coerceIn(0, 4)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        labelResIds.forEachIndexed { index, labelRes ->
            val isCompleted = isDelivered || index < clampedStep
            val isCurrent = !isDelivered && index == clampedStep
            val activeAccent = when {
                isCurrent && isProblem -> WaxOrange
                isCompleted -> HeritagePostGreen
                else -> AirmailIndigo
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(min = 66.dp, max = 94.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                    ) {
                        val cy = size.height / 2f
                        val cx = size.width / 2f
                        val nodeR = 11.dp.toPx()

                        if (index > 0) {
                            val leftReached = isDelivered || index <= clampedStep
                            drawLine(
                                color = if (leftReached) HeritagePostGreen else VintageBorder,
                                start = Offset(0f, cy),
                                end = Offset(cx - nodeR - 2.dp.toPx(), cy),
                                strokeWidth = 2.6.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = if (leftReached) null else PathEffect.dashPathEffect(floatArrayOf(7f, 6f), 0f)
                            )
                        }

                        if (index < 4) {
                            val rightReached = isDelivered || index < clampedStep
                            drawLine(
                                color = if (rightReached) HeritagePostGreen else VintageBorder,
                                start = Offset(cx + nodeR + 2.dp.toPx(), cy),
                                end = Offset(size.width, cy),
                                strokeWidth = 2.6.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = if (rightReached) null else PathEffect.dashPathEffect(floatArrayOf(7f, 6f), 0f)
                            )
                        }

                        when {
                            isCompleted -> {
                                // Heritage green wax seal circle
                                drawCircle(color = HeritagePostGreen, radius = nodeR, center = Offset(cx, cy))
                                drawCircle(
                                    color = CrispIvory.copy(alpha = 0.45f),
                                    radius = nodeR - 2.2.dp.toPx(),
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 0.8.dp.toPx())
                                )
                                val tick = Path().apply {
                                    moveTo(cx - 4.dp.toPx(), cy + 0.2.dp.toPx())
                                    lineTo(cx - 1.dp.toPx(), cy + 3.2.dp.toPx())
                                    lineTo(cx + 4.5.dp.toPx(), cy - 2.8.dp.toPx())
                                }
                                drawPath(
                                    path = tick,
                                    color = CrispIvory,
                                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }

                            isCurrent -> {
                                drawCircle(
                                    color = AntiqueBrass.copy(alpha = 0.28f),
                                    radius = nodeR * pulse,
                                    center = Offset(cx, cy)
                                )
                                drawCircle(color = activeAccent, radius = nodeR, center = Offset(cx, cy))
                                drawCircle(
                                    color = AntiqueBrass,
                                    radius = nodeR + 1.dp.toPx(),
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 1.4.dp.toPx())
                                )
                                drawCircle(color = CrispIvory, radius = 4.dp.toPx(), center = Offset(cx, cy))
                            }

                            else -> {
                                drawCircle(color = CrispIvory, radius = nodeR, center = Offset(cx, cy))
                                drawCircle(
                                    color = StampedGrey.copy(alpha = 0.65f),
                                    radius = nodeR,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 1.6.dp.toPx())
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isCurrent || isCompleted) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        isCurrent -> if (isProblem) WaxOrange else SepiaInk
                        isCompleted -> SepiaInk
                        else -> FadedInk.copy(alpha = 0.72f)
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }
    }
}

@Composable
fun MiniFiveDotProgressBar(
    currentStepIndex: Int,
    isDelivered: Boolean,
    isProblem: Boolean = false,
    modifier: Modifier = Modifier
) {
    val clampedStep = currentStepIndex.coerceIn(0, 4)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .width(108.dp)
                .height(16.dp)
        ) {
            val cy = size.height / 2f
            val startX = 8.dp.toPx()
            val endX = size.width - 8.dp.toPx()
            val span = (endX - startX).coerceAtLeast(1f)

            drawLine(
                color = VintageBorder,
                start = Offset(startX, cy),
                end = Offset(endX, cy),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
            )

            val reachedFraction = if (isDelivered) 1f else (clampedStep / 4f)
            val reachedEnd = startX + span * reachedFraction
            drawLine(
                color = if (isDelivered) HeritagePostGreen else AirmailIndigo,
                start = Offset(startX, cy),
                end = Offset(reachedEnd, cy),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )

            for (i in 0..4) {
                val x = startX + span * (i / 4f)
                val completed = isDelivered || i < clampedStep
                val current = !isDelivered && i == clampedStep
                when {
                    completed -> {
                        drawCircle(color = HeritagePostGreen, radius = 4.8.dp.toPx(), center = Offset(x, cy))
                        drawCircle(color = CrispIvory, radius = 1.6.dp.toPx(), center = Offset(x, cy))
                    }
                    current -> {
                        val color = if (isProblem) WaxOrange else AirmailIndigo
                        drawCircle(color = AntiqueBrass.copy(alpha = 0.34f), radius = 7.dp.toPx(), center = Offset(x, cy))
                        drawCircle(color = color, radius = 5.dp.toPx(), center = Offset(x, cy))
                    }
                    else -> {
                        drawCircle(color = CrispIvory, radius = 4.dp.toPx(), center = Offset(x, cy))
                        drawCircle(
                            color = StampedGrey.copy(alpha = 0.7f),
                            radius = 4.dp.toPx(),
                            center = Offset(x, cy),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}
