package com.galactichorizons.zumusika.playback

import android.content.Context
import androidx.core.util.AtomicFile
import com.galactichorizons.zumusika.podcasts.model.TrimSilenceMode
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class PersistedPlaybackSnapshot(
    val queue: List<ZuneMediaItem> = emptyList(),
    val currentIndex: Int = -1,
    val positionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: ZuneRepeatMode = ZuneRepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val trimSilenceMode: TrimSilenceMode = TrimSilenceMode.OFF,
    val volumeBoostEnabled: Boolean = false,
    val lastPausedAtMs: Long = 0L,
    val resumeRecoveryCount: Int = 0
) {
    val currentItem: ZuneMediaItem? get() = queue.getOrNull(currentIndex)
}

/**
 * Atomic disk persistence for the active playback session.
 *
 * Guarantees that even if Android kills the process after being paused for
 * 1, 5, 10, 30+ minutes, `MediaButtonReceiver -> ZunePlaybackService.onPlaybackResumption()`
 * restores the exact queue, track/episode, millisecond position, speed, trim silence,
 * and repeat/shuffle state immediately on earbud tap.
 */
class ZunePlaybackPersistence(context: Context) {
    private val atomicFile = AtomicFile(File(context.applicationContext.filesDir, "playback_state.json"))
    @Volatile private var cached: PersistedPlaybackSnapshot? = null

    @Synchronized
    fun save(snapshot: PersistedPlaybackSnapshot) {
        cached = snapshot
        val json = JSONObject().apply {
            put("currentIndex", snapshot.currentIndex)
            put("positionMs", snapshot.positionMs.coerceAtLeast(0L))
            put("shuffleEnabled", snapshot.shuffleEnabled)
            put("repeatMode", snapshot.repeatMode.name)
            put("playbackSpeed", snapshot.playbackSpeed.toDouble())
            put("trimSilenceMode", snapshot.trimSilenceMode.name)
            put("volumeBoostEnabled", snapshot.volumeBoostEnabled)
            put("lastPausedAtMs", snapshot.lastPausedAtMs)
            put("resumeRecoveryCount", snapshot.resumeRecoveryCount)
            val arr = JSONArray()
            snapshot.queue.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("kind", item.kind.name)
                        put("title", item.title)
                        put("artist", item.artist)
                        put("album", item.album)
                        put("uri", item.uri)
                        put("artworkUri", item.artworkUri)
                        put("durationMs", item.durationMs)
                        put("songId", item.songId)
                        put("episodeUuid", item.episodeUuid ?: "")
                        put("podcastUuid", item.podcastUuid ?: "")
                        put("startPositionMs", item.startPositionMs)
                    }
                )
            }
            put("queue", arr)
        }
        val bytes = json.toString().toByteArray(Charsets.UTF_8)
        var stream: java.io.FileOutputStream? = null
        try {
            stream = atomicFile.startWrite()
            stream.write(bytes)
            atomicFile.finishWrite(stream)
        } catch (_: Exception) {
            stream?.let { atomicFile.failWrite(it) }
        }
    }

    @Synchronized
    fun load(): PersistedPlaybackSnapshot {
        cached?.let { return it }
        val snapshot = try {
            if (!atomicFile.baseFile.exists()) return PersistedPlaybackSnapshot()
            val text = String(atomicFile.readFully(), Charsets.UTF_8)
            val root = JSONObject(text)
            val arr = root.optJSONArray("queue") ?: JSONArray()
            val items = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val uri = o.optString("uri")
                    if (uri.isBlank()) continue
                    add(
                        ZuneMediaItem(
                            id = o.optString("id"),
                            kind = runCatching { ZuneMediaKind.valueOf(o.optString("kind")) }
                                .getOrDefault(ZuneMediaKind.MUSIC),
                            title = o.optString("title"),
                            artist = o.optString("artist"),
                            album = o.optString("album"),
                            uri = uri,
                            artworkUri = o.optString("artworkUri"),
                            durationMs = o.optLong("durationMs", 0L),
                            songId = o.optLong("songId", -1L),
                            episodeUuid = o.optString("episodeUuid").takeIf { it.isNotBlank() },
                            podcastUuid = o.optString("podcastUuid").takeIf { it.isNotBlank() },
                            startPositionMs = o.optLong("startPositionMs", 0L)
                        )
                    )
                }
            }
            val rawIndex = root.optInt("currentIndex", -1)
            val validIndex = if (items.isNotEmpty()) rawIndex.coerceIn(0, items.lastIndex) else -1
            PersistedPlaybackSnapshot(
                queue = items,
                currentIndex = validIndex,
                positionMs = root.optLong("positionMs", 0L).coerceAtLeast(0L),
                shuffleEnabled = root.optBoolean("shuffleEnabled", false),
                repeatMode = runCatching { ZuneRepeatMode.valueOf(root.optString("repeatMode")) }
                    .getOrDefault(ZuneRepeatMode.OFF),
                playbackSpeed = root.optDouble("playbackSpeed", 1.0).toFloat().coerceIn(0.5f, 3.0f),
                trimSilenceMode = runCatching { TrimSilenceMode.valueOf(root.optString("trimSilenceMode")) }
                    .getOrDefault(TrimSilenceMode.OFF),
                volumeBoostEnabled = root.optBoolean("volumeBoostEnabled", false),
                lastPausedAtMs = root.optLong("lastPausedAtMs", 0L),
                resumeRecoveryCount = root.optInt("resumeRecoveryCount", 0)
            )
        } catch (_: Exception) {
            PersistedPlaybackSnapshot()
        }
        cached = snapshot
        return snapshot
    }

    @Synchronized
    fun updatePosition(positionMs: Long, paused: Boolean = false) {
        val current = load()
        if (current.queue.isEmpty()) return
        save(
            current.copy(
                positionMs = positionMs.coerceAtLeast(0L),
                lastPausedAtMs = if (paused) System.currentTimeMillis() else current.lastPausedAtMs
            )
        )
    }

    @Synchronized
    fun incrementRecoveryCount() {
        val current = load()
        save(current.copy(resumeRecoveryCount = current.resumeRecoveryCount + 1))
    }
}
