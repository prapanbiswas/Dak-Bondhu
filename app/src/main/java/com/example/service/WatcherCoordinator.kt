package com.example.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class WatcherCoordinator(private val context: Context) {

    companion object {
        const val PERIODIC_WORK_NAME = "dak_bondhu_periodic_watch"
        const val SAFETY_NET_WORK_NAME = "dak_bondhu_safety_net_retry"
    }

    fun syncWatcherState(activeCount: Int, intervalHours: Int, allowStartService: Boolean = true) {
        if (activeCount <= 0) {
            stopWatching()
            return
        }

        schedulePeriodicWork(intervalHours)
        if (allowStartService) {
            tryStartForegroundService()
        }
    }

    fun schedulePeriodicWork(intervalHours: Int) {
        val clampedHours = intervalHours.coerceIn(1, 6).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<ParcelWatchWorker>(
            clampedHours,
            TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .build()

        getWorkManagerOrNull()?.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun scheduleSafetyNetRetry(delayMinutes: Long = 15L) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<ParcelWatchWorker>()
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        getWorkManagerOrNull()?.enqueueUniqueWork(
            SAFETY_NET_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun tryStartForegroundService(): Boolean {
        val intent = Intent(context, ParcelWatchService::class.java).apply {
            action = ParcelWatchService.ACTION_START_OR_UPDATE
        }
        return try {
            ContextCompat.startForegroundService(context, intent)
            true
        } catch (_: Exception) {
            // Android 12+/15 may block starting dataSync FGS from certain background states;
            // WorkManager safety net remains scheduled.
            false
        }
    }

    fun stopWatching() {
        try {
            context.stopService(Intent(context, ParcelWatchService::class.java))
        } catch (_: Exception) {
        }
        getWorkManagerOrNull()?.let { wm ->
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
            wm.cancelUniqueWork(SAFETY_NET_WORK_NAME)
        }
    }

    private fun getWorkManagerOrNull(): WorkManager? = runCatching {
        WorkManager.getInstance(context)
    }.getOrNull()
}
