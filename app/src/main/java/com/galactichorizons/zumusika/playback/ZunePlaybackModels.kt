package com.galactichorizons.zumusika.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.galactichorizons.zumusika.music.model.Song
import com.galactichorizons.zumusika.podcasts.model.PodcastEpisode
import com.galactichorizons.zumusika.podcasts.model.TrimSilenceMode

enum class ZuneMediaKind {
    MUSIC,
    PODCAST
}

enum class ZuneRepeatMode {
    OFF,
    ALL,
    ONE
}

data class ZuneMediaItem(
    val id: String,
    val kind: ZuneMediaKind,
    val title: String,
    val artist: String,
    val album: String,
    val uri: String,
    val artworkUri: String = "",
    val durationMs: Long = 0L,
    val songId: Long = -1L,
    val episodeUuid: String? = null,
    val podcastUuid: String? = null,
    val startPositionMs: Long = 0L
) {
    val isPodcast: Boolean get() = kind == ZuneMediaKind.PODCAST

    fun toMedia3Item(): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_KIND, kind.name)
            putLong(EXTRA_SONG_ID, songId)
            putLong(EXTRA_DURATION_MS, durationMs)
            putLong(EXTRA_START_POS_MS, startPositionMs)
            episodeUuid?.let { putString(EXTRA_EPISODE_UUID, it) }
            podcastUuid?.let { putString(EXTRA_PODCAST_UUID, it) }
            putString(EXTRA_ARTWORK_URI, artworkUri)
            putString(EXTRA_RAW_URI, uri)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri.takeIf { it.isNotBlank() }?.let(Uri::parse))
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(uri))
            .setMediaMetadata(metadata)
            .build()
    }

    companion object {
        const val EXTRA_KIND = "zune_kind"
        const val EXTRA_SONG_ID = "zune_song_id"
        const val EXTRA_EPISODE_UUID = "zune_episode_uuid"
        const val EXTRA_PODCAST_UUID = "zune_podcast_uuid"
        const val EXTRA_DURATION_MS = "zune_duration_ms"
        const val EXTRA_START_POS_MS = "zune_start_pos_ms"
        const val EXTRA_ARTWORK_URI = "zune_artwork_uri"
        const val EXTRA_RAW_URI = "zune_raw_uri"

        fun fromSong(song: Song): ZuneMediaItem = ZuneMediaItem(
            id = "music:${song.id}",
            kind = ZuneMediaKind.MUSIC,
            title = song.title,
            artist = song.displayArtist,
            album = song.displayAlbum,
            uri = song.contentUri.toString(),
            artworkUri = song.albumArtUri.toString(),
            durationMs = song.durationMs,
            songId = song.id
        )

        fun fromEpisode(episode: PodcastEpisode): ZuneMediaItem = ZuneMediaItem(
            id = "podcast:${episode.uuid}",
            kind = ZuneMediaKind.PODCAST,
            title = episode.title,
            artist = episode.podcastTitle.ifBlank { "podcast" },
            album = episode.podcastTitle.ifBlank { "podcast" },
            uri = episode.playbackUri,
            artworkUri = episode.artworkUrl,
            durationMs = episode.durationMs,
            episodeUuid = episode.uuid,
            podcastUuid = episode.podcastUuid,
            startPositionMs = if (episode.isPlayed) 0L else episode.playedUpToMs
        )

        fun fromMedia3Item(item: MediaItem): ZuneMediaItem? {
            if (item.mediaId.isBlank()) return null
            val md = item.mediaMetadata
            val extras = md.extras
            val kindName = extras?.getString(EXTRA_KIND)
            val kind = runCatching { ZuneMediaKind.valueOf(kindName ?: "") }
                .getOrElse { if (item.mediaId.startsWith("podcast:")) ZuneMediaKind.PODCAST else ZuneMediaKind.MUSIC }
            val rawUri = extras?.getString(EXTRA_RAW_URI)
                ?: item.localConfiguration?.uri?.toString()
                ?: return null
            return ZuneMediaItem(
                id = item.mediaId,
                kind = kind,
                title = md.title?.toString() ?: "untitled",
                artist = md.artist?.toString() ?: "",
                album = md.albumTitle?.toString() ?: "",
                uri = rawUri,
                artworkUri = extras?.getString(EXTRA_ARTWORK_URI) ?: md.artworkUri?.toString() ?: "",
                durationMs = extras?.getLong(EXTRA_DURATION_MS) ?: 0L,
                songId = extras?.getLong(EXTRA_SONG_ID) ?: -1L,
                episodeUuid = extras?.getString(EXTRA_EPISODE_UUID),
                podcastUuid = extras?.getString(EXTRA_PODCAST_UUID),
                startPositionMs = extras?.getLong(EXTRA_START_POS_MS) ?: 0L
            )
        }
    }
}

data class ZunePlaybackState(
    val queue: List<ZuneMediaItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: ZuneRepeatMode = ZuneRepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val trimSilenceMode: TrimSilenceMode = TrimSilenceMode.OFF,
    val volumeBoostEnabled: Boolean = false,
    val sleepTimerRemainingMs: Long = 0L,
    val sleepTimerEndOfTrack: Boolean = false,
    val audioSessionId: Int = 0,
    val lastError: String? = null,
    val isServiceConnected: Boolean = false
) {
    val currentItem: ZuneMediaItem?
        get() = queue.getOrNull(currentIndex)
    val hasMedia: Boolean
        get() = currentItem != null
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

data class PlaybackReliabilityStatus(
    val notificationsGranted: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val serviceActive: Boolean,
    val sessionConnected: Boolean,
    val savedQueueCount: Int,
    val savedPositionMs: Long,
    val resumeRecoveryCount: Int,
    val lastPausedAgoSec: Long
)
