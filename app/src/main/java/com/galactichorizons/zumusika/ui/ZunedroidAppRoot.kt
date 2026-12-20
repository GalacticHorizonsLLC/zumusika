package com.galactichorizons.zumusika.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.metroui.motion.MetroCurves
import com.metroui.components.MetroAppBarButton
import com.metroui.components.MetroAppBarMenuItem
import com.metroui.components.MetroListItem
import com.metroui.components.MetroScaffold
import com.metroui.components.MetroText
import com.metroui.components.MetroTextField
import com.metroui.icons.MetroIcons
import com.metroui.motion.MetroNavDirection
import com.metroui.motion.MetroPredictiveBackHost
import com.metroui.theme.MetroTheme
import com.galactichorizons.zumusika.ZunedroidApp
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asImageBitmap
import com.galactichorizons.zumusika.music.artwork.AlbumArtworkEmbedder
import com.galactichorizons.zumusika.music.artwork.FoundArtworkPreview
import com.galactichorizons.zumusika.music.model.Album
import com.galactichorizons.zumusika.music.model.SmartPlaylistType
import com.galactichorizons.zumusika.music.model.Song
import com.galactichorizons.zumusika.pinned.PinnedHomeItem
import com.galactichorizons.zumusika.playback.ZuneMediaItem
import com.galactichorizons.zumusika.ui.components.ZuneEmptyState
import com.galactichorizons.zumusika.ui.components.ZuneExternalMiniPlayerBar
import com.galactichorizons.zumusika.ui.components.ZuneMiniPlayerBar
import com.galactichorizons.zumusika.ui.components.ZuneSheetActionButton
import com.galactichorizons.zumusika.ui.components.ZuneSlidingModal
import com.galactichorizons.zumusika.ui.screens.AlbumDetailScreen
import com.galactichorizons.zumusika.ui.screens.ArtistDetailScreen
import com.galactichorizons.zumusika.ui.screens.AudiobooksScreen
import com.galactichorizons.zumusika.ui.screens.DiscoverPivotScreen
import com.galactichorizons.zumusika.ui.screens.EqualizerScreen
import com.galactichorizons.zumusika.ui.screens.HiddenSongsScreen
import com.galactichorizons.zumusika.ui.screens.HomePanoramaScreen
import com.galactichorizons.zumusika.ui.screens.MusicPivotScreen
import com.galactichorizons.zumusika.ui.screens.NowPlayingScreen
import com.galactichorizons.zumusika.ui.screens.OtherMediaAppsScreen
import com.galactichorizons.zumusika.ui.screens.PlaylistsPivotScreen
import com.galactichorizons.zumusika.ui.screens.PodcastDetailScreen
import com.galactichorizons.zumusika.ui.screens.PodcastsPivotScreen
import com.galactichorizons.zumusika.ui.screens.SearchScreen
import com.galactichorizons.zumusika.ui.screens.SettingsPivotScreen
import com.galactichorizons.zumusika.ui.screens.SongCollectionScreen
import kotlinx.coroutines.launch

sealed interface ZuneRoute {
    val key: String

    data object Home : ZuneRoute { override val key = "home" }
    data object Music : ZuneRoute { override val key = "music" }
    data object Audiobooks : ZuneRoute { override val key = "audiobooks" }
    data object Podcasts : ZuneRoute { override val key = "podcasts" }
    data object Playlists : ZuneRoute { override val key = "playlists" }
    data object Discover : ZuneRoute { override val key = "discover" }
    data object NowPlaying : ZuneRoute { override val key = "now_playing" }
    data object Search : ZuneRoute { override val key = "search" }
    data object Equalizer : ZuneRoute { override val key = "equalizer" }
    data object Settings : ZuneRoute { override val key = "settings" }
    data object HiddenSongs : ZuneRoute { override val key = "hidden_songs" }
    data object OtherMediaApps : ZuneRoute { override val key = "other_media_apps" }
    data class AlbumDetail(val albumId: Long, val isAudiobook: Boolean = false) : ZuneRoute {
        override val key = "album_${isAudiobook}_$albumId"
    }
    data class ArtistDetail(val artistId: Long, val isAudiobook: Boolean = false) : ZuneRoute {
        override val key = "artist_${isAudiobook}_$artistId"
    }
    data class GenreDetail(val genreId: Long, val isAudiobook: Boolean = false) : ZuneRoute {
        override val key = "genre_${isAudiobook}_$genreId"
    }
    data class FolderDetail(val path: String, val isAudiobook: Boolean = false) : ZuneRoute {
        override val key = "folder_${isAudiobook}_$path"
    }
    data class PlaylistDetail(val playlistId: Long) : ZuneRoute { override val key = "playlist_$playlistId" }
    data class SmartPlaylistDetail(val type: SmartPlaylistType) : ZuneRoute { override val key = "smart_${type.id}" }
    data class PodcastDetail(val uuid: String) : ZuneRoute { override val key = "podcast_$uuid" }
}

private fun ZuneRoute.supportsMultiSelect(): Boolean = when (this) {
    ZuneRoute.Music,
    ZuneRoute.Audiobooks,
    is ZuneRoute.AlbumDetail,
    is ZuneRoute.ArtistDetail,
    is ZuneRoute.GenreDetail,
    is ZuneRoute.FolderDetail,
    is ZuneRoute.PlaylistDetail,
    is ZuneRoute.SmartPlaylistDetail -> true
    else -> false
}

@Composable
fun ZunedroidAppRoot(
    app: ZunedroidApp,
    openNowPlayingSignal: Boolean,
    onConsumedOpenNowPlaying: () -> Unit,
    opmlImportStatus: String?,
    preferencesBackupStatus: String? = null,
    onPickOpmlImportFile: () -> Unit,
    onPickOpmlExportFile: () -> Unit,
    onPickPreferencesExportFile: () -> Unit = {},
    onPickPreferencesImportFile: () -> Unit = {},
    onRequestArtworkWritePermission: (Album, List<Song>, Boolean, (String) -> Unit) -> Unit = { _, _, _, _ -> },
    onDeleteSongs: (List<Song>, () -> Unit) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val themeSettings by app.themePreferences.settings.collectAsState()
    val music by app.musicRepository.library.collectAsState()
    val favoriteIds by app.musicRepository.favoriteIds.collectAsState(initial = emptySet())
    val audiobookIds by app.musicRepository.audiobookIds.collectAsState(initial = emptySet())
    val playlists by app.musicRepository.playlists.collectAsState(initial = emptyList())
    val recentSongs by app.musicRepository.observeSmartPlaylist(SmartPlaylistType.RECENTLY_PLAYED)
        .collectAsState(initial = emptyList())
    val historyEntries by app.musicRepository.historyEntries.collectAsState(initial = emptyList())
    val songLastPlayedMs = remember(historyEntries) {
        historyEntries.associate { it.songId to it.playedAtMs }
    }
    val audioEffects by app.audioEffects.state.collectAsState()

    val podcasts by app.podcastRepository.subscribedPodcasts.collectAsState(initial = emptyList())
    val allEpisodes by app.podcastRepository.allEpisodes.collectAsState(initial = emptyList())
    val upNext by app.podcastRepository.upNextEpisodes.collectAsState(initial = emptyList())
    val downloads by app.podcastRepository.downloadedEpisodes.collectAsState(initial = emptyList())
    val recentEpisodes by app.podcastRepository.recentEpisodes.collectAsState(initial = emptyList())
    val bookmarks by app.podcastRepository.bookmarks.collectAsState(initial = emptyList())

    val skipBackSecs by app.podcastRepository.preferences.skipBackSecs.collectAsState()
    val skipForwardSecs by app.podcastRepository.preferences.skipForwardSecs.collectAsState()
    val intelligentResume by app.podcastRepository.preferences.intelligentResumeRewind.collectAsState()
    val duckOnNotif by app.podcastRepository.preferences.duckOnNotifications.collectAsState()
    val defaultTrim by app.podcastRepository.preferences.defaultTrimSilence.collectAsState()
    val minSongDur by app.musicRepository.preferences.minDurationSec.collectAsState()

    val playback by app.playerController.state.collectAsState()
    val externalMedia by app.externalMediaController.state.collectAsState()
    val artworkVersion by app.musicRepository.artworkVersion.collectAsState()
    val watchStatus by app.watchTransferManager.status.collectAsState()
    val pinnedHomeItems by app.pinnedHomeStore.items.collectAsState()
    val pinnedHomeKeys = remember(pinnedHomeItems) { pinnedHomeItems.map { it.key }.toSet() }

    val togglePinHome: (PinnedHomeItem) -> Unit = { item ->
        val msg = app.pinnedHomeStore.togglePin(item)
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    // Live cached album artwork overrides so ALL screens (albums tab, album detail, artist, home,
    // mini-player, now playing) update instantaneously on BOTH add and remove.
    // A ".removed" marker maps albumId -> "" so stale Android MediaStore / Coil cached thumbnails
    // are hidden immediately after removing artwork.
    val albumArtworkOverrides = remember(artworkVersion, music.albums.size, music.audiobookAlbums.size) {
        val dir = AlbumArtworkEmbedder.cacheDir(context)
        val map = HashMap<Long, String>()
        dir.listFiles().orEmpty().forEach { file ->
            val id = file.nameWithoutExtension.toLongOrNull() ?: return@forEach
            when (file.extension.lowercase()) {
                "jpg" -> if (file.length() > 100L) map[id] = "file://${file.absolutePath}?v=$artworkVersion"
                "removed" -> map[id] = ""
            }
        }
        // Removed markers always win over any cached file
        dir.listFiles().orEmpty().forEach { file ->
            if (file.extension.equals("removed", ignoreCase = true)) {
                val id = file.nameWithoutExtension.toLongOrNull() ?: return@forEach
                map[id] = ""
            }
        }
        map
    }

    LaunchedEffect(watchStatus) {
        val msg = watchStatus ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        if (!app.watchTransferManager.isSending.value) {
            app.watchTransferManager.clearStatus()
        }
    }

    // Sync active queue & play state to paired Wear OS watch
    LaunchedEffect(playback.queue.size, playback.currentIndex, playback.isPlaying, playback.currentItem?.id) {
        app.watchTransferManager.syncQueueToWatch(playback)
    }

    val colorScheme = remember(themeSettings) { themeSettings.toColorScheme() }

    // Sync active phone theme colors to paired Wear OS watch
    LaunchedEffect(colorScheme.isDark, colorScheme.accent, colorScheme.background, colorScheme.foreground) {
        app.watchTransferManager.syncThemeToWatch(
            isDark = colorScheme.isDark,
            accentArgb = colorScheme.accent.toArgb(),
            backgroundArgb = colorScheme.background.toArgb(),
            foregroundArgb = colorScheme.foreground.toArgb()
        )
    }

    var artworkSearchingAlbumId by remember { mutableStateOf<Long?>(null) }
    var artworkStatusByAlbum by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var artworkPreview by remember { mutableStateOf<FoundArtworkPreview?>(null) }
    var lastArtworkPreview by remember { mutableStateOf<FoundArtworkPreview?>(null) }
    if (artworkPreview != null) lastArtworkPreview = artworkPreview
    var albumActionTarget by remember { mutableStateOf<Album?>(null) }
    var lastAlbumActionTarget by remember { mutableStateOf<Album?>(null) }
    if (albumActionTarget != null) lastAlbumActionTarget = albumActionTarget

    val startArtworkSearch: (Album) -> Unit = { targetAlbum ->
        scope.launch {
            artworkSearchingAlbumId = targetAlbum.id
            artworkStatusByAlbum = artworkStatusByAlbum - targetAlbum.id
            val preview = AlbumArtworkEmbedder.findArtworkPreview(targetAlbum)
            artworkSearchingAlbumId = null
            if (preview != null) {
                artworkPreview = preview
            } else {
                artworkStatusByAlbum = artworkStatusByAlbum + (targetAlbum.id to "no matching album artwork found.")
            }
        }
    }

    val confirmRemoveArtwork: (Album) -> Unit = { targetAlbum ->
        scope.launch {
            artworkStatusByAlbum = artworkStatusByAlbum - targetAlbum.id
            val res = AlbumArtworkEmbedder.removeArtworkFromAlbum(context, targetAlbum)
            app.musicRepository.bumpArtworkVersion()
            if (res.needsWritePermissionSongs.isNotEmpty()) {
                artworkStatusByAlbum = artworkStatusByAlbum + (targetAlbum.id to res.message)
                onRequestArtworkWritePermission(targetAlbum, res.needsWritePermissionSongs, true) { msg ->
                    artworkStatusByAlbum = artworkStatusByAlbum + (targetAlbum.id to msg)
                }
            } else {
                artworkStatusByAlbum = artworkStatusByAlbum + (targetAlbum.id to res.message)
            }
        }
    }

    val backStack = remember { mutableStateListOf<ZuneRoute>(ZuneRoute.Home) }
    var navDirection by remember { mutableStateOf(MetroNavDirection.ForwardIntoApp) }
    var isRefreshingPodcasts by remember { mutableStateOf(false) }

    // Modal state + sticky last targets so exit slide-down animation renders smoothly!
    var songActionTarget by remember { mutableStateOf<Song?>(null) }
    var lastSongActionTarget by remember { mutableStateOf<Song?>(null) }
    if (songActionTarget != null) lastSongActionTarget = songActionTarget

    var showAddToPlaylist by remember { mutableStateOf<Song?>(null) }
    var lastAddToPlaylist by remember { mutableStateOf<Song?>(null) }
    if (showAddToPlaylist != null) lastAddToPlaylist = showAddToPlaylist

    // Multi-select bulk action state
    var selectionMode by remember { mutableStateOf(false) }
    var selectedSongIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showEditMetadata by remember { mutableStateOf(false) }
    var editTargets by remember { mutableStateOf<List<Song>>(emptyList()) }
    var editTitle by remember { mutableStateOf("") }
    var editArtist by remember { mutableStateOf("") }
    var editAlbum by remember { mutableStateOf("") }
    var editGenre by remember { mutableStateOf("") }
    var editYear by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteTargets by remember { mutableStateOf<List<Song>>(emptyList()) }

    val exitSelectionMode: () -> Unit = {
        selectionMode = false
        selectedSongIds = emptySet()
    }
    val toggleSelectSong: (Long) -> Unit = { id ->
        selectedSongIds = if (id in selectedSongIds) selectedSongIds - id else selectedSongIds + id
    }
    val openEditMetadata: (List<Song>) -> Unit = { targets ->
        if (targets.isNotEmpty()) {
            editTargets = targets
            val first = targets.first()
            editTitle = if (targets.size == 1) first.title else ""
            editArtist = if (targets.size == 1) first.artistName else ""
            editAlbum = if (targets.size == 1) first.albumName else ""
            editGenre = if (targets.size == 1) first.genreName else ""
            editYear = if (targets.size == 1 && first.year > 0) first.year.toString() else ""
            showEditMetadata = true
        }
    }

    val showShareSheet: (List<Song>) -> Unit = { songs ->
        shareSongs(context, songs)
    }

    // Track full-screen Now Playing expanding drawer anchored to the mini-player bar.
    // Progress: 0f = collapsed inside the mini-player bar, 1f = expanded full screen.
    // The drawer's top edge rises UP from miniPlayerTopYPx -> 0f while its bottom stays clipped
    // cleanly at the mini-player bar, then settles flush to the bottom of the screen.
    var nowPlayingSheetOpen by remember { mutableStateOf(false) }
    val nowPlayingDensity = LocalDensity.current
    var nowPlayingMounted by remember { mutableStateOf(false) }
    var nowPlayingHeightPx by remember { mutableFloatStateOf(with(nowPlayingDensity) { 900.dp.toPx() }) }
    var miniPlayerOriginYPx by remember { mutableFloatStateOf(with(nowPlayingDensity) { 740.dp.toPx() }) }
    var miniPlayerBottomYPx by remember { mutableFloatStateOf(with(nowPlayingDensity) { 800.dp.toPx() }) }
    val drawerProgressAnim = remember { Animatable(0f) }
    var drawerDragging by remember { mutableStateOf(false) }
    var drawerDragProgress by remember { mutableFloatStateOf(0f) }

    val navigateTo: (ZuneRoute) -> Unit = { route ->
        if (route == ZuneRoute.NowPlaying) {
            exitSelectionMode()
            nowPlayingSheetOpen = true
        } else if (backStack.lastOrNull()?.key != route.key) {
            exitSelectionMode()
            nowPlayingSheetOpen = false
            navDirection = MetroNavDirection.ForwardIntoApp
            backStack.add(route)
        }
    }
    val navigateBack: () -> Unit = {
        if (nowPlayingSheetOpen) {
            nowPlayingSheetOpen = false
        } else {
            exitSelectionMode()
            if (backStack.size > 1) {
                navDirection = MetroNavDirection.BackwardIntoApp
                backStack.removeAt(backStack.lastIndex)
            }
        }
    }

    if (nowPlayingSheetOpen && !showEditMetadata && !showDeleteConfirm && songActionTarget == null && showAddToPlaylist == null) {
        BackHandler(enabled = true) { nowPlayingSheetOpen = false }
    }

    if (selectionMode && !showEditMetadata && !showDeleteConfirm && songActionTarget == null && showAddToPlaylist == null) {
        BackHandler(enabled = true) { exitSelectionMode() }
    }

    if (openNowPlayingSignal) {
        navigateTo(ZuneRoute.NowPlaying)
        onConsumedOpenNowPlaying()
    }

    val refreshAllPodcasts: () -> Unit = {
        if (!isRefreshingPodcasts) {
            scope.launch {
                isRefreshingPodcasts = true
                app.podcastRepository.refreshAllPodcasts()
                isRefreshingPodcasts = false
            }
        }
    }

    MetroTheme(colorScheme = colorScheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            MetroPredictiveBackHost(
                backStack = backStack.toList(),
                direction = navDirection,
                onBackCommit = navigateBack,
                contentKey = { it.key }
            ) { route ->
                val showChrome = route != ZuneRoute.NowPlaying
                val currentListSongs: List<Song> = when (route) {
                    ZuneRoute.Music -> music.songs
                    ZuneRoute.Audiobooks -> music.audiobooks
                    is ZuneRoute.AlbumDetail -> app.musicRepository.albumById(route.albumId, route.isAudiobook)?.songs ?: emptyList()
                    is ZuneRoute.ArtistDetail -> app.musicRepository.artistById(route.artistId, route.isAudiobook)?.songs ?: emptyList()
                    is ZuneRoute.GenreDetail -> app.musicRepository.songsInGenre(route.genreId, route.isAudiobook)
                    is ZuneRoute.FolderDetail -> app.musicRepository.songsInFolder(route.path, route.isAudiobook)
                    else -> emptyList()
                }
                val selectedSongs = music.allAudio.filter { it.id in selectedSongIds }
                val allSelectedAreAudiobooks = selectedSongs.isNotEmpty() && selectedSongs.all { it.id in audiobookIds }

                val appBarButtons = when {
                    !showChrome -> emptyList()
                    selectionMode && route.supportsMultiSelect() -> listOf(
                        MetroAppBarButton(
                            id = "bulk_share_btn",
                            label = "share",
                            iconRes = MetroIcons.Share,
                            enabled = selectedSongs.isNotEmpty(),
                            onClick = { showShareSheet(selectedSongs) }
                        ),
                        MetroAppBarButton(
                            id = "bulk_edit",
                            label = "edit",
                            iconRes = MetroIcons.Edit,
                            enabled = selectedSongs.isNotEmpty(),
                            onClick = { openEditMetadata(selectedSongs) }
                        ),
                        MetroAppBarButton(
                            id = "bulk_delete",
                            label = "delete",
                            iconRes = MetroIcons.Delete,
                            enabled = selectedSongs.isNotEmpty(),
                            onClick = {
                                deleteTargets = selectedSongs
                                showDeleteConfirm = true
                            }
                        ),
                        MetroAppBarButton(
                            id = "bulk_done",
                            label = "done",
                            iconRes = MetroIcons.Check,
                            onClick = exitSelectionMode
                        )
                    )
                    route == ZuneRoute.Home -> listOf(
                        MetroAppBarButton(
                            id = "shuffle_all",
                            label = "shuffle",
                            iconRes = ZuneIcons.Shuffle,
                            onClick = {
                                if (music.songs.isNotEmpty()) {
                                    app.playerController.playSongs(music.songs, shuffle = true)
                                    navigateTo(ZuneRoute.NowPlaying)
                                }
                            }
                        ),
                        MetroAppBarButton(
                            id = "now_playing",
                            label = if (playback.isPlaying) "playing" else "play",
                            iconRes = if (playback.isPlaying) ZuneIcons.GraphicEq else ZuneIcons.MusicNote,
                            onClick = { navigateTo(ZuneRoute.NowPlaying) }
                        ),
                        MetroAppBarButton(
                            id = "search",
                            label = "search",
                            iconRes = MetroIcons.Search,
                            onClick = { navigateTo(ZuneRoute.Search) }
                        )
                    )
                    route == ZuneRoute.Podcasts -> listOf(
                        MetroAppBarButton(
                            id = "discover",
                            label = "discover",
                            iconRes = ZuneIcons.Explore,
                            onClick = { navigateTo(ZuneRoute.Discover) }
                        ),
                        MetroAppBarButton(
                            id = "refresh",
                            label = "refresh",
                            iconRes = MetroIcons.Refresh,
                            onClick = refreshAllPodcasts
                        ),
                        MetroAppBarButton(
                            id = "search",
                            label = "search",
                            iconRes = MetroIcons.Search,
                            onClick = { navigateTo(ZuneRoute.Search) }
                        )
                    )
                    route == ZuneRoute.Music || route == ZuneRoute.Audiobooks -> listOf(
                        MetroAppBarButton(
                            id = "shuffle",
                            label = "shuffle",
                            iconRes = ZuneIcons.Shuffle,
                            onClick = {
                                val list = if (route == ZuneRoute.Audiobooks) music.audiobooks else music.songs
                                if (list.isNotEmpty()) {
                                    app.playerController.playSongs(list, shuffle = true)
                                    navigateTo(ZuneRoute.NowPlaying)
                                }
                            }
                        ),
                        MetroAppBarButton(
                            id = "search",
                            label = "search",
                            iconRes = MetroIcons.Search,
                            onClick = { navigateTo(ZuneRoute.Search) }
                        ),
                        MetroAppBarButton(
                            id = "rescan",
                            label = "rescan",
                            iconRes = MetroIcons.Refresh,
                            onClick = { scope.launch { app.musicRepository.refreshLibrary() } }
                        )
                    )
                    else -> listOf(
                        MetroAppBarButton(
                            id = "home",
                            label = "home",
                            iconRes = MetroIcons.Home,
                            onClick = {
                                exitSelectionMode()
                                while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                            }
                        ),
                        MetroAppBarButton(
                            id = "search",
                            label = "search",
                            iconRes = MetroIcons.Search,
                            onClick = { navigateTo(ZuneRoute.Search) }
                        )
                    )
                }

                val menuItems = when {
                    !showChrome -> emptyList()
                    selectionMode && route.supportsMultiSelect() -> listOf(
                        MetroAppBarMenuItem(
                            id = "bulk_audiobook",
                            label = if (allSelectedAreAudiobooks) "move to music" else "mark as audiobook+narration",
                            enabled = selectedSongs.isNotEmpty()
                        ) {
                            scope.launch {
                                app.musicRepository.setAudiobooks(selectedSongIds, !allSelectedAreAudiobooks)
                                exitSelectionMode()
                            }
                        },
                        MetroAppBarMenuItem(
                            id = "bulk_edit_menu",
                            label = "edit metadata",
                            enabled = selectedSongs.isNotEmpty()
                        ) { openEditMetadata(selectedSongs) },
                        MetroAppBarMenuItem(
                            id = "bulk_share",
                            label = "share selected",
                            enabled = selectedSongs.isNotEmpty()
                        ) {
                            showShareSheet(selectedSongs)
                        },
                        MetroAppBarMenuItem(
                            id = "bulk_send_watch",
                            label = "send to watch",
                            enabled = selectedSongs.isNotEmpty()
                        ) {
                            val targets = selectedSongs
                            scope.launch {
                                app.watchTransferManager.sendSongsToWatch(targets, audiobookIds)
                                exitSelectionMode()
                            }
                        },
                        MetroAppBarMenuItem(
                            id = "bulk_hide",
                            label = "hide selected",
                            enabled = selectedSongs.isNotEmpty()
                        ) {
                            val ids = selectedSongIds
                            scope.launch {
                                app.musicRepository.hideSongs(ids)
                                exitSelectionMode()
                            }
                        },
                        MetroAppBarMenuItem(
                            id = "bulk_delete_menu",
                            label = "delete selected",
                            enabled = selectedSongs.isNotEmpty()
                        ) {
                            deleteTargets = selectedSongs
                            showDeleteConfirm = true
                        },
                        MetroAppBarMenuItem(
                            id = "bulk_select_all",
                            label = if (currentListSongs.isNotEmpty() && selectedSongIds.containsAll(currentListSongs.map { it.id })) "clear selection" else "select all"
                        ) {
                            val ids = currentListSongs.map { it.id }.toSet()
                            selectedSongIds = if (ids.isNotEmpty() && selectedSongIds.containsAll(ids)) emptySet() else ids
                        }
                    )
                    route.supportsMultiSelect() -> listOf(
                        MetroAppBarMenuItem("select_multi", "select multiple") {
                            selectionMode = true
                            selectedSongIds = emptySet()
                        },
                        MetroAppBarMenuItem("eq", "equalizer") { navigateTo(ZuneRoute.Equalizer) },
                        MetroAppBarMenuItem("settings", "settings") { navigateTo(ZuneRoute.Settings) }
                    )
                    else -> listOf(
                        MetroAppBarMenuItem("eq", "equalizer") { navigateTo(ZuneRoute.Equalizer) },
                        MetroAppBarMenuItem("settings", "settings") { navigateTo(ZuneRoute.Settings) }
                    )
                }

                MetroScaffold(
                    appBarButtons = appBarButtons,
                    appBarMenuItems = menuItems,
                    showAppBar = showChrome && appBarButtons.isNotEmpty()
                ) { bottomBarPadding ->
                    val showExternalMini = showChrome &&
                        !selectionMode &&
                        themeSettings.showExternalMediaInMiniPlayer &&
                        externalMedia.hasActiveSession &&
                        !playback.isPlaying
                    val hasMiniPlayer = showExternalMini || (showChrome && playback.hasMedia && !selectionMode)
                    val totalBottomPadding = bottomBarPadding + if (hasMiniPlayer) 60.dp else 0.dp

                    Box(modifier = Modifier.fillMaxSize()) {
                        // Optional full-bleed browsing album artwork backdrop
                        if (themeSettings.showAlbumArtBackground && route != ZuneRoute.NowPlaying) {
                            val backdropUri = when (route) {
                                is ZuneRoute.AlbumDetail -> {
                                    albumArtworkOverrides[route.albumId]
                                        ?: app.musicRepository.albumById(route.albumId)?.artworkUri?.toString()
                                }
                                is ZuneRoute.ArtistDetail -> app.musicRepository.artistById(route.artistId)?.artworkUri?.toString()
                                is ZuneRoute.PodcastDetail -> podcasts.firstOrNull { it.uuid == route.uuid }?.artworkUrl
                                else -> {
                                    val cur = playback.currentItem
                                    val aid = cur?.songId?.let { sid -> music.allAudio.firstOrNull { it.id == sid }?.albumId }
                                    aid?.let { albumArtworkOverrides[it] } ?: cur?.artworkUri
                                }
                            }
                            if (!backdropUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = backdropUri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(if (colorScheme.isDark) 0.22f else 0.12f)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    colorScheme.background.copy(alpha = 0.55f),
                                                    colorScheme.background.copy(alpha = 0.85f)
                                                )
                                            )
                                        )
                                )
                            }
                        }
                        when (route) {
                            is ZuneRoute.Home -> HomePanoramaScreen(
                                music = music,
                                recentSongs = recentSongs,
                                songLastPlayedMs = songLastPlayedMs,
                                albumArtworkOverrides = albumArtworkOverrides,
                                favoriteCount = favoriteIds.size,
                                playlists = playlists,
                                podcasts = podcasts,
                                recentEpisodes = recentEpisodes,
                                newestEpisodes = allEpisodes.filter { !it.isArchived },
                                upNextEpisodes = upNext,
                                playback = playback,
                                bottomPadding = totalBottomPadding,
                                initialSectionIndex = if (themeSettings.startOnPins) 3 else 0,
                                pinnedHomeItems = pinnedHomeItems,
                                pinnedBarCentered = themeSettings.pinnedBarCentered,
                                showEqualizerOnHome = themeSettings.showEqualizerOnHome,
                                showDiscoverOnHome = themeSettings.showDiscoverOnHome,
                                onOpenPinnedItem = { pin ->
                                    when (pin.type) {
                                        "song" -> {
                                            val sid = pin.refId.toLongOrNull()
                                            val song = sid?.let { id -> music.allAudio.firstOrNull { it.id == id } }
                                            if (song != null) {
                                                app.playerController.playSongs(listOf(song), 0, false)
                                                navigateTo(ZuneRoute.NowPlaying)
                                            }
                                        }
                                        "album" -> pin.refId.toLongOrNull()?.let { navigateTo(ZuneRoute.AlbumDetail(it)) }
                                        "playlist" -> pin.refId.toLongOrNull()?.let { navigateTo(ZuneRoute.PlaylistDetail(it)) }
                                        "podcast" -> navigateTo(ZuneRoute.PodcastDetail(pin.refId))
                                        "episode" -> {
                                            val ep = allEpisodes.firstOrNull { it.uuid == pin.refId }
                                            if (ep != null) {
                                                app.playerController.playEpisode(ep, upNext)
                                                navigateTo(ZuneRoute.NowPlaying)
                                            }
                                        }
                                    }
                                },
                                onUnpinHomeItem = { pin ->
                                    app.pinnedHomeStore.unpin(pin.key)
                                    Toast.makeText(context, "unpinned from zumusika home.", Toast.LENGTH_SHORT).show()
                                },
                                onOpenMusic = { navigateTo(ZuneRoute.Music) },
                                onOpenAudiobooks = { navigateTo(ZuneRoute.Audiobooks) },
                                onOpenPodcasts = { navigateTo(ZuneRoute.Podcasts) },
                                onOpenPlaylists = { navigateTo(ZuneRoute.Playlists) },
                                onOpenFavorites = { navigateTo(ZuneRoute.SmartPlaylistDetail(SmartPlaylistType.FAVORITES)) },
                                onOpenDiscover = { navigateTo(ZuneRoute.Discover) },
                                onOpenOtherMediaApps = { navigateTo(ZuneRoute.OtherMediaApps) },
                                onOpenNowPlaying = { navigateTo(ZuneRoute.NowPlaying) },
                                onOpenEqualizer = { navigateTo(ZuneRoute.Equalizer) },
                                onOpenSettings = { navigateTo(ZuneRoute.Settings) },
                                onOpenAlbum = { navigateTo(ZuneRoute.AlbumDetail(it)) },
                                onOpenPodcast = { navigateTo(ZuneRoute.PodcastDetail(it)) },
                                onOpenPlaylist = { navigateTo(ZuneRoute.PlaylistDetail(it)) },
                                onPlaySong = { song, list ->
                                    app.playerController.playSongs(list, list.indexOf(song).coerceAtLeast(0))
                                    navigateTo(ZuneRoute.NowPlaying)
                                },
                                onPlayEpisode = { ep ->
                                    app.playerController.playEpisode(ep, upNext)
                                    navigateTo(ZuneRoute.NowPlaying)
                                },
                                onJumpQueueIndex = { idx ->
                                    app.playerController.skipToQueueIndex(idx)
                                    navigateTo(ZuneRoute.NowPlaying)
                                },
                                onRequestAudioPermission = onRequestAudioPermission
                            )

                            is ZuneRoute.Music -> MusicPivotScreen(
                                snapshot = music,
                                favoriteIds = favoriteIds,
                                albumArtworkOverrides = albumArtworkOverrides,
                                selectionMode = selectionMode,
                                selectedSongIds = selectedSongIds,
                                bottomPadding = totalBottomPadding,
                                onRequestPermission = onRequestAudioPermission,
                                onPlaySongs = { list, idx, shuffle ->
                                    app.playerController.playSongs(list, idx, shuffle)
                                    navigateTo(ZuneRoute.NowPlaying)
                                },
                                onOpenAlbum = { navigateTo(ZuneRoute.AlbumDetail(it)) },
                                onOpenAlbumActions = { albumActionTarget = it },
                                onOpenArtist = { navigateTo(ZuneRoute.ArtistDetail(it)) },
                                onOpenGenre = { navigateTo(ZuneRoute.GenreDetail(it)) },
                                onOpenFolder = { navigateTo(ZuneRoute.FolderDetail(it)) },
                                onToggleFavorite = { scope.launch { app.musicRepository.toggleFavorite(it) } },
                                onToggleSelectSong = toggleSelectSong,
                                onOpenSongActions = { songActionTarget = it }
                            )

                            is ZuneRoute.Audiobooks -> AudiobooksScreen(
                                snapshot = music,
                                favoriteIds = favoriteIds,
                                albumArtworkOverrides = albumArtworkOverrides,
                                selectionMode = selectionMode,
                                selectedSongIds = selectedSongIds,
                                bottomPadding = totalBottomPadding,
                                onPlaySongs = { list, idx, shuffle ->
                                    app.playerController.playSongs(list, idx, shuffle)
                                    navigateTo(ZuneRoute.NowPlaying)
                                },
                                onOpenAlbum = { navigateTo(ZuneRoute.AlbumDetail(it, isAudiobook = true)) },
                                onOpenAlbumActions = { albumActionTarget = it },
                                onOpenArtist = { navigateTo(ZuneRoute.ArtistDetail(it, isAudiobook = true)) },
                                onOpenGenre = { navigateTo(ZuneRoute.GenreDetail(it, isAudiobook = true)) },
                                onOpenFolder = { navigateTo(ZuneRoute.FolderDetail(it, isAudiobook = true)) },
                                onToggleSelectSong = toggleSelectSong,
                                onOpenSongActions = { songActionTarget = it }
                            )

                            is ZuneRoute.AlbumDetail -> {
                                val album = remember(music, route.albumId, route.isAudiobook) {
                                    app.musicRepository.albumById(route.albumId, route.isAudiobook)
                                }
                                if (album != null) {
                                    AlbumDetailScreen(
                                        album = album,
                                        favoriteIds = favoriteIds,
                                        artworkUriOverride = albumArtworkOverrides[album.id],
                                        artworkSearching = artworkSearchingAlbumId == album.id,
                                        artworkStatusMessage = artworkStatusByAlbum[album.id],
                                        selectionMode = selectionMode,
                                        selectedSongIds = selectedSongIds,
                                        bottomPadding = totalBottomPadding,
                                        onPlaySongs = { list, idx, shuffle ->
                                            app.playerController.playSongs(list, idx, shuffle)
                                            navigateTo(ZuneRoute.NowPlaying)
                                        },
                                        onOpenArtist = { navigateTo(ZuneRoute.ArtistDetail(it, route.isAudiobook)) },
                                        onOpenAlbumActions = { albumActionTarget = it },
                                        onSearchMissingArtwork = startArtworkSearch,
                                        onRemoveArtwork = confirmRemoveArtwork,
                                        onToggleSelectSong = toggleSelectSong,
                                        onOpenSongActions = { songActionTarget = it }
                                    )
                                } else {
                                    ZuneEmptyState("ALBUM", "album not found.")
                                }
                            }

                            is ZuneRoute.ArtistDetail -> {
                                val artist = remember(music, route.artistId, route.isAudiobook) {
                                    app.musicRepository.artistById(route.artistId, route.isAudiobook)
                                }
                                if (artist != null) {
                                    ArtistDetailScreen(
                                        artist = artist,
                                        favoriteIds = favoriteIds,
                                        albumArtworkOverrides = albumArtworkOverrides,
                                        selectionMode = selectionMode,
                                        selectedSongIds = selectedSongIds,
                                        bottomPadding = totalBottomPadding,
                                        onPlaySongs = { list, idx, shuffle ->
                                            app.playerController.playSongs(list, idx, shuffle)
                                            navigateTo(ZuneRoute.NowPlaying)
                                        },
                                        onOpenAlbum = { navigateTo(ZuneRoute.AlbumDetail(it, route.isAudiobook)) },
                                        onOpenAlbumActions = { albumActionTarget = it },
                                        onToggleSelectSong = toggleSelectSong,
                                        onOpenSongActions = { songActionTarget = it }
                                    )
                                } else {
                                    ZuneEmptyState("ARTIST", "artist not found.")
                                }
                            }

                            is ZuneRoute.GenreDetail -> {
                                val genre = remember(music, route.genreId, route.isAudiobook) {
                                    app.musicRepository.genreById(route.genreId, route.isAudiobook)
                                }
                                val songs = remember(music, route.genreId, route.isAudiobook) {
                                    app.musicRepository.songsInGenre(route.genreId, route.isAudiobook)
                                }
                                SongCollectionScreen(
                                    eyebrow = "GENRE",
                                    title = genre?.name ?: "genre",
                                    songs = songs,
                                    favoriteIds = favoriteIds,
                                    selectionMode = selectionMode,
                                    selectedSongIds = selectedSongIds,
                                    bottomPadding = totalBottomPadding,
                                    continuumKey = "genre_${route.genreId}",
                                    onPlaySongs = { list, idx, shuffle ->
                                        app.playerController.playSongs(list, idx, shuffle)
                                        navigateTo(ZuneRoute.NowPlaying)
                                    },
                                    onToggleSelectSong = toggleSelectSong,
                                    onOpenSongActions = { songActionTarget = it }
                                )
                            }

                            is ZuneRoute.FolderDetail -> {
                                val songs = remember(music, route.path, route.isAudiobook) {
                                    app.musicRepository.songsInFolder(route.path, route.isAudiobook)
                                }
                                SongCollectionScreen(
                                    eyebrow = "FOLDER",
                                    title = java.io.File(route.path).name.ifBlank { route.path },
                                    songs = songs,
                                    favoriteIds = favoriteIds,
                                    selectionMode = selectionMode,
                                    selectedSongIds = selectedSongIds,
                                    bottomPadding = totalBottomPadding,
                                    onPlaySongs = { list, idx, shuffle ->
                                        app.playerController.playSongs(list, idx, shuffle)
                                        navigateTo(ZuneRoute.NowPlaying)
                                    },
                                    onToggleSelectSong = toggleSelectSong,
                                    onOpenSongActions = { songActionTarget = it }
                                )
                            }

                            is ZuneRoute.Playlists -> PlaylistsPivotScreen(
                                playlists = playlists,
                                bottomPadding = totalBottomPadding,
                                onOpenPlaylist = { navigateTo(ZuneRoute.PlaylistDetail(it)) },
                                onOpenSmartPlaylist = { navigateTo(ZuneRoute.SmartPlaylistDetail(it)) },
                                onCreatePlaylist = { name -> scope.launch { app.musicRepository.createPlaylist(name) } },
                                onTogglePin = { id, pin -> scope.launch { app.musicRepository.setPlaylistPinned(id, pin) } },
                                onDeletePlaylist = { id -> scope.launch { app.musicRepository.deletePlaylist(id) } },
                                pinnedHomeKeys = pinnedHomeKeys,
                                onTogglePinHome = { pl ->
                                    togglePinHome(
                                        PinnedHomeItem(
                                            key = "playlist:${pl.id}",
                                            type = "playlist",
                                            refId = pl.id.toString(),
                                            title = pl.name,
                                            subtitle = "${pl.songCount} items"
                                        )
                                    )
                                }
                            )

                            is ZuneRoute.PlaylistDetail -> {
                                val pl = playlists.firstOrNull { it.id == route.playlistId }
                                val songs by app.musicRepository.observePlaylistSongs(route.playlistId)
                                    .collectAsState(initial = emptyList())
                                SongCollectionScreen(
                                    eyebrow = "PLAYLIST",
                                    title = pl?.name ?: "playlist",
                                    songs = songs,
                                    favoriteIds = favoriteIds,
                                    selectionMode = selectionMode,
                                    selectedSongIds = selectedSongIds,
                                    bottomPadding = totalBottomPadding,
                                    continuumKey = "playlist_${route.playlistId}",
                                    onPlaySongs = { list, idx, shuffle ->
                                        app.playerController.playSongs(list, idx, shuffle)
                                        navigateTo(ZuneRoute.NowPlaying)
                                    },
                                    onToggleSelectSong = toggleSelectSong,
                                    onOpenSongActions = { songActionTarget = it }
                                )
                            }

                            is ZuneRoute.SmartPlaylistDetail -> {
                                val songs by app.musicRepository.observeSmartPlaylist(route.type)
                                    .collectAsState(initial = emptyList())
                                SongCollectionScreen(
                                    eyebrow = "SMART PLAYLIST",
                                    title = route.type.label,
                                    songs = songs,
                                    favoriteIds = favoriteIds,
                                    selectionMode = selectionMode,
                                    selectedSongIds = selectedSongIds,
                                    bottomPadding = totalBottomPadding,
                                    continuumKey = "smart_${route.type.id}",
                                    onPlaySongs = { list, idx, shuffle ->
                                        app.playerController.playSongs(list, idx, shuffle)
                                        navigateTo(ZuneRoute.NowPlaying)
                                    },
                                    onToggleSelectSong = toggleSelectSong,
                                    onOpenSongActions = { songActionTarget = it }
                                )
                            }

                            is ZuneRoute.Podcasts -> PodcastsPivotScreen(
                                podcasts = podcasts,
                                episodes = allEpisodes,
                                upNext = upNext,
                                downloads = downloads,
                                bookmarks = bookmarks,
                                isRefreshing = isRefreshingPodcasts,
                                bottomPadding = totalBottomPadding,
                                onOpenPodcast = { navigateTo(ZuneRoute.PodcastDetail(it)) },
                                onOpenDiscover = { navigateTo(ZuneRoute.Discover) },
                                onRefreshAll = refreshAllPodcasts,
                                onPlayEpisode = { ep, queue ->
                                    app.playerController.playEpisode(ep, queue)
                                    navigateTo(ZuneRoute.NowPlaying)
                                },
                                onDownloadEpisode = { app.podcastRepository.downloader.enqueueDownload(it) },
                                onDeleteDownload = { app.podcastRepository.downloader.deleteDownload(it) },
                                onToggleStar = { ep -> scope.launch { app.podcastRepository.setEpisodeStarred(ep.uuid, !ep.isStarred) } },
                                onTogglePlayed = { ep -> scope.launch { app.podcastRepository.setEpisodePlayed(ep.uuid, !ep.isPlayed) } },
                                onSetEpisodesPlayed = { uuids, played ->
                                    scope.launch { app.podcastRepository.setEpisodesPlayed(uuids, played) }
                                },
                                onToggleArchive = { ep -> scope.launch { app.podcastRepository.setEpisodeArchived(ep.uuid, !ep.isArchived) } },
                                onAddUpNext = { ep -> scope.launch { app.podcastRepository.addToUpNext(ep.uuid) } },
                                onRemoveUpNext = { ep -> scope.launch { app.podcastRepository.removeFromUpNext(ep.uuid) } },
                                onClearUpNext = { scope.launch { app.podcastRepository.clearUpNext() } },
                                onJumpBookmark = { bm ->
                                    scope.launch {
                                        val ep = app.podcastRepository.getEpisode(bm.episodeUuid)
                                        if (ep != null) {
                                            app.playerController.playQueue(
                                                items = listOf(ZuneMediaItem.fromEpisode(ep)),
                                                startIndex = 0,
                                                startPositionMs = bm.timeMs
                                            )
                                            navigateTo(ZuneRoute.NowPlaying)
                                        }
                                    }
                                },
                                onDeleteBookmark = { id -> scope.launch { app.podcastRepository.deleteBookmark(id) } },
                                pinnedHomeKeys = pinnedHomeKeys,
                                onTogglePinPodcastHome = { pod ->
                                    togglePinHome(
                                        PinnedHomeItem(
                                            key = "podcast:${pod.uuid}",
                                            type = "podcast",
                                            refId = pod.uuid,
                                            title = pod.title,
                                            subtitle = pod.author,
                                            artworkUri = pod.artworkUrl
                                        )
                                    )
                                },
                                onTogglePinEpisodeHome = { ep ->
                                    togglePinHome(
                                        PinnedHomeItem(
                                            key = "episode:${ep.uuid}",
                                            type = "episode",
                                            refId = ep.uuid,
                                            title = ep.title,
                                            subtitle = ep.podcastTitle,
                                            artworkUri = ep.artworkUrl
                                        )
                                    )
                                },
                                onSearchDirectory = { app.podcastRepository.searchDirectory(it) },
                                onLoadCharts = { app.podcastRepository.fetchTopCharts() },
                                onSubscribeFeed = { url -> app.podcastRepository.subscribeByFeedUrl(url) != null },
                                onImportOpmlFile = onPickOpmlImportFile
                            )

                            is ZuneRoute.PodcastDetail -> {
                                val pod = podcasts.firstOrNull { it.uuid == route.uuid }
                                val eps by app.podcastRepository.observeEpisodesForPodcast(route.uuid)
                                    .collectAsState(initial = emptyList())
                                if (pod != null) {
                                    PodcastDetailScreen(
                                        podcast = pod,
                                        episodes = eps,
                                        bottomPadding = totalBottomPadding,
                                        onRefresh = { scope.launch { app.podcastRepository.refreshPodcast(pod.uuid) } },
                                        onTogglePin = { pin -> scope.launch { app.podcastRepository.setPodcastPinned(pod.uuid, pin) } },
                                        onToggleAutoDownload = { auto -> scope.launch { app.podcastRepository.setAutoDownload(pod.uuid, auto) } },
                                        onUpdateEffects = { speed, trim, boost ->
                                            scope.launch { app.podcastRepository.updatePodcastEffects(pod.uuid, speed, trim, boost) }
                                        },
                                        onUnsubscribe = {
                                            scope.launch {
                                                app.podcastRepository.unsubscribe(pod.uuid)
                                                navigateBack()
                                            }
                                        },
                                        onPlayEpisode = { ep, queue ->
                                            app.playerController.playEpisode(ep, queue)
                                            navigateTo(ZuneRoute.NowPlaying)
                                        },
                                        onDownloadEpisode = { app.podcastRepository.downloader.enqueueDownload(it) },
                                        onDeleteDownload = { app.podcastRepository.downloader.deleteDownload(it) },
                                        onToggleStar = { ep -> scope.launch { app.podcastRepository.setEpisodeStarred(ep.uuid, !ep.isStarred) } },
                                        onTogglePlayed = { ep -> scope.launch { app.podcastRepository.setEpisodePlayed(ep.uuid, !ep.isPlayed) } },
                                        onSetEpisodesPlayed = { uuids, played ->
                                            scope.launch { app.podcastRepository.setEpisodesPlayed(uuids, played) }
                                        },
                                        onToggleArchive = { ep -> scope.launch { app.podcastRepository.setEpisodeArchived(ep.uuid, !ep.isArchived) } },
                                        onAddUpNext = { ep -> scope.launch { app.podcastRepository.addToUpNext(ep.uuid) } },
                                        pinnedHomeKeys = pinnedHomeKeys,
                                        onTogglePinPodcastHome = { p ->
                                            togglePinHome(
                                                PinnedHomeItem(
                                                    key = "podcast:${p.uuid}",
                                                    type = "podcast",
                                                    refId = p.uuid,
                                                    title = p.title,
                                                    subtitle = p.author,
                                                    artworkUri = p.artworkUrl
                                                )
                                            )
                                        },
                                        onTogglePinEpisodeHome = { ep ->
                                            togglePinHome(
                                                PinnedHomeItem(
                                                    key = "episode:${ep.uuid}",
                                                    type = "episode",
                                                    refId = ep.uuid,
                                                    title = ep.title,
                                                    subtitle = ep.podcastTitle,
                                                    artworkUri = ep.artworkUrl
                                                )
                                            )
                                        }
                                    )
                                } else {
                                    ZuneEmptyState("PODCAST", "show not found.")
                                }
                            }

                            is ZuneRoute.Discover -> DiscoverPivotScreen(
                                subscribedFeedUrls = podcasts.map { it.feedUrl }.toSet(),
                                bottomPadding = totalBottomPadding,
                                onSearch = { app.podcastRepository.searchDirectory(it) },
                                onLoadCharts = { app.podcastRepository.fetchTopCharts() },
                                onSubscribeFeed = { url -> app.podcastRepository.subscribeByFeedUrl(url) != null },
                                onImportOpmlFile = onPickOpmlImportFile,
                                onOpenPodcasts = { navigateTo(ZuneRoute.Podcasts) }
                            )

                            is ZuneRoute.NowPlaying -> {
                                val currentEpUuid = playback.currentItem?.episodeUuid
                                val epObj = allEpisodes.firstOrNull { it.uuid == currentEpUuid }
                                val epBookmarks = remember(bookmarks, currentEpUuid) {
                                    if (currentEpUuid == null) emptyList() else bookmarks.filter { it.episodeUuid == currentEpUuid }
                                }
                                val isFav = playback.currentItem?.songId?.let { it in favoriteIds } == true
                                NowPlayingScreen(
                                    playback = playback,
                                    isCurrentFavorite = isFav,
                                    episodeNotes = epObj?.description ?: "",
                                    bookmarks = epBookmarks,
                                    onTogglePlayPause = { app.playerController.togglePlayPause() },
                                    onSkipNext = { app.playerController.skipNext() },
                                    onSkipPrev = { app.playerController.skipPrevious() },
                                    onSeekTo = { app.playerController.seekTo(it) },
                                    onToggleShuffle = { app.playerController.toggleShuffle() },
                                    onCycleRepeat = { app.playerController.cycleRepeatMode() },
                                    onToggleFavorite = {
                                        val sid = playback.currentItem?.songId ?: return@NowPlayingScreen
                                        if (sid > 0L) scope.launch { app.musicRepository.toggleFavorite(sid) }
                                    },
                                    onSetSpeed = { app.playerController.setPlaybackSpeed(it) },
                                    onSetTrimSilence = { app.playerController.setTrimSilenceMode(it) },
                                    onSetVolumeBoost = { app.playerController.setVolumeBoost(it) },
                                    onAddBookmark = { note ->
                                        val ep = epObj ?: return@NowPlayingScreen
                                        scope.launch { app.podcastRepository.addBookmark(ep, playback.positionMs, note) }
                                    },
                                    onSetSleepMinutes = { app.playerController.setSleepTimerMinutes(it) },
                                    onSetSleepEndOfTrack = { app.playerController.setSleepTimerEndOfTrack() },
                                    onCancelSleepTimer = { app.playerController.cancelSleepTimer() },
                                    onOpenEqualizer = { navigateTo(ZuneRoute.Equalizer) },
                                    onJumpQueueIndex = { app.playerController.skipToQueueIndex(it) },
                                    onRemoveQueueIndex = { app.playerController.removeFromQueue(it) }
                                )
                            }

                            is ZuneRoute.Search -> SearchScreen(
                                localPodcasts = podcasts,
                                bottomPadding = totalBottomPadding,
                                onSearchMusic = { app.musicRepository.search(it) },
                                onSearchOnlinePodcasts = { app.podcastRepository.searchDirectory(it) },
                                onSubscribeFeed = { url -> app.podcastRepository.subscribeByFeedUrl(url) != null },
                                onPlaySong = { song, list ->
                                    app.playerController.playSongs(list, list.indexOf(song).coerceAtLeast(0))
                                    navigateTo(ZuneRoute.NowPlaying)
                                },
                                onOpenAlbum = { navigateTo(ZuneRoute.AlbumDetail(it)) },
                                onOpenArtist = { navigateTo(ZuneRoute.ArtistDetail(it)) },
                                onOpenPodcast = { navigateTo(ZuneRoute.PodcastDetail(it)) }
                            )

                            is ZuneRoute.Equalizer -> EqualizerScreen(
                                effects = audioEffects,
                                bottomPadding = totalBottomPadding,
                                onToggleEnabled = { app.audioEffects.setEnabled(it) },
                                onSetBandLevel = { idx, level -> app.audioEffects.setBandLevel(idx, level) },
                                onApplyPreset = { app.audioEffects.applyPreset(it) },
                                onSetBassBoost = { app.audioEffects.setBassBoost(it) },
                                onSetVirtualizer = { app.audioEffects.setVirtualizer(it) },
                                onSetLoudness = { app.audioEffects.setLoudnessGainMb(it) }
                            )

                            is ZuneRoute.Settings -> SettingsPivotScreen(
                                reliability = app.playerController.reliabilityStatus(),
                                themeSettings = themeSettings,
                                skipBackSecs = skipBackSecs,
                                skipForwardSecs = skipForwardSecs,
                                intelligentResumeRewind = intelligentResume,
                                duckOnNotifications = duckOnNotif,
                                defaultTrimSilence = defaultTrim,
                                minSongDurationSec = minSongDur,
                                hiddenSongsCount = music.hiddenSongs.size,
                                podcastStorageBytes = remember(downloads) { app.podcastRepository.downloader.totalStorageBytes() },
                                bottomPadding = totalBottomPadding,
                                onSetPolarity = { app.themePreferences.setPolarity(it) },
                                onSetAccent = { app.themePreferences.setAccent(it) },
                                onSetCustomAccent = { app.themePreferences.setCustomAccent(it) },
                                onSetSanzoRecipe = { idx, useBg -> app.themePreferences.setSanzoRecipe(idx, useBg) },
                                onSetFunMode = { app.themePreferences.setFunMode(it) },
                                onSetShowAlbumArtBackground = { app.themePreferences.setShowAlbumArtBackground(it) },
                                onSetStartOnPins = { app.themePreferences.setStartOnPins(it) },
                                onSetShowEqualizerOnHome = { app.themePreferences.setShowEqualizerOnHome(it) },
                                onSetShowDiscoverOnHome = { app.themePreferences.setShowDiscoverOnHome(it) },
                                onSetPinnedBarCentered = { app.themePreferences.setPinnedBarCentered(it) },
                                onSetShowExternalMediaInMiniPlayer = { app.themePreferences.setShowExternalMediaInMiniPlayer(it) },
                                hasNotificationAccess = externalMedia.hasNotificationAccess,
                                onOpenNotificationAccessSettings = { app.externalMediaController.openNotificationAccessSettings(context) },
                                onSetSkipBackSecs = { app.podcastRepository.preferences.setSkipBackSecs(it) },
                                onSetSkipForwardSecs = { app.podcastRepository.preferences.setSkipForwardSecs(it) },
                                onSetIntelligentResume = { app.podcastRepository.preferences.setIntelligentResumeRewind(it) },
                                onSetDuckOnNotifications = { app.podcastRepository.preferences.setDuckOnNotifications(it) },
                                onSetDefaultTrimSilence = { app.podcastRepository.preferences.setDefaultTrimSilence(it) },
                                onSetMinSongDurationSec = {
                                    app.musicRepository.preferences.setMinDurationSec(it)
                                    scope.launch { app.musicRepository.refreshLibrary() }
                                },
                                onRescanMusic = { scope.launch { app.musicRepository.refreshLibrary() } },
                                onOpenHiddenSongs = { navigateTo(ZuneRoute.HiddenSongs) },
                                onPickPreferencesExportFile = onPickPreferencesExportFile,
                                onPickPreferencesImportFile = onPickPreferencesImportFile,
                                preferencesBackupStatus = preferencesBackupStatus,
                                onExportOpml = { app.podcastRepository.exportOpml() },
                                onImportOpml = { app.podcastRepository.importOpml(it) },
                                onPickOpmlImportFile = onPickOpmlImportFile,
                                onPickOpmlExportFile = onPickOpmlExportFile,
                                opmlImportStatus = opmlImportStatus,
                                onRequestNotificationPermission = onRequestNotificationPermission
                            )

                            is ZuneRoute.HiddenSongs -> HiddenSongsScreen(
                                hiddenSongs = music.hiddenSongs,
                                bottomPadding = totalBottomPadding,
                                onUnhideSong = { id -> scope.launch { app.musicRepository.unhideSong(id) } },
                                onUnhideAll = {
                                    val ids = music.hiddenSongs.map { it.id }
                                    scope.launch { app.musicRepository.unhideSongs(ids) }
                                }
                            )

                            is ZuneRoute.OtherMediaApps -> OtherMediaAppsScreen(
                                externalState = externalMedia,
                                bottomPadding = totalBottomPadding,
                                onRefresh = { app.externalMediaController.refresh() },
                                onGrantAccess = { app.externalMediaController.openNotificationAccessSettings(context) },
                                onTogglePlayPause = { app.externalMediaController.togglePlayPause() },
                                onSkipPrev = { app.externalMediaController.skipPrevious() },
                                onSkipNext = { app.externalMediaController.skipNext() },
                                onSeekTo = { app.externalMediaController.seekTo(it) },
                                onSelectApp = { app.externalMediaController.selectPackage(it) },
                                onOpenApp = { app.externalMediaController.openApp(it) }
                            )
                        }

                        if (showExternalMini) {
                            ZuneExternalMiniPlayerBar(
                                external = externalMedia,
                                onOpenOtherMedia = { navigateTo(ZuneRoute.OtherMediaApps) },
                                onTogglePlayPause = { app.externalMediaController.togglePlayPause() },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = bottomBarPadding)
                            )
                        } else if (hasMiniPlayer) {
                            val effectiveMiniPlayback = remember(playback, albumArtworkOverrides, music.allAudio) {
                                val cur = playback.currentItem
                                val aid = cur?.songId?.let { sid -> music.allAudio.firstOrNull { it.id == sid }?.albumId }
                                val ov = aid?.let { albumArtworkOverrides[it] }
                                if (cur != null && ov != null && !cur.isPodcast) {
                                    playback.copy(
                                        queue = playback.queue.mapIndexed { idx, q ->
                                            if (idx == playback.currentIndex) q.copy(artworkUri = ov) else q
                                        }
                                    )
                                } else playback
                            }
                            ZuneMiniPlayerBar(
                                playback = effectiveMiniPlayback,
                                onOpenNowPlaying = { navigateTo(ZuneRoute.NowPlaying) },
                                onTogglePlayPause = { app.playerController.togglePlayPause() },
                                onDragOpenStart = {
                                    drawerDragProgress = 0f
                                    drawerDragging = true
                                    nowPlayingMounted = true
                                },
                                onDragOpenDelta = { delta ->
                                    val span = miniPlayerOriginYPx.coerceAtLeast(1f)
                                    // Dragging UP (negative delta) increases drawer progress 0f -> 1f
                                    drawerDragProgress = (drawerDragProgress - (delta / span)).coerceIn(0f, 1f)
                                },
                                onDragOpenEnd = { lastDelta ->
                                    val releaseP = drawerDragProgress
                                    val shouldOpen = releaseP > 0.16f || lastDelta < -18f
                                    scope.launch {
                                        drawerProgressAnim.snapTo(releaseP)
                                        drawerDragging = false
                                        if (shouldOpen) {
                                            nowPlayingSheetOpen = true
                                            drawerProgressAnim.animateTo(
                                                targetValue = 1f,
                                                animationSpec = tween(250, easing = MetroCurves.FastOutSlowInMetro)
                                            )
                                        } else {
                                            drawerProgressAnim.animateTo(
                                                targetValue = 0f,
                                                animationSpec = tween(190, easing = MetroCurves.TurnstileExitEasing)
                                            )
                                            nowPlayingMounted = false
                                            nowPlayingSheetOpen = false
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = bottomBarPadding)
                                    .onGloballyPositioned { coords ->
                                        val y = coords.positionInRoot().y
                                        if (y > 100f) {
                                            miniPlayerOriginYPx = y
                                            miniPlayerBottomYPx = y + coords.size.height.toFloat()
                                        }
                                    }
                            )
                        }
                    }
                }
            }

            // TRUE expanding drawer anchored to the mini-player bar!
            // At progress = 0f: drawer height is 0 right at miniPlayerOriginYPx.
            // As progress grows 0f -> 1f: top edge rises upward from the bar to 0f while the bottom
            // stays clipped cleanly at miniPlayerBottomYPx (then settles flush to the bottom edge).
            LaunchedEffect(nowPlayingSheetOpen) {
                if (drawerDragging) return@LaunchedEffect
                if (nowPlayingSheetOpen) {
                    if (!nowPlayingMounted) {
                        drawerProgressAnim.snapTo(0f)
                        nowPlayingMounted = true
                    }
                    drawerProgressAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(280, easing = MetroCurves.FastOutSlowInMetro)
                    )
                } else if (nowPlayingMounted) {
                    drawerProgressAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(220, easing = MetroCurves.TurnstileExitEasing)
                    )
                    nowPlayingMounted = false
                }
            }
            if (nowPlayingMounted) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(25f)
                        .onSizeChanged {
                            if (it.height > 0) nowPlayingHeightPx = it.height.toFloat()
                        }
                        .layout { measurable, constraints ->
                            val fullW = constraints.maxWidth
                            val fullH = constraints.maxHeight
                            val p = (if (drawerDragging) drawerDragProgress else drawerProgressAnim.value)
                                .coerceIn(0f, 1f)
                            val topY = (miniPlayerOriginYPx.coerceAtMost(fullH.toFloat()) * (1f - p)).toInt()
                            val botStart = miniPlayerBottomYPx.coerceIn(miniPlayerOriginYPx, fullH.toFloat())
                            val bottomY = (botStart + (fullH.toFloat() - botStart) * p).toInt()
                            val drawerH = (bottomY - topY).coerceIn(0, fullH)
                            // Measure NowPlayingScreen at full height so artwork/text NEVER squash while unfolding!
                            val placeable = measurable.measure(
                                Constraints.fixed(width = fullW, height = fullH)
                            )
                            layout(fullW, fullH) {
                                placeable.placeWithLayer(0, topY) {
                                    clip = true
                                }
                                // Clip bottom edge visually by constraining placement via wrapper below
                                @Suppress("UNUSED_EXPRESSION")
                                drawerH
                            }
                        }
                ) {
                    val pNow = (if (drawerDragging) drawerDragProgress else drawerProgressAnim.value)
                        .coerceIn(0f, 1f)
                    val topYNow = miniPlayerOriginYPx * (1f - pNow)
                    val botStartNow = miniPlayerBottomYPx.coerceIn(miniPlayerOriginYPx, nowPlayingHeightPx)
                    val bottomYNow = botStartNow + (nowPlayingHeightPx - botStartNow) * pNow
                    val visibleHeightDp = with(nowPlayingDensity) {
                        (bottomYNow - topYNow).coerceAtLeast(0f).toDp()
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(visibleHeightDp)
                            .clipToBounds()
                    ) {
                        val currentEpUuid = playback.currentItem?.episodeUuid
                        val epObj = allEpisodes.firstOrNull { it.uuid == currentEpUuid }
                        val epBookmarks = remember(bookmarks, currentEpUuid) {
                            if (currentEpUuid == null) emptyList() else bookmarks.filter { it.episodeUuid == currentEpUuid }
                        }
                        val isFav = playback.currentItem?.songId?.let { it in favoriteIds } == true
                        val effectivePlayback = remember(playback, albumArtworkOverrides, music.allAudio) {
                            val cur = playback.currentItem
                            val aid = cur?.songId?.let { sid -> music.allAudio.firstOrNull { it.id == sid }?.albumId }
                            val ov = aid?.let { albumArtworkOverrides[it] }
                            if (cur != null && ov != null && !cur.isPodcast) {
                                playback.copy(
                                    queue = playback.queue.mapIndexed { idx, q ->
                                        if (idx == playback.currentIndex) q.copy(artworkUri = ov) else q
                                    }
                                )
                            } else playback
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(with(nowPlayingDensity) { nowPlayingHeightPx.toDp() })
                        ) {
                            NowPlayingScreen(
                                playback = effectivePlayback,
                                isCurrentFavorite = isFav,
                                episodeNotes = epObj?.description ?: "",
                                bookmarks = epBookmarks,
                                onTogglePlayPause = { app.playerController.togglePlayPause() },
                                onSkipNext = { app.playerController.skipNext() },
                                onSkipPrev = { app.playerController.skipPrevious() },
                                onSeekTo = { app.playerController.seekTo(it) },
                                onToggleShuffle = { app.playerController.toggleShuffle() },
                                onCycleRepeat = { app.playerController.cycleRepeatMode() },
                                onToggleFavorite = {
                                    val sid = playback.currentItem?.songId ?: return@NowPlayingScreen
                                    if (sid > 0L) scope.launch { app.musicRepository.toggleFavorite(sid) }
                                },
                                onSetSpeed = { app.playerController.setPlaybackSpeed(it) },
                                onSetTrimSilence = { app.playerController.setTrimSilenceMode(it) },
                                onSetVolumeBoost = { app.playerController.setVolumeBoost(it) },
                                onAddBookmark = { note ->
                                    val ep = epObj ?: return@NowPlayingScreen
                                    scope.launch { app.podcastRepository.addBookmark(ep, playback.positionMs, note) }
                                },
                                onSetSleepMinutes = { app.playerController.setSleepTimerMinutes(it) },
                                onSetSleepEndOfTrack = { app.playerController.setSleepTimerEndOfTrack() },
                                onCancelSleepTimer = { app.playerController.cancelSleepTimer() },
                                onOpenEqualizer = { navigateTo(ZuneRoute.Equalizer) },
                                onJumpQueueIndex = { app.playerController.skipToQueueIndex(it) },
                                onMoveQueueItem = { from, to -> app.playerController.moveQueueItem(from, to) },
                                onRemoveQueueIndices = { indices -> app.playerController.removeQueueIndices(indices) },
                                onRemoveQueueIndex = { app.playerController.removeFromQueue(it) },
                                onDismiss = { nowPlayingSheetOpen = false },
                                onCollapseDragStart = {
                                    drawerDragProgress = 1f
                                    drawerDragging = true
                                },
                                onCollapseDragDelta = { delta ->
                                    val span = miniPlayerOriginYPx.coerceAtLeast(1f)
                                    // Dragging DOWN (positive delta) collapses drawer progress 1f -> 0f
                                    drawerDragProgress = (drawerDragProgress - (delta / span)).coerceIn(0f, 1f)
                                },
                                onCollapseDragEnd = { lastDelta ->
                                    val releaseP = drawerDragProgress
                                    val shouldClose = releaseP < 0.78f || lastDelta > 20f
                                    scope.launch {
                                        drawerProgressAnim.snapTo(releaseP)
                                        drawerDragging = false
                                        if (shouldClose) {
                                            nowPlayingSheetOpen = false
                                            drawerProgressAnim.animateTo(
                                                targetValue = 0f,
                                                animationSpec = tween(220, easing = MetroCurves.TurnstileExitEasing)
                                            )
                                            nowPlayingMounted = false
                                        } else {
                                            drawerProgressAnim.animateTo(
                                                targetValue = 1f,
                                                animationSpec = tween(200, easing = MetroCurves.FastOutSlowInMetro)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                        if (pNow < 0.99f) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(colorScheme.accent)
                            )
                        }
                    }
                }
            }

            // Full-width sliding long-press popup with smooth slide-up / slide-down animation
            ZuneSlidingModal(
                visible = songActionTarget != null,
                title = lastSongActionTarget?.title ?: "",
                onDismiss = { songActionTarget = null }
            ) {
                val song = lastSongActionTarget ?: return@ZuneSlidingModal
                val isFav = song.id in favoriteIds
                val isAudiobook = song.id in audiobookIds
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZuneSheetActionButton(
                        text = "play next",
                        accentFilled = true,
                        onClick = {
                            app.playerController.addNext(ZuneMediaItem.fromSong(song))
                            songActionTarget = null
                        }
                    )
                    ZuneSheetActionButton(
                        text = "add to queue",
                        onClick = {
                            app.playerController.appendToQueue(ZuneMediaItem.fromSong(song))
                            songActionTarget = null
                        }
                    )
                    ZuneSheetActionButton(
                        text = "mark as audiobook+narration",
                        checked = isAudiobook,
                        onClick = {
                            scope.launch { app.musicRepository.toggleAudiobook(song.id) }
                            songActionTarget = null
                        }
                    )
                    ZuneSheetActionButton(
                        text = if (isFav) "favorited" else "add to favorites",
                        checked = isFav,
                        onClick = {
                            scope.launch { app.musicRepository.toggleFavorite(song.id) }
                            songActionTarget = null
                        }
                    )
                    ZuneSheetActionButton(
                        text = "add to playlist",
                        onClick = {
                            showAddToPlaylist = song
                            songActionTarget = null
                        }
                    )
                    ZuneSheetActionButton(
                        text = "share",
                        onClick = {
                            showShareSheet(listOf(song))
                            songActionTarget = null
                        }
                    )
                    val isSongPinnedHome = "song:${song.id}" in pinnedHomeKeys
                    ZuneSheetActionButton(
                        text = if (isSongPinnedHome) "unpin from zumusika home" else "pin to zumusika home",
                        checked = isSongPinnedHome,
                        onClick = {
                            togglePinHome(
                                PinnedHomeItem(
                                    key = "song:${song.id}",
                                    type = "song",
                                    refId = song.id.toString(),
                                    title = song.title,
                                    subtitle = song.displayArtist,
                                    artworkUri = albumArtworkOverrides[song.albumId] ?: song.albumArtUri.toString()
                                )
                            )
                            songActionTarget = null
                        }
                    )
                    ZuneSheetActionButton(
                        text = "send to watch",
                        onClick = {
                            scope.launch {
                                app.watchTransferManager.sendSongsToWatch(listOf(song), audiobookIds)
                            }
                            songActionTarget = null
                        }
                    )
                    ZuneSheetActionButton(
                        text = "edit metadata",
                        onClick = {
                            openEditMetadata(listOf(song))
                            songActionTarget = null
                        }
                    )
                    ZuneSheetActionButton(
                        text = "delete",
                        destructive = true,
                        onClick = {
                            deleteTargets = listOf(song)
                            showDeleteConfirm = true
                            songActionTarget = null
                        }
                    )
                }
            }

            // Sliding long-press popup for albums ("play all", "send to watch", "search for missing album artwork")
            ZuneSlidingModal(
                visible = albumActionTarget != null,
                title = lastAlbumActionTarget?.title ?: "",
                onDismiss = { albumActionTarget = null }
            ) {
                val album = lastAlbumActionTarget ?: return@ZuneSlidingModal
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZuneSheetActionButton(
                        text = "play album",
                        accentFilled = true,
                        onClick = {
                            app.playerController.playSongs(album.songs, 0, false)
                            albumActionTarget = null
                            navigateTo(ZuneRoute.NowPlaying)
                        }
                    )
                    val isAlbumPinnedHome = "album:${album.id}" in pinnedHomeKeys
                    ZuneSheetActionButton(
                        text = if (isAlbumPinnedHome) "unpin from zumusika home" else "pin to zumusika home",
                        checked = isAlbumPinnedHome,
                        onClick = {
                            togglePinHome(
                                PinnedHomeItem(
                                    key = "album:${album.id}",
                                    type = "album",
                                    refId = album.id.toString(),
                                    title = album.title,
                                    subtitle = album.displayArtist,
                                    artworkUri = albumArtworkOverrides[album.id] ?: album.artworkUri.toString()
                                )
                            )
                            albumActionTarget = null
                        }
                    )
                    ZuneSheetActionButton(
                        text = "send to watch (${album.songCount} songs)",
                        onClick = {
                            scope.launch {
                                app.watchTransferManager.sendSongsToWatch(album.songs, audiobookIds)
                            }
                            albumActionTarget = null
                        }
                    )
                    ZuneSheetActionButton(
                        text = "search for missing album artwork",
                        onClick = {
                            albumActionTarget = null
                            startArtworkSearch(album)
                        }
                    )
                    ZuneSheetActionButton(
                        text = "remove album artwork",
                        destructive = true,
                        onClick = {
                            albumActionTarget = null
                            confirmRemoveArtwork(album)
                        }
                    )
                    ZuneSheetActionButton(
                        text = "share album",
                        onClick = {
                            showShareSheet(album.songs)
                            albumActionTarget = null
                        }
                    )
                }
            }

            // In-app Album Artwork Preview sheet shown BEFORE triggering Android's file-modify dialog
            ZuneSlidingModal(
                visible = artworkPreview != null,
                title = "artwork preview",
                onDismiss = { artworkPreview = null }
            ) {
                val preview = lastArtworkPreview ?: return@ZuneSlidingModal
                val previewBitmap = remember(preview.imageBytes) {
                    BitmapFactory.decodeByteArray(preview.imageBytes, 0, preview.imageBytes.size)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = preview.matchedLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(196.dp)
                                .border(1.dp, colorScheme.subtleDivider)
                        )
                    }
                    MetroText(
                        text = preview.matchedLabel.lowercase(),
                        style = MetroTheme.typography.listTitle,
                        color = colorScheme.foreground
                    )
                    if (previewBitmap != null) {
                        MetroText(
                            text = "${previewBitmap.width}×${previewBitmap.height} px · Android's next prompt previews the file's current thumbnail before writing.",
                            style = MetroTheme.typography.caption,
                            color = colorScheme.foregroundMuted
                        )
                    }
                    ZuneSheetActionButton(
                        text = "use & embed this artwork",
                        accentFilled = true,
                        onClick = {
                            artworkPreview = null
                            scope.launch {
                                val res = AlbumArtworkEmbedder.searchDownloadAndEmbed(
                                    context = context,
                                    album = preview.album,
                                    cachedBytesOverride = preview.imageBytes
                                )
                                if (res.cachedLocally || res.embeddedCount > 0) {
                                    app.musicRepository.bumpArtworkVersion()
                                }
                                if (res.needsWritePermissionSongs.isNotEmpty()) {
                                    artworkStatusByAlbum = artworkStatusByAlbum + (preview.album.id to res.message)
                                    onRequestArtworkWritePermission(preview.album, res.needsWritePermissionSongs, false) { msg ->
                                        artworkStatusByAlbum = artworkStatusByAlbum + (preview.album.id to msg)
                                    }
                                } else {
                                    artworkStatusByAlbum = artworkStatusByAlbum + (preview.album.id to res.message)
                                }
                            }
                        }
                    )
                    ZuneSheetActionButton(
                        text = "cancel",
                        onClick = { artworkPreview = null }
                    )
                }
            }

            // Sliding Add-to-Playlist sheet (with inline "+ new playlist" creation!)
            var creatingInlinePlaylist by remember { mutableStateOf(false) }
            var inlinePlaylistName by remember { mutableStateOf("") }
            ZuneSlidingModal(
                visible = showAddToPlaylist != null,
                title = "add to playlist",
                onDismiss = {
                    showAddToPlaylist = null
                    creatingInlinePlaylist = false
                    inlinePlaylistName = ""
                }
            ) {
                val song = lastAddToPlaylist ?: return@ZuneSlidingModal
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (creatingInlinePlaylist) {
                        MetroTextField(
                            value = inlinePlaylistName,
                            onValueChange = { inlinePlaylistName = it },
                            label = "new playlist name",
                            placeholder = "late night drives"
                        )
                        ZuneSheetActionButton(
                            text = "create & add",
                            accentFilled = true,
                            onClick = {
                                val name = inlinePlaylistName.trim().ifBlank { "new playlist" }
                                scope.launch {
                                    val newId = app.musicRepository.createPlaylist(name)
                                    app.musicRepository.addSongToPlaylist(newId, song.id)
                                }
                                creatingInlinePlaylist = false
                                inlinePlaylistName = ""
                                showAddToPlaylist = null
                            }
                        )
                        ZuneSheetActionButton(
                            text = "cancel",
                            onClick = {
                                creatingInlinePlaylist = false
                                inlinePlaylistName = ""
                            }
                        )
                    } else {
                        ZuneSheetActionButton(
                            text = "+ new playlist",
                            accentFilled = true,
                            onClick = {
                                inlinePlaylistName = ""
                                creatingInlinePlaylist = true
                            }
                        )
                        if (playlists.isEmpty()) {
                            MetroText(
                                text = "no playlists yet — tap \"+ new playlist\" above to create one.",
                                style = MetroTheme.typography.caption,
                                color = colorScheme.foregroundSecondary
                            )
                        } else {
                            playlists.forEach { pl ->
                                ZuneSheetActionButton(
                                    text = "${pl.name} (${pl.songCount})",
                                    onClick = {
                                        scope.launch { app.musicRepository.addSongToPlaylist(pl.id, song.id) }
                                        showAddToPlaylist = null
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Sliding Edit Metadata sheet (single or bulk)
            ZuneSlidingModal(
                visible = showEditMetadata,
                title = if (editTargets.size == 1) "edit metadata" else "edit ${editTargets.size} items",
                onDismiss = { showEditMetadata = false }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (editTargets.size == 1) {
                        MetroTextField(
                            value = editTitle,
                            onValueChange = { editTitle = it },
                            label = "title"
                        )
                    } else {
                        MetroText(
                            text = "leave a field blank to keep each item's existing value.",
                            style = MetroTheme.typography.caption,
                            color = MetroTheme.colors.foregroundSecondary
                        )
                    }
                    MetroTextField(
                        value = editArtist,
                        onValueChange = { editArtist = it },
                        label = "artist"
                    )
                    MetroTextField(
                        value = editAlbum,
                        onValueChange = { editAlbum = it },
                        label = "album"
                    )
                    MetroTextField(
                        value = editGenre,
                        onValueChange = { editGenre = it },
                        label = "genre"
                    )
                    MetroTextField(
                        value = editYear,
                        onValueChange = { editYear = it.filter { c -> c.isDigit() }.take(4) },
                        label = "year"
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    ZuneSheetActionButton(
                        text = "save metadata",
                        accentFilled = true,
                        onClick = {
                            val ids = editTargets.map { it.id }
                            val yr = editYear.toIntOrNull()
                            scope.launch {
                                app.musicRepository.updateMetadata(
                                    songIds = ids,
                                    title = editTitle.takeIf { ids.size == 1 && it.isNotBlank() },
                                    artist = editArtist.takeIf { it.isNotBlank() },
                                    album = editAlbum.takeIf { it.isNotBlank() },
                                    genre = editGenre.takeIf { it.isNotBlank() },
                                    year = yr
                                )
                                showEditMetadata = false
                                exitSelectionMode()
                            }
                        }
                    )
                    ZuneSheetActionButton(
                        text = "cancel",
                        onClick = { showEditMetadata = false }
                    )
                }
            }

            // Sliding Delete Confirmation sheet
            ZuneSlidingModal(
                visible = showDeleteConfirm,
                title = if (deleteTargets.size == 1) "delete audio file?" else "delete ${deleteTargets.size} files?",
                onDismiss = { showDeleteConfirm = false }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetroText(
                        text = if (deleteTargets.size == 1) {
                            "permanently delete \"${deleteTargets.first().title}\" from your device?"
                        } else {
                            "permanently delete ${deleteTargets.size} selected audio files from your device?"
                        },
                        style = MetroTheme.typography.body,
                        color = MetroTheme.colors.foregroundSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    ZuneSheetActionButton(
                        text = "delete permanently",
                        destructive = true,
                        onClick = {
                            val targets = deleteTargets
                            showDeleteConfirm = false
                            onDeleteSongs(targets) {
                                exitSelectionMode()
                            }
                        }
                    )
                    ZuneSheetActionButton(
                        text = "cancel",
                        onClick = { showDeleteConfirm = false }
                    )
                }
            }
        }
    }
}

private fun shareSongs(context: Context, songs: List<Song>) {
    if (songs.isEmpty()) return
    val intent = if (songs.size == 1) {
        val s = songs.first()
        Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, s.contentUri)
            putExtra(Intent.EXTRA_SUBJECT, s.title)
            putExtra(Intent.EXTRA_TEXT, "${s.title} — ${s.displayArtist}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        val uris = ArrayList(songs.map { it.contentUri })
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "audio/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            putExtra(Intent.EXTRA_SUBJECT, "${songs.size} audio files")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "share audio"))
    }
}
