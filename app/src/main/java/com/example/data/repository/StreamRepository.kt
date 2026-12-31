package com.example.data.repository

import com.example.data.cache.YtMaxCacheManager
import com.example.data.extractor.ExtractorErrorMapper
import com.example.data.extractor.ExtractorMappers.bestImageUrl
import com.example.data.extractor.ExtractorMappers.toDomain
import com.example.data.extractor.ExtractorProvider
import com.example.data.local.dao.SearchHistoryDao
import com.example.data.local.entity.SearchHistoryEntity
import com.example.data.remote.RydAndDeArrowApi
import com.example.domain.model.AppError
import com.example.domain.model.ChannelDetails
import com.example.domain.model.ChannelTabModel
import com.example.domain.model.ChannelTabType
import com.example.domain.model.CommentItem
import com.example.domain.model.CommentSortMode
import com.example.domain.model.RemotePlaylistDetails
import com.example.domain.model.SearchDurationFilter
import com.example.domain.model.SearchFilterType
import com.example.domain.model.SearchResultItem
import com.example.domain.model.SearchSortFilter
import com.example.domain.model.StreamDetails
import com.example.domain.model.TrendingCategory
import com.example.domain.model.UiResult
import com.example.domain.model.VideoItem
import com.example.util.NetworkMonitor
import com.example.util.YtMaxFormatters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.comments.CommentsInfo
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class PagedResults<T>(
    val items: List<T>,
    val nextPage: Page?
)

@Singleton
class StreamRepository @Inject constructor(
    private val extractorProvider: ExtractorProvider,
    private val cacheManager: YtMaxCacheManager,
    private val rydAndDeArrowApi: RydAndDeArrowApi,
    private val searchHistoryDao: SearchHistoryDao,
    private val networkMonitor: NetworkMonitor
) {

    private val channelTabHandlerCache = ConcurrentHashMap<String, ListLinkHandler>()

    fun updateRegion(languageCode: String, countryCode: String) {
        extractorProvider.updateRegion(languageCode, countryCode)
    }

    suspend fun getTrending(category: TrendingCategory = TrendingCategory.FEATURED): UiResult<List<VideoItem>> =
        withContext(Dispatchers.IO) {
            if (!networkMonitor.isOnlineNow()) {
                return@withContext UiResult.Error(AppError.Network())
            }
            val service = extractorProvider.youtubeService
            if (category == TrendingCategory.FEATURED) {
                val kioskIds = listOf(
                    "trending_music",
                    "trending_gaming",
                    "live",
                    "trending_podcasts_episodes"
                )
                var firstError: Throwable? = null
                val lists = coroutineScope {
                    kioskIds.map { id ->
                        async {
                            try {
                                fetchKioskVideos(service, id)
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (t: Throwable) {
                                if (firstError == null) firstError = t
                                emptyList()
                            }
                        }
                    }.awaitAll()
                }
                val combined = interleaveVideos(lists).distinctBy { it.id }
                if (combined.isNotEmpty()) {
                    return@withContext UiResult.Success(combined)
                }
                // Resilient search fallback if regional kiosks returned empty
                val fallback = try {
                    fetchTrendingFallbackSearch(service, category)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    return@withContext UiResult.Error(ExtractorErrorMapper.map(firstError ?: t))
                }
                return@withContext if (fallback.isNotEmpty()) {
                    UiResult.Success(fallback)
                } else {
                    UiResult.Error(ExtractorErrorMapper.map(firstError ?: IllegalStateException("No videos found")))
                }
            }

            try {
                val items = fetchKioskVideos(service, category.kioskId).distinctBy { it.id }
                if (items.isNotEmpty()) {
                    UiResult.Success(items)
                } else {
                    val fallback = fetchTrendingFallbackSearch(service, category)
                    if (fallback.isNotEmpty()) {
                        UiResult.Success(fallback)
                    } else {
                        UiResult.Error(AppError.ExtractionFailed("No trending videos available"))
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                try {
                    val fallback = fetchTrendingFallbackSearch(service, category)
                    if (fallback.isNotEmpty()) {
                        UiResult.Success(fallback)
                    } else {
                        UiResult.Error(ExtractorErrorMapper.map(t))
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    UiResult.Error(ExtractorErrorMapper.map(t))
                }
            }
        }

    private fun fetchKioskVideos(service: StreamingService, kioskId: String): List<VideoItem> {
        val kioskList = service.kioskList
        val factory = kioskList.getListLinkHandlerFactoryByType(kioskId) ?: return emptyList()
        val handler = factory.fromId(kioskId)
        val info = KioskInfo.getInfo(service, handler.url)
        return info.relatedItems.filterIsInstance<StreamInfoItem>().map { it.toDomain() }
    }

    private fun fetchTrendingFallbackSearch(
        service: StreamingService,
        category: TrendingCategory
    ): List<VideoItem> {
        val query = when (category) {
            TrendingCategory.FEATURED -> "new music gaming highlights"
            TrendingCategory.MUSIC -> "official music video"
            TrendingCategory.GAMING -> "gaming"
            TrendingCategory.MOVIES -> "official movie trailer"
            TrendingCategory.PODCASTS -> "podcast full episode"
            TrendingCategory.LIVE -> "live stream"
        }
        val qHandler = service.searchQHFactory.fromQuery(query, listOf("videos"), "view_count")
        val info = SearchInfo.getInfo(service, qHandler)
        return info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .map { it.toDomain() }
            .distinctBy { it.id }
    }

    private fun interleaveVideos(lists: List<List<VideoItem>>): List<VideoItem> {
        val nonEmpty = lists.filter { it.isNotEmpty() }
        if (nonEmpty.isEmpty()) return emptyList()
        val maxLen = nonEmpty.maxOf { it.size }
        val result = ArrayList<VideoItem>(nonEmpty.sumOf { it.size })
        for (i in 0 until maxLen) {
            for (list in nonEmpty) {
                if (i < list.size) result.add(list[i])
            }
        }
        return result
    }

    suspend fun getSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        if (query.isBlank() || !networkMonitor.isOnlineNow()) return@withContext emptyList()
        runCatching {
            extractorProvider.youtubeService.suggestionExtractor.suggestionList(query)
        }.getOrDefault(emptyList())
    }

    fun observeSearchHistory(): Flow<List<String>> =
        searchHistoryDao.observeHistory().map { list -> list.map { it.query } }

    suspend fun saveSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            searchHistoryDao.insert(SearchHistoryEntity(query = clean))
        }
    }

    suspend fun deleteSearchQuery(query: String) = searchHistoryDao.delete(query)
    suspend fun clearSearchHistory() = searchHistoryDao.clearAll()

    suspend fun search(
        query: String,
        filterType: SearchFilterType,
        sortFilter: SearchSortFilter,
        durationFilter: SearchDurationFilter,
        page: Page? = null
    ): UiResult<PagedResults<SearchResultItem>> = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnlineNow()) {
            return@withContext UiResult.Error(com.example.domain.model.AppError.Network())
        }
        try {
            val service = extractorProvider.youtubeService
            val contentFilters = when (filterType) {
                SearchFilterType.ALL -> listOf("all")
                SearchFilterType.VIDEOS -> listOf("videos")
                SearchFilterType.CHANNELS -> listOf("channels")
                SearchFilterType.PLAYLISTS -> listOf("playlists")
            }
            val sortParam = when (sortFilter) {
                SearchSortFilter.RELEVANCE -> ""
                SearchSortFilter.UPLOAD_DATE -> "upload_date"
                SearchSortFilter.VIEW_COUNT -> "view_count"
                SearchSortFilter.RATING -> "rating"
            }
            val qHandler = service.searchQHFactory.fromQuery(query, contentFilters, sortParam)
            val resultItems: List<SearchResultItem>
            val nextPage: Page?
            if (page == null) {
                val info = SearchInfo.getInfo(service, qHandler)
                resultItems = info.relatedItems.mapNotNull { it.toSearchResultCompat() }
                nextPage = info.nextPage
            } else {
                val more = SearchInfo.getMoreItems(service, qHandler, page)
                resultItems = more.items.mapNotNull { it.toSearchResultCompat() }
                nextPage = more.nextPage
            }

            val filtered = if (durationFilter == SearchDurationFilter.ANY) {
                resultItems
            } else {
                resultItems.filter { item ->
                    if (item !is SearchResultItem.Video) true
                    else when (durationFilter) {
                        SearchDurationFilter.SHORT -> item.item.durationSec in 1..240
                        SearchDurationFilter.MEDIUM -> item.item.durationSec in 241..1200
                        SearchDurationFilter.LONG -> item.item.durationSec > 1200
                        SearchDurationFilter.ANY -> true
                    }
                }
            }
            UiResult.Success(PagedResults(filtered, nextPage))
        } catch (t: Throwable) {
            UiResult.Error(ExtractorErrorMapper.map(t))
        }
    }

    private fun org.schabi.newpipe.extractor.InfoItem.toSearchResultCompat(): SearchResultItem? {
        return when (this) {
            is StreamInfoItem -> SearchResultItem.Video(toDomain())
            is org.schabi.newpipe.extractor.channel.ChannelInfoItem -> SearchResultItem.Channel(toDomain())
            is org.schabi.newpipe.extractor.playlist.PlaylistInfoItem -> SearchResultItem.Playlist(toDomain())
            else -> null
        }
    }

    /**
     * Cache-first StreamDetails resolver:
     * 1. Check Room cached_stream_metadata + SimpleCache; if fully cached or offline, return immediately with ZERO network calls.
     * 2. Otherwise extract via NewPipeExtractor and optionally enrich with RYD & DeArrow.
     */
    suspend fun getStreamDetails(
        videoUrlOrId: String,
        rydEnabled: Boolean,
        deArrowEnabled: Boolean,
        forceRefresh: Boolean = false
    ): UiResult<StreamDetails> = withContext(Dispatchers.IO) {
        val videoId = YtMaxFormatters.extractVideoId(videoUrlOrId)
        val canonicalUrl = YtMaxFormatters.canonicalWatchUrl(videoUrlOrId)

        if (!forceRefresh) {
            val cachedFallback = cacheManager.getCachedStreamDetails(videoId)
            val isOffline = !networkMonitor.isOnlineNow()
            if (cachedFallback != null && (isOffline || cachedFallback.videoStreams.isNotEmpty() || cachedFallback.muxedStreams.isNotEmpty())) {
                // If fully cached or offline, return cache immediately without hitting Extractor
                val cacheStatus = cacheManager.getCacheStatusForVideo(videoId)
                if (isOffline || cacheStatus == com.example.domain.model.CacheStatus.FULL) {
                    return@withContext UiResult.Success(cachedFallback)
                }
            }
        }

        if (!networkMonitor.isOnlineNow()) {
            val offlineFallback = cacheManager.getCachedStreamDetails(videoId)
            return@withContext if (offlineFallback != null) {
                UiResult.Success(offlineFallback)
            } else {
                UiResult.Error(com.example.domain.model.AppError.Network())
            }
        }

        try {
            val streamInfo = StreamInfo.getInfo(extractorProvider.youtubeService, canonicalUrl)
            var details = streamInfo.toDomain()

            coroutineScope {
                val dislikeDeferred = if (rydEnabled) async { rydAndDeArrowApi.fetchDislikeCount(details.videoId) } else null
                val deArrowDeferred = if (deArrowEnabled) async { rydAndDeArrowApi.fetchDeArrow(details.videoId) } else null

                val dislikes = dislikeDeferred?.await()
                val deArrow = deArrowDeferred?.await()
                details = details.copy(
                    dislikeCount = dislikes,
                    title = deArrow?.cleanTitle ?: details.title,
                    thumbnailUrl = deArrow?.cleanThumbnailUrl ?: details.thumbnailUrl
                )
            }
            UiResult.Success(details)
        } catch (t: Throwable) {
            val fallback = cacheManager.getCachedStreamDetails(videoId)
            if (fallback != null) {
                UiResult.Success(fallback)
            } else {
                UiResult.Error(ExtractorErrorMapper.map(t))
            }
        }
    }

    suspend fun getChannelDetails(channelUrl: String): UiResult<ChannelDetails> = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnlineNow()) {
            return@withContext UiResult.Error(AppError.Network())
        }
        try {
            val info = ChannelInfo.getInfo(extractorProvider.youtubeService, channelUrl)
            val tabs = info.tabs.mapNotNull { tabHandler ->
                val filter = tabHandler.contentFilters.firstOrNull().orEmpty()
                val tabType = when {
                    filter.equals(ChannelTabs.VIDEOS, true) -> ChannelTabType.VIDEOS
                    filter.equals(ChannelTabs.SHORTS, true) -> ChannelTabType.SHORTS
                    filter.equals(ChannelTabs.PLAYLISTS, true) -> ChannelTabType.PLAYLISTS
                    filter.equals(ChannelTabs.LIVESTREAMS, true) -> ChannelTabType.LIVESTREAMS
                    else -> null
                } ?: return@mapNotNull null
                channelTabHandlerCache["$channelUrl|${tabType.name}"] = tabHandler
                if (info.url.isNotBlank()) {
                    channelTabHandlerCache["${info.url}|${tabType.name}"] = tabHandler
                }
                ChannelTabModel(
                    id = filter,
                    title = tabType.name.lowercase().replaceFirstChar { it.uppercase() },
                    tabType = tabType,
                    tabUrl = tabHandler.url
                )
            } + ChannelTabModel("about", "About", ChannelTabType.ABOUT, channelUrl)

            UiResult.Success(
                ChannelDetails(
                    url = info.url,
                    name = info.name.orEmpty(),
                    avatarUrl = info.avatars.bestImageUrl(),
                    bannerUrl = info.banners.bestImageUrl(),
                    subscriberCount = info.subscriberCount,
                    description = info.description.orEmpty(),
                    isVerified = info.isVerified,
                    tabs = tabs
                )
            )
        } catch (t: Throwable) {
            UiResult.Error(ExtractorErrorMapper.map(t))
        }
    }

    suspend fun getChannelTabItems(
        channelUrl: String,
        tabType: ChannelTabType,
        page: Page? = null
    ): UiResult<PagedResults<SearchResultItem>> = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnlineNow()) {
            return@withContext UiResult.Error(AppError.Network())
        }
        if (tabType == ChannelTabType.ABOUT) {
            return@withContext UiResult.Success(PagedResults(emptyList(), null))
        }
        try {
            val service = extractorProvider.youtubeService
            val cacheKey = "$channelUrl|${tabType.name}"
            var tabHandler = channelTabHandlerCache[cacheKey]

            if (tabHandler == null) {
                val channelInfo = ChannelInfo.getInfo(service, channelUrl)
                val targetFilter = when (tabType) {
                    ChannelTabType.VIDEOS -> ChannelTabs.VIDEOS
                    ChannelTabType.SHORTS -> ChannelTabs.SHORTS
                    ChannelTabType.PLAYLISTS -> ChannelTabs.PLAYLISTS
                    ChannelTabType.LIVESTREAMS -> ChannelTabs.LIVESTREAMS
                    ChannelTabType.ABOUT -> ""
                }
                channelInfo.tabs.forEach { handler ->
                    val f = handler.contentFilters.firstOrNull().orEmpty()
                    val t = when {
                        f.equals(ChannelTabs.VIDEOS, true) -> ChannelTabType.VIDEOS
                        f.equals(ChannelTabs.SHORTS, true) -> ChannelTabType.SHORTS
                        f.equals(ChannelTabs.PLAYLISTS, true) -> ChannelTabType.PLAYLISTS
                        f.equals(ChannelTabs.LIVESTREAMS, true) -> ChannelTabType.LIVESTREAMS
                        else -> null
                    }
                    if (t != null) {
                        channelTabHandlerCache["$channelUrl|${t.name}"] = handler
                    }
                }
                tabHandler = channelInfo.tabs.firstOrNull { handler ->
                    handler.contentFilters.any { it.equals(targetFilter, ignoreCase = true) }
                } ?: channelInfo.tabs.firstOrNull()
                    ?: return@withContext UiResult.Success(PagedResults(emptyList(), null))
                channelTabHandlerCache[cacheKey] = tabHandler
            }

            if (page == null) {
                val tabInfo = ChannelTabInfo.getInfo(service, tabHandler)
                UiResult.Success(PagedResults(tabInfo.relatedItems.mapNotNull { it.toSearchResultCompat() }, tabInfo.nextPage))
            } else {
                val more = ChannelTabInfo.getMoreItems(service, tabHandler, page)
                UiResult.Success(PagedResults(more.items.mapNotNull { it.toSearchResultCompat() }, more.nextPage))
            }
        } catch (t: Throwable) {
            UiResult.Error(ExtractorErrorMapper.map(t))
        }
    }

    suspend fun getRemotePlaylist(playlistUrl: String): UiResult<RemotePlaylistDetails> = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnlineNow()) {
            return@withContext UiResult.Error(AppError.Network())
        }
        try {
            val service = extractorProvider.youtubeService
            val info = PlaylistInfo.getInfo(service, playlistUrl)
            val allItems = mutableListOf<VideoItem>()
            allItems += info.relatedItems.filterIsInstance<StreamInfoItem>().map { it.toDomain() }

            // Pull up to 3 pages (~300 items) on initial import for speed & completeness
            var next = info.nextPage
            var pagesLoaded = 0
            while (next != null && pagesLoaded < 3) {
                val more = PlaylistInfo.getMoreItems(service, playlistUrl, next)
                allItems += more.items.filterIsInstance<StreamInfoItem>().map { it.toDomain() }
                next = more.nextPage
                pagesLoaded++
            }
            UiResult.Success(
                RemotePlaylistDetails(
                    url = info.url,
                    name = info.name.orEmpty(),
                    uploaderName = info.uploaderName.orEmpty(),
                    thumbnailUrl = info.thumbnails.bestImageUrl(),
                    description = info.description?.content.orEmpty(),
                    videoCount = info.streamCount,
                    items = allItems.distinctBy { it.id }
                )
            )
        } catch (t: Throwable) {
            UiResult.Error(ExtractorErrorMapper.map(t))
        }
    }

    suspend fun getComments(
        videoUrl: String,
        sortMode: CommentSortMode,
        page: Page? = null
    ): UiResult<PagedResults<CommentItem>> = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnlineNow()) {
            return@withContext UiResult.Error(AppError.Network())
        }
        try {
            val service = extractorProvider.youtubeService
            val canonicalUrl = YtMaxFormatters.canonicalWatchUrl(videoUrl)
            val items: List<CommentsInfoItem>
            val nextPage: Page?
            if (page == null) {
                val commentsInfo = CommentsInfo.getInfo(service, canonicalUrl)
                items = commentsInfo.relatedItems
                nextPage = commentsInfo.nextPage
            } else {
                val more = CommentsInfo.getMoreItems(service, canonicalUrl, page)
                items = more.items
                nextPage = more.nextPage
            }
            val mapped = items.map { it.toDomain() }.distinctBy { it.id }
            val sorted = when (sortMode) {
                CommentSortMode.TOP -> mapped
                CommentSortMode.NEWEST -> mapped.reversed()
            }
            UiResult.Success(PagedResults(sorted, nextPage))
        } catch (t: Throwable) {
            UiResult.Error(ExtractorErrorMapper.map(t))
        }
    }
}
