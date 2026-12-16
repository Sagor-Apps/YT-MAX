package com.example.data.download

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.repository.LibraryRepository
import com.example.util.NetworkMonitor
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SubscriptionRefreshWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted params: WorkerParameters,
    private val libraryRepository: LibraryRepository,
    private val networkMonitor: NetworkMonitor
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!networkMonitor.isOnlineNow()) return Result.retry()
        return try {
            val newChannels = libraryRepository.refreshSubscriptionFeed()
            if (newChannels > 0) {
                val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle("New videos from subscriptions")
                    .setContentText("$newChannels subscribed channel(s) posted new videos.")
                    .setAutoCancel(true)
                    .build()
                runCatching {
                    NotificationManagerCompat.from(appContext).notify(3001, notification)
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "ytmax_subscription_refresh"
        const val CHANNEL_ID = "ytmax_subscriptions_channel"
    }
}
