package com.example.ui.screens.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.icons.IconsaxBroken
import com.example.ui.theme.ThemeMode
import com.example.util.YtMaxFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCacheManager: () -> Unit,
    onOpenSponsorBlock: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val totalCacheBytes by viewModel.totalCacheBytes.collectAsStateWithLifecycle()

    var showThemeDialog by remember { mutableStateOf(false) }
    var showCountryDialog by remember { mutableStateOf(false) }
    var showWifiQualityDialog by remember { mutableStateOf(false) }
    var showMobileQualityDialog by remember { mutableStateOf(false) }
    var showConcurrentDialog by remember { mutableStateOf(false) }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.setDownloadFolderUri(uri.toString())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_btn")) {
                        Icon(IconsaxBroken.ArrowLeft, stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            item { SettingsSectionHeader("Appearance") }
            item {
                SettingsRow(
                    icon = IconsaxBroken.Palette,
                    title = "Theme",
                    subtitle = settings.themeMode.name.lowercase().replaceFirstChar { it.uppercase() },
                    onClick = { showThemeDialog = true },
                    modifier = Modifier.testTag("settings_theme_row")
                )
            }
            item {
                SettingsSwitchRow(
                    icon = IconsaxBroken.Palette,
                    title = "Material You Dynamic Color",
                    subtitle = "Use wallpaper accent colors on Android 12+",
                    checked = settings.dynamicColor,
                    onCheckedChange = viewModel::setDynamicColor
                )
            }

            item { HorizontalDivider(Modifier.padding(vertical = 6.dp)) }
            item { SettingsSectionHeader("Region & Content") }
            item {
                SettingsRow(
                    icon = IconsaxBroken.Globe,
                    title = "Content Country",
                    subtitle = settings.contentCountry,
                    onClick = { showCountryDialog = true }
                )
            }

            item { HorizontalDivider(Modifier.padding(vertical = 6.dp)) }
            item { SettingsSectionHeader("Playback") }
            item {
                SettingsRow(
                    icon = IconsaxBroken.Layer,
                    title = "Default Wi-Fi Quality",
                    subtitle = "${settings.defaultWifiQualityHeight}p",
                    onClick = { showWifiQualityDialog = true }
                )
            }
            item {
                SettingsRow(
                    icon = IconsaxBroken.Layer,
                    title = "Default Mobile Quality",
                    subtitle = "${settings.defaultMobileQualityHeight}p",
                    onClick = { showMobileQualityDialog = true }
                )
            }
            item {
                SettingsSwitchRow(
                    icon = IconsaxBroken.Next,
                    title = "Autoplay Next",
                    subtitle = "Automatically play related or next queue video",
                    checked = settings.autoplayNext,
                    onCheckedChange = viewModel::setAutoplayNext
                )
            }
            item {
                SettingsSwitchRow(
                    icon = IconsaxBroken.Headphone,
                    title = "Background Playback",
                    subtitle = "Keep playing audio when minimized or screen locked",
                    checked = settings.backgroundPlayEnabled,
                    onCheckedChange = viewModel::setBackgroundPlay
                )
            }
            item {
                SettingsSwitchRow(
                    icon = IconsaxBroken.Pip,
                    title = "Picture-in-Picture",
                    subtitle = "Enter floating PiP window when pressing Home",
                    checked = settings.pipEnabled,
                    onCheckedChange = viewModel::setPipEnabled
                )
            }

            item { HorizontalDivider(Modifier.padding(vertical = 6.dp)) }
            item { SettingsSectionHeader("Cache & Downloads") }
            item {
                SettingsRow(
                    icon = IconsaxBroken.FlashCache,
                    title = stringResource(R.string.cache_manager_title),
                    subtitle = "Used: ${YtMaxFormatters.formatBytes(totalCacheBytes)} / ${YtMaxFormatters.formatBytes(settings.cacheMaxSizeBytes)}",
                    onClick = onOpenCacheManager,
                    modifier = Modifier.testTag("settings_cache_manager_row")
                )
            }
            item {
                SettingsSwitchRow(
                    icon = IconsaxBroken.Download,
                    title = "Download on Wi-Fi Only",
                    subtitle = "Pause downloads automatically on metered networks",
                    checked = settings.downloadWifiOnly,
                    onCheckedChange = viewModel::setDownloadWifiOnly
                )
            }
            item {
                SettingsRow(
                    icon = IconsaxBroken.Sort,
                    title = "Max Concurrent Downloads",
                    subtitle = "${settings.maxConcurrentDownloads} parallel tasks",
                    onClick = { showConcurrentDialog = true }
                )
            }
            item {
                SettingsRow(
                    icon = IconsaxBroken.Folder,
                    title = "Export / Download Folder (SAF)",
                    subtitle = settings.downloadFolderUri ?: "App private storage (Tap to choose SAF folder)",
                    onClick = { safFolderLauncher.launch(null) }
                )
            }

            item { HorizontalDivider(Modifier.padding(vertical = 6.dp)) }
            item { SettingsSectionHeader("Community & Privacy") }
            item {
                SettingsRow(
                    icon = IconsaxBroken.ShieldTick,
                    title = stringResource(R.string.sb_settings_title),
                    subtitle = if (settings.sponsorBlockEnabled) "Enabled • Configure categories" else "Disabled",
                    onClick = onOpenSponsorBlock,
                    modifier = Modifier.testTag("settings_sponsorblock_row")
                )
            }
            item {
                SettingsSwitchRow(
                    icon = IconsaxBroken.Dislike,
                    title = "Return YouTube Dislike",
                    subtitle = "Display community dislike counts",
                    checked = settings.rydEnabled,
                    onCheckedChange = viewModel::setRydEnabled
                )
            }
            item {
                SettingsSwitchRow(
                    icon = IconsaxBroken.Edit,
                    title = "DeArrow Clean Titles",
                    subtitle = "Replace clickbait titles & thumbnails via DeArrow",
                    checked = settings.deArrowEnabled,
                    onCheckedChange = viewModel::setDeArrowEnabled
                )
            }
            item {
                SettingsSwitchRow(
                    icon = IconsaxBroken.Clock,
                    title = "Pause Watch History",
                    subtitle = "Stop recording local playback history",
                    checked = settings.pauseWatchHistory,
                    onCheckedChange = viewModel::setPauseWatchHistory
                )
            }

            item { HorizontalDivider(Modifier.padding(vertical = 6.dp)) }
            item { SettingsSectionHeader("Data & Info") }
            item {
                SettingsRow(
                    icon = IconsaxBroken.Export,
                    title = "Backup & Restore",
                    subtitle = "Export/Import JSON backups & NewPipe subscriptions",
                    onClick = onOpenBackupRestore,
                    modifier = Modifier.testTag("settings_backup_row")
                )
            }
            item {
                SettingsRow(
                    icon = IconsaxBroken.InfoCircle,
                    title = "About YT Max",
                    subtitle = "Version & extractor info",
                    onClick = onOpenAbout,
                    modifier = Modifier.testTag("settings_about_row")
                )
            }

            item { Spacer(Modifier.height(84.dp)) }
        }
    }

    if (showThemeDialog) {
        SingleChoiceListDialog(
            title = "Theme",
            options = ThemeMode.entries.map { it to it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
            selected = settings.themeMode,
            onSelect = { viewModel.setThemeMode(it); showThemeDialog = false },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showCountryDialog) {
        val countries = listOf(
            "US" to "United States",
            "BD" to "Bangladesh",
            "IN" to "India",
            "GB" to "United Kingdom",
            "CA" to "Canada",
            "DE" to "Germany",
            "JP" to "Japan",
            "KR" to "South Korea",
            "BR" to "Brazil"
        )
        SingleChoiceListDialog(
            title = "Content Country",
            options = countries,
            selected = settings.contentCountry,
            onSelect = { viewModel.setContentCountry(it); showCountryDialog = false },
            onDismiss = { showCountryDialog = false }
        )
    }

    if (showWifiQualityDialog) {
        val heights = listOf(2160, 1440, 1080, 720, 480, 360).map { it to "${it}p" }
        SingleChoiceListDialog(
            title = "Default Wi-Fi Quality",
            options = heights,
            selected = settings.defaultWifiQualityHeight,
            onSelect = { viewModel.setWifiQuality(it); showWifiQualityDialog = false },
            onDismiss = { showWifiQualityDialog = false }
        )
    }

    if (showMobileQualityDialog) {
        val heights = listOf(1080, 720, 480, 360, 240).map { it to "${it}p" }
        SingleChoiceListDialog(
            title = "Default Mobile Quality",
            options = heights,
            selected = settings.defaultMobileQualityHeight,
            onSelect = { viewModel.setMobileQuality(it); showMobileQualityDialog = false },
            onDismiss = { showMobileQualityDialog = false }
        )
    }

    if (showConcurrentDialog) {
        val counts = (1..5).map { it to "$it parallel" }
        SingleChoiceListDialog(
            title = "Max Concurrent Downloads",
            options = counts,
            selected = settings.maxConcurrentDownloads,
            onSelect = { viewModel.setMaxConcurrentDownloads(it); showConcurrentDialog = false },
            onDismiss = { showConcurrentDialog = false }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun <T> SingleChoiceListDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = value == selected, onClick = { onSelect(value) })
                        Spacer(Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}
