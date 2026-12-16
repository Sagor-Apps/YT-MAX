package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.ChannelGroupEntity
import com.example.data.local.entity.SubscriptionEntity
import com.example.data.local.entity.SubscriptionFeedEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY hasNewVideos DESC, name ASC")
    fun observeSubscriptions(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions")
    suspend fun getSubscriptionsSync(): List<SubscriptionEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM subscriptions WHERE channelUrl = :channelUrl)")
    fun observeIsSubscribed(channelUrl: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubscription(subscription: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE channelUrl = :channelUrl")
    suspend fun deleteSubscription(channelUrl: String)

    @Query("UPDATE subscriptions SET groupId = :groupId WHERE channelUrl = :channelUrl")
    suspend fun assignGroup(channelUrl: String, groupId: Long?)

    @Query("UPDATE subscriptions SET hasNewVideos = :hasNew, latestVideoId = :latestVideoId, lastCheckedAt = :checkedAt WHERE channelUrl = :channelUrl")
    suspend fun updateCheckStatus(channelUrl: String, hasNew: Boolean, latestVideoId: String?, checkedAt: Long)

    @Query("UPDATE subscriptions SET hasNewVideos = 0")
    suspend fun clearAllNewBadges()

    @Query("SELECT * FROM channel_groups ORDER BY name ASC")
    fun observeGroups(): Flow<List<ChannelGroupEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: ChannelGroupEntity): Long

    @Query("DELETE FROM channel_groups WHERE id = :groupId")
    suspend fun deleteGroup(groupId: Long)

    @Query("UPDATE subscriptions SET groupId = NULL WHERE groupId = :groupId")
    suspend fun clearGroupAssignments(groupId: Long)

    @Query("SELECT * FROM subscription_feed_items ORDER BY publishedOrder DESC LIMIT 120")
    fun observeFeedItems(): Flow<List<SubscriptionFeedEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFeedItems(items: List<SubscriptionFeedEntity>)

    @Query("DELETE FROM subscription_feed_items WHERE channelUrl = :channelUrl")
    suspend fun deleteFeedForChannel(channelUrl: String)
}
