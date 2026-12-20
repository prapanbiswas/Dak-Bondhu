package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.DakBondhuApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as? DakBondhuApp
        if (app == null) {
            pendingResult.finish()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val activeCount = app.container.repository.getActiveInternationalParcelCount()
                if (activeCount > 0) {
                    val settings = app.container.settingsDataStore.getSnapshot()
                    app.container.watcherCoordinator.syncWatcherState(
                        activeCount = activeCount,
                        intervalHours = settings.refreshIntervalHours,
                        allowStartService = true
                    )
                }
            } catch (_: Exception) {
                // Ensure boot receiver never crashes the process.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
