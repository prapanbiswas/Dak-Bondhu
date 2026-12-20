package com.example.data.repository

import com.example.data.api.ApiErrorType
import com.example.data.api.ApiFetchResult
import com.example.data.api.BdPostApiClient
import com.example.data.db.FetchState
import com.example.data.db.MailType
import com.example.data.db.ParcelDao
import com.example.data.db.ParcelEventEntity
import com.example.data.db.ParcelWithEvents
import com.example.data.db.TrackedParcelEntity
import com.example.data.parser.BdPostHtmlParser
import com.example.data.parser.ParseStatus
import com.example.data.parser.TrackingStage
import com.example.data.prefs.AppSettings
import com.example.data.prefs.SettingsDataStore
import com.example.notifications.ParcelNotificationHelper
import com.example.service.WatcherCoordinator
import com.example.util.AppConfig
import com.example.util.TrackingIdValidator
import com.example.util.ValidationResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RefreshSummary(
    val totalAttempted: Int = 0,
    val succeededCount: Int = 0,
    val failedCount: Int = 0,
    val parcelsWithNewEvents: Int = 0,
    val newlyDeliveredIds: List<String> = emptyList(),
    val lastErrorType: ApiErrorType? = null
)

sealed class AddParcelResult {
    data class Added(val trackingId: String) : AddParcelResult()
    data class AlreadyExists(val trackingId: String) : AddParcelResult()
    data class InvalidId(val validation: ValidationResult.Invalid) : AddParcelResult()
}

class TrackingRepository(
    private val parcelDao: ParcelDao,
    private val apiClient: BdPostApiClient,
    private val parser: BdPostHtmlParser,
    private val settingsDataStore: SettingsDataStore,
    private val notificationHelper: ParcelNotificationHelper,
    private val watcherCoordinator: WatcherCoordinator
) {
    private val refreshMutex = Mutex()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    val parcelsFlow: Flow<List<ParcelWithEvents>> = parcelDao.observeAllParcelsWithEvents()
    val settingsFlow: Flow<AppSettings> = settingsDataStore.settingsFlow

    fun observeParcel(trackingId: String): Flow<ParcelWithEvents?> {
        return parcelDao.observeParcelWithEvents(trackingId)
    }

    suspend fun getActiveParcelCount(): Int = parcelDao.getActiveParcelCount()

    suspend fun getActiveInternationalParcelCount(): Int = parcelDao.getActiveInternationalParcelCount()

    suspend fun addParcel(
        rawTrackingId: String,
        nickname: String,
        mailType: MailType = MailType.INTERNATIONAL
    ): AddParcelResult {
        val normalized = TrackingIdValidator.normalize(rawTrackingId)
        val validation = TrackingIdValidator.validate(normalized)
        if (validation is ValidationResult.Invalid) {
            return AddParcelResult.InvalidId(validation)
        }
        val valid = validation as ValidationResult.Valid

        if (parcelDao.getParcelById(valid.normalizedId) != null) {
            return AddParcelResult.AlreadyExists(valid.normalizedId)
        }

        val resolvedOrigin = if (mailType == MailType.DOMESTIC) "BD" else valid.sendingCountryCode
        val newParcel = TrackedParcelEntity(
            trackingId = valid.normalizedId,
            nickname = nickname.trim(),
            sendingCountryCode = resolvedOrigin,
            mailType = mailType.name,
            isDelivered = false,
            trackingStage = TrackingStage.LEFT_ORIGIN.name
        )

        parcelDao.upsertParcel(newParcel)
        val settings = settingsDataStore.getSnapshot()
        val activeCount = parcelDao.getActiveInternationalParcelCount()
        watcherCoordinator.syncWatcherState(activeCount, settings.refreshIntervalHours)

        return AddParcelResult.Added(valid.normalizedId)
    }

    suspend fun setDomesticDelivered(trackingId: String, delivered: Boolean) {
        val parcel = parcelDao.getParcelById(trackingId) ?: return
        val now = System.currentTimeMillis()
        parcelDao.updateParcel(
            parcel.copy(
                isDelivered = delivered,
                trackingStage = if (delivered) TrackingStage.DELIVERED.name else TrackingStage.IN_TRANSIT_BD.name,
                lastUpdatedEpochMs = now
            )
        )
    }

    suspend fun restoreParcel(parcelWithEvents: ParcelWithEvents) {
        parcelDao.upsertParcel(parcelWithEvents.parcel)
        if (parcelWithEvents.events.isNotEmpty()) {
            parcelDao.insertEventsIgnore(parcelWithEvents.events)
        }
        val settings = settingsDataStore.getSnapshot()
        val activeCount = parcelDao.getActiveInternationalParcelCount()
        watcherCoordinator.syncWatcherState(activeCount, settings.refreshIntervalHours)
    }

    suspend fun refreshSingle(trackingId: String): RefreshSummary {
        return refreshMutex.withLock {
            val parcel = parcelDao.getParcelById(trackingId) ?: return@withLock RefreshSummary()
            if (parcel.isDomestic) {
                return@withLock RefreshSummary()
            }
            _isRefreshing.value = true
            try {
                val settings = settingsDataStore.getSnapshot()
                val outcome = fetchAndPersistSingle(parcel, settings)
                settingsDataStore.setLastGlobalRefreshEpochMs(System.currentTimeMillis())

                val activeCount = parcelDao.getActiveInternationalParcelCount()
                watcherCoordinator.syncWatcherState(
                    activeCount = activeCount,
                    intervalHours = settings.refreshIntervalHours,
                    allowStartService = activeCount > 0
                )

                RefreshSummary(
                    totalAttempted = 1,
                    succeededCount = if (outcome.succeeded) 1 else 0,
                    failedCount = if (outcome.succeeded) 0 else 1,
                    parcelsWithNewEvents = if (outcome.hasNewEvents) 1 else 0,
                    newlyDeliveredIds = if (outcome.becameDelivered) listOf(parcel.trackingId) else emptyList(),
                    lastErrorType = outcome.errorType
                )
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    suspend fun refreshAll(allowStartService: Boolean = true): RefreshSummary {
        return refreshMutex.withLock {
            val activeParcels = parcelDao.getActiveInternationalParcels()
            val settings = settingsDataStore.getSnapshot()

            if (activeParcels.isEmpty()) {
                watcherCoordinator.stopWatching()
                return@withLock RefreshSummary()
            }

            _isRefreshing.value = true
            var succeeded = 0
            var failed = 0
            var withNewEvents = 0
            val newlyDelivered = mutableListOf<String>()
            var lastErrorType: ApiErrorType? = null

            try {
                activeParcels.forEachIndexed { index, parcel ->
                    if (index > 0) {
                        delay(AppConfig.MULTI_PARCEL_DELAY_MS)
                    }
                    val outcome = fetchAndPersistSingle(parcel, settings)
                    if (outcome.succeeded) {
                        succeeded++
                        if (outcome.hasNewEvents) withNewEvents++
                        if (outcome.becameDelivered) newlyDelivered.add(parcel.trackingId)
                    } else {
                        failed++
                        lastErrorType = outcome.errorType
                    }
                }

                settingsDataStore.setLastGlobalRefreshEpochMs(System.currentTimeMillis())

                val remainingActive = parcelDao.getActiveInternationalParcelCount()
                watcherCoordinator.syncWatcherState(
                    activeCount = remainingActive,
                    intervalHours = settings.refreshIntervalHours,
                    allowStartService = allowStartService && remainingActive > 0
                )

                RefreshSummary(
                    totalAttempted = activeParcels.size,
                    succeededCount = succeeded,
                    failedCount = failed,
                    parcelsWithNewEvents = withNewEvents,
                    newlyDeliveredIds = newlyDelivered,
                    lastErrorType = lastErrorType
                )
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private data class SingleFetchOutcome(
        val succeeded: Boolean,
        val hasNewEvents: Boolean = false,
        val becameDelivered: Boolean = false,
        val errorType: ApiErrorType? = null
    )

    private suspend fun fetchAndPersistSingle(
        parcel: TrackedParcelEntity,
        settings: AppSettings
    ): SingleFetchOutcome {
        return when (val fetchResult = apiClient.fetchTrackingHtml(parcel.trackingId)) {
            is ApiFetchResult.Failure -> {
                parcelDao.updateParcel(parcel.copy(lastError = fetchResult.type.name))
                SingleFetchOutcome(
                    succeeded = false,
                    errorType = fetchResult.type
                )
            }

            is ApiFetchResult.Success -> {
                val now = System.currentTimeMillis()
                settingsDataStore.saveLastDebugResponse(parcel.trackingId, fetchResult.html)

                val parsed = parser.parse(fetchResult.html, parcel.trackingId)
                val existingHashes = parcelDao.getEventHashesForParcel(parcel.trackingId).toHashSet()

                val entityEvents = parsed.events.mapIndexed { index, ev ->
                    ParcelEventEntity(
                        trackingId = parcel.trackingId,
                        eventHash = ev.eventKey,
                        timestampText = ev.timestamp,
                        eventEpochMs = ev.eventEpochMs,
                        statusText = ev.status,
                        locationText = ev.location,
                        trackingStage = ev.trackingStage.name,
                        sortOrder = index,
                        discoveredAtEpochMs = now
                    )
                }

                val newEvents = entityEvents.filter { it.eventHash !in existingHashes }
                entityEvents.filter { it.eventHash in existingHashes }.forEach { existingEv ->
                    parcelDao.updateEventSortOrder(parcel.trackingId, existingEv.eventHash, existingEv.sortOrder)
                }
                if (newEvents.isNotEmpty()) {
                    parcelDao.insertEventsIgnore(newEvents)
                }

                val storedEvents = parcelDao.getEventsForParcel(parcel.trackingId)
                val latestStored = storedEvents.firstOrNull()
                val resolvedOrigin = parsed.originCountryCode ?: parcel.sendingCountryCode
                val becameDelivered = !parcel.isDelivered && parsed.isDelivered
                val isNowDelivered = parcel.isDelivered || parsed.isDelivered

                val latestKey = latestStored?.eventHash
                val shouldNotify = settings.notificationsEnabled &&
                    parcel.hasFetchedOnce &&
                    newEvents.isNotEmpty() &&
                    newEvents.first().eventHash != parcel.lastNotifiedEventKey

                val nextFetchState = when (parsed.status) {
                    ParseStatus.SUCCESS -> FetchState.SUCCESS
                    ParseStatus.NO_DATA -> FetchState.NO_DATA
                    ParseStatus.PARSE_FAILED -> FetchState.PARSE_FAILED
                }

                val updatedParcel = parcel.copy(
                    sendingCountryCode = resolvedOrigin,
                    isDelivered = isNowDelivered,
                    trackingStage = when {
                        isNowDelivered -> TrackingStage.DELIVERED.name
                        latestStored != null -> latestStored.stage.name
                        else -> TrackingStage.LEFT_ORIGIN.name
                    },
                    latestStatus = latestStored?.statusText ?: "",
                    latestLocation = latestStored?.locationText ?: "",
                    latestEventTime = latestStored?.timestampText ?: "",
                    hasFetchedOnce = true,
                    lastUpdatedEpochMs = now,
                    lastFetchedAt = now,
                    lastNotifiedEventKey = latestKey ?: parcel.lastNotifiedEventKey,
                    fetchState = nextFetchState.name,
                    lastError = null,
                    rawHtml = fetchResult.html.take(AppConfig.RAW_HTML_MAX_CHARS)
                )
                parcelDao.updateParcel(updatedParcel)

                if (shouldNotify) {
                    notificationHelper.notifyParcelUpdate(
                        parcel = updatedParcel,
                        latestEvents = newEvents,
                        isDeliveredNow = becameDelivered,
                        appLanguage = settings.appLanguage
                    )
                }

                SingleFetchOutcome(
                    succeeded = true,
                    hasNewEvents = newEvents.isNotEmpty(),
                    becameDelivered = becameDelivered
                )
            }
        }
    }

    suspend fun updateNickname(trackingId: String, nickname: String) {
        val parcel = parcelDao.getParcelById(trackingId) ?: return
        parcelDao.updateParcel(parcel.copy(nickname = nickname.trim()))
    }

    suspend fun deleteParcel(trackingId: String): ParcelWithEvents? {
        val existing = parcelDao.getParcelById(trackingId)?.let { parcel ->
            val events = parcelDao.getEventsForParcel(trackingId)
            ParcelWithEvents(parcel = parcel, events = events)
        }
        parcelDao.deleteParcelById(trackingId)
        val activeCount = parcelDao.getActiveInternationalParcelCount()
        val settings = settingsDataStore.getSnapshot()
        watcherCoordinator.syncWatcherState(activeCount, settings.refreshIntervalHours)
        return existing
    }

    suspend fun clearAllHistory() {
        parcelDao.deleteAllParcels()
        settingsDataStore.clearDebugResponse()
        watcherCoordinator.stopWatching()
    }

    suspend fun updateRefreshInterval(hours: Int) {
        settingsDataStore.setRefreshIntervalHours(hours)
        val activeCount = parcelDao.getActiveInternationalParcelCount()
        watcherCoordinator.syncWatcherState(activeCount, hours)
    }

    suspend fun syncWatcherOnAppActive() {
        val activeCount = parcelDao.getActiveInternationalParcelCount()
        val settings = settingsDataStore.getSnapshot()
        watcherCoordinator.syncWatcherState(activeCount, settings.refreshIntervalHours)
    }
}
