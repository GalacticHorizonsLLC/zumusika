/*
 * Adapted from Pocket Casts Android (MPL-2.0) for Zunedroid (2026).
 */
package com.galactichorizons.zumusika.podcasts.model

enum class TrimSilenceMode(val label: String, val minSilenceMs: Long, val paddingMs: Long, val threshold: Short) {
    OFF("off", 0L, 0L, 0),
    MILD("mild", 800L, 200L, 220),
    MEDIUM("medium", 550L, 140L, 280),
    MAD_MAX("mad max", 380L, 90L, 380)
}

enum class DownloadStatus {
    NOT_DOWNLOADED,
    QUEUED,
    DOWNLOADING,
    DOWNLOADED,
    FAILED
}

enum class EpisodeFilter(val label: String) {
    UNPLAYED("unplayed"),
    ALL("all"),
    IN_PROGRESS("in progress"),
    DOWNLOADED("downloaded"),
    STARRED("starred"),
    ARCHIVED("archived")
}

data class Podcast(
    val uuid: String,
    val title: String,
    val author: String,
    val description: String,
    val feedUrl: String,
    val artworkUrl: String,
    val category: String = "",
    val isSubscribed: Boolean = true,
    val autoDownload: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val trimSilence: TrimSilenceMode = TrimSilenceMode.OFF,
    val volumeBoost: Boolean = false,
    val startFromSecs: Int = 0,
    val skipLastSecs: Int = 0,
    val lastRefreshedMs: Long = 0L,
    val addedAtMs: Long = System.currentTimeMillis(),
    val unplayedCount: Int = 0,
    val isPinned: Boolean = false
)

data class PodcastEpisode(
    val uuid: String,
    val podcastUuid: String,
    val podcastTitle: String = "",
    val title: String,
    val description: String,
    val audioUrl: String,
    val artworkUrl: String = "",
    val publishedAtMs: Long = 0L,
    val durationMs: Long = 0L,
    val playedUpToMs: Long = 0L,
    val isPlayed: Boolean = false,
    val isStarred: Boolean = false,
    val isArchived: Boolean = false,
    val fileSizeBytes: Long = 0L,
    val localFilePath: String? = null,
    val downloadStatus: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
    val downloadProgress: Float = 0f,
    val chaptersJson: String? = null,
    val lastPlayedMs: Long = 0L
) {
    val isDownloaded: Boolean
        get() = downloadStatus == DownloadStatus.DOWNLOADED && !localFilePath.isNullOrBlank()

    val isInProgress: Boolean
        get() = !isPlayed && playedUpToMs > 5_000L

    val playbackUri: String
        get() = if (isDownloaded && !localFilePath.isNullOrBlank()) "file://$localFilePath" else audioUrl
}

data class PodcastChapter(
    val title: String,
    val startTimeMs: Long,
    val imgUrl: String? = null,
    val url: String? = null
)

data class PodcastBookmark(
    val id: Long = 0L,
    val episodeUuid: String,
    val podcastUuid: String,
    val episodeTitle: String,
    val podcastTitle: String,
    val timeMs: Long,
    val title: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class PodcastSearchResult(
    val uuid: String,
    val title: String,
    val author: String,
    val feedUrl: String,
    val artworkUrl: String,
    val category: String = "",
    val description: String = "",
    val episodeCount: Int = 0
)

data class DownloadProgress(
    val episodeUuid: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val status: DownloadStatus
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}
