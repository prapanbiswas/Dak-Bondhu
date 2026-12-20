package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AirmailIndigo
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FadedInk
import com.example.ui.theme.HeritagePostGreen
import com.example.ui.theme.PostalCrimson
import com.example.ui.theme.PostcardPaper
import com.example.ui.theme.VintageBorder
import com.example.ui.theme.WaxOrange
import com.example.util.AppConfig
import com.example.util.CountryCatalog
import kotlin.math.atan2

/**
 * Vintage postcard route card with scalloped perforated postage stamps for origin and
 * Bangladesh (🇧🇩 BD), joined by an animated dashed airmail flight arc.
 */
@Composable
fun RouteCard(
    sendingCountryCode: String,
    isDelivered: Boolean,
    isBangla: Boolean,
    progressPercent: Float = if (isDelivered) 1f else 0.5f,
    isProblem: Boolean = false,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "route_flight")
    val dashPhase by infiniteTransition.animateFloat(
        initialValue = 28f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dash_phase"
    )
    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "plane_pulse"
    )

    val animatedProgress by animateFloatAsState(
        targetValue = progressPercent.coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = 700),
        label = "flight_progress"
    )

    val sendingFlag = CountryCatalog.isoToFlagEmoji(sendingCountryCode)
    val sendingName = CountryCatalog.getName(sendingCountryCode, isBangla)
    val bdCode = AppConfig.INCOMING_DESTINATION_COUNTRY_CODE
    val bdFlag = CountryCatalog.isoToFlagEmoji(bdCode)
    val bdName = CountryCatalog.getName(bdCode, isBangla)

    val accentColor = when {
        isDelivered -> HeritagePostGreen
        isProblem -> WaxOrange
        else -> AirmailIndigo
    }

    Surface(
        shape = RoundedCornerShape(if (compact) 8.dp else 10.dp),
        color = if (compact) PostcardPaper.copy(alpha = 0.72f) else CrispIvory,
        border = BorderStroke(1.dp, VintageBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!compact) {
                AirmailChevronBorder(height = 4.dp)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (compact) 8.dp else 12.dp,
                        vertical = if (compact) 6.dp else 12.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    PerforatedStampBadge(
                        topLabel = if (isBangla) "প্রেরক" else "ORIGIN",
                        centerEmoji = sendingFlag,
                        codeLabel = sendingCountryCode.uppercase(),
                        denomination = "",
                        accentColor = AirmailIndigo,
                        stampWidth = if (compact) 46.dp else 54.dp,
                        stampHeight = if (compact) 52.dp else 60.dp,
                        rotationDegrees = if (compact) -2f else -4f
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = sendingName,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compact) 10.5.sp else 11.5.sp),
                        color = FadedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1.25f)
                        .height(if (compact) 34.dp else 46.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (compact) 30.dp else 42.dp)
                    ) {
                        if (size.width <= 0f || size.height <= 0f) return@Canvas
                        val yMid = size.height * 0.68f
                        val startX = 6.dp.toPx()
                        val endX = size.width - 6.dp.toPx()
                        if (endX <= startX) return@Canvas
                        val midX = (startX + endX) / 2f
                        val arcDip = if (compact) 12.dp.toPx() else 18.dp.toPx()

                        val fullPath = Path().apply {
                            moveTo(startX, yMid)
                            quadraticTo(midX, yMid - arcDip, endX, yMid)
                        }
                        drawPath(
                            path = fullPath,
                            color = accentColor.copy(alpha = 0.35f),
                            style = Stroke(
                                width = 1.8.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 8f), dashPhase)
                            )
                        )

                        val t = animatedProgress
                        val inv = 1f - t
                        val px = inv * inv * startX + 2f * inv * t * midX + t * t * endX
                        val py = inv * inv * yMid + 2f * inv * t * (yMid - arcDip) + t * t * yMid

                        val dx = 2f * inv * (midX - startX) + 2f * t * (endX - midX)
                        val dy = 2f * inv * ((yMid - arcDip) - yMid) + 2f * t * (yMid - (yMid - arcDip))
                        val angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()

                        val completedPath = Path().apply {
                            moveTo(startX, yMid)
                            val steps = 16
                            for (step in 1..steps) {
                                val st = t * (step / steps.toFloat())
                                val sinv = 1f - st
                                val sx = sinv * sinv * startX + 2f * sinv * st * midX + st * st * endX
                                val sy = sinv * sinv * yMid + 2f * sinv * st * (yMid - arcDip) + st * st * yMid
                                lineTo(sx, sy)
                            }
                        }
                        drawPath(
                            path = completedPath,
                            color = accentColor,
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                        )

                        drawCircle(color = accentColor, radius = 3.dp.toPx(), center = Offset(startX, yMid))
                        drawCircle(
                            color = if (isDelivered) HeritagePostGreen else VintageBorder,
                            radius = 3.dp.toPx(),
                            center = Offset(endX, yMid)
                        )

                        val pSize = if (compact) 6.5.dp.toPx() else 8.5.dp.toPx()
                        drawCircle(
                            color = accentColor.copy(alpha = 0.22f),
                            radius = pSize * pulseRadius,
                            center = Offset(px, py)
                        )

                        rotate(degrees = angleDeg, pivot = Offset(px, py)) {
                            val planePath = Path().apply {
                                moveTo(px + pSize, py)
                                lineTo(px - pSize * 0.55f, py - pSize * 0.72f)
                                lineTo(px - pSize * 0.15f, py)
                                lineTo(px - pSize * 0.55f, py + pSize * 0.72f)
                                close()
                            }
                            drawPath(
                                path = planePath,
                                color = when {
                                    isDelivered -> HeritagePostGreen
                                    isProblem -> WaxOrange
                                    else -> PostalCrimson
                                }
                            )
                        }
                    }
                    if (!compact) {
                        Text(
                            text = if (isBangla) "বিমান ডাক" else "AIR MAIL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = AirmailIndigo.copy(alpha = 0.7f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 0.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    PerforatedStampBadge(
                        topLabel = if (isBangla) "গন্তব্য" else "DEST.",
                        centerEmoji = bdFlag,
                        codeLabel = bdCode,
                        denomination = if (isBangla) "৳৫" else "",
                        accentColor = PostalCrimson,
                        stampWidth = if (compact) 46.dp else 54.dp,
                        stampHeight = if (compact) 52.dp else 60.dp,
                        rotationDegrees = if (compact) 2f else 3f
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = bdName,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = if (compact) 10.5.sp else 11.5.sp),
                        color = FadedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
