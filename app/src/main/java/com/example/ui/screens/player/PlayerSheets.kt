package com.example.ui.screens.player

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AppError
import com.example.domain.model.AudioStreamOption
import com.example.domain.model.CommentItem
import com.example.domain.model.CommentSortMode
import com.example.domain.model.PlaybackQueueItem
import com.example.domain.model.StreamDetails
import com.example.domain.model.SubtitleOption
import com.example.domain.model.VideoStreamOption
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.icons.IconsaxBroken
import com.example.util.YtMaxFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QualityAndTrackSheet(
    details: StreamDetails,
    selectedVideo: VideoStreamOption?,
    selectedAudio: AudioStreamOption?,
    onSelectVideo: (VideoStreamOption) -> Unit,
    onSelectAudio: (AudioStreamOption) -> Unit,
    onDismiss: () -> Unit
) {
    val videos = remember(details) {
        (details.videoStreams + details.muxedStreams)
            .distinctBy { it.itag }
            .sortedByDescending { it.height }
    }
    val uniqueAudios = remember(details.audioStreams) {
        details.audioStreams.distinctBy { "${it.itag}_${it.language}_${it.averageBitrate}" }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            item {
                Text(stringResource(R.string.player_quality), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
            }
            items(videos, key = { it.itag }) { v ->
                val isSelected = selectedVideo?.itag == v.itag
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectVideo(v); onDismiss() }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${v.resolution} ${if (v.fps > 30) "${v.fps}fps" else ""} • ${v.formatName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    if (isSelected) {
                        Icon(IconsaxBroken.TickCircle, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (uniqueAudios.isNotEmpty()) {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(stringResource(R.string.player_audio_track), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                }
                items(uniqueAudios, key = { "${it.itag}_${it.language}_${it.averageBitrate}" }) { a ->
                    val isSelected = selectedAudio?.let {
                        it.itag == a.itag && it.language == a.language && it.averageBitrate == a.averageBitrate
                    } == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectAudio(a); onDismiss() }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${a.formatName} • ${a.averageBitrate} kbps ${if (a.language.isNotBlank()) "(${a.language})" else ""}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        if (isSelected) {
                            Icon(IconsaxBroken.TickCircle, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedSelectorSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            item {
                Text(stringResource(R.string.player_speed), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
            }
            items(speeds) { speed ->
                val selected = kotlin.math.abs(currentSpeed - speed) < 0.02f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSpeed(speed); onDismiss() }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (speed == 1.0f) "1.0x (Normal)" else "${speed}x",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    if (selected) Icon(IconsaxBroken.TickCircle, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleSelectorSheet(
    subtitles: List<SubtitleOption>,
    selectedSubtitle: SubtitleOption?,
    onSelect: (SubtitleOption?) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            item {
                Text(stringResource(R.string.player_subtitles), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(null); onDismiss() }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.player_subtitles_off),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selectedSubtitle == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    if (selectedSubtitle == null) Icon(IconsaxBroken.TickCircle, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            items(subtitles) { sub ->
                val isSelected = selectedSubtitle?.url == sub.url
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(sub); onDismiss() }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = sub.displayName + if (sub.isAutoGenerated) " (Auto)" else "",
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    if (isSelected) Icon(IconsaxBroken.TickCircle, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    remainingMs: Long?,
    onSelectMinutes: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(null to "Off", 15 to "15 min", 30 to "30 min", 45 to "45 min", 60 to "60 min", 90 to "90 min")
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(stringResource(R.string.player_sleep_timer), style = MaterialTheme.typography.titleLarge)
            if (remainingMs != null && remainingMs > 0) {
                Text(
                    text = "Remaining: ${YtMaxFormatters.formatMillis(remainingMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(8.dp))
            options.forEach { (mins, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectMinutes(mins); onDismiss() }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<PlaybackQueueItem>,
    currentIndex: Int,
    onPlayIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onSaveQueueAsPlaylist: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var showSaveDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${stringResource(R.string.player_queue)} (${queue.size})", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { showSaveDialog = true }) {
                    Icon(IconsaxBroken.PlaylistAdd, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.player_save_queue))
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().height(340.dp)) {
                itemsIndexed(queue) { index, item ->
                    val isCurrent = index == currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayIndex(index) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = item.thumbnailUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(88.dp)
                                .height(50.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.channelName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        if (!isCurrent) {
                            IconButton(onClick = { onRemoveIndex(index) }) {
                                Icon(IconsaxBroken.Close, stringResource(R.string.action_delete), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf("Queue Playlist") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text(stringResource(R.string.player_save_queue)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onSaveQueueAsPlaylist(name.trim())
                        showSaveDialog = false
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DescriptionSheet(
    details: StreamDetails,
    onSeekTo: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(stringResource(R.string.player_description), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            Text(details.title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${YtMaxFormatters.formatCount(details.viewCount)} views • ${details.uploadedDate}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (details.chapters.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.player_chapters), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                details.chapters.forEach { chapter ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSeekTo(chapter.startMs); onDismiss() }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = YtMaxFormatters.formatMillis(chapter.startMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(chapter.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))

            val primaryColor = MaterialTheme.colorScheme.primary
            val annotated = remember(details.description, primaryColor) {
                buildClickableDescription(details.description, primaryColor)
            }
            @Suppress("DEPRECATION")
            androidx.compose.foundation.text.ClickableText(
                text = annotated,
                style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                onClick = { offset ->
                    annotated.getStringAnnotations(tag = "TIMESTAMP", start = offset, end = offset)
                        .firstOrNull()?.let { ann ->
                            YtMaxFormatters.parseTimestampToMs(ann.item)?.let { ms ->
                                onSeekTo(ms)
                                onDismiss()
                            }
                        }
                    annotated.getStringAnnotations(tag = "URL", start = offset, end = offset)
                        .firstOrNull()?.let { ann ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ann.item)))
                            }
                        }
                }
            )
        }
    }
}

private fun buildClickableDescription(
    raw: String,
    accentColor: androidx.compose.ui.graphics.Color
): AnnotatedString {
    val plain = raw.replace(Regex("<[^>]*>"), " ")
    val tsRegex = Regex("\\b(?:\\d{1,2}:)?\\d{1,2}:\\d{2}\\b")
    val urlRegex = Regex("https?://[^\\s]+")
    return buildAnnotatedString {
        append(plain)
        tsRegex.findAll(plain).forEach { match ->
            addStyle(
                SpanStyle(color = accentColor, fontWeight = FontWeight.SemiBold),
                match.range.first,
                match.range.last + 1
            )
            addStringAnnotation("TIMESTAMP", match.value, match.range.first, match.range.last + 1)
        }
        urlRegex.findAll(plain).forEach { match ->
            addStyle(
                SpanStyle(color = accentColor, textDecoration = TextDecoration.Underline),
                match.range.first,
                match.range.last + 1
            )
            addStringAnnotation("URL", match.value, match.range.first, match.range.last + 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(
    comments: List<CommentItem>,
    isLoading: Boolean,
    error: AppError?,
    sortMode: CommentSortMode,
    hasMore: Boolean,
    onChangeSort: (CommentSortMode) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.player_comments), style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = sortMode == CommentSortMode.TOP,
                        onClick = { onChangeSort(CommentSortMode.TOP) },
                        label = { Text(stringResource(R.string.player_comments_top)) }
                    )
                    FilterChip(
                        selected = sortMode == CommentSortMode.NEWEST,
                        onClick = { onChangeSort(CommentSortMode.NEWEST) },
                        label = { Text(stringResource(R.string.player_comments_newest)) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            when {
                isLoading && comments.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(320.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                error != null && comments.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(320.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ErrorStateView(error = error, onRetry = onRetry)
                    }
                }
                !isLoading && comments.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(280.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateView(
                            icon = IconsaxBroken.Comment,
                            title = "No comments yet",
                            subtitle = "Comments may be disabled or empty for this video."
                        )
                    }
                }
                else -> {
            LazyColumn(modifier = Modifier.fillMaxWidth().height(420.dp)) {
                items(comments.distinctBy { it.id }, key = { it.id }) { comment ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = comment.authorAvatarUrl,
                            contentDescription = comment.author,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(34.dp).clip(CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = comment.author,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = comment.publishedText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (comment.isPinned) {
                                    Icon(
                                        imageVector = IconsaxBroken.Pin,
                                        contentDescription = "Pinned",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = comment.text.replace(Regex("<[^>]*>"), ""),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(IconsaxBroken.Like, null, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = YtMaxFormatters.formatCount(comment.likeCount.toLong()),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                if (comment.replyCount > 0) {
                                    Text(
                                        text = stringResource(R.string.player_replies_count, comment.replyCount),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
                if (hasMore) {
                    item {
                        TextButton(
                            onClick = onLoadMore,
                            enabled = !isLoading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isLoading) "Loading…" else "Load more comments")
                        }
                    }
                }
            }
                }
            }
        }
    }
}
