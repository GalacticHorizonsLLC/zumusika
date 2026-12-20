package com.galactichorizons.zumusika.playback

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.galactichorizons.zumusika.music.model.Song
import com.galactichorizons.zumusika.podcasts.model.PodcastEpisode
import com.galactichorizons.zumusika.podcasts.model.TrimSilenceMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ZunePlayerController(
    context: Context,
    private val persistence: ZunePlaybackPersistence
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controller: MediaController? = null
    private var pollJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var sleepEndAtMs: Long = 0L
    private var pendingCommand: (() -> Unit)? = null

    private val _state = MutableStateFlow(seedFromPersistence())
    val state: StateFlow<ZunePlaybackState> = _state.asStateFlow()

    private fun seedFromPersistence(): ZunePlaybackState {
        val saved = persistence.load()
        return ZunePlaybackState(
            queue = saved.queue,
            currentIndex = saved.currentIndex,
            positionMs = saved.positionMs,
            durationMs = saved.currentItem?.durationMs ?: 0L,
            shuffleEnabled = saved.shuffleEnabled,
            repeatMode = saved.repeatMode,
            playbackSpeed = saved.playbackSpeed,
            trimSilenceMode = saved.trimSilenceMode,
            volumeBoostEnabled = saved.volumeBoostEnabled
        )
    }

    fun connect() {
        if (controller != null) return
        scope.launch {
            try {
                val token = SessionToken(
                    appContext,
                    ComponentName(appContext, ZunePlaybackService::class.java)
                )
                val mc = MediaController.Builder(appContext, token).buildAsync().await()
                controller = mc
                mc.addListener(listener)
                syncFromController()
                startPolling()
                pendingCommand?.let { action ->
                    pendingCommand = null
                    action()
                }
            } catch (_: Exception) {
                _state.update { it.copy(isServiceConnected = false) }
            }
        }
    }

    fun disconnect() {
        pollJob?.cancel()
        pollJob = null
        controller?.removeListener(listener)
        controller?.release()
        controller = null
        _state.update { it.copy(isServiceConnected = false) }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                syncFromController()
                delay(400L)
            }
        }
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromController()
        }

        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            if (_state.value.sleepTimerEndOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                pause()
                cancelSleepTimer()
            }
            syncFromController()
        }
    }

    private fun syncFromController() {
        val mc = controller ?: return
        val items = (0 until mc.mediaItemCount).mapNotNull { i ->
            ZuneMediaItem.fromMedia3Item(mc.getMediaItemAt(i))
        }
        val idx = if (items.isNotEmpty()) mc.currentMediaItemIndex.coerceIn(0, items.lastIndex) else -1
        val duration = mc.duration.takeIf { it != C.TIME_UNSET && it > 0L }
            ?: items.getOrNull(idx)?.durationMs
            ?: 0L
        val sleepRem = if (sleepEndAtMs > 0L) (sleepEndAtMs - System.currentTimeMillis()).coerceAtLeast(0L) else 0L
        val repeat = when (mc.repeatMode) {
            Player.REPEAT_MODE_ALL -> ZuneRepeatMode.ALL
            Player.REPEAT_MODE_ONE -> ZuneRepeatMode.ONE
            else -> ZuneRepeatMode.OFF
        }
        _state.update { prev ->
            prev.copy(
                queue = items.ifEmpty { prev.queue },
                currentIndex = if (items.isNotEmpty()) idx else prev.currentIndex,
                isPlaying = mc.isPlaying,
                isBuffering = mc.playbackState == Player.STATE_BUFFERING,
                positionMs = mc.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                bufferedPositionMs = mc.bufferedPosition.coerceAtLeast(0L),
                shuffleEnabled = mc.shuffleModeEnabled,
                repeatMode = repeat,
                playbackSpeed = mc.playbackParameters.speed,
                sleepTimerRemainingMs = sleepRem,
                isServiceConnected = true,
                lastError = mc.playerError?.message
            )
        }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        val items = songs.map(ZuneMediaItem::fromSong)
        val idx = if (shuffle) songs.indices.random() else startIndex.coerceIn(0, items.lastIndex)
        playQueue(items, startIndex = idx, startPositionMs = 0L, shuffle = shuffle)
    }

    fun playEpisode(episode: PodcastEpisode, queueAfter: List<PodcastEpisode> = emptyList()) {
        val all = buildList {
            add(episode)
            addAll(queueAfter.filterNot { it.uuid == episode.uuid })
        }.map(ZuneMediaItem::fromEpisode)
        val startPos = if (episode.isPlayed) 0L else episode.playedUpToMs
        playQueue(all, startIndex = 0, startPositionMs = startPos, shuffle = false)
    }

    fun playQueue(
        items: List<ZuneMediaItem>,
        startIndex: Int = 0,
        startPositionMs: Long = 0L,
        shuffle: Boolean = false
    ) {
        if (items.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, items.lastIndex)
        persistence.save(
            persistence.load().copy(
                queue = items,
                currentIndex = safeIdx,
                positionMs = startPositionMs,
                shuffleEnabled = shuffle
            )
        )
        val mc = controller
        if (mc == null) {
            connect()
            scope.launch {
                repeat(15) {
                    delay(100L)
                    if (controller != null) {
                        playQueueOnController(controller!!, items, safeIdx, startPositionMs, shuffle)
                        return@launch
                    }
                }
            }
            return
        }
        playQueueOnController(mc, items, safeIdx, startPositionMs, shuffle)
    }

    private fun playQueueOnController(
        mc: MediaController,
        items: List<ZuneMediaItem>,
        startIndex: Int,
        startPositionMs: Long,
        shuffle: Boolean
    ) {
        mc.shuffleModeEnabled = shuffle
        mc.setMediaItems(items.map { it.toMedia3Item() }, startIndex, startPositionMs)
        mc.prepare()
        mc.play()
        syncFromController()
    }

    fun addNext(item: ZuneMediaItem) {
        val mc = controller ?: return
        val insertIndex = (mc.currentMediaItemIndex + 1).coerceAtMost(mc.mediaItemCount)
        mc.addMediaItem(insertIndex, item.toMedia3Item())
        syncFromController()
    }

    fun appendToQueue(item: ZuneMediaItem) {
        val mc = controller ?: return
        mc.addMediaItem(item.toMedia3Item())
        syncFromController()
    }

    fun skipToQueueIndex(index: Int) {
        val mc = controller ?: return
        if (index in 0 until mc.mediaItemCount) {
            mc.seekTo(index, 0L)
            mc.play()
            syncFromController()
        }
    }

    fun removeFromQueue(index: Int) {
        val mc = controller ?: return
        if (index in 0 until mc.mediaItemCount) {
            mc.removeMediaItem(index)
            syncFromController()
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val mc = controller ?: return
        if (fromIndex == toIndex) return
        if (fromIndex !in 0 until mc.mediaItemCount || toIndex !in 0 until mc.mediaItemCount) return
        mc.moveMediaItem(fromIndex, toIndex)
        syncFromController()
    }

    fun removeQueueIndices(indices: Set<Int>) {
        val mc = controller ?: return
        if (indices.isEmpty()) return
        // Remove in descending index order so earlier indices stay valid.
        indices.sortedDescending().forEach { idx ->
            if (idx in 0 until mc.mediaItemCount) {
                mc.removeMediaItem(idx)
            }
        }
        syncFromController()
    }

    fun togglePlayPause() {
        val mc = controller
        if (mc == null) {
            pendingCommand = { togglePlayPause() }
            connect()
            return
        }
        if (mc.isPlaying) mc.pause() else mc.play()
        syncFromController()
    }

    fun pause() {
        controller?.pause()
        syncFromController()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
        syncFromController()
    }

    fun skipNext() {
        val mc = controller ?: return
        if (_state.value.currentItem?.isPodcast == true) {
            mc.sendCustomCommand(SessionCommand(ZunePlaybackService.CMD_SKIP_FORWARD, Bundle.EMPTY), Bundle.EMPTY)
        } else {
            mc.seekToNextMediaItem()
        }
        syncFromController()
    }

    fun skipPrevious() {
        val mc = controller ?: return
        if (_state.value.currentItem?.isPodcast == true) {
            mc.sendCustomCommand(SessionCommand(ZunePlaybackService.CMD_SKIP_BACK, Bundle.EMPTY), Bundle.EMPTY)
        } else {
            mc.seekToPreviousMediaItem()
        }
        syncFromController()
    }

    fun skipForward30() {
        controller?.sendCustomCommand(SessionCommand(ZunePlaybackService.CMD_SKIP_FORWARD, Bundle.EMPTY), Bundle.EMPTY)
    }

    fun skipBack10() {
        controller?.sendCustomCommand(SessionCommand(ZunePlaybackService.CMD_SKIP_BACK, Bundle.EMPTY), Bundle.EMPTY)
    }

    fun toggleShuffle() {
        val mc = controller ?: return
        mc.shuffleModeEnabled = !mc.shuffleModeEnabled
        syncFromController()
    }

    fun cycleRepeatMode() {
        val mc = controller ?: return
        mc.repeatMode = when (mc.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        syncFromController()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 3.0f)
        controller?.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setTrimSilenceMode(mode: TrimSilenceMode) {
        _state.update { it.copy(trimSilenceMode = mode) }
        val args = Bundle().apply { putInt(ZunePlaybackService.ARG_TRIM_ORDINAL, mode.ordinal) }
        controller?.sendCustomCommand(SessionCommand(ZunePlaybackService.CMD_SET_TRIM_SILENCE, Bundle.EMPTY), args)
    }

    fun setVolumeBoost(enabled: Boolean) {
        _state.update { it.copy(volumeBoostEnabled = enabled) }
        val args = Bundle().apply { putBoolean(ZunePlaybackService.ARG_VOLUME_BOOST, enabled) }
        controller?.sendCustomCommand(SessionCommand(ZunePlaybackService.CMD_SET_VOLUME_BOOST, Bundle.EMPTY), args)
    }

    fun setSleepTimerMinutes(minutes: Int) {
        cancelSleepTimer()
        if (minutes <= 0) return
        sleepEndAtMs = System.currentTimeMillis() + minutes * 60_000L
        _state.update { it.copy(sleepTimerRemainingMs = minutes * 60_000L, sleepTimerEndOfTrack = false) }
        sleepTimerJob = scope.launch {
            while (isActive) {
                val rem = sleepEndAtMs - System.currentTimeMillis()
                if (rem <= 0L) {
                    pause()
                    cancelSleepTimer()
                    break
                }
                _state.update { it.copy(sleepTimerRemainingMs = rem) }
                delay(1_000L)
            }
        }
    }

    fun setSleepTimerEndOfTrack() {
        cancelSleepTimer()
        _state.update { it.copy(sleepTimerEndOfTrack = true, sleepTimerRemainingMs = 0L) }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepEndAtMs = 0L
        _state.update { it.copy(sleepTimerRemainingMs = 0L, sleepTimerEndOfTrack = false) }
    }

    fun reliabilityStatus(): PlaybackReliabilityStatus {
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val pm = appContext.getSystemService<PowerManager>()
        val ignoringBattery = pm?.isIgnoringBatteryOptimizations(appContext.packageName) ?: false
        val saved = persistence.load()
        val pausedAgo = if (saved.lastPausedAtMs > 0L) {
            ((System.currentTimeMillis() - saved.lastPausedAtMs) / 1000L).coerceAtLeast(0L)
        } else 0L
        return PlaybackReliabilityStatus(
            notificationsGranted = notifGranted,
            ignoringBatteryOptimizations = ignoringBattery,
            serviceActive = ZunePlaybackService.isServiceRunning,
            sessionConnected = controller != null,
            savedQueueCount = saved.queue.size,
            savedPositionMs = saved.positionMs,
            resumeRecoveryCount = saved.resumeRecoveryCount,
            lastPausedAgoSec = pausedAgo
        )
    }
}
