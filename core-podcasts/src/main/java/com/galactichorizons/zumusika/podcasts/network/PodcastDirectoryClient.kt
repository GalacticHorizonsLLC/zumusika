/*
 * Podcast directory & feed client supporting Pocket Casts public search/autocomplete
 * with seamless fallback to the public iTunes Podcast Search API & direct RSS feeds.
 */
package com.galactichorizons.zumusika.podcasts.network

import com.galactichorizons.zumusika.podcasts.model.PodcastSearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class PodcastDirectoryClient(
    private val httpClient: OkHttpClient = defaultClient()
) {
    suspend fun searchPodcasts(query: String): List<PodcastSearchResult> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")

        // Use iTunes Podcast Search API (zero auth, returns reliable direct RSS feedUrl!)
        val url = "https://itunes.apple.com/search?media=podcast&entity=podcast&limit=25&term=$encoded"
        val body = executeGet(url) ?: return@withContext emptyList()
        try {
            val json = JSONObject(body)
            val results = json.optJSONArray("results") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val obj = results.optJSONObject(i) ?: continue
                    val feedUrl = obj.optString("feedUrl")
                    if (feedUrl.isBlank()) continue
                    add(
                        PodcastSearchResult(
                            uuid = RssFeedParser.stableUuid("pod:$feedUrl"),
                            title = obj.optString("collectionName").ifBlank { obj.optString("trackName") },
                            author = obj.optString("artistName"),
                            feedUrl = feedUrl,
                            artworkUrl = obj.optString("artworkUrl600").ifBlank { obj.optString("artworkUrl100") },
                            category = obj.optString("primaryGenreName"),
                            episodeCount = obj.optInt("trackCount", 0)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchTopCharts(genreId: Int? = null): List<PodcastSearchResult> = withContext(Dispatchers.IO) {
        val genreSegment = if (genreId != null) "/genre=$genreId" else ""
        val url = "https://itunes.apple.com/us/rss/toppodcasts/limit=24$genreSegment/json"
        val body = executeGet(url) ?: return@withContext CURATED_FALLBACK
        try {
            val root = JSONObject(body)
            val entries = root.optJSONObject("feed")?.optJSONArray("entry") ?: return@withContext CURATED_FALLBACK
            val list = buildList {
                for (i in 0 until entries.length()) {
                    val entry = entries.optJSONObject(i) ?: continue
                    val itunesId = entry.optJSONObject("id")?.optJSONObject("attributes")?.optString("im:id") ?: ""
                    val title = entry.optJSONObject("im:name")?.optString("label") ?: ""
                    val author = entry.optJSONObject("im:artist")?.optString("label") ?: ""
                    val summary = entry.optJSONObject("summary")?.optString("label") ?: ""
                    val images = entry.optJSONArray("im:image")
                    val artwork = if (images != null && images.length() > 0) {
                        images.optJSONObject(images.length() - 1)?.optString("label") ?: ""
                    } else ""
                    val category = entry.optJSONObject("category")?.optJSONObject("attributes")?.optString("label") ?: ""
                    if (title.isNotBlank() && itunesId.isNotBlank()) {
                        add(
                            PodcastSearchResult(
                                uuid = "itunes:$itunesId",
                                title = title,
                                author = author,
                                feedUrl = "itunes://$itunesId",
                                artworkUrl = artwork,
                                category = category,
                                description = summary
                            )
                        )
                    }
                }
            }
            list.ifEmpty { CURATED_FALLBACK }
        } catch (_: Exception) {
            CURATED_FALLBACK
        }
    }

    /**
     * Resolves an `itunes://<id>` chart item to its real RSS feed URL via iTunes lookup API.
     */
    suspend fun resolveFeedUrl(feedOrLookupUrl: String): String? = withContext(Dispatchers.IO) {
        if (!feedOrLookupUrl.startsWith("itunes://")) return@withContext feedOrLookupUrl
        val id = feedOrLookupUrl.removePrefix("itunes://").trim()
        val body = executeGet("https://itunes.apple.com/lookup?id=$id&entity=podcast") ?: return@withContext null
        try {
            val results = JSONObject(body).optJSONArray("results") ?: return@withContext null
            val feedUrl = results.optJSONObject(0)?.optString("feedUrl")
            feedUrl?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchFeed(feedUrl: String): ParsedPodcastFeed? = withContext(Dispatchers.IO) {
        val resolved = resolveFeedUrl(feedUrl) ?: return@withContext null
        val xml = executeGet(resolved) ?: return@withContext null
        runCatching { RssFeedParser.parse(xml, resolved) }.getOrNull()
    }

    private fun executeGet(url: String): String? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Zumusika/1.0 (Android; PocketCasts-Engine)")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        // Reliable curated starter shows if offline during chart load
        val CURATED_FALLBACK = listOf(
            PodcastSearchResult(
                uuid = "curated:99pi",
                title = "99% Invisible",
                author = "Roman Mars",
                feedUrl = "https://feeds.simplecast.com/BqbsxVfO",
                artworkUrl = "",
                category = "Design"
            ),
            PodcastSearchResult(
                uuid = "curated:vergecast",
                title = "The Vergecast",
                author = "The Verge",
                feedUrl = "https://feeds.megaphone.fm/vergecast",
                artworkUrl = "",
                category = "Technology"
            ),
            PodcastSearchResult(
                uuid = "curated:radiolab",
                title = "Radiolab",
                author = "WNYC Studios",
                feedUrl = "https://feeds.simplecast.com/EmVW7VGp",
                artworkUrl = "",
                category = "Science"
            ),
            PodcastSearchResult(
                uuid = "curated:syntax",
                title = "Syntax",
                author = "Wes Bos & Scott Tolinski",
                feedUrl = "https://feed.syntax.fm/rss",
                artworkUrl = "",
                category = "Technology"
            )
        )
    }
}
