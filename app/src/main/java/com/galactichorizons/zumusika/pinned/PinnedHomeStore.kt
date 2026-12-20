package com.galactichorizons.zumusika.pinned

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class PinnedHomeItem(
    val key: String, // e.g. "song:123", "album:45", "playlist:7", "podcast:uuid", "episode:uuid"
    val type: String, // "song" | "album" | "playlist" | "podcast" | "episode"
    val refId: String,
    val title: String,
    val subtitle: String = "",
    val artworkUri: String = ""
)

/**
 * Stores up to [MAX_ITEMS] user-pinned shortcuts displayed in the Home "pinned items" bar
 * below "now playing" and above "equalizer".
 */
class PinnedHomeStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("zumusika_pinned_home", Context.MODE_PRIVATE)
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<PinnedHomeItem>> = _items.asStateFlow()

    fun isPinned(key: String): Boolean = _items.value.any { it.key == key }

    /**
     * Toggles a pin entry and returns a short user-facing status message.
     */
    fun togglePin(item: PinnedHomeItem): String {
        val current = _items.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.key == item.key }
        if (existingIdx >= 0) {
            current.removeAt(existingIdx)
            save(current)
            return "unpinned from zumusika home."
        }
        if (current.size >= MAX_ITEMS) {
            return "pinned bar is full (max $MAX_ITEMS items). unpin one first."
        }
        current.add(item)
        save(current)
        return "pinned to zumusika home."
    }

    fun unpin(key: String) {
        val updated = _items.value.filterNot { it.key == key }
        save(updated)
    }

    private fun save(list: List<PinnedHomeItem>) {
        _items.value = list
        val arr = JSONArray().apply {
            list.forEach { item ->
                put(JSONObject().apply {
                    put("key", item.key)
                    put("type", item.type)
                    put("refId", item.refId)
                    put("title", item.title)
                    put("subtitle", item.subtitle)
                    put("artworkUri", item.artworkUri)
                })
            }
        }
        prefs.edit().putString("items_json", arr.toString()).apply()
    }

    private fun load(): List<PinnedHomeItem> {
        val raw = prefs.getString("items_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until minOf(arr.length(), MAX_ITEMS)) {
                    val o = arr.optJSONObject(i) ?: continue
                    val key = o.optString("key").takeIf { it.isNotBlank() } ?: continue
                    add(
                        PinnedHomeItem(
                            key = key,
                            type = o.optString("type", "song"),
                            refId = o.optString("refId"),
                            title = o.optString("title", "pinned"),
                            subtitle = o.optString("subtitle", ""),
                            artworkUri = o.optString("artworkUri", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        const val MAX_ITEMS = 6
    }
}
