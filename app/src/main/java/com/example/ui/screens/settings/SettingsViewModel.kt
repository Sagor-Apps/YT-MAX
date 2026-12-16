package com.example.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cache.YtMaxCacheManager
import com.example.data.local.prefs.SettingsDataStore
import com.example.data.repository.LibraryRepository
import com.example.domain.model.AppSettings
import com.example.domain.model.CachedVideoSummary
import com.example.domain.model.SponsorAction
import com.example.domain.model.SponsorCategory
import com.example.ui.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val cacheManager: YtMaxCacheManager,
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsDataStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val cachedVideos: StateFlow<List<CachedVideoSummary>> = cacheManager.observeCachedVideos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lowStorageWarning: StateFlow<Boolean> = cacheManager.lowStorageWarning

    private val _totalCacheBytes = MutableStateFlow(0L)
    val totalCacheBytes: StateFlow<Long> = _totalCacheBytes.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        refreshCacheStats()
    }

    fun refreshCacheStats() {
        viewModelScope.launch {
            _totalCacheBytes.value = runCatching { cacheManager.totalCacheBytes() }.getOrDefault(0L)
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setDynamicColor(enabled) }
    fun setContentCountry(country: String) = viewModelScope.launch { settingsDataStore.setContentCountry(country) }
    fun setContentLanguage(lang: String) = viewModelScope.launch { settingsDataStore.setContentLanguage(lang) }
    fun setWifiQuality(height: Int) = viewModelScope.launch { settingsDataStore.setWifiQuality(height) }
    fun setMobileQuality(height: Int) = viewModelScope.launch { settingsDataStore.setMobileQuality(height) }
    fun setDefaultSpeed(speed: Float) = viewModelScope.launch { settingsDataStore.setDefaultPlaybackSpeed(speed) }
    fun setAutoplayNext(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setAutoplayNext(enabled) }
    fun setBackgroundPlay(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setBackgroundPlayEnabled(enabled) }
    fun setPipEnabled(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setPipEnabled(enabled) }
    fun setCacheMaxSize(bytes: Long) = viewModelScope.launch {
        settingsDataStore.setCacheMaxSizeBytes(bytes)
        cacheManager.updateMaxSize(bytes)
        refreshCacheStats()
    }
    fun setCacheFullVideo(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setCacheFullVideo(enabled) }
    fun setCacheFullWifiOnly(wifiOnly: Boolean) = viewModelScope.launch { settingsDataStore.setCacheFullWifiOnly(wifiOnly) }
    fun setDownloadWifiOnly(wifiOnly: Boolean) = viewModelScope.launch { settingsDataStore.setDownloadWifiOnly(wifiOnly) }
    fun setMaxConcurrentDownloads(limit: Int) = viewModelScope.launch { settingsDataStore.setMaxConcurrentDownloads(limit) }
    fun setDownloadFolderUri(uri: String?) = viewModelScope.launch { settingsDataStore.setDownloadFolderUri(uri) }
    fun setRydEnabled(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setRydEnabled(enabled) }
    fun setDeArrowEnabled(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setDeArrowEnabled(enabled) }
    fun setPauseWatchHistory(paused: Boolean) = viewModelScope.launch { settingsDataStore.setPauseWatchHistory(paused) }
    fun setAutoCleanUnavailable(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setAutoCleanUnavailable(enabled) }
    fun setSponsorBlockEnabled(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setSponsorBlockEnabled(enabled) }
    fun setSponsorCategoryAction(cat: SponsorCategory, action: SponsorAction) = viewModelScope.launch {
        settingsDataStore.setSponsorCategoryAction(cat, action)
    }

    fun promoteCachedToDownload(videoId: String) {
        viewModelScope.launch {
            val ok = cacheManager.promoteCachedToDownload(videoId)
            _events.emit(if (ok) "Saved permanently to Downloads" else "Could not promote cached video")
        }
    }

    fun removeCachedVideo(videoId: String) {
        viewModelScope.launch {
            cacheManager.removeCachedVideo(videoId)
            refreshCacheStats()
        }
    }

    fun clearAllCache() {
        viewModelScope.launch {
            cacheManager.clearAllCache()
            refreshCacheStats()
            _events.emit("Playback cache cleared")
        }
    }

    suspend fun exportBackupJson(): String = libraryRepository.exportFullBackupJson()

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            val result = libraryRepository.importBackupJson(rawJson)
            result.onSuccess { count ->
                _events.emit("Restored $count items successfully")
            }.onFailure { err ->
                _events.emit("Import failed: ${err.localizedMessage ?: "Invalid JSON"}")
            }
        }
    }
}
