package com.example.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.SponsorAction
import com.example.domain.model.SponsorCategory
import com.example.ui.theme.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ytmax_settings")

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val CONTENT_COUNTRY = stringPreferencesKey("content_country")
        val CONTENT_LANGUAGE = stringPreferencesKey("content_language")
        val WIFI_QUALITY = intPreferencesKey("wifi_quality_height")
        val MOBILE_QUALITY = intPreferencesKey("mobile_quality_height")
        val DEFAULT_SPEED = floatPreferencesKey("default_playback_speed")
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val BACKGROUND_PLAY = booleanPreferencesKey("background_play")
        val PIP_ENABLED = booleanPreferencesKey("pip_enabled")
        val CACHE_MAX_SIZE_BYTES = longPreferencesKey("cache_max_size_bytes")
        val CACHE_FULL_VIDEO = booleanPreferencesKey("cache_full_video")
        val CACHE_FULL_WIFI_ONLY = booleanPreferencesKey("cache_full_wifi_only")
        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val MAX_CONCURRENT_DOWNLOADS = intPreferencesKey("max_concurrent_downloads")
        val DOWNLOAD_FOLDER_URI = stringPreferencesKey("download_folder_uri")
        val RYD_ENABLED = booleanPreferencesKey("ryd_enabled")
        val DEARROW_ENABLED = booleanPreferencesKey("dearrow_enabled")
        val PAUSE_WATCH_HISTORY = booleanPreferencesKey("pause_watch_history")
        val AUTO_CLEAN_UNAVAILABLE = booleanPreferencesKey("auto_clean_unavailable")
        val SPONSORBLOCK_ENABLED = booleanPreferencesKey("sponsorblock_enabled")
        fun sbCategoryKey(category: SponsorCategory) = stringPreferencesKey("sb_action_${category.apiKey}")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val defaultSettings = AppSettings()
        val theme = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: defaultSettings.themeMode
        val sbMap = SponsorCategory.entries.associateWith { cat ->
            val raw = prefs[Keys.sbCategoryKey(cat)]
            raw?.let { runCatching { SponsorAction.valueOf(it) }.getOrNull() }
                ?: defaultSettings.sponsorBlockActions[cat]
                ?: SponsorAction.SEEKBAR_ONLY
        }
        AppSettings(
            themeMode = theme,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: defaultSettings.dynamicColor,
            contentCountry = prefs[Keys.CONTENT_COUNTRY] ?: defaultSettings.contentCountry,
            contentLanguage = prefs[Keys.CONTENT_LANGUAGE] ?: defaultSettings.contentLanguage,
            defaultWifiQualityHeight = prefs[Keys.WIFI_QUALITY] ?: defaultSettings.defaultWifiQualityHeight,
            defaultMobileQualityHeight = prefs[Keys.MOBILE_QUALITY] ?: defaultSettings.defaultMobileQualityHeight,
            defaultPlaybackSpeed = prefs[Keys.DEFAULT_SPEED] ?: defaultSettings.defaultPlaybackSpeed,
            autoplayNext = prefs[Keys.AUTOPLAY_NEXT] ?: defaultSettings.autoplayNext,
            backgroundPlayEnabled = prefs[Keys.BACKGROUND_PLAY] ?: defaultSettings.backgroundPlayEnabled,
            pipEnabled = prefs[Keys.PIP_ENABLED] ?: defaultSettings.pipEnabled,
            cacheMaxSizeBytes = prefs[Keys.CACHE_MAX_SIZE_BYTES] ?: defaultSettings.cacheMaxSizeBytes,
            cacheFullVideoWhilePlaying = prefs[Keys.CACHE_FULL_VIDEO] ?: defaultSettings.cacheFullVideoWhilePlaying,
            cacheFullWifiOnly = prefs[Keys.CACHE_FULL_WIFI_ONLY] ?: defaultSettings.cacheFullWifiOnly,
            downloadWifiOnly = prefs[Keys.DOWNLOAD_WIFI_ONLY] ?: defaultSettings.downloadWifiOnly,
            maxConcurrentDownloads = prefs[Keys.MAX_CONCURRENT_DOWNLOADS] ?: defaultSettings.maxConcurrentDownloads,
            downloadFolderUri = prefs[Keys.DOWNLOAD_FOLDER_URI],
            rydEnabled = prefs[Keys.RYD_ENABLED] ?: defaultSettings.rydEnabled,
            deArrowEnabled = prefs[Keys.DEARROW_ENABLED] ?: defaultSettings.deArrowEnabled,
            pauseWatchHistory = prefs[Keys.PAUSE_WATCH_HISTORY] ?: defaultSettings.pauseWatchHistory,
            autoCleanUnavailableVideos = prefs[Keys.AUTO_CLEAN_UNAVAILABLE] ?: defaultSettings.autoCleanUnavailableVideos,
            sponsorBlockEnabled = prefs[Keys.SPONSORBLOCK_ENABLED] ?: defaultSettings.sponsorBlockEnabled,
            sponsorBlockActions = sbMap
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun setDynamicColor(enabled: Boolean) = edit { it[Keys.DYNAMIC_COLOR] = enabled }
    suspend fun setContentCountry(countryCode: String) = edit { it[Keys.CONTENT_COUNTRY] = countryCode }
    suspend fun setContentLanguage(languageCode: String) = edit { it[Keys.CONTENT_LANGUAGE] = languageCode }
    suspend fun setWifiQuality(height: Int) = edit { it[Keys.WIFI_QUALITY] = height }
    suspend fun setMobileQuality(height: Int) = edit { it[Keys.MOBILE_QUALITY] = height }
    suspend fun setDefaultPlaybackSpeed(speed: Float) = edit { it[Keys.DEFAULT_SPEED] = speed }
    suspend fun setAutoplayNext(enabled: Boolean) = edit { it[Keys.AUTOPLAY_NEXT] = enabled }
    suspend fun setBackgroundPlayEnabled(enabled: Boolean) = edit { it[Keys.BACKGROUND_PLAY] = enabled }
    suspend fun setPipEnabled(enabled: Boolean) = edit { it[Keys.PIP_ENABLED] = enabled }
    suspend fun setCacheMaxSizeBytes(bytes: Long) = edit { it[Keys.CACHE_MAX_SIZE_BYTES] = bytes }
    suspend fun setCacheFullVideo(enabled: Boolean) = edit { it[Keys.CACHE_FULL_VIDEO] = enabled }
    suspend fun setCacheFullWifiOnly(wifiOnly: Boolean) = edit { it[Keys.CACHE_FULL_WIFI_ONLY] = wifiOnly }
    suspend fun setDownloadWifiOnly(wifiOnly: Boolean) = edit { it[Keys.DOWNLOAD_WIFI_ONLY] = wifiOnly }
    suspend fun setMaxConcurrentDownloads(limit: Int) = edit { it[Keys.MAX_CONCURRENT_DOWNLOADS] = limit.coerceIn(1, 5) }
    suspend fun setDownloadFolderUri(uri: String?) = edit {
        if (uri == null) it.remove(Keys.DOWNLOAD_FOLDER_URI) else it[Keys.DOWNLOAD_FOLDER_URI] = uri
    }
    suspend fun setRydEnabled(enabled: Boolean) = edit { it[Keys.RYD_ENABLED] = enabled }
    suspend fun setDeArrowEnabled(enabled: Boolean) = edit { it[Keys.DEARROW_ENABLED] = enabled }
    suspend fun setPauseWatchHistory(paused: Boolean) = edit { it[Keys.PAUSE_WATCH_HISTORY] = paused }
    suspend fun setAutoCleanUnavailable(enabled: Boolean) = edit { it[Keys.AUTO_CLEAN_UNAVAILABLE] = enabled }
    suspend fun setSponsorBlockEnabled(enabled: Boolean) = edit { it[Keys.SPONSORBLOCK_ENABLED] = enabled }
    suspend fun setSponsorCategoryAction(category: SponsorCategory, action: SponsorAction) = edit {
        it[Keys.sbCategoryKey(category)] = action.name
    }

    private suspend inline fun edit(crossinline block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { prefs -> block(prefs) }
    }
}
