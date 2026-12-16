package com.example.ui.screens.playlist

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.PlaylistSortMode
import com.example.domain.model.PlaylistVideoEntry
import com.example.domain.model.UiResult
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.VideoCard
import com.example.ui.components.VideoCardSkeleton
import com.example.ui.icons.IconsaxBroken
import com.example.ui.screens.library.PlaylistMosaicCover
import com.example.util.YtMaxFormatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun LocalPlaylistDetailScreen(
    playlistId: Long,
    onBack: () -> Unit,
    viewModel: PlaylistDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(playlistId) {
        viewModel.loadLocalPlaylist(playlistId)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val playlist by viewModel.playlist.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val searchFilter by viewModel.searchFilter.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedEntryIds.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val allPlaylists by viewModel.allPlaylists.collectAsStateWithLifecycle()

    var showEditDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showMoveCopyDialog by remember { mutableStateOf<Boolean?>(null) } // true=move, false=copy

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (selectedIds.isNotEmpty()) {
                TopAppBar(
                    title = { Text("${selectedIds.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = viewModel::clearSelection) {
                            Icon(IconsaxBroken.Close, stringResource(R.string.action_close))
                        }
                    },
                    actions = {
                        IconButton(onClick = viewModel::selectAll) {
                            Icon(IconsaxBroken.TickCircle, "Select all")
                        }
                        IconButton(onClick = viewModel::bulkPlayNextSelected) {
                            Icon(IconsaxBroken.Next, stringResource(R.string.action_play_next))
                        }
                        IconButton(onClick = { showMoveCopyDialog = true }) {
                            Icon(IconsaxBroken.Folder, "Move to playlist")
                        }
                        IconButton(onClick = { viewModel.downloadAllInPlaylist(onlySelected = true) }) {
                            Icon(IconsaxBroken.Download, stringResource(R.string.action_download))
                        }
                        IconButton(onClick = viewModel::bulkRemoveSelected) {
                            Icon(IconsaxBroken.Trash, stringResource(R.string.action_delete))
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = playlist?.name ?: "Playlist",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("playlist_back_btn")) {
                            Icon(IconsaxBroken.ArrowLeft, stringResource(R.string.action_back))
                        }
                    },
                    actions = {
                        if (playlist?.sourceRemoteUrl != null) {
                            IconButton(
                                onClick = viewModel::syncWithRemote,
                                enabled = !isSyncing,
                                modifier = Modifier.testTag("playlist_sync_btn")
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(IconsaxBroken.Refresh, "Sync")
                                }
                            }
                        }
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("playlist_edit_btn")
                        ) {
                            Icon(IconsaxBroken.Edit, stringResource(R.string.action_edit))
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(IconsaxBroken.More, stringResource(R.string.action_more))
                            }
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Download all videos") },
                                    leadingIcon = { Icon(IconsaxBroken.Download, null, modifier = Modifier.size(18.dp)) },
                                    onClick = { showMoreMenu = false; viewModel.downloadAllInPlaylist(false) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Clean unavailable videos") },
                                    leadingIcon = { Icon(IconsaxBroken.Trash, null, modifier = Modifier.size(18.dp)) },
                                    onClick = { showMoreMenu = false; viewModel.cleanUnavailableVideos() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export M3U") },
                                    leadingIcon = { Icon(IconsaxBroken.Export, null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showMoreMenu = false
                                        scope.launch {
                                            val text = viewModel.exportM3u()
                                            val send = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, text)
                                            }
                                            runCatching {
                                                context.startActivity(Intent.createChooser(send, "Export M3U"))
                                            }
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export CSV") },
                                    leadingIcon = { Icon(IconsaxBroken.Export, null, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        showMoreMenu = false
                                        scope.launch {
                                            val text = viewModel.exportCsv()
                                            val send = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, text)
                                            }
                                            runCatching {
                                                context.startActivity(Intent.createChooser(send, "Export CSV"))
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        val pl = playlist
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (pl != null) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlaylistMosaicCover(
                            customCoverUri = pl.customCoverUri,
                            thumbnails = pl.coverThumbnails,
                            modifier = Modifier
                                .width(120.dp)
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pl.name, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${pl.videoCount} videos • ${YtMaxFormatters.formatDuration(pl.totalDurationSec)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (pl.description.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    pl.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (pl.notes.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "Note: ${pl.notes}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { viewModel.playAll(shuffle = false) },
                            enabled = entries.isNotEmpty(),
                            modifier = Modifier.weight(1f).testTag("playlist_play_all_btn")
                        ) {
                            Icon(IconsaxBroken.Play, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_play_all))
                        }
                        OutlinedButton(
                            onClick = { viewModel.playAll(shuffle = true) },
                            enabled = entries.isNotEmpty(),
                            modifier = Modifier.weight(1f).testTag("playlist_shuffle_btn")
                        ) {
                            Icon(IconsaxBroken.Shuffle, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_shuffle))
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchFilter,
                            onValueChange = viewModel::setSearchFilter,
                            placeholder = { Text("Filter in playlist…") },
                            leadingIcon = { Icon(IconsaxBroken.Search, null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Box {
                            OutlinedButton(onClick = { showSortMenu = true }) {
                                Icon(IconsaxBroken.Sort, null, modifier = Modifier.size(18.dp))
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                PlaylistSortMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = { Text(mode.label) },
                                        onClick = {
                                            showSortMenu = false
                                            viewModel.setSortMode(mode)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (entries.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = IconsaxBroken.Library,
                        title = "Playlist is empty",
                        subtitle = "Add videos from Home, Search, or the Video Player."
                    )
                }
            } else {
                val canReorder = pl?.sortMode == PlaylistSortMode.MANUAL && searchFilter.isBlank()
                itemsIndexed(entries, key = { _, e -> e.entryId }) { index, entry ->
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            when (value) {
                                SwipeToDismissBoxValue.EndToStart -> {
                                    viewModel.removeEntryWithUndo(entry) { removed ->
                                        scope.launch {
                                            val result = snackbarHostState.showSnackbar(
                                                message = "Removed ${removed.video.displayTitle}",
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Short
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                viewModel.undoRemove(removed)
                                            }
                                        }
                                    }
                                    true
                                }
                                SwipeToDismissBoxValue.StartToEnd -> {
                                    viewModel.playNext(entry.video)
                                    false
                                }
                                SwipeToDismissBoxValue.Settled -> false
                            }
                        }
                    )

                    SwipeToDismissBox(
                        state = dismissState,
                        backgroundContent = {
                            val color = when (dismissState.targetValue) {
                                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                                SwipeToDismissBoxValue.Settled -> Color.Transparent
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(color)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart)
                                    Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                                    Icon(IconsaxBroken.Trash, null)
                                } else if (dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd) {
                                    Icon(IconsaxBroken.Next, null)
                                }
                            }
                        }
                    ) {
                        val isSelected = entry.entryId in selectedIds
                        Surface(
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (selectedIds.isNotEmpty()) viewModel.toggleSelectEntry(entry.entryId)
                                        else viewModel.playFromEntry(entry)
                                    },
                                    onLongClick = { viewModel.toggleSelectEntry(entry.entryId) }
                                )
                                .testTag("playlist_entry_${entry.entryId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (selectedIds.isNotEmpty()) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { viewModel.toggleSelectEntry(entry.entryId) }
                                    )
                                }
                                AsyncImage(
                                    model = entry.video.displayThumbnail,
                                    contentDescription = entry.video.displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(120.dp)
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.video.displayTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "${entry.video.channelName} • ${YtMaxFormatters.formatDuration(entry.video.durationSec)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!entry.isAvailable) {
                                        Text(
                                            text = "Unavailable",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                if (canReorder && selectedIds.isEmpty()) {
                                    Column {
                                        if (index > 0) {
                                            IconButton(onClick = { viewModel.moveEntry(index, index - 1) }) {
                                                Icon(IconsaxBroken.ArrowUp, "Move up", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        if (index < entries.lastIndex) {
                                            IconButton(onClick = { viewModel.moveEntry(index, index + 1) }) {
                                                Icon(IconsaxBroken.ArrowDown, "Move down", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(84.dp)) }
        }
    }

    if (showEditDialog && playlist != null) {
        val current = playlist!!
        var name by remember(current) { mutableStateOf(current.name) }
        var desc by remember(current) { mutableStateOf(current.description) }
        var notes by remember(current) { mutableStateOf(current.notes) }
        var isPinned by remember(current) { mutableStateOf(current.isPinned) }
        var selectedFolder by remember(current) { mutableStateOf(current.folderId) }
        var customCover by remember(current) { mutableStateOf(current.customCoverUri) }

        val photoPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                customCover = uri.toString()
            }
        }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Personal notes") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pin to top", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Text("Pick Cover")
                        }
                        if (customCover != null) {
                            TextButton(onClick = { customCover = null }) { Text("Reset Cover") }
                        }
                    }
                    if (folders.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedFolder == null,
                                onClick = { selectedFolder = null },
                                label = { Text("No Folder") }
                            )
                            folders.forEach { f ->
                                FilterChip(
                                    selected = selectedFolder == f.id,
                                    onClick = { selectedFolder = f.id },
                                    label = { Text(f.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateMeta(name, desc, notes, selectedFolder, isPinned, customCover)
                        showEditDialog = false
                    }
                ) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    showMoveCopyDialog?.let { isMove ->
        val targets = allPlaylists.filter { it.id != playlistId }
        AlertDialog(
            onDismissRequest = { showMoveCopyDialog = null },
            title = { Text(if (isMove) "Move to playlist" else "Copy to playlist") },
            text = {
                if (targets.isEmpty()) {
                    Text(
                        "Create another playlist first to move or copy videos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        targets.forEach { target ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.bulkMoveOrCopy(target.id, move = isMove)
                                        showMoveCopyDialog = null
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(IconsaxBroken.Library, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(target.name, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoveCopyDialog = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemotePlaylistScreen(
    playlistUrl: String,
    onBack: () -> Unit,
    onImportedToLocal: (Long) -> Unit,
    onOpenChannel: (String) -> Unit,
    viewModel: PlaylistDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(playlistUrl) {
        viewModel.loadRemotePlaylist(playlistUrl)
    }
    val remoteState by viewModel.remoteState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = (remoteState as? UiResult.Success)?.data?.name ?: "Playlist",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(IconsaxBroken.ArrowLeft, stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.importLoadedRemotePlaylist(playlistUrl, onImportedToLocal) }) {
                        Icon(IconsaxBroken.Import, "Import to Library")
                    }
                }
            )
        }
    ) { innerPadding ->
        when (val res = remoteState) {
            UiResult.Loading -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(5) { VideoCardSkeleton() }
                }
            }
            is UiResult.Error -> {
                ErrorStateView(
                    error = res.error,
                    onRetry = { viewModel.loadRemotePlaylist(playlistUrl) },
                    modifier = Modifier.fillMaxSize().padding(innerPadding)
                )
            }
            is UiResult.Success -> {
                val data = res.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(data.name, style = MaterialTheme.typography.titleLarge)
                        if (data.uploaderName.isNotBlank()) {
                            Text(
                                text = "${data.uploaderName} • ${data.items.size} videos",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.importLoadedRemotePlaylist(playlistUrl, onImportedToLocal) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(IconsaxBroken.Import, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Save & Sync in Library")
                        }
                    }
                    items(data.items.distinctBy { it.id }, key = { it.id }) { video ->
                        VideoCard(
                            video = video,
                            compact = true,
                            onClick = { viewModel.playVideoList(video, data.items) },
                            onPlayNext = { viewModel.playNext(video) },
                            onChannelClick = if (video.channelUrl.isNotBlank()) ({ onOpenChannel(video.channelUrl) }) else null
                        )
                    }
                    item { Spacer(Modifier.height(84.dp)) }
                }
            }
        }
    }
}
