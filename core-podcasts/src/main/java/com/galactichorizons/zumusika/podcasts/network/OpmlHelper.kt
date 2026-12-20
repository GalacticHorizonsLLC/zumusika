package com.galactichorizons.zumusika.podcasts.network

import android.util.Xml
import com.galactichorizons.zumusika.podcasts.model.Podcast
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

object OpmlHelper {
    private val URL_REGEX = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)

    /**
     * Extracts RSS feed URLs from:
     * - Pocket Casts / AntennaPod / Overcast / Apple Podcasts / Google Podcasts OPML exports
     * - XML files with nested `<outline xmlUrl="...">` tags
     * - Plain-text or JSON podcast export lists containing http(s) feed URLs
     */
    fun parseFeedUrls(rawContent: String): List<String> {
        val urls = linkedSetOf<String>()
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) return emptyList()

        // 1. Primary: OPML / XML pull parser
        try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(trimmed))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.equals("outline", ignoreCase = true)) {
                    var xmlUrl: String? = null
                    for (i in 0 until parser.attributeCount) {
                        val attr = parser.getAttributeName(i)
                        if (attr.equals("xmlUrl", ignoreCase = true) ||
                            attr.equals("feedUrl", ignoreCase = true) ||
                            attr.equals("url", ignoreCase = true)
                        ) {
                            val value = parser.getAttributeValue(i)?.trim()
                            if (!value.isNullOrBlank() && value.startsWith("http", ignoreCase = true)) {
                                xmlUrl = value
                                break
                            }
                        }
                    }
                    if (!xmlUrl.isNullOrBlank()) {
                        urls.add(xmlUrl)
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }

        // 2. Fallback: extract feed URLs from regex if XML had minor formatting quirks or JSON/TXT export
        if (urls.isEmpty()) {
            URL_REGEX.findAll(trimmed).forEach { match ->
                val url = match.value.trimEnd(',', ';', ')', ']')
                if (url.startsWith("http", ignoreCase = true)) {
                    urls.add(url)
                }
            }
        }
        return urls.toList()
    }

    fun exportOpml(podcasts: List<Podcast>): String {
        fun esc(s: String) = s
            .replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<opml version="2.0">""")
            appendLine("""  <head><title>Zumusika Podcast Subscriptions</title></head>""")
            appendLine("""  <body>""")
            podcasts.forEach { p ->
                appendLine("""    <outline type="rss" text="${esc(p.title)}" title="${esc(p.title)}" xmlUrl="${esc(p.feedUrl)}" />""")
            }
            appendLine("""  </body>""")
            appendLine("""</opml>""")
        }
    }
}
