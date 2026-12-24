package com.toonystank.slpostdirectory.ui.components

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.HolidaysEngine
import com.toonystank.slpostdirectory.data.NativeSmartIntent
import com.toonystank.slpostdirectory.data.PostOfficeRecord
import com.toonystank.slpostdirectory.data.RatesEngine
import com.toonystank.slpostdirectory.data.SmartPredictChip
import com.toonystank.slpostdirectory.data.SmartSearchEngine
import com.toonystank.slpostdirectory.data.countryFlagEmoji
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import com.toonystank.slpostdirectory.ui.theme.servicePaletteFor
import kotlinx.coroutines.delay

private fun cyclingExamplesFor(locale: String): List<String> = when (locale) {
    "si" -> listOf(
        "කාර්යාල: \"Nuwara Eliya\", \"22200\"",
        "විදේශ ගාස්තු: \"Taiwan 5kg\"",
        "COD ගාස්තු: \"COD 5000 1kg\"",
        "විදේශ පාර්සල්: \"Australia 2kg\"",
        "ප්‍රදේශය: \"Nugegoda\", \"Galle\"",
        "දේශීය ලිපි: \"500g letter\"",
        "තැපැල් කේත: \"00100\", \"20000\"",
        "පාර්සල් ලුහුබැඳීම: \"BD070817564LK\"",
    )
    "ta" -> listOf(
        "நிலையம்: \"Nuwara Eliya\", \"22200\"",
        "வெளிநாட்டு கட்டணம்: \"Taiwan 5kg\"",
        "COD கட்டணம்: \"COD 5000 1kg\"",
        "வெளிநாட்டு பார்சல்: \"Australia 2kg\"",
        "பகுதி: \"Nugegoda\", \"Galle\"",
        "உள்நாட்டு அஞ்சல்: \"500g letter\"",
        "குறியீடு: \"00100\", \"20000\"",
        "பொதி கண்காணிப்பு: \"BD070817564LK\"",
    )
    else -> listOf(
        "Office or code: \"Nuwara Eliya\", \"22200\"",
        "Try \"Taiwan 5kg\" · overseas rates",
        "Calculate COD: \"COD 5000 1kg\"",
        "Try \"postage rates\" or \"holidays\"",
        "Send abroad: \"USA 1kg\", \"UK 250g\"",
        "Search area: \"Nugegoda\", \"Galle Fort\"",
        "Local post: \"500g registered letter\"",
        "Track parcel: \"BD070817564LK\"",
    )
}

/**
 * Upgraded Native Jetpack Compose Smart Search Composer:
 * - Red Bezel spotlight frame with Pillar-Box Gold SEARCH pill & static 3D lip
 * - Exact 1894 Nuwara Eliya Post Office art anchored at bottom-center with FIXED 6:1 size
 *   (so it stays 100% centered, crisp, and NEVER stretches or distorts while typing!)
 * - Contextual predictive next-word chips + rich color-coded flush previews for
 *   COD (Money Green), International (Royal Blue + Par Avion), Local (SL Post Red),
 *   Tracking, Postal Tools (rates/postage/ems/track/holidays/news/24h), and Post Offices!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeSmartSearchComposer(
    query: String,
    isExpanded: Boolean,
    searchHistory: List<String>,
    smartIntent: NativeSmartIntent?,
    predictChips: List<SmartPredictChip>,
    officeMatches: List<PostOfficeRecord>,
    ratesEngine: RatesEngine,
    currency: String,
    lkrPerUsd: Double,
    onQueryChange: (String) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
    onOverrideWeight: (Int) -> Unit,
    onOverrideCodAmount: (Int) -> Unit,
    onSubmit: () -> Unit,
    onSelectHistory: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onOpenScanner: () -> Unit,
    onOpenTrack: (String?) -> Unit,
    onOpenCalculator: (mode: String, countryCode: String?, weightGrams: Int?, codAmount: Int?) -> Unit,
    onOpenBrowse: (query: String, division: String?, only24Hour: Boolean) -> Unit,
    onOpenNews: () -> Unit,
    onOpenOffice: (PostOfficeRecord) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    val examples = remember(strings.code) { cyclingExamplesFor(strings.code) }
    var exampleIndex by remember(strings.code) { mutableIntStateOf(0) }

    val expanded = isExpanded || query.isNotEmpty()
    val isTrackingIntent = smartIntent is NativeSmartIntent.Tracking

    LaunchedEffect(expanded, strings.code) {
        if (expanded) return@LaunchedEffect
        while (true) {
            delay(2800)
            exampleIndex = (exampleIndex + 1) % examples.size
        }
    }

    // Smooth GPU zoom from panoramic (0.36x) to centered full-facade (0.94x).
    // wrapContentSize(BottomCenter, unbounded = true) pins the exact bottom-center of the
    // fixed 6:1 image (960x160dp) to the bottom-center of the card at ANY height (52dp..400dp),
    // so the 1894 clocktower is crisp in collapsed mode AND never distorts when typing!
    val artScale by animateFloatAsState(
        targetValue = if (expanded) 0.94f else 0.36f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "nuwaraEliyaScale",
    )

    val quickSuggestions = remember(query, searchHistory) {
        if (query.isNotEmpty()) emptyList()
        else if (searchHistory.isNotEmpty()) searchHistory
        else listOf("Colombo GPO", "UK 500g", "COD 5000", "Postage rates")
    }

    fun dispatchToolTarget(target: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        when {
            target.startsWith("query:") -> {
                onQueryChange(target.removePrefix("query:"))
            }
            target == "scan" -> {
                focusManager.clearFocus()
                onOpenScanner()
            }
            target == "track" -> {
                focusManager.clearFocus()
                onOpenTrack(null)
            }
            target.startsWith("track:") -> {
                focusManager.clearFocus()
                onOpenTrack(target.removePrefix("track:"))
            }
            target == "news" -> {
                focusManager.clearFocus()
                onOpenNews()
            }
            target == "browse:24h" -> {
                focusManager.clearFocus()
                onOpenBrowse("", null, true)
            }
            target == "browse" -> {
                focusManager.clearFocus()
                onOpenBrowse("", null, false)
            }
            target.startsWith("calc:") -> {
                focusManager.clearFocus()
                val parts = target.split(":")
                val m = parts.getOrNull(1) ?: "intl"
                val cc = parts.getOrNull(2)
                val w = parts.getOrNull(3)?.toIntOrNull()
                onOpenCalculator(m, cc, w, null)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
    ) {
        // Static 3D bottom lip matching utility tiles
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 4.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.bezelLip),
        )

        // Red Bezel Spotlight Frame
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(19.dp))
                .background(Brush.verticalGradient(listOf(colors.bezelTop, colors.bezelBottom)))
                .padding(7.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Top Bezel Row: Yellow SEARCH pill + hint
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onExpandedChange(true)
                        runCatching { focusRequester.requestFocus() }
                    }
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.secondary)
                        .padding(horizontal = 9.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = colors.secondaryForeground,
                        modifier = Modifier.size(11.dp),
                    )
                    Text(
                        text = strings.searchPill,
                        color = colors.secondaryForeground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                    )
                }
                Text(
                    text = strings.bezelHint,
                    color = Color.White.copy(alpha = 0.95f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // White hairline mat framing Nuwara Eliya Post Office art + expanding inner shell
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.5.dp))
                    .background(Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.92f))
                    .padding(1.5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.card),
                ) {
                    // Exact 1894 Nuwara Eliya Post Office anchored at BottomCenter with FIXED 6:1 dimensions!
                    // wrapContentSize(unbounded = true) aligns exact bottom-center even when parent is 52dp tall!
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clipToBounds(),
                    ) {
                        NuwaraEliyaBackdrop(
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .matchParentSize()
                                .wrapContentSize(align = Alignment.BottomCenter, unbounded = true)
                                .size(width = 960.dp, height = 160.dp)
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                    scaleX = artScale
                                    scaleY = artScale
                                },
                        )
                    }
                    if (colors.isDark) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color(0xFF14110E).copy(alpha = 0.30f)),
                        )
                    }

                    // Inner shell: Input Row + Collapsible Tray
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = if (expanded) 56.dp else 52.dp)
                                .background(
                                    if (expanded && query.isNotEmpty()) {
                                        colors.card.copy(alpha = 0.72f)
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .clickable(enabled = !expanded) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onExpandedChange(true)
                                    runCatching { focusRequester.requestFocus() }
                                }
                                .padding(horizontal = 9.dp, vertical = if (expanded) 10.dp else 7.dp),
                            verticalAlignment = if (expanded) Alignment.Top else Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            // Leading circular search/context badge
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (isTrackingIntent) colors.primary.copy(alpha = 0.14f) else colors.card.copy(alpha = 0.96f))
                                    .border(
                                        1.dp,
                                        if (isTrackingIntent) colors.primary else colors.frame.copy(alpha = 0.4f),
                                        CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = when (smartIntent) {
                                        is NativeSmartIntent.Tracking -> Icons.Outlined.Inventory2
                                        is NativeSmartIntent.Cod -> Icons.Outlined.Payments
                                        is NativeSmartIntent.International -> Icons.Outlined.Flight
                                        is NativeSmartIntent.Domestic -> Icons.Outlined.Mail
                                        else -> Icons.Outlined.Search
                                    },
                                    contentDescription = null,
                                    tint = when (smartIntent) {
                                        is NativeSmartIntent.Tracking -> colors.primary
                                        is NativeSmartIntent.Cod -> colors.codGreen
                                        is NativeSmartIntent.International -> colors.airBlue
                                        is NativeSmartIntent.Domestic -> colors.primary
                                        else -> colors.foreground
                                    },
                                    modifier = Modifier.size(15.dp),
                                )
                            }

                            // Center input / Cycling Placeholder
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(top = if (expanded) 3.dp else 0.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (!expanded && query.isEmpty()) {
                                    AnimatedContent(
                                        targetState = examples[exampleIndex % examples.size],
                                        transitionSpec = {
                                            (slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220))) togetherWith
                                                (slideOutVertically(tween(220)) { -it / 2 } + fadeOut(tween(160)))
                                        },
                                        label = "cyclingSearchPlaceholder",
                                    ) { text ->
                                        Text(
                                            text = text,
                                            color = colors.foreground,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                } else {
                                    if (query.isEmpty()) {
                                        Text(
                                            text = "Office, postcode, country + weight, rates, or barcode...",
                                            color = colors.mutedForeground.copy(alpha = 0.9f),
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            lineHeight = 18.sp,
                                        )
                                    }
                                    BasicTextField(
                                        value = query,
                                        onValueChange = {
                                            if (!isExpanded) onExpandedChange(true)
                                            onQueryChange(it)
                                        },
                                        maxLines = 2,
                                        textStyle = TextStyle(
                                            color = colors.foreground,
                                            fontFamily = if (isTrackingIntent) FontFamily.Monospace else FontFamily.SansSerif,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            lineHeight = 20.sp,
                                        ),
                                        cursorBrush = SolidColor(colors.primary),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = {
                                            focusManager.clearFocus()
                                            onSubmit()
                                        }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(focusRequester)
                                            .onFocusChanged { st ->
                                                if (st.isFocused && !isExpanded) onExpandedChange(true)
                                            },
                                    )
                                }
                            }

                            // Right Controls: Resting (Camera + Red Search) OR Expanded (Bordered X square)
                            if (!expanded) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.card.copy(alpha = 0.95f))
                                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onOpenScanner()
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CameraAlt,
                                        contentDescription = strings.scanSlip,
                                        tint = colors.foreground,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.primary)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onExpandedChange(true)
                                            runCatching { focusRequester.requestFocus() }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = strings.searchPill,
                                        tint = colors.primaryForeground,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(colors.card.copy(alpha = 0.96f))
                                        .border(1.dp, colors.frame.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (query.isNotEmpty()) {
                                                onQueryChange("")
                                            } else {
                                                focusManager.clearFocus()
                                                onExpandedChange(false)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Close",
                                        tint = colors.foreground,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }

                        // Expanded Tray: History Chips / Predictive Chips / Rich Flush Smart Previews / Action Footer
                        AnimatedVisibility(
                            visible = expanded,
                            enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // 1. Empty Input: Recent History or Starter Chips (with generous transparent backdrop breathing room!)
                                if (query.isEmpty() && quickSuggestions.isNotEmpty()) {
                                    HorizontalDivider(color = colors.border.copy(alpha = 0.55f))
                                    FlowRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        val isRealHistory = searchHistory.isNotEmpty()
                                        quickSuggestions.forEach { term ->
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(colors.card.copy(alpha = 0.94f))
                                                    .border(1.dp, colors.frame.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onSelectHistory(term)
                                                    }
                                                    .padding(start = 8.dp, end = if (isRealHistory) 5.dp else 9.dp, top = 6.dp, bottom = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Icon(
                                                    imageVector = if (isRealHistory) Icons.Outlined.History else Icons.Outlined.Search,
                                                    contentDescription = null,
                                                    tint = colors.mutedForeground,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                Text(
                                                    text = term,
                                                    color = colors.foreground,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (isRealHistory) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Close,
                                                        contentDescription = "Remove",
                                                        tint = colors.mutedForeground,
                                                        modifier = Modifier
                                                            .size(15.dp)
                                                            .clickable { onRemoveHistory(term) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    // Extra subtle breathing space so the centered 1894 Nuwara Eliya Post Office shines nicely when empty!
                                    Spacer(Modifier.height(14.dp))
                                }

                                // 2. Contextual Predictive Next-Word Chips while typing (mirrors web!)
                                if (query.isNotEmpty() && predictChips.isNotEmpty()) {
                                    HorizontalDivider(color = colors.border.copy(alpha = 0.65f))
                                    LazyRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(colors.card.copy(alpha = 0.88f))
                                            .padding(vertical = 7.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        items(predictChips, key = { it.id }) { chip ->
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        if (chip.primary) colors.secondary.copy(alpha = 0.35f)
                                                        else colors.card,
                                                    )
                                                    .border(
                                                        1.dp,
                                                        if (chip.primary) colors.frame else colors.border,
                                                        RoundedCornerShape(8.dp),
                                                    )
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        val next = if (chip.append) "${query.trimEnd()} ${chip.value}" else chip.value
                                                        onQueryChange(next)
                                                    }
                                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = chip.label,
                                                    color = colors.foreground,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                )
                                                if (!chip.meta.isNullOrBlank()) {
                                                    Text(
                                                        text = chip.meta,
                                                        color = colors.mutedForeground,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // 3. Rich, Color-Coded, Flush Smart Preview Section (ZERO box-inside-a-box!)
                                when (smartIntent) {
                                    is NativeSmartIntent.Tracking -> {
                                        HorizontalDivider(color = colors.border.copy(alpha = 0.7f))
                                        val badgeBg = when (smartIntent.carrierTone) {
                                            "cod" -> colors.codGreen
                                            "intl" -> colors.airBlue
                                            "batch" -> colors.secondary
                                            else -> colors.primary
                                        }
                                        val badgeFg = if (smartIntent.carrierTone == "batch") colors.secondaryForeground else Color.White
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(colors.card.copy(alpha = 0.96f)),
                                        ) {
                                            Box(Modifier.fillMaxWidth().height(3.dp).background(badgeBg))
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        focusManager.clearFocus()
                                                        onOpenTrack(smartIntent.barcodes.joinToString(" "))
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(badgeBg),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(Icons.Outlined.Inventory2, null, tint = badgeFg, modifier = Modifier.size(18.dp))
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Text(
                                                            text = smartIntent.barcodes.joinToString(", "),
                                                            color = colors.foreground,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false),
                                                        )
                                                        Text(
                                                            text = smartIntent.carrierBadge,
                                                            color = badgeFg,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(badgeBg)
                                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                                        )
                                                    }
                                                    Text(
                                                        text = smartIntent.hint,
                                                        color = colors.mutedForeground,
                                                        fontSize = 11.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(colors.primary)
                                                        .padding(horizontal = 9.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Text("Track", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                }
                                            }
                                        }
                                    }

                                    is NativeSmartIntent.Cod -> {
                                        // Full-bleed vibrant Money-Green COD strip (zero double-box!)
                                        val q = smartIntent.quote
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(colors.codGreen)
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.White.copy(alpha = 0.2f)),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(Icons.Outlined.Payments, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "Cash on Delivery (COD)",
                                                            color = Color.White,
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.Black,
                                                            maxLines = 1,
                                                        )
                                                        Text(
                                                            text = q.error ?: "${ratesEngine.formatWeight(smartIntent.weightGrams)} · Collect Rs. %,d".format(smartIntent.codAmount),
                                                            color = Color.White.copy(alpha = 0.85f),
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 10.5.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = "TOTAL FEES",
                                                        color = Color.White.copy(alpha = 0.78f),
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Text(
                                                        text = if (q.error == null) ratesEngine.formatMoney(q.totalCost, currency, lkrPerUsd) else "—",
                                                        color = Color.White,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 17.sp,
                                                        fontWeight = FontWeight.Black,
                                                    )
                                                }
                                            }

                                            // 3 Compact Fee Pills inside the green band
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                SearchCodMiniPill("SLP COURIER", if (q.error == null) ratesEngine.formatMoney(q.courierFee, currency, lkrPerUsd) else "—", Modifier.weight(1f))
                                                SearchCodMiniPill("PMT MO FEE", if (q.error == null) ratesEngine.formatMoney(q.moneyOrderFee, currency, lkrPerUsd) else "—", Modifier.weight(1f))
                                                SearchCodMiniPill("COD FEE", if (q.error == null) ratesEngine.formatMoney(q.codServiceFee, currency, lkrPerUsd) else "—", Modifier.weight(1f))
                                            }

                                            // Quick interactive Weight Chips inside COD card
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                items(SmartSearchEngine.WEIGHT_CHIPS_COD) { w ->
                                                    val act = smartIntent.weightGrams == w
                                                    Text(
                                                        text = ratesEngine.formatWeight(w),
                                                        color = if (act) colors.codGreen else Color.White,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(if (act) Color.White else Color.Black.copy(alpha = 0.18f))
                                                            .clickable {
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                onOverrideWeight(w)
                                                            }
                                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                                    )
                                                }
                                                items(SmartSearchEngine.COD_AMOUNT_CHIPS) { amt ->
                                                    val act = smartIntent.codAmount == amt
                                                    val lbl = if (amt % 1000 == 0) "Rs ${amt / 1000}k" else "Rs ${amt / 1000.0}k"
                                                    Text(
                                                        text = lbl,
                                                        color = if (act) colors.codGreen else Color.White.copy(alpha = 0.92f),
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(if (act) colors.secondary else Color.White.copy(alpha = 0.14f))
                                                            .clickable {
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                onOverrideCodAmount(amt)
                                                            }
                                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                                    )
                                                }
                                            }

                                            // Net Remittance + Crisp White CTA Button
                                            HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column {
                                                    Text(
                                                        text = "NET PAYOUT",
                                                        color = Color.White.copy(alpha = 0.78f),
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 8.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    Text(
                                                        text = if (q.error == null) ratesEngine.formatMoney(q.netRemittance, currency, lkrPerUsd) else "—",
                                                        color = Color.White,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.Black,
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(Color.White)
                                                        .clickable {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            focusManager.clearFocus()
                                                            onOpenCalculator("cod", null, smartIntent.weightGrams, smartIntent.codAmount)
                                                        }
                                                        .padding(horizontal = 11.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Text(
                                                        text = "Open COD Calculator",
                                                        color = colors.codGreen,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                    )
                                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = colors.codGreen, modifier = Modifier.size(13.dp))
                                                }
                                            }
                                        }
                                    }

                                    is NativeSmartIntent.International -> {
                                        // Flush Royal Blue Par Avion International Rate Preview
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(colors.card.copy(alpha = 0.96f)),
                                        ) {
                                            PostalStripeBar(type = "par_avion", height = 3.5.dp)
                                            Column(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                // Header: Flag + Country + Fuzzy pill | INTL blue badge
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Row(
                                                        modifier = Modifier.weight(1f),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                    ) {
                                                        Text(countryFlagEmoji(smartIntent.countryCode), fontSize = 18.sp)
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                            ) {
                                                                Text(
                                                                    text = smartIntent.countryName,
                                                                    color = colors.foreground,
                                                                    fontSize = 14.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                    modifier = Modifier.weight(1f, fill = false),
                                                                )
                                                                if (smartIntent.isFuzzyMatch && !smartIntent.matchedToken.isNullOrBlank()) {
                                                                    Text(
                                                                        text = "Matched \"${smartIntent.matchedToken}\"",
                                                                        color = colors.secondaryForeground,
                                                                        fontFamily = FontFamily.Monospace,
                                                                        fontSize = 8.5.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        modifier = Modifier
                                                                            .clip(RoundedCornerShape(4.dp))
                                                                            .background(colors.secondary.copy(alpha = 0.45f))
                                                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                                                    )
                                                                }
                                                            }
                                                            Text(
                                                                text = "${smartIntent.groupLabel} · ${ratesEngine.formatWeight(smartIntent.weightGrams)}",
                                                                color = colors.mutedForeground,
                                                                fontFamily = FontFamily.Monospace,
                                                                fontSize = 10.sp,
                                                            )
                                                        }
                                                    }
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(colors.airBlue)
                                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                    ) {
                                                        Icon(Icons.Outlined.Flight, null, tint = Color.White, modifier = Modifier.size(11.dp))
                                                        Text("INTL", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                                                    }
                                                }

                                                // 3 Service-Colored Quote Tiles (Cheapest Air · EMS Express · Sea Mail)
                                                if (smartIntent.quotes.isNotEmpty()) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        smartIntent.quotes.forEach { q ->
                                                            val pal = servicePaletteFor(q.serviceId)
                                                            val accent = if (colors.isDark) pal.darkAccent else pal.fill
                                                            Column(
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .clip(RoundedCornerShape(9.dp))
                                                                    .background(pal.fill.copy(alpha = if (colors.isDark) 0.22f else 0.10f))
                                                                    .border(1.5.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(9.dp))
                                                                    .clickable {
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        focusManager.clearFocus()
                                                                        onOpenCalculator("intl", smartIntent.countryCode, smartIntent.weightGrams, null)
                                                                    }
                                                                    .padding(horizontal = 7.dp, vertical = 7.dp),
                                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.fillMaxWidth(),
                                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                ) {
                                                                    Text(
                                                                        text = q.shortName,
                                                                        color = colors.foreground,
                                                                        fontSize = 10.sp,
                                                                        fontWeight = FontWeight.ExtraBold,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        modifier = Modifier.weight(1f),
                                                                    )
                                                                }
                                                                Text(
                                                                    text = ratesEngine.formatMoney(q.totalLkr, currency, lkrPerUsd),
                                                                    color = accent,
                                                                    fontFamily = FontFamily.Monospace,
                                                                    fontSize = 12.5.sp,
                                                                    fontWeight = FontWeight.Black,
                                                                    maxLines = 1,
                                                                )
                                                                Text(
                                                                    text = if (q.isCheapest) "CHEAPEST" else (q.transport?.uppercase() ?: "AIR"),
                                                                    color = if (q.isCheapest) Color.White else accent,
                                                                    fontFamily = FontFamily.Monospace,
                                                                    fontSize = 8.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    modifier = Modifier
                                                                        .clip(RoundedCornerShape(4.dp))
                                                                        .background(if (q.isCheapest) colors.codGreen else accent.copy(alpha = 0.14f))
                                                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                // Interactive Weight Chips
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    items(SmartSearchEngine.WEIGHT_CHIPS_INTL) { w ->
                                                        val act = smartIntent.weightGrams == w
                                                        Text(
                                                            text = ratesEngine.formatWeight(w),
                                                            color = if (act) Color.White else colors.foreground,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .background(if (act) colors.airBlue else colors.background)
                                                                .border(1.dp, if (act) colors.airBlue else colors.border, CircleShape)
                                                                .clickable {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    onOverrideWeight(w)
                                                                }
                                                                .padding(horizontal = 9.dp, vertical = 4.dp),
                                                        )
                                                    }
                                                }

                                                // Full-Width Royal Blue CTA
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(colors.airBlue)
                                                        .clickable {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            focusManager.clearFocus()
                                                            onOpenCalculator("intl", smartIntent.countryCode, smartIntent.weightGrams, null)
                                                        }
                                                        .padding(vertical = 8.dp, horizontal = 12.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = "Open ${smartIntent.countryName} (${ratesEngine.formatWeight(smartIntent.weightGrams)}) Calculator",
                                                        color = Color.White,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Spacer(Modifier.width(5.dp))
                                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                    }

                                    is NativeSmartIntent.Domestic -> {
                                        // Flush SL Post Red Local Rate Preview
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(colors.card.copy(alpha = 0.96f)),
                                        ) {
                                            PostalStripeBar(type = "airmail", height = 3.5.dp)
                                            Column(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Icon(Icons.Outlined.Mail, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                                        Text(
                                                            text = "Local Post · ${ratesEngine.formatWeight(smartIntent.weightGrams)}",
                                                            color = colors.foreground,
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                        )
                                                    }
                                                    Text(
                                                        text = if (smartIntent.registered) "REGISTERED" else "LOCAL",
                                                        color = Color.White,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .background(colors.primary)
                                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                                    )
                                                }

                                                // 2x2 Color-Coded Local Service Tiles
                                                smartIntent.quotes.chunked(2).forEach { pair ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        pair.forEach { q ->
                                                            val pal = servicePaletteFor(q.serviceId)
                                                            val accent = if (colors.isDark) pal.darkAccent else pal.fill
                                                            Row(
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .clip(RoundedCornerShape(9.dp))
                                                                    .background(pal.fill.copy(alpha = if (colors.isDark) 0.22f else 0.10f))
                                                                    .border(1.5.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(9.dp))
                                                                    .clickable {
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        focusManager.clearFocus()
                                                                        onOpenCalculator("local", null, smartIntent.weightGrams, null)
                                                                    }
                                                                    .padding(horizontal = 9.dp, vertical = 7.dp),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically,
                                                            ) {
                                                                Column(modifier = Modifier.weight(1f)) {
                                                                    Text(
                                                                        text = q.shortName,
                                                                        color = colors.foreground,
                                                                        fontSize = 10.5.sp,
                                                                        fontWeight = FontWeight.ExtraBold,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                    )
                                                                    Text(
                                                                        text = ratesEngine.formatMoney(q.totalLkr, currency, lkrPerUsd),
                                                                        color = accent,
                                                                        fontFamily = FontFamily.Monospace,
                                                                        fontSize = 13.sp,
                                                                        fontWeight = FontWeight.Black,
                                                                    )
                                                                }
                                                                if (q.isCheapest) {
                                                                    Text(
                                                                        text = "LOW",
                                                                        color = Color.White,
                                                                        fontFamily = FontFamily.Monospace,
                                                                        fontSize = 8.sp,
                                                                        fontWeight = FontWeight.ExtraBold,
                                                                        modifier = Modifier
                                                                            .clip(RoundedCornerShape(4.dp))
                                                                            .background(colors.codGreen)
                                                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                                    }
                                                }

                                                // Interactive Weight Chips
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    items(SmartSearchEngine.WEIGHT_CHIPS_LOCAL) { w ->
                                                        val act = smartIntent.weightGrams == w
                                                        Text(
                                                            text = ratesEngine.formatWeight(w),
                                                            color = if (act) Color.White else colors.foreground,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .background(if (act) colors.primary else colors.background)
                                                                .border(1.dp, if (act) colors.primary else colors.border, CircleShape)
                                                                .clickable {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    onOverrideWeight(w)
                                                                }
                                                                .padding(horizontal = 9.dp, vertical = 4.dp),
                                                        )
                                                    }
                                                }

                                                // Full-Width Red CTA
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(colors.primary)
                                                        .clickable {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            focusManager.clearFocus()
                                                            onOpenCalculator("local", null, smartIntent.weightGrams, null)
                                                        }
                                                        .padding(vertical = 8.dp, horizontal = 12.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text("Open Local Calculator", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                                    Spacer(Modifier.width(5.dp))
                                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                    }

                                    is NativeSmartIntent.Tool -> {
                                        // Rich Color-Coded Smart Postal Tool Card (rates, postage, ems, track, holidays, news, 24h)
                                        val accentBg = when (smartIntent.tone) {
                                            "blue" -> colors.airBlue
                                            "green" -> colors.codGreen
                                            "yellow" -> colors.secondary
                                            else -> colors.primary
                                        }
                                        val accentFg = if (smartIntent.tone == "yellow") colors.secondaryForeground else Color.White
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(colors.card.copy(alpha = 0.96f)),
                                        ) {
                                            Box(Modifier.fillMaxWidth().height(3.dp).background(accentBg))
                                            Column(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        Text(
                                                            text = smartIntent.badge,
                                                            color = accentFg,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .background(accentBg)
                                                                .padding(horizontal = 7.dp, vertical = 2.dp),
                                                        )
                                                        Text(
                                                            text = smartIntent.title,
                                                            color = colors.foreground,
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                    Text(
                                                        text = smartIntent.subtitle,
                                                        color = colors.mutedForeground,
                                                        fontSize = 11.5.sp,
                                                        lineHeight = 16.sp,
                                                    )
                                                }

                                                if (smartIntent.quickActions.isNotEmpty()) {
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        smartIntent.quickActions.forEach { act ->
                                                            val chipBg = when (act.tone) {
                                                                "blue" -> colors.airBlue
                                                                "green" -> colors.codGreen
                                                                "red" -> colors.primary
                                                                "yellow" -> colors.secondary
                                                                else -> colors.background
                                                            }
                                                            val chipFg = when (act.tone) {
                                                                "yellow" -> colors.secondaryForeground
                                                                "neutral" -> colors.foreground
                                                                else -> Color.White
                                                            }
                                                            Row(
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .background(chipBg)
                                                                    .then(if (act.tone == "neutral") Modifier.border(1.dp, colors.border, RoundedCornerShape(8.dp)) else Modifier)
                                                                    .clickable { dispatchToolTarget(act.target) }
                                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                            ) {
                                                                Text(act.label, color = chipFg, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                                                                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = chipFg.copy(alpha = 0.85f), modifier = Modifier.size(12.dp))
                                                            }
                                                        }
                                                    }
                                                }

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(accentBg)
                                                        .clickable { dispatchToolTarget(smartIntent.primaryTarget) }
                                                        .padding(vertical = 8.dp, horizontal = 12.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(smartIntent.primaryLabel, color = accentFg, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                                    Spacer(Modifier.width(5.dp))
                                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = accentFg, modifier = Modifier.size(14.dp))
                                                }
                                            }
                                        }
                                    }

                                    null -> {}
                                }

                                // 4. Styled Offline Post Office Matches (default search mode when not suppressed!)
                                if (officeMatches.isNotEmpty()) {
                                    HorizontalDivider(color = colors.border.copy(alpha = 0.7f))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(colors.card.copy(alpha = 0.96f)),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(colors.muted.copy(alpha = 0.45f))
                                                .padding(horizontal = 12.dp, vertical = 5.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "POST OFFICES",
                                                color = colors.mutedForeground,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                letterSpacing = 0.7.sp,
                                            )
                                            Text(
                                                text = "Tap for details",
                                                color = colors.mutedForeground,
                                                fontSize = 10.sp,
                                            )
                                        }
                                        officeMatches.forEachIndexed { idx, office ->
                                            val st = remember(office.id, strings.code) {
                                                HolidaysEngine.getOfficeStatus(office, strings.code)
                                            }
                                            val dotColor = when (st.status) {
                                                "open" -> colors.statusOpen
                                                "counter-only" -> colors.statusClosing
                                                "holiday" -> colors.statusHoliday
                                                else -> colors.statusClosed
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        focusManager.clearFocus()
                                                        onOpenOffice(office)
                                                    }
                                                    .padding(horizontal = 11.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(30.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(colors.primary.copy(alpha = 0.12f)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(Icons.Outlined.AccountBalance, null, tint = colors.primary, modifier = Modifier.size(15.dp))
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    ) {
                                                        Text(
                                                            text = office.name,
                                                            color = colors.foreground,
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false),
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .size(6.dp)
                                                                .clip(CircleShape)
                                                                .background(dotColor),
                                                        )
                                                    }
                                                    Text(
                                                        text = listOf(office.type, office.division).filter { it.isNotBlank() }.joinToString(" · "),
                                                        color = colors.mutedForeground,
                                                        fontSize = 11.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                if (office.postalCode.isNotBlank()) {
                                                    Text(
                                                        text = office.postalCode,
                                                        color = colors.foreground,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(colors.background)
                                                            .border(1.dp, colors.frame.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                                            .padding(horizontal = 7.dp, vertical = 3.dp),
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = null,
                                                    tint = colors.mutedForeground,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                            if (idx < officeMatches.lastIndex) {
                                                HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
                                            }
                                        }
                                    }
                                }

                                // 5. Expanded Action Footer: Paste | Scan | Search / Track
                                HorizontalDivider(thickness = 1.5.dp, color = colors.frame.copy(alpha = 0.22f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(colors.card.copy(alpha = 0.86f))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .height(38.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(colors.card)
                                                .border(BorderStroke(1.5.dp, colors.frame), RoundedCornerShape(8.dp))
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                                                    if (!clip.isNullOrBlank()) {
                                                        onQueryChange(clip)
                                                    } else {
                                                        Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(Icons.Outlined.ContentPaste, null, tint = colors.foreground, modifier = Modifier.size(14.dp))
                                            Text(strings.paste, color = colors.foreground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }

                                        Row(
                                            modifier = Modifier
                                                .height(38.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(colors.secondary)
                                                .border(BorderStroke(1.5.dp, colors.frame), RoundedCornerShape(8.dp))
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    focusManager.clearFocus()
                                                    onOpenScanner()
                                                }
                                                .padding(horizontal = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(Icons.Outlined.CameraAlt, null, tint = colors.secondaryForeground, modifier = Modifier.size(15.dp))
                                            Text("Scan", color = colors.secondaryForeground, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .height(38.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.primary)
                                            .border(BorderStroke(1.5.dp, colors.frame), RoundedCornerShape(8.dp))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                focusManager.clearFocus()
                                                onSubmit()
                                            }
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isTrackingIntent) Icons.Outlined.Inventory2 else Icons.Outlined.Search,
                                            contentDescription = null,
                                            tint = colors.primaryForeground,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = if (isTrackingIntent) "Track" else "Search",
                                            color = colors.primaryForeground,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchCodMiniPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.78f),
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
