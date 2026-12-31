package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.dao.CachedStreamDao
import com.example.data.local.dao.DownloadDao
import com.example.data.local.dao.PlaylistDao
import com.example.data.local.dao.SearchHistoryDao
import com.example.data.local.dao.SponsorBlockDao
import com.example.data.local.dao.SubscriptionDao
import com.example.data.local.dao.WatchHistoryDao
import com.example.data.local.db.YtMaxDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModules {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = true
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val dispatcher = Dispatcher().apply {
            maxRequests = 48
            maxRequestsPerHost = 16
        }
        return OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): YtMaxDatabase {
        return Room.databaseBuilder(
            context,
            YtMaxDatabase::class.java,
            YtMaxDatabase.DB_NAME
        )
            .addMigrations(*YtMaxDatabase.ALL_MIGRATIONS)
            .build()
    }

    @Provides
    fun providePlaylistDao(db: YtMaxDatabase): PlaylistDao = db.playlistDao()

    @Provides
    fun provideSubscriptionDao(db: YtMaxDatabase): SubscriptionDao = db.subscriptionDao()

    @Provides
    fun provideWatchHistoryDao(db: YtMaxDatabase): WatchHistoryDao = db.watchHistoryDao()

    @Provides
    fun provideDownloadDao(db: YtMaxDatabase): DownloadDao = db.downloadDao()

    @Provides
    fun provideCachedStreamDao(db: YtMaxDatabase): CachedStreamDao = db.cachedStreamDao()

    @Provides
    fun provideSponsorBlockDao(db: YtMaxDatabase): SponsorBlockDao = db.sponsorBlockDao()

    @Provides
    fun provideSearchHistoryDao(db: YtMaxDatabase): SearchHistoryDao = db.searchHistoryDao()
}
