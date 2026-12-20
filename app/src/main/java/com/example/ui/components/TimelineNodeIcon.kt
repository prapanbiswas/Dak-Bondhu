package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.parser.TrackingStage
import com.example.ui.theme.CocoaMuted
import com.example.ui.theme.MintGreen
import com.example.ui.theme.MintGreenSoft
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.SunnyYellowContainer
import com.example.ui.theme.TomatoRed
import com.example.ui.theme.TomatoRedSoft
import com.example.ui.theme.WarmIvory
import com.example.ui.theme.WarningOrange
import com.example.ui.theme.WarningOrangeSoft

@Composable
fun TimelineNodeIcon(
    stage: TrackingStage,
    isTopLatest: Boolean,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        stage.isDelivered -> MintGreenSoft
        stage.isProblem -> WarningOrangeSoft
        stage == TrackingStage.CLEARED_CUSTOMS -> MintGreenSoft
        stage == TrackingStage.AT_CUSTOMS -> SunnyYellowContainer
        stage == TrackingStage.OUT_FOR_DELIVERY -> TomatoRedSoft
        stage == TrackingStage.UNKNOWN_UPDATE -> WarmIvory
        else -> SkyBlueSoft
    }
    val fgColor = when {
        stage.isDelivered -> MintGreen
        stage.isProblem -> WarningOrange
        stage == TrackingStage.CLEARED_CUSTOMS -> MintGreen
        stage == TrackingStage.AT_CUSTOMS -> Color(0xFFD98200)
        stage == TrackingStage.OUT_FOR_DELIVERY -> TomatoRed
        stage == TrackingStage.UNKNOWN_UPDATE -> CocoaMuted
        else -> SkyBlue
    }

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension / 2f

        if (isTopLatest) {
            drawCircle(color = fgColor.copy(alpha = 0.22f), radius = r)
            drawCircle(color = bgColor, radius = r * 0.84f)
            drawCircle(color = fgColor, radius = r * 0.84f, style = Stroke(width = 2.dp.toPx()))
        } else {
            drawCircle(color = bgColor, radius = r * 0.82f)
        }

        val iconR = r * 0.42f
        when (stage) {
            TrackingStage.LEFT_ORIGIN -> {
                val plane = Path().apply {
                    moveTo(cx + iconR, cy)
                    lineTo(cx - iconR * 0.75f, cy - iconR * 0.75f)
                    lineTo(cx - iconR * 0.25f, cy)
                    lineTo(cx - iconR * 0.75f, cy + iconR * 0.75f)
                    close()
                }
                drawPath(plane, color = fgColor)
            }

            TrackingStage.INCOMING -> {
                // Downward incoming arrow into tray
                drawLine(
                    color = fgColor,
                    start = Offset(cx, cy - iconR * 0.72f),
                    end = Offset(cx, cy + iconR * 0.28f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val arrowHead = Path().apply {
                    moveTo(cx - iconR * 0.46f, cy - iconR * 0.08f)
                    lineTo(cx, cy + iconR * 0.36f)
                    lineTo(cx + iconR * 0.46f, cy - iconR * 0.08f)
                }
                drawPath(
                    arrowHead,
                    color = fgColor,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                val tray = Path().apply {
                    moveTo(cx - iconR * 0.78f, cy + iconR * 0.35f)
                    lineTo(cx - iconR * 0.78f, cy + iconR * 0.72f)
                    lineTo(cx + iconR * 0.78f, cy + iconR * 0.72f)
                    lineTo(cx + iconR * 0.78f, cy + iconR * 0.35f)
                }
                drawPath(
                    tray,
                    color = fgColor,
                    style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            TrackingStage.ARRIVED_IN_BANGLADESH,
            TrackingStage.ARRIVED_DELIVERY_OFFICE -> {
                drawCircle(color = fgColor, radius = iconR * 0.38f, center = Offset(cx, cy - iconR * 0.12f))
                drawCircle(
                    color = fgColor,
                    radius = iconR * 0.84f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }

            TrackingStage.AT_CUSTOMS -> {
                drawRoundRect(
                    color = fgColor,
                    topLeft = Offset(cx - iconR * 0.75f, cy + iconR * 0.25f),
                    size = Size(iconR * 1.5f, iconR * 0.45f),
                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                )
                drawRoundRect(
                    color = fgColor,
                    topLeft = Offset(cx - iconR * 0.22f, cy - iconR * 0.6f),
                    size = Size(iconR * 0.44f, iconR * 0.9f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                drawCircle(color = fgColor, radius = iconR * 0.32f, center = Offset(cx, cy - iconR * 0.6f))
            }

            TrackingStage.CLEARED_CUSTOMS,
            TrackingStage.DELIVERED -> {
                val check = Path().apply {
                    moveTo(cx - iconR * 0.72f, cy)
                    lineTo(cx - iconR * 0.15f, cy + iconR * 0.58f)
                    lineTo(cx + iconR * 0.78f, cy - iconR * 0.54f)
                }
                drawPath(
                    check,
                    color = fgColor,
                    style = Stroke(width = 2.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            TrackingStage.IN_TRANSIT_BD -> {
                drawRoundRect(
                    color = fgColor,
                    topLeft = Offset(cx - iconR * 0.85f, cy - iconR * 0.62f),
                    size = Size(iconR * 1.7f, iconR * 1.24f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    style = Stroke(width = 1.8.dp.toPx())
                )
                val flap = Path().apply {
                    moveTo(cx - iconR * 0.85f, cy - iconR * 0.52f)
                    lineTo(cx, cy + iconR * 0.12f)
                    lineTo(cx + iconR * 0.85f, cy - iconR * 0.52f)
                }
                drawPath(flap, color = fgColor, style = Stroke(width = 1.5.dp.toPx()))
            }

            TrackingStage.OUT_FOR_DELIVERY -> {
                drawRoundRect(
                    color = fgColor,
                    topLeft = Offset(cx - iconR * 0.9f, cy - iconR * 0.6f),
                    size = Size(iconR * 1.45f, iconR * 1.05f),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                drawCircle(color = fgColor, radius = 2.dp.toPx(), center = Offset(cx - iconR * 0.45f, cy + iconR * 0.72f))
                drawCircle(color = fgColor, radius = 2.dp.toPx(), center = Offset(cx + iconR * 0.38f, cy + iconR * 0.72f))
            }

            TrackingStage.PROBLEM_HELD_CUSTOMS,
            TrackingStage.PROBLEM_UNDELIVERABLE,
            TrackingStage.PROBLEM_RETURNED,
            TrackingStage.PROBLEM_REFUSED,
            TrackingStage.PROBLEM_NOT_FOUND -> {
                val tri = Path().apply {
                    moveTo(cx, cy - iconR * 0.82f)
                    lineTo(cx + iconR * 0.85f, cy + iconR * 0.7f)
                    lineTo(cx - iconR * 0.85f, cy + iconR * 0.7f)
                    close()
                }
                drawPath(tri, color = fgColor, style = Stroke(width = 1.9.dp.toPx(), join = StrokeJoin.Round))
                drawLine(fgColor, Offset(cx, cy - iconR * 0.28f), Offset(cx, cy + iconR * 0.18f), 1.8.dp.toPx(), StrokeCap.Round)
                drawCircle(fgColor, radius = 1.1.dp.toPx(), center = Offset(cx, cy + iconR * 0.44f))
            }

            TrackingStage.UNKNOWN_UPDATE -> {
                drawCircle(
                    color = fgColor,
                    radius = iconR * 0.75f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.8.dp.toPx())
                )
                drawCircle(color = fgColor, radius = iconR * 0.28f, center = Offset(cx, cy))
            }
        }
    }
}
