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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: TrackingRepository,
    private val settingsDataStore: SettingsDataStore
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

    fun setActiveMailTab(tab: MailType) {
        _activeMailTab.value = tab
    }

    fun observeParcel(trackingId: String) = repository.observeParcel(trackingId)

    fun onAppForegrounded() {
        viewModelScope.launch {
            repository.syncWatcherOnAppActive()
            _lastRefreshSummary.value = repository.refreshAll(allowStartService = true)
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

    fun addParcel(
        rawTrackingId: String,
        nickname: String,
        mailType: MailType = MailType.INTERNATIONAL,
        onSuccess: (String, MailType) -> Unit
    ) {
        viewModelScope.launch {
            when (val result = repository.addParcel(rawTrackingId, nickname, mailType)) {
                is AddParcelResult.Added -> {
                    _activeMailTab.value = mailType
                    onSuccess(result.trackingId, mailType)
                    if (mailType == MailType.INTERNATIONAL) {
                        _lastRefreshSummary.value = repository.refreshSingle(result.trackingId)
                    }
                }
                is AddParcelResult.AlreadyExists -> {
                    _uiEvents.emit(UiEvent.ParcelAlreadyExists(result.trackingId))
                }
                is AddParcelResult.InvalidId -> {
                    _uiEvents.emit(UiEvent.InvalidTrackingId)
                }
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
            val snapshot = repository.deleteParcel(trackingId)
            if (emitUndo && snapshot != null) {
                _uiEvents.emit(UiEvent.ParcelDeleted(snapshot))
            }
        }
    }

    fun restoreParcel(snapshot: ParcelWithEvents) {
        viewModelScope.launch {
            repository.restoreParcel(snapshot)
        }
    }

    fun updateNickname(trackingId: String, nickname: String) {
        viewModelScope.launch {
            repository.updateNickname(trackingId, nickname)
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

    fun setAppLanguage(langCode: String) {
        viewModelScope.launch {
            settingsDataStore.setAppLanguage(langCode)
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

    sealed class UiEvent {
        data class ParcelAlreadyExists(val trackingId: String) : UiEvent()
        data class ParcelDeleted(val deleted: ParcelWithEvents) : UiEvent()
        data object InvalidTrackingId : UiEvent()
    }

    class Factory(
        private val repository: TrackingRepository,
        private val settingsDataStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, settingsDataStore) as T
        }
    }
}
