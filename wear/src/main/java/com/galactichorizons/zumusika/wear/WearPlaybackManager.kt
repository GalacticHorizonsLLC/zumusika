package com.galactichorizons.zumusika.wear

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File
import java.nio.charset.StandardCharsets

data class WearPlaybackState(
    val localQueue: List<WatchMediaItem> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
) {
    val currentItem: WatchMediaItem? get() = localQueue.getOrNull(currentIndex)
    val hasLocalMedia: Boolean get() = localQueue.isNotEmpty() && currentIndex in localQueue.indices
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

/**
 * Offline ExoPlayer engine for playing saved songs, audiobooks+narration, and podcasts directly
 * on the Galaxy Watch4 Classic — plus remote command helpers for controlling the phone queue.
 */
class WearPlaybackManager(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val messageClient by lazy { Wearable.getMessageClient(appContext) }
    private val nodeClient by lazy { Wearable.getNodeClient(appContext) }

    private var player: ExoPlayer? = null
    private var pollJob: Job? = null
    private var queueItems: List<WatchMediaItem> = emptyList()

    private val _state = MutableStateFlow(WearPlaybackState())
    val state: StateFlow<WearPlaybackState> = _state.asStateFlow()

    private fun ensurePlayer(): ExoPlayer {
        return player ?: ExoPlayer.Builder(appContext)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { ep ->
                ep.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) {
                        publish()
                    }
                })
                player = ep
                startPolling()
            }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                publish()
                delay(500L)
            }
        }
    }

    private fun publish() {
        val ep = player ?: return
        val idx = ep.currentMediaItemIndex.takeIf { it in queueItems.indices } ?: -1
        val dur = ep.duration.takeIf { it != C.TIME_UNSET && it > 0L }
            ?: queueItems.getOrNull(idx)?.durationMs
            ?: 0L
        _state.value = WearPlaybackState(
            localQueue = queueItems,
            currentIndex = idx,
            isPlaying = ep.isPlaying,
            positionMs = ep.currentPosition.coerceAtLeast(0L),
            durationMs = dur
        )
    }

    fun playItems(items: List<WatchMediaItem>, startIndex: Int) {
        if (items.isEmpty()) return
        queueItems = items
        val ep = ensurePlayer()
        val mediaItems = items.map { item ->
            MediaItem.Builder()
                .setMediaId(item.id)
                .setUri(Uri.fromFile(File(item.filePath)))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(item.title)
                        .setArtist(item.artist)
                        .setAlbumTitle(item.album)
                        .build()
                )
                .build()
        }
        ep.setMediaItems(mediaItems, startIndex.coerceIn(0, items.lastIndex), 0L)
        ep.prepare()
        ep.play()
        publish()
    }

    fun togglePlayPause() {
        val ep = player ?: return
        if (ep.isPlaying) ep.pause() else ep.play()
        publish()
    }

    fun next() {
        val ep = player ?: return
        ep.seekToNextMediaItem()
        publish()
    }

    fun previous() {
        val ep = player ?: return
        ep.seekToPreviousMediaItem()
        publish()
    }

    fun jumpTo(index: Int) {
        val ep = player ?: return
        if (index in queueItems.indices) {
            ep.seekTo(index, 0L)
            ep.play()
            publish()
        }
    }

    fun sendPhoneCommand(cmd: String) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val nodes = nodeClient.connectedNodes.await()
                val payload = cmd.toByteArray(StandardCharsets.UTF_8)
                nodes.forEach { node ->
                    messageClient.sendMessage(node.id, "/zumusika/cmd", payload).await()
                }
            }
        }
    }
}
