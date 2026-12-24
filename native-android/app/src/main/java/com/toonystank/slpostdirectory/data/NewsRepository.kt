package com.toonystank.slpostdirectory.data

import android.content.Context
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.TimeUnit

class NewsRepository(
    private val context: Context,
    private val getBaseUrl: () -> String,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var bundledGuides: List<GuideArticle>? = null

    suspend fun loadBundledGuides(): List<GuideArticle> {
        bundledGuides?.let { return it }
        return withContext(Dispatchers.IO) {
            bundledGuides?.let { return@withContext it }
            val text = context.assets.open("guides_seed.json").bufferedReader().use { it.readText() }
            val list = json.decodeFromString<List<GuideArticle>>(text)
            bundledGuides = list
            list
        }
    }

    suspend fun fetchLiveAndMerged(): List<GuideArticle> {
        val local = loadBundledGuides()
        val rssItems = fetchRssItems()
        if (rssItems.isEmpty()) return local

        val seen = LinkedHashSet<String>()
        val merged = mutableListOf<GuideArticle>()
        for (item in rssItems) {
            val localMatch = local.firstOrNull { it.slug == item.slug || it.title.equals(item.title, ignoreCase = true) }
            val combined = if (localMatch != null) {
                localMatch.copy(
                    externalUrl = item.externalUrl.ifBlank { localMatch.externalUrl },
                    category = item.category.ifBlank { localMatch.category },
                )
            } else {
                item
            }
            if (seen.add(combined.slug)) merged.add(combined)
        }
        for (item in local) {
            if (seen.add(item.slug)) merged.add(item)
        }
        return merged
    }

    private suspend fun fetchRssItems(): List<GuideArticle> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "${getBaseUrl().trim().trimEnd('/')}/rss.xml"
            val req = Request.Builder().url(url).header("User-Agent", "LankaPostAndroid/2.0").get().build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching emptyList()
                val xmlText = res.body?.string() ?: return@runCatching emptyList()
                parseRssXml(xmlText)
            }
        }.getOrDefault(emptyList())
    }

    private fun parseRssXml(xmlText: String): List<GuideArticle> {
        val result = mutableListOf<GuideArticle>()
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xmlText))

        var inItem = false
        var title = ""
        var link = ""
        var description = ""
        var pubDate = ""
        var category = "NEWS"
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.lowercase()
                    if (currentTag == "item") {
                        inItem = true
                        title = ""; link = ""; description = ""; pubDate = ""; category = "NEWS"
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inItem) {
                        val txt = parser.text ?: ""
                        when (currentTag) {
                            "title" -> title += txt
                            "link" -> link += txt
                            "description" -> description += txt
                            "pubdate" -> pubDate += txt
                            "category" -> {
                                val c = txt.trim().uppercase()
                                if (c in listOf("ALERT", "TARIFF", "NEWS", "GUIDE")) category = c
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("item", ignoreCase = true) && inItem) {
                        inItem = false
                        val cleanTitle = title.trim()
                        val cleanDesc = description.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                        val slug = link.trim().trimEnd('/').substringAfterLast('/').ifBlank {
                            cleanTitle.lowercase().replace(Regex("[^a-z0-9]+"), "-")
                        }
                        if (cleanTitle.isNotBlank()) {
                            result.add(
                                GuideArticle(
                                    slug = slug,
                                    title = cleanTitle,
                                    excerpt = cleanDesc.take(200),
                                    date = pubDate.trim().take(16).ifBlank { "2026" },
                                    readingTime = (cleanDesc.split(" ").size / 180).coerceAtLeast(2),
                                    category = category,
                                    tags = listOf(category),
                                    featured = category == "ALERT",
                                    bodyMarkdown = cleanDesc,
                                    sourceDomain = "live",
                                    externalUrl = link.trim(),
                                ),
                            )
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return result
    }
}
