package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withRotation
import androidx.core.graphics.withSave
import com.example.R
import com.example.data.db.ParcelWithEvents
import com.example.data.parser.TrackingStage
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil

data class PostcardShareData(
    val trackingId: String,
    val displayName: String,
    val serviceLabel: String,
    val originCode: String,
    val originFlag: String,
    val originName: String,
    val isDomestic: Boolean,
    val isDelivered: Boolean,
    val isProblem: Boolean,
    val progressStepIndex: Int,
    val statusHeadline: String,
    val locationLine: String,
    val dateLine: String,
    val isBangla: Boolean
) {
    companion object {
        fun fromParcel(
            context: Context,
            item: ParcelWithEvents,
            isBangla: Boolean
        ): PostcardShareData {
            val parcel = item.parcel
            val latestEvent = item.orderedEvents.firstOrNull()
            val hasScans = latestEvent != null
            val stage = latestEvent?.stage ?: TrackingStage.LEFT_ORIGIN
            val rawStatus = latestEvent?.statusText.orEmpty()
            val rawLocation = latestEvent?.locationText.orEmpty()

            val headline = when {
                parcel.isDomestic && parcel.isDelivered -> context.getString(R.string.stage_delivered)
                parcel.isDomestic -> context.getString(R.string.domestic_live_portal_badge)
                hasScans -> TrackingStageLabels.getTitle(context, stage, rawStatus)
                else -> context.getString(R.string.no_tracking_info_yet)
            }

            val location = when {
                parcel.isDomestic -> if (isBangla) "বাংলাদেশ ডাক বিভাগ" else "Bangladesh Post"
                else -> TimeFormatter.toTitleCaseLocation(rawLocation)
            }

            val dateLine = when {
                !parcel.isDomestic && latestEvent != null && latestEvent.eventEpochMs > 0L ->
                    TimeFormatter.formatEventDisplayDate(
                        latestEvent.eventEpochMs,
                        latestEvent.timestampText,
                        isBangla = isBangla
                    )
                parcel.lastUpdatedEpochMs > 0L ->
                    TimeFormatter.formatClockTime(parcel.lastUpdatedEpochMs, isBangla = isBangla)
                else -> ""
            }

            val originCode = if (parcel.isDomestic) "BD" else parcel.sendingCountryCode.uppercase()

            return PostcardShareData(
                trackingId = parcel.trackingId,
                displayName = parcel.nickname.ifBlank { parcel.trackingId },
                serviceLabel = TrackingIdValidator.describeServicePrefix(parcel.trackingId.take(2), isBangla),
                originCode = originCode,
                originFlag = CountryCatalog.isoToFlagEmoji(originCode),
                originName = CountryCatalog.getName(originCode, isBangla),
                isDomestic = parcel.isDomestic,
                isDelivered = parcel.isDelivered,
                isProblem = hasScans && !parcel.isDomestic && stage.isProblem,
                progressStepIndex = if (hasScans) item.highestStepperIndex else 0,
                statusHeadline = headline,
                locationLine = location,
                dateLine = dateLine,
                isBangla = isBangla
            )
        }
    }
}

/**
 * Generates an authentic, high-resolution vintage postcard PNG bitmap featuring
 * aged paper texture, airmail chevron borders, scalloped perforated postage stamps,
 * circular postmark cancellation seal with wavy bars, dashed flight arc, and real
 * bundled Bengali + Latin typography.
 */
object PostcardShareRenderer {

    const val WIDTH = 1200
    const val HEIGHT = 760

    private val PAPER_LIGHT = "#FAF4E7".toColorInt()
    private val PAPER_MID = "#F4EBDA".toColorInt()
    private val PAPER_DARK = "#EADDC4".toColorInt()
    private val IVORY = "#FFFBF2".toColorInt()
    private val CRIMSON = "#C23B2A".toColorInt()
    private val INDIGO = "#1D426B".toColorInt()
    private val INDIGO_SOFT = "#DDE7F2".toColorInt()
    private val GREEN = "#1E6B52".toColorInt()
    private val GREEN_SOFT = "#D9EDE5".toColorInt()
    private val ORANGE = "#C86420".toColorInt()
    private val ORANGE_SOFT = "#F9E5D2".toColorInt()
    private val CRIMSON_SOFT = "#F7E0DB".toColorInt()
    private val SEPIA = "#2D241C".toColorInt()
    private val FADED = "#6B5B4D".toColorInt()
    private val BORDER = "#D6C3A0".toColorInt()
    private val RULE = "#DFD0B5".toColorInt()

    private fun safeFont(context: Context, resId: Int, fallbackStyle: Int = Typeface.NORMAL): Typeface {
        return runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull()
            ?: Typeface.create(Typeface.DEFAULT, fallbackStyle)
    }

    fun renderBitmap(context: Context, data: PostcardShareData): Bitmap {
        val bitmap = createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val serifBold = safeFont(context, R.font.noto_serif_bengali_bold, Typeface.BOLD)
        val sansReg = safeFont(context, R.font.hind_siliguri, Typeface.NORMAL)
        val sansSemi = safeFont(context, R.font.hind_siliguri_semibold, Typeface.BOLD)
        val sansBold = safeFont(context, R.font.hind_siliguri_bold, Typeface.BOLD)
        val monoBold = safeFont(context, R.font.courier_prime, Typeface.BOLD)

        drawAgedPaper(canvas)
        drawAirmailBorder(canvas, 0f, 22f)
        drawAirmailBorder(canvas, HEIGHT - 22f, 22f)
        drawFrameAndCenterRule(canvas)

        // Accent color by state
        val accent = when {
            data.isDelivered -> GREEN
            data.isProblem -> ORANGE
            data.isDomestic -> CRIMSON
            else -> INDIGO
        }
        val accentSoft = when {
            data.isDelivered -> GREEN_SOFT
            data.isProblem -> ORANGE_SOFT
            data.isDomestic -> CRIMSON_SOFT
            else -> INDIGO_SOFT
        }

        // === LEFT COLUMN (Brand, Name, ID, Status, Timeline Dots) ===
        val leftX = 68f
        val leftMaxW = 636f

        val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = CRIMSON
            typeface = serifBold
            textSize = 24f
        }
        val cornerText = if (data.isBangla) "পোস্ট কার্ড  •  ডাক বন্ধু" else "POST CARD  •  DAK BONDHU"
        canvas.drawText(cornerText, leftX, 92f, cornerPaint)

        // Tiny subtitle rule under corner header
        val thinRule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RULE
            strokeWidth = 2f
        }
        canvas.drawLine(leftX, 110f, leftX + leftMaxW, 110f, thinRule)

        // Flight route pill/arc line above title
        drawMiniRouteArc(canvas, leftX, 152f, leftX + leftMaxW, data, accent, monoBold, sansSemi)

        // Parcel Nickname / Display Name (wrapped cleanly via StaticLayout for Bengali matras)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SEPIA
            typeface = serifBold
            textSize = 44f
        }
        val titleLayout = StaticLayout.Builder.obtain(
            data.displayName, 0, data.displayName.length, titlePaint, leftMaxW.toInt()
        )
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(6f, 1.05f)
            .setMaxLines(2)
            .build()
        canvas.withSave {
            translate(leftX, 200f)
            titleLayout.draw(this)
        }
        var cursorY = 200f + titleLayout.height + 18f

        // Stamped Tracking ID Box (monospace)
        val idPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SEPIA
            typeface = monoBold
            textSize = 30f
            letterSpacing = 0.08f
        }
        val idTextW = idPaint.measureText(data.trackingId)
        val idRect = RectF(leftX, cursorY, leftX + idTextW + 44f, cursorY + 58f)
        canvas.drawRoundRect(
            idRect, 10f, 10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = IVORY }
        )
        canvas.drawRoundRect(
            idRect, 10f, 10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BORDER
                style = Paint.Style.STROKE
                strokeWidth = 2.4f
                pathEffect = DashPathEffect(floatArrayOf(10f, 6f), 0f)
            }
        )
        canvas.drawText(data.trackingId, leftX + 22f, cursorY + 39f, idPaint)
        cursorY += 86f

        // Status Card Banner
        val statusCardRect = RectF(leftX, cursorY, leftX + leftMaxW, cursorY + 188f)
        canvas.drawRoundRect(
            statusCardRect, 18f, 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentSoft }
        )
        canvas.drawRoundRect(
            statusCardRect, 18f, 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(110, Color.red(accent), Color.green(accent), Color.blue(accent))
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }
        )

        // Status headline
        val statusPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            typeface = sansBold
            textSize = 34f
        }
        val statusLayout = StaticLayout.Builder.obtain(
            data.statusHeadline, 0, data.statusHeadline.length, statusPaint, (leftMaxW - 56f).toInt()
        )
            .setMaxLines(1)
            .build()
        canvas.withSave {
            translate(leftX + 28f, cursorY + 22f)
            statusLayout.draw(this)
        }

        // Location line
        if (data.locationLine.isNotBlank()) {
            val locPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SEPIA
                typeface = sansSemi
                textSize = 24f
            }
            val locLayout = StaticLayout.Builder.obtain(
                data.locationLine, 0, data.locationLine.length, locPaint, (leftMaxW - 56f).toInt()
            )
                .setMaxLines(1)
                .build()
            canvas.withSave {
                translate(leftX + 28f, cursorY + 80f)
                locLayout.draw(this)
            }
        }

        // Date/time line
        if (data.dateLine.isNotBlank()) {
            val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = FADED
                typeface = sansReg
                textSize = 22f
            }
            canvas.drawText(data.dateLine, leftX + 28f, cursorY + 152f, datePaint)
        }

        // Bottom 5-dot progress bar (International) or BD domestic badge
        val footerY = 668f
        if (!data.isDomestic) {
            drawFiveDotProgress(canvas, leftX, footerY - 12f, data.progressStepIndex, data.isDelivered, data.isProblem)
        } else {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = CRIMSON
                typeface = sansBold
                textSize = 21f
            }
            val label = if (data.isBangla) "বাংলাদেশ ডাক বিভাগ  •  দেশীয় ডাক" else "BANGLADESH POST  •  DOMESTIC MAIL"
            canvas.drawText(label, leftX, footerY, badgePaint)
        }

        // === RIGHT COLUMN (Stamps, Postmark Seal, Vintage Address Rules) ===
        val rightX = 768f
        val rightW = WIDTH - rightX - 64f

        if (data.isDomestic) {
            // Large centered heritage BD domestic stamp
            drawPerforatedStamp(
                canvas = canvas,
                centerX = rightX + rightW * 0.62f,
                centerY = 198f,
                w = 178f,
                h = 208f,
                rotationDeg = 4f,
                topLabel = if (data.isBangla) "বাংলাদেশ ডাক" else "BD POST",
                emoji = "🇧🇩",
                codeLabel = "BD",
                denom = if (data.isBangla) "৳৫" else "৳5",
                accent = if (data.isDelivered) GREEN else CRIMSON,
                sansBold = sansBold,
                monoBold = monoBold
            )
        } else {
            // Pair of international stamps (Origin + Destination BD)
            drawPerforatedStamp(
                canvas = canvas,
                centerX = rightX + 92f,
                centerY = 186f,
                w = 148f,
                h = 176f,
                rotationDeg = -5f,
                topLabel = if (data.isBangla) "প্রেরক" else "ORIGIN",
                emoji = data.originFlag,
                codeLabel = data.originCode,
                denom = "",
                accent = INDIGO,
                sansBold = sansBold,
                monoBold = monoBold
            )
            drawPerforatedStamp(
                canvas = canvas,
                centerX = rightX + rightW - 78f,
                centerY = 194f,
                w = 148f,
                h = 176f,
                rotationDeg = 4f,
                topLabel = if (data.isBangla) "গন্তব্য" else "DEST.",
                emoji = "🇧🇩",
                codeLabel = "BD",
                denom = if (data.isBangla) "৳৫" else "৳5",
                accent = CRIMSON,
                sansBold = sansBold,
                monoBold = monoBold
            )
        }

        // Overlapping Circular Postmark Cancellation Seal with wavy bars
        drawPostmarkSeal(
            canvas = canvas,
            cx = rightX + 128f,
            cy = 344f,
            radius = 74f,
            rotationDeg = -12f,
            inkColor = if (data.isDelivered) GREEN else INDIGO,
            topText = if (data.isBangla) "ঢাকা জিপিও" else "DHAKA GPO",
            centerText = when {
                data.isDelivered && data.isBangla -> "বিতরিত"
                data.isDelivered -> "DELIVERED"
                data.isBangla -> "ডাক"
                else -> "POST"
            },
            bottomText = "BD",
            sansBold = sansBold,
            monoBold = monoBold
        )

        // Classic Postcard Address Ruled Lines on bottom right
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RULE
            strokeWidth = 2.2f
        }
        val addrLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = FADED
            typeface = sansSemi
            textSize = 20f
        }
        val addrValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SEPIA
            typeface = sansBold
            textSize = 23f
        }

        val ruleStartY = 478f
        canvas.drawText(
            if (data.isBangla) "ডাকের ধরন" else "MAIL SERVICE",
            rightX, ruleStartY - 12f, addrLabelPaint
        )
        canvas.drawText(data.serviceLabel, rightX, ruleStartY + 26f, addrValuePaint)
        canvas.drawLine(rightX, ruleStartY + 42f, rightX + rightW, ruleStartY + 42f, rulePaint)

        canvas.drawText(
            if (data.isBangla) "রুট" else "POSTAL ROUTE",
            rightX, ruleStartY + 86f, addrLabelPaint
        )
        val routeText = if (data.isDomestic) {
            if (data.isBangla) "বাংলাদেশ (দেশীয়)" else "Bangladesh (Domestic)"
        } else {
            "${data.originName} → ${if (data.isBangla) "বাংলাদেশ" else "Bangladesh"}"
        }
        canvas.drawText(routeText, rightX, ruleStartY + 124f, addrValuePaint)
        canvas.drawLine(rightX, ruleStartY + 140f, rightX + rightW, ruleStartY + 140f, rulePaint)

        // Watermark footer
        val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = FADED
            typeface = sansSemi
            textSize = 19f
            textAlign = Paint.Align.RIGHT
        }
        val wm = if (data.isBangla) "ডাক বন্ধু • বাংলাদেশ ডাক ট্র্যাকার" else "Dak Bondhu • Bangladesh Post Tracker"
        canvas.drawText(wm, WIDTH - 64f, footerY, wmPaint)

        return bitmap
    }

    private fun drawAgedPaper(canvas: Canvas) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, HEIGHT.toFloat(),
                intArrayOf(PAPER_LIGHT, PAPER_MID, PAPER_DARK),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        // Soft corner vignette
        val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH * 0.5f, HEIGHT * 0.45f, WIDTH * 0.72f,
                intArrayOf(Color.TRANSPARENT, Color.argb(32, 140, 114, 78)),
                floatArrayOf(0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), vigPaint)

        // Laid paper horizontal lines
        val laidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(14, 158, 132, 96)
            strokeWidth = 1.4f
        }
        var y = 44f
        while (y < HEIGHT - 22f) {
            canvas.drawLine(0f, y, WIDTH.toFloat(), y, laidPaint)
            y += 34f
        }

        // Deterministic paper speckles & subtle cotton fibers
        var seed = 0x5EED4242L
        fun nextFloat(): Float {
            seed = (seed * 6364136223846793005L + 1442695040888963407L) and 0x7FFFFFFFFFFFFFFFL
            return (seed % 10000L) / 10000f
        }
        val speckPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 260) {
            val x = nextFloat() * WIDTH
            val sy = nextFloat() * HEIGHT
            val r = 1f + nextFloat() * 1.8f
            speckPaint.color = Color.argb((8 + nextFloat() * 14).toInt(), 138, 112, 76)
            canvas.drawCircle(x, sy, r, speckPaint)
        }
    }

    private fun drawAirmailBorder(canvas: Canvas, top: Float, h: Float) {
        canvas.withSave {
            clipRect(0f, top, WIDTH.toFloat(), top + h)
            drawRect(0f, top, WIDTH.toFloat(), top + h, Paint().apply { color = IVORY })
            val stripeW = h * 2.15f
            val skew = h * 1.1f
            val count = ceil((WIDTH + skew) / stripeW).toInt() + 2
            val path = Path()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (i in -1 until count) {
                val x0 = i * stripeW
                if (i % 2 == 0) {
                    paint.color = if ((i / 2) % 2 == 0) CRIMSON else INDIGO
                    path.reset()
                    path.moveTo(x0, top + h)
                    path.lineTo(x0 + skew, top)
                    path.lineTo(x0 + skew + stripeW * 0.9f, top)
                    path.lineTo(x0 + stripeW * 0.9f, top + h)
                    path.close()
                    drawPath(path, paint)
                }
            }
        }
    }

    private fun drawFrameAndCenterRule(canvas: Canvas) {
        val outerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(RectF(28f, 40f, WIDTH - 28f, HEIGHT - 40f), 14f, 14f, outerStroke)

        val innerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(130, 196, 139, 29)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        canvas.drawRoundRect(RectF(36f, 48f, WIDTH - 36f, HEIGHT - 48f), 10f, 10f, innerStroke)

        // Authentic vertical postcard center divider
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RULE
            strokeWidth = 2.2f
        }
        canvas.drawLine(736f, 76f, 736f, HEIGHT - 76f, divPaint)
    }

    private fun drawMiniRouteArc(
        canvas: Canvas,
        startX: Float,
        centerY: Float,
        endX: Float,
        data: PostcardShareData,
        accent: Int,
        monoBold: Typeface,
        sansSemi: Typeface
    ) {
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INDIGO
            typeface = monoBold
            textSize = 22f
        }
        val fromLabel = if (data.isDomestic) "BD" else data.originCode
        canvas.drawText(fromLabel, startX, centerY + 8f, codePaint)

        val destLabel = "BD"
        val destW = codePaint.measureText(destLabel)
        codePaint.color = CRIMSON
        canvas.drawText(destLabel, endX - destW, centerY + 8f, codePaint)

        val lineStart = startX + 52f
        val lineEnd = endX - destW - 22f
        if (lineEnd > lineStart) {
            val midX = (lineStart + lineEnd) / 2f
            val arcPath = Path().apply {
                moveTo(lineStart, centerY)
                quadTo(midX, centerY - 26f, lineEnd, centerY)
            }
            canvas.drawPath(
                arcPath,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accent
                    alpha = 115
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    strokeCap = Paint.Cap.ROUND
                    pathEffect = DashPathEffect(floatArrayOf(12f, 10f), 0f)
                }
            )
            // Small paper plane triangle at apex/end
            val px = if (data.isDelivered) lineEnd - 10f else midX
            val py = if (data.isDelivered) centerY else centerY - 13f
            val plane = Path().apply {
                moveTo(px + 13f, py)
                lineTo(px - 8f, py - 9f)
                lineTo(px - 3f, py)
                lineTo(px - 8f, py + 9f)
                close()
            }
            canvas.drawPath(plane, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })

            val airLabel = if (data.isDomestic) {
                if (data.isBangla) "দেশীয় ডাক" else "DOMESTIC"
            } else {
                if (data.isBangla) "বিমান ডাক" else "AIR MAIL"
            }
            val airPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = FADED
                typeface = sansSemi
                textSize = 17f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(airLabel, midX, centerY + 18f, airPaint)
        }
    }

    private fun drawFiveDotProgress(
        canvas: Canvas,
        startX: Float,
        centerY: Float,
        currentStep: Int,
        isDelivered: Boolean,
        isProblem: Boolean
    ) {
        val stepCount = 5
        val spacing = 86f
        val activeColor = when {
            isDelivered -> GREEN
            isProblem -> ORANGE
            else -> INDIGO
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until stepCount - 1) {
            linePaint.color = if (i < currentStep || isDelivered) activeColor else BORDER
            canvas.drawLine(startX + 14f + i * spacing, centerY, startX + 14f + (i + 1) * spacing, centerY, linePaint)
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until stepCount) {
            val cx = startX + 14f + i * spacing
            val reached = isDelivered || i <= currentStep
            dotPaint.color = if (reached) activeColor else IVORY
            canvas.drawCircle(cx, centerY, if (i == currentStep && !isDelivered) 12f else 9f, dotPaint)
            if (!reached) {
                canvas.drawCircle(
                    cx, centerY, 9f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = BORDER
                        style = Paint.Style.STROKE
                        strokeWidth = 2.5f
                    }
                )
            }
        }
    }

    private fun drawPerforatedStamp(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        w: Float,
        h: Float,
        rotationDeg: Float,
        topLabel: String,
        emoji: String,
        codeLabel: String,
        denom: String,
        accent: Int,
        sansBold: Typeface,
        monoBold: Typeface
    ) {
        canvas.withRotation(rotationDeg, centerX, centerY) {
            val left = centerX - w / 2f
            val top = centerY - h / 2f

            // Drop shadow
            drawRect(
                left + 5f, top + 6f, left + w + 5f, top + h + 6f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(38, 45, 36, 28) }
            )
            // Ivory stamp sheet
            drawRect(left, top, left + w, top + h, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

            // Inner tinted frame
            val pad = 12f
            drawRect(
                left + pad, top + pad, left + w - pad, top + h - pad,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(30, Color.red(accent), Color.green(accent), Color.blue(accent))
                }
            )
            drawRect(
                left + pad, top + pad, left + w - pad, top + h - pad,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accent
                    style = Paint.Style.STROKE
                    strokeWidth = 2.8f
                }
            )
            val ip = 17f
            drawRect(
                left + ip, top + ip, left + w - ip, top + h - ip,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent))
                    style = Paint.Style.STROKE
                    strokeWidth = 1.4f
                }
            )

            // Scalloped perforations matched to paper tone
            val notchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PAPER_MID }
            val notchR = 7f
            val stepX = w / 6f
            var x = left + stepX * 0.5f
            while (x < left + w) {
                drawCircle(x, top, notchR, notchPaint)
                drawCircle(x, top + h, notchR, notchPaint)
                x += stepX
            }
            val stepY = h / 7f
            var y = top + stepY * 0.5f
            while (y < top + h) {
                drawCircle(left, y, notchR, notchPaint)
                drawCircle(left + w, y, notchR, notchPaint)
                y += stepY
            }

            // Stamp texts
            val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                typeface = sansBold
                textSize = 18f
                textAlign = Paint.Align.CENTER
            }
            drawText(topLabel, centerX, top + 46f, topPaint)

            val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 48f
                textAlign = Paint.Align.CENTER
            }
            drawText(emoji, centerX, centerY + 18f, emojiPaint)

            val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SEPIA
                typeface = monoBold
                textSize = 23f
                textAlign = Paint.Align.CENTER
            }
            val bottomLine = if (denom.isNotEmpty()) "$codeLabel  $denom" else codeLabel
            drawText(bottomLine, centerX, top + h - 30f, codePaint)
        }
    }

    private fun drawPostmarkSeal(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        rotationDeg: Float,
        inkColor: Int,
        topText: String,
        centerText: String,
        bottomText: String,
        sansBold: Typeface,
        monoBold: Typeface
    ) {
        val alphaInk = Color.argb(185, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
        canvas.withRotation(rotationDeg, cx, cy) {
            drawCircle(
                cx, cy, radius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = alphaInk
                    style = Paint.Style.STROKE
                    strokeWidth = 3.6f
                }
            )
            drawCircle(
                cx, cy, radius - 10f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = alphaInk
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                    pathEffect = DashPathEffect(floatArrayOf(9f, 6f), 0f)
                }
            )
            val band = radius * 0.30f
            val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = alphaInk
                strokeWidth = 2f
            }
            drawLine(cx - radius * 0.80f, cy - band, cx + radius * 0.80f, cy - band, bandPaint)
            drawLine(cx - radius * 0.80f, cy + band, cx + radius * 0.80f, cy + band, bandPaint)

            val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = alphaInk
                typeface = sansBold
                textSize = 18f
                textAlign = Paint.Align.CENTER
            }
            drawText(topText, cx, cy - band - 10f, topPaint)

            val midPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = alphaInk
                typeface = sansBold
                textSize = 21f
                textAlign = Paint.Align.CENTER
            }
            drawText(centerText, cx, cy + 8f, midPaint)

            val botPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = alphaInk
                typeface = monoBold
                textSize = 17f
                textAlign = Paint.Align.CENTER
            }
            drawText(bottomText, cx, cy + band + 22f, botPaint)

            // 4 wavy cancellation bars sweeping right of the seal
            val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(135, Color.red(inkColor), Color.green(inkColor), Color.blue(inkColor))
                style = Paint.Style.STROKE
                strokeWidth = 2.6f
                strokeCap = Paint.Cap.ROUND
            }
            val wavePath = Path()
            val waveStart = cx + radius + 12f
            val waveW = 148f
            for (row in 0..3) {
                val yBase = cy - 42f + row * 28f
                wavePath.reset()
                wavePath.moveTo(waveStart, yBase)
                val segW = waveW / 4f
                for (seg in 0..3) {
                    val sx = waveStart + seg * segW
                    val amp = if (seg % 2 == 0) -8f else 8f
                    wavePath.quadTo(sx + segW * 0.5f, yBase + amp, sx + segW, yBase)
                }
                drawPath(wavePath, wavePaint)
            }
        }
    }

    fun writePostcardPng(context: Context, data: PostcardShareData): File {
        val dir = File(context.cacheDir, "shared_postcards").apply { mkdirs() }
        val safeId = data.trackingId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "postcard" }
        val outFile = File(dir, "dak_bondhu_$safeId.png")
        val bitmap = renderBitmap(context, data)
        try {
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
                fos.flush()
            }
        } finally {
            bitmap.recycle()
        }
        return outFile
    }

    fun sharePostcard(context: Context, data: PostcardShareData): Boolean {
        return runCatching {
            val file = writePostcardPng(context, data)
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val caption = buildString {
                append(data.displayName)
                append(" (${data.trackingId})")
                if (data.statusHeadline.isNotBlank()) {
                    append("\n${data.statusHeadline}")
                }
                if (data.locationLine.isNotBlank()) {
                    append(" • ${data.locationLine}")
                }
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                clipData = ClipData.newUri(context.contentResolver, "Dak Bondhu Postcard", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, context.getString(R.string.share_postcard_title))
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
