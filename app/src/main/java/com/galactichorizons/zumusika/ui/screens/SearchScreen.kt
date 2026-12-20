package com.galactichorizons.zumusika.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.metroui.components.MetroButton
import com.metroui.components.MetroIndeterminateDots
import com.metroui.components.MetroListItem
import com.metroui.components.MetroPageHeader
import com.metroui.components.MetroText
import com.metroui.components.MetroTextField
import com.metroui.theme.MetroTheme
import com.galactichorizons.zumusika.music.model.Song
import com.galactichorizons.zumusika.music.repository.MusicSearchResult
import com.galactichorizons.zumusika.podcasts.model.Podcast
import com.galactichorizons.zumusika.podcasts.model.PodcastSearchResult
import com.galactichorizons.zumusika.ui.components.ZunePalette
import com.galactichorizons.zumusika.ui.components.formatDurationMs
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    localPodcasts: List<Podcast>,
    bottomPadding: Dp,
    onSearchMusic: (String) -> MusicSearchResult,
    onSearchOnlinePodcasts: suspend (String) -> List<PodcastSearchResult>,
    onSubscribeFeed: suspend (String) -> Boolean,
    onPlaySong: (Song, List<Song>) -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (Long) -> Unit,
    onOpenPodcast: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var onlineResults by remember { mutableStateOf<List<PodcastSearchResult>>(emptyList()) }
    var searchingOnline by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        delay(160L)
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
    }

    val musicResults = remember(query) { onSearchMusic(query) }
    val matchingShows = remember(query, localPodcasts) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else localPodcasts.filter { it.title.lowercase().contains(q) || it.author.lowercase().contains(q) }
    }

    val searchOnline: () -> Unit = {
        val q = query.trim()
        if (q.isNotEmpty()) {
            scope.launch {
                searchingOnline = true
                onlineResults = onSearchOnlinePodcasts(q)
                searchingOnline = false
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        item {
            MetroPageHeader(eyebrow = "ZUMUSIKA", title = "search")
            Column(
                modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
            ) {
                val colors = MetroTheme.colors
                val metrics = MetroTheme.metrics
                val tfInteraction = remember { MutableInteractionSource() }
                val tfFocused by tfInteraction.collectIsFocusedAsState()
                MetroText(
                    text = "music & podcasts",
                    style = MetroTheme.typography.listSubtitle,
                    color = colors.foregroundSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = MetroTheme.typography.body.copy(color = colors.foreground),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { searchOnline() }),
                    interactionSource = tfInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    decorationBox = { inner ->
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = metrics.touchTargetMin)
                                .background(
                                    if (tfFocused && colors.isDark) Color(0xFF262626)
                                    else if (tfFocused) Color.White
                                    else colors.inputBackground
                                )
                                .border(
                                    metrics.borderWidth,
                                    if (tfFocused) colors.accent else colors.chromeBorder.copy(alpha = 0.72f)
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            if (query.isEmpty()) {
                                MetroText(
                                    text = "search songs, albums, artists, shows",
                                    style = MetroTheme.typography.body,
                                    color = colors.foregroundMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            inner()
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                MetroButton(
                    text = "search online podcasts",
                    accentFilled = true,
                    onClick = searchOnline
                )
                if (searchingOnline) {
                    Spacer(modifier = Modifier.height(10.dp))
                    MetroIndeterminateDots()
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        if (musicResults.songs.isNotEmpty()) {
            item {
                SearchEyebrow("SONGS (${musicResults.songs.size})")
            }
            items(musicResults.songs, key = { "s_${it.id}" }) { song ->
                MetroListItem(
                    title = song.title,
                    subtitle = "${song.displayArtist} · ${song.displayAlbum}",
                    meta = formatDurationMs(song.durationMs),
                    onClick = { onPlaySong(song, musicResults.songs) },
                    modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                )
            }
        }

        if (musicResults.albums.isNotEmpty()) {
            item { SearchEyebrow("ALBUMS (${musicResults.albums.size})") }
            items(musicResults.albums, key = { "a_${it.id}" }) { album ->
                MetroListItem(
                    title = album.title,
                    subtitle = album.displayArtist,
                    onClick = { onOpenAlbum(album.id) },
                    modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                )
            }
        }

        if (musicResults.artists.isNotEmpty()) {
            item { SearchEyebrow("ARTISTS (${musicResults.artists.size})") }
            items(musicResults.artists, key = { "ar_${it.id}_${it.name}" }) { artist ->
                MetroListItem(
                    title = artist.name,
                    subtitle = "${artist.songCount} songs",
                    onClick = { onOpenArtist(artist.id) },
                    modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                )
            }
        }

        if (matchingShows.isNotEmpty()) {
            item { SearchEyebrow("SUBSCRIBED SHOWS (${matchingShows.size})") }
            items(matchingShows, key = { "lp_${it.uuid}" }) { pod ->
                MetroListItem(
                    title = pod.title,
                    subtitle = pod.author,
                    showAccentStrip = true,
                    accentColor = ZunePalette.Orange,
                    onClick = { onOpenPodcast(pod.uuid) },
                    modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                )
            }
        }

        if (onlineResults.isNotEmpty()) {
            item { SearchEyebrow("ONLINE PODCASTS (${onlineResults.size})") }
            items(onlineResults, key = { "op_${it.uuid}" }) { res ->
                MetroListItem(
                    title = res.title,
                    subtitle = "${res.author} · tap to subscribe",
                    showAccentStrip = true,
                    accentColor = ZunePalette.HotPink,
                    onClick = {
                        scope.launch {
                            onSubscribeFeed(res.feedUrl)
                        }
                    },
                    modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                )
            }
        }
    }
}

@Composable
private fun SearchEyebrow(text: String) {
    MetroText(
        text = text,
        style = MetroTheme.typography.eyebrow,
        color = MetroTheme.colors.accent,
        modifier = Modifier.padding(
            horizontal = MetroTheme.metrics.screenHorizontalPadding,
            vertical = 8.dp
        )
    )
}
