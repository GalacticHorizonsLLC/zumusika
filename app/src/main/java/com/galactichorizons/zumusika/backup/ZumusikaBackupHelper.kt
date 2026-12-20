package com.galactichorizons.zumusika.backup

import com.galactichorizons.zumusika.music.data.AudiobookEntity
import com.galactichorizons.zumusika.music.data.FavoriteSongEntity
import com.galactichorizons.zumusika.music.data.HiddenSongEntity
import com.galactichorizons.zumusika.music.data.HistoryEntity
import com.galactichorizons.zumusika.music.data.PlaylistEntity
import com.galactichorizons.zumusika.music.data.PlaylistSongEntity
import com.galactichorizons.zumusika.music.model.Song
import com.galactichorizons.zumusika.music.repository.MusicLibraryRepository
import com.galactichorizons.zumusika.podcasts.repository.PodcastRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupSummary(
    val audiobooks: Int,
    val hiddenSongs: Int,
    val favorites: Int,
    val playlists: Int,
    val musicHistory: Int,
    val podcastEpisodesMatched: Int,
    val podcastEpisodesTotal: Int
)

/**
 * Exports and imports zumusika user preferences in portable JSON format:
 * (1) audiobooks+narration flags
 * (2) hidden songs
 * (3) podcast episode listened/un-listened status & position (matched to already-imported podcasts)
 * (4) favorites
 * (5) playlists & ordered song entries
 * (6) music + podcast listening history
 *
 * Music items match by file path first, then (title + artist), then MediaStore songId,
 * so backups survive library rescans or moving to a new phone.
 */
object ZumusikaBackupHelper {

    suspend fun exportJson(
        musicRepo: MusicLibraryRepository,
        podcastRepo: PodcastRepository
    ): Pair<String, BackupSummary> = withContext(Dispatchers.IO) {
        val mDao = musicRepo.getMusicDao()
        val pDao = podcastRepo.getPodcastDao()

        val snap = musicRepo.library.value
        val allKnownSongs = (snap.allAudio + snap.hiddenSongs).associateBy { it.id }

        fun songToJson(songId: Long, extra: (JSONObject.() -> Unit)? = null): JSONObject {
            val s = allKnownSongs[songId]
            return JSONObject().apply {
                put("songId", songId)
                if (s != null) {
                    put("path", s.data)
                    put("title", s.title)
                    put("artist", s.artistName)
                }
                extra?.invoke(this)
            }
        }

        val audiobooks = mDao.getAllAudiobooks()
        val hidden = mDao.getAllHiddenSongs()
        val favorites = mDao.getAllFavorites()
        val playlists = mDao.getAllPlaylists()
        val playlistSongs = mDao.getAllPlaylistSongs().groupBy { it.playlistId }
        val history = mDao.getAllHistory()

        val podcastsByUuid = pDao.getAllPodcasts().associateBy { it.uuid }
        val episodes = pDao.getAllEpisodesUnbounded()

        val root = JSONObject().apply {
            put("version", 1)
            put("app", "zumusika")
            put("exportedAtMs", System.currentTimeMillis())

            put("audiobooks", JSONArray().apply {
                audiobooks.forEach { put(songToJson(it.songId) { put("markedAtMs", it.markedAtMs) }) }
            })
            put("hiddenSongs", JSONArray().apply {
                hidden.forEach { put(songToJson(it.songId) { put("hiddenAtMs", it.hiddenAtMs) }) }
            })
            put("favorites", JSONArray().apply {
                favorites.forEach { put(songToJson(it.songId) { put("addedAtMs", it.addedAtMs) }) }
            })
            put("playlists", JSONArray().apply {
                playlists.forEach { pl ->
                    put(JSONObject().apply {
                        put("name", pl.name)
                        put("isPinned", pl.isPinned)
                        put("createdAtMs", pl.createdAtMs)
                        put("songs", JSONArray().apply {
                            playlistSongs[pl.id].orEmpty().sortedBy { it.position }.forEach { entry ->
                                put(songToJson(entry.songId) {
                                    put("position", entry.position)
                                    put("addedAtMs", entry.addedAtMs)
                                })
                            }
                        })
                    })
                }
            })
            put("history", JSONArray().apply {
                history.forEach { put(songToJson(it.songId) { put("playedAtMs", it.playedAtMs) }) }
            })
            put("podcastEpisodes", JSONArray().apply {
                episodes.forEach { ep ->
                    // Save every episode with state (listened/in-progress/history) and keep compact
                    val feedUrl = podcastsByUuid[ep.podcastUuid]?.feedUrl.orEmpty()
                    put(JSONObject().apply {
                        put("episodeUuid", ep.uuid)
                        put("podcastUuid", ep.podcastUuid)
                        put("feedUrl", feedUrl)
                        put("audioUrl", ep.audioUrl)
                        put("title", ep.title)
                        put("isPlayed", ep.isPlayed)
                        put("playedUpToMs", ep.playedUpToMs)
                        put("lastPlayedMs", ep.lastPlayedMs)
                    })
                }
            })
        }

        val summary = BackupSummary(
            audiobooks = audiobooks.size,
            hiddenSongs = hidden.size,
            favorites = favorites.size,
            playlists = playlists.size,
            musicHistory = history.size,
            podcastEpisodesMatched = episodes.size,
            podcastEpisodesTotal = episodes.size
        )
        root.toString(2) to summary
    }

    suspend fun importJson(
        jsonText: String,
        musicRepo: MusicLibraryRepository,
        podcastRepo: PodcastRepository
    ): BackupSummary = withContext(Dispatchers.IO) {
        val root = JSONObject(jsonText)
        val mDao = musicRepo.getMusicDao()
        val pDao = podcastRepo.getPodcastDao()

        val snap = musicRepo.library.value
        val allSongs = snap.allAudio + snap.hiddenSongs
        val byPath = allSongs.filter { it.data.isNotBlank() }.associateBy { it.data }
        val byTitleArtist = allSongs.associateBy { "${it.title.trim().lowercase()}|${it.artistName.trim().lowercase()}" }
        val byId = allSongs.associateBy { it.id }

        fun resolveSongId(obj: JSONObject): Long? {
            val path = obj.optString("path").takeIf { it.isNotBlank() }
            if (path != null) {
                byPath[path]?.let { return it.id }
            }
            val title = obj.optString("title").trim().lowercase()
            val artist = obj.optString("artist").trim().lowercase()
            if (title.isNotBlank()) {
                byTitleArtist["$title|$artist"]?.let { return it.id }
            }
            val rawId = obj.optLong("songId", -1L)
            if (rawId >= 0L && byId.containsKey(rawId)) return rawId
            return null
        }

        // 1. Audiobooks
        var audiobookCount = 0
        root.optJSONArray("audiobooks")?.let { arr ->
            val entities = ArrayList<AudiobookEntity>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = resolveSongId(obj) ?: continue
                entities += AudiobookEntity(songId = id, markedAtMs = obj.optLong("markedAtMs", System.currentTimeMillis()))
            }
            if (entities.isNotEmpty()) {
                mDao.markAudiobooks(entities)
                audiobookCount = entities.size
            }
        }

        // 2. Hidden songs
        var hiddenCount = 0
        root.optJSONArray("hiddenSongs")?.let { arr ->
            val entities = ArrayList<HiddenSongEntity>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = resolveSongId(obj) ?: continue
                entities += HiddenSongEntity(songId = id, hiddenAtMs = obj.optLong("hiddenAtMs", System.currentTimeMillis()))
            }
            if (entities.isNotEmpty()) {
                mDao.hideSongs(entities)
                hiddenCount = entities.size
            }
        }

        // 3. Favorites
        var favCount = 0
        root.optJSONArray("favorites")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = resolveSongId(obj) ?: continue
                mDao.addFavorite(FavoriteSongEntity(songId = id, addedAtMs = obj.optLong("addedAtMs", System.currentTimeMillis())))
                favCount++
            }
        }

        // 4. Playlists
        var playlistCount = 0
        val existingPlaylists = mDao.getAllPlaylists().associateBy { it.name.trim().lowercase() }
        root.optJSONArray("playlists")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim().ifBlank { continue }
                val existing = existingPlaylists[name.lowercase()]
                val playlistId = if (existing != null) {
                    mDao.setPlaylistPinned(existing.id, obj.optBoolean("isPinned", existing.isPinned))
                    existing.id
                } else {
                    mDao.insertPlaylist(
                        PlaylistEntity(
                            name = name,
                            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                            isPinned = obj.optBoolean("isPinned", false)
                        )
                    )
                }
                val songsArr = obj.optJSONArray("songs")
                if (songsArr != null) {
                    for (j in 0 until songsArr.length()) {
                        val sObj = songsArr.optJSONObject(j) ?: continue
                        val sid = resolveSongId(sObj) ?: continue
                        mDao.addSongToPlaylist(
                            PlaylistSongEntity(
                                playlistId = playlistId,
                                songId = sid,
                                position = sObj.optInt("position", j),
                                addedAtMs = sObj.optLong("addedAtMs", System.currentTimeMillis())
                            )
                        )
                    }
                }
                playlistCount++
            }
        }

        // 5. Music History
        var historyCount = 0
        root.optJSONArray("history")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = resolveSongId(obj) ?: continue
                mDao.upsertHistory(HistoryEntity(songId = id, playedAtMs = obj.optLong("playedAtMs", System.currentTimeMillis())))
                historyCount++
            }
        }

        // 6. Podcast listened/un-listened status & history (matched against already-imported shows)
        var podMatched = 0
        var podTotal = 0
        root.optJSONArray("podcastEpisodes")?.let { arr ->
            podTotal = arr.length()
            val localPodcastsByFeed = pDao.getAllPodcasts().associateBy { it.feedUrl.trim().lowercase() }
            val localEpisodes = pDao.getAllEpisodesUnbounded()
            val epByUuid = localEpisodes.associateBy { it.uuid }
            val epByAudioUrl = localEpisodes.filter { it.audioUrl.isNotBlank() }.associateBy { it.audioUrl.trim().lowercase() }
            val epByPodTitle = localEpisodes.associateBy { "${it.podcastUuid}|${it.title.trim().lowercase()}" }

            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val uuid = obj.optString("episodeUuid")
                val feedUrl = obj.optString("feedUrl").trim().lowercase()
                val audioUrl = obj.optString("audioUrl").trim().lowercase()
                val title = obj.optString("title").trim().lowercase()
                val podUuid = localPodcastsByFeed[feedUrl]?.uuid ?: obj.optString("podcastUuid")

                val target = epByUuid[uuid]
                    ?: (if (audioUrl.isNotBlank()) epByAudioUrl[audioUrl] else null)
                    ?: (if (podUuid.isNotBlank() && title.isNotBlank()) epByPodTitle["$podUuid|$title"] else null)
                    ?: continue

                val isPlayed = obj.optBoolean("isPlayed", false)
                val playedUpToMs = obj.optLong("playedUpToMs", if (isPlayed) target.durationMs else 0L)
                val lastPlayedMs = obj.optLong("lastPlayedMs", 0L)
                pDao.restoreEpisodeState(target.uuid, isPlayed, playedUpToMs, lastPlayedMs)
                podMatched++
            }
        }

        musicRepo.refreshLibrary()

        BackupSummary(
            audiobooks = audiobookCount,
            hiddenSongs = hiddenCount,
            favorites = favCount,
            playlists = playlistCount,
            musicHistory = historyCount,
            podcastEpisodesMatched = podMatched,
            podcastEpisodesTotal = podTotal
        )
    }
}
