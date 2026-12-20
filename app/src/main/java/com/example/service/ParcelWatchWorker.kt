package com.example.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.DakBondhuApp

class ParcelWatchWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DakBondhuApp ?: return Result.success()
        val repository = app.container.repository

        val activeCount = repository.getActiveInternationalParcelCount()
        if (activeCount <= 0) {
            app.container.watcherCoordinator.stopWatching()
            return Result.success()
        }

        val summary = repository.refreshAll(allowStartService = true)
        return if (summary.failedCount > 0 && summary.succeededCount == 0) {
            Result.retry()
        } else {
            Result.success()
        }
    }
}
