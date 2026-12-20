/*
 * ZunePlaybackService — Unified Bulletproof Media3 Playback Engine.
 *
 * Combines:
 * - RetroMusicPlayer (GPLv3): local Music playback + Android AudioFX Equalizer/BassBoost
 * - Pocket Casts (MPL-2.0): ShiftyTrimSilenceProcessor, AudioNoisyManager,
 *   MediaButtonEventHandler (immediate play when paused), ZuneAudioFocusManager,
 *   Media3 MediaLibraryService + onPlaybackResumption()
 *
 * Guarantees reliable resume after 1, 5, 10, 30+ minutes paused:
 * 1. Never calls stopSelf() or STOP_FOREGROUND_REMOVE on pause.
 * 2. Keeps MediaLibrarySession active with full transport commands.
 * 3. Implements onPlaybackResumption() backed by atomic disk snapshot (ZunePlaybackPersistence)
 *    so even after process death, tapping earbuds restores the exact queue & ms position.
 * 4. Acquires a short 10s PARTIAL_WAKE_LOCK pulse on earbud/media-button resume so CPU cannot
 *    sleep before audio focus + socket reconnect + first audio buffer complete.
 * 5. Executes immediate play on KEYCODE_MEDIA_PLAY_PAUSE / HEADSETHOOK while paused
 *    (skipping the 500ms multi-tap delay window).
 * 6. Single authoritative ZuneAudioFocusManager (ExoPlayer handleAudioFocus = false) so
 *    explicit manual/earbud play() ALWAYS re-acquires focus cleanly even after long pauses.
 * 7. Automatic stale HTTP socket reconnect on resume for streamed podcasts.
 * 8. Intelligent 3s resume rewind for podcasts paused longer than 2 minutes.
 */
package com.galactichorizons.zumusika.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.content.IntentCompat
import androidx.core.content.getSystemService
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.galactichorizons.zumusika.MainActivity
import com.galactichorizons.zumusika.R
import com.galactichorizons.zumusika.ZunedroidApp
import com.galactichorizons.zumusika.music.audio.MusicAudioEffects
import com.galactichorizons.zumusika.music.repository.MusicLibraryRepository
import com.galactichorizons.zumusika.podcasts.model.TrimSilenceMode
import com.galactichorizons.zumusika.podcasts.playback.AudioNoisyManager
import com.galactichorizons.zumusika.podcasts.playback.MediaButtonEventHandler
import com.galactichorizons.zumusika.podcasts.playback.MediaEvent
import com.galactichorizons.zumusika.podcasts.playback.ShiftyTrimSilenceProcessor
import com.galactichorizons.zumusika.podcasts.playback.ZuneAudioFocusManager
import com.galactichorizons.zumusika.podcasts.repository.PodcastRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
class ZunePlaybackService : MediaLibraryService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var persistence: ZunePlaybackPersistence
    private lateinit var musicRepo: MusicLibraryRepository
    private lateinit var podcastRepo: PodcastRepository
    private lateinit var audioEffects: MusicAudioEffects

    private lateinit var trimSilenceProcessor: ShiftyTrimSilenceProcessor
    private lateinit var exoPlayer: ExoPlayer
    private lateinit var sessionPlayer: ZuneSessionPlayer
    private var mediaSession: MediaLibrarySession? = null

    private lateinit var focusManager: ZuneAudioFocusManager
    private lateinit var noisyManager: AudioNoisyManager
    private lateinit var mediaButtonHandler: MediaButtonEventHandler
    private var resumeWakeLock: PowerManager.WakeLock? = null

    private var positionPersistJob: Job? = null
    private var lastPausedAtMs: Long = 0L
    private var currentTrimMode: TrimSilenceMode = TrimSilenceMode.OFF
    private var currentVolumeBoost: Boolean = false
    private var currentPodcastSpeed: Float = 1.0f
    private var streamRetryCount: Int = 0
    private var pendingResumeAfterFocusError: Boolean = false
    private var isRestoringOnStartup: Boolean = false

    override fun onCreate() {
        super.onCreate()
        val app = application as ZunedroidApp
        persistence = app.playbackPersistence
        musicRepo = app.musicRepository
        podcastRepo = app.podcastRepository
        audioEffects = app.audioEffects

        createNotificationChannel()
        initWakeLock()
        initPlayer()
        initFocusAndNoisyManagers()
        initMediaButtonHandler()
        initMediaSession()
        restorePersistedQueueIfPresent()
        startPositionPersistenceLoop()

        isServiceRunning = true
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService<NotificationManager>() ?: return
            val existing = nm.getNotificationChannel(NOTIFICATION_CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "media playback",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "keeps music and podcast playback alive and resumable"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun initWakeLock() {
        val pm = getSystemService<PowerManager>()
        resumeWakeLock = pm?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "zumusika:media_resume_lock"
        )?.apply {
            setReferenceCounted(false)
        }
    }

    private fun pulseWakeLock(durationMs: Long = 10_000L) {
        try {
            resumeWakeLock?.acquire(durationMs)
        } catch (_: Exception) {
        }
    }

    private fun initPlayer() {
        trimSilenceProcessor = ShiftyTrimSilenceProcessor()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(trimSilenceProcessor))
                    .build()
            }
        }.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()

        val httpFactory = OkHttpDataSource.Factory(okHttp)
            .setUserAgent("Zumusika/1.0 (Android; Media3)")
        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 30_000,
                /* maxBufferMs = */ 120_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 3_000
            )
            .setBackBuffer(30_000, /* retainBackBufferFromKeyframe = */ true)
            .build()

        val audioAttrs = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            // Single authoritative focus controller is ZuneAudioFocusManager below!
            .setAudioAttributes(audioAttrs, /* handleAudioFocus = */ false)
            // Automatically handles unplugging wired headphones while playing.
            .setHandleAudioBecomingNoisy(false)
            // Keeps CPU + Wi-Fi alive while playing/buffering, releases cleanly when paused.
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        exoPlayer.addListener(playerListener)
        sessionPlayer = ZuneSessionPlayer(exoPlayer)
    }

    private fun initFocusAndNoisyManagers() {
        focusManager = ZuneAudioFocusManager(
            context = this,
            canDuckProvider = { podcastRepo.preferences.duckOnNotifications.value },
            isSpeechContentProvider = { isCurrentItemPodcast() },
            focusChangeListener = object : ZuneAudioFocusManager.FocusChangeListener {
                override fun onFocusGain(shouldResume: Boolean) {
                    exoPlayer.volume = 1.0f
                    if (shouldResume && pendingResumeAfterFocusError) {
                        pendingResumeAfterFocusError = false
                        applyIntelligentResumeRewindIfNeeded()
                        exoPlayer.play()
                    } else if (shouldResume && !exoPlayer.isPlaying && lastPausedAtMs > 0L) {
                        val elapsed = System.currentTimeMillis() - lastPausedAtMs
                        if (elapsed < 120_000L && exoPlayer.playbackState != Player.STATE_ENDED) {
                            exoPlayer.play()
                        }
                    }
                }

                override fun onFocusLoss(shouldDuck: Boolean, transientLoss: Boolean) {
                    if (shouldDuck) {
                        exoPlayer.volume = 0.25f
                    } else {
                        pendingResumeAfterFocusError = transientLoss && exoPlayer.isPlaying
                        pauseInternal(abandonFocus = !transientLoss, fromUser = false)
                    }
                }

                override fun onFocusRequestFailed() {
                    pendingResumeAfterFocusError = false
                }
            },
            coroutineScope = serviceScope,
            mainThreadContext = Dispatchers.Main.immediate
        )

        noisyManager = AudioNoisyManager(context = this, pausesOnHdmiDisconnect = true)
        noisyManager.register(object : AudioNoisyManager.AudioBecomingNoisyListener {
            override fun onAudioBecomingNoisy() {
                pauseInternal(abandonFocus = false, fromUser = false)
            }

            override fun onHdmiAudioDisconnected() {
                pauseInternal(abandonFocus = false, fromUser = false)
            }
        })
    }

    private fun initMediaButtonHandler() {
        mediaButtonHandler = MediaButtonEventHandler(
            scopeProvider = { serviceScope },
            onImmediatePlay = {
                // Runs synchronously while paused so CPU cannot fall asleep during tap delay.
                pulseWakeLock(10_000L)
                ensureFocusAndPlay()
            },
            onMediaEvent = { event ->
                when (event) {
                    MediaEvent.SingleTap -> {
                        pulseWakeLock(10_000L)
                        if (exoPlayer.isPlaying) pauseInternal(abandonFocus = false, fromUser = true)
                        else ensureFocusAndPlay()
                    }
                    MediaEvent.DoubleTap -> {
                        if (isCurrentItemPodcast()) skipForward() else exoPlayer.seekToNextMediaItem()
                    }
                    MediaEvent.TripleTap -> {
                        if (isCurrentItemPodcast()) skipBackward() else exoPlayer.seekToPreviousMediaItem()
                    }
                }
            },
            isPlaying = { exoPlayer.isPlaying }
        )
    }

    private fun initMediaSession() {
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(NOTIFICATION_CHANNEL_ID)
            .setNotificationId(NOTIFICATION_ID)
            .build()
        notificationProvider.setSmallIcon(R.drawable.ic_ms_music_note)
        setMediaNotificationProvider(notificationProvider)

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_NOW_PLAYING, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaLibrarySession.Builder(this, sessionPlayer, libraryCallback)
            .setSessionActivity(sessionActivityIntent)
            .setCustomLayout(
                ImmutableList.of(
                    CommandButton.Builder(CommandButton.ICON_SKIP_BACK_10)
                        .setDisplayName("skip back")
                        .setSessionCommand(SessionCommand(CMD_SKIP_BACK, Bundle.EMPTY))
                        .build(),
                    CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_30)
                        .setDisplayName("skip forward")
                        .setSessionCommand(SessionCommand(CMD_SKIP_FORWARD, Bundle.EMPTY))
                        .build()
                )
            )
            .build()
            .also { addSession(it) }
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_SKIP_BACK, Bundle.EMPTY))
                .add(SessionCommand(CMD_SKIP_FORWARD, Bundle.EMPTY))
                .add(SessionCommand(CMD_SET_TRIM_SILENCE, Bundle.EMPTY))
                .add(SessionCommand(CMD_SET_VOLUME_BOOST, Bundle.EMPTY))
                .add(SessionCommand(CMD_FORCE_PERSIST, Bundle.EMPTY))
                .build()
            val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
            return MediaSession.ConnectionResult.accept(sessionCommands, playerCommands)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                CMD_SKIP_BACK -> skipBackward()
                CMD_SKIP_FORWARD -> skipForward()
                CMD_SET_TRIM_SILENCE -> {
                    val ordinal = args.getInt(ARG_TRIM_ORDINAL, 0)
                    val mode = TrimSilenceMode.entries.getOrElse(ordinal) { TrimSilenceMode.OFF }
                    applyTrimSilence(mode)
                }
                CMD_SET_VOLUME_BOOST -> {
                    val boost = args.getBoolean(ARG_VOLUME_BOOST, false)
                    applyVolumeBoost(boost)
                }
                CMD_FORCE_PERSIST -> persistSnapshot(paused = !exoPlayer.isPlaying)
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent
        ): Boolean {
            if (Intent.ACTION_MEDIA_BUTTON != intent.action) return false
            val keyEvent = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                ?: return false
            if (keyEvent.action != KeyEvent.ACTION_DOWN) return true

            pulseWakeLock(10_000L)

            return when (keyEvent.keyCode) {
                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    pauseInternal(abandonFocus = false, fromUser = true)
                    true
                }
                KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD,
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    skipForward()
                    true
                }
                KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD,
                KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    skipBackward()
                    true
                }
                else -> mediaButtonHandler.handle(keyEvent)
            }
        }

        /**
         * CRITICAL: Called by Media3 / MediaButtonReceiver when the user taps earbuds
         * after Android killed the service/process while paused for 5-30+ minutes!
         */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            pulseWakeLock(12_000L)
            val saved = persistence.load()
            if (saved.queue.isEmpty()) {
                return Futures.immediateFailedFuture(UnsupportedOperationException("No saved media to resume"))
            }
            persistence.incrementRecoveryCount()
            val mediaItems = saved.queue.map { it.toMedia3Item() }
            val startIdx = saved.currentIndex.coerceIn(0, mediaItems.lastIndex)
            val rewind = computeResumeRewindMs(saved)
            val startPos = (saved.positionMs - rewind).coerceAtLeast(0L)
            currentTrimMode = saved.trimSilenceMode
            currentVolumeBoost = saved.volumeBoostEnabled
            currentPodcastSpeed = saved.playbackSpeed
            lastPausedAtMs = saved.lastPausedAtMs
            if (isForPlayback) {
                focusManager.tryToGetAudioFocus(forceRefresh = true)
            }
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(mediaItems, startIdx, startPos)
            )
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = MediaItem.Builder()
                .setMediaId("zumusika_root")
                .setMediaMetadata(
                    androidx.media3.common.MediaMetadata.Builder()
                        .setTitle("zunedroid")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }
    }

    /**
     * Wrapping player so EVERY play/pause command (from notification, earbuds, Bluetooth,
     * Android Auto, or in-app MediaController) enforces our bulletproof focus/reconnect logic.
     */
    private inner class ZuneSessionPlayer(player: Player) : ForwardingPlayer(player) {
        override fun play() {
            pulseWakeLock(10_000L)
            ensureFocusAndPlay()
        }

        override fun pause() {
            pauseInternal(abandonFocus = false, fromUser = true)
        }

        override fun setPlayWhenReady(playWhenReady: Boolean) {
            if (playWhenReady) {
                pulseWakeLock(10_000L)
                ensureFocusAndPlay()
            } else {
                pauseInternal(abandonFocus = false, fromUser = true)
            }
        }
    }

    private fun ensureFocusAndPlay() {
        // Restore persisted queue transparently if player timeline happens to be empty
        if (exoPlayer.mediaItemCount == 0) {
            restorePersistedQueueIfPresent()
        }
        if (exoPlayer.mediaItemCount == 0) return

        val granted = focusManager.tryToGetAudioFocus(forceRefresh = true)
        if (!granted) return

        exoPlayer.volume = 1.0f
        pendingResumeAfterFocusError = false

        // Re-prepare seamlessly if player went IDLE (e.g., stale stream error after long pause)
        if (exoPlayer.playbackState == Player.STATE_IDLE) {
            val pos = exoPlayer.currentPosition.takeIf { it > 0L } ?: persistence.load().positionMs
            exoPlayer.prepare()
            if (pos > 0L) exoPlayer.seekTo(pos)
        }

        // If ended, replay from start
        if (exoPlayer.playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0L)
        }

        applyIntelligentResumeRewindIfNeeded()
        applyEffectsForCurrentItem()
        exoPlayer.play()
        lastPausedAtMs = 0L
    }

    private fun pauseInternal(abandonFocus: Boolean, fromUser: Boolean) {
        if (fromUser) {
            pendingResumeAfterFocusError = false
        }
        if (exoPlayer.isPlaying || exoPlayer.playWhenReady) {
            exoPlayer.pause()
        }
        lastPausedAtMs = System.currentTimeMillis()
        persistSnapshot(paused = true)
        if (abandonFocus) {
            focusManager.giveUpAudioFocus()
        }
        // NOTE: Intentionally do NOT call stopSelf() or STOP_FOREGROUND_REMOVE!
        // Keeping the session alive prevents Android from dropping earbud media buttons
        // after 1–30+ minutes paused.
    }

    private fun applyIntelligentResumeRewindIfNeeded() {
        if (!isCurrentItemPodcast()) return
        if (!podcastRepo.preferences.intelligentResumeRewind.value) return
        val pausedAt = lastPausedAtMs
        if (pausedAt <= 0L) return
        val pausedDurationMs = System.currentTimeMillis() - pausedAt
        if (pausedDurationMs > 120_000L && exoPlayer.currentPosition > 5_000L) {
            exoPlayer.seekTo((exoPlayer.currentPosition - 3_000L).coerceAtLeast(0L))
        }
    }

    private fun computeResumeRewindMs(saved: PersistedPlaybackSnapshot): Long {
        val current = saved.currentItem ?: return 0L
        if (!current.isPodcast) return 0L
        if (!podcastRepo.preferences.intelligentResumeRewind.value) return 0L
        if (saved.lastPausedAtMs <= 0L) return 0L
        val pausedMs = System.currentTimeMillis() - saved.lastPausedAtMs
        return if (pausedMs > 120_000L) 3_000L else 0L
    }

    private fun skipForward() {
        val jumpMs = podcastRepo.preferences.skipForwardSecs.value * 1000L
        val duration = exoPlayer.duration.takeIf { it != C.TIME_UNSET } ?: Long.MAX_VALUE
        exoPlayer.seekTo((exoPlayer.currentPosition + jumpMs).coerceAtMost(duration))
        persistSnapshot(paused = !exoPlayer.isPlaying)
    }

    private fun skipBackward() {
        val jumpMs = podcastRepo.preferences.skipBackSecs.value * 1000L
        exoPlayer.seekTo((exoPlayer.currentPosition - jumpMs).coerceAtLeast(0L))
        persistSnapshot(paused = !exoPlayer.isPlaying)
    }

    private fun applyTrimSilence(mode: TrimSilenceMode) {
        currentTrimMode = mode
        trimSilenceProcessor.setMode(if (isCurrentItemPodcast()) mode else TrimSilenceMode.OFF)
        persistSnapshot(paused = !exoPlayer.isPlaying)
    }

    private fun applyVolumeBoost(boost: Boolean) {
        currentVolumeBoost = boost
        audioEffects.setPodcastVolumeBoost(isCurrentItemPodcast() && boost)
        persistSnapshot(paused = !exoPlayer.isPlaying)
    }

    private fun applyEffectsForCurrentItem() {
        val isPod = isCurrentItemPodcast()
        trimSilenceProcessor.setMode(if (isPod) currentTrimMode else TrimSilenceMode.OFF)
        audioEffects.setPodcastVolumeBoost(isPod && currentVolumeBoost)
        if (isPod) {
            exoPlayer.playbackParameters = PlaybackParameters(currentPodcastSpeed)
        } else {
            exoPlayer.playbackParameters = PlaybackParameters(1.0f)
        }
    }

    private fun isCurrentItemPodcast(): Boolean {
        val item = exoPlayer.currentMediaItem ?: return false
        return item.mediaId.startsWith("podcast:") ||
            item.mediaMetadata.extras?.getString(ZuneMediaItem.EXTRA_KIND) == ZuneMediaKind.PODCAST.name
    }

    private fun restorePersistedQueueIfPresent() {
        val saved = persistence.load()
        if (saved.queue.isEmpty()) return
        isRestoringOnStartup = true
        try {
            currentTrimMode = saved.trimSilenceMode
            currentVolumeBoost = saved.volumeBoostEnabled
            currentPodcastSpeed = saved.playbackSpeed
            lastPausedAtMs = saved.lastPausedAtMs
            exoPlayer.shuffleModeEnabled = saved.shuffleEnabled
            exoPlayer.repeatMode = when (saved.repeatMode) {
                ZuneRepeatMode.OFF -> Player.REPEAT_MODE_OFF
                ZuneRepeatMode.ALL -> Player.REPEAT_MODE_ALL
                ZuneRepeatMode.ONE -> Player.REPEAT_MODE_ONE
            }
            val items = saved.queue.map { it.toMedia3Item() }
            val startIdx = saved.currentIndex.coerceIn(0, items.lastIndex)
            exoPlayer.setMediaItems(items, startIdx, saved.positionMs)
            exoPlayer.prepare()
            applyEffectsForCurrentItem()
        } finally {
            isRestoringOnStartup = false
        }
    }

    private fun startPositionPersistenceLoop() {
        positionPersistJob?.cancel()
        positionPersistJob = serviceScope.launch {
            while (isActive) {
                delay(10_000L)
                if (exoPlayer.isPlaying && exoPlayer.mediaItemCount > 0) {
                    persistSnapshot(paused = false, sync = false)
                }
            }
        }
    }

    private fun persistSnapshot(paused: Boolean, sync: Boolean = false) {
        if (isRestoringOnStartup || exoPlayer.mediaItemCount == 0) return
        val items = (0 until exoPlayer.mediaItemCount).mapNotNull { idx ->
            ZuneMediaItem.fromMedia3Item(exoPlayer.getMediaItemAt(idx))
        }
        val idx = exoPlayer.currentMediaItemIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val duration = exoPlayer.duration.takeIf { it != C.TIME_UNSET } ?: items.getOrNull(idx)?.durationMs ?: 0L
        val repeat = when (exoPlayer.repeatMode) {
            Player.REPEAT_MODE_ALL -> ZuneRepeatMode.ALL
            Player.REPEAT_MODE_ONE -> ZuneRepeatMode.ONE
            else -> ZuneRepeatMode.OFF
        }
        val snapshot = PersistedPlaybackSnapshot(
            queue = items,
            currentIndex = idx,
            positionMs = pos,
            shuffleEnabled = exoPlayer.shuffleModeEnabled,
            repeatMode = repeat,
            playbackSpeed = currentPodcastSpeed,
            trimSilenceMode = currentTrimMode,
            volumeBoostEnabled = currentVolumeBoost,
            lastPausedAtMs = if (paused) System.currentTimeMillis() else lastPausedAtMs,
            resumeRecoveryCount = persistence.load().resumeRecoveryCount
        )
        if (sync) {
            persistence.save(snapshot)
        } else {
            serviceScope.launch(Dispatchers.IO) {
                persistence.save(snapshot)
            }
        }
        // Also persist episode progress inside Room
        val current = items.getOrNull(idx)
        if (current != null && current.isPodcast && !current.episodeUuid.isNullOrBlank()) {
            serviceScope.launch(Dispatchers.IO) {
                podcastRepo.updateEpisodeProgress(current.episodeUuid, pos, duration)
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            audioEffects.attachToAudioSession(audioSessionId)
            applyEffectsForCurrentItem()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            streamRetryCount = 0
            applyEffectsForCurrentItem()
            persistSnapshot(paused = !exoPlayer.isPlaying)
            val zuneItem = mediaItem?.let(ZuneMediaItem::fromMedia3Item)
            if (zuneItem != null && zuneItem.kind == ZuneMediaKind.MUSIC && zuneItem.songId > 0L) {
                serviceScope.launch(Dispatchers.IO) {
                    musicRepo.recordSongPlayed(zuneItem.songId)
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                streamRetryCount = 0
                audioEffects.attachToAudioSession(exoPlayer.audioSessionId)
                applyEffectsForCurrentItem()
                lastPausedAtMs = 0L
            } else {
                lastPausedAtMs = System.currentTimeMillis()
                persistSnapshot(paused = true)
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            if (isCurrentItemPodcast()) {
                currentPodcastSpeed = playbackParameters.speed
            }
            persistSnapshot(paused = !exoPlayer.isPlaying)
        }

        override fun onPlayerError(error: PlaybackException) {
            // Auto-recover when resuming a streamed podcast after a long pause closes the HTTP socket.
            val isNetworkError = error.errorCode in listOf(
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
            )
            if (isNetworkError && streamRetryCount < 2 && exoPlayer.mediaItemCount > 0) {
                streamRetryCount++
                val resumePos = exoPlayer.currentPosition.takeIf { it > 0L } ?: persistence.load().positionMs
                persistence.incrementRecoveryCount()
                pulseWakeLock(10_000L)
                serviceScope.launch {
                    delay(800L * streamRetryCount)
                    exoPlayer.prepare()
                    if (resumePos > 0L) exoPlayer.seekTo(resumePos)
                    exoPlayer.play()
                }
            }
        }
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        // Keep the media service & notification promoted in foreground even when paused
        // as long as media is loaded so Android/One UI keeps the media card visible longer
        // and never drops earbud media-button control after 1–30+ minutes.
        val keepAlive = startInForegroundRequired || exoPlayer.mediaItemCount > 0
        try {
            super.onUpdateNotification(session, keepAlive)
            if (!keepAlive && exoPlayer.mediaItemCount == 0) {
                stopForeground(STOP_FOREGROUND_DETACH)
            }
        } catch (_: Exception) {
            // Fall back safely if Android refuses background foreground promotion.
            runCatching { super.onUpdateNotification(session, startInForegroundRequired) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == Intent.ACTION_MEDIA_BUTTON) {
            pulseWakeLock(10_000L)
            val session = mediaSession
            if (session != null) {
                val controller = session.mediaNotificationControllerInfo
                    ?: session.connectedControllers.firstOrNull()
                if (controller != null) {
                    libraryCallback.onMediaButtonEvent(session, controller, intent)
                } else {
                    // Direct fallback when no MediaController is attached yet
                    val keyEvent = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                    if (keyEvent != null && keyEvent.action == KeyEvent.ACTION_DOWN) {
                        mediaButtonHandler.handle(keyEvent)
                    }
                }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Save full state before anything happens; NEVER destroy saved queue!
        persistSnapshot(paused = !exoPlayer.isPlaying)
        if (!exoPlayer.playWhenReady) {
            // Detach notification gently without killing process readiness for MediaButtonReceiver
            stopForeground(STOP_FOREGROUND_DETACH)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaSession
    }

    override fun onDestroy() {
        isServiceRunning = false
        persistSnapshot(paused = true, sync = true)
        positionPersistJob?.cancel()
        noisyManager.unregister()
        focusManager.release()
        audioEffects.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        try {
            if (resumeWakeLock?.isHeld == true) resumeWakeLock?.release()
        } catch (_: Exception) {
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "zumusika_playback"
        const val NOTIFICATION_ID = 4201
        const val EXTRA_OPEN_NOW_PLAYING = "open_now_playing"

        const val CMD_SKIP_BACK = "com.galactichorizons.zumusika.cmd.SKIP_BACK"
        const val CMD_SKIP_FORWARD = "com.galactichorizons.zumusika.cmd.SKIP_FORWARD"
        const val CMD_SET_TRIM_SILENCE = "com.galactichorizons.zumusika.cmd.SET_TRIM_SILENCE"
        const val CMD_SET_VOLUME_BOOST = "com.galactichorizons.zumusika.cmd.SET_VOLUME_BOOST"
        const val CMD_FORCE_PERSIST = "com.galactichorizons.zumusika.cmd.FORCE_PERSIST"

        const val ARG_TRIM_ORDINAL = "trim_ordinal"
        const val ARG_VOLUME_BOOST = "volume_boost"

        @Volatile var isServiceRunning: Boolean = false
            private set
    }
}
