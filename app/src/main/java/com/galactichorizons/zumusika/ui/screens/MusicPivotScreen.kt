package com.galactichorizons.zumusika.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metroui.components.MetroButton
import com.metroui.components.MetroCheckBox
import com.metroui.components.MetroJumpGroup
import com.metroui.components.MetroListItem
import com.metroui.components.MetroLongListSelector
import com.metroui.components.MetroPageHeader
import com.metroui.components.MetroPivotItem
import com.metroui.components.MetroText
import com.metroui.motion.metroTilt
import com.metroui.theme.MetroTheme
import com.galactichorizons.zumusika.music.model.Album
import com.galactichorizons.zumusika.music.model.Artist
import com.galactichorizons.zumusika.music.model.Genre
import com.galactichorizons.zumusika.music.model.MusicFolder
import com.galactichorizons.zumusika.music.model.MusicLibrarySnapshot
import com.galactichorizons.zumusika.music.model.Song
import com.galactichorizons.zumusika.ui.ZuneIcons
import com.galactichorizons.zumusika.ui.components.ZuneArtwork
import com.galactichorizons.zumusika.ui.components.ZuneEmptyState
import com.galactichorizons.zumusika.ui.components.ZunePivot
import com.galactichorizons.zumusika.ui.components.ZuneSheetActionButton
import com.galactichorizons.zumusika.ui.components.ZuneSlidingModal
import com.galactichorizons.zumusika.ui.components.formatDurationMs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private fun groupLetter(raw: String): String {
    val ch = raw.trim().firstOrNull()?.lowercaseChar() ?: return "#"
    return if (ch in 'a'..'z') ch.toString() else "#"
}

@Composable
fun MusicPivotScreen(
    snapshot: MusicLibrarySnapshot,
    favoriteIds: Set<Long>,
    albumArtworkOverrides: Map<Long, String> = emptyMap(),
    selectionMode: Boolean = false,
    selectedSongIds: Set<Long> = emptySet(),
    bottomPadding: Dp,
    onRequestPermission: () -> Unit,
    onPlaySongs: (List<Song>, Int, Boolean) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenAlbumActions: (Album) -> Unit = {},
    onOpenArtist: (Long) -> Unit,
    onOpenGenre: (Long) -> Unit,
    onOpenFolder: (String) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onToggleSelectSong: (Long) -> Unit = {},
    onOpenSongActions: (Song) -> Unit
) {
    if (!snapshot.hasPermission) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            MetroPageHeader(eyebrow = "ZUMUSIKA", title = "music", continuumKey = "hub_music")
            ZuneEmptyState(
                eyebrow = "PERMISSION REQUIRED",
                message = "allow audio storage access so zumusika can scan your songs, albums, artists, genres, and folders.",
                actionLabel = "grant access",
                onAction = onRequestPermission
            )
        }
        return
    }

    val songGroups = remember(snapshot.songs) {
        snapshot.songs.groupBy { groupLetter(it.title) }
            .entries.sortedBy { if (it.key == "#") "0" else it.key }
            .map { MetroJumpGroup(it.key, it.value) }
    }
    val albumGroups = remember(snapshot.albums) {
        snapshot.albums.groupBy { groupLetter(it.title) }
            .entries.sortedBy { if (it.key == "#") "0" else it.key }
            .map { MetroJumpGroup(it.key, it.value) }
    }
    val artistGroups = remember(snapshot.artists) {
        snapshot.artists.groupBy { groupLetter(it.name) }
            .entries.sortedBy { if (it.key == "#") "0" else it.key }
            .map { MetroJumpGroup(it.key, it.value) }
    }

    val panels = listOf(
        MetroPivotItem(id = "songs", header = "songs") {
            if (snapshot.songs.isEmpty()) {
                ZuneEmptyState(
                    eyebrow = "EMPTY LIBRARY",
                    message = "no music files were found on this device above your minimum duration filter."
                )
            } else {
                MetroLongListSelector(
                    groups = songGroups,
                    itemKey = { it.id },
                    bottomPadding = bottomPadding + 16.dp
                ) { song ->
                    SongListRow(
                        song = song,
                        isFavorite = song.id in favoriteIds,
                        selectionMode = selectionMode,
                        selected = song.id in selectedSongIds,
                        applyHorizontalPadding = false,
                        onClick = {
                            if (selectionMode) onToggleSelectSong(song.id)
                            else onPlaySongs(snapshot.songs, snapshot.songs.indexOf(song), false)
                        },
                        onLongClick = {
                            if (selectionMode) onToggleSelectSong(song.id)
                            else onOpenSongActions(song)
                        }
                    )
                }
            }
        },
        MetroPivotItem(id = "albums", header = "albums") {
            if (snapshot.albums.isEmpty()) {
                ZuneEmptyState(eyebrow = "NO ALBUMS", message = "no albums found on this device.")
            } else {
                MetroLongListSelector(
                    groups = albumGroups,
                    itemKey = { it.id },
                    bottomPadding = bottomPadding + 16.dp
                ) { album ->
                    AlbumListRow(
                        album = album,
                        artworkUriOverride = albumArtworkOverrides[album.id],
                        onClick = { onOpenAlbum(album.id) },
                        onLongClick = { onOpenAlbumActions(album) }
                    )
                }
            }
        },
        MetroPivotItem(id = "artists", header = "artists") {
            if (snapshot.artists.isEmpty()) {
                ZuneEmptyState(eyebrow = "NO ARTISTS", message = "no artists found on this device.")
            } else {
                MetroLongListSelector(
                    groups = artistGroups,
                    itemKey = { it.name },
                    bottomPadding = bottomPadding + 16.dp
                ) { artist ->
                    MetroListItem(
                        title = artist.name,
                        subtitle = "${artist.albumCount} albums · ${artist.songCount} songs",
                        continuumKey = "artist_${artist.id}",
                        onClick = { onOpenArtist(artist.id) }
                    )
                }
            }
        },
        MetroPivotItem(id = "genres", header = "genres") {
            if (snapshot.genres.isEmpty()) {
                ZuneEmptyState(eyebrow = "NO GENRES", message = "no genre tags found in your audio files.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(snapshot.genres, key = { it.id }) { genre ->
                        MetroListItem(
                            title = genre.name,
                            subtitle = "${genre.songCount} songs",
                            continuumKey = "genre_${genre.id}",
                            onClick = { onOpenGenre(genre.id) },
                            modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                        )
                    }
                }
            }
        },
        MetroPivotItem(id = "folders", header = "folders") {
            if (snapshot.folders.isEmpty()) {
                ZuneEmptyState(eyebrow = "NO FOLDERS", message = "no music folders found.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(snapshot.folders, key = { it.path }) { folder ->
                        MetroListItem(
                            title = folder.name,
                            subtitle = "${folder.songCount} songs · ${folder.path}",
                            onClick = { onOpenFolder(folder.path) },
                            modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                        )
                    }
                }
            }
        }
    )

    ZunePivot(
        eyebrow = if (selectionMode) "MUSIC · ${selectedSongIds.size} SELECTED" else "MUSIC",
        items = panels
    )
}

@Composable
fun AudiobooksScreen(
    snapshot: MusicLibrarySnapshot,
    favoriteIds: Set<Long>,
    albumArtworkOverrides: Map<Long, String> = emptyMap(),
    selectionMode: Boolean = false,
    selectedSongIds: Set<Long> = emptySet(),
    bottomPadding: Dp,
    onPlaySongs: (List<Song>, Int, Boolean) -> Unit,
    onOpenAlbum: (Long) -> Unit = {},
    onOpenAlbumActions: (Album) -> Unit = {},
    onOpenArtist: (Long) -> Unit = {},
    onOpenGenre: (Long) -> Unit = {},
    onOpenFolder: (String) -> Unit = {},
    onToggleSelectSong: (Long) -> Unit = {},
    onOpenSongActions: (Song) -> Unit
) {
    val trackGroups = remember(snapshot.audiobooks) {
        snapshot.audiobooks.groupBy { groupLetter(it.title) }
            .entries.sortedBy { if (it.key == "#") "0" else it.key }
            .map { MetroJumpGroup(it.key, it.value) }
    }
    val albumGroups = remember(snapshot.audiobookAlbums) {
        snapshot.audiobookAlbums.groupBy { groupLetter(it.title) }
            .entries.sortedBy { if (it.key == "#") "0" else it.key }
            .map { MetroJumpGroup(it.key, it.value) }
    }
    val artistGroups = remember(snapshot.audiobookArtists) {
        snapshot.audiobookArtists.groupBy { groupLetter(it.name) }
            .entries.sortedBy { if (it.key == "#") "0" else it.key }
            .map { MetroJumpGroup(it.key, it.value) }
    }

    val panels = listOf(
        MetroPivotItem(id = "tracks", header = "tracks") {
            if (snapshot.audiobooks.isEmpty()) {
                ZuneEmptyState(
                    eyebrow = "EMPTY",
                    message = "long-press any audio file in music and tap \"mark as audiobook+narration\" to move it here."
                )
            } else {
                MetroLongListSelector(
                    groups = trackGroups,
                    itemKey = { it.id },
                    bottomPadding = bottomPadding + 16.dp
                ) { track ->
                    SongListRow(
                        song = track,
                        isFavorite = track.id in favoriteIds,
                        selectionMode = selectionMode,
                        selected = track.id in selectedSongIds,
                        applyHorizontalPadding = false,
                        onClick = {
                            if (selectionMode) onToggleSelectSong(track.id)
                            else onPlaySongs(snapshot.audiobooks, snapshot.audiobooks.indexOf(track), false)
                        },
                        onLongClick = {
                            if (selectionMode) onToggleSelectSong(track.id)
                            else onOpenSongActions(track)
                        }
                    )
                }
            }
        },
        MetroPivotItem(id = "ab_albums", header = "albums") {
            if (snapshot.audiobookAlbums.isEmpty()) {
                ZuneEmptyState(eyebrow = "NO ALBUMS", message = "no audiobook albums found.")
            } else {
                MetroLongListSelector(
                    groups = albumGroups,
                    itemKey = { it.id },
                    bottomPadding = bottomPadding + 16.dp
                ) { album ->
                    AlbumListRow(
                        album = album,
                        artworkUriOverride = albumArtworkOverrides[album.id],
                        onClick = { onOpenAlbum(album.id) },
                        onLongClick = { onOpenAlbumActions(album) }
                    )
                }
            }
        },
        MetroPivotItem(id = "ab_artists", header = "artists") {
            if (snapshot.audiobookArtists.isEmpty()) {
                ZuneEmptyState(eyebrow = "NO ARTISTS", message = "no audiobook authors or artists found.")
            } else {
                MetroLongListSelector(
                    groups = artistGroups,
                    itemKey = { it.name },
                    bottomPadding = bottomPadding + 16.dp
                ) { artist ->
                    MetroListItem(
                        title = artist.name,
                        subtitle = "${artist.albumCount} albums · ${artist.songCount} tracks",
                        continuumKey = "ab_artist_${artist.id}",
                        onClick = { onOpenArtist(artist.id) }
                    )
                }
            }
        },
        MetroPivotItem(id = "ab_genres", header = "genres") {
            if (snapshot.audiobookGenres.isEmpty()) {
                ZuneEmptyState(eyebrow = "NO GENRES", message = "no genre tags found in your audiobooks.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(snapshot.audiobookGenres, key = { it.id }) { genre ->
                        MetroListItem(
                            title = genre.name,
                            subtitle = "${genre.songCount} tracks",
                            continuumKey = "ab_genre_${genre.id}",
                            onClick = { onOpenGenre(genre.id) },
                            modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                        )
                    }
                }
            }
        },
        MetroPivotItem(id = "ab_folders", header = "folders") {
            if (snapshot.audiobookFolders.isEmpty()) {
                ZuneEmptyState(eyebrow = "NO FOLDERS", message = "no audiobook folders found.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(snapshot.audiobookFolders, key = { it.path }) { folder ->
                        MetroListItem(
                            title = folder.name,
                            subtitle = "${folder.songCount} tracks · ${folder.path}",
                            onClick = { onOpenFolder(folder.path) },
                            modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                        )
                    }
                }
            }
        }
    )

    ZunePivot(
        eyebrow = if (selectionMode) "AUDIOBOOKS+NARRATION · ${selectedSongIds.size} SELECTED" else "AUDIOBOOKS+NARRATION",
        items = panels
    )
}

@Composable
fun HiddenSongsScreen(
    hiddenSongs: List<Song>,
    bottomPadding: Dp,
    onUnhideSong: (Long) -> Unit,
    onUnhideAll: () -> Unit
) {
    val colors = MetroTheme.colors
    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            MetroPageHeader(
                eyebrow = "SETTINGS · LIBRARY",
                title = "hidden songs",
                continuumKey = "settings_hidden_songs"
            )
            if (hiddenSongs.size > 1) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = MetroTheme.metrics.screenHorizontalPadding,
                        vertical = 4.dp
                    )
                ) {
                    MetroButton(
                        text = "unhide all (${hiddenSongs.size})",
                        accentFilled = true,
                        onClick = onUnhideAll
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
        if (hiddenSongs.isEmpty()) {
            item {
                ZuneEmptyState(
                    eyebrow = "NONE HIDDEN",
                    message = "no hidden songs. use \"select multiple\" in your music library and tap \"hide selected\" to hide songs from appearing in the app."
                )
            }
        } else {
            items(hiddenSongs, key = { it.id }) { song ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = MetroTheme.metrics.screenHorizontalPadding,
                            vertical = 8.dp
                        )
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MetroText(
                            text = song.title,
                            style = MetroTheme.typography.listTitle,
                            color = colors.foreground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        MetroText(
                            text = "${song.displayArtist} · ${song.displayAlbum}",
                            style = MetroTheme.typography.listSubtitle,
                            color = colors.foregroundSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    MetroButton(
                        text = "unhide",
                        onClick = { onUnhideSong(song.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun AlbumDetailScreen(
    album: Album,
    favoriteIds: Set<Long>,
    artworkUriOverride: String? = null,
    artworkStatusMessage: String? = null,
    artworkSearching: Boolean = false,
    selectionMode: Boolean = false,
    selectedSongIds: Set<Long> = emptySet(),
    bottomPadding: Dp,
    onPlaySongs: (List<Song>, Int, Boolean) -> Unit,
    onOpenArtist: (Long) -> Unit,
    onSearchMissingArtwork: (Album) -> Unit = {},
    onRemoveArtwork: (Album) -> Unit = {},
    onOpenAlbumActions: (Album) -> Unit = {},
    onToggleSelectSong: (Long) -> Unit = {},
    onOpenSongActions: (Song) -> Unit
) {
    val colors = MetroTheme.colors
    var showArtworkMenu by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            MetroPageHeader(
                eyebrow = "ALBUM",
                title = album.title,
                continuumKey = "album_${album.id}"
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
            ) {
                ZuneArtwork(
                    uri = artworkUriOverride ?: album.artworkUri.toString(),
                    contentDescription = album.title,
                    onLongClick = { showArtworkMenu = true },
                    modifier = Modifier.size(116.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MetroText(
                        text = album.displayArtist.lowercase(),
                        style = MetroTheme.typography.listTitle,
                        color = colors.accent,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onOpenArtist(album.artistId) }
                    )
                    MetroText(
                        text = buildString {
                            if (album.year > 0) append("${album.year} · ")
                            append("${album.songCount} songs · ${formatDurationMs(album.totalDurationMs)}")
                        },
                        style = MetroTheme.typography.caption,
                        color = colors.foregroundSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetroButton(
                            text = "play all",
                            accentFilled = true,
                            onClick = { onPlaySongs(album.songs, 0, false) }
                        )
                        MetroButton(
                            text = "shuffle",
                            onClick = { onPlaySongs(album.songs, 0, true) }
                        )
                    }
                    if (artworkSearching) {
                        MetroText(
                            text = "searching for album artwork...",
                            style = MetroTheme.typography.caption,
                            color = colors.accent
                        )
                    } else if (!artworkStatusMessage.isNullOrBlank()) {
                        MetroText(
                            text = artworkStatusMessage,
                            style = MetroTheme.typography.caption,
                            color = colors.accent
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
        itemsIndexed(album.songs, key = { _, s -> s.id }) { idx, song ->
            SongListRow(
                song = song,
                trackPrefix = song.displayTrackNumber.takeIf { it > 0 }?.toString(),
                isFavorite = song.id in favoriteIds,
                selectionMode = selectionMode,
                selected = song.id in selectedSongIds,
                onClick = {
                    if (selectionMode) onToggleSelectSong(song.id)
                    else onPlaySongs(album.songs, idx, false)
                },
                onLongClick = {
                    if (selectionMode) onToggleSelectSong(song.id)
                    else onOpenSongActions(song)
                }
            )
        }
    }

    ZuneSlidingModal(
        visible = showArtworkMenu,
        title = album.title,
        onDismiss = { showArtworkMenu = false }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MetroText(
                text = "searches cover art online, downloads it, and embeds it into this album's audio files (mp3/flac).",
                style = MetroTheme.typography.caption,
                color = colors.foregroundSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            ZuneSheetActionButton(
                text = "search for missing album artwork",
                accentFilled = true,
                onClick = {
                    showArtworkMenu = false
                    onSearchMissingArtwork(album)
                }
            )
            ZuneSheetActionButton(
                text = "remove album artwork",
                destructive = true,
                onClick = {
                    showArtworkMenu = false
                    onRemoveArtwork(album)
                }
            )
            ZuneSheetActionButton(
                text = "send album to watch",
                onClick = {
                    showArtworkMenu = false
                    onOpenAlbumActions(album)
                }
            )
            ZuneSheetActionButton(
                text = "cancel",
                onClick = { showArtworkMenu = false }
            )
        }
    }
}

@Composable
fun ArtistDetailScreen(
    artist: Artist,
    favoriteIds: Set<Long>,
    albumArtworkOverrides: Map<Long, String> = emptyMap(),
    selectionMode: Boolean = false,
    selectedSongIds: Set<Long> = emptySet(),
    bottomPadding: Dp,
    onPlaySongs: (List<Song>, Int, Boolean) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenAlbumActions: (Album) -> Unit = {},
    onToggleSelectSong: (Long) -> Unit = {},
    onOpenSongActions: (Song) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            MetroPageHeader(
                eyebrow = "ARTIST · ${artist.albumCount} ALBUMS",
                title = artist.name,
                continuumKey = "artist_${artist.id}"
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
            ) {
                MetroButton(
                    text = "play all",
                    accentFilled = true,
                    onClick = { onPlaySongs(artist.songs, 0, false) }
                )
                MetroButton(
                    text = "shuffle",
                    onClick = { onPlaySongs(artist.songs, 0, true) }
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            MetroText(
                text = "ALBUMS",
                style = MetroTheme.typography.eyebrow,
                color = MetroTheme.colors.accent,
                modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        items(artist.albums, key = { it.id }) { album ->
            AlbumListRow(
                album = album,
                artworkUriOverride = albumArtworkOverrides[album.id],
                onClick = { onOpenAlbum(album.id) },
                onLongClick = { onOpenAlbumActions(album) }
            )
        }
        item {
            Spacer(modifier = Modifier.height(16.dp))
            MetroText(
                text = "SONGS",
                style = MetroTheme.typography.eyebrow,
                color = MetroTheme.colors.accent,
                modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
        itemsIndexed(artist.songs, key = { _, s -> "as_${s.id}" }) { idx, song ->
            SongListRow(
                song = song,
                isFavorite = song.id in favoriteIds,
                selectionMode = selectionMode,
                selected = song.id in selectedSongIds,
                onClick = {
                    if (selectionMode) onToggleSelectSong(song.id)
                    else onPlaySongs(artist.songs, idx, false)
                },
                onLongClick = {
                    if (selectionMode) onToggleSelectSong(song.id)
                    else onOpenSongActions(song)
                }
            )
        }
    }
}

@Composable
fun SongCollectionScreen(
    eyebrow: String,
    title: String,
    songs: List<Song>,
    favoriteIds: Set<Long>,
    bottomPadding: Dp,
    selectionMode: Boolean = false,
    selectedSongIds: Set<Long> = emptySet(),
    continuumKey: String? = null,
    emptyMessage: String = "no songs in this collection yet.",
    onPlaySongs: (List<Song>, Int, Boolean) -> Unit,
    onToggleSelectSong: (Long) -> Unit = {},
    onOpenSongActions: (Song) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            MetroPageHeader(eyebrow = eyebrow, title = title, continuumKey = continuumKey)
            if (songs.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                ) {
                    MetroButton(
                        text = "play all",
                        accentFilled = true,
                        onClick = { onPlaySongs(songs, 0, false) }
                    )
                    MetroButton(
                        text = "shuffle",
                        onClick = { onPlaySongs(songs, 0, true) }
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
        if (songs.isEmpty()) {
            item {
                ZuneEmptyState(
                    eyebrow = "EMPTY",
                    message = emptyMessage
                )
            }
        } else {
            itemsIndexed(songs, key = { _, s -> s.id }) { idx, song ->
                SongListRow(
                    song = song,
                    isFavorite = song.id in favoriteIds,
                    selectionMode = selectionMode,
                    selected = song.id in selectedSongIds,
                    onClick = {
                        if (selectionMode) onToggleSelectSong(song.id)
                        else onPlaySongs(songs, idx, false)
                    },
                    onLongClick = {
                        if (selectionMode) onToggleSelectSong(song.id)
                        else onOpenSongActions(song)
                    }
                )
            }
        }
    }
}

@Composable
fun SongListRow(
    song: Song,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    trackPrefix: String? = null,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    applyHorizontalPadding: Boolean = true
) {
    val label = if (trackPrefix != null) "$trackPrefix. ${song.title}" else song.title
    val hPad = if (applyHorizontalPadding) MetroTheme.metrics.screenHorizontalPadding else 0.dp
    if (selectionMode) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
                .padding(start = hPad, end = hPad, top = 8.dp, bottom = 8.dp)
        ) {
            MetroCheckBox(
                checked = selected,
                onCheckedChange = { onClick() }
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                MetroText(
                    text = label,
                    style = MetroTheme.typography.listTitle,
                    color = MetroTheme.colors.foreground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                MetroText(
                    text = "${song.displayArtist} · ${song.displayAlbum}",
                    style = MetroTheme.typography.listSubtitle,
                    color = MetroTheme.colors.foregroundSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            MetroText(
                text = formatDurationMs(song.durationMs),
                style = MetroTheme.typography.caption,
                color = if (selected) MetroTheme.colors.accent else MetroTheme.colors.foregroundSecondary
            )
        }
    } else {
        MetroListItem(
            title = label,
            subtitle = "${song.displayArtist} · ${song.displayAlbum}",
            meta = buildString {
                if (isFavorite) append("★ ")
                append(formatDurationMs(song.durationMs))
            },
            showAccentStrip = isFavorite,
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = if (applyHorizontalPadding) {
                Modifier.padding(horizontal = hPad)
            } else Modifier
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AlbumListRow(
    album: Album,
    artworkUriOverride: String? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val colors = MetroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .metroTilt(maxAngleDegrees = 4f, pressScale = 0.98f)
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
                }
            )
            .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding, vertical = 7.dp)
    ) {
        ZuneArtwork(
            uri = artworkUriOverride ?: album.artworkUri.toString(),
            contentDescription = album.title,
            fallbackIcon = ZuneIcons.Album,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            MetroText(
                text = album.title.lowercase(),
                style = MetroTheme.typography.listTitle,
                color = colors.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            MetroText(
                text = buildString {
                    append(album.displayArtist.lowercase())
                    if (album.year > 0) append(" · ${album.year}")
                    append(" · ${album.songCount} songs")
                },
                style = MetroTheme.typography.listSubtitle,
                color = colors.foregroundSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
