package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable data object Home : AppRoute
    @Serializable data object Trending : AppRoute
    @Serializable data object Subscriptions : AppRoute
    @Serializable data object Library : AppRoute
    @Serializable data object Downloads : AppRoute
    @Serializable data object Search : AppRoute
    @Serializable data class Channel(val url: String) : AppRoute
    @Serializable data class LocalPlaylist(val playlistId: Long) : AppRoute
    @Serializable data class SmartPlaylist(val typeName: String) : AppRoute
    @Serializable data class RemotePlaylist(val url: String) : AppRoute
    @Serializable data object Settings : AppRoute
    @Serializable data object CacheManager : AppRoute
    @Serializable data object SponsorBlockSettings : AppRoute
    @Serializable data object BackupRestore : AppRoute
    @Serializable data object About : AppRoute
}
