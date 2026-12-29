package com.toonystank.slpostdirectory.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.GuideArticle
import com.toonystank.slpostdirectory.data.NativeSmartIntent
import com.toonystank.slpostdirectory.data.OfficeRepository
import com.toonystank.slpostdirectory.data.OfficeSuggestionHint
import com.toonystank.slpostdirectory.data.PlaceRecord
import com.toonystank.slpostdirectory.data.PlaceRepository
import com.toonystank.slpostdirectory.data.PostOfficeRecord
import com.toonystank.slpostdirectory.data.RatesEngine
import com.toonystank.slpostdirectory.data.SmartPredictChip
import com.toonystank.slpostdirectory.data.SmartSearchEngine
import com.toonystank.slpostdirectory.data.StaffStationDto
import com.toonystank.slpostdirectory.data.TrackingHistoryEntry
import com.toonystank.slpostdirectory.data.countryFlagEmoji
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.components.AnimatedHeroPostalCluster
import com.toonystank.slpostdirectory.ui.components.BrutalistCard
import com.toonystank.slpostdirectory.ui.components.HeroBackgroundFlybyLayer
import com.toonystank.slpostdirectory.ui.components.HomeSmartSearchComposer
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.components.PostmarkStamp
import com.toonystank.slpostdirectory.ui.components.RemoteImage
import com.toonystank.slpostdirectory.ui.components.rememberHeroSceneController
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import com.toonystank.slpostdirectory.ui.theme.LocalPerformanceConfig
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

private data class PopularRateShortcut(
    val label: String,
    val flagCode: String,
    val mode: String, // intl | cod | local
    val countryCode: String? = null,
)

private val POPULAR_RATES = listOf(
    PopularRateShortcut("Taiwan", "TW", "intl", "TW"),
    PopularRateShortcut("United Kingdom", "GB", "intl", "GB"),
    PopularRateShortcut("United States", "US", "intl", "US"),
    PopularRateShortcut("Australia", "AU", "intl", "AU"),
    PopularRateShortcut("UAE / Dubai", "AE", "intl", "AE"),
    PopularRateShortcut("Japan", "JP", "intl", "JP"),
    PopularRateShortcut("Canada", "CA", "intl", "CA"),
    PopularRateShortcut("India", "IN", "intl", "IN"),
    PopularRateShortcut("Local & SLP", "LK", "local"),
    PopularRateShortcut("COD Charges", "LK", "cod"),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    officeRepo: OfficeRepository,
    placeRepo: PlaceRepository,
    ratesEngine: RatesEngine,
    officesLoaded: Boolean,
    placesLoaded: Boolean,
    totalOffices: Int,
    divisions: List<String>,
    latestGuides: List<GuideArticle>,
    activeParcel: TrackingHistoryEntry?,
    searchHistory: List<String>,
    currency: String,
    lkrPerUsd: Double,
    staffStation: StaffStationDto? = null,
    onAddSearchHistory: (String) -> Unit,
    onRemoveSearchHistory: (String) -> Unit,
    onOpenCalculator: (mode: String, countryCode: String?, weightGrams: Int?, codAmount: Int?) -> Unit,
    onOpenBrowse: (query: String, division: String?, only24Hour: Boolean) -> Unit,
    onOpenNearMe: () -> Unit,
    onOpenRouting: () -> Unit = {},
    onOpenOffice: (PostOfficeRecord) -> Unit,
    onOpenPlace: (PlaceRecord) -> Unit,
    onOpenTrack: (initialQuery: String?) -> Unit,
    onOpenScanner: () -> Unit,
    onOpenNews: () -> Unit,
    onOpenGuide: (GuideArticle) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val perf = LocalPerformanceConfig.current
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    var searchQuery by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    var divisionsExpanded by remember { mutableStateOf(false) }
    var weightOverrideGrams by remember { mutableStateOf<Int?>(null) }
    var codAmountOverride by remember { mutableStateOf<Int?>(null) }

    val searchUiExpanded = searchExpanded
    val isHeroOffScreen by remember { derivedStateOf { listState.firstVisibleItemIndex > 1 } }
    val isListScrolling by remember { derivedStateOf { listState.isScrollInProgress } }
    val heroSceneController = rememberHeroSceneController(
        isPaused = searchUiExpanded || isHeroOffScreen || isListScrolling,
    )

    BackHandler(enabled = searchUiExpanded) {
        focusManager.clearFocus()
        searchQuery = ""
        searchExpanded = false
    }

    val featuredAlert = remember(latestGuides) {
        latestGuides.firstOrNull { guide ->
            guide.featured &&
                guide.category.equals("ALERT", ignoreCase = true) &&
                isRecentBreakingAlert(guide.date, maxAgeDays = 7)
        }
    }

    var smartIntent by remember { mutableStateOf<NativeSmartIntent?>(null) }
    var predictChips by remember { mutableStateOf<List<SmartPredictChip>>(emptyList()) }
    var officeMatches by remember { mutableStateOf<List<PostOfficeRecord>>(emptyList()) }
    var officeSuggestions by remember { mutableStateOf<List<OfficeSuggestionHint>>(emptyList()) }
    var placeMatches by remember { mutableStateOf<List<PlaceRecord>>(emptyList()) }
    var villageOverridesOffices by remember { mutableStateOf(false) }

    // Reset manual weight/amount overrides whenever the user edits the query text
    LaunchedEffect(searchQuery) {
        weightOverrideGrams = null
        codAmountOverride = null
    }

    // Run smart intent immediately (<1ms) and debounce 4,036-office + 66,533-village search slightly so rapid typing
    // ("c" -> "co" -> "cos" -> "cod") never flashes transient 2-letter dropdowns.
    LaunchedEffect(searchQuery, officesLoaded, placesLoaded, strings.code, weightOverrideGrams, codAmountOverride) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            smartIntent = null
            predictChips = emptyList()
            officeMatches = emptyList()
            officeSuggestions = emptyList()
            placeMatches = emptyList()
            villageOverridesOffices = false
            return@LaunchedEffect
        }
        val (intentRes, chipsRes, suppressOffices) = withContext(Dispatchers.Default) {
            val intent = SmartSearchEngine.parseIntent(
                rawQuery = q,
                ratesEngine = ratesEngine,
                locale = strings.code,
                overrideWeightGrams = weightOverrideGrams,
                overrideCodAmount = codAmountOverride,
            )
            val chips = SmartSearchEngine.predictChips(q, intent)
            val suppress = SmartSearchEngine.shouldSuppressOfficeMatches(intent)
            Triple(intent, chips, suppress)
        }
        smartIntent = intentRes
        predictChips = chipsRes
        if (!officesLoaded || q.length < 2 || suppressOffices) {
            officeMatches = emptyList()
            officeSuggestions = emptyList()
            placeMatches = emptyList()
            villageOverridesOffices = false
            return@LaunchedEffect
        }
        delay(130)
        val searchRes = withContext(Dispatchers.Default) {
            officeRepo.searchWithSuggestions(query = q, mode = "all", limit = 4)
        }
        val placeRes = if (placesLoaded && !q.all { it.isDigit() }) {
            placeRepo.searchPlacesWithScore(q, officeRepo, limit = 6)
        } else {
            com.toonystank.slpostdirectory.data.PlaceSearchResult(emptyList(), 0)
        }
        // Match Web precedence: if a real village/area matched (>= 700) and Post Office search only
        // produced weak fuzzy/contains guesses (< 650, e.g. "karachchi" -> "Karaitivu"), promote the
        // Concept A Village Spotlight cleanly instead of showing bogus fuzzy office guesses.
        val villageWins = placeRes.places.isNotEmpty() && (
            searchRes.offices.isEmpty() || (searchRes.topScore < 650 && placeRes.topScore >= 700)
        )
        villageOverridesOffices = villageWins
        officeMatches = if (villageWins) emptyList() else searchRes.offices
        officeSuggestions = if (villageWins) emptyList() else searchRes.suggestions
        placeMatches = placeRes.places
    }

    fun submitSearch(raw: String = searchQuery) {
        val q = raw.trim()
        if (q.isEmpty()) {
            searchExpanded = false
            onOpenBrowse("", null, false)
            return
        }
        onAddSearchHistory(q)
        searchExpanded = false
        val intent = SmartSearchEngine.parseIntent(
            rawQuery = q,
            ratesEngine = ratesEngine,
            locale = strings.code,
            overrideWeightGrams = weightOverrideGrams,
            overrideCodAmount = codAmountOverride,
        )
        when (intent) {
            is NativeSmartIntent.Tracking -> {
                onOpenTrack(intent.barcodes.joinToString(" "))
                return
            }
            is NativeSmartIntent.Cod -> {
                onOpenCalculator("cod", null, intent.weightGrams, intent.codAmount.coerceIn(100, 100_000))
                return
            }
            is NativeSmartIntent.International -> {
                onOpenCalculator("intl", intent.countryCode, intent.weightGrams, null)
                return
            }
            is NativeSmartIntent.Domestic -> {
                onOpenCalculator("local", null, intent.weightGrams, null)
                return
            }
            is NativeSmartIntent.Tool -> {
                when (intent.primaryTarget) {
                    "calc:intl" -> onOpenCalculator("intl", null, null, null)
                    "calc:cod" -> onOpenCalculator("cod", null, null, null)
                    "calc:local" -> onOpenCalculator("local", null, null, null)
                    "track" -> onOpenTrack(null)
                    "news" -> onOpenNews()
                    "browse:24h" -> onOpenBrowse("", null, true)
                    else -> onOpenBrowse("", null, false)
                }
                return
            }
            null -> {
                if ((villageOverridesOffices || officeMatches.isEmpty()) && placeMatches.isNotEmpty() && q.equals(searchQuery.trim(), ignoreCase = true)) {
                    onOpenPlace(placeMatches.first())
                } else {
                    onOpenBrowse(q, null, false)
                }
            }
        }
    }

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val isWide = screenWidth >= 600.dp
    val horizontalPad = ((screenWidth - 920.dp) / 2).coerceAtLeast(16.dp)

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(horizontal = horizontalPad, vertical = if (isWide) 16.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else 14.dp),
    ) {
        // 1. Breaking Postal Alert Strip (only shown for live ALERT advisories, collapses when searching)
        if (featuredAlert != null) {
            item(key = "alert") {
                val alertCard: @Composable () -> Unit = {
                    BrutalistCard(
                        cornerRadius = 8.dp,
                        shadowOffset = 2.dp,
                        backgroundColor = colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.10f),
                        modifier = Modifier.clickable { onOpenGuide(featuredAlert) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors.primary)
                                    .border(1.dp, colors.frame, RoundedCornerShape(4.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = colors.primaryForeground,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.breakingAlert,
                                    color = colors.primary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    lineHeight = 11.sp,
                                )
                                Text(
                                    text = featuredAlert.title,
                                    color = colors.foreground,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                if (perf.animateSearchTransitions) {
                    AnimatedVisibility(
                        visible = !searchUiExpanded,
                        enter = expandVertically(tween(160, easing = FastOutSlowInEasing)) + fadeIn(tween(140)),
                        exit = shrinkVertically(tween(140)) + fadeOut(tween(100)),
                    ) {
                        alertCard()
                    }
                } else if (!searchUiExpanded) {
                    alertCard()
                }
            }
        }

        // 2. Signature Animated Hero Split: Background Paper-Plane/Flyby + Copy Left + Animated PillarBox & Postmarks Right
        item(key = "hero") {
            val heroContent: @Composable () -> Unit = {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Full-width flying origami plane & airmail envelope layer behind hero
                    HeroBackgroundFlybyLayer(
                        controller = heroSceneController,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else 8.dp),
                        verticalAlignment = if (isWide) Alignment.CenterVertically else Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val liveCountFmt = "%,d".format(totalOffices.coerceAtLeast(4036))
                            Text(
                                text = if (staffStation != null) {
                                    "STAFF DUTY STATION · ${staffStation.postalCode.ifBlank { staffStation.shortCode }}"
                                } else {
                                    strings.homeKicker
                                        .replace("4,036 OFFICES", "$liveCountFmt\u00A0OFFICES")
                                        .replace("4,036", liveCountFmt)
                                },
                                color = colors.primary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = if (isWide) 11.sp else 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = if (isWide) 0.7.sp else 0.45.sp,
                                lineHeight = 14.sp,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (staffStation != null) "Dispatch from ${staffStation.name}" else strings.homeHeadline,
                                color = colors.foreground,
                                fontSize = if (isWide) 28.sp else 23.sp,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = if (isWide) 32.sp else 25.sp,
                                letterSpacing = (-0.5).sp,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = strings.homeLede.replace("4,036", liveCountFmt),
                                color = colors.mutedForeground,
                                fontSize = if (isWide) 13.5.sp else 12.sp,
                                lineHeight = if (isWide) 19.sp else 16.sp,
                                modifier = Modifier.widthIn(max = 580.dp),
                            )
                        }

                        // Exact Animated PillarBox + Colombo GPO & Kandy Curved Postmarks (tap to animate!)
                        AnimatedHeroPostalCluster(
                            controller = heroSceneController,
                            modifier = if (isWide) {
                                Modifier
                                    .padding(end = 6.dp)
                                    .graphicsLayer {
                                        scaleX = 1.12f
                                        scaleY = 1.12f
                                    }
                            } else {
                                Modifier
                            },
                        )
                    }
                }
            }
            if (perf.animateSearchTransitions) {
                AnimatedVisibility(
                    visible = !searchUiExpanded,
                    enter = expandVertically(tween(160, easing = FastOutSlowInEasing)) + fadeIn(tween(140)),
                    exit = shrinkVertically(tween(140, easing = FastOutSlowInEasing)) + fadeOut(tween(100)),
                ) {
                    heroContent()
                }
            } else if (!searchUiExpanded) {
                heroContent()
            }
        }

        // 3. Expanding Red Bezel Nuwara Eliya Smart Search Composer (matches web resting + expanded states!)
        item(key = "smart_search") {
            HomeSmartSearchComposer(
                query = searchQuery,
                isExpanded = searchExpanded,
                searchHistory = searchHistory,
                smartIntent = smartIntent,
                predictChips = predictChips,
                officeMatches = officeMatches,
                officeSuggestions = officeSuggestions,
                placeMatches = placeMatches,
                ratesEngine = ratesEngine,
                currency = currency,
                lkrPerUsd = lkrPerUsd,
                isListScrolling = isListScrolling,
                onQueryChange = { searchQuery = it },
                onExpandedChange = { searchExpanded = it },
                onOverrideWeight = { w -> weightOverrideGrams = w },
                onOverrideCodAmount = { amt -> codAmountOverride = amt },
                onSubmit = { submitSearch() },
                onSelectHistory = { term ->
                    searchQuery = term
                    searchExpanded = true
                },
                onRemoveHistory = onRemoveSearchHistory,
                onOpenScanner = onOpenScanner,
                onOpenTrack = { code ->
                    if (!code.isNullOrBlank()) onAddSearchHistory(code)
                    searchExpanded = false
                    onOpenTrack(code)
                },
                onOpenCalculator = { mode, country, weight, codAmt ->
                    if (searchQuery.isNotBlank()) onAddSearchHistory(searchQuery)
                    searchExpanded = false
                    onOpenCalculator(mode, country, weight, codAmt)
                },
                onOpenBrowse = { q, div, only24h ->
                    if (q.isNotBlank()) onAddSearchHistory(q)
                    searchExpanded = false
                    onOpenBrowse(q, div, only24h)
                },
                onOpenNews = {
                    searchExpanded = false
                    onOpenNews()
                },
                onOpenOffice = { office ->
                    onAddSearchHistory(office.name)
                    searchExpanded = false
                    onOpenOffice(office)
                },
                onOpenPlace = { place ->
                    onAddSearchHistory(place.name)
                    searchExpanded = false
                    onOpenPlace(place)
                },
            )
        }

        // 3b. Compact Near Me pill directly under Search Bar (matches Web HomeHero!)
        item(key = "near_me_pill") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.card)
                        .border(BorderStroke(1.dp, colors.border), CircleShape)
                        .clickable { onOpenNearMe() }
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MyLocation,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = when (strings.code) {
                            "si" -> "මගේ ළඟම"
                            "ta" -> "அருகில்"
                            else -> "Near Me"
                        },
                        color = colors.foreground,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // 4. Postal Utilities: 4-column row on tablet/landscape (>= 600dp), 2x2 grid on phones
        item(key = "quick_tools") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.quickTools,
                    color = colors.foreground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp,
                )

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        UtilityHeroTile(
                            title = strings.toolIntl,
                            subtitle = strings.toolIntlSub,
                            icon = Icons.Outlined.Flight,
                            faceColor = colors.airBlue,
                            lipColor = colors.airBlueLip,
                            contentColor = Color.White,
                            stripeFrame = "par_avion",
                            iconPressRotation = 10f,
                            onClick = { onOpenCalculator("intl", null, null, null) },
                            modifier = Modifier.weight(1f),
                        )
                        UtilityHeroTile(
                            title = strings.toolCod,
                            subtitle = strings.toolCodSub,
                            icon = Icons.Outlined.Payments,
                            faceColor = colors.codGreen,
                            lipColor = colors.codGreenLip,
                            contentColor = Color.White,
                            iconPressRotation = -8f,
                            onClick = { onOpenCalculator("cod", null, null, null) },
                            modifier = Modifier.weight(1f),
                        )
                        UtilityHeroTile(
                            title = strings.toolTrack,
                            subtitle = strings.toolTrackSub,
                            icon = Icons.Outlined.Inventory2,
                            faceColor = colors.primary,
                            lipColor = colors.redLip,
                            contentColor = Color.White,
                            iconPressRotation = 0f,
                            onClick = { onOpenTrack(null) },
                            modifier = Modifier.weight(1f),
                        )
                        UtilityHeroTile(
                            title = strings.toolLocal,
                            subtitle = strings.toolLocalSub,
                            icon = Icons.Outlined.Mail,
                            faceColor = colors.secondary,
                            lipColor = colors.yellowLip,
                            contentColor = colors.secondaryForeground,
                            iconPressRotation = -8f,
                            onClick = { onOpenCalculator("local", null, null, null) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        UtilityHeroTile(
                            title = strings.toolIntl,
                            subtitle = strings.toolIntlSub,
                            icon = Icons.Outlined.Flight,
                            faceColor = colors.airBlue,
                            lipColor = colors.airBlueLip,
                            contentColor = Color.White,
                            stripeFrame = "par_avion",
                            iconPressRotation = 10f,
                            onClick = { onOpenCalculator("intl", null, null, null) },
                            modifier = Modifier.weight(1f),
                        )
                        UtilityHeroTile(
                            title = strings.toolCod,
                            subtitle = strings.toolCodSub,
                            icon = Icons.Outlined.Payments,
                            faceColor = colors.codGreen,
                            lipColor = colors.codGreenLip,
                            contentColor = Color.White,
                            iconPressRotation = -8f,
                            onClick = { onOpenCalculator("cod", null, null, null) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        UtilityHeroTile(
                            title = strings.toolTrack,
                            subtitle = strings.toolTrackSub,
                            icon = Icons.Outlined.Inventory2,
                            faceColor = colors.primary,
                            lipColor = colors.redLip,
                            contentColor = Color.White,
                            iconPressRotation = 0f,
                            onClick = { onOpenTrack(null) },
                            modifier = Modifier.weight(1f),
                        )
                        UtilityHeroTile(
                            title = strings.toolLocal,
                            subtitle = strings.toolLocalSub,
                            icon = Icons.Outlined.Mail,
                            faceColor = colors.secondary,
                            lipColor = colors.yellowLip,
                            contentColor = colors.secondaryForeground,
                            iconPressRotation = -8f,
                            onClick = { onOpenCalculator("local", null, null, null) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Secondary Utilities: Directory & Postal News + Post Routes (Beta) — matches Web HomeHero!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SecondaryUtilButton(
                        label = strings.toolDirectory,
                        icon = Icons.Outlined.FolderOpen,
                        onClick = { onOpenBrowse("", null, false) },
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryUtilButton(
                        label = strings.toolGuides,
                        icon = Icons.Outlined.Newspaper,
                        onClick = onOpenNews,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Full-width Post Routes [BETA] pill matching Web Home!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.card)
                        .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(14.dp))
                        .clickable { onOpenRouting() }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AltRoute,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when (strings.code) {
                            "si" -> "තැපැල් මාර්ග"
                            "ta" -> "அஞ்சல் வழிகள்"
                            else -> "Post Routes"
                        },
                        color = colors.foreground,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "BETA",
                        color = Color(0xFF9A6F00),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(colors.secondary.copy(alpha = 0.28f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }

        // 5. Active Parcel Peek Card (shown when user has tracked a parcel)
        if (activeParcel != null) {
            item(key = "active_parcel") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .clickable { onOpenTrack(activeParcel.barcode) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.secondary.copy(alpha = 0.28f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalShipping,
                            contentDescription = null,
                            tint = colors.foreground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = activeParcel.barcode,
                                color = colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = activeParcel.statusLabel.uppercase(),
                                color = colors.secondaryForeground,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.secondary)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = "${activeParcel.service.uppercase()} · ${strings.tapToRefresh}",
                            color = colors.mutedForeground,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.mutedForeground,
                    )
                }
            }
        }

        // 6. Popular Sri Lanka Post Rates Carousel
        item(key = "popular_rates") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.popularRates,
                        color = colors.foreground,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = strings.allCountries,
                        color = colors.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onOpenCalculator("intl", null, null, null) },
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(POPULAR_RATES, key = { it.label }) { item ->
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.background)
                                .border(1.dp, colors.border, CircleShape)
                                .clickable { onOpenCalculator(item.mode, item.countryCode, null, null) }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(text = countryFlagEmoji(item.flagCode), fontSize = 13.sp)
                            Text(
                                text = item.label,
                                color = colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        // 7. Browse Post Offices by Postal Division (smooth spring expand/collapse)
        if (divisions.isNotEmpty()) {
            item(key = "divisions") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                        .then(
                            if (perf.animateSearchTransitions) {
                                Modifier.animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                            } else {
                                Modifier
                            },
                        ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = strings.browseByDivision,
                            color = colors.foreground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f),
                        )
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.background)
                                .border(1.dp, colors.border, CircleShape)
                                .clickable { divisionsExpanded = !divisionsExpanded }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "${divisions.size}",
                                color = colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Icon(
                                imageVector = if (divisionsExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.foreground,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    if (divisionsExpanded) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            divisions.forEach { div ->
                                DivisionPill(div) { onOpenBrowse("", div, false) }
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(divisions, key = { it }) { div ->
                                DivisionPill(div) { onOpenBrowse("", div, false) }
                            }
                        }
                    }
                }
            }
        }

        // 8. Latest Postal News & Guides Preview
        if (latestGuides.isNotEmpty()) {
            item(key = "latest_guides_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = strings.latestGuides,
                        color = colors.foreground,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = strings.viewAll,
                        color = colors.primary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onOpenNews() },
                    )
                }
            }

            val homeGuides = latestGuides.take(3)
            if (isWide && homeGuides.size > 1) {
                item(key = "home_guides_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        homeGuides.forEach { guide ->
                            HomeGuidePreviewCard(
                                guide = guide,
                                onClick = { onOpenGuide(guide) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            } else {
                items(homeGuides, key = { "home_guide_${it.slug}" }) { guide ->
                    HomeGuidePreviewCard(
                        guide = guide,
                        onClick = { onOpenGuide(guide) },
                    )
                }
            }
        }

        // 9. Rates CTA Stamp Card
        item(key = "rates_promo") {
            BrutalistCard(cornerRadius = 14.dp, shadowOffset = 3.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PostalStripeBar(type = "airmail", height = 6.dp)
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "How much to post it?",
                                    color = colors.foreground,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Estimate letters, parcels, COD and EMS using offline 2026 Sri Lanka Post tariff tables.",
                                    color = colors.mutedForeground,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            PostmarkStamp(
                                code = currency,
                                label = "TARIFF 2026",
                                subLabel = "RATES",
                                lowerLabel = "SL POST",
                                bottomLabel = "SRI LANKA",
                                size = 68.dp,
                                rotateDegrees = -10f,
                                toneRed = true,
                            )
                        }
                        Button(
                            onClick = { onOpenCalculator("intl", null, null, null) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.primaryForeground,
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Open rates calculator", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item(key = "footer_note") {
            Text(
                text = strings.independentNote,
                color = colors.mutedForeground,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun HomeGuidePreviewCard(
    guide: GuideArticle,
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
            if (!guide.coverImage.isNullOrBlank()) {
                com.toonystank.slpostdirectory.ui.components.RemoteImage(
                    url = guide.coverImage,
                    contentDescription = guide.title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(128.dp),
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val badgeBg = when (guide.category) {
                    "ALERT" -> colors.primary
                    "TARIFF" -> colors.secondary
                    else -> colors.muted
                }
                val badgeFg = when (guide.category) {
                    "ALERT" -> colors.primaryForeground
                    "TARIFF" -> colors.secondaryForeground
                    else -> colors.foreground
                }
                Text(
                    text = guide.category,
                    color = badgeFg,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(badgeBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Text(
                    text = "${guide.date} · ${guide.readingTime} min read",
                    color = colors.mutedForeground,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                )
            }
            Text(
                text = guide.title,
                color = colors.foreground,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = guide.excerpt,
                color = colors.mutedForeground,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            }
        }
    }
}

@Composable
private fun UtilityHeroTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    faceColor: Color,
    lipColor: Color,
    contentColor: Color,
    stripeFrame: String? = null,
    iconPressRotation: Float = 0f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val perf = LocalPerformanceConfig.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val yOffsetState: androidx.compose.runtime.State<androidx.compose.ui.unit.Dp>?
    val iconScaleState: androidx.compose.runtime.State<Float>?
    val iconRotState: androidx.compose.runtime.State<Float>?
    if (perf.animatePressSprings) {
        val isPressed by interactionSource.collectIsPressedAsState()
        yOffsetState = animateDpAsState(
            targetValue = if (isPressed) 3.dp else 0.dp,
            animationSpec = tween(durationMillis = if (isPressed) 55 else 110),
            label = "util3d",
        )
        iconScaleState = animateFloatAsState(
            targetValue = if (isPressed) 1.12f else 1f,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
            label = "utilIconScale",
        )
        iconRotState = animateFloatAsState(
            targetValue = if (isPressed) iconPressRotation else 0f,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = 460f),
            label = "utilIconRot",
        )
    } else {
        yOffsetState = null
        iconScaleState = null
        iconRotState = null
    }

    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .padding(bottom = 4.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = 4.dp)
                .clip(shape)
                .background(lipColor),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (yOffsetState != null) {
                        Modifier.graphicsLayer { translationY = yOffsetState.value.toPx() }
                    } else {
                        Modifier
                    },
                )
                .clip(shape)
                .background(if (stripeFrame != null) Color.Transparent else faceColor),
        ) {
            if (stripeFrame != null) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    PostalStripeBar(type = stripeFrame, height = 140.dp, modifier = Modifier.matchParentSize())
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(faceColor),
                    ) {
                        UtilityTileInner(title, subtitle, icon, contentColor, iconScaleState, iconRotState, 112.dp)
                    }
                }
            } else {
                UtilityTileInner(title, subtitle, icon, contentColor, iconScaleState, iconRotState, 120.dp)
            }
        }
    }
}

@Composable
private fun UtilityTileInner(
    title: String,
    subtitle: String,
    icon: ImageVector,
    contentColor: Color,
    iconScaleState: androidx.compose.runtime.State<Float>?,
    iconRotState: androidx.compose.runtime.State<Float>?,
    minHeight: androidx.compose.ui.unit.Dp,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(contentColor.copy(alpha = 0.15f))
                .then(
                    if (iconScaleState != null || iconRotState != null) {
                        Modifier.graphicsLayer {
                            scaleX = iconScaleState?.value ?: 1f
                            scaleY = iconScaleState?.value ?: 1f
                            rotationZ = iconRotState?.value ?: 0f
                        }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(23.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            color = contentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            color = contentColor.copy(alpha = 0.86f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SecondaryUtilButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .border(BorderStroke(1.dp, colors.border), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = colors.foreground,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DivisionPill(name: String, onClick: () -> Unit) {
    val colors = LocalLankaPostColors.current
    Text(
        text = name,
        color = colors.foreground,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.background)
            .border(1.dp, colors.border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    )
}

/**
 * Shows breaking ALERT banners only when published within the last [maxAgeDays] days
 * (supports both ISO yyyy-MM-dd and RSS pubDate formats).
 */
private fun isRecentBreakingAlert(rawDate: String, maxAgeDays: Long = 7L): Boolean {
    val trimmed = rawDate.trim()
    if (trimmed.isEmpty()) return false
    val formats = listOf(
        "yyyy-MM-dd",
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy",
        "MMM dd, yyyy",
    )
    val parsedMillis = formats.firstNotNullOfOrNull { pattern ->
        runCatching {
            SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = true
                timeZone = TimeZone.getTimeZone("Asia/Colombo")
            }.parse(trimmed)?.time
        }.getOrNull()
    } ?: return false
    val ageMs = System.currentTimeMillis() - parsedMillis
    val maxMs = maxAgeDays * 24L * 60L * 60L * 1000L
    // Allow slight timezone skew up to +1 day in future, expire after maxAgeDays
    return ageMs >= -(24L * 60L * 60L * 1000L) && ageMs <= maxMs
}
