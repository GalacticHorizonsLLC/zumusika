package com.galactichorizons.zumusika.wear

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class WatchMediaItem(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val category: String, // "music", "audiobook", or "podcast"
    val filePath: String
)

data class PhoneQueueItem(
    val id: String,
    val title: String,
    val artist: String,
    val isPodcast: Boolean,
    val durationMs: Long
)

data class PhoneQueueSnapshot(
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val items: List<PhoneQueueItem> = emptyList()
)

data class WearThemeState(
    val matchPhoneTheme: Boolean = true,
    val customIsDark: Boolean = true,
    val customAccentArgb: Int = 0xFFFF006E.toInt(),
    val phoneIsDark: Boolean = true,
    val phoneAccentArgb: Int = 0xFFFF006E.toInt(),
    val phoneBackgroundArgb: Int = 0xFF000000.toInt(),
    val phoneForegroundArgb: Int = 0xFFFFFFFF.toInt()
) {
    val effectiveIsDark: Boolean get() = if (matchPhoneTheme) phoneIsDark else customIsDark
    val effectiveAccentArgb: Int get() = if (matchPhoneTheme) phoneAccentArgb else customAccentArgb
    val effectiveBackgroundArgb: Int
        get() = if (matchPhoneTheme) phoneBackgroundArgb else if (customIsDark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    val effectiveForegroundArgb: Int
        get() = if (matchPhoneTheme) phoneForegroundArgb else if (customIsDark) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
}

/**
 * Local storage for audio files transferred from the phone app to the Galaxy Watch4 Classic
 * plus the latest synced playback queue snapshot from the phone.
 */
class WearMediaStore(context: Context) {
    private val appContext = context.applicationContext
    val mediaDir: File = File(appContext.filesDir, "watch_media").apply { mkdirs() }
    private val indexFile: File = File(appContext.filesDir, "watch_library.json")
    private val phoneQueueFile: File = File(appContext.filesDir, "phone_queue.json")
    private val themePrefs = appContext.getSharedPreferences("wear_theme", Context.MODE_PRIVATE)

    private val _items = MutableStateFlow(loadItems())
    val items: StateFlow<List<WatchMediaItem>> = _items.asStateFlow()

    private val _phoneQueue = MutableStateFlow(loadPhoneQueue())
    val phoneQueue: StateFlow<PhoneQueueSnapshot> = _phoneQueue.asStateFlow()

    private val _theme = MutableStateFlow(loadTheme())
    val theme: StateFlow<WearThemeState> = _theme.asStateFlow()

    private val _transferStatus = MutableStateFlow<String?>(null)
    val transferStatus: StateFlow<String?> = _transferStatus.asStateFlow()

    fun setMatchPhoneTheme(enabled: Boolean) {
        themePrefs.edit().putBoolean("match_phone", enabled).apply()
        _theme.value = _theme.value.copy(matchPhoneTheme = enabled)
    }

    fun setCustomPolarity(isDark: Boolean) {
        themePrefs.edit()
            .putBoolean("match_phone", false)
            .putBoolean("custom_dark", isDark)
            .apply()
        _theme.value = _theme.value.copy(matchPhoneTheme = false, customIsDark = isDark)
    }

    fun setCustomAccent(argb: Int) {
        themePrefs.edit()
            .putBoolean("match_phone", false)
            .putInt("custom_accent", argb)
            .apply()
        _theme.value = _theme.value.copy(matchPhoneTheme = false, customAccentArgb = argb)
    }

    fun updatePhoneTheme(jsonText: String) {
        runCatching {
            val o = JSONObject(jsonText)
            val isDark = o.optBoolean("isDark", true)
            val accent = o.optInt("accentArgb", 0xFFFF006E.toInt())
            val bg = o.optInt("backgroundArgb", if (isDark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
            val fg = o.optInt("foregroundArgb", if (isDark) 0xFFFFFFFF.toInt() else 0xFF000000.toInt())
            themePrefs.edit()
                .putBoolean("phone_dark", isDark)
                .putInt("phone_accent", accent)
                .putInt("phone_bg", bg)
                .putInt("phone_fg", fg)
                .apply()
            _theme.value = _theme.value.copy(
                phoneIsDark = isDark,
                phoneAccentArgb = accent,
                phoneBackgroundArgb = bg,
                phoneForegroundArgb = fg
            )
        }
    }

    private fun loadTheme(): WearThemeState = WearThemeState(
        matchPhoneTheme = themePrefs.getBoolean("match_phone", true),
        customIsDark = themePrefs.getBoolean("custom_dark", true),
        customAccentArgb = themePrefs.getInt("custom_accent", 0xFFFF006E.toInt()),
        phoneIsDark = themePrefs.getBoolean("phone_dark", true),
        phoneAccentArgb = themePrefs.getInt("phone_accent", 0xFFFF006E.toInt()),
        phoneBackgroundArgb = themePrefs.getInt("phone_bg", 0xFF000000.toInt()),
        phoneForegroundArgb = themePrefs.getInt("phone_fg", 0xFFFFFFFF.toInt())
    )

    fun setTransferStatus(msg: String?) {
        _transferStatus.value = msg
    }

    @Synchronized
    fun upsertItem(item: WatchMediaItem) {
        val current = _items.value.toMutableList()
        current.removeAll { it.id == item.id }
        current.add(0, item)
        _items.value = current
        saveItems(current)
    }

    @Synchronized
    fun deleteItem(id: String) {
        val target = _items.value.firstOrNull { it.id == id }
        if (target != null) {
            runCatching { File(target.filePath).delete() }
        }
        val updated = _items.value.filterNot { it.id == id }
        _items.value = updated
        saveItems(updated)
    }

    @Synchronized
    fun updatePhoneQueue(jsonText: String) {
        runCatching { phoneQueueFile.writeText(jsonText) }
        _phoneQueue.value = parsePhoneQueue(jsonText)
    }

    private fun loadItems(): List<WatchMediaItem> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val path = o.optString("filePath")
                    if (path.isBlank() || !File(path).exists()) continue
                    add(
                        WatchMediaItem(
                            id = o.optString("id"),
                            title = o.optString("title", "untitled"),
                            artist = o.optString("artist", ""),
                            album = o.optString("album", ""),
                            durationMs = o.optLong("durationMs", 0L),
                            category = o.optString("category", "music"),
                            filePath = path
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveItems(list: List<WatchMediaItem>) {
        runCatching {
            val arr = JSONArray().apply {
                list.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("artist", item.artist)
                        put("album", item.album)
                        put("durationMs", item.durationMs)
                        put("category", item.category)
                        put("filePath", item.filePath)
                    })
                }
            }
            indexFile.writeText(arr.toString())
        }
    }

    private fun loadPhoneQueue(): PhoneQueueSnapshot {
        if (!phoneQueueFile.exists()) return PhoneQueueSnapshot()
        return runCatching { parsePhoneQueue(phoneQueueFile.readText()) }.getOrDefault(PhoneQueueSnapshot())
    }

    private fun parsePhoneQueue(jsonText: String): PhoneQueueSnapshot {
        val o = JSONObject(jsonText)
        val arr = o.optJSONArray("items") ?: JSONArray()
        val items = buildList {
            for (i in 0 until arr.length()) {
                val it = arr.optJSONObject(i) ?: continue
                add(
                    PhoneQueueItem(
                        id = it.optString("id"),
                        title = it.optString("title", "untitled"),
                        artist = it.optString("artist", ""),
                        isPodcast = it.optBoolean("isPodcast", false),
                        durationMs = it.optLong("durationMs", 0L)
                    )
                )
            }
        }
        return PhoneQueueSnapshot(
            currentIndex = o.optInt("currentIndex", -1),
            isPlaying = o.optBoolean("isPlaying", false),
            positionMs = o.optLong("positionMs", 0L),
            items = items
        )
    }
}
