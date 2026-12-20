package com.galactichorizons.zumusika.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metroui.components.MetroButton
import com.metroui.components.MetroListItem
import com.metroui.components.MetroPivot
import com.metroui.components.MetroPivotItem
import com.metroui.components.MetroTextField
import com.metroui.theme.MetroTheme
import com.galactichorizons.zumusika.music.model.Playlist
import com.galactichorizons.zumusika.music.model.SmartPlaylistType
import com.galactichorizons.zumusika.ui.components.ZuneEmptyState
import com.galactichorizons.zumusika.ui.components.ZunePivot
import com.galactichorizons.zumusika.ui.components.ZuneSheetActionButton
import com.galactichorizons.zumusika.ui.components.ZuneSlidingModal

@Composable
fun PlaylistsPivotScreen(
    playlists: List<Playlist>,
    bottomPadding: Dp,
    onOpenPlaylist: (Long) -> Unit,
    onOpenSmartPlaylist: (SmartPlaylistType) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onTogglePin: (Long, Boolean) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    pinnedHomeKeys: Set<String> = emptySet(),
    onTogglePinHome: (Playlist) -> Unit = {}
) {
    var createOpen by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<Playlist?>(null) }

    val panels = listOf(
        MetroPivotItem(id = "custom", header = "playlists") {
            LazyColumn(
                contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    MetroButton(
                        text = "+ new playlist",
                        accentFilled = true,
                        onClick = {
                            newName = ""
                            createOpen = true
                        },
                        modifier = Modifier.padding(
                            horizontal = MetroTheme.metrics.screenHorizontalPadding,
                            vertical = 8.dp
                        )
                    )
                }
                if (playlists.isEmpty()) {
                    item {
                        ZuneEmptyState(
                            eyebrow = "NO PLAYLISTS",
                            message = "create a custom playlist or explore your smart lists."
                        )
                    }
                } else {
                    items(playlists, key = { it.id }) { pl ->
                        MetroListItem(
                            title = pl.name,
                            subtitle = "${pl.songCount} items${if (pl.isPinned) " · pinned" else ""}",
                            showAccentStrip = pl.isPinned,
                            continuumKey = "playlist_${pl.id}",
                            onClick = { onOpenPlaylist(pl.id) },
                            onLongClick = { actionTarget = pl },
                            modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                        )
                    }
                }
            }
        },
        MetroPivotItem(id = "smart", header = "smart lists") {
            LazyColumn(
                contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(SmartPlaylistType.entries, key = { it.id }) { smart ->
                    val desc = when (smart) {
                        SmartPlaylistType.FAVORITES -> "songs you starred"
                        SmartPlaylistType.RECENTLY_ADDED -> "newest tracks in your library"
                        SmartPlaylistType.RECENTLY_PLAYED -> "your recent listening history"
                        SmartPlaylistType.TOP_PLAYED -> "most played songs"
                    }
                    MetroListItem(
                        title = smart.label,
                        subtitle = desc,
                        showAccentStrip = true,
                        continuumKey = "smart_${smart.id}",
                        onClick = { onOpenSmartPlaylist(smart) },
                        modifier = Modifier.padding(horizontal = MetroTheme.metrics.screenHorizontalPadding)
                    )
                }
            }
        }
    )

    ZunePivot(eyebrow = "COLLECTION", items = panels)

    ZuneSlidingModal(visible = createOpen, title = "new playlist", onDismiss = { createOpen = false }) {
        MetroTextField(
            value = newName,
            onValueChange = { newName = it },
            label = "playlist name",
            placeholder = "late night drives"
        )
        Spacer(modifier = Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ZuneSheetActionButton(
                text = "create",
                accentFilled = true,
                onClick = {
                    onCreatePlaylist(newName.ifBlank { "new playlist" })
                    createOpen = false
                }
            )
            ZuneSheetActionButton(text = "cancel", onClick = { createOpen = false })
        }
    }

    var lastActionTarget by remember { mutableStateOf<Playlist?>(null) }
    if (actionTarget != null) lastActionTarget = actionTarget
    ZuneSlidingModal(
        visible = actionTarget != null,
        title = lastActionTarget?.name ?: "",
        onDismiss = { actionTarget = null }
    ) {
        val target = lastActionTarget ?: return@ZuneSlidingModal
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val isHomePinned = "playlist:${target.id}" in pinnedHomeKeys
            ZuneSheetActionButton(
                text = if (isHomePinned) "unpin from zumusika home" else "pin to zumusika home",
                checked = isHomePinned,
                onClick = {
                    onTogglePinHome(target)
                    actionTarget = null
                }
            )
            ZuneSheetActionButton(
                text = if (target.isPinned) "unpin from pins tab" else "pin to pins tab",
                checked = target.isPinned,
                onClick = {
                    onTogglePin(target.id, !target.isPinned)
                    actionTarget = null
                }
            )
            ZuneSheetActionButton(
                text = "delete playlist",
                destructive = true,
                onClick = {
                    onDeletePlaylist(target.id)
                    actionTarget = null
                }
            )
        }
    }
}
