package com.galactichorizons.zumusika.wear

import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.io.DataInputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

/**
 * Receives incoming saved audio files (ChannelClient) and live phone queue updates (DataClient)
 * on the Galaxy Watch4 Classic.
 */
class WearDataListenerService : WearableListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onChannelOpened(channel: ChannelClient.Channel) {
        if (!channel.path.startsWith("/zumusika/media/")) return
        val app = applicationContext as? WearZumusikaApp ?: return
        val store = app.mediaStore
        val client = Wearable.getChannelClient(this)

        scope.launch {
            store.setTransferStatus("receiving audio...")
            try {
                val inputStream = client.getInputStream(channel).await()
                DataInputStream(inputStream.buffered(64 * 1024)).use { src ->
                    val metaLen = src.readInt()
                    if (metaLen <= 0 || metaLen > 128 * 1024) {
                        store.setTransferStatus("invalid transfer header")
                        return@use
                    }
                    val metaBytes = ByteArray(metaLen)
                    src.readFully(metaBytes)
                    val meta = JSONObject(String(metaBytes, StandardCharsets.UTF_8))
                    val id = meta.optString("id", "track_${System.currentTimeMillis()}")
                        .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                    val ext = meta.optString("ext", "mp3").replace(Regex("[^a-zA-Z0-9]"), "").ifBlank { "mp3" }
                    val outFile = File(store.mediaDir, "$id.$ext")
                    FileOutputStream(outFile).use { dst ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            val read = src.read(buf)
                            if (read <= 0) break
                            dst.write(buf, 0, read)
                        }
                        dst.flush()
                    }
                    val item = WatchMediaItem(
                        id = id,
                        title = meta.optString("title", "untitled"),
                        artist = meta.optString("artist", ""),
                        album = meta.optString("album", ""),
                        durationMs = meta.optLong("durationMs", 0L),
                        category = meta.optString("category", "music"),
                        filePath = outFile.absolutePath
                    )
                    store.upsertItem(item)
                    store.setTransferStatus("saved: ${item.title.lowercase()}")
                }
            } catch (_: Exception) {
                store.setTransferStatus("transfer failed")
            } finally {
                runCatching { client.close(channel).await() }
            }
        }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        val app = applicationContext as? WearZumusikaApp ?: return
        dataEvents.forEach { event ->
            if (event.type == DataEvent.TYPE_CHANGED) {
                val map = DataMapItem.fromDataItem(event.dataItem).dataMap
                val json = map.getString("json") ?: return@forEach
                when (event.dataItem.uri.path) {
                    "/zumusika/queue" -> app.mediaStore.updatePhoneQueue(json)
                    "/zumusika/theme" -> app.mediaStore.updatePhoneTheme(json)
                }
            }
        }
    }
}
