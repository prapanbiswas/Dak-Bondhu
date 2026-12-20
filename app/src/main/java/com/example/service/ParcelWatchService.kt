package com.example.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.example.DakBondhuApp
import com.example.notifications.ParcelNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ParcelWatchService : Service() {

    companion object {
        const val ACTION_START_OR_UPDATE = "com.example.action.START_OR_UPDATE_WATCH"
        const val ACTION_STOP = "com.example.action.STOP_WATCH"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var watchJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopGracefully(startId)
            return START_NOT_STICKY
        }

        val app = application as? DakBondhuApp ?: run {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val notificationHelper = app.container.notificationHelper
        val initialNotif = notificationHelper.buildWatchNotification(activeCount = 1)
        if (!startForegroundWithType(initialNotif, startId)) {
            return START_NOT_STICKY
        }

        if (watchJob == null || watchJob?.isActive != true) {
            watchJob = serviceScope.launch {
                runWatchLoop()
            }
        } else {
            serviceScope.launch {
                val count = runCatching { app.container.repository.getActiveInternationalParcelCount() }
                    .getOrDefault(0)
                if (count <= 0) {
                    stopGracefully(startId)
                } else {
                    val settings = runCatching { app.container.settingsDataStore.getSnapshot() }
                        .getOrNull()
                    startForegroundWithType(
                        notificationHelper.buildWatchNotification(count, settings?.appLanguage ?: "bn"),
                        startId
                    )
                }
            }
        }

        return START_STICKY
    }

    private suspend fun runWatchLoop() {
        val app = application as? DakBondhuApp ?: run {
            stopGracefully()
            return
        }
        val repository = app.container.repository
        val settingsDataStore = app.container.settingsDataStore
        val notificationHelper = app.container.notificationHelper

        while (serviceScope.isActive) {
            val activeCount = runCatching { repository.getActiveInternationalParcelCount() }
                .getOrDefault(0)
            if (activeCount <= 0) {
                stopGracefully()
                return
            }

            val settings = runCatching { settingsDataStore.getSnapshot() }.getOrNull()
                ?: run {
                    delay(15L * 60L * 1000L)
                    continue
                }
            if (!startForegroundWithType(notificationHelper.buildWatchNotification(activeCount, settings.appLanguage))) {
                return
            }

            val intervalMs = settings.refreshIntervalHours.coerceIn(1, 6) * 60L * 60L * 1000L
            val elapsedSinceLast = System.currentTimeMillis() - settings.lastGlobalRefreshEpochMs
            val waitMs = (intervalMs - elapsedSinceLast).coerceAtLeast(0L)

            if (waitMs > 0L) {
                delay(waitMs)
            }

            if (!serviceScope.isActive) return

            val countBeforeRefresh = runCatching { repository.getActiveInternationalParcelCount() }
                .getOrDefault(0)
            if (countBeforeRefresh <= 0) {
                stopGracefully()
                return
            }

            runCatching { repository.refreshAll(allowStartService = false) }

            val remaining = runCatching { repository.getActiveInternationalParcelCount() }
                .getOrDefault(0)
            if (remaining <= 0) {
                stopGracefully()
                return
            } else {
                val updatedSettings = runCatching { settingsDataStore.getSnapshot() }.getOrNull()
                if (!startForegroundWithType(
                        notificationHelper.buildWatchNotification(
                            remaining,
                            updatedSettings?.appLanguage ?: settings.appLanguage
                        )
                    )
                ) {
                    return
                }
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15 (API 35) enforces ~6h/24h limit on dataSync foreground services.
        // Hand off gracefully to WorkManager safety net and stop cleanly without crashing.
        val app = application as? DakBondhuApp
        app?.container?.watcherCoordinator?.scheduleSafetyNetRetry(delayMinutes = 15L)
        stopGracefully(startId)
    }

    private fun startForegroundWithType(
        notification: android.app.Notification,
        startId: Int? = null
    ): Boolean {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        return try {
            ServiceCompat.startForeground(
                this,
                ParcelNotificationHelper.FOREGROUND_NOTIFICATION_ID,
                notification,
                type
            )
            true
        } catch (_: Exception) {
            val app = application as? DakBondhuApp
            app?.container?.watcherCoordinator?.scheduleSafetyNetRetry(delayMinutes = 15L)
            stopGracefully(startId)
            false
        }
    }

    private fun stopGracefully(startId: Int? = null) {
        watchJob?.cancel()
        watchJob = null
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        if (startId != null) {
            stopSelf(startId)
        } else {
            stopSelf()
        }
    }

    override fun onDestroy() {
        watchJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
