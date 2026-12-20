package com.galactichorizons.zumusika.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metroui.components.MetroListItem
import com.metroui.components.MetroLiveTile
import com.metroui.components.MetroPanoramaSection
import com.metroui.components.MetroText
import com.metroui.components.MetroTileSize
import com.metroui.icons.MetroIcons
import com.metroui.motion.metroTilt
import com.metroui.motion.metroTurnstileEnter
import com.metroui.theme.MetroTheme
import com.galactichorizons.zumusika.music.model.Album
import com.galactichorizons.zumusika.music.model.MusicLibrarySnapshot
import com.galactichorizons.zumusika.music.model.Playlist
import com.galactichorizons.zumusika.music.model.Song
import com.galactichorizons.zumusika.pinned.PinnedHomeItem
import com.galactichorizons.zumusika.playback.ZunePlaybackState
import com.galactichorizons.zumusika.podcasts.model.Podcast
import com.galactichorizons.zumusika.podcasts.model.PodcastEpisode
import com.galactichorizons.zumusika.ui.ZuneIcons
import com.galactichorizons.zumusika.ui.components.ZuneArtwork
import com.galactichorizons.zumusika.ui.components.ZuneHubPanorama
import com.galactichorizons.zumusika.ui.components.ZunePalette
import com.galactichorizons.zumusika.ui.components.formatDurationMs
import com.galactichorizons.zumusika.ui.components.formatLastPlayedDate
import com.galactichorizons.zumusika.ui.components.formatPublishedDate

@Composable
fun HomePanoramaScreen(
    music: MusicLibrarySnapshot,
    recentSongs: List<Song>,
    songLastPlayedMs: Map<Long, Long> = emptyMap(),
    albumArtworkOverrides: Map<Long, String> = emptyMap(),
    favoriteCount: Int = 0,
    playlists: List<Playlist>,
    podcasts: List<Podcast>,
    recentEpisodes: List<PodcastEpisode>,
    newestEpisodes: List<PodcastEpisode>,
    upNextEpisodes: List<PodcastEpisode>,
    playback: ZunePlaybackState,
    bottomPadding: Dp,
    initialSectionIndex: Int = 0,
    pinnedHomeItems: List<PinnedHomeItem> = emptyList(),
    pinnedBarCentered: Boolean = false,
    showEqualizerOnHome: Boolean = true,
    showDiscoverOnHome: Boolean = false,
    onOpenPinnedItem: (PinnedHomeItem) -> Unit = {},
    onUnpinHomeItem: (PinnedHomeItem) -> Unit = {},
    onOpenMusic: () -> Unit,
    onOpenAudiobooks: () -> Unit,
    onOpenPodcasts: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenFavorites: () -> Unit = {},
    onOpenDiscover: () -> Unit,
    onOpenOtherMediaApps: () -> Unit = {},
    onOpenNowPlaying: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenPodcast: (String) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onPlayEpisode: (PodcastEpisode) -> Unit,
    onJumpQueueIndex: (Int) -> Unit,
    onRequestAudioPermission: () -> Unit
) {
    val unplayedTotal = remember(podcasts) { podcasts.sumOf { it.unplayedCount } }
    val pinnedPlaylists = remember(playlists) { playlists.filter { it.isPinned } }
    val pinnedPodcasts = remember(podcasts) { podcasts.filter { it.isPinned } }

    val sections = listOf(
        // Section 1: Classic Zumusika Hub menu (inspired directly by the Nokia Lumia photo!)
        MetroPanoramaSection(id = "zumusika", header = "zumusika") {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                val entriesBeforePins = buildList {
                    add(
                        HubMenuEntry(
                            label = "music",
                            meta = if (music.hasPermission) "${music.songs.size}" else "grant",
                            continuumKey = "hub_music",
                            onClick = onOpenMusic
                        )
                    )
                    add(
                        HubMenuEntry(
                            label = "audiobooks+narration",
                            meta = if (music.hasPermission) "${music.audiobooks.size}" else null,
                            continuumKey = "hub_audiobooks",
                            onClick = onOpenAudiobooks
                        )
                    )
                    add(
                        HubMenuEntry(
                            label = "podcasts",
                            meta = if (unplayedTotal > 0) "$unplayedTotal new" else "${podcasts.size}",
                            continuumKey = "hub_podcasts",
                            onClick = onOpenPodcasts
                        )
                    )
                    add(
                        HubMenuEntry(
                            label = "playlists",
                            meta = "${playlists.size}",
                            continuumKey = "hub_playlists",
                            onClick = onOpenPlaylists
                        )
                    )
                    add(
                        HubMenuEntry(
                            label = "favorites",
                            meta = "$favoriteCount",
                            continuumKey = "hub_favorites",
                            onClick = onOpenFavorites
                        )
                    )
                    if (showDiscoverOnHome) {
                        add(
                            HubMenuEntry(
                                label = "discover",
                                meta = "rss · charts",
                                continuumKey = "hub_discover",
                                onClick = onOpenDiscover
                            )
                        )
                    }
                    add(
                        HubMenuEntry(
                            label = "other media apps",
                            meta = "remote control",
                            continuumKey = "hub_other_media",
                            onClick = onOpenOtherMediaApps
                        )
                    )
                    add(
                        HubMenuEntry(
                            label = "now playing",
                            meta = playback.currentItem?.title?.lowercase()?.take(18),
                            highlight = playback.isPlaying,
                            onClick = onOpenNowPlaying
                        )
                    )
                }

                val entriesAfterPins = buildList {
                    if (showEqualizerOnHome) {
                        add(
                            HubMenuEntry(
                                label = "equalizer",
                                meta = "audio fx",
                                continuumKey = "hub_eq",
                                onClick = onOpenEqualizer
                            )
                        )
                    }
                    add(
                        HubMenuEntry(
                            label = "settings",
                            meta = null,
                            continuumKey = "hub_settings",
                            onClick = onOpenSettings
                        )
                    )
                }

                itemsIndexed(entriesBeforePins, key = { _, e -> e.label }) { index, entry ->
                    ZuneHubLinkRow(
                        label = entry.label,
                        meta = entry.meta,
                        highlight = entry.highlight,
                        modifier = Modifier.metroTurnstileEnter(index, triggerKey = "home_zune"),
                        onClick = entry.onClick
                    )
                }

                if (pinnedHomeItems.isNotEmpty()) {
                    item(key = "home_pinned_bar") {
                        PinnedHomeBar(
                            items = pinnedHomeItems.take(6),
                            centered = pinnedBarCentered,
                            onOpen = onOpenPinnedItem,
                            onLongClick = onUnpinHomeItem
                        )
                    }
                }

                itemsIndexed(entriesAfterPins, key = { _, e -> e.label }) { index, entry ->
                    ZuneHubLinkRow(
                        label = entry.label,
                        meta = entry.meta,
                        highlight = entry.highlight,
                        modifier = Modifier.metroTurnstileEnter(entriesBeforePins.size + index, triggerKey = "home_zune"),
                        onClick = entry.onClick
                    )
                }

                if (!music.hasPermission) {
                    item(key = "perm_banner") {
                        Spacer(modifier = Modifier.height(16.dp))
                        MetroListItem(
                            title = "allow audio access",
                            subtitle = "tap to scan your device's music library",
                            showAccentStrip = true,
                            accentColor = ZunePalette.HotPink,
                            onClick = onRequestAudioPermission
                        )
                    }
                }
            }
        },

        // Section 2: History (Recently played music + podcast episodes sorted chronologically with last-played date)
        MetroPanoramaSection(id = "history", header = "history") {
            val mergedHistory = remember(recentSongs, recentEpisodes, songLastPlayedMs) {
                buildList<HistoryEntry> {
                    recentEpisodes.forEach { ep ->
                        add(
                            HistoryEntry(
                                key = "ep_${ep.uuid}",
                                title = ep.title,
                                subtitle = ep.podcastTitle,
                                lastPlayedMs = ep.lastPlayedMs,
                                artworkUri = ep.artworkUrl,
                                isPodcast = true,
                                episode = ep
                            )
                        )
                    }
                    recentSongs.forEach { song ->
                        add(
                            HistoryEntry(
                                key = "song_${song.id}",
                                title = song.title,
                                subtitle = "${song.displayArtist} · ${song.displayAlbum}",
                                lastPlayedMs = songLastPlayedMs[song.id] ?: 0L,
                                artworkUri = albumArtworkOverrides[song.albumId] ?: song.albumArtUri.toString(),
                                isPodcast = false,
                                song = song
                            )
                        )
                    }
                }.sortedByDescending { it.lastPlayedMs }.take(20)
            }
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (mergedHistory.isEmpty()) {
                    item {
                        MetroText(
                            text = "play a song or podcast episode to build your listening history.",
                            style = MetroTheme.typography.body,
                            color = MetroTheme.colors.foregroundSecondary
                        )
                    }
                } else {
                    itemsIndexed(mergedHistory, key = { _, h -> h.key }) { _, entry ->
                        HistoryMediaRow(
                            title = entry.title,
                            subtitle = entry.subtitle,
                            dateLabel = formatLastPlayedDate(entry.lastPlayedMs).takeIf { it.isNotBlank() },
                            artworkUri = entry.artworkUri,
                            isPodcast = entry.isPodcast,
                            onClick = {
                                if (entry.episode != null) onPlayEpisode(entry.episode)
                                else if (entry.song != null) onPlaySong(entry.song, recentSongs)
                            }
                        )
                    }
                }
            }
        },

        // Section 3: New (Latest podcast episodes & recently added music albums)
        MetroPanoramaSection(id = "new", header = "new") {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (newestEpisodes.isEmpty() && music.albums.isEmpty()) {
                    item {
                        MetroText(
                            text = "subscribe to shows in discover or grant audio access to see new releases here.",
                            style = MetroTheme.typography.body,
                            color = MetroTheme.colors.foregroundSecondary
                        )
                    }
                }
                if (newestEpisodes.isNotEmpty()) {
                    item {
                        MetroText(
                            text = "EPISODES",
                            style = MetroTheme.typography.eyebrow,
                            color = MetroTheme.colors.accent
                        )
                    }
                    itemsIndexed(newestEpisodes.take(6), key = { _, e -> "new_ep_${e.uuid}" }) { _, ep ->
                        HistoryMediaRow(
                            title = ep.title,
                            subtitle = "${ep.podcastTitle} · ${formatPublishedDate(ep.publishedAtMs)}",
                            artworkUri = ep.artworkUrl,
                            isPodcast = true,
                            onClick = { onPlayEpisode(ep) }
                        )
                    }
                }
                if (music.albums.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        MetroText(
                            text = "ALBUMS",
                            style = MetroTheme.typography.eyebrow,
                            color = MetroTheme.colors.accent
                        )
                    }
                    itemsIndexed(music.albums.take(6), key = { _, a -> "new_alb_${a.id}" }) { _, album ->
                        AlbumCompactRow(
                            album = album,
                            artworkUriOverride = albumArtworkOverrides[album.id],
                            onClick = { onOpenAlbum(album.id) }
                        )
                    }
                }
            }
        },

        // Section 4: Pins (Sharp 0.dp MetroLiveTile grid!)
        MetroPanoramaSection(id = "pins", header = "pins") {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MetroLiveTile(
                            title = "music",
                            iconRes = ZuneIcons.MusicNote,
                            size = MetroTileSize.Medium,
                            tileColor = ZunePalette.HotPink,
                            contentColor = androidx.compose.ui.graphics.Color.White,
                            count = if (music.hasPermission) "${music.songs.size}" else null,
                            backHeadline = playback.currentItem?.takeUnless { it.isPodcast }?.title?.lowercase(),
                            backBody = playback.currentItem?.takeUnless { it.isPodcast }?.artist?.lowercase(),
                            onClick = onOpenMusic,
                            modifier = Modifier.weight(1f).aspectRatio(1f)
                        )
                        MetroLiveTile(
                            title = "podcasts",
                            iconRes = ZuneIcons.Podcasts,
                            size = MetroTileSize.Medium,
                            tileColor = ZunePalette.Orange,
                            contentColor = androidx.compose.ui.graphics.Color.White,
                            count = if (unplayedTotal > 0) "$unplayedTotal" else "${podcasts.size}",
                            backHeadline = newestEpisodes.firstOrNull()?.title?.lowercase(),
                            backBody = newestEpisodes.firstOrNull()?.podcastTitle?.lowercase(),
                            onClick = onOpenPodcasts,
                            modifier = Modifier.weight(1f).aspectRatio(1f)
                        )
                    }
                }
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MetroLiveTile(
                            title = "discover",
                            iconRes = ZuneIcons.Explore,
                            size = MetroTileSize.Medium,
                            tileColor = MetroTheme.colors.accent,
                            contentColor = MetroTheme.colors.onAccent,
                            onClick = onOpenDiscover,
                            modifier = Modifier.weight(1f).aspectRatio(1f)
                        )
                        MetroLiveTile(
                            title = "equalizer",
                            iconRes = ZuneIcons.Equalizer,
                            size = MetroTileSize.Medium,
                            tileColor = MetroTheme.colors.surfaceElevated,
                            contentColor = MetroTheme.colors.foreground,
                            onClick = onOpenEqualizer,
                            modifier = Modifier.weight(1f).aspectRatio(1f)
                        )
                    }
                }
                if (pinnedPodcasts.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        MetroText(
                            text = "PINNED SHOWS",
                            style = MetroTheme.typography.eyebrow,
                            color = MetroTheme.colors.foregroundSecondary
                        )
                    }
                    itemsIndexed(pinnedPodcasts, key = { _, p -> "pin_pod_${p.uuid}" }) { _, pod ->
                        HistoryMediaRow(
                            title = pod.title,
                            subtitle = "${pod.unplayedCount} unplayed",
                            artworkUri = pod.artworkUrl,
                            isPodcast = true,
                            onClick = { onOpenPodcast(pod.uuid) }
                        )
                    }
                }
                if (pinnedPlaylists.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        MetroText(
                            text = "PINNED PLAYLISTS",
                            style = MetroTheme.typography.eyebrow,
                            color = MetroTheme.colors.foregroundSecondary
                        )
                    }
                    itemsIndexed(pinnedPlaylists, key = { _, pl -> "pin_pl_${pl.id}" }) { _, pl ->
                        MetroListItem(
                            title = pl.name,
                            subtitle = "${pl.songCount} songs",
                            showAccentStrip = true,
                            onClick = { onOpenPlaylist(pl.id) }
                        )
                    }
                }
            }
        },

        // Section 5: Queue (Active Up Next across music & podcasts)
        MetroPanoramaSection(id = "queue", header = "queue") {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (playback.queue.isEmpty() && upNextEpisodes.isEmpty()) {
                    item {
                        MetroText(
                            text = "your playback queue is empty. start a song, album, or podcast episode.",
                            style = MetroTheme.typography.body,
                            color = MetroTheme.colors.foregroundSecondary
                        )
                    }
                } else {
                    itemsIndexed(playback.queue.take(25), key = { i, q -> "q_${i}_${q.id}" }) { idx, qItem ->
                        MetroListItem(
                            title = qItem.title,
                            subtitle = qItem.artist,
                            meta = if (qItem.isPodcast) "pod" else formatDurationMs(qItem.durationMs),
                            showAccentStrip = idx == playback.currentIndex,
                            accentColor = if (qItem.isPodcast) ZunePalette.Orange else MetroTheme.colors.accent,
                            onClick = { onJumpQueueIndex(idx) }
                        )
                    }
                }
            }
        }
    )

    ZuneHubPanorama(
        title = "music+",
        sections = sections,
        initialSectionIndex = initialSectionIndex,
        bottomPadding = bottomPadding
    )
}

private data class HubMenuEntry(
    val label: String,
    val meta: String? = null,
    val highlight: Boolean = false,
    val continuumKey: String? = null,
    val onClick: () -> Unit
)

@Composable
private fun ZuneHubLinkRow(
    label: String,
    meta: String?,
    highlight: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MetroTheme.colors
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = modifier
            .fillMaxWidth()
            .metroTilt(maxAngleDegrees = 5f, pressScale = 0.975f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 8.dp)
    ) {
        MetroText(
            text = label.lowercase(),
            style = MetroTheme.typography.pageTitle.copy(
                fontSize = 28.sp,
                lineHeight = 32.sp,
                fontWeight = if (highlight) FontWeight.Normal else FontWeight.Light
            ),
            color = if (highlight) ZunePalette.HotPink else colors.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (!meta.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(10.dp))
            MetroText(
                text = meta.lowercase(),
                style = MetroTheme.typography.caption,
                color = if (highlight) ZunePalette.Orange else colors.foregroundMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 5.dp)
            )
        }
    }
}

private data class HistoryEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val lastPlayedMs: Long,
    val artworkUri: String,
    val isPodcast: Boolean,
    val song: Song? = null,
    val episode: PodcastEpisode? = null
)

@Composable
private fun HistoryMediaRow(
    title: String,
    subtitle: String,
    artworkUri: String,
    isPodcast: Boolean,
    dateLabel: String? = null,
    onClick: () -> Unit
) {
    val colors = MetroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .metroTilt(maxAngleDegrees = 4f, pressScale = 0.98f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 4.dp)
    ) {
        ZuneArtwork(
            uri = artworkUri,
            contentDescription = title,
            fallbackIcon = if (isPodcast) ZuneIcons.Podcasts else ZuneIcons.MusicNote,
            fallbackColor = if (isPodcast) ZunePalette.Orange.copy(alpha = 0.22f) else colors.surfaceElevated,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            MetroText(
                text = title.lowercase(),
                style = MetroTheme.typography.body,
                color = colors.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            MetroText(
                text = subtitle.lowercase(),
                style = MetroTheme.typography.caption,
                color = colors.foregroundSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!dateLabel.isNullOrBlank()) {
                MetroText(
                    text = dateLabel,
                    style = MetroTheme.typography.caption,
                    color = colors.foregroundMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedHomeBar(
    items: List<PinnedHomeItem>,
    centered: Boolean,
    onOpen: (PinnedHomeItem) -> Unit,
    onLongClick: (PinnedHomeItem) -> Unit
) {
    val colors = MetroTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(
                8.dp,
                if (centered) Alignment.CenterHorizontally else Alignment.Start
            ),
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth()
        ) {
            items.forEach { pin ->
                val icon = when (pin.type) {
                    "album" -> ZuneIcons.Album
                    "playlist" -> ZuneIcons.PlaylistPlay
                    "podcast", "episode" -> ZuneIcons.Podcasts
                    else -> ZuneIcons.MusicNote
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(46.dp)
                        .metroTilt(maxAngleDegrees = 5f, pressScale = 0.94f)
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onOpen(pin) },
                            onLongClick = { onLongClick(pin) }
                        )
                ) {
                    ZuneArtwork(
                        uri = pin.artworkUri,
                        contentDescription = pin.title,
                        fallbackIcon = icon,
                        fallbackColor = if (pin.type == "podcast" || pin.type == "episode") {
                            ZunePalette.Orange.copy(alpha = 0.25f)
                        } else {
                            colors.accent.copy(alpha = 0.22f)
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .border(1.dp, colors.subtleDivider)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    MetroText(
                        text = pin.title.lowercase(),
                        style = MetroTheme.typography.caption.copy(fontSize = 9.sp, lineHeight = 11.sp),
                        color = colors.foregroundSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumCompactRow(
    album: Album,
    artworkUriOverride: String? = null,
    onClick: () -> Unit
) {
    HistoryMediaRow(
        title = album.title,
        subtitle = "${album.displayArtist} · ${album.songCount} songs",
        artworkUri = artworkUriOverride ?: album.artworkUri.toString(),
        isPodcast = false,
        onClick = onClick
    )
}
