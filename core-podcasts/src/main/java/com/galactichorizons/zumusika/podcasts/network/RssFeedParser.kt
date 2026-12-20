package com.galactichorizons.zumusika.podcasts.network

import android.util.Xml
import com.galactichorizons.zumusika.podcasts.model.Podcast
import com.galactichorizons.zumusika.podcasts.model.PodcastEpisode
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class ParsedPodcastFeed(
    val podcast: Podcast,
    val episodes: List<PodcastEpisode>
)

object RssFeedParser {

    fun parse(xmlText: String, feedUrl: String): ParsedPodcastFeed {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xmlText))

        var channelTitle = ""
        var channelAuthor = ""
        var channelDesc = ""
        var channelImage = ""
        var channelCategory = ""
        var inItem = false
        var inImage = false

        var itemTitle = ""
        var itemDesc = ""
        var itemGuid = ""
        var itemAudioUrl = ""
        var itemFileSize = 0L
        var itemPubDate = ""
        var itemDuration = ""
        var itemImage = ""

        val episodes = mutableListOf<PodcastEpisode>()
        val podcastUuid = stableUuid("pod:$feedUrl")

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            val tag = parser.name?.lowercase(Locale.ROOT) ?: ""
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (tag) {
                        "item", "entry" -> {
                            inItem = true
                            itemTitle = ""
                            itemDesc = ""
                            itemGuid = ""
                            itemAudioUrl = ""
                            itemFileSize = 0L
                            itemPubDate = ""
                            itemDuration = ""
                            itemImage = ""
                        }
                        "image" -> {
                            if (!inItem) inImage = true
                        }
                        "itunes:image" -> {
                            val href = parser.getAttributeValue(null, "href") ?: ""
                            if (href.isNotBlank()) {
                                if (inItem) itemImage = href else channelImage = href
                            }
                        }
                        "itunes:category" -> {
                            if (!inItem && channelCategory.isBlank()) {
                                channelCategory = parser.getAttributeValue(null, "text") ?: ""
                            }
                        }
                        "enclosure" -> {
                            if (inItem) {
                                val url = parser.getAttributeValue(null, "url") ?: ""
                                val type = parser.getAttributeValue(null, "type") ?: ""
                                if (url.isNotBlank() && (type.isBlank() || type.contains("audio") || type.contains("mpeg") || type.contains("mp4") || type.contains("ogg") || type.contains("aac"))) {
                                    itemAudioUrl = url
                                    itemFileSize = parser.getAttributeValue(null, "length")?.toLongOrNull() ?: 0L
                                }
                            }
                        }
                        "link" -> {
                            if (inItem && itemAudioUrl.isBlank()) {
                                val rel = parser.getAttributeValue(null, "rel") ?: ""
                                val type = parser.getAttributeValue(null, "type") ?: ""
                                val href = parser.getAttributeValue(null, "href") ?: ""
                                if (rel == "enclosure" && href.isNotBlank() && (type.isBlank() || type.contains("audio"))) {
                                    itemAudioUrl = href
                                }
                            }
                        }
                        "title" -> {
                            val text = readText(parser)
                            if (inItem) itemTitle = text else if (!inImage) channelTitle = text
                        }
                        "itunes:author", "author" -> {
                            val text = readText(parser)
                            if (!inItem && channelAuthor.isBlank()) channelAuthor = text
                        }
                        "description", "itunes:summary", "content:encoded", "summary" -> {
                            val text = readText(parser)
                            if (inItem) {
                                if (tag == "content:encoded" || itemDesc.isBlank()) itemDesc = text
                            } else if (channelDesc.isBlank()) {
                                channelDesc = text
                            }
                        }
                        "guid", "id" -> {
                            if (inItem && itemGuid.isBlank()) itemGuid = readText(parser)
                        }
                        "pubdate", "published", "updated" -> {
                            if (inItem && itemPubDate.isBlank()) itemPubDate = readText(parser)
                        }
                        "itunes:duration" -> {
                            if (inItem) itemDuration = readText(parser)
                        }
                        "url" -> {
                            if (!inItem && inImage && channelImage.isBlank()) {
                                channelImage = readText(parser)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (tag) {
                        "image" -> inImage = false
                        "item", "entry" -> {
                            if (inItem && itemAudioUrl.isNotBlank()) {
                                val epIdSeed = itemGuid.ifBlank { itemAudioUrl }
                                episodes += PodcastEpisode(
                                    uuid = stableUuid("ep:$podcastUuid:$epIdSeed"),
                                    podcastUuid = podcastUuid,
                                    podcastTitle = channelTitle.ifBlank { "podcast" },
                                    title = stripHtml(itemTitle).ifBlank { "untitled episode" },
                                    description = stripHtml(itemDesc),
                                    audioUrl = itemAudioUrl.trim(),
                                    artworkUrl = itemImage.ifBlank { channelImage },
                                    publishedAtMs = parseDateMs(itemPubDate),
                                    durationMs = parseDurationMs(itemDuration),
                                    fileSizeBytes = itemFileSize
                                )
                            }
                            inItem = false
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        val podcast = Podcast(
            uuid = podcastUuid,
            title = stripHtml(channelTitle).ifBlank { feedUrl },
            author = stripHtml(channelAuthor).ifBlank { "unknown author" },
            description = stripHtml(channelDesc),
            feedUrl = feedUrl,
            artworkUrl = channelImage,
            category = channelCategory,
            lastRefreshedMs = System.currentTimeMillis()
        )
        return ParsedPodcastFeed(podcast = podcast, episodes = episodes)
    }

    private fun readText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        if (parser.next() == XmlPullParser.TEXT) {
            sb.append(parser.text ?: "")
            parser.nextTag()
        }
        return sb.toString().trim()
    }

    fun stripHtml(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</p>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    fun parseDurationMs(raw: String): Long {
        val clean = raw.trim()
        if (clean.isEmpty()) return 0L
        if (!clean.contains(":")) {
            return (clean.toLongOrNull() ?: 0L) * 1000L
        }
        val parts = clean.split(":").mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            3 -> ((parts[0] * 3600) + (parts[1] * 60) + parts[2]) * 1000L
            2 -> ((parts[0] * 60) + parts[1]) * 1000L
            else -> 0L
        }
    }

    fun parseDateMs(raw: String): Long {
        val clean = raw.trim()
        if (clean.isEmpty()) return 0L
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, d MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val d = sdf.parse(clean)
                if (d != null) return d.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }

    fun stableUuid(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(16).joinToString("") { "%02x".format(it) }
    }
}
