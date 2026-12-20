package com.galactichorizons.zumusika.external

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
data class ExternalMediaApp(
    val packageName: String,
    val label: String,
    val category: String,
    val isActiveSession: Boolean = false,
    val isPlaying: Boolean = false,
    val activeTrackTitle: String? = null
)

@Immutable
data class ExternalMediaState(
    val hasNotificationAccess: Boolean = false,
    val selectedPackage: String? = null,
    val activePackage: String? = null,
    val activeAppLabel: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artwork: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val canSkipNext: Boolean = false,
    val canSkipPrev: Boolean = false,
    val canSeek: Boolean = false,
    val installedApps: List<ExternalMediaApp> = emptyList(),
    val activeSessionsCount: Int = 0
) {
    val hasActiveSession: Boolean get() = activePackage != null && (title.isNotBlank() || isPlaying)
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Controls playback from external media apps (Spotify, YouTube, YouTube Music, Apple Music,
 * Tidal, Amazon Music, etc.) via Android's native [MediaSessionManager] — no third-party API
 * keys, no 5-user caps, and full Play Store compatibility with explicit Notification Access consent.
 */
class ExternalMediaController(context: Context) {
    private val appContext = context.applicationContext
    private val mediaSessionManager =
        appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val listenerComponent = ComponentName(appContext, ZuneMediaListenerService::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(ExternalMediaState())
    val state: StateFlow<ExternalMediaState> = _state.asStateFlow()

    private var activeControllers: List<MediaController> = emptyList()
    private var selectedController: MediaController? = null
    private var preferredPackage: String? = null
    private var listenerRegistered = false
    private var tickerJob: Job? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        updateControllers(controllers.orEmpty())
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishState()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishState()
        }

        override fun onSessionDestroyed() {
            refresh()
        }
    }

    fun hasNotificationAccess(): Boolean {
        val enabled = Settings.Secure.getString(
            appContext.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return enabled.split(':').any { raw ->
            val cn = ComponentName.unflattenFromString(raw)
            cn != null && cn.packageName == appContext.packageName
        }
    }

    fun openNotificationAccessSettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun start() {
        refresh()
    }

    fun stop() {
        unregisterCallbacks()
        if (listenerRegistered) {
            runCatching { mediaSessionManager.removeOnActiveSessionsChangedListener(sessionsListener) }
            listenerRegistered = false
        }
        tickerJob?.cancel()
        tickerJob = null
    }

    fun refresh() {
        val hasAccess = hasNotificationAccess()
        if (hasAccess) {
            if (!listenerRegistered) {
                runCatching {
                    mediaSessionManager.addOnActiveSessionsChangedListener(
                        sessionsListener,
                        listenerComponent,
                        mainHandler
                    )
                    listenerRegistered = true
                }
            }
            val sessions = runCatching {
                mediaSessionManager.getActiveSessions(listenerComponent)
            }.getOrDefault(emptyList())
            updateControllers(sessions)
        } else {
            unregisterCallbacks()
            activeControllers = emptyList()
            selectedController = null
            tickerJob?.cancel()
            _state.value = ExternalMediaState(
                hasNotificationAccess = false,
                installedApps = queryInstalledApps(emptyList())
            )
        }
    }

    fun selectPackage(packageName: String) {
        preferredPackage = packageName
        val match = activeControllers.firstOrNull { it.packageName == packageName }
        if (match != null) {
            attachSelected(match)
        }
        publishState()
    }

    fun togglePlayPause() {
        val ctrl = selectedController ?: return
        val pb = ctrl.playbackState
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING || pb?.state == PlaybackState.STATE_BUFFERING
        runCatching {
            if (isPlaying) ctrl.transportControls.pause() else ctrl.transportControls.play()
        }
    }

    fun skipNext() {
        runCatching { selectedController?.transportControls?.skipToNext() }
    }

    fun skipPrevious() {
        runCatching { selectedController?.transportControls?.skipToPrevious() }
    }

    fun seekTo(positionMs: Long) {
        runCatching { selectedController?.transportControls?.seekTo(positionMs.coerceAtLeast(0L)) }
    }

    fun openApp(packageName: String) {
        val launch = appContext.packageManager.getLaunchIntentForPackage(packageName) ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { appContext.startActivity(launch) }
    }

    private fun updateControllers(raw: List<MediaController>) {
        val external = raw.filter { it.packageName != appContext.packageName }
        activeControllers = external
        val chosen = when {
            preferredPackage != null && external.any { it.packageName == preferredPackage } ->
                external.first { it.packageName == preferredPackage }
            external.any { it.playbackState?.state == PlaybackState.STATE_PLAYING } ->
                external.first { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            else -> external.firstOrNull()
        }
        attachSelected(chosen)
        publishState()
    }

    private fun attachSelected(controller: MediaController?) {
        if (selectedController?.sessionToken == controller?.sessionToken) return
        unregisterCallbacks()
        selectedController = controller
        if (controller != null) {
            runCatching { controller.registerCallback(controllerCallback, mainHandler) }
        }
    }

    private fun unregisterCallbacks() {
        runCatching { selectedController?.unregisterCallback(controllerCallback) }
    }

    private fun publishState() {
        val hasAccess = hasNotificationAccess()
        val ctrl = selectedController
        val pb = ctrl?.playbackState
        val meta = ctrl?.metadata
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING || pb?.state == PlaybackState.STATE_BUFFERING
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val pos = computeLivePosition(pb, duration)
        val actions = pb?.actions ?: 0L
        val artwork = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        val activePkg = ctrl?.packageName
        val appLabel = activePkg?.let { resolveAppLabel(it) } ?: ""

        _state.value = ExternalMediaState(
            hasNotificationAccess = hasAccess,
            selectedPackage = preferredPackage ?: activePkg,
            activePackage = activePkg,
            activeAppLabel = appLabel,
            title = title,
            artist = artist,
            album = album,
            artwork = artwork,
            isPlaying = isPlaying,
            positionMs = pos,
            durationMs = duration,
            canSkipNext = (actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L || activePkg != null,
            canSkipPrev = (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L || activePkg != null,
            canSeek = (actions and PlaybackState.ACTION_SEEK_TO) != 0L && duration > 0L,
            installedApps = queryInstalledApps(activeControllers),
            activeSessionsCount = activeControllers.size
        )

        if (isPlaying && tickerJob?.isActive != true) {
            tickerJob = scope.launch {
                while (true) {
                    delay(500L)
                    val cur = selectedController ?: break
                    val state = cur.playbackState ?: break
                    if (state.state != PlaybackState.STATE_PLAYING) break
                    val dur = _state.value.durationMs
                    _state.value = _state.value.copy(positionMs = computeLivePosition(state, dur))
                }
            }
        } else if (!isPlaying) {
            tickerJob?.cancel()
            tickerJob = null
        }
    }

    private fun computeLivePosition(pb: PlaybackState?, durationMs: Long): Long {
        if (pb == null) return 0L
        val base = pb.position.coerceAtLeast(0L)
        val live = if (pb.state == PlaybackState.STATE_PLAYING) {
            val elapsed = (android.os.SystemClock.elapsedRealtime() - pb.lastPositionUpdateTime).coerceAtLeast(0L)
            base + (elapsed * pb.playbackSpeed).toLong()
        } else {
            base
        }
        return if (durationMs > 0L) live.coerceIn(0L, durationMs) else live
    }

    private fun queryInstalledApps(sessions: List<MediaController>): List<ExternalMediaApp> {
        val pm = appContext.packageManager
        val sessionMap = sessions.associateBy { it.packageName }
        val result = ArrayList<ExternalMediaApp>()
        val seen = HashSet<String>()

        // 1. Check all well-known music/media streaming apps explicitly declared in <queries>
        KNOWN_MEDIA_APPS.forEach { (pkg, fallbackLabel, category) ->
            val installed = isPackageInstalled(pm, pkg)
            if (installed) {
                seen += pkg
                val session = sessionMap[pkg]
                val playing = session?.playbackState?.state == PlaybackState.STATE_PLAYING
                val track = session?.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                result += ExternalMediaApp(
                    packageName = pkg,
                    label = resolveAppLabel(pkg, fallbackLabel),
                    category = category,
                    isActiveSession = session != null,
                    isPlaying = playing,
                    activeTrackTitle = track
                )
            }
        }

        // 2. Also include any other app that currently has an active MediaSession
        sessions.forEach { ctrl ->
            if (ctrl.packageName !in seen && ctrl.packageName != appContext.packageName) {
                seen += ctrl.packageName
                val playing = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
                val track = ctrl.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                result += ExternalMediaApp(
                    packageName = ctrl.packageName,
                    label = resolveAppLabel(ctrl.packageName),
                    category = "active session",
                    isActiveSession = true,
                    isPlaying = playing,
                    activeTrackTitle = track
                )
            }
        }

        return result.sortedWith(
            compareByDescending<ExternalMediaApp> { it.isPlaying }
                .thenByDescending { it.isActiveSession }
                .thenBy { it.label.lowercase() }
        )
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, 0)
        }
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }

    private fun resolveAppLabel(pkg: String, fallback: String? = null): String {
        LABEL_OVERRIDES[pkg]?.let { return it }
        return try {
            val pm = appContext.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
            }
            pm.getApplicationLabel(appInfo).toString().ifBlank { fallback ?: pkg }
        } catch (_: Exception) {
            fallback ?: KNOWN_MEDIA_APPS.firstOrNull { it.first == pkg }?.second ?: pkg
        }
    }

    companion object {
        private val LABEL_OVERRIDES = mapOf(
            "app.revanced.android.youtube" to "YouTube Revanced"
        )

        val KNOWN_MEDIA_APPS = listOf(
            Triple("com.spotify.music", "Spotify", "streaming"),
            Triple("com.spotify.lite", "Spotify Lite", "streaming"),
            Triple("com.google.android.apps.youtube.music", "YouTube Music", "streaming"),
            Triple("com.google.android.youtube", "YouTube", "video & audio"),
            Triple("app.revanced.android.youtube", "YouTube Revanced", "video & audio"),
            Triple("com.apple.android.music", "Apple Music", "streaming"),
            Triple("com.aspiro.tidal", "TIDAL", "streaming"),
            Triple("com.amazon.mp3", "Amazon Music", "streaming"),
            Triple("deezer.android.app", "Deezer", "streaming"),
            Triple("com.soundcloud.android", "SoundCloud", "streaming"),
            Triple("com.pandora.android", "Pandora", "radio & streaming"),
            Triple("com.qobuz.music", "Qobuz", "hi-res streaming"),
            Triple("com.bandcamp.android", "Bandcamp", "music"),
            Triple("tv.plex.labs.plexamp", "Plexamp", "personal server"),
            Triple("com.audible.application", "Audible", "audiobooks"),
            Triple("com.overdrive.mobile.android.libby", "Libby", "audiobooks"),
            Triple("au.com.shiftyjelly.pocketcasts", "Pocket Casts", "podcasts"),
            Triple("de.danoeh.antennapod", "AntennaPod", "podcasts"),
            Triple("com.clearchannel.iheartradio.controller", "iHeartRadio", "radio"),
            Triple("com.sirius", "SiriusXM", "radio"),
            Triple("tunein.player", "TuneIn", "radio"),
            Triple("org.videolan.vlc", "VLC", "media player")
        )
    }
}
