package com.example.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.CachedStreamDao
import com.example.data.local.dao.DownloadDao
import com.example.data.local.dao.PlaylistDao
import com.example.data.local.dao.SearchHistoryDao
import com.example.data.local.dao.SponsorBlockDao
import com.example.data.local.dao.SubscriptionDao
import com.example.data.local.dao.WatchHistoryDao
import com.example.data.local.entity.CachedStreamEntity
import com.example.data.local.entity.ChannelGroupEntity
import com.example.data.local.entity.DownloadEntity
import com.example.data.local.entity.PlaylistEntity
import com.example.data.local.entity.PlaylistFolderEntity
import com.example.data.local.entity.PlaylistItemEntity
import com.example.data.local.entity.SearchHistoryEntity
import com.example.data.local.entity.SponsorBlockSegmentEntity
import com.example.data.local.entity.SubscriptionEntity
import com.example.data.local.entity.SubscriptionFeedEntity
import com.example.data.local.entity.WatchHistoryEntity

@Database(
    entities = [
        PlaylistFolderEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        ChannelGroupEntity::class,
        SubscriptionEntity::class,
        SubscriptionFeedEntity::class,
        WatchHistoryEntity::class,
        DownloadEntity::class,
        CachedStreamEntity::class,
        SponsorBlockSegmentEntity::class,
        SearchHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class YtMaxDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun cachedStreamDao(): CachedStreamDao
    abstract fun sponsorBlockDao(): SponsorBlockDao
    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        const val DB_NAME = "yt_max_database.db"

        /**
         * Explicit forward migration template so future schema increments preserve user playlists,
         * subscriptions, downloads, and watch history without destructive wipes.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Placeholder for v2 schema additions (e.g., ALTER TABLE ... ADD COLUMN ...)
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)
    }
}
