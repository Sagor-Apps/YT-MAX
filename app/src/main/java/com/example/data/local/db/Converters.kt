package com.example.data.local.db

import androidx.room.TypeConverter
import com.example.domain.model.DownloadStatus
import com.example.domain.model.PlaylistSortMode

class Converters {
    @TypeConverter
    fun fromDownloadStatus(status: DownloadStatus): String = status.name

    @TypeConverter
    fun toDownloadStatus(value: String): DownloadStatus =
        runCatching { DownloadStatus.valueOf(value) }.getOrDefault(DownloadStatus.FAILED)

    @TypeConverter
    fun fromPlaylistSortMode(mode: PlaylistSortMode): String = mode.name

    @TypeConverter
    fun toPlaylistSortMode(value: String): PlaylistSortMode =
        runCatching { PlaylistSortMode.valueOf(value) }.getOrDefault(PlaylistSortMode.MANUAL)
}
