/*
 * Adapted from Pocket Casts Android (MPL-2.0) for Zunedroid (2026).
 */
package com.galactichorizons.zumusika.podcasts.repository

import android.content.Context
import com.galactichorizons.zumusika.podcasts.data.BookmarkEntity
import com.galactichorizons.zumusika.podcasts.data.EpisodeEntity
import com.galactichorizons.zumusika.podcasts.data.PodcastDao
import com.galactichorizons.zumusika.podcasts.data.PodcastDatabase
import com.galactichorizons.zumusika.podcasts.data.PodcastEntity
import com.galactichorizons.zumusika.podcasts.data.UpNextEntity
import com.galactichorizons.zumusika.podcasts.download.EpisodeDownloader
import com.galactichorizons.zumusika.podcasts.model.DownloadProgress
import com.galactichorizons.zumusika.podcasts.model.DownloadStatus
import com.galactichorizons.zumusika.podcasts.model.Podcast
import com.galactichorizons.zumusika.podcasts.model.PodcastBookmark
import com.galactichorizons.zumusika.podcasts.model.PodcastEpisode
import com.galactichorizons.zumusika.podcasts.model.PodcastSearchResult
import com.galactichorizons.zumusika.podcasts.model.TrimSilenceMode
import com.galactichorizons.zumusika.podcasts.network.OpmlHelper
import com.galactichorizons.zumusika.podcasts.network.PodcastDirectoryClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class PodcastRepository(
    context: Context,
    val preferences: PodcastPreferences = PodcastPreferences(context),
    private val dao: PodcastDao = PodcastDatabase.get(context).podcastDao(),
    private val directoryClient: PodcastDirectoryClient = PodcastDirectoryClient(),
    val downloader: EpisodeDownloader = EpisodeDownloader(context, dao)
) {
    val downloadProgress: StateFlow<Map<String, DownloadProgress>> = downloader.progress

    val subscribedPodcasts: Flow<List<Podcast>> = combine(
        dao.observeSubscribedPodcasts(),
        dao.observeAllEpisodes()
    ) { podcasts, episodes ->
        val unplayedCounts = episodes.filter { !it.isPlayed && !it.isArchived }
            .groupingBy { it.podcastUuid }
            .eachCount()
        podcasts.map { it.toModel(unplayedCounts[it.uuid] ?: 0) }
    }

    val allEpisodes: Flow<List<PodcastEpisode>> = combine(
        dao.observeAllEpisodes(),
        dao.observeSubscribedPodcasts(),
        downloadProgress
    ) { episodes, podcasts, progress ->
        val podcastMap = podcasts.associateBy { it.uuid }
        episodes.filter { podcastMap.containsKey(it.podcastUuid) }.map { entity ->
            val prog = progress[entity.uuid]
            entity.toModel(
                podcastTitle = podcastMap[entity.podcastUuid]?.title ?: "",
                podcastArtwork = podcastMap[entity.podcastUuid]?.artworkUrl ?: "",
                liveProgress = prog
            )
        }
    }

    val downloadedEpisodes: Flow<List<PodcastEpisode>> = combine(
        dao.observeDownloadedEpisodes(),
        dao.observeSubscribedPodcasts()
    ) { episodes, podcasts ->
        val podcastMap = podcasts.associateBy { it.uuid }
        episodes.map { it.toModel(podcastMap[it.podcastUuid]?.title ?: "", podcastMap[it.podcastUuid]?.artworkUrl ?: "") }
    }

    val recentEpisodes: Flow<List<PodcastEpisode>> = combine(
        dao.observeRecentEpisodes(),
        dao.observeSubscribedPodcasts()
    ) { episodes, podcasts ->
        val podcastMap = podcasts.associateBy { it.uuid }
        episodes.map { it.toModel(podcastMap[it.podcastUuid]?.title ?: "", podcastMap[it.podcastUuid]?.artworkUrl ?: "") }
    }

    val upNextEpisodes: Flow<List<PodcastEpisode>> = combine(
        dao.observeUpNext(),
        dao.observeAllEpisodes(),
        dao.observeSubscribedPodcasts(),
        downloadProgress
    ) { queue, episodes, podcasts, progress ->
        val epMap = episodes.associateBy { it.uuid }
        val podMap = podcasts.associateBy { it.uuid }
        queue.mapNotNull { entry ->
            val ep = epMap[entry.episodeUuid] ?: return@mapNotNull null
            ep.toModel(
                podcastTitle = podMap[ep.podcastUuid]?.title ?: "",
                podcastArtwork = podMap[ep.podcastUuid]?.artworkUrl ?: "",
                liveProgress = progress[ep.uuid]
            )
        }
    }

    val bookmarks: Flow<List<PodcastBookmark>> = combine(
        dao.observeAllBookmarks(),
        dao.observeAllEpisodes(),
        dao.observeSubscribedPodcasts()
    ) { list, episodes, podcasts ->
        val epMap = episodes.associateBy { it.uuid }
        val podMap = podcasts.associateBy { it.uuid }
        list.map { b ->
            PodcastBookmark(
                id = b.id,
                episodeUuid = b.episodeUuid,
                podcastUuid = b.podcastUuid,
                episodeTitle = epMap[b.episodeUuid]?.title ?: "episode",
                podcastTitle = podMap[b.podcastUuid]?.title ?: "podcast",
                timeMs = b.timeMs,
                title = b.title,
                createdAtMs = b.createdAtMs
            )
        }
    }

    fun observeEpisodesForPodcast(podcastUuid: String): Flow<List<PodcastEpisode>> = combine(
        dao.observeEpisodesForPodcast(podcastUuid),
        dao.observeSubscribedPodcasts(),
        downloadProgress
    ) { episodes, podcasts, progress ->
        val pod = podcasts.firstOrNull { it.uuid == podcastUuid }
        episodes.map {
            it.toModel(
                podcastTitle = pod?.title ?: "",
                podcastArtwork = pod?.artworkUrl ?: "",
                liveProgress = progress[it.uuid]
            )
        }
    }

    fun observeBookmarksForEpisode(episodeUuid: String): Flow<List<PodcastBookmark>> = combine(
        dao.observeBookmarksForEpisode(episodeUuid),
        dao.observeAllEpisodes(),
        dao.observeSubscribedPodcasts()
    ) { list, episodes, podcasts ->
        val ep = episodes.firstOrNull { it.uuid == episodeUuid }
        val pod = podcasts.firstOrNull { it.uuid == ep?.podcastUuid }
        list.map { b ->
            PodcastBookmark(
                id = b.id,
                episodeUuid = b.episodeUuid,
                podcastUuid = b.podcastUuid,
                episodeTitle = ep?.title ?: "",
                podcastTitle = pod?.title ?: "",
                timeMs = b.timeMs,
                title = b.title,
                createdAtMs = b.createdAtMs
            )
        }
    }

    suspend fun searchDirectory(query: String): List<PodcastSearchResult> =
        directoryClient.searchPodcasts(query)

    suspend fun fetchTopCharts(): List<PodcastSearchResult> =
        directoryClient.fetchTopCharts()

    suspend fun subscribeByFeedUrl(feedUrl: String): Podcast? = withContext(Dispatchers.IO) {
        val parsed = directoryClient.fetchFeed(feedUrl) ?: return@withContext null
        val existing = dao.getPodcast(parsed.podcast.uuid)
        val podcastEntity = parsed.podcast.toEntity().copy(
            isSubscribed = true,
            autoDownload = existing?.autoDownload ?: false,
            playbackSpeed = existing?.playbackSpeed ?: preferences.defaultSpeed.value,
            trimSilenceOrdinal = existing?.trimSilenceOrdinal ?: preferences.defaultTrimSilence.value.ordinal,
            volumeBoost = existing?.volumeBoost ?: preferences.volumeBoost.value,
            isPinned = existing?.isPinned ?: false,
            addedAtMs = existing?.addedAtMs ?: System.currentTimeMillis()
        )
        dao.upsertPodcast(podcastEntity)
        dao.insertEpisodesIgnore(parsed.episodes.map { it.toEntity() })
        podcastEntity.toModel(parsed.episodes.size)
    }

    suspend fun refreshPodcast(podcastUuid: String): Int = withContext(Dispatchers.IO) {
        val pod = dao.getPodcast(podcastUuid) ?: return@withContext 0
        val parsed = directoryClient.fetchFeed(pod.feedUrl) ?: return@withContext 0
        val before = dao.getEpisodesForPodcast(podcastUuid).map { it.uuid }.toSet()
        val entities = parsed.episodes.map { it.toEntity() }
        dao.insertEpisodesIgnore(entities)
        dao.updateLastRefreshed(podcastUuid, System.currentTimeMillis())
        val newCount = parsed.episodes.count { it.uuid !in before }
        if (pod.autoDownload && newCount > 0) {
            parsed.episodes.filter { it.uuid !in before }.take(2).forEach { ep ->
                downloader.enqueueDownload(ep)
            }
        }
        newCount
    }

    suspend fun refreshAllPodcasts(): Int = withContext(Dispatchers.IO) {
        var totalNew = 0
        dao.getSubscribedPodcasts().forEach { pod ->
            totalNew += refreshPodcast(pod.uuid)
        }
        totalNew
    }

    suspend fun unsubscribe(podcastUuid: String) = withContext(Dispatchers.IO) {
        dao.unsubscribePodcast(podcastUuid)
        dao.deleteNonDownloadedEpisodesForPodcast(podcastUuid)
    }

    suspend fun getPodcast(uuid: String): Podcast? = withContext(Dispatchers.IO) {
        dao.getPodcast(uuid)?.toModel(0)
    }

    suspend fun getEpisode(uuid: String): PodcastEpisode? = withContext(Dispatchers.IO) {
        val ep = dao.getEpisode(uuid) ?: return@withContext null
        val pod = dao.getPodcast(ep.podcastUuid)
        ep.toModel(pod?.title ?: "", pod?.artworkUrl ?: "")
    }

    suspend fun setPodcastPinned(uuid: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        dao.setPodcastPinned(uuid, pinned)
    }

    suspend fun setAutoDownload(uuid: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        dao.setAutoDownload(uuid, enabled)
    }

    suspend fun updatePodcastEffects(
        uuid: String,
        speed: Float,
        trimSilence: TrimSilenceMode,
        volumeBoost: Boolean
    ) = withContext(Dispatchers.IO) {
        dao.updatePodcastEffects(uuid, speed, trimSilence.ordinal, volumeBoost)
    }

    suspend fun updateEpisodeProgress(uuid: String, posMs: Long, durationMs: Long) = withContext(Dispatchers.IO) {
        val played = durationMs > 30_000L && posMs >= (durationMs - 15_000L)
        dao.updateProgress(uuid, posMs.coerceAtLeast(0L), System.currentTimeMillis(), played)
    }

    suspend fun setEpisodePlayed(uuid: String, played: Boolean) = withContext(Dispatchers.IO) {
        dao.setPlayed(uuid, played)
    }

    suspend fun setEpisodesPlayed(uuids: Collection<String>, played: Boolean) = withContext(Dispatchers.IO) {
        if (uuids.isEmpty()) return@withContext
        // SQLite parameter limit safety: chunk large selections
        uuids.toList().chunked(500).forEach { chunk ->
            dao.setPlayedBatch(chunk, played)
        }
    }

    fun getPodcastDao(): PodcastDao = dao

    suspend fun setEpisodeStarred(uuid: String, starred: Boolean) = withContext(Dispatchers.IO) {
        dao.setStarred(uuid, starred)
    }

    suspend fun setEpisodeArchived(uuid: String, archived: Boolean) = withContext(Dispatchers.IO) {
        dao.setArchived(uuid, archived)
    }

    suspend fun addToUpNext(episodeUuid: String) = withContext(Dispatchers.IO) {
        val pos = dao.nextUpNextPosition()
        dao.upsertUpNext(UpNextEntity(episodeUuid = episodeUuid, position = pos))
    }

    suspend fun removeFromUpNext(episodeUuid: String) = withContext(Dispatchers.IO) {
        dao.removeFromUpNext(episodeUuid)
    }

    suspend fun clearUpNext() = withContext(Dispatchers.IO) {
        dao.clearUpNext()
    }

    suspend fun addBookmark(episode: PodcastEpisode, timeMs: Long, title: String) = withContext(Dispatchers.IO) {
        dao.insertBookmark(
            BookmarkEntity(
                episodeUuid = episode.uuid,
                podcastUuid = episode.podcastUuid,
                timeMs = timeMs.coerceAtLeast(0L),
                title = title.trim().ifBlank { "bookmark" }
            )
        )
    }

    suspend fun deleteBookmark(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteBookmark(id)
    }

    suspend fun importOpml(
        opmlXml: String,
        onProgress: ((done: Int, total: Int, imported: Int) -> Unit)? = null
    ): Int = withContext(Dispatchers.IO) {
        val urls = OpmlHelper.parseFeedUrls(opmlXml)
        var imported = 0
        urls.forEachIndexed { idx, url ->
            if (subscribeByFeedUrl(url) != null) imported++
            onProgress?.invoke(idx + 1, urls.size, imported)
        }
        imported
    }

    suspend fun exportOpml(): String = withContext(Dispatchers.IO) {
        val pods = dao.getSubscribedPodcasts().map { it.toModel(0) }
        OpmlHelper.exportOpml(pods)
    }

    private fun PodcastEntity.toModel(unplayedCount: Int) = Podcast(
        uuid = uuid,
        title = title,
        author = author,
        description = description,
        feedUrl = feedUrl,
        artworkUrl = artworkUrl,
        category = category,
        isSubscribed = isSubscribed,
        autoDownload = autoDownload,
        playbackSpeed = playbackSpeed,
        trimSilence = TrimSilenceMode.entries.getOrElse(trimSilenceOrdinal) { TrimSilenceMode.OFF },
        volumeBoost = volumeBoost,
        startFromSecs = startFromSecs,
        skipLastSecs = skipLastSecs,
        lastRefreshedMs = lastRefreshedMs,
        addedAtMs = addedAtMs,
        unplayedCount = unplayedCount,
        isPinned = isPinned
    )

    private fun Podcast.toEntity() = PodcastEntity(
        uuid = uuid,
        title = title,
        author = author,
        description = description,
        feedUrl = feedUrl,
        artworkUrl = artworkUrl,
        category = category,
        isSubscribed = isSubscribed,
        autoDownload = autoDownload,
        playbackSpeed = playbackSpeed,
        trimSilenceOrdinal = trimSilence.ordinal,
        volumeBoost = volumeBoost,
        startFromSecs = startFromSecs,
        skipLastSecs = skipLastSecs,
        lastRefreshedMs = lastRefreshedMs,
        addedAtMs = addedAtMs,
        isPinned = isPinned
    )

    private fun EpisodeEntity.toModel(
        podcastTitle: String,
        podcastArtwork: String,
        liveProgress: DownloadProgress? = null
    ): PodcastEpisode {
        val status = liveProgress?.status ?: DownloadStatus.entries.getOrElse(downloadStatus) { DownloadStatus.NOT_DOWNLOADED }
        return PodcastEpisode(
            uuid = uuid,
            podcastUuid = podcastUuid,
            podcastTitle = podcastTitle,
            title = title,
            description = description,
            audioUrl = audioUrl,
            artworkUrl = artworkUrl.ifBlank { podcastArtwork },
            publishedAtMs = publishedAtMs,
            durationMs = durationMs,
            playedUpToMs = playedUpToMs,
            isPlayed = isPlayed,
            isStarred = isStarred,
            isArchived = isArchived,
            fileSizeBytes = fileSizeBytes,
            localFilePath = localFilePath,
            downloadStatus = status,
            downloadProgress = liveProgress?.fraction ?: if (status == DownloadStatus.DOWNLOADED) 1f else 0f,
            chaptersJson = chaptersJson,
            lastPlayedMs = lastPlayedMs
        )
    }

    private fun PodcastEpisode.toEntity() = EpisodeEntity(
        uuid = uuid,
        podcastUuid = podcastUuid,
        title = title,
        description = description,
        audioUrl = audioUrl,
        artworkUrl = artworkUrl,
        publishedAtMs = publishedAtMs,
        durationMs = durationMs,
        playedUpToMs = playedUpToMs,
        isPlayed = isPlayed,
        isStarred = isStarred,
        isArchived = isArchived,
        fileSizeBytes = fileSizeBytes,
        localFilePath = localFilePath,
        downloadStatus = downloadStatus.ordinal,
        chaptersJson = chaptersJson,
        lastPlayedMs = lastPlayedMs
    )
}
