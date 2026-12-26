package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.db.MailType
import com.example.data.db.ParcelWithEvents
import com.example.data.prefs.AppSettings
import com.example.data.prefs.SettingsDataStore
import com.example.data.repository.AddParcelResult
import com.example.data.repository.RefreshSummary
import com.example.data.repository.TrackingRepository
import com.example.data.update.AppReleaseInfo
import com.example.data.update.DownloadStatus
import com.example.data.update.UpdateCheckResult
import com.example.data.update.UpdateManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class MainViewModel(
    private val repository: TrackingRepository,
    private val settingsDataStore: SettingsDataStore,
    private val updateManager: UpdateManager
) : ViewModel() {

    val parcels: StateFlow<List<ParcelWithEvents>> = repository.parcelsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val settings: StateFlow<AppSettings> = repository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppSettings()
        )

    val isRefreshing: StateFlow<Boolean> = repository.isRefreshing
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false
        )

    private val _lastRefreshSummary = MutableStateFlow<RefreshSummary?>(null)
    val lastRefreshSummary: StateFlow<RefreshSummary?> = _lastRefreshSummary.asStateFlow()

    private val _activeMailTab = MutableStateFlow(MailType.INTERNATIONAL)
    val activeMailTab: StateFlow<MailType> = _activeMailTab.asStateFlow()

    private val _uiEvents = MutableSharedFlow<UiEvent>()
    val uiEvents = _uiEvents.asSharedFlow()

    // In-App GitHub Releases Update States
    private val _updateCheckResult = MutableStateFlow<UpdateCheckResult>(UpdateCheckResult.Idle)
    val updateCheckResult: StateFlow<UpdateCheckResult> = _updateCheckResult.asStateFlow()

    private val _downloadStatus = MutableStateFlow<DownloadStatus>(DownloadStatus.Idle)
    val downloadStatus: StateFlow<DownloadStatus> = _downloadStatus.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    fun setActiveMailTab(tab: MailType) {
        _activeMailTab.value = tab
    }

    fun observeParcel(trackingId: String) = repository.observeParcel(trackingId)

    fun onAppForegrounded() {
        viewModelScope.launch {
            repository.syncWatcherOnAppActive()
            _lastRefreshSummary.value = repository.refreshAll(allowStartService = true)
            // Silently check for GitHub releases updates in the background
            checkForUpdates(isUserInitiated = false)
        }
    }

    fun pullToRefresh() {
        viewModelScope.launch {
            _lastRefreshSummary.value = repository.refreshAll(allowStartService = true)
        }
    }

    fun refreshSingle(trackingId: String) {
        viewModelScope.launch {
            _lastRefreshSummary.value = repository.refreshSingle(trackingId)
        }
    }

    fun addParcel(rawId: String, nickname: String, mailType: MailType = MailType.INTERNATIONAL, onAdded: (String, Boolean) -> Unit) {
        viewModelScope.launch {
            when (val res = repository.addParcel(rawId, nickname, mailType)) {
                is AddParcelResult.Added -> onAdded(res.trackingId, true)
                is AddParcelResult.AlreadyExists -> _uiEvents.emit(UiEvent.ParcelAlreadyExists(res.trackingId))
                is AddParcelResult.InvalidId -> _uiEvents.emit(UiEvent.InvalidTrackingId)
            }
        }
    }

    fun setDomesticDelivered(trackingId: String, delivered: Boolean) {
        viewModelScope.launch {
            repository.setDomesticDelivered(trackingId, delivered)
        }
    }

    fun deleteParcel(trackingId: String, emitUndo: Boolean = false) {
        viewModelScope.launch {
            val removedItem = repository.deleteParcel(trackingId)
            if (emitUndo && removedItem != null) {
                _uiEvents.emit(UiEvent.ParcelDeleted(removedItem))
            }
        }
    }

    fun restoreParcel(item: ParcelWithEvents) {
        viewModelScope.launch {
            repository.restoreParcel(item)
        }
    }

    fun updateRefreshInterval(hours: Int) {
        viewModelScope.launch {
            repository.updateRefreshInterval(hours)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setNotificationsEnabled(enabled)
        }
    }

    fun setAppLanguage(languageCode: String) {
        viewModelScope.launch {
            settingsDataStore.setAppLanguage(languageCode)
        }
    }

    fun markOnboardingCompleted() {
        viewModelScope.launch {
            settingsDataStore.markOnboardingCompleted()
        }
    }

    fun markBatteryPromptShown() {
        viewModelScope.launch {
            settingsDataStore.markBatteryPromptShown()
        }
    }

    fun markNotificationPermissionRequested() {
        viewModelScope.launch {
            settingsDataStore.markNotificationPermissionRequested()
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllHistory()
            _lastRefreshSummary.value = null
        }
    }

    // In-App Updates Handlers
    fun checkForUpdates(isUserInitiated: Boolean = false) {
        viewModelScope.launch {
            _updateCheckResult.value = UpdateCheckResult.Checking
            val result = updateManager.checkForUpdates()
            _updateCheckResult.value = result
            if (isUserInitiated && result is UpdateCheckResult.UpdateAvailable) {
                _showUpdateDialog.value = true
            }
        }
    }

    fun openUpdateDialog() {
        _showUpdateDialog.value = true
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
        if (_downloadStatus.value is DownloadStatus.Error) {
            _downloadStatus.value = DownloadStatus.Idle
        }
    }

    fun downloadAndInstallUpdate(release: AppReleaseInfo) {
        viewModelScope.launch {
            _downloadStatus.value = DownloadStatus.Downloading(0L, release.apkSizeBytes, 0)
            val result = updateManager.downloadApk(
                downloadUrl = release.apkDownloadUrl,
                targetFileName = release.apkFileName
            ) { downloaded, total, percent ->
                _downloadStatus.value = DownloadStatus.Downloading(downloaded, total, percent)
            }
            result.onSuccess { apkFile ->
                _downloadStatus.value = DownloadStatus.ReadyToInstall(apkFile)
                updateManager.launchInstaller(apkFile)
            }.onFailure { error ->
                _downloadStatus.value = DownloadStatus.Error(error.localizedMessage ?: "Download failed")
            }
        }
    }

    fun installDownloadedApk(file: File) {
        updateManager.launchInstaller(file)
    }

    sealed class UiEvent {
        data class ParcelAlreadyExists(val trackingId: String) : UiEvent()
        data class ParcelDeleted(val deleted: ParcelWithEvents) : UiEvent()
        data object InvalidTrackingId : UiEvent()
    }

    class Factory(
        private val repository: TrackingRepository,
        private val settingsDataStore: SettingsDataStore,
        private val updateManager: UpdateManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, settingsDataStore, updateManager) as T
        }
    }
}
