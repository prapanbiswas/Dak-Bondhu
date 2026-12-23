package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AirmailIndigo
import com.example.ui.theme.AntiqueBrass
import com.example.ui.theme.CourierPrimeFontFamily
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FadedInk
import com.example.ui.theme.HeritagePostGreen
import com.example.ui.theme.KraftTan
import com.example.ui.theme.LedgerRule
import com.example.ui.theme.NotoSerifBengaliFontFamily
import com.example.ui.theme.PostalCrimson
import com.example.ui.theme.PostcardPaper
import com.example.ui.theme.SepiaInk
import com.example.ui.theme.VintageBorder
import kotlin.math.ceil

/**
 * Full-screen procedural aged postcard paper texture drawn strictly on Compose Canvas
 * (subtle cotton fibers, warm paper grain speckles, and gentle corner vignette).
 */
@Composable
fun PostcardPaperBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PostcardPaper)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            // Subtle warm top-to-bottom paper tone shift + soft aged vignette
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFF9F3E7),
                        PostcardPaper,
                        Color(0xFFEEE3CE)
                    )
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0x18B59B70)),
                    center = Offset(size.width * 0.5f, size.height * 0.42f),
                    radius = maxOf(size.width, size.height) * 0.78f
                )
            )

            // Deterministic pseudo-random cotton speckles & paper fibers (zero allocations per frame)
            var seed = 0x5EED1234L
            fun nextFloat(): Float {
                seed = (seed * 6364136223846793005L + 1442695040888963407L) and 0x7FFFFFFFFFFFFFFFL
                return (seed % 10000L) / 10000f
            }

            // Faint grain speckles
            val speckleColor = Color(0xFF8C724E)
            for (i in 0 until 210) {
                val x = nextFloat() * size.width
                val y = nextFloat() * size.height
                val r = 0.7.dp.toPx() + nextFloat() * 1.1.dp.toPx()
                val alpha = 0.03f + nextFloat() * 0.045f
                drawCircle(
                    color = speckleColor.copy(alpha = alpha),
                    radius = r,
                    center = Offset(x, y)
                )
            }

            // Delicate horizontal laid-paper watermark lines
            val laidColor = Color(0xFF9E8460).copy(alpha = 0.045f)
            val stepY = 26.dp.toPx()
            var y = stepY
            while (y < size.height) {
                drawLine(
                    color = laidColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 0.8.dp.toPx()
                )
                y += stepY
            }

            // Tiny cotton fibers
            for (i in 0 until 42) {
                val sx = nextFloat() * size.width
                val sy = nextFloat() * size.height
                val dx = (nextFloat() - 0.5f) * 18.dp.toPx()
                val dy = (nextFloat() - 0.5f) * 10.dp.toPx()
                drawLine(
                    color = Color(0xFF7A6346).copy(alpha = 0.05f),
                    start = Offset(sx, sy),
                    end = Offset(sx + dx, sy + dy),
                    strokeWidth = 0.7.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        content()
    }
}

/**
 * Classic alternating angled red & indigo airmail chevron stripe border.
 */
@Composable
fun AirmailChevronBorder(
    modifier: Modifier = Modifier,
    height: Dp = 6.dp
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val h = size.height
        val stripeW = h * 2.1f
        val skew = h * 1.1f
        val count = ceil((size.width + skew) / stripeW).toInt() + 1

        clipRect {
            drawRect(color = CrispIvory)
            val path = Path()
            for (i in -1 until count) {
                val x0 = i * stripeW
                if (i % 2 == 0) {
                    val color = if ((i / 2) % 2 == 0) PostalCrimson else AirmailIndigo
                    path.reset()
                    path.moveTo(x0, h)
                    path.lineTo(x0 + skew, 0f)
                    path.lineTo(x0 + skew + stripeW * 0.9f, 0f)
                    path.lineTo(x0 + stripeW * 0.9f, h)
                    path.close()
                    drawPath(path = path, color = color.copy(alpha = 0.9f))
                }
            }
        }
    }
}

/**
 * Scalloped perforated vintage postage stamp showing a flag or monogram, country code,
 * and denomination figure. Drawn completely in Compose Canvas.
 */
@Composable
fun PerforatedStampBadge(
    topLabel: String,
    centerEmoji: String,
    codeLabel: String,
    accentColor: Color = PostalCrimson,
    modifier: Modifier = Modifier,
    stampWidth: Dp = 54.dp,
    stampHeight: Dp = 62.dp,
    rotationDegrees: Float = 0f,
    denomination: String = "৳৫"
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .rotate(rotationDegrees)
            .size(width = stampWidth, height = stampHeight)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val notchR = 2.6.dp.toPx()

            // Soft drop shadow behind stamp
            drawRect(
                color = Color(0x222D241C),
                topLeft = Offset(1.5.dp.toPx(), 2.dp.toPx()),
                size = Size(w - 2.dp.toPx(), h - 2.dp.toPx())
            )

            // Ivory stamp sheet base
            drawRect(
                color = Color(0xFFFFFDF8),
                topLeft = Offset.Zero,
                size = Size(w, h)
            )

            // Inner tinted postal frame
            val pad = 4.5.dp.toPx()
            drawRect(
                color = accentColor.copy(alpha = 0.14f),
                topLeft = Offset(pad, pad),
                size = Size(w - pad * 2f, h - pad * 2f)
            )
            drawRect(
                color = accentColor.copy(alpha = 0.85f),
                topLeft = Offset(pad, pad),
                size = Size(w - pad * 2f, h - pad * 2f),
                style = Stroke(width = 1.dp.toPx())
            )
            val innerPad = 6.5.dp.toPx()
            drawRect(
                color = accentColor.copy(alpha = 0.35f),
                topLeft = Offset(innerPad, innerPad),
                size = Size(w - innerPad * 2f, h - innerPad * 2f),
                style = Stroke(width = 0.6.dp.toPx())
            )

            // Perforated edge notches cut with paper background color
            val stepX = (w / 6f)
            var x = stepX * 0.5f
            while (x < w) {
                drawCircle(color = PostcardPaper, radius = notchR, center = Offset(x, 0f))
                drawCircle(color = PostcardPaper, radius = notchR, center = Offset(x, h))
                x += stepX
            }
            val stepY = (h / 7f)
            var y = stepY * 0.5f
            while (y < h) {
                drawCircle(color = PostcardPaper, radius = notchR, center = Offset(0f, y))
                drawCircle(color = PostcardPaper, radius = notchR, center = Offset(w, y))
                y += stepY
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 7.dp)
        ) {
            Text(
                text = topLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    lineHeight = 11.sp,
                    letterSpacing = 0.2.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = centerEmoji,
                fontSize = 18.sp,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(1.dp))
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = codeLabel,
                    fontFamily = CourierPrimeFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    color = SepiaInk
                )
                if (denomination.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = denomination,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 7.5.sp,
                            lineHeight = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accentColor
                    )
                }
            }
        }
    }
}

/**
 * Tilted circular postmark cancellation seal with inner ring and wavy cancellation bars.
 * Optionally animates a crisp ink "thump" on mount.
 */
@Composable
fun PostmarkCancellationSeal(
    topText: String,
    centerText: String,
    bottomText: String,
    inkColor: Color = AirmailIndigo,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    rotationDegrees: Float = -11f,
    showWaveBars: Boolean = false,
    animateThump: Boolean = false
) {
    var mounted by remember { mutableStateOf(!animateThump) }
    LaunchedEffect(animateThump) {
        if (animateThump) mounted = true
    }
    val scale by animateFloatAsState(
        targetValue = if (mounted) 1f else 1.45f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "postmark_thump"
    )
    val alpha by animateFloatAsState(
        targetValue = if (mounted) 0.86f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "postmark_alpha"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .scale(scale)
            .alpha(alpha)
            .rotate(rotationDegrees)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = minOf(this.size.width, this.size.height) / 2f
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                drawCircle(
                    color = inkColor,
                    radius = r - 1.5.dp.toPx(),
                    center = c,
                    style = Stroke(width = 1.6.dp.toPx())
                )
                drawCircle(
                    color = inkColor.copy(alpha = 0.7f),
                    radius = r - 5.dp.toPx(),
                    center = c,
                    style = Stroke(
                        width = 0.9.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3f), 0f)
                    )
                )
                // Horizontal band dividers around center date/status
                val bandOffset = r * 0.3f
                drawLine(
                    color = inkColor.copy(alpha = 0.65f),
                    start = Offset(c.x - r * 0.82f, c.y - bandOffset),
                    end = Offset(c.x + r * 0.82f, c.y - bandOffset),
                    strokeWidth = 0.9.dp.toPx()
                )
                drawLine(
                    color = inkColor.copy(alpha = 0.65f),
                    start = Offset(c.x - r * 0.82f, c.y + bandOffset),
                    end = Offset(c.x + r * 0.82f, c.y + bandOffset),
                    strokeWidth = 0.9.dp.toPx()
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                Text(
                    text = topText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 7.5.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = inkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = centerText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = inkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = bottomText,
                    fontFamily = CourierPrimeFontFamily,
                    fontSize = 7.sp,
                    lineHeight = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = inkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (showWaveBars) {
            Spacer(modifier = Modifier.width(4.dp))
            Canvas(modifier = Modifier.size(width = 28.dp, height = size * 0.56f)) {
                val path = Path()
                for (row in 0..3) {
                    val yBase = (row + 0.5f) * (this.size.height / 4f)
                    path.reset()
                    path.moveTo(0f, yBase)
                    val segW = this.size.width / 3f
                    for (seg in 0..2) {
                        val sx = seg * segW
                        val amp = if (seg % 2 == 0) -2.2.dp.toPx() else 2.2.dp.toPx()
                        path.quadraticTo(
                            sx + segW * 0.5f,
                            yBase + amp,
                            sx + segW,
                            yBase
                        )
                    }
                    drawPath(
                        path = path,
                        color = inkColor.copy(alpha = 0.58f),
                        style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

/**
 * Vintage horizontal postcard address ruling divider line.
 */
@Composable
fun PostcardRuledDivider(
    modifier: Modifier = Modifier,
    color: Color = LedgerRule,
    dashed: Boolean = false
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
    ) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f) else null
        )
    }
}

/**
 * Embossed wax seal status pill for Delivered / Domestic Portal / Status indicators.
 */
@Composable
fun WaxSealPill(
    label: String,
    sealColor: Color = HeritagePostGreen,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = sealColor.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, sealColor.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            if (icon != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(sealColor)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = CrispIvory,
                        modifier = Modifier.size(10.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(sealColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = sealColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Classic bordered vintage postcard container with optional top airmail chevron edge.
 */
@Composable
fun VintagePostcardSurface(
    modifier: Modifier = Modifier,
    showAirmailTop: Boolean = true,
    backgroundColor: Color = CrispIvory,
    borderColor: Color = VintageBorder,
    elevation: Dp = 2.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = elevation,
        modifier = modifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (showAirmailTop) {
                AirmailChevronBorder(height = 5.dp)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 0.dp,
                        color = Color.Transparent
                    ),
                content = content
            )
        }
    }
}

/**
 * Small serif "POST CARD / ডাক কার্ড" corner monogram for vintage authenticity.
 */
@Composable
fun PostcardCornerHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            fontFamily = NotoSerifBengaliFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.8.sp,
            color = FadedInk
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = AntiqueBrass
            )
        }
    }
}
