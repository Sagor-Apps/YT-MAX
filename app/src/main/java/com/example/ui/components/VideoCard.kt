package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.CacheStatus
import com.example.domain.model.VideoItem
import com.example.ui.icons.IconsaxBroken
import com.example.ui.theme.StatusCachedFull
import com.example.ui.theme.StatusCachedPartial
import com.example.ui.theme.StatusSuccess
import com.example.util.YtMaxFormatters

@Composable
fun VideoCard(
    video: VideoItem,
    onClick: () -> Unit,
    onChannelClick: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onWatchLater: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onCopyLink: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    var menuExpanded by remember { mutableStateOf(false) }

    if (compact) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("video_card_${video.id}"),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(152.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                AsyncImage(
                    model = video.displayThumbnail,
                    contentDescription = video.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                ThumbnailBadgesOverlay(video = video, modifier = Modifier.matchParentSize())
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildMetaText(video),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("video_more_${video.id}")
                ) {
                    Icon(
                        imageVector = IconsaxBroken.More,
                        contentDescription = stringResource(R.string.action_more),
                        modifier = Modifier.size(20.dp)
                    )
                }
                VideoActionsMenu(
                    expanded = menuExpanded,
                    onDismiss = { menuExpanded = false },
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylist = onAddToPlaylist,
                    onWatchLater = onWatchLater,
                    onDownload = onDownload,
                    onShare = onShare,
                    onCopyLink = onCopyLink
                )
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .padding(bottom = 14.dp)
                .testTag("video_card_${video.id}")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                AsyncImage(
                    model = video.displayThumbnail,
                    contentDescription = video.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                ThumbnailBadgesOverlay(video = video, modifier = Modifier.matchParentSize())
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (video.channelAvatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = video.channelAvatarUrl,
                        contentDescription = video.channelName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable(enabled = onChannelClick != null) { onChannelClick?.invoke() }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable(enabled = onChannelClick != null) { onChannelClick?.invoke() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = IconsaxBroken.User,
                            contentDescription = video.channelName,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = buildMetaText(video),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("video_more_${video.id}")
                    ) {
                        Icon(
                            imageVector = IconsaxBroken.More,
                            contentDescription = stringResource(R.string.action_more),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    VideoActionsMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onAddToPlaylist = onAddToPlaylist,
                        onWatchLater = onWatchLater,
                        onDownload = onDownload,
                        onShare = onShare,
                        onCopyLink = onCopyLink
                    )
                }
            }
        }
    }
}

@Composable
private fun ThumbnailBadgesOverlay(video: VideoItem, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        // Offline / Cache status badge (top-left)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (video.isDownloaded) {
                Surface(
                    color = StatusSuccess.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = IconsaxBroken.TickCircle,
                            contentDescription = stringResource(R.string.badge_downloaded),
                            tint = Color.Black,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = stringResource(R.string.badge_downloaded),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black
                        )
                    }
                }
            } else if (video.cacheStatus != CacheStatus.NONE) {
                val isFull = video.cacheStatus == CacheStatus.FULL
                val bg = if (isFull) StatusCachedFull else StatusCachedPartial
                val label = if (isFull) R.string.badge_fully_cached else R.string.badge_partially_cached
                Surface(
                    color = bg.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = IconsaxBroken.FlashCache,
                            contentDescription = stringResource(label),
                            tint = Color.Black,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = stringResource(label),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black
                        )
                    }
                }
            }
        }

        // Duration or LIVE badge (bottom-right)
        Surface(
            color = if (video.isLive) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.78f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        ) {
            Text(
                text = if (video.isLive) "LIVE" else YtMaxFormatters.formatDuration(video.durationSec),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        // Watched progress indicator bar
        if (video.watchedProgress > 0.02f) {
            LinearProgressIndicator(
                progress = { video.watchedProgress },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Black.copy(alpha = 0.4f)
            )
        }
    }
}

@Composable
private fun VideoActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: (() -> Unit)?,
    onAddToQueue: (() -> Unit)?,
    onAddToPlaylist: (() -> Unit)?,
    onWatchLater: (() -> Unit)?,
    onDownload: (() -> Unit)?,
    onShare: (() -> Unit)?,
    onCopyLink: (() -> Unit)?
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (onPlayNext != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_play_next)) },
                leadingIcon = { Icon(IconsaxBroken.Next, null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onPlayNext() }
            )
        }
        if (onAddToQueue != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_add_to_queue)) },
                leadingIcon = { Icon(IconsaxBroken.Queue, null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onAddToQueue() }
            )
        }
        if (onWatchLater != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_watch_later)) },
                leadingIcon = { Icon(IconsaxBroken.Bookmark, null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onWatchLater() }
            )
        }
        if (onAddToPlaylist != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_add_to_playlist)) },
                leadingIcon = { Icon(IconsaxBroken.PlaylistAdd, null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onAddToPlaylist() }
            )
        }
        if (onDownload != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_download)) },
                leadingIcon = { Icon(IconsaxBroken.Download, null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onDownload() }
            )
        }
        if (onShare != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_share)) },
                leadingIcon = { Icon(IconsaxBroken.Share, null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onShare() }
            )
        }
        if (onCopyLink != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_copy_link)) },
                leadingIcon = { Icon(IconsaxBroken.Copy, null, modifier = Modifier.size(18.dp)) },
                onClick = { onDismiss(); onCopyLink() }
            )
        }
    }
}

private fun buildMetaText(video: VideoItem): String {
    val parts = mutableListOf<String>()
    if (video.channelName.isNotBlank()) parts += video.channelName
    if (video.viewCount >= 0L) parts += "${YtMaxFormatters.formatCount(video.viewCount)} views"
    if (video.uploadedText.isNotBlank()) parts += video.uploadedText
    return parts.joinToString(" • ")
}
