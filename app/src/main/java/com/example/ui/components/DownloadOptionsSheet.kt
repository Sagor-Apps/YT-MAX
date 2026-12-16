package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AudioStreamOption
import com.example.domain.model.StreamDetails
import com.example.domain.model.VideoStreamOption
import com.example.ui.icons.IconsaxBroken
import com.example.util.YtMaxFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadOptionsSheet(
    details: StreamDetails,
    onSelectVideo: (VideoStreamOption, AudioStreamOption?) -> Unit,
    onSelectAudioOnly: (AudioStreamOption) -> Unit,
    onDismiss: () -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    val bestAudio = remember(details) {
        details.audioStreams.firstOrNull { it.mimeType.contains("mp4", true) }
            ?: details.audioStreams.firstOrNull()
    }
    val allVideoOptions = remember(details) {
        (details.muxedStreams + details.videoStreams)
            .distinctBy { "${it.height}_${it.fps}_${it.formatName}_${it.isVideoOnly}" }
            .sortedByDescending { it.height }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.downloads_choose_format),
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.height(12.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) {
                    Text(stringResource(R.string.downloads_video_audio))
                }
                SegmentedButton(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) {
                    Text(stringResource(R.string.downloads_audio_only))
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
            ) {
                if (tabIndex == 0) {
                    items(allVideoOptions) { v ->
                        val estBytes = if (v.isVideoOnly && bestAudio != null) {
                            v.approxSizeBytes.coerceAtLeast(0L) + bestAudio.approxSizeBytes.coerceAtLeast(0L)
                        } else {
                            v.approxSizeBytes
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectVideo(v, if (v.isVideoOnly) bestAudio else null)
                                    onDismiss()
                                }
                                .padding(vertical = 12.dp)
                                .testTag("download_quality_${v.itag}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(IconsaxBroken.Download, null, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(
                                        text = "${v.resolution} ${if (v.fps > 30) "${v.fps}fps" else ""} • ${v.formatName}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (v.isVideoOnly) "DASH + MediaMuxer" else "Direct Muxed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (estBytes > 0L) {
                                Text(
                                    text = "~${YtMaxFormatters.formatBytes(estBytes)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                } else {
                    items(details.audioStreams) { a ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectAudioOnly(a)
                                    onDismiss()
                                }
                                .padding(vertical = 12.dp)
                                .testTag("download_audio_${a.itag}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(IconsaxBroken.MusicNote, null, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(
                                        text = "${a.formatName} • ${a.averageBitrate} kbps",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = a.mimeType,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (a.approxSizeBytes > 0L) {
                                Text(
                                    text = "~${YtMaxFormatters.formatBytes(a.approxSizeBytes)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
