package com.example.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.db.ParcelEventEntity
import com.example.data.db.TrackedParcelEntity
import com.example.data.parser.TrackingStage
import com.example.util.CountryCatalog
import com.example.util.TimeFormatter
import com.example.util.TrackingStageLabels
import java.util.Locale

class ParcelNotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_WATCH_SERVICE = "dak_bondhu_watch_service"
        const val CHANNEL_PARCEL_UPDATES = "dak_bondhu_parcel_updates"
        const val FOREGROUND_NOTIFICATION_ID = 1001
        const val EXTRA_TRACKING_ID = "extra_tracking_id"
    }

    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannelsCreated() {
        val watchChannel = NotificationChannel(
            CHANNEL_WATCH_SERVICE,
            context.getString(R.string.notif_channel_watch_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_watch_desc)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }

        val updatesChannel = NotificationChannel(
            CHANNEL_PARCEL_UPDATES,
            context.getString(R.string.notif_channel_updates_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_updates_desc)
            setShowBadge(true)
            enableVibration(true)
        }

        notificationManager.createNotificationChannel(watchChannel)
        notificationManager.createNotificationChannel(updatesChannel)
    }

    /**
     * Renders a circular badge bitmap combining the golden sunburst background and the
     * full-color 3D Dakbhai mascot bird for rich notification displays.
     */
    private fun getMascotLargeIcon(ctx: Context): Bitmap? {
        return try {
            val density = ctx.resources.displayMetrics.density
            val sizePx = (64 * density).toInt().coerceAtLeast(96)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val clipPath = Path().apply {
                addCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)

            val bg = ContextCompat.getDrawable(ctx, R.drawable.ic_launcher_background)
            bg?.setBounds(0, 0, sizePx, sizePx)
            bg?.draw(canvas)

            val fg = ContextCompat.getDrawable(ctx, R.drawable.ic_launcher_foreground)
            fg?.setBounds(0, 0, sizePx, sizePx)
            fg?.draw(canvas)

            bitmap
        } catch (_: Throwable) {
            null
        }
    }

    fun buildWatchNotification(activeCount: Int, appLanguage: String = "system"): Notification {
        ensureChannelsCreated()
        val isBangla = resolveIsBangla(appLanguage)
        val localizedContext = localizedContext(isBangla)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = localizedContext.getString(R.string.notif_watching_title)
        val text = if (isBangla) {
            val countStr = TimeFormatter.toBanglaDigits(activeCount)
            localizedContext.getString(R.string.notif_watching_many_bangla, countStr)
        } else {
            localizedContext.resources.getQuantityString(
                R.plurals.notif_watching_count,
                activeCount,
                activeCount
            )
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_WATCH_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_dakbhai)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)

        getMascotLargeIcon(context)?.let { builder.setLargeIcon(it) }

        return builder.build()
    }

    fun notifyParcelUpdate(
        parcel: TrackedParcelEntity,
        latestEvents: List<ParcelEventEntity>,
        isDeliveredNow: Boolean,
        appLanguage: String = "system"
    ) {
        if (!hasNotificationPermission()) return
        ensureChannelsCreated()

        val newest = latestEvents.firstOrNull() ?: return
        val isBangla = resolveIsBangla(appLanguage)
        val localizedContext = localizedContext(isBangla)
        val displayLabel = parcel.nickname.ifBlank { parcel.trackingId }

        val friendlyTitle = TrackingStageLabels.getTitle(localizedContext, newest.stage, newest.statusText)
        val title = if (isDeliveredNow) {
            "🎉 $friendlyTitle: $displayLabel"
        } else {
            "$friendlyTitle: $displayLabel"
        }

        // Clean collapsed summary: location and scan time
        val formattedLocation = TimeFormatter.toTitleCaseLocation(newest.locationText)
        val shortDate = TimeFormatter.formatNotificationDate(newest.eventEpochMs, newest.timestampText)
        val collapsedBody = listOf(formattedLocation, shortDate)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
            .ifBlank { displayLabel }

        // Rich, structured expanded breakdown: exact status, official terminology,
        // scan location, full date/time in Asia/Dhaka, route with flags, tracking ID, and history
        val rawStatus = newest.statusText.trim()
        val showRawStatus = rawStatus.isNotBlank() && !rawStatus.equals(friendlyTitle, ignoreCase = true)
        val formattedFullDate = TimeFormatter.formatEventDisplayDate(newest.eventEpochMs, newest.timestampText, isBangla = isBangla)

        val originFlag = CountryCatalog.isoToFlagEmoji(parcel.sendingCountryCode)
        val originName = CountryCatalog.getName(parcel.sendingCountryCode, isBangla = isBangla)
        val routeText = if (parcel.isDomestic) {
            if (isBangla) "বাংলাদেশ ডাক (অভ্যন্তরীণ) 🇧🇩" else "Bangladesh Post (Domestic) 🇧🇩"
        } else {
            if (isBangla) "$originName $originFlag → বাংলাদেশ 🇧🇩" else "$originName $originFlag → Bangladesh 🇧🇩"
        }

        val bigText = buildString {
            if (isBangla) {
                append("📦 বর্তমান অবস্থা: $friendlyTitle")
                if (showRawStatus) {
                    append(" (অফিসিয়াল: $rawStatus)")
                }
                if (formattedLocation.isNotBlank()) {
                    append("\n📍 অবস্থান: $formattedLocation")
                }
                if (formattedFullDate.isNotBlank()) {
                    append("\n🕒 সময়: $formattedFullDate")
                }
                append("\n✈️ রুট: $routeText")
                append("\n🏷️ ট্র্যাকিং আইডি: ${parcel.trackingId}")
            } else {
                append("📦 Current Status: $friendlyTitle")
                if (showRawStatus) {
                    append(" (Official: $rawStatus)")
                }
                if (formattedLocation.isNotBlank()) {
                    append("\n📍 Location: $formattedLocation")
                }
                if (formattedFullDate.isNotBlank()) {
                    append("\n🕒 Date & Time: $formattedFullDate")
                }
                append("\n✈️ Route: $routeText")
                append("\n🏷️ Tracking ID: ${parcel.trackingId}")
            }

            val previousScans = latestEvents.drop(1).take(3)
            if (previousScans.isNotEmpty()) {
                val historyHeader = if (isBangla) "\n\n📜 পূর্ববর্তী স্ক্যান:" else "\n\n📜 Previous scans:"
                append(historyHeader)
                previousScans.forEach { prev ->
                    val prevStage = TrackingStageLabels.getTitle(localizedContext, prev.stage, prev.statusText)
                    val prevLoc = TimeFormatter.toTitleCaseLocation(prev.locationText)
                    val prevDt = TimeFormatter.formatEventDisplayDate(prev.eventEpochMs, prev.timestampText, isBangla = isBangla)
                    val prevMeta = listOf(prevLoc, prevDt).filter { it.isNotBlank() }.joinToString(", ")
                    append("\n• $prevStage")
                    if (prevMeta.isNotBlank()) {
                        append(" — $prevMeta")
                    }
                }
            }
        }

        val rawNotifId = parcel.trackingId.hashCode()
        val notifId = if (rawNotifId == FOREGROUND_NOTIFICATION_ID) rawNotifId + 1 else rawNotifId

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_TRACKING_ID, parcel.trackingId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationBuilder = NotificationCompat.Builder(context, CHANNEL_PARCEL_UPDATES)
            .setSmallIcon(R.drawable.ic_stat_dakbhai)
            .setContentTitle(title)
            .setContentText(collapsedBody)
            .setSubText(parcel.trackingId)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(bigText)
            )
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(pendingIntent)

        getMascotLargeIcon(context)?.let { notificationBuilder.setLargeIcon(it) }

        try {
            NotificationManagerCompat.from(context).notify(notifId, notificationBuilder.build())
        } catch (_: SecurityException) {
            // Permission revoked between check and notify.
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun resolveIsBangla(appLanguage: String): Boolean {
        return when (appLanguage) {
            "bn" -> true
            "en" -> false
            else -> Locale.getDefault().language.equals("bn", ignoreCase = true)
        }
    }

    private fun localizedContext(isBangla: Boolean): Context {
        val locale = if (isBangla) Locale.forLanguageTag("bn") else Locale.ENGLISH
        val cfg = Configuration(context.resources.configuration).apply { setLocale(locale) }
        return context.createConfigurationContext(cfg)
    }
}
