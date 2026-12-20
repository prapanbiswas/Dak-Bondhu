package com.example.ui.mascot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AirmailIndigo
import com.example.ui.theme.AntiqueBrass
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.HeritagePostGreen
import com.example.ui.theme.KraftTan
import com.example.ui.theme.PostalCrimson
import com.example.ui.theme.SepiaInk

enum class DakbhaiSceneType {
    POSTBOX_WATCH,
    AIRMAIL_FLIGHT,
    STAMP_DESK,
    DOORSTEP_DELIVERY,
    WAX_SEAL_CELEBRATION,
    EMPTY_LETTERBOX
}

/**
 * Wraps the existing 3D front-facing Dakbhai postman bird mascot inside rich,
 * vintage code-drawn postal delivery scenes (pillar postbox, airmail flight arc,
 * postmark stamp desk, wooden doorstep, green wax seal celebration, empty letterbox).
 */
@Composable
fun DakbhaiPostalScene(
    scene: DakbhaiSceneType,
    mood: DakbhaiMood = DakbhaiMood.HAPPY,
    modifier: Modifier = Modifier,
    sceneWidth: Dp = 128.dp,
    sceneHeight: Dp = 104.dp,
    mascotSize: Dp = 76.dp,
    interactive: Boolean = false
) {
    val (holdingParcel, reaction, showPlaneProp) = when (scene) {
        DakbhaiSceneType.POSTBOX_WATCH -> Triple(false, DakbhaiReaction.HAPPY, false)
        DakbhaiSceneType.AIRMAIL_FLIGHT -> Triple(false, DakbhaiReaction.FLYING, true)
        DakbhaiSceneType.STAMP_DESK -> Triple(false, DakbhaiReaction.CURIOUS_STAMP, false)
        DakbhaiSceneType.DOORSTEP_DELIVERY -> Triple(true, DakbhaiReaction.RUNNING_BAG, false)
        DakbhaiSceneType.WAX_SEAL_CELEBRATION -> Triple(false, DakbhaiReaction.PARTY, false)
        DakbhaiSceneType.EMPTY_LETTERBOX -> Triple(false, DakbhaiReaction.HAPPY, false)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(width = sceneWidth, height = sceneHeight)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            when (scene) {
                DakbhaiSceneType.POSTBOX_WATCH -> {
                    // Warm cream ground rug
                    drawOval(
                        color = KraftTan.copy(alpha = 0.7f),
                        topLeft = Offset(w * 0.08f, h * 0.78f),
                        size = Size(w * 0.84f, h * 0.18f)
                    )
                    // Classic Bangladesh red pillar postbox on left
                    val pbX = w * 0.08f
                    val pbW = w * 0.24f
                    val pbTop = h * 0.30f
                    val pbH = h * 0.56f
                    // Base plinth
                    drawRoundRect(
                        color = Color(0xFF7D2418),
                        topLeft = Offset(pbX - w * 0.02f, h * 0.80f),
                        size = Size(pbW + w * 0.04f, h * 0.08f),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    // Cylinder body
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFF9E2C1E), PostalCrimson, Color(0xFFE05744), Color(0xFF8C2519)),
                            startX = pbX,
                            endX = pbX + pbW
                        ),
                        topLeft = Offset(pbX, pbTop),
                        size = Size(pbW, pbH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    // Domed cap
                    drawOval(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFFE55E4B), PostalCrimson, Color(0xFF8C2519))
                        ),
                        topLeft = Offset(pbX - w * 0.015f, pbTop - h * 0.11f),
                        size = Size(pbW + w * 0.03f, h * 0.20f)
                    )
                    // Rim band
                    drawRoundRect(
                        color = Color(0xFF7A2116),
                        topLeft = Offset(pbX - w * 0.02f, pbTop - h * 0.01f),
                        size = Size(pbW + w * 0.04f, h * 0.045f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    // Dark letter slot
                    drawRoundRect(
                        color = Color(0xFF2B130F),
                        topLeft = Offset(pbX + pbW * 0.18f, pbTop + pbH * 0.18f),
                        size = Size(pbW * 0.64f, h * 0.045f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    // Small brass collection plaque
                    drawRoundRect(
                        color = AntiqueBrass.copy(alpha = 0.85f),
                        topLeft = Offset(pbX + pbW * 0.26f, pbTop + pbH * 0.34f),
                        size = Size(pbW * 0.48f, h * 0.15f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    // Tiny ivory letter peeking out of slot
                    rotate(degrees = -12f, pivot = Offset(pbX + pbW * 0.55f, pbTop + pbH * 0.16f)) {
                        drawRoundRect(
                            color = CrispIvory,
                            topLeft = Offset(pbX + pbW * 0.34f, pbTop + pbH * 0.10f),
                            size = Size(pbW * 0.44f, h * 0.09f),
                            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                        )
                    }
                    // Tiny antique brass post horn on bottom right
                    val hornX = w * 0.78f
                    val hornY = h * 0.72f
                    drawCircle(
                        color = AntiqueBrass,
                        radius = w * 0.065f,
                        center = Offset(hornX, hornY),
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                    drawLine(
                        color = AntiqueBrass,
                        start = Offset(hornX - w * 0.05f, hornY - h * 0.05f),
                        end = Offset(hornX + w * 0.11f, hornY - h * 0.10f),
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                DakbhaiSceneType.AIRMAIL_FLIGHT -> {
                    // Vintage airmail clouds
                    drawCircle(CrispIvory.copy(alpha = 0.88f), w * 0.08f, Offset(w * 0.16f, h * 0.68f))
                    drawCircle(CrispIvory.copy(alpha = 0.88f), w * 0.06f, Offset(w * 0.24f, h * 0.69f))
                    drawCircle(CrispIvory.copy(alpha = 0.88f), w * 0.085f, Offset(w * 0.84f, h * 0.36f))
                    drawCircle(CrispIvory.copy(alpha = 0.88f), w * 0.055f, Offset(w * 0.76f, h * 0.38f))

                    // Dashed curved flight arc
                    val arcPath = Path().apply {
                        moveTo(w * 0.08f, h * 0.80f)
                        cubicTo(w * 0.26f, h * 0.18f, w * 0.72f, h * 0.12f, w * 0.92f, h * 0.56f)
                    }
                    drawPath(
                        path = arcPath,
                        color = AirmailIndigo.copy(alpha = 0.55f),
                        style = Stroke(
                            width = 1.8.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)
                        )
                    )
                    // Departure & arrival pin dots
                    drawCircle(color = PostalCrimson, radius = 3.5.dp.toPx(), center = Offset(w * 0.08f, h * 0.80f))
                    drawCircle(color = HeritagePostGreen, radius = 3.5.dp.toPx(), center = Offset(w * 0.92f, h * 0.56f))
                }

                DakbhaiSceneType.STAMP_DESK -> {
                    // Wooden sorting desk edge
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFFC29A6A), Color(0xFF946C3E))),
                        topLeft = Offset(w * 0.06f, h * 0.78f),
                        size = Size(w * 0.88f, h * 0.14f),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    // Red ink pad on left
                    drawRoundRect(
                        color = Color(0xFF5C4233),
                        topLeft = Offset(w * 0.08f, h * 0.68f),
                        size = Size(w * 0.22f, h * 0.11f),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    drawRoundRect(
                        color = PostalCrimson,
                        topLeft = Offset(w * 0.10f, h * 0.65f),
                        size = Size(w * 0.18f, h * 0.05f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                    // Stamped circular ink mark on right desk paper
                    drawCircle(
                        color = AirmailIndigo.copy(alpha = 0.25f),
                        radius = w * 0.085f,
                        center = Offset(w * 0.82f, h * 0.66f),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    drawCircle(
                        color = AirmailIndigo.copy(alpha = 0.18f),
                        radius = w * 0.055f,
                        center = Offset(w * 0.82f, h * 0.66f),
                        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f), 0f))
                    )
                    // Tiny vintage magnifying glass peeking at right
                    drawCircle(
                        color = AntiqueBrass,
                        radius = w * 0.06f,
                        center = Offset(w * 0.84f, h * 0.34f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawLine(
                        color = Color(0xFF7D4B24),
                        start = Offset(w * 0.80f, h * 0.39f),
                        end = Offset(w * 0.75f, h * 0.46f),
                        strokeWidth = 2.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                DakbhaiSceneType.DOORSTEP_DELIVERY -> {
                    // Warm vintage wooden door behind mascot
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFFBC8A5F), Color(0xFF8C5D38))),
                        topLeft = Offset(w * 0.08f, h * 0.12f),
                        size = Size(w * 0.28f, h * 0.72f),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    // Door panel inset
                    drawRoundRect(
                        color = Color(0xFF754A29),
                        topLeft = Offset(w * 0.12f, h * 0.20f),
                        size = Size(w * 0.20f, h * 0.26f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color(0xFF754A29),
                        topLeft = Offset(w * 0.12f, h * 0.52f),
                        size = Size(w * 0.20f, h * 0.24f),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                    // Brass doorknob
                    drawCircle(
                        color = AntiqueBrass,
                        radius = 3.dp.toPx(),
                        center = Offset(w * 0.31f, h * 0.49f)
                    )
                    // Woven doorstep mat
                    drawRoundRect(
                        color = KraftTan,
                        topLeft = Offset(w * 0.04f, h * 0.80f),
                        size = Size(w * 0.92f, h * 0.12f),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = SepiaInk.copy(alpha = 0.22f),
                        topLeft = Offset(w * 0.04f, h * 0.80f),
                        size = Size(w * 0.92f, h * 0.12f),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                DakbhaiSceneType.WAX_SEAL_CELEBRATION -> {
                    // Glowing heritage green circular backdrop
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(HeritagePostGreen.copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(w * 0.5f, h * 0.5f),
                            radius = w * 0.42f
                        ),
                        radius = w * 0.42f,
                        center = Offset(w * 0.5f, h * 0.5f)
                    )
                    // Vintage postage confetti dots & diamonds
                    val confetti = listOf(
                        Triple(0.14f, 0.24f, PostalCrimson),
                        Triple(0.84f, 0.20f, AntiqueBrass),
                        Triple(0.18f, 0.64f, AirmailIndigo),
                        Triple(0.86f, 0.62f, HeritagePostGreen),
                        Triple(0.28f, 0.12f, AntiqueBrass),
                        Triple(0.74f, 0.14f, PostalCrimson)
                    )
                    confetti.forEach { (cx, cy, c) ->
                        drawCircle(color = c.copy(alpha = 0.85f), radius = 3.2.dp.toPx(), center = Offset(w * cx, h * cy))
                    }
                    // Wax seal medallion on bottom right
                    val sealC = Offset(w * 0.80f, h * 0.72f)
                    drawCircle(color = HeritagePostGreen, radius = 10.dp.toPx(), center = sealC)
                    drawCircle(
                        color = CrispIvory.copy(alpha = 0.45f),
                        radius = 7.5.dp.toPx(),
                        center = sealC,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    val checkPath = Path().apply {
                        moveTo(sealC.x - 4.dp.toPx(), sealC.y)
                        lineTo(sealC.x - 1.dp.toPx(), sealC.y + 3.dp.toPx())
                        lineTo(sealC.x + 4.5.dp.toPx(), sealC.y - 3.dp.toPx())
                    }
                    drawPath(
                        path = checkPath,
                        color = CrispIvory,
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                DakbhaiSceneType.EMPTY_LETTERBOX -> {
                    // Warm cream rug
                    drawOval(
                        color = KraftTan.copy(alpha = 0.72f),
                        topLeft = Offset(w * 0.12f, h * 0.80f),
                        size = Size(w * 0.76f, h * 0.14f)
                    )
                    // Tilted vintage postcard waiting to be mailed on the left
                    rotate(degrees = -14f, pivot = Offset(w * 0.18f, h * 0.66f)) {
                        drawRoundRect(
                            color = CrispIvory,
                            topLeft = Offset(w * 0.06f, h * 0.54f),
                            size = Size(w * 0.25f, h * 0.20f),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                        drawRoundRect(
                            color = AirmailIndigo.copy(alpha = 0.55f),
                            topLeft = Offset(w * 0.06f, h * 0.54f),
                            size = Size(w * 0.25f, h * 0.20f),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                            style = Stroke(width = 1.dp.toPx())
                        )
                        drawRect(
                            color = PostalCrimson.copy(alpha = 0.7f),
                            topLeft = Offset(w * 0.23f, h * 0.57f),
                            size = Size(w * 0.055f, h * 0.07f)
                        )
                    }
                }
            }
        }

        val mascotOffsetX = when (scene) {
            DakbhaiSceneType.POSTBOX_WATCH -> 12.dp
            DakbhaiSceneType.DOORSTEP_DELIVERY -> 12.dp
            else -> 0.dp
        }
        val mascotOffsetY = when (scene) {
            DakbhaiSceneType.AIRMAIL_FLIGHT -> (-2).dp
            DakbhaiSceneType.STAMP_DESK -> 0.dp
            else -> 2.dp
        }

        DakbhaiMascot(
            mood = mood,
            size = mascotSize,
            holdingParcel = holdingParcel,
            reaction = reaction,
            interactive = interactive,
            showPlaneProp = showPlaneProp,
            modifier = Modifier.offset(x = mascotOffsetX, y = mascotOffsetY)
        )
    }
}
