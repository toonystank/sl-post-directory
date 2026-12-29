package com.toonystank.slpostdirectory.data

import android.content.Context
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.TimeUnit

class NewsRepository(
    private val context: Context,
    private val getBaseUrl: () -> String,
    private val prefs: AppPreferences? = null,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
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

    /**
     * Fetches full localized rich articles (HTML body, coverImage, sourceUrl, SI/TA) from /api/news,
     * falling back cleanly to locally cached API JSON, /rss.xml, and bundled offline guides.
     */
    suspend fun fetchLiveAndMerged(locale: String = "en"): List<GuideArticle> {
        val local = loadBundledGuides()
        val apiItems = fetchApiNews(locale)
        if (apiItems.isNotEmpty()) {
            return mergeLists(apiItems, local)
        }

        // Offline cached API payload
        val cachedRaw = prefs?.getCachedNewsJson(locale)
        if (!cachedRaw.isNullOrBlank()) {
            val cached = parseApiNewsJson(cachedRaw)
            if (cached.isNotEmpty()) return mergeLists(cached, local)
        }

        // Legacy fallback to /rss.xml
        val rssItems = fetchRssItems()
        if (rssItems.isNotEmpty()) return mergeLists(rssItems, local)
        return local
    }

    private fun mergeLists(primary: List<GuideArticle>, local: List<GuideArticle>): List<GuideArticle> {
        val seen = LinkedHashSet<String>()
        val merged = mutableListOf<GuideArticle>()
        for (item in primary) {
            val localMatch = local.firstOrNull { it.slug == item.slug }
            val combined = if (localMatch != null) {
                item.copy(
                    bodyMarkdown = item.bodyMarkdown.ifBlank { localMatch.bodyMarkdown },
                    tags = item.tags.ifEmpty { localMatch.tags },
                )
            } else item
            if (seen.add(combined.slug)) merged.add(combined)
        }
        for (item in local) {
            if (seen.add(item.slug)) merged.add(item)
        }
        return merged
    }

    private suspend fun fetchApiNews(locale: String): List<GuideArticle> = withContext(Dispatchers.IO) {
        runCatching {
            val loc = if (locale == "si" || locale == "ta") locale else "en"
            val url = "${getBaseUrl().trim().trimEnd('/')}/api/news?locale=$loc"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "LankaPostAndroid/3.0")
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching emptyList()
                val raw = res.body?.string() ?: return@runCatching emptyList()
                val parsed = parseApiNewsJson(raw)
                if (parsed.isNotEmpty()) {
                    prefs?.setCachedNewsJson(loc, raw)
                }
                parsed
            }
        }.getOrDefault(emptyList())
    }

    private fun parseApiNewsJson(raw: String): List<GuideArticle> {
        return runCatching {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("articles") ?: return emptyList()
            val list = ArrayList<GuideArticle>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val tagsArr = o.optJSONArray("tags")
                val tags = buildList {
                    if (tagsArr != null) {
                        for (j in 0 until tagsArr.length()) {
                            tagsArr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }
                val locArr = o.optJSONArray("availableLocales")
                val availLocales = buildList {
                    if (locArr != null) {
                        for (j in 0 until locArr.length()) {
                            locArr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }
                val slug = o.optString("slug")
                if (slug.isBlank()) continue
                list.add(
                    GuideArticle(
                        slug = slug,
                        title = o.optString("title"),
                        excerpt = o.optString("excerpt"),
                        date = o.optString("date"),
                        readingTime = o.optInt("readingTime", 3).coerceAtLeast(1),
                        category = o.optString("category", "GUIDE"),
                        tags = tags,
                        featured = o.optBoolean("featured", false),
                        contentHtml = o.optString("contentHtml"),
                        coverImage = o.optString("coverImage").takeIf { it.isNotBlank() && it != "null" },
                        coverCaption = o.optString("coverCaption").takeIf { it.isNotBlank() && it != "null" },
                        sourceUrl = o.optString("sourceUrl").takeIf { it.isNotBlank() && it != "null" },
                        sourceDomain = o.optString("sourceDomain").takeIf { it.isNotBlank() && it != "null" } ?: "lankapost",
                        author = o.optString("author"),
                        availableLocales = availLocales,
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchRssItems(): List<GuideArticle> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "${getBaseUrl().trim().trimEnd('/')}/rss.xml"
            val req = Request.Builder().url(url).header("User-Agent", "LankaPostAndroid/3.0").get().build()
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
                                    featured = false,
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
