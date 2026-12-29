package com.toonystank.slpostdirectory.ui.screens

import android.content.Intent
import android.net.Uri
import android.text.Html
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.GuideArticle
import com.toonystank.slpostdirectory.data.HolidaysEngine
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.components.BrutalistCard
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.components.RemoteImage
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors

private val NEWS_CATEGORIES = listOf("ALL", "ALERT", "TARIFF", "NEWS", "GUIDE")

@Composable
fun NewsScreen(
    articles: List<GuideArticle>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenArticle: (GuideArticle) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    var activeCategory by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    val holiday = remember(strings.code) { HolidaysEngine.getUpcomingHoliday(strings.code) }
    val filtered = remember(articles, activeCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        articles.filter { a ->
            val catOk = activeCategory == "ALL" || a.category.equals(activeCategory, ignoreCase = true)
            val qOk = q.isBlank() ||
                a.title.lowercase().contains(q) ||
                a.excerpt.lowercase().contains(q) ||
                a.tags.any { it.lowercase().contains(q) }
            catOk && qOk
        }
    }

    val featuredHero = remember(filtered, activeCategory, searchQuery) {
        if (activeCategory == "ALL" && searchQuery.isBlank()) {
            filtered.firstOrNull { it.featured }
        } else null
    }
    val remainingArticles = remember(filtered, featuredHero) {
        if (featuredHero != null) filtered.filterNot { it.slug == featuredHero.slug } else filtered
    }

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val isWide = screenWidth >= 680.dp
    val horizontalPad = ((screenWidth - 920.dp) / 2).coerceAtLeast(16.dp)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Live Postal Operations & Holiday Ticker Strip
        item(key = "holiday_strip") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (holiday.isTodayHoliday) colors.primary else colors.secondary),
                    )
                    Text(
                        text = if (holiday.isTodayHoliday) {
                            "Postal Holiday: ${holiday.todayName}"
                        } else {
                            val next = holiday.nextHolidayName?.let { " · Next: $it (${holiday.nextHolidayDate})" } ?: ""
                            "Normal Operations$next"
                        },
                        color = colors.foreground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.background)
                        .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                        .clickable(enabled = !isRefreshing, onClick = onRefresh)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh news",
                        tint = colors.primary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        // 2. Search Bar
        item(key = "news_search") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.card)
                    .border(1.5.dp, colors.frame, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Search, null, tint = colors.mutedForeground, modifier = Modifier.size(18.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text("Search postal dispatches, tariffs & guides...", color = colors.mutedForeground, fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.foreground, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        Icons.Outlined.Close,
                        "Clear",
                        tint = colors.mutedForeground,
                        modifier = Modifier.size(16.dp).clickable { searchQuery = "" },
                    )
                }
            }
        }

        // 3. Category Filter Chips
        item(key = "cat_strip") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NEWS_CATEGORIES) { cat ->
                    val active = activeCategory == cat
                    Text(
                        text = cat,
                        color = if (active) colors.background else colors.foreground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) colors.foreground else colors.card)
                            .border(2.dp, if (active) colors.frame else colors.border, RoundedCornerShape(8.dp))
                            .clickable { activeCategory = cat }
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // 4. Featured Hero Dispatch Card
        if (featuredHero != null) {
            item(key = "featured_hero_${featuredHero.slug}") {
                BrutalistCard(
                    cornerRadius = 14.dp,
                    shadowOffset = 4.dp,
                    modifier = Modifier.clickable { onOpenArticle(featuredHero) },
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        PostalStripeBar(type = "airmail", height = 6.dp)
                        if (!featuredHero.coverImage.isNullOrBlank()) {
                            RemoteImage(
                                url = featuredHero.coverImage,
                                contentDescription = featuredHero.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(175.dp),
                            )
                        }
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            ArticleMetaHeader(featuredHero)
                            Text(
                                text = featuredHero.title,
                                color = colors.foreground,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 23.sp,
                            )
                            Text(
                                text = featuredHero.excerpt,
                                color = colors.mutedForeground,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // 5. Empty State or Article Cards
        if (filtered.isEmpty()) {
            item(key = "news_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("No dispatches match your filter", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = colors.foreground)
                    Text("Try clearing the search query or switching back to ALL.", color = colors.mutedForeground, fontSize = 12.5.sp)
                    OutlinedButton(onClick = { activeCategory = "ALL"; searchQuery = "" }) {
                        Text("Reset Filters", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (isWide) {
            val rows = remainingArticles.chunked(2)
            items(rows, key = { pair -> pair.joinToString("_") { it.slug } }) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    pair.forEach { article ->
                        NewsArticleCard(
                            article = article,
                            onClick = { onOpenArticle(article) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            items(remainingArticles, key = { it.slug }) { article ->
                NewsArticleCard(
                    article = article,
                    onClick = { onOpenArticle(article) },
                )
            }
        }
    }
}

@Composable
private fun ArticleMetaHeader(article: GuideArticle) {
    val colors = LocalLankaPostColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val (bg, fg) = when (article.category) {
            "ALERT" -> colors.primary to colors.primaryForeground
            "TARIFF" -> colors.secondary to colors.secondaryForeground
            else -> colors.muted to colors.foreground
        }
        Text(
            text = article.category,
            color = fg,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(bg)
                .padding(horizontal = 7.dp, vertical = 2.dp),
        )
        if (article.featured) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Icon(Icons.Outlined.Star, null, tint = colors.primary, modifier = Modifier.size(12.dp))
                Text("PINNED", color = colors.primary, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        if (article.availableLocales.size > 1) {
            Text(
                text = article.availableLocales.joinToString("/") {
                    when (it) {
                        "si" -> "සිං"
                        "ta" -> "த"
                        else -> "EN"
                    }
                },
                color = colors.mutedForeground,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.muted)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = "${article.readingTime} min",
            color = colors.mutedForeground,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
        )
    }
}

@Composable
private fun NewsArticleCard(
    article: GuideArticle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    BrutalistCard(
        cornerRadius = 10.dp,
        shadowOffset = 3.dp,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!article.coverImage.isNullOrBlank()) {
                RemoteImage(
                    url = article.coverImage,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(145.dp),
                )
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ArticleMetaHeader(article)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = article.date,
                        color = colors.mutedForeground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                    )
                    if (article.sourceDomain.isNotBlank() && article.sourceDomain != "lankapost") {
                        Text(
                            text = "· ${article.sourceDomain}",
                            color = colors.primary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Text(
                    text = article.title,
                    color = colors.foreground,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 21.sp,
                )
                Text(
                    text = article.excerpt,
                    color = colors.mutedForeground,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (article.tags.isNotEmpty()) {
                HorizontalDivider(color = colors.border)
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    article.tags.take(4).forEach { tag ->
                        Text(
                            text = tag.uppercase(),
                            color = colors.foreground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            modifier = Modifier
                                .background(colors.background)
                                .border(1.dp, colors.border)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

// ===== RICH ARTICLE BLOCK PARSER (SUPPORTS HTML & MARKDOWN TABLES, HEADINGS, LISTS, QUOTES) =====

private sealed class RichArticleBlock {
    data class Heading(val level: Int, val text: String) : RichArticleBlock()
    data class Paragraph(val text: String) : RichArticleBlock()
    data class Quote(val text: String) : RichArticleBlock()
    data class BulletList(val items: List<String>) : RichArticleBlock()
    data class Table(val headers: List<String>, val rows: List<List<String>>) : RichArticleBlock()
}

private fun decodeHtmlEntities(raw: String): String {
    return runCatching {
        Html.fromHtml(raw, Html.FROM_HTML_MODE_COMPACT).toString().trim()
    }.getOrElse {
        raw.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
    }
}

private fun parseArticleBlocks(article: GuideArticle): List<RichArticleBlock> {
    if (article.contentHtml.isNotBlank()) {
        return parseHtmlToBlocks(article.contentHtml)
    }
    return parseMarkdownToBlocks(article.bodyMarkdown)
}

private fun parseHtmlToBlocks(html: String): List<RichArticleBlock> {
    val out = mutableListOf<RichArticleBlock>()
    val blockRegex = Regex(
        """<(h[1-4]|p|blockquote|ul|ol|table)\b[^>]*>([\s\S]*?)</\1>""",
        RegexOption.IGNORE_CASE,
    )
    val matches = blockRegex.findAll(html).toList()
    if (matches.isEmpty()) {
        val plain = decodeHtmlEntities(html)
        if (plain.isNotBlank()) out.add(RichArticleBlock.Paragraph(plain))
        return out
    }

    for (m in matches) {
        val tag = m.groupValues[1].lowercase()
        val inner = m.groupValues[2]
        when {
            tag.startsWith("h") -> {
                val lvl = tag.drop(1).toIntOrNull() ?: 2
                val txt = decodeHtmlEntities(inner)
                if (txt.isNotBlank()) out.add(RichArticleBlock.Heading(lvl, txt))
            }
            tag == "blockquote" -> {
                val txt = decodeHtmlEntities(inner)
                if (txt.isNotBlank()) out.add(RichArticleBlock.Quote(txt))
            }
            tag == "ul" || tag == "ol" -> {
                val liMatches = Regex("""<li\b[^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE).findAll(inner)
                val items = liMatches.map { decodeHtmlEntities(it.groupValues[1]) }.filter { it.isNotBlank() }.toList()
                if (items.isNotEmpty()) out.add(RichArticleBlock.BulletList(items))
            }
            tag == "table" -> {
                val trMatches = Regex("""<tr\b[^>]*>([\s\S]*?)</tr>""", RegexOption.IGNORE_CASE).findAll(inner).toList()
                val parsedRows = trMatches.mapNotNull { tr ->
                    val cells = Regex("""<t[hd]\b[^>]*>([\s\S]*?)</t[hd]>""", RegexOption.IGNORE_CASE)
                        .findAll(tr.groupValues[1])
                        .map { decodeHtmlEntities(it.groupValues[1]) }
                        .toList()
                    cells.takeIf { it.isNotEmpty() }
                }
                if (parsedRows.isNotEmpty()) {
                    out.add(RichArticleBlock.Table(parsedRows.first(), parsedRows.drop(1)))
                }
            }
            else -> {
                val txt = decodeHtmlEntities(inner)
                if (txt.isNotBlank()) out.add(RichArticleBlock.Paragraph(txt))
            }
        }
    }
    return out
}

private fun parseMarkdownToBlocks(markdown: String): List<RichArticleBlock> {
    val out = mutableListOf<RichArticleBlock>()
    val rawBlocks = markdown.split(Regex("\\r?\\n\\r?\\n")).map { it.trim() }.filter { it.isNotBlank() }

    fun cleanInline(s: String): String = s
        .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
        .replace(Regex("__(.*?)__"), "$1")
        .replace(Regex("\\[(.*?)]\\((.*?)\\)"), "$1")
        .replace(Regex("`([^`]*)`"), "$1")
        .trim()

    for (block in rawBlocks) {
        val lines = block.lines().map { it.trim() }.filter { it.isNotBlank() }
        // Markdown Pipe Table detection
        if (lines.size >= 2 && lines[0].contains("|") && lines[1].matches(Regex("^[|:\\-\\s]+$"))) {
            val parseRow: (String) -> List<String> = { line ->
                line.trim('|').split('|').map { cleanInline(it) }
            }
            val headers = parseRow(lines[0])
            val rows = lines.drop(2).filter { it.contains("|") }.map(parseRow)
            out.add(RichArticleBlock.Table(headers, rows))
            continue
        }
        // Bullet or numbered list
        if (lines.all { it.startsWith("- ") || it.startsWith("* ") || it.matches(Regex("^\\d+\\.\\s+.*")) }) {
            val items = lines.map { line ->
                cleanInline(line.replace(Regex("^([-*]|\\d+\\.)\\s+"), ""))
            }
            out.add(RichArticleBlock.BulletList(items))
            continue
        }

        val cleaned = cleanInline(block)
        when {
            cleaned.startsWith("### ") -> out.add(RichArticleBlock.Heading(3, cleaned.removePrefix("### ").trim()))
            cleaned.startsWith("## ") -> out.add(RichArticleBlock.Heading(2, cleaned.removePrefix("## ").trim()))
            cleaned.startsWith("# ") -> out.add(RichArticleBlock.Heading(1, cleaned.removePrefix("# ").trim()))
            cleaned.startsWith("> ") -> out.add(RichArticleBlock.Quote(cleaned.removePrefix("> ").trim()))
            else -> out.add(RichArticleBlock.Paragraph(cleaned))
        }
    }
    return out
}

@Composable
fun GuideDetailScreen(
    article: GuideArticle,
    apiBaseUrl: String,
) {
    val colors = LocalLankaPostColors.current
    val context = LocalContext.current
    val blocks = remember(article.slug, article.contentHtml, article.bodyMarkdown) {
        parseArticleBlocks(article)
    }

    val webUrl = article.externalUrl.ifBlank { "${apiBaseUrl.trimEnd('/')}/blog/${article.slug}" }
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val horizontalPad = ((screenWidth - 760.dp) / 2).coerceAtLeast(16.dp)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            BrutalistCard(cornerRadius = 14.dp, shadowOffset = 3.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PostalStripeBar(type = "airmail", height = 6.dp)
                    if (!article.coverImage.isNullOrBlank()) {
                        RemoteImage(
                            url = article.coverImage,
                            contentDescription = article.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(190.dp),
                        )
                        if (!article.coverCaption.isNullOrBlank()) {
                            Text(
                                text = article.coverCaption,
                                color = colors.mutedForeground,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = buildString {
                                append("${article.category} · ${article.date} · ${article.readingTime} min read")
                                if (article.author.isNotBlank()) append(" · ${article.author}")
                            },
                            color = colors.primary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = article.title,
                            color = colors.foreground,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 26.sp,
                        )
                        if (article.excerpt.isNotBlank()) {
                            Text(
                                text = article.excerpt,
                                color = colors.mutedForeground,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                            )
                        }
                    }
                }
            }
        }

        // Official Source Circular Banner when present
        if (!article.sourceUrl.isNullOrBlank()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.secondary.copy(alpha = 0.22f))
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .clickable {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(article.sourceUrl))) }
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Public, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Column {
                            Text("Official Source Circular", fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, color = colors.foreground)
                            Text(article.sourceDomain, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = colors.mutedForeground)
                        }
                    }
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                }
            }
        }

        items(blocks) { block ->
            when (block) {
                is RichArticleBlock.Heading -> Text(
                    text = block.text,
                    color = colors.foreground,
                    fontSize = when (block.level) {
                        1 -> 20.sp
                        2 -> 18.sp
                        else -> 16.sp
                    },
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(top = 6.dp),
                )
                is RichArticleBlock.Quote -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.card)
                        .border(BorderStroke(1.5.dp, colors.secondary), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                ) {
                    Text(block.text, color = colors.foreground, fontSize = 13.5.sp, lineHeight = 20.sp)
                }
                is RichArticleBlock.BulletList -> Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 4.dp),
                ) {
                    block.items.forEach { itemText ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Text("•", color = colors.primary, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            Text(itemText, color = colors.foreground.copy(alpha = 0.92f), fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
                is RichArticleBlock.Table -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        // Header row
                        Row(
                            modifier = Modifier
                                .background(colors.muted)
                                .padding(vertical = 8.dp, horizontal = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            block.headers.forEach { h ->
                                Text(
                                    text = h,
                                    color = colors.foreground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.widthIn(min = 96.dp, max = 190.dp),
                                )
                            }
                        }
                        block.rows.forEachIndexed { idx, row ->
                            HorizontalDivider(color = colors.border.copy(alpha = 0.7f))
                            Row(
                                modifier = Modifier
                                    .background(if (idx % 2 == 1) colors.background.copy(alpha = 0.6f) else colors.card)
                                    .padding(vertical = 8.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { cell ->
                                    Text(
                                        text = cell,
                                        color = colors.foreground,
                                        fontSize = 12.5.sp,
                                        modifier = Modifier.widthIn(min = 96.dp, max = 190.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                is RichArticleBlock.Paragraph -> Text(
                    text = block.text,
                    color = colors.foreground.copy(alpha = 0.92f),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
            }
        }

        // Action Bar: Share + Read on Web
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "${article.title}\n$webUrl")
                        }
                        runCatching { context.startActivity(Intent.createChooser(share, "Share Dispatch")) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.45f).height(44.dp),
                ) {
                    Icon(Icons.Outlined.Share, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Share", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl))) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.card, contentColor = colors.foreground),
                    border = BorderStroke(1.5.dp, colors.frame),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.55f).height(44.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Read on Web", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
