/*
 * Copyright (c) 2019 Hemanth Savarala (RetroMusicPlayer).
 * Adapted for Zunedroid (2026) under GNU General Public License v3.
 */
package com.galactichorizons.zumusika.music.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.MediaStore.Audio.AudioColumns
import android.provider.MediaStore.Audio.Genres
import android.provider.MediaStore.Audio.Media
import androidx.core.content.ContextCompat
import android.content.IntentSender
import com.galactichorizons.zumusika.music.data.AudiobookEntity
import com.galactichorizons.zumusika.music.data.BlacklistPathEntity
import com.galactichorizons.zumusika.music.data.FavoriteSongEntity
import com.galactichorizons.zumusika.music.data.HiddenSongEntity
import com.galactichorizons.zumusika.music.data.HistoryEntity
import com.galactichorizons.zumusika.music.data.MusicDao
import com.galactichorizons.zumusika.music.data.MusicDatabase
import com.galactichorizons.zumusika.music.data.PlayCountEntity
import com.galactichorizons.zumusika.music.data.PlaylistEntity
import com.galactichorizons.zumusika.music.data.PlaylistSongEntity
import com.galactichorizons.zumusika.music.data.SongMetadataOverrideEntity
import com.galactichorizons.zumusika.music.model.Album
import com.galactichorizons.zumusika.music.model.Artist
import com.galactichorizons.zumusika.music.model.Genre
import com.galactichorizons.zumusika.music.model.MusicFolder
import com.galactichorizons.zumusika.music.model.MusicLibrarySnapshot
import com.galactichorizons.zumusika.music.model.Playlist
import com.galactichorizons.zumusika.music.model.SmartPlaylistType
import com.galactichorizons.zumusika.music.model.Song
import com.galactichorizons.zumusika.music.model.SongSortOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator

/**
 * Unified music library repository adapted from RetroMusicPlayer's
 * RealSongRepository / RealAlbumRepository / RealArtistRepository / RealGenreRepository.
 */
class MusicLibraryRepository(
    context: Context,
    val preferences: MusicPreferences = MusicPreferences(context),
    private val dao: MusicDao = MusicDatabase.get(context).musicDao()
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _library = MutableStateFlow(MusicLibrarySnapshot())
    val library: StateFlow<MusicLibrarySnapshot> = _library.asStateFlow()

    private val _artworkVersion = MutableStateFlow(0)
    val artworkVersion: StateFlow<Int> = _artworkVersion.asStateFlow()

    fun bumpArtworkVersion() {
        _artworkVersion.value = _artworkVersion.value + 1
    }

    fun getMusicDao(): MusicDao = dao

    val favoriteIds: Flow<Set<Long>> = dao.observeFavoriteIds().map { it.toSet() }
    val audiobookIds: Flow<Set<Long>> = dao.observeAudiobookIds().map { it.toSet() }
    val blacklistPaths: Flow<List<String>> = dao.observeBlacklistPaths()

    val playlists: Flow<List<Playlist>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistSongs()
    ) { entities, entries ->
        val counts = entries.groupingBy { it.playlistId }.eachCount()
        entities.map { entity ->
            Playlist(
                id = entity.id,
                name = entity.name,
                songCount = counts[entity.id] ?: 0,
                createdAtMs = entity.createdAtMs,
                isPinned = entity.isPinned
            )
        }
    }

    val historyEntries: Flow<List<HistoryEntity>> = dao.observeHistory(100)
    val topPlayedEntries: Flow<List<PlayCountEntity>> = dao.observeTopPlayed(100)

    private val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scope.launch { refreshLibrary() }
        }
    }
    private var observerRegistered = false

    fun hasAudioPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun registerMediaObserver() {
        if (observerRegistered || !hasAudioPermission()) return
        try {
            appContext.contentResolver.registerContentObserver(
                Media.EXTERNAL_CONTENT_URI,
                true,
                mediaObserver
            )
            observerRegistered = true
        } catch (_: Exception) {
        }
    }

    fun unregisterMediaObserver() {
        if (!observerRegistered) return
        try {
            appContext.contentResolver.unregisterContentObserver(mediaObserver)
        } catch (_: Exception) {
        }
        observerRegistered = false
    }

    suspend fun refreshLibrary(sortOrder: SongSortOrder = preferences.songSortOrder.value) = withContext(Dispatchers.IO) {
        val permitted = hasAudioPermission()
        if (!permitted) {
            _library.value = MusicLibrarySnapshot(hasPermission = false, isLoading = false)
            return@withContext
        }
        registerMediaObserver()
        _library.value = _library.value.copy(hasPermission = true, isLoading = true)

        val blacklist = dao.getBlacklistPaths()
        val audiobookSet = dao.getAudiobookIds().toSet()
        val hiddenSet = dao.getHiddenSongIds().toSet()
        val overrides = dao.getAllMetadataOverrides().associateBy { it.songId }
        val minDurationMs = preferences.minDurationSec.value * 1000L
        val genreMap = queryGenreNamesById()
        val rawSongs = querySongs(minDurationMs, blacklist, genreMap).map { song ->
            val ov = overrides[song.id]
            if (ov == null) song else song.copy(
                title = ov.title?.takeIf { it.isNotBlank() } ?: song.title,
                artistName = ov.artist?.takeIf { it.isNotBlank() } ?: song.artistName,
                albumName = ov.album?.takeIf { it.isNotBlank() } ?: song.albumName,
                genreName = ov.genre?.takeIf { it.isNotBlank() } ?: song.genreName,
                year = ov.year ?: song.year
            )
        }
        val sortedAllWithHidden = sortSongs(rawSongs, sortOrder)
        val hiddenSongsList = sortedAllWithHidden.filter { it.id in hiddenSet }
        val visibleAll = sortedAllWithHidden.filterNot { it.id in hiddenSet }
        val musicSongs = visibleAll.filterNot { it.id in audiobookSet }
        val audiobookSongs = visibleAll.filter { it.id in audiobookSet }
        val albums = splitIntoAlbums(musicSongs)
        val artists = splitIntoArtists(albums)
        val genres = buildGenres(musicSongs, genreMap)
        val folders = buildFolders(musicSongs)

        val audiobookAlbums = splitIntoAlbums(audiobookSongs)
        val audiobookArtists = splitIntoArtists(audiobookAlbums)
        val audiobookGenres = buildGenres(audiobookSongs, genreMap)
        val audiobookFolders = buildFolders(audiobookSongs)

        _library.value = MusicLibrarySnapshot(
            songs = musicSongs,
            audiobooks = audiobookSongs,
            hiddenSongs = hiddenSongsList,
            allAudio = visibleAll,
            albums = albums,
            artists = artists,
            genres = genres,
            folders = folders,
            audiobookAlbums = audiobookAlbums,
            audiobookArtists = audiobookArtists,
            audiobookGenres = audiobookGenres,
            audiobookFolders = audiobookFolders,
            audiobookIds = audiobookSet,
            hiddenSongIds = hiddenSet,
            hasPermission = true,
            isLoading = false,
            lastScannedMs = System.currentTimeMillis()
        )
    }

    fun songById(id: Long): Song? = _library.value.allAudio.firstOrNull { it.id == id }
    fun albumById(id: Long, audiobook: Boolean = false): Album? =
        (if (audiobook) _library.value.audiobookAlbums else _library.value.albums).firstOrNull { it.id == id }
            ?: _library.value.albums.firstOrNull { it.id == id }
            ?: _library.value.audiobookAlbums.firstOrNull { it.id == id }
    fun artistById(id: Long, audiobook: Boolean = false): Artist? =
        (if (audiobook) _library.value.audiobookArtists else _library.value.artists).firstOrNull { it.id == id }
            ?: _library.value.artists.firstOrNull { it.id == id }
            ?: _library.value.audiobookArtists.firstOrNull { it.id == id }
    fun genreById(id: Long, audiobook: Boolean = false): Genre? =
        (if (audiobook) _library.value.audiobookGenres else _library.value.genres).firstOrNull { it.id == id }
            ?: _library.value.genres.firstOrNull { it.id == id }
            ?: _library.value.audiobookGenres.firstOrNull { it.id == id }
    fun songsInGenre(genreId: Long, audiobook: Boolean = false): List<Song> =
        (if (audiobook) _library.value.audiobooks else _library.value.songs).filter { it.genreId == genreId }
    fun songsInFolder(path: String, audiobook: Boolean = false): List<Song> =
        (if (audiobook) _library.value.audiobooks else _library.value.songs).filter {
            File(it.data).parent == path
        }.sortedBy { it.title.lowercase() }

    fun observePlaylistSongs(playlistId: Long): Flow<List<Song>> = combine(
        dao.observePlaylistSongs(playlistId),
        _library
    ) { entries, snapshot ->
        val byId = snapshot.allAudio.associateBy { it.id }
        entries.mapNotNull { byId[it.songId] }
    }

    fun observeSmartPlaylist(type: SmartPlaylistType): Flow<List<Song>> = when (type) {
        SmartPlaylistType.FAVORITES -> combine(favoriteIds, _library) { ids, snapshot ->
            val byId = snapshot.allAudio.associateBy { it.id }
            ids.mapNotNull { byId[it] }
        }
        SmartPlaylistType.RECENTLY_ADDED -> _library.map { snapshot ->
            snapshot.songs.sortedByDescending { it.dateAdded }.take(100)
        }
        SmartPlaylistType.RECENTLY_PLAYED -> combine(historyEntries, _library) { entries, snapshot ->
            val byId = snapshot.allAudio.associateBy { it.id }
            entries.mapNotNull { byId[it.songId] }
        }
        SmartPlaylistType.TOP_PLAYED -> combine(topPlayedEntries, _library) { entries, snapshot ->
            val byId = snapshot.allAudio.associateBy { it.id }
            entries.mapNotNull { byId[it.songId] }
        }
    }

    suspend fun toggleAudiobook(songId: Long): Boolean = withContext(Dispatchers.IO) {
        val nowMarked = if (dao.isAudiobook(songId)) {
            dao.unmarkAudiobook(songId)
            false
        } else {
            dao.markAudiobook(AudiobookEntity(songId))
            true
        }
        refreshLibrary()
        nowMarked
    }

    suspend fun setAudiobooks(songIds: Collection<Long>, marked: Boolean) = withContext(Dispatchers.IO) {
        if (songIds.isEmpty()) return@withContext
        if (marked) {
            dao.markAudiobooks(songIds.map { AudiobookEntity(it) })
        } else {
            dao.unmarkAudiobooks(songIds.toList())
        }
        refreshLibrary()
    }

    suspend fun hideSongs(songIds: Collection<Long>) = withContext(Dispatchers.IO) {
        if (songIds.isEmpty()) return@withContext
        dao.hideSongs(songIds.map { HiddenSongEntity(it) })
        refreshLibrary()
    }

    suspend fun unhideSong(songId: Long) = withContext(Dispatchers.IO) {
        dao.unhideSong(songId)
        refreshLibrary()
    }

    suspend fun unhideSongs(songIds: Collection<Long>) = withContext(Dispatchers.IO) {
        if (songIds.isEmpty()) return@withContext
        dao.unhideSongs(songIds.toList())
        refreshLibrary()
    }

    suspend fun updateMetadata(
        songIds: Collection<Long>,
        title: String? = null,
        artist: String? = null,
        album: String? = null,
        genre: String? = null,
        year: Int? = null
    ) = withContext(Dispatchers.IO) {
        if (songIds.isEmpty()) return@withContext
        val updates = songIds.map { id ->
            val prev = dao.getMetadataOverride(id)
            SongMetadataOverrideEntity(
                songId = id,
                title = if (songIds.size == 1 && !title.isNullOrBlank()) title.trim() else prev?.title,
                artist = if (!artist.isNullOrBlank()) artist.trim() else prev?.artist,
                album = if (!album.isNullOrBlank()) album.trim() else prev?.album,
                genre = if (!genre.isNullOrBlank()) genre.trim() else prev?.genre,
                year = year ?: prev?.year,
                updatedAtMs = System.currentTimeMillis()
            )
        }
        dao.upsertMetadataOverrides(updates)
        refreshLibrary()
    }

    fun createDeleteRequestIntentSender(songs: Collection<Song>): IntentSender? {
        if (songs.isEmpty()) return null
        val uris = songs.map { it.contentUri }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createDeleteRequest(appContext.contentResolver, uris).intentSender
        } else {
            null
        }
    }

    suspend fun deleteSongsLegacy(songs: Collection<Song>): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        songs.forEach { song ->
            runCatching {
                deleted += appContext.contentResolver.delete(song.contentUri, null, null)
            }
        }
        refreshLibrary()
        deleted
    }

    suspend fun createPlaylist(name: String): Long = withContext(Dispatchers.IO) {
        val clean = name.trim().ifBlank { "new playlist" }
        dao.insertPlaylist(PlaylistEntity(name = clean))
    }

    suspend fun renamePlaylist(playlistId: Long, name: String) = withContext(Dispatchers.IO) {
        if (name.isNotBlank()) dao.renamePlaylist(playlistId, name.trim())
    }

    suspend fun setPlaylistPinned(playlistId: Long, pinned: Boolean) = withContext(Dispatchers.IO) {
        dao.setPlaylistPinned(playlistId, pinned)
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        dao.clearPlaylistSongs(playlistId)
        dao.deletePlaylist(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) = withContext(Dispatchers.IO) {
        val pos = dao.nextPlaylistPosition(playlistId)
        dao.addSongToPlaylist(PlaylistSongEntity(playlistId = playlistId, songId = songId, position = pos))
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) = withContext(Dispatchers.IO) {
        dao.removeSongFromPlaylist(playlistId, songId)
    }

    suspend fun toggleFavorite(songId: Long): Boolean = withContext(Dispatchers.IO) {
        if (dao.isFavorite(songId)) {
            dao.removeFavorite(songId)
            false
        } else {
            dao.addFavorite(FavoriteSongEntity(songId = songId))
            true
        }
    }

    suspend fun recordSongPlayed(songId: Long) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.upsertHistory(HistoryEntity(songId = songId, playedAtMs = now))
        val prev = dao.getPlayCount(songId)
        dao.upsertPlayCount(
            PlayCountEntity(
                songId = songId,
                playCount = (prev?.playCount ?: 0) + 1,
                skipCount = prev?.skipCount ?: 0,
                lastPlayedMs = now
            )
        )
    }

    suspend fun recordSongSkipped(songId: Long) = withContext(Dispatchers.IO) {
        val prev = dao.getPlayCount(songId)
        dao.upsertPlayCount(
            PlayCountEntity(
                songId = songId,
                playCount = prev?.playCount ?: 0,
                skipCount = (prev?.skipCount ?: 0) + 1,
                lastPlayedMs = prev?.lastPlayedMs ?: 0L
            )
        )
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) { dao.clearHistory() }

    suspend fun addBlacklistPath(path: String) = withContext(Dispatchers.IO) {
        if (path.isNotBlank()) {
            dao.addBlacklistPath(BlacklistPathEntity(path.trim()))
            refreshLibrary()
        }
    }

    suspend fun removeBlacklistPath(path: String) = withContext(Dispatchers.IO) {
        dao.removeBlacklistPath(path)
        refreshLibrary()
    }

    fun search(query: String): MusicSearchResult {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return MusicSearchResult()
        val snap = _library.value
        return MusicSearchResult(
            songs = snap.songs.filter {
                it.title.lowercase().contains(q) ||
                    it.artistName.lowercase().contains(q) ||
                    it.albumName.lowercase().contains(q)
            }.take(40),
            albums = snap.albums.filter {
                it.title.lowercase().contains(q) || it.displayArtist.lowercase().contains(q)
            }.take(20),
            artists = snap.artists.filter {
                it.name.lowercase().contains(q)
            }.take(20)
        )
    }

    private fun querySongs(
        minDurationMs: Long,
        blacklist: List<String>,
        genreMap: Map<Long, String>
    ): List<Song> {
        val songs = ArrayList<Song>()
        val projection = buildList {
            add(AudioColumns._ID)
            add(AudioColumns.TITLE)
            add(AudioColumns.TRACK)
            add(AudioColumns.YEAR)
            add(AudioColumns.DURATION)
            add(MediaStore.Audio.Media.DATA)
            add(AudioColumns.DATE_MODIFIED)
            add(AudioColumns.DATE_ADDED)
            add(AudioColumns.ALBUM_ID)
            add(AudioColumns.ALBUM)
            add(AudioColumns.ARTIST_ID)
            add(AudioColumns.ARTIST)
            add(AudioColumns.COMPOSER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(AudioColumns.ALBUM_ARTIST)
                add(AudioColumns.GENRE_ID)
                add(AudioColumns.GENRE)
            }
        }.toTypedArray()

        val selectionParts = mutableListOf<String>()
        val selectionArgs = mutableListOf<String>()
        selectionParts += "${AudioColumns.IS_MUSIC} != 0"
        selectionParts += "${AudioColumns.TITLE} != ''"
        selectionParts += "${Media.DURATION} >= ?"
        selectionArgs += minDurationMs.toString()

        blacklist.forEach { path ->
            selectionParts += "${Media.DATA} NOT LIKE ?"
            selectionArgs += "$path%"
        }

        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            Media.EXTERNAL_CONTENT_URI
        }

        val cursor: Cursor? = try {
            appContext.contentResolver.query(
                uri,
                projection,
                selectionParts.joinToString(" AND "),
                selectionArgs.toTypedArray(),
                Media.DEFAULT_SORT_ORDER
            )
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }

        cursor?.use { c ->
            val idIdx = c.getColumnIndexOrThrow(AudioColumns._ID)
            val titleIdx = c.getColumnIndexOrThrow(AudioColumns.TITLE)
            val trackIdx = c.getColumnIndexOrThrow(AudioColumns.TRACK)
            val yearIdx = c.getColumnIndexOrThrow(AudioColumns.YEAR)
            val durationIdx = c.getColumnIndexOrThrow(AudioColumns.DURATION)
            val dataIdx = c.getColumnIndexOrThrow(Media.DATA)
            val modIdx = c.getColumnIndexOrThrow(AudioColumns.DATE_MODIFIED)
            val addIdx = c.getColumnIndexOrThrow(AudioColumns.DATE_ADDED)
            val albumIdIdx = c.getColumnIndexOrThrow(AudioColumns.ALBUM_ID)
            val albumIdx = c.getColumnIndexOrThrow(AudioColumns.ALBUM)
            val artistIdIdx = c.getColumnIndexOrThrow(AudioColumns.ARTIST_ID)
            val artistIdx = c.getColumnIndexOrThrow(AudioColumns.ARTIST)
            val composerIdx = c.getColumnIndexOrThrow(AudioColumns.COMPOSER)
            val albumArtistIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) c.getColumnIndex(AudioColumns.ALBUM_ARTIST) else -1
            val genreIdIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) c.getColumnIndex(AudioColumns.GENRE_ID) else -1
            val genreNameIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) c.getColumnIndex(AudioColumns.GENRE) else -1

            while (c.moveToNext()) {
                val id = c.getLong(idIdx)
                val data = c.getString(dataIdx) ?: ""
                var title = c.getString(titleIdx) ?: ""
                if (title.isBlank() || title.all { it == '?' }) {
                    title = retrieveTitleFromFile(data) ?: File(data).nameWithoutExtension.ifBlank { "untitled" }
                }
                val gId = if (genreIdIdx >= 0 && !c.isNull(genreIdIdx)) c.getLong(genreIdIdx) else -1L
                val gName = (if (genreNameIdx >= 0) c.getString(genreNameIdx) else null)
                    ?: genreMap[gId]
                    ?: ""
                songs += Song(
                    id = id,
                    title = title,
                    trackNumber = c.getInt(trackIdx),
                    year = c.getInt(yearIdx),
                    durationMs = c.getLong(durationIdx),
                    data = data,
                    dateModified = c.getLong(modIdx),
                    dateAdded = c.getLong(addIdx),
                    albumId = c.getLong(albumIdIdx),
                    albumName = c.getString(albumIdx) ?: "",
                    artistId = c.getLong(artistIdIdx),
                    artistName = c.getString(artistIdx) ?: "",
                    composer = c.getString(composerIdx) ?: "",
                    albumArtist = if (albumArtistIdx >= 0) c.getString(albumArtistIdx) ?: "" else "",
                    genreId = gId,
                    genreName = gName
                )
            }
        }
        return songs
    }

    private fun queryGenreNamesById(): Map<Long, String> {
        val result = HashMap<Long, String>()
        try {
            appContext.contentResolver.query(
                Genres.EXTERNAL_CONTENT_URI,
                arrayOf(Genres._ID, Genres.NAME),
                null,
                null,
                Genres.DEFAULT_SORT_ORDER
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(Genres._ID)
                val nameCol = cursor.getColumnIndexOrThrow(Genres.NAME)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameCol)
                    if (!name.isNullOrBlank()) {
                        result[cursor.getLong(idCol)] = name
                    }
                }
            }
        } catch (_: Exception) {
        }
        return result
    }

    private fun retrieveTitleFromFile(path: String): String? {
        if (path.isBlank()) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        fun sortSongs(songs: List<Song>, order: SongSortOrder): List<Song> {
            val collator = Collator.getInstance()
            return when (order) {
                SongSortOrder.TITLE_ASC -> songs.sortedWith { a, b -> collator.compare(a.title, b.title) }
                SongSortOrder.TITLE_DESC -> songs.sortedWith { a, b -> collator.compare(b.title, a.title) }
                SongSortOrder.ARTIST -> songs.sortedWith { a, b -> collator.compare(a.displayArtist, b.displayArtist) }
                SongSortOrder.ALBUM -> songs.sortedWith { a, b -> collator.compare(a.displayAlbum, b.displayAlbum) }
                SongSortOrder.DATE_ADDED -> songs.sortedByDescending { it.dateAdded }
                SongSortOrder.DURATION -> songs.sortedByDescending { it.durationMs }
            }
        }

        fun splitIntoAlbums(songs: List<Song>): List<Album> {
            val collator = Collator.getInstance()
            return songs.groupBy { it.albumId }.map { (albumId, albumSongs) ->
                val sortedTracks = albumSongs.sortedWith(compareBy({ it.trackNumber / 1000 }, { it.displayTrackNumber }, { it.title }))
                val first = sortedTracks.first()
                Album(
                    id = albumId,
                    title = first.displayAlbum,
                    artistId = first.artistId,
                    artistName = first.displayArtist,
                    albumArtist = first.albumArtist,
                    year = sortedTracks.maxOfOrNull { it.year } ?: 0,
                    songs = sortedTracks
                )
            }.sortedWith { a, b -> collator.compare(a.title, b.title) }
        }

        fun splitIntoArtists(albums: List<Album>): List<Artist> {
            val collator = Collator.getInstance()
            return albums.groupBy { it.displayArtist.lowercase() }.map { (_, artistAlbums) ->
                val first = artistAlbums.first()
                val canonicalName = first.displayArtist
                Artist(
                    id = first.artistId,
                    name = canonicalName,
                    albums = artistAlbums.sortedByDescending { it.year }
                )
            }.sortedWith { a, b -> collator.compare(a.name, b.name) }
        }

        fun buildGenres(songs: List<Song>, genreMap: Map<Long, String>): List<Genre> {
            val collator = Collator.getInstance()
            return songs.filter { it.genreId >= 0L || it.genreName.isNotBlank() }
                .groupBy { it.genreId }
                .map { (id, list) ->
                    val name = list.firstOrNull { it.genreName.isNotBlank() }?.genreName
                        ?: genreMap[id]
                        ?: "unknown"
                    Genre(id = id, name = name, songCount = list.size)
                }.sortedWith { a, b -> collator.compare(a.name, b.name) }
        }

        fun buildFolders(songs: List<Song>): List<MusicFolder> {
            val collator = Collator.getInstance()
            return songs.mapNotNull { File(it.data).parentFile?.path }
                .groupingBy { it }
                .eachCount()
                .map { (path, count) ->
                    MusicFolder(
                        path = path,
                        name = File(path).name.ifBlank { path },
                        songCount = count
                    )
                }.sortedWith { a, b -> collator.compare(a.name, b.name) }
        }
    }
}

data class MusicSearchResult(
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList()
)
