package com.example

import android.app.Application
import android.content.Context
import com.example.data.api.BdPostApiClient
import com.example.data.db.DakBondhuDatabase
import com.example.data.parser.BdPostHtmlParser
import com.example.data.prefs.SettingsDataStore
import com.example.data.repository.TrackingRepository
import com.example.data.update.UpdateManager
import com.example.notifications.ParcelNotificationHelper
import com.example.service.WatcherCoordinator

class AppContainer(context: Context) {
    val database: DakBondhuDatabase = DakBondhuDatabase.getInstance(context)
    val apiClient: BdPostApiClient = BdPostApiClient()
    val parser: BdPostHtmlParser = BdPostHtmlParser()
    val settingsDataStore: SettingsDataStore = SettingsDataStore(context)
    val notificationHelper: ParcelNotificationHelper = ParcelNotificationHelper(context)
    val watcherCoordinator: WatcherCoordinator = WatcherCoordinator(context)
    val updateManager: UpdateManager = UpdateManager(context)

    val repository: TrackingRepository = TrackingRepository(
        parcelDao = database.parcelDao(),
        apiClient = apiClient,
        parser = parser,
        settingsDataStore = settingsDataStore,
        notificationHelper = notificationHelper,
        watcherCoordinator = watcherCoordinator
    )
}

class DakBondhuApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.ensureChannelsCreated()
    }
}
