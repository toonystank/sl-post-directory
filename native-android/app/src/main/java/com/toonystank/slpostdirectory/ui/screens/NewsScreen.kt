package com.toonystank.slpostdirectory.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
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

    val holiday = remember(strings.code) { HolidaysEngine.getUpcomingHoliday(strings.code) }
    val filtered = remember(articles, activeCategory) {
        if (activeCategory == "ALL") articles
        else articles.filter { it.category.equals(activeCategory, ignoreCase = true) }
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

        // 2. Category Filter Chips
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

        // 3. Neo-Brutalist Guide / News Cards (2-column grid on tablets/landscape)
        if (isWide) {
            val rows = filtered.chunked(2)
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
            items(filtered, key = { it.slug }) { article ->
                NewsArticleCard(
                    article = article,
                    onClick = { onOpenArticle(article) },
                )
            }
        }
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
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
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
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${article.readingTime} min",
                        color = colors.mutedForeground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                    )
                }

                Text(
                    text = article.date,
                    color = colors.mutedForeground,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                )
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

@Composable
fun GuideDetailScreen(
    article: GuideArticle,
    apiBaseUrl: String,
) {
    val colors = LocalLankaPostColors.current
    val context = LocalContext.current

    val blocks = remember(article.bodyMarkdown) {
        article.bodyMarkdown
            .split(Regex("\\r?\\n\\r?\\n"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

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
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${article.category} · ${article.date} · ${article.readingTime} min read",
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

        items(blocks) { block ->
            val cleaned = block
                .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
                .replace(Regex("\\[(.*?)]\\((.*?)\\)"), "$1")
                .replace(Regex("`([^`]*)`"), "$1")
            when {
                cleaned.startsWith("### ") -> Text(
                    text = cleaned.removePrefix("### ").trim(),
                    color = colors.foreground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(top = 6.dp),
                )
                cleaned.startsWith("## ") -> Text(
                    text = cleaned.removePrefix("## ").trim(),
                    color = colors.foreground,
                    fontSize = 18.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(top = 8.dp),
                )
                cleaned.startsWith("# ") -> Text(
                    text = cleaned.removePrefix("# ").trim(),
                    color = colors.foreground,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                cleaned.startsWith("> ") -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.card)
                        .border(BorderStroke(1.dp, colors.secondary), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                ) {
                    Text(
                        text = cleaned.removePrefix("> ").trim(),
                        color = colors.foreground,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                }
                else -> Text(
                    text = cleaned,
                    color = colors.foreground.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
            }
        }

        item {
            val webUrl = article.externalUrl.ifBlank { "${apiBaseUrl.trimEnd('/')}/blog/${article.slug}" }
            Button(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)))
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.card, contentColor = colors.foreground),
                border = BorderStroke(1.5.dp, colors.frame),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(8.dp))
                Text("Read full formatted article on web", fontWeight = FontWeight.Bold)
            }
        }
    }
}
