package com.galactichorizons.zumusika.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metroui.components.MetroButton
import com.metroui.components.MetroCheckBox
import com.metroui.components.MetroIndeterminateDots
import com.metroui.components.MetroListItem
import com.metroui.components.MetroPageHeader
import com.metroui.components.MetroPivotItem
import com.metroui.components.MetroText
import com.metroui.components.MetroTextField
import com.metroui.components.MetroToggleSwitch
import com.metroui.motion.metroTilt
import com.metroui.theme.MetroTheme
import com.galactichorizons.zumusika.podcasts.model.DownloadStatus
import com.galactichorizons.zumusika.podcasts.model.EpisodeFilter
import com.galactichorizons.zumusika.podcasts.model.Podcast
import com.galactichorizons.zumusika.podcasts.model.PodcastBookmark
import com.galactichorizons.zumusika.podcasts.model.PodcastEpisode
import com.galactichorizons.zumusika.podcasts.model.PodcastSearchResult
import com.galactichorizons.zumusika.podcasts.model.TrimSilenceMode
import com.galactichorizons.zumusika.ui.ZuneIcons
import com.galactichorizons.zumusika.ui.components.ZuneArtwork
import com.galactichorizons.zumusika.ui.components.ZuneCircleIconButton
import com.galactichorizons.zumusika.ui.components.ZuneEmptyState
import com.galactichorizons.zumusika.ui.components.ZunePalette
import com.galactichorizons.zumusika.ui.components.ZunePivot
import com.galactichorizons.zumusika.ui.components.ZuneSheetActionButton
import com.galactichorizons.zumusika.ui.components.ZuneSlidingModal
import com.galactichorizons.zumusika.ui.components.formatBytes
import com.galactichorizons.zumusika.ui.components.formatDurationMs
import com.galactichorizons.zumusika.ui.components.formatPublishedDate
import kotlinx.coroutines.launch

@Composable
fun PodcastsPivotScreen(
    podcasts: List<Podcast>,
    episodes: List<PodcastEpisode>,
    upNext: List<PodcastEpisode>,
    downloads: List<PodcastEpisode>,
    bookmarks: List<PodcastBookmark>,
    isRefreshing: Boolean,
    bottomPadding: Dp,
    onOpenPodcast: (String) -> Unit,
    onOpenDiscover: () -> Unit,
    onRefreshAll: () -> Unit,
    onPlayEpisode: (PodcastEpisode, List<PodcastEpisode>) -> Unit,
    onDownloadEpisode: (PodcastEpisode) -> Unit,
    onDeleteDownload: (PodcastEpisode) -> Unit,
    onToggleStar: (PodcastEpisode) -> Unit,
    onTogglePlayed: (PodcastEpisode) -> Unit,
    onToggleArchive: (PodcastEpisode) -> Unit,
    onAddUpNext: (PodcastEpisode) -> Unit,
    onRemoveUpNext: (PodcastEpisode) -> Unit,
    onClearUpNext: () -> Unit,
    onJumpBookmark: (PodcastBookmark) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onSetEpisodesPlayed: (Collection<String>, Boolean) -> Unit = { _, _ -> },
    pinnedHomeKeys: Set<String> = emptySet(),
    onTogglePinPodcastHome: (Podcast) -> Unit = {},
    onTogglePinEpisodeHome: (PodcastEpisode) -> Unit = {},
    onSearchDirectory: suspend (String) -> List<PodcastSearchResult> = { emptyList() },
    onLoadCharts: suspend () -> List<PodcastSearchResult> = { emptyList() },
    onSubscribeFeed: suspend (String) -> Boolean = { false },
    onImportOpmlFile: () -> Unit = {}
) {
    var filter by remember { mutableStateOf(EpisodeFilter.UNPLAYED) }
    var episodeSelectMode by remember { mutableStateOf(false) }
    var selectedEpUuids by remember { mutableStateOf<Set<String>>(emptySet()) }
    var podcastActionTarget by remember { mutableStateOf<Podcast?>(null) }
    var lastPodcastActionTarget by remember { mutableStateOf<Podcast?>(null) }
    if (podcastActionTarget != null) lastPodcastActionTarget = podcastActionTarget
    var episodeActionTarget by remember { mutableStateOf<PodcastEpisode?>(null) }
    var lastEpisodeActionTarget by remember { mutableStateOf<PodcastEpisode?>(null) }
    if (episodeActionTarget != null) lastEpisodeActionTarget = episodeActionTarget
    val subscribedFeedUrls = remember(podcasts) { podcasts.map { it.feedUrl }.toSet() }
    val filteredEpisodes = remember(episodes, filter) {
        when (filter) {
            EpisodeFilter.UNPLAYED -> episodes.filter { !it.isPlayed && !it.isArchived }
            EpisodeFilter.ALL -> episodes.filter { !it.isArchived }
            EpisodeFilter.IN_PROGRESS -> episodes.filter { it.isInProgress }
            EpisodeFilter.DOWNLOADED -> episodes.filter { it.isDownloaded }
            EpisodeFilter.STARRED -> episodes.filter { it.isStarred }
            EpisodeFilter.ARCHIVED -> episodes.filter { it.isArchived }
        }
    }

    val panels = listOf(
        MetroPivotItem(id = "shows", header = "shows") {
            LazyColumn(
                contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (isRefreshing) {
                    item {
                        MetroIndeterminateDots(
                            modifier = Modifier.padding(
                                horizontal = MetroTheme.metrics.screenHorizontalPadding,
                                vertical = 6.dp
                            )
                        )
                    }
                }
                if (podcasts.isEmpty()) {
                    item {
                        ZuneEmptyState(
                            eyebrow = "NO SHOWS YET",
                            message = "search top podcasts or subscribe directly via any rss feed url.",
                            actionLabel = "discover podcasts",
                            onAction = onOpenDiscover
                        )
                    }
                } else {
                    items(podcasts, key = { it.uuid }) { pod ->
                        PodcastShowRow(
                            podcast = pod,
                            onClick = { onOpenPodcast(pod.uuid) },
                            onLongClick = { podcastActionTarget = pod }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                        ) {
                            MetroButton(text = "discover", accentFilled = true, onClick = onOpenDiscover)
                            MetroButton(text = "refresh", onClick = onRefreshAll)
                        }
                    }
                }
            }
        },
        MetroPivotItem(id = "episodes", header = "episodes") {
            Column(modifier = Modifier.fillMaxSize()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = MetroTheme.metrics.screenHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) {
                    items(EpisodeFilter.entries) { f ->
                        val active = f == filter
                        MetroText(
                            text = f.label,
                            style = MetroTheme.typography.caption,
                            color = if (active) MetroTheme.colors.onAccent else MetroTheme.colors.foregroundSecondary,
                            modifier = Modifier
                                .background(if (active) ZunePalette.Orange else MetroTheme.colors.surfaceElevated)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { filter = f }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                if (filteredEpisodes.isNotEmpty()) {
                    EpisodeMultiSelectBar(
                        selectionMode = episodeSelectMode,
                        selectedCount = selectedEpUuids.size,
                        allSelected = selectedEpUuids.containsAll(filteredEpisodes.map { it.uuid }),
                        onEnterSelect = {
                            episodeSelectMode = true
                            selectedEpUuids = emptySet()
                        },
                        onToggleSelectAll = {
                            val all = filteredEpisodes.map { it.uuid }.toSet()
                            selectedEpUuids = if (selectedEpUuids.containsAll(all)) emptySet() else all
                        },
                        onMarkPlayed = {
                            onSetEpisodesPlayed(selectedEpUuids, true)
                            episodeSelectMode = false
                            selectedEpUuids = emptySet()
                        },
                        onMarkUnplayed = {
                            onSetEpisodesPlayed(selectedEpUuids, false)
                            episodeSelectMode = false
                            selectedEpUuids = emptySet()
                        },
                        onDone = {
                            episodeSelectMode = false
                            selectedEpUuids = emptySet()
                        }
                    )
                }
                LazyColumn(
                    contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (filteredEpisodes.isEmpty()) {
                        item {
                            ZuneEmptyState(
                                eyebrow = filter.label.uppercase(),
                                message = "no episodes match this filter."
                            )
                        }
                    } else {
                        items(filteredEpisodes, key = { it.uuid }) { ep ->
                            EpisodeRow(
                                episode = ep,
                                selectionMode = episodeSelectMode,
                                selected = ep.uuid in selectedEpUuids,
                                onToggleSelect = {
                                    selectedEpUuids = if (ep.uuid in selectedEpUuids) {
                                        selectedEpUuids - ep.uuid
                                    } else {
                                        selectedEpUuids + ep.uuid
                                    }
                                },
                                onPlay = { onPlayEpisode(ep, upNext) },
                                onDownload = {
                                    if (ep.isDownloaded) onDeleteDownload(ep) else onDownloadEpisode(ep)
                                },
                                onToggleStar = { onToggleStar(ep) },
                                onTogglePlayed = { onTogglePlayed(ep) },
                                onToggleArchive = { onToggleArchive(ep) },
                                onAddUpNext = { onAddUpNext(ep) },
                                onLongClick = { episodeActionTarget = ep }
                            )
                        }
                    }
                }
            }
        },
        MetroPivotItem(id = "upnext", header = "up next") {
            LazyColumn(
                contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (upNext.isEmpty()) {
                    item {
                        ZuneEmptyState(
                            eyebrow = "UP NEXT EMPTY",
                            message = "queue episodes from any show to build your listening line-up."
                        )
                    }
                } else {
                    item {
                        MetroButton(
                            text = "clear queue",
                            onClick = onClearUpNext,
                            modifier = Modifier.padding(
                                horizontal = MetroTheme.metrics.screenHorizontalPadding,
                                vertical = 6.dp
                            )
                        )
                    }
                    items(upNext, key = { it.uuid }) { ep ->
                        EpisodeRow(
                            episode = ep,
                            onPlay = { onPlayEpisode(ep, upNext) },
                            onDownload = {
                                if (ep.isDownloaded) onDeleteDownload(ep) else onDownloadEpisode(ep)
                            },
                            onToggleStar = { onToggleStar(ep) },
                            onTogglePlayed = { onTogglePlayed(ep) },
                            onToggleArchive = { onRemoveUpNext(ep) },
                            onAddUpNext = { onRemoveUpNext(ep) }
                        )
                    }
                }
            }
        },
        MetroPivotItem(id = "downloads", header = "downloads") {
            LazyColumn(
                contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (downloads.isEmpty()) {
                    item {
                        ZuneEmptyState(
                            eyebrow = "NO DOWNLOADS",
                            message = "downloaded episodes play offline with zero cellular usage."
                        )
                    }
                } else {
                    val total = downloads.sumOf { it.fileSizeBytes }
                    item {
                        MetroText(
                            text = "${downloads.size} EPISODES · ${formatBytes(total)}".uppercase(),
                            style = MetroTheme.typography.eyebrow,
                            color = MetroTheme.colors.accent,
                            modifier = Modifier.padding(
                                horizontal = MetroTheme.metrics.screenHorizontalPadding,
                                vertical = 8.dp
                            )
                        )
                    }
                    items(downloads, key = { it.uuid }) { ep ->
                        EpisodeRow(
                            episode = ep,
                            onPlay = { onPlayEpisode(ep, downloads) },
                            onDownload = { onDeleteDownload(ep) },
                            onToggleStar = { onToggleStar(ep) },
                            onTogglePlayed = { onTogglePlayed(ep) },
                            onToggleArchive = { onToggleArchive(ep) },
                            onAddUpNext = { onAddUpNext(ep) }
                        )
                    }
                }
            }
        },
        MetroPivotItem(id = "bookmarks", header = "bookmarks") {
            LazyColumn(
                contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (bookmarks.isEmpty()) {
                    item {
                        ZuneEmptyState(
                            eyebrow = "NO BOOKMARKS",
                            message = "tap bookmark in now playing to save memorable podcast timestamps."
                        )
                    }
                } else {
                    items(bookmarks, key = { it.id }) { bm ->
                        MetroListItem(
                            title = bm.title,
                            subtitle = "${bm.podcastTitle} · ${bm.episodeTitle}",
                            meta = formatDurationMs(bm.timeMs),
                            showAccentStrip = true,
                            accentColor = ZunePalette.Orange,
                            onClick = { onJumpBookmark(bm) },
                            onLongClick = { onDeleteBookmark(bm.id) },
                            modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                        )
                    }
                }
            }
        },
        MetroPivotItem(id = "discover", header = "discover") {
            DiscoverTabContent(
                subscribedFeedUrls = subscribedFeedUrls,
                bottomPadding = bottomPadding,
                onSearch = onSearchDirectory,
                onLoadCharts = onLoadCharts,
                onSubscribeFeed = onSubscribeFeed,
                onImportOpmlFile = onImportOpmlFile
            )
        }
    )

    ZunePivot(eyebrow = "PODCASTS", items = panels)

    ZuneSlidingModal(
        visible = podcastActionTarget != null,
        title = lastPodcastActionTarget?.title ?: "",
        onDismiss = { podcastActionTarget = null }
    ) {
        val pod = lastPodcastActionTarget ?: return@ZuneSlidingModal
        val isPinned = "podcast:${pod.uuid}" in pinnedHomeKeys
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ZuneSheetActionButton(
                text = "open show",
                accentFilled = true,
                onClick = {
                    podcastActionTarget = null
                    onOpenPodcast(pod.uuid)
                }
            )
            ZuneSheetActionButton(
                text = if (isPinned) "unpin from zumusika home" else "pin to zumusika home",
                checked = isPinned,
                onClick = {
                    onTogglePinPodcastHome(pod)
                    podcastActionTarget = null
                }
            )
        }
    }

    ZuneSlidingModal(
        visible = episodeActionTarget != null,
        title = lastEpisodeActionTarget?.title ?: "",
        onDismiss = { episodeActionTarget = null }
    ) {
        val ep = lastEpisodeActionTarget ?: return@ZuneSlidingModal
        val isPinned = "episode:${ep.uuid}" in pinnedHomeKeys
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ZuneSheetActionButton(
                text = "play episode",
                accentFilled = true,
                onClick = {
                    episodeActionTarget = null
                    onPlayEpisode(ep, upNext)
                }
            )
            ZuneSheetActionButton(
                text = if (isPinned) "unpin from zumusika home" else "pin to zumusika home",
                checked = isPinned,
                onClick = {
                    onTogglePinEpisodeHome(ep)
                    episodeActionTarget = null
                }
            )
            ZuneSheetActionButton(
                text = "add to up next",
                onClick = {
                    onAddUpNext(ep)
                    episodeActionTarget = null
                }
            )
        }
    }
}

@Composable
fun PodcastDetailScreen(
    podcast: Podcast,
    episodes: List<PodcastEpisode>,
    bottomPadding: Dp,
    onRefresh: () -> Unit,
    onTogglePin: (Boolean) -> Unit,
    onToggleAutoDownload: (Boolean) -> Unit,
    onUpdateEffects: (Float, TrimSilenceMode, Boolean) -> Unit,
    onUnsubscribe: () -> Unit,
    onPlayEpisode: (PodcastEpisode, List<PodcastEpisode>) -> Unit,
    onDownloadEpisode: (PodcastEpisode) -> Unit,
    onDeleteDownload: (PodcastEpisode) -> Unit,
    onToggleStar: (PodcastEpisode) -> Unit,
    onTogglePlayed: (PodcastEpisode) -> Unit,
    onToggleArchive: (PodcastEpisode) -> Unit,
    onAddUpNext: (PodcastEpisode) -> Unit,
    onSetEpisodesPlayed: (Collection<String>, Boolean) -> Unit = { _, _ -> },
    pinnedHomeKeys: Set<String> = emptySet(),
    onTogglePinPodcastHome: (Podcast) -> Unit = {},
    onTogglePinEpisodeHome: (PodcastEpisode) -> Unit = {}
) {
    val colors = MetroTheme.colors
    var showSettings by remember { mutableStateOf(false) }
    var episodeSelectMode by remember { mutableStateOf(false) }
    var selectedEpUuids by remember { mutableStateOf<Set<String>>(emptySet()) }
    var episodeActionTarget by remember { mutableStateOf<PodcastEpisode?>(null) }
    var lastEpisodeActionTarget by remember { mutableStateOf<PodcastEpisode?>(null) }
    if (episodeActionTarget != null) lastEpisodeActionTarget = episodeActionTarget

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            MetroPageHeader(
                eyebrow = "PODCAST · ${podcast.category.ifBlank { "SHOW" }}",
                title = podcast.title,
                continuumKey = "podcast_${podcast.uuid}"
            )
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
            ) {
                ZuneArtwork(
                    uri = podcast.artworkUrl,
                    contentDescription = podcast.title,
                    fallbackIcon = ZuneIcons.Podcasts,
                    fallbackColor = ZunePalette.Orange.copy(alpha = 0.2f),
                    modifier = Modifier.size(104.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    MetroText(
                        text = podcast.author.lowercase(),
                        style = MetroTheme.typography.listSubtitle,
                        color = ZunePalette.Orange,
                        maxLines = 2
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    MetroText(
                        text = podcast.description,
                        style = MetroTheme.typography.caption,
                        color = colors.foregroundSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
            ) {
                MetroButton(text = "refresh", accentFilled = true, onClick = onRefresh)
                MetroButton(
                    text = if (showSettings) "hide options" else "effects & options",
                    onClick = { showSettings = !showSettings }
                )
            }
            val isPodHomePinned = "podcast:${podcast.uuid}" in pinnedHomeKeys
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)) {
                MetroButton(
                    text = if (isPodHomePinned) "unpin from zumusika home" else "pin to zumusika home",
                    onClick = { onTogglePinPodcastHome(podcast) }
                )
            }
            if (showSettings) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding, vertical = 12.dp)
                        .background(colors.surface)
                        .padding(14.dp)
                ) {
                    MetroToggleSwitch(
                        checked = podcast.isPinned,
                        onCheckedChange = onTogglePin,
                        label = "pin to home panorama"
                    )
                    MetroToggleSwitch(
                        checked = podcast.autoDownload,
                        onCheckedChange = onToggleAutoDownload,
                        label = "auto-download new episodes"
                    )
                    MetroToggleSwitch(
                        checked = podcast.volumeBoost,
                        onCheckedChange = { onUpdateEffects(podcast.playbackSpeed, podcast.trimSilence, it) },
                        label = "voice volume boost"
                    )
                    MetroText(
                        text = "TRIM SILENCE DEFAULT",
                        style = MetroTheme.typography.eyebrow,
                        color = colors.foregroundSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TrimSilenceMode.entries.forEach { mode ->
                            val selected = mode == podcast.trimSilence
                            MetroText(
                                text = mode.label,
                                style = MetroTheme.typography.caption,
                                color = if (selected) colors.onAccent else colors.foreground,
                                modifier = Modifier
                                    .background(if (selected) ZunePalette.Orange else colors.surfaceElevated)
                                    .clickable { onUpdateEffects(podcast.playbackSpeed, mode, podcast.volumeBoost) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    MetroButton(text = "unsubscribe", onClick = onUnsubscribe)
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            MetroText(
                text = if (episodeSelectMode) "EPISODES · ${selectedEpUuids.size} SELECTED" else "EPISODES (${episodes.size})",
                style = MetroTheme.typography.eyebrow,
                color = colors.accent,
                modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
            )
            if (episodes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                EpisodeMultiSelectBar(
                    selectionMode = episodeSelectMode,
                    selectedCount = selectedEpUuids.size,
                    allSelected = selectedEpUuids.containsAll(episodes.map { it.uuid }),
                    onEnterSelect = {
                        episodeSelectMode = true
                        selectedEpUuids = emptySet()
                    },
                    onToggleSelectAll = {
                        val all = episodes.map { it.uuid }.toSet()
                        selectedEpUuids = if (selectedEpUuids.containsAll(all)) emptySet() else all
                    },
                    onMarkPlayed = {
                        onSetEpisodesPlayed(selectedEpUuids, true)
                        episodeSelectMode = false
                        selectedEpUuids = emptySet()
                    },
                    onMarkUnplayed = {
                        onSetEpisodesPlayed(selectedEpUuids, false)
                        episodeSelectMode = false
                        selectedEpUuids = emptySet()
                    },
                    onDone = {
                        episodeSelectMode = false
                        selectedEpUuids = emptySet()
                    }
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
        items(episodes, key = { it.uuid }) { ep ->
            EpisodeRow(
                episode = ep,
                selectionMode = episodeSelectMode,
                selected = ep.uuid in selectedEpUuids,
                onToggleSelect = {
                    selectedEpUuids = if (ep.uuid in selectedEpUuids) {
                        selectedEpUuids - ep.uuid
                    } else {
                        selectedEpUuids + ep.uuid
                    }
                },
                onPlay = { onPlayEpisode(ep, episodes) },
                onDownload = {
                    if (ep.isDownloaded) onDeleteDownload(ep) else onDownloadEpisode(ep)
                },
                onToggleStar = { onToggleStar(ep) },
                onTogglePlayed = { onTogglePlayed(ep) },
                onToggleArchive = { onToggleArchive(ep) },
                onAddUpNext = { onAddUpNext(ep) },
                onLongClick = { episodeActionTarget = ep }
            )
        }
    }

    ZuneSlidingModal(
        visible = episodeActionTarget != null,
        title = lastEpisodeActionTarget?.title ?: "",
        onDismiss = { episodeActionTarget = null }
    ) {
        val ep = lastEpisodeActionTarget ?: return@ZuneSlidingModal
        val isPinned = "episode:${ep.uuid}" in pinnedHomeKeys
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ZuneSheetActionButton(
                text = "play episode",
                accentFilled = true,
                onClick = {
                    episodeActionTarget = null
                    onPlayEpisode(ep, episodes)
                }
            )
            ZuneSheetActionButton(
                text = if (isPinned) "unpin from zumusika home" else "pin to zumusika home",
                checked = isPinned,
                onClick = {
                    onTogglePinEpisodeHome(ep)
                    episodeActionTarget = null
                }
            )
            ZuneSheetActionButton(
                text = "add to up next",
                onClick = {
                    onAddUpNext(ep)
                    episodeActionTarget = null
                }
            )
        }
    }
}

@Composable
fun DiscoverPivotScreen(
    subscribedFeedUrls: Set<String>,
    bottomPadding: Dp,
    onSearch: suspend (String) -> List<PodcastSearchResult>,
    onLoadCharts: suspend () -> List<PodcastSearchResult>,
    onSubscribeFeed: suspend (String) -> Boolean,
    onImportOpmlFile: () -> Unit = {},
    onOpenPodcasts: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<PodcastSearchResult>>(emptyList()) }
    var charts by remember { mutableStateOf<List<PodcastSearchResult>>(emptyList()) }
    var rssUrl by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        busy = true
        charts = onLoadCharts()
        busy = false
    }

    val runSearch: () -> Unit = {
        val q = query.trim()
        if (q.isNotEmpty()) {
            scope.launch {
                busy = true
                statusMessage = null
                searchResults = onSearch(q)
                busy = false
                if (searchResults.isEmpty()) statusMessage = "no podcasts found for \"$q\"."
            }
        }
    }

    val subscribe: (String, String) -> Unit = { feedUrl, title ->
        scope.launch {
            busy = true
            statusMessage = "subscribing to ${title.lowercase()}..."
            val ok = onSubscribeFeed(feedUrl)
            busy = false
            statusMessage = if (ok) "subscribed to ${title.lowercase()}." else "could not load feed."
        }
    }

    val panels = listOf(
        MetroPivotItem(id = "search", header = "search") {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = MetroTheme.metrics.screenHorizontalPadding,
                    end = MetroTheme.metrics.screenHorizontalPadding,
                    bottom = bottomPadding + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    MetroTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = "search podcasts",
                        placeholder = "design, tech, history...",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { runSearch() })
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MetroButton(text = "search directory", accentFilled = true, onClick = runSearch)
                    if (busy) {
                        Spacer(modifier = Modifier.height(10.dp))
                        MetroIndeterminateDots()
                    }
                    statusMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(8.dp))
                        MetroText(
                            text = msg,
                            style = MetroTheme.typography.caption,
                            color = MetroTheme.colors.accent
                        )
                    }
                }
                items(searchResults, key = { it.uuid }) { res ->
                    DiscoverResultRow(
                        result = res,
                        subscribed = res.feedUrl in subscribedFeedUrls,
                        onSubscribe = { subscribe(res.feedUrl, res.title) }
                    )
                }
            }
        },
        MetroPivotItem(id = "charts", header = "top charts") {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = MetroTheme.metrics.screenHorizontalPadding,
                    end = MetroTheme.metrics.screenHorizontalPadding,
                    bottom = bottomPadding + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (busy && charts.isEmpty()) {
                    item { MetroIndeterminateDots() }
                }
                statusMessage?.let { msg ->
                    item {
                        MetroText(
                            text = msg,
                            style = MetroTheme.typography.caption,
                            color = MetroTheme.colors.accent
                        )
                    }
                }
                items(charts, key = { it.uuid }) { res ->
                    DiscoverResultRow(
                        result = res,
                        subscribed = res.feedUrl in subscribedFeedUrls,
                        onSubscribe = { subscribe(res.feedUrl, res.title) }
                    )
                }
            }
        },
        MetroPivotItem(id = "rss", header = "add rss") {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
            ) {
                MetroText(
                    text = "paste any direct rss or atom podcast feed url to subscribe immediately.",
                    style = MetroTheme.typography.body,
                    color = MetroTheme.colors.foregroundSecondary
                )
                MetroTextField(
                    value = rssUrl,
                    onValueChange = { rssUrl = it },
                    label = "feed url",
                    placeholder = "https://feeds.example.com/podcast.xml"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetroButton(
                        text = "subscribe",
                        accentFilled = true,
                        onClick = {
                            if (rssUrl.isNotBlank()) subscribe(rssUrl.trim(), "rss feed")
                        }
                    )
                    MetroButton(text = "my shows", onClick = onOpenPodcasts)
                }
                Spacer(modifier = Modifier.height(10.dp))
                MetroText(
                    text = "IMPORT FROM POCKET CASTS OR OTHER APPS",
                    style = MetroTheme.typography.eyebrow,
                    color = MetroTheme.colors.accent
                )
                MetroText(
                    text = "import an .opml or xml podcast export file from pocket casts, antennapod, overcast, or apple podcasts.",
                    style = MetroTheme.typography.caption,
                    color = MetroTheme.colors.foregroundSecondary
                )
                MetroButton(
                    text = "import opml file",
                    onClick = onImportOpmlFile
                )
                if (busy) MetroIndeterminateDots()
                statusMessage?.let { msg ->
                    MetroText(
                        text = msg,
                        style = MetroTheme.typography.caption,
                        color = MetroTheme.colors.accent
                    )
                }
            }
        }
    )

    ZunePivot(eyebrow = "DISCOVER", items = panels)
}

@Composable
private fun DiscoverTabContent(
    subscribedFeedUrls: Set<String>,
    bottomPadding: Dp,
    onSearch: suspend (String) -> List<PodcastSearchResult>,
    onLoadCharts: suspend () -> List<PodcastSearchResult>,
    onSubscribeFeed: suspend (String) -> Boolean,
    onImportOpmlFile: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var subTab by remember { mutableStateOf(0) } // 0=search, 1=charts, 2=add rss
    var query by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<PodcastSearchResult>>(emptyList()) }
    var charts by remember { mutableStateOf<List<PodcastSearchResult>>(emptyList()) }
    var rssUrl by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(subTab) {
        if (subTab == 1 && charts.isEmpty()) {
            busy = true
            charts = onLoadCharts()
            busy = false
        }
    }

    val runSearch: () -> Unit = {
        val q = query.trim()
        if (q.isNotEmpty()) {
            scope.launch {
                busy = true
                statusMessage = null
                searchResults = onSearch(q)
                busy = false
                if (searchResults.isEmpty()) statusMessage = "no podcasts found for \"$q\"."
            }
        }
    }

    val subscribe: (String, String) -> Unit = { feedUrl, title ->
        scope.launch {
            busy = true
            statusMessage = "subscribing to ${title.lowercase()}..."
            val ok = onSubscribeFeed(feedUrl)
            busy = false
            statusMessage = if (ok) "subscribed to ${title.lowercase()}." else "could not load feed."
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding, vertical = 4.dp)
        ) {
            listOf("search", "top charts", "add rss").forEachIndexed { idx, label ->
                val active = subTab == idx
                MetroText(
                    text = label,
                    style = MetroTheme.typography.caption,
                    color = if (active) MetroTheme.colors.onAccent else MetroTheme.colors.foregroundSecondary,
                    modifier = Modifier
                        .background(if (active) ZunePalette.Orange else MetroTheme.colors.surfaceElevated)
                        .clickable { subTab = idx }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        when (subTab) {
            0 -> LazyColumn(
                contentPadding = PaddingValues(
                    start = MetroTheme.metrics.screenHorizontalPadding,
                    end = MetroTheme.metrics.screenHorizontalPadding,
                    bottom = bottomPadding + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    MetroTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = "search podcasts",
                        placeholder = "design, tech, history...",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { runSearch() })
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MetroButton(text = "search directory", accentFilled = true, onClick = runSearch)
                    if (busy) {
                        Spacer(modifier = Modifier.height(8.dp))
                        MetroIndeterminateDots()
                    }
                    statusMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(8.dp))
                        MetroText(text = msg, style = MetroTheme.typography.caption, color = MetroTheme.colors.accent)
                    }
                }
                items(searchResults, key = { it.uuid }) { res ->
                    DiscoverResultRow(
                        result = res,
                        subscribed = res.feedUrl in subscribedFeedUrls,
                        onSubscribe = { subscribe(res.feedUrl, res.title) }
                    )
                }
            }
            1 -> LazyColumn(
                contentPadding = PaddingValues(
                    start = MetroTheme.metrics.screenHorizontalPadding,
                    end = MetroTheme.metrics.screenHorizontalPadding,
                    bottom = bottomPadding + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (busy && charts.isEmpty()) item { MetroIndeterminateDots() }
                items(charts, key = { it.uuid }) { res ->
                    DiscoverResultRow(
                        result = res,
                        subscribed = res.feedUrl in subscribedFeedUrls,
                        onSubscribe = { subscribe(res.feedUrl, res.title) }
                    )
                }
            }
            else -> Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
            ) {
                MetroTextField(
                    value = rssUrl,
                    onValueChange = { rssUrl = it },
                    label = "feed url",
                    placeholder = "https://feeds.example.com/podcast.xml"
                )
                MetroButton(
                    text = "subscribe",
                    accentFilled = true,
                    onClick = { if (rssUrl.isNotBlank()) subscribe(rssUrl.trim(), "rss feed") }
                )
                Spacer(modifier = Modifier.height(6.dp))
                MetroButton(text = "import opml file", onClick = onImportOpmlFile)
                if (busy) MetroIndeterminateDots()
                statusMessage?.let { msg ->
                    MetroText(text = msg, style = MetroTheme.typography.caption, color = MetroTheme.colors.accent)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PodcastShowRow(
    podcast: Podcast,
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
            uri = podcast.artworkUrl,
            contentDescription = podcast.title,
            fallbackIcon = ZuneIcons.Podcasts,
            fallbackColor = ZunePalette.Orange.copy(alpha = 0.2f),
            modifier = Modifier.size(60.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            MetroText(
                text = podcast.title.lowercase(),
                style = MetroTheme.typography.listTitle,
                color = colors.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            MetroText(
                text = "${podcast.author.lowercase()} · ${podcast.unplayedCount} unplayed",
                style = MetroTheme.typography.listSubtitle,
                color = colors.foregroundSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EpisodeMultiSelectBar(
    selectionMode: Boolean,
    selectedCount: Int,
    allSelected: Boolean,
    onEnterSelect: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onMarkPlayed: () -> Unit,
    onMarkUnplayed: () -> Unit,
    onDone: () -> Unit
) {
    val colors = MetroTheme.colors
    if (!selectionMode) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding, vertical = 4.dp)
        ) {
            MetroButton(text = "select multiple", onClick = onEnterSelect)
        }
    } else {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding, vertical = 6.dp)
                .background(colors.surface)
                .padding(10.dp)
        ) {
            MetroButton(
                text = "mark as listened to",
                accentFilled = selectedCount > 0,
                onClick = { if (selectedCount > 0) onMarkPlayed() }
            )
            MetroButton(
                text = "unmark as listened to",
                onClick = { if (selectedCount > 0) onMarkUnplayed() }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetroButton(
                    text = if (allSelected) "clear" else "select all",
                    onClick = onToggleSelectAll
                )
                MetroButton(
                    text = "done",
                    onClick = onDone
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpisodeRow(
    episode: PodcastEpisode,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onToggleStar: () -> Unit,
    onTogglePlayed: () -> Unit,
    onToggleArchive: () -> Unit,
    onAddUpNext: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val colors = MetroTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MetroTheme.metrics.screenHorizontalPadding, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .metroTilt(maxAngleDegrees = 3f, pressScale = 0.985f)
                .then(
                    if (onLongClick != null && !selectionMode) {
                        Modifier.combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onPlay,
                            onLongClick = onLongClick
                        )
                    } else {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = if (selectionMode) onToggleSelect else onPlay
                        )
                    }
                )
        ) {
            if (selectionMode) {
                MetroCheckBox(
                    checked = selected,
                    onCheckedChange = { onToggleSelect() }
                )
                Spacer(modifier = Modifier.width(16.dp))
            }
            ZuneArtwork(
                uri = episode.artworkUrl,
                contentDescription = episode.title,
                fallbackIcon = ZuneIcons.Podcasts,
                fallbackColor = ZunePalette.Orange.copy(alpha = 0.2f),
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                MetroText(
                    text = episode.title.lowercase(),
                    style = MetroTheme.typography.body,
                    color = if (episode.isPlayed) colors.foregroundMuted else colors.foreground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                MetroText(
                    text = buildString {
                        if (episode.podcastTitle.isNotBlank()) append("${episode.podcastTitle.lowercase()} · ")
                        val d = formatPublishedDate(episode.publishedAtMs)
                        if (d.isNotBlank()) append("$d · ")
                        append(formatDurationMs(episode.durationMs))
                        if (episode.isDownloaded) append(" · offline")
                        if (episode.downloadStatus == DownloadStatus.DOWNLOADING) {
                            append(" · ${(episode.downloadProgress * 100).toInt()}%")
                        }
                    },
                    style = MetroTheme.typography.caption,
                    color = colors.foregroundSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (episode.isInProgress && episode.durationMs > 0L) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(colors.subtleDivider)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((episode.playedUpToMs.toFloat() / episode.durationMs).coerceIn(0f, 1f))
                                .background(ZunePalette.Orange)
                        )
                    }
                }
            }
        }
        if (!selectionMode) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZuneCircleIconButton(
                    iconRes = ZuneIcons.PlayArrow,
                    contentDescription = "play",
                    size = 34.dp,
                    iconSize = 18.dp,
                    filled = true,
                    onClick = onPlay
                )
                ZuneCircleIconButton(
                    iconRes = if (episode.isDownloaded) ZuneIcons.DownloadDone else ZuneIcons.Download,
                    contentDescription = "download",
                    size = 34.dp,
                    iconSize = 16.dp,
                    accentTint = episode.isDownloaded,
                    onClick = onDownload
                )
                ZuneCircleIconButton(
                    iconRes = ZuneIcons.PlaylistAdd,
                    contentDescription = "add to up next",
                    size = 34.dp,
                    iconSize = 16.dp,
                    onClick = onAddUpNext
                )
                ZuneCircleIconButton(
                    iconRes = ZuneIcons.Favorite,
                    contentDescription = "star",
                    size = 34.dp,
                    iconSize = 16.dp,
                    accentTint = episode.isStarred,
                    onClick = onToggleStar
                )
                ZuneCircleIconButton(
                    iconRes = ZuneIcons.CheckCircle,
                    contentDescription = "mark played",
                    size = 34.dp,
                    iconSize = 16.dp,
                    accentTint = episode.isPlayed,
                    onClick = onTogglePlayed
                )
                ZuneCircleIconButton(
                    iconRes = if (episode.isArchived) ZuneIcons.Unarchive else ZuneIcons.Archive,
                    contentDescription = "archive",
                    size = 34.dp,
                    iconSize = 16.dp,
                    onClick = onToggleArchive
                )
            }
        }
    }
}

@Composable
private fun DiscoverResultRow(
    result: PodcastSearchResult,
    subscribed: Boolean,
    onSubscribe: () -> Unit
) {
    val colors = MetroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        ZuneArtwork(
            uri = result.artworkUrl,
            contentDescription = result.title,
            fallbackIcon = ZuneIcons.Podcasts,
            fallbackColor = ZunePalette.Orange.copy(alpha = 0.2f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            MetroText(
                text = result.title.lowercase(),
                style = MetroTheme.typography.body,
                color = colors.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            MetroText(
                text = buildString {
                    append(result.author.lowercase())
                    if (result.category.isNotBlank()) append(" · ${result.category.lowercase()}")
                },
                style = MetroTheme.typography.caption,
                color = colors.foregroundSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        MetroButton(
            text = if (subscribed) "added" else "add",
            accentFilled = !subscribed,
            enabled = !subscribed,
            onClick = onSubscribe
        )
    }
}
