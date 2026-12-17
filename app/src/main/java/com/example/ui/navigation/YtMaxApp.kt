package com.example.ui.navigation

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.domain.model.VideoItem
import com.example.player.PlaybackController
import com.example.ui.icons.IconsaxBroken
import com.example.ui.screens.channel.ChannelScreen
import com.example.ui.screens.downloads.DownloadsScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.library.LibraryScreen
import com.example.ui.screens.library.SmartPlaylistScreen
import com.example.ui.screens.library.SmartPlaylistType
import com.example.ui.screens.player.MiniPlayerBar
import com.example.ui.screens.player.PlayerScreen
import com.example.ui.screens.playlist.LocalPlaylistDetailScreen
import com.example.ui.screens.playlist.RemotePlaylistScreen
import com.example.ui.screens.search.SearchScreen
import com.example.ui.screens.settings.AboutScreen
import com.example.ui.screens.settings.BackupRestoreScreen
import com.example.ui.screens.settings.CacheManagerScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SponsorBlockSettingsScreen
import com.example.ui.screens.subscriptions.SubscriptionsScreen
import com.example.ui.screens.trending.TrendingScreen
import com.example.util.YtMaxFormatters

private data class TopLevelNavItem(
    val route: AppRoute,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun YtMaxApp(
    playbackController: PlaybackController,
    deepLinkUri: Uri?,
    onDeepLinkConsumed: () -> Unit,
    onEnterPip: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val widthSizeClass = if (activity != null) {
        calculateWindowSizeClass(activity).widthSizeClass
    } else {
        WindowWidthSizeClass.Compact
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val playerUiState by playbackController.uiState.collectAsStateWithLifecycle()

    // Request Android 13+ notification permission gracefully
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Handle YouTube deep links (watch, shorts, channel, playlist)
    LaunchedEffect(deepLinkUri) {
        val uri = deepLinkUri ?: return@LaunchedEffect
        val raw = uri.toString()
        val path = uri.path.orEmpty()
        when {
            path.contains("/playlist", ignoreCase = true) || (!uri.getQueryParameter("list").isNullOrBlank() && uri.getQueryParameter("v").isNullOrBlank()) -> {
                navController.navigate(AppRoute.RemotePlaylist(raw))
            }
            path.startsWith("/channel/") || path.startsWith("/@") || path.startsWith("/c/") || path.startsWith("/user/") -> {
                navController.navigate(AppRoute.Channel(raw))
            }
            else -> {
                val vid = YtMaxFormatters.extractVideoId(raw)
                if (vid.isNotBlank()) {
                    val canonical = YtMaxFormatters.canonicalWatchUrl(raw)
                    playbackController.playVideo(
                        video = VideoItem(
                            id = vid,
                            url = canonical,
                            title = "Loading…",
                            channelName = ""
                        ),
                        expandPlayer = true
                    )
                }
            }
        }
        onDeepLinkConsumed()
    }

    val topLevelItems = listOf(
        TopLevelNavItem(AppRoute.Home, R.string.nav_home, IconsaxBroken.Home, "nav_home"),
        TopLevelNavItem(AppRoute.Trending, R.string.nav_trending, IconsaxBroken.TrendUp, "nav_trending"),
        TopLevelNavItem(AppRoute.Subscriptions, R.string.nav_subscriptions, IconsaxBroken.Subscriptions, "nav_subscriptions"),
        TopLevelNavItem(AppRoute.Library, R.string.nav_library, IconsaxBroken.Library, "nav_library")
    )

    val showTopLevelChrome = !playerUiState.isInPipMode && (
        currentDest?.hasRoute(AppRoute.Home::class) == true ||
            currentDest?.hasRoute(AppRoute.Trending::class) == true ||
            currentDest?.hasRoute(AppRoute.Subscriptions::class) == true ||
            currentDest?.hasRoute(AppRoute.Library::class) == true ||
            currentDest == null
        )

    fun navigateTopLevel(route: AppRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val useRail = widthSizeClass != WindowWidthSizeClass.Compact

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        MiniPlayerBar(
                            uiState = playerUiState,
                            onExpand = { playbackController.setExpanded(true) },
                            onTogglePlayPause = playbackController::togglePlayPause,
                            onClose = playbackController::dismissMiniPlayer,
                            modifier = if (showTopLevelChrome) Modifier else Modifier.navigationBarsPadding()
                        )
                        if (showTopLevelChrome) {
                            NavigationBar {
                                topLevelItems.forEach { item ->
                                    val selected = when (item.route) {
                                        AppRoute.Home -> currentDest?.hasRoute(AppRoute.Home::class) == true
                                        AppRoute.Trending -> currentDest?.hasRoute(AppRoute.Trending::class) == true
                                        AppRoute.Subscriptions -> currentDest?.hasRoute(AppRoute.Subscriptions::class) == true
                                        AppRoute.Library -> currentDest?.hasRoute(AppRoute.Library::class) == true
                                        else -> false
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = item.icon,
                                                contentDescription = stringResource(item.labelRes),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = { Text(stringResource(item.labelRes)) },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && showTopLevelChrome) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.size(12.dp))
                        topLevelItems.forEach { item ->
                            val selected = when (item.route) {
                                AppRoute.Home -> currentDest?.hasRoute(AppRoute.Home::class) == true
                                AppRoute.Trending -> currentDest?.hasRoute(AppRoute.Trending::class) == true
                                AppRoute.Subscriptions -> currentDest?.hasRoute(AppRoute.Subscriptions::class) == true
                                AppRoute.Library -> currentDest?.hasRoute(AppRoute.Library::class) == true
                                else -> false
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = stringResource(item.labelRes),
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        NavHost(
                            navController = navController,
                            startDestination = AppRoute.Home
                        ) {
                            composable<AppRoute.Home> {
                                HomeScreen(
                                    onOpenSearch = { navController.navigate(AppRoute.Search) },
                                    onOpenSettings = { navController.navigate(AppRoute.Settings) },
                                    onOpenDownloads = { navController.navigate(AppRoute.Downloads) },
                                    onOpenChannel = { url -> navController.navigate(AppRoute.Channel(url)) }
                                )
                            }
                            composable<AppRoute.Trending> {
                                TrendingScreen(
                                    onOpenSearch = { navController.navigate(AppRoute.Search) },
                                    onOpenChannel = { url -> navController.navigate(AppRoute.Channel(url)) }
                                )
                            }
                            composable<AppRoute.Subscriptions> {
                                SubscriptionsScreen(
                                    onOpenChannel = { url -> navController.navigate(AppRoute.Channel(url)) }
                                )
                            }
                            composable<AppRoute.Library> {
                                LibraryScreen(
                                    onOpenPlaylist = { id -> navController.navigate(AppRoute.LocalPlaylist(id)) },
                                    onOpenSmartPlaylist = { type -> navController.navigate(AppRoute.SmartPlaylist(type.name)) },
                                    onOpenDownloads = { navController.navigate(AppRoute.Downloads) },
                                    onOpenCacheManager = { navController.navigate(AppRoute.CacheManager) },
                                    onOpenSettings = { navController.navigate(AppRoute.Settings) }
                                )
                            }
                            composable<AppRoute.Downloads> {
                                DownloadsScreen(
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable<AppRoute.Search> {
                                SearchScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenChannel = { url -> navController.navigate(AppRoute.Channel(url)) },
                                    onOpenRemotePlaylist = { url -> navController.navigate(AppRoute.RemotePlaylist(url)) }
                                )
                            }
                            composable<AppRoute.Channel> { entry ->
                                val route = entry.toRoute<AppRoute.Channel>()
                                ChannelScreen(
                                    channelUrl = route.url,
                                    onBack = { navController.popBackStack() },
                                    onOpenRemotePlaylist = { url -> navController.navigate(AppRoute.RemotePlaylist(url)) }
                                )
                            }
                            composable<AppRoute.LocalPlaylist> { entry ->
                                val route = entry.toRoute<AppRoute.LocalPlaylist>()
                                LocalPlaylistDetailScreen(
                                    playlistId = route.playlistId,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable<AppRoute.SmartPlaylist> { entry ->
                                val route = entry.toRoute<AppRoute.SmartPlaylist>()
                                val type = runCatching { SmartPlaylistType.valueOf(route.typeName) }
                                    .getOrDefault(SmartPlaylistType.RECENTLY_PLAYED)
                                SmartPlaylistScreen(
                                    type = type,
                                    onBack = { navController.popBackStack() },
                                    onOpenChannel = { url -> navController.navigate(AppRoute.Channel(url)) }
                                )
                            }
                            composable<AppRoute.RemotePlaylist> { entry ->
                                val route = entry.toRoute<AppRoute.RemotePlaylist>()
                                RemotePlaylistScreen(
                                    playlistUrl = route.url,
                                    onBack = { navController.popBackStack() },
                                    onImportedToLocal = { newId ->
                                        navController.navigate(AppRoute.LocalPlaylist(newId)) {
                                            popUpTo(route) { inclusive = true }
                                        }
                                    },
                                    onOpenChannel = { url -> navController.navigate(AppRoute.Channel(url)) }
                                )
                            }
                            composable<AppRoute.Settings> {
                                SettingsScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenCacheManager = { navController.navigate(AppRoute.CacheManager) },
                                    onOpenSponsorBlock = { navController.navigate(AppRoute.SponsorBlockSettings) },
                                    onOpenBackupRestore = { navController.navigate(AppRoute.BackupRestore) },
                                    onOpenAbout = { navController.navigate(AppRoute.About) }
                                )
                            }
                            composable<AppRoute.CacheManager> {
                                CacheManagerScreen(onBack = { navController.popBackStack() })
                            }
                            composable<AppRoute.SponsorBlockSettings> {
                                SponsorBlockSettingsScreen(onBack = { navController.popBackStack() })
                            }
                            composable<AppRoute.BackupRestore> {
                                BackupRestoreScreen(onBack = { navController.popBackStack() })
                            }
                            composable<AppRoute.About> {
                                AboutScreen(onBack = { navController.popBackStack() })
                            }
                        }
                    }

                    if (useRail) {
                        MiniPlayerBar(
                            uiState = playerUiState,
                            onExpand = { playbackController.setExpanded(true) },
                            onTogglePlayPause = playbackController::togglePlayPause,
                            onClose = playbackController::dismissMiniPlayer,
                            modifier = Modifier.navigationBarsPadding()
                        )
                    }
                }
            }
        }

        // Fullscreen / Expanded Player Overlay
        AnimatedVisibility(
            visible = playerUiState.hasActiveVideo && playerUiState.isExpanded,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            PlayerScreen(
                onChannelClick = { url ->
                    playbackController.setExpanded(false)
                    navController.navigate(AppRoute.Channel(url))
                },
                onEnterPip = onEnterPip
            )
        }
    }
}
