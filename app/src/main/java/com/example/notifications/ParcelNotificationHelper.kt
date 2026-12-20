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
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.db.ParcelEventEntity
import com.example.data.db.TrackedParcelEntity
import com.example.data.parser.TrackingStage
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

        return NotificationCompat.Builder(context, CHANNEL_WATCH_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_dakbhai)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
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

        val formattedLocation = TimeFormatter.toTitleCaseLocation(newest.locationText)
        val formattedDate = TimeFormatter.formatEventDisplayDate(newest.eventEpochMs, newest.timestampText)
        val shortBody = listOf(formattedLocation, formattedDate)
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .ifBlank { displayLabel }

        val expandedLines = latestEvents.take(3).map { event ->
            val stageLabel = TrackingStageLabels.getTitle(localizedContext, event.stage, event.statusText)
            val loc = TimeFormatter.toTitleCaseLocation(event.locationText)
            val dt = TimeFormatter.formatEventDisplayDate(event.eventEpochMs, event.timestampText)
            val meta = listOf(loc, dt).filter { it.isNotBlank() }.joinToString(", ")
            val originalLine = event.statusText.trim()
                .takeIf { it.isNotBlank() && !it.equals(stageLabel, ignoreCase = true) }
                ?.let { "\n  $it" }
                .orEmpty()
            if (meta.isNotBlank()) {
                "• $stageLabel\n  $meta$originalLine"
            } else {
                "• $stageLabel$originalLine"
            }
        }

        val bigText = buildString {
            append(displayLabel)
            if (parcel.nickname.isNotBlank()) {
                append(" (${parcel.trackingId})")
            }
            append("\n\n")
            append(expandedLines.joinToString("\n\n"))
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

        val notification = NotificationCompat.Builder(context, CHANNEL_PARCEL_UPDATES)
            .setSmallIcon(R.drawable.ic_stat_dakbhai)
            .setContentTitle(title)
            .setContentText(shortBody)
            .setSubText(displayLabel)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(bigText)
            )
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notifId, notification)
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
