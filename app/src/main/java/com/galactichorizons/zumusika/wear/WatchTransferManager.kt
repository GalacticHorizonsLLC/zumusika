package com.galactichorizons.zumusika.wear

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.galactichorizons.zumusika.music.model.Song
import com.galactichorizons.zumusika.playback.ZunePlaybackState
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets

/**
 * Transfers audio files (music / audiobooks+narration / podcasts) and live playback queue
 * state from the phone app to a paired Wear OS watch (e.g. Galaxy Watch4 Classic) via
 * Google's Wearable Data Layer API.
 *
 * Frame format on ChannelClient path "/zumusika/media/<id>":
 *   [4-byte big-endian metaJsonLength][UTF-8 metaJson][raw audio bytes...]
 */
class WatchTransferManager(context: Context) {
    private val appContext = context.applicationContext
    private val nodeClient by lazy { Wearable.getNodeClient(appContext) }
    private val channelClient by lazy { Wearable.getChannelClient(appContext) }
    private val dataClient by lazy { Wearable.getDataClient(appContext) }

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    fun clearStatus() {
        _status.value = null
    }

    suspend fun sendSongsToWatch(
        songs: List<Song>,
        audiobookIds: Set<Long>
    ): Boolean = withContext(Dispatchers.IO) {
        if (songs.isEmpty()) return@withContext false
        _isSending.value = true
        try {
            val nodes = runCatching { nodeClient.connectedNodes.await() }.getOrDefault(emptyList())
            if (nodes.isEmpty()) {
                _status.value = "no Wear OS watch connected. make sure zumusika is installed on your watch."
                return@withContext false
            }
            val targetNode = nodes.firstOrNull { it.isNearby } ?: nodes.first()
            var sent = 0
            songs.forEachIndexed { idx, song ->
                _status.value = "sending ${idx + 1}/${songs.size} to ${targetNode.displayName}..."
                val ext = song.data.substringAfterLast('.', "mp3").lowercase().ifBlank { "mp3" }
                val meta = JSONObject().apply {
                    put("id", "song_${song.id}")
                    put("title", song.title)
                    put("artist", song.displayArtist)
                    put("album", song.displayAlbum)
                    put("durationMs", song.durationMs)
                    put("ext", ext)
                    put("category", if (song.id in audiobookIds) "audiobook" else "music")
                }
                val ok = streamUriToNode(targetNode.id, song.contentUri, meta)
                if (ok) sent++
            }
            _status.value = if (sent > 0) {
                "sent $sent of ${songs.size} item(s) to ${targetNode.displayName}."
            } else {
                "failed to send audio to ${targetNode.displayName}."
            }
            sent > 0
        } catch (e: Exception) {
            _status.value = "watch transfer error: ${e.message ?: "unknown"}"
            false
        } finally {
            _isSending.value = false
        }
    }

    suspend fun sendUrisToWatch(uris: List<Uri>): Boolean = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext false
        _isSending.value = true
        try {
            val nodes = runCatching { nodeClient.connectedNodes.await() }.getOrDefault(emptyList())
            if (nodes.isEmpty()) {
                _status.value = "no Wear OS watch connected."
                return@withContext false
            }
            val targetNode = nodes.firstOrNull { it.isNearby } ?: nodes.first()
            var sent = 0
            uris.forEachIndexed { idx, uri ->
                val name = queryDisplayName(uri) ?: "shared_audio_${idx + 1}.mp3"
                val title = name.substringBeforeLast('.').ifBlank { name }
                val ext = name.substringAfterLast('.', "mp3").lowercase().ifBlank { "mp3" }
                _status.value = "sending ${idx + 1}/${uris.size} to ${targetNode.displayName}..."
                val meta = JSONObject().apply {
                    put("id", "shared_${System.currentTimeMillis()}_$idx")
                    put("title", title)
                    put("artist", "sent from phone")
                    put("album", "")
                    put("durationMs", 0L)
                    put("ext", ext)
                    put("category", "music")
                }
                if (streamUriToNode(targetNode.id, uri, meta)) sent++
            }
            _status.value = if (sent > 0) "sent $sent item(s) to ${targetNode.displayName}." else "transfer failed."
            sent > 0
        } catch (e: Exception) {
            _status.value = "watch transfer error: ${e.message ?: "unknown"}"
            false
        } finally {
            _isSending.value = false
        }
    }

    private suspend fun streamUriToNode(nodeId: String, uri: Uri, meta: JSONObject): Boolean {
        val metaBytes = meta.toString().toByteArray(StandardCharsets.UTF_8)
        val path = "/zumusika/media/${meta.optString("id")}"
        val channel = runCatching { channelClient.openChannel(nodeId, path).await() }.getOrNull() ?: return false
        return try {
            val outStream = channelClient.getOutputStream(channel).await()
            val input = appContext.contentResolver.openInputStream(uri) ?: return false
            input.use { src ->
                DataOutputStream(outStream.buffered(64 * 1024)).use { dst ->
                    dst.writeInt(metaBytes.size)
                    dst.write(metaBytes)
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val read = src.read(buf)
                        if (read <= 0) break
                        dst.write(buf, 0, read)
                    }
                    dst.flush()
                }
            }
            true
        } catch (_: Exception) {
            false
        } finally {
            runCatching { channelClient.close(channel).await() }
        }
    }

    suspend fun syncQueueToWatch(playback: ZunePlaybackState) = withContext(Dispatchers.IO) {
        runCatching {
            val itemsJson = JSONArray().apply {
                playback.queue.take(50).forEach { q ->
                    put(JSONObject().apply {
                        put("id", q.id)
                        put("title", q.title)
                        put("artist", q.artist)
                        put("isPodcast", q.isPodcast)
                        put("durationMs", q.durationMs)
                    })
                }
            }
            val payload = JSONObject().apply {
                put("currentIndex", playback.currentIndex)
                put("isPlaying", playback.isPlaying)
                put("positionMs", playback.positionMs)
                put("updatedAtMs", System.currentTimeMillis())
                put("items", itemsJson)
            }
            val req = PutDataMapRequest.create(PATH_QUEUE).apply {
                dataMap.putString("json", payload.toString())
                dataMap.putLong("ts", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            dataClient.putDataItem(req).await()
        }
    }

    suspend fun syncThemeToWatch(
        isDark: Boolean,
        accentArgb: Int,
        backgroundArgb: Int,
        foregroundArgb: Int
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("isDark", isDark)
                put("accentArgb", accentArgb)
                put("backgroundArgb", backgroundArgb)
                put("foregroundArgb", foregroundArgb)
                put("updatedAtMs", System.currentTimeMillis())
            }
            val req = PutDataMapRequest.create(PATH_THEME).apply {
                dataMap.putString("json", payload.toString())
                dataMap.putLong("ts", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            dataClient.putDataItem(req).await()
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    companion object {
        const val PATH_QUEUE = "/zumusika/queue"
        const val PATH_THEME = "/zumusika/theme"
        const val PATH_CMD = "/zumusika/cmd"
    }
}
