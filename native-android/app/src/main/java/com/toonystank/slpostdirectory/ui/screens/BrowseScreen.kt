package com.toonystank.slpostdirectory.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.AdminApiClient
import com.toonystank.slpostdirectory.data.HolidaysEngine
import com.toonystank.slpostdirectory.data.NearbyOfficeHit
import com.toonystank.slpostdirectory.data.OfficeRepository
import com.toonystank.slpostdirectory.data.OfficeSuggestionHint
import com.toonystank.slpostdirectory.data.PlaceRecord
import com.toonystank.slpostdirectory.data.PlaceRepository
import com.toonystank.slpostdirectory.data.PostOfficeRecord
import com.toonystank.slpostdirectory.data.formatDistanceLabel
import com.toonystank.slpostdirectory.data.formatShortDistance
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.components.StatusDotBadge
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color

private val ALPHABET = ('A'..'Z').map { it.toString() }
private val NON_PHONE_REGEX = Regex("[^0-9+]")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowseScreen(
    officeRepo: OfficeRepository,
    placeRepo: PlaceRepository? = null,
    apiClient: AdminApiClient? = null,
    isLoggedIn: Boolean = false,
    officesLoaded: Boolean,
    placesLoaded: Boolean = false,
    initialQuery: String,
    initialDivision: String?,
    initialOnly24Hour: Boolean = false,
    initialOpenNearMe: Boolean = false,
    onOpenOffice: (PostOfficeRecord) -> Unit,
    onOpenPlace: (PlaceRecord) -> Unit = {},
    onOpenLogin: () -> Unit = {},
    onConsumeInitialFilters: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf(initialQuery) }
    var searchMode by remember { mutableStateOf("name") } // "name" | "division"
    var activeLetter by remember { mutableStateOf<String?>(null) }
    var activeDivision by remember { mutableStateOf(initialDivision) }
    var activeType by remember { mutableStateOf<String?>(null) }
    var deliveryFilter by remember { mutableStateOf<String?>(null) } // "yes" | "no" | null
    var only24Hour by remember { mutableStateOf(initialOnly24Hour) }
    var activeServiceTag by remember { mutableStateOf<String?>(null) }
    var pageLimit by remember { mutableIntStateOf(60) }
    var showFiltersSheet by remember { mutableStateOf(false) }
    var addOfficeDialogOpen by remember { mutableStateOf(false) }

    // 66,533 Villages & Offline GPS Near Me state
    var matchedPlaces by remember { mutableStateOf<List<PlaceRecord>>(emptyList()) }
    var selectedPlaceIndex by remember { mutableIntStateOf(0) }
    var nearMeActive by remember { mutableStateOf(false) }
    var nearMeLoading by remember { mutableStateOf(false) }
    var nearMeHits by remember { mutableStateOf<List<NearbyOfficeHit>>(emptyList()) }

    @SuppressLint("MissingPermission")
    fun triggerNearMeGps() {
        nearMeLoading = true
        scope.launch {
            val best = fetchFreshPhoneLocation(context)
            nearMeLoading = false
            if (best == null) {
                Toast.makeText(context, "Enable GPS / Location to find nearest post offices", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val lat = best.latitude
            val lon = best.longitude
            if (lat < 5.5 || lat > 10.1 || lon < 79.3 || lon > 82.2) {
                Toast.makeText(context, "Current GPS fix appears outside Sri Lanka", Toast.LENGTH_LONG).show()
            }
            val hits = placeRepo?.findNearestOffices(lat, lon, officeRepo.getCachedOfficesSync(), limit = 12)
                ?: emptyList()
            nearMeHits = hits
            nearMeActive = hits.isNotEmpty()
            if (hits.isEmpty()) {
                Toast.makeText(context, "No geocoded Sri Lanka post offices found near GPS fix", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val nearMePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            triggerNearMeGps()
        } else {
            Toast.makeText(context, "Location permission needed for Near Me", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(initialQuery, initialDivision, initialOnly24Hour) {
        if (initialQuery.isNotBlank() || initialDivision != null || initialOnly24Hour) {
            query = initialQuery
            activeDivision = initialDivision
            only24Hour = initialOnly24Hour
            activeLetter = null
            nearMeActive = false
            nearMeHits = emptyList()
            pageLimit = 60
            onConsumeInitialFilters()
        }
    }

    LaunchedEffect(initialOpenNearMe, officesLoaded) {
        if (initialOpenNearMe && officesLoaded) {
            val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (hasFine || hasCoarse) {
                triggerNearMeGps()
            } else {
                nearMePermissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                )
            }
            onConsumeInitialFilters()
        }
    }

    var results by remember { mutableStateOf<List<PostOfficeRecord>>(emptyList()) }
    var totalCount by remember { mutableIntStateOf(0) }
    var officeTopScore by remember { mutableIntStateOf(0) }
    var placeTopScore by remember { mutableIntStateOf(0) }
    var searchSuggestions by remember { mutableStateOf<List<OfficeSuggestionHint>>(emptyList()) }
    var hasSearched by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }

    // Run 4,036-office search asynchronously on Dispatchers.Default (0 main-thread stalls while typing!)
    // Skip debounce on initial mount so navigating from Home never flashes an empty state.
    LaunchedEffect(
        officesLoaded, placesLoaded, query, searchMode, activeLetter, activeDivision, activeType, deliveryFilter, only24Hour, activeServiceTag, pageLimit,
    ) {
        if (!officesLoaded) {
            results = emptyList()
            totalCount = 0
            officeTopScore = 0
            placeTopScore = 0
            searchSuggestions = emptyList()
            hasSearched = false
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        if (hasSearched && query.isNotEmpty()) {
            delay(70)
        }
        val searchRes = officeRepo.searchWithSuggestionsAsync(
            query = query,
            mode = searchMode,
            letter = activeLetter,
            division = activeDivision,
            officeType = activeType,
            deliveryFilter = deliveryFilter,
            only24Hour = only24Hour,
            serviceTag = activeServiceTag,
            limit = pageLimit,
        )
        results = searchRes.offices
        totalCount = searchRes.total
        officeTopScore = searchRes.topScore
        searchSuggestions = searchRes.suggestions
        val qTrim = query.trim()
        if (placeRepo != null && placesLoaded && qTrim.length >= 2 && !qTrim.all { it.isDigit() }) {
            val placeRes = placeRepo.searchPlacesWithScore(qTrim, officeRepo, limit = 6)
            matchedPlaces = placeRes.places
            placeTopScore = placeRes.topScore
            selectedPlaceIndex = 0
        } else {
            matchedPlaces = emptyList()
            placeTopScore = 0
            selectedPlaceIndex = 0
        }
        hasSearched = true
        isSearching = false
    }

    val canShowVillageSpotlight = searchMode == "name" &&
        activeLetter == null &&
        activeType == null &&
        deliveryFilter == null &&
        !only24Hour
    val villageWins = canShowVillageSpotlight &&
        matchedPlaces.isNotEmpty() &&
        (results.isEmpty() || (officeTopScore < 650 && placeTopScore >= 700))

    val activeFilterCount = listOfNotNull(
        activeLetter, activeDivision, activeType, deliveryFilter, if (only24Hour) "24h" else null, activeServiceTag,
    ).size

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val isWide = screenWidth >= 680.dp
    val horizontalPad = ((screenWidth - 960.dp) / 2).coerceAtLeast(16.dp)
    val listState = rememberLazyListState()
    val onCallPhone = remember(context) {
        { phone: String ->
            val firstPhone = phone.split("/", ",").firstOrNull().orEmpty()
            val clean = firstPhone.replace(NON_PHONE_REGEX, "")
            if (clean.isNotBlank()) {
                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))) }
            }
        }
    }
    val onOpenDirections = remember(context) {
        { office: PostOfficeRecord ->
            val uri = if (office.latitude != null && office.longitude != null) {
                Uri.parse("geo:0,0?q=${office.latitude},${office.longitude}(${Uri.encode(office.name)})")
            } else {
                Uri.parse("geo:0,0?q=${Uri.encode("${office.name} Post Office ${office.division} Sri Lanka")}")
            }
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                .onFailure { Toast.makeText(context, "No maps app installed", Toast.LENGTH_SHORT).show() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        // Sticky Search & Controls Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
                .padding(horizontal = horizontalPad, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.card)
                        .border(1.5.dp, colors.frame, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Search, null, tint = colors.mutedForeground, modifier = Modifier.size(18.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = if (searchMode == "division") "Town, village, city or division..." else "Office, village, or postcode...",
                                color = colors.mutedForeground,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = {
                                query = it
                                pageLimit = 60
                            },
                            singleLine = true,
                            textStyle = TextStyle(color = colors.foreground, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                            cursorBrush = SolidColor(colors.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear",
                            tint = colors.mutedForeground,
                            modifier = Modifier.size(16.dp).clickable { query = "" },
                        )
                    }
                }

                // Near Me (GPS) button
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (nearMeActive) colors.secondary else colors.card)
                        .border(1.5.dp, colors.frame, RoundedCornerShape(12.dp))
                        .clickable {
                            if (nearMeActive) {
                                nearMeActive = false
                                nearMeHits = emptyList()
                            } else {
                                val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                if (hasFine || hasCoarse) triggerNearMeGps()
                                else nearMePermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                            }
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MyLocation,
                        contentDescription = "Near Me GPS",
                        tint = if (nearMeActive) colors.secondaryForeground else colors.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }

                // Filters trigger
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (activeFilterCount > 0) colors.secondary else colors.card)
                        .border(1.5.dp, colors.frame, RoundedCornerShape(12.dp))
                        .clickable { showFiltersSheet = true }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FilterList,
                        contentDescription = strings.filters,
                        tint = if (activeFilterCount > 0) colors.secondaryForeground else colors.foreground,
                        modifier = Modifier.size(17.dp),
                    )
                    if (activeFilterCount > 0) {
                        Text(
                            text = "$activeFilterCount",
                            color = colors.secondaryForeground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }

            // Name | Area Mode Toggle + Result Counter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.card)
                        .border(1.5.dp, colors.frame, RoundedCornerShape(8.dp))
                        .padding(2.dp),
                ) {
                    listOf("name" to strings.modeName, "division" to strings.modeArea).forEach { (m, label) ->
                        val active = searchMode == m
                        Text(
                            text = label,
                            color = if (active) colors.background else colors.mutedForeground,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) colors.foreground else colors.card)
                                .clickable { searchMode = m }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val countLabel = when {
                        !hasSearched -> "Searching..."
                        nearMeActive && nearMeHits.isNotEmpty() -> "${nearMeHits.size} nearby"
                        villageWins -> {
                            val activeP = matchedPlaces.getOrElse(selectedPlaceIndex) { matchedPlaces.first() }
                            "${activeP.nearestOffices.size} nearest"
                        }
                        else -> "%,d offices".format(totalCount)
                    }
                    Text(
                        text = countLabel,
                        color = colors.mutedForeground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (activeFilterCount > 0 || query.isNotBlank()) {
                        Text(
                            text = strings.clearAll,
                            color = colors.primary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                query = ""
                                activeLetter = null
                                activeDivision = null
                                activeType = null
                                deliveryFilter = null
                                only24Hour = false
                                activeServiceTag = null
                                pageLimit = 60
                            },
                        )
                    } else if (apiClient != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(colors.secondary.copy(alpha = 0.24f))
                                .border(1.dp, colors.border, RoundedCornerShape(7.dp))
                                .clickable {
                                    if (isLoggedIn) addOfficeDialogOpen = true else onOpenLogin()
                                }
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(Icons.Outlined.Add, null, tint = colors.foreground, modifier = Modifier.size(12.dp))
                            Text("Add Office", color = colors.foreground, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            // Visible Removable Active Filter Chips Row
            if (activeDivision != null || activeType != null || deliveryFilter != null || only24Hour || activeServiceTag != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    activeDivision?.let { div ->
                        RemovableFilterChip("Division: $div") { activeDivision = null }
                    }
                    activeType?.let { t ->
                        RemovableFilterChip(t) { activeType = null }
                    }
                    deliveryFilter?.let { d ->
                        RemovableFilterChip(if (d == "yes") strings.deliveryShort else strings.nonDeliveryShort) { deliveryFilter = null }
                    }
                    if (only24Hour) {
                        RemovableFilterChip("24-Hour Only") { only24Hour = false }
                    }
                    activeServiceTag?.let { s ->
                        RemovableFilterChip("Service: $s") { activeServiceTag = null }
                    }
                }
            }

            // A-Z Quick Jump Strip
            LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                item {
                    val isAll = activeLetter == null
                    Text(
                        text = "All",
                        color = if (isAll) colors.secondaryForeground else colors.foreground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (isAll) colors.secondary else colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(7.dp))
                            .clickable { activeLetter = null }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                items(ALPHABET, key = { it }) { ch ->
                    val active = activeLetter == ch
                    Text(
                        text = ch,
                        color = if (active) colors.secondaryForeground else colors.foreground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (active) colors.secondary else colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(7.dp))
                            .clickable {
                                activeLetter = if (active) null else ch
                                pageLimit = 60
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = colors.border)

        if (query.isNotBlank() && hasSearched && searchSuggestions.isNotEmpty() && !villageWins) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.secondary.copy(alpha = 0.16f))
                    .padding(horizontal = horizontalPad, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                val hintLabel = if (searchSuggestions.first().kind == "did_you_mean") {
                    when (strings.code) {
                        "si" -> "ඔබ අදහස් කළේ:"
                        "ta" -> "நீங்கள் தேடியது:"
                        else -> "Did you mean:"
                    }
                } else {
                    when (strings.code) {
                        "si" -> "මෙයද ගැළපේ:"
                        "ta" -> "இதும் பொருந்தும்:"
                        else -> "Also matching:"
                    }
                }
                Text(
                    text = hintLabel,
                    color = colors.mutedForeground,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                searchSuggestions.forEach { hint ->
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.card)
                            .border(1.5.dp, colors.frame, CircleShape)
                            .clickable {
                                query = hint.term
                                pageLimit = 60
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = hint.term,
                            color = colors.foreground,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (hint.postalCode.isNotBlank()) {
                            Text(
                                text = hint.postalCode,
                                color = colors.mutedForeground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = colors.border)
        }

        if (!officesLoaded || !hasSearched) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("Searching directory...", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
        } else if (nearMeActive && nearMeHits.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.secondary.copy(alpha = 0.25f))
                            .border(1.dp, colors.frame.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.MyLocation, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                            Text("Nearest Post Offices to You (Offline GPS)", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                        Text(
                            "Clear",
                            color = colors.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.clickable { nearMeActive = false; nearMeHits = emptyList() },
                        )
                    }
                }
                items(nearMeHits.withIndex().toList(), key = { it.value.office.slug }) { (idx, hit) ->
                    val effCode = hit.office.postalCode.ifBlank { hit.office.controllingCode }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.card)
                            .border(1.dp, if (idx == 0) colors.primary.copy(alpha = 0.6f) else colors.border, RoundedCornerShape(14.dp))
                            .clickable { onOpenOffice(hit.office) }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (idx == 0) {
                                    Text(
                                        "NEAREST",
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.primary)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    formatDistanceLabel(hit.distanceKm, strings.code),
                                    color = colors.primary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(hit.office.name, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                            Text(
                                listOfNotNull(
                                    hit.office.type,
                                    hit.office.division.takeIf { it.isNotBlank() },
                                    if (hit.office.postalCode.isBlank() && hit.office.controllingName.isNotBlank()) {
                                        "via ${hit.office.controllingName} ${hit.office.controllingCode}"
                                    } else {
                                        null
                                    },
                                ).joinToString(" · "),
                                color = colors.mutedForeground,
                                fontSize = 12.sp,
                            )
                        }
                        if (effCode.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.muted)
                                    .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Postal Code", effCode))
                                        Toast.makeText(context, "Copied $effCode", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    effCode,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.5.sp,
                                )
                                Icon(Icons.Outlined.ContentCopy, null, tint = colors.mutedForeground, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
            }
        } else if (villageWins && !isSearching) {
            val activePlace = matchedPlaces.getOrElse(selectedPlaceIndex) { matchedPlaces.first() }
            val (primaryNearest, effectiveCode, viaName) = activePlace.resolveEffectivePrimary()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Concept A: Unified Stamp Spotlight Village Card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.card)
                            .border(2.dp, colors.frame, RoundedCornerShape(16.dp)),
                    ) {
                        PostalStripeBar(type = "airmail", height = 6.dp)
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                FlowRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.secondary)
                                            .border(1.dp, colors.frame, CircleShape)
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Outlined.LocationOn, null, tint = colors.secondaryForeground, modifier = Modifier.size(12.dp))
                                        Text(
                                            activePlace.placeType.replace("_", " "),
                                            color = colors.secondaryForeground,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                    Text(
                                        listOf(activePlace.dsDivision, activePlace.district, activePlace.province)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · "),
                                        color = colors.mutedForeground,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (activePlace.gnCode.isNotBlank()) {
                                        Text(
                                            "GN ${activePlace.gnCode}",
                                            color = colors.mutedForeground,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(colors.muted)
                                                .border(1.dp, colors.border, RoundedCornerShape(5.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.background)
                                        .border(1.dp, colors.frame.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                        .clickable { onOpenPlace(activePlace) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        "Details",
                                        color = colors.foreground,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForward,
                                        null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                            Text(activePlace.name, fontSize = 21.sp, fontWeight = FontWeight.Black)
                            val trilingual = listOf(activePlace.nameSi, activePlace.nameTa).filter { it.isNotBlank() }.joinToString(" · ")
                            if (trilingual.isNotBlank()) {
                                Text(trilingual, color = colors.mutedForeground, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                "No direct post office in ${activePlace.name} — Showing the nearest Sri Lanka Post offices",
                                color = colors.mutedForeground,
                                fontSize = 12.sp,
                            )

                            if (primaryNearest != null && primaryNearest.office != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.secondary.copy(alpha = 0.22f))
                                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                        .clickable { onOpenOffice(primaryNearest.office) }
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (viaName != null) "NEAREST · VIA ${viaName.uppercase()}" else "NEAREST DELIVERY POSTAL CODE",
                                            color = colors.statusOpen,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        Text(primaryNearest.office.name, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                        Text(
                                            formatDistanceLabel(primaryNearest.distanceKm, strings.code),
                                            color = colors.mutedForeground,
                                            fontSize = 11.5.sp,
                                        )
                                    }
                                    if (effectiveCode.isNotBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(colors.card)
                                                .border(1.5.dp, colors.frame, RoundedCornerShape(8.dp))
                                                .clickable {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cm.setPrimaryClip(ClipData.newPlainText("Postal Code", effectiveCode))
                                                    Toast.makeText(context, "Copied $effectiveCode", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Text(effectiveCode, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 16.sp)
                                            Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }

                            if (matchedPlaces.size > 1) {
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(
                                        "ALSO IN OTHER DISTRICTS:",
                                        color = colors.mutedForeground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        matchedPlaces.forEachIndexed { idx, alt ->
                                            if (idx != selectedPlaceIndex) {
                                                val (_, altCode, _) = alt.resolveEffectivePrimary()
                                                Row(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(colors.muted)
                                                        .border(1.dp, colors.border, CircleShape)
                                                        .clickable { selectedPlaceIndex = idx }
                                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                ) {
                                                    Text(
                                                        text = "${alt.name} (${listOf(alt.district, alt.dsDivision).filter { it.isNotBlank() }.joinToString(" · ")})",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    if (altCode.isNotBlank()) {
                                                        Text(
                                                            text = altCode,
                                                            color = colors.mutedForeground,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Outlined.Info, null, tint = colors.mutedForeground, modifier = Modifier.size(13.dp))
                                Text(
                                    "Distances are straight-line estimates. Official Sri Lanka Post delivery beats may differ — confirm with the local postmaster.",
                                    color = colors.mutedForeground,
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                )
                            }
                        }
                    }
                }

                items(activePlace.nearestOffices.mapNotNull { n -> n.office?.let { n to it } }, key = { it.second.slug }) { (hit, office) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                            .clickable { onOpenOffice(office) }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (hit.isNearest) {
                                    Text(
                                        "NEAREST",
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.primary)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                                if (hit.isNearestDelivery) {
                                    Text(
                                        "Nearest Delivery PO",
                                        color = Color(0xFF166534),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFFDCFCE7))
                                            .border(1.dp, Color(0xFF86EFAC), CircleShape)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                                if (hit.isNearestMain) {
                                    Text(
                                        "Nearest Main PO",
                                        color = Color(0xFF92400E),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFFFEF3C7))
                                            .border(1.dp, Color(0xFFFCD34D), CircleShape)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    formatDistanceLabel(hit.distanceKm, strings.code),
                                    color = colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                )
                            }
                            Text(office.name, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.padding(top = 3.dp))
                            Text(
                                listOfNotNull(
                                    office.type,
                                    office.division.takeIf { it.isNotBlank() },
                                    if (office.controllingName.isNotBlank()) "via ${office.controllingName} ${office.controllingCode}" else null,
                                ).joinToString(" · "),
                                color = colors.mutedForeground,
                                fontSize = 11.5.sp,
                            )
                        }
                        val displayCode = office.postalCode.ifBlank { office.controllingCode }
                        if (displayCode.isNotBlank()) {
                            Text(
                                displayCode,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.muted)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        } else if (results.isEmpty() && !isSearching) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Nothing in the mailbag", color = colors.foreground, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "No post office matches that filter. Try clearing your search or filters.",
                        color = colors.mutedForeground,
                        fontSize = 13.sp,
                    )
                    Button(
                        onClick = {
                            query = ""
                            activeLetter = null
                            activeDivision = null
                            activeType = null
                            deliveryFilter = null
                            only24Hour = false
                            activeServiceTag = null
                            nearMeActive = false
                            pageLimit = 60
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Reset All Filters", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (isWide) 12.dp else 10.dp),
            ) {
                // When searching a name that matches both offices AND villages (e.g. "Bowala"), show a tappable village banner
                if (matchedPlaces.isNotEmpty() && query.trim().length >= 2) {
                    item(key = "village_banner") {
                        val topPlace = matchedPlaces.first()
                        val (nearestHit, effCode, viaName) = topPlace.resolveEffectivePrimary()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.card)
                                .border(1.5.dp, colors.frame, RoundedCornerShape(14.dp)),
                        ) {
                            PostalStripeBar(type = "airmail", height = 4.dp)
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenPlace(topPlace) },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(colors.secondary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Outlined.LocationOn, null, tint = colors.secondaryForeground, modifier = Modifier.size(18.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = topPlace.placeType.replace("_", " "),
                                                color = colors.secondaryForeground,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.secondary.copy(alpha = 0.7f))
                                                    .padding(horizontal = 6.dp, vertical = 1.5.dp),
                                            )
                                            Text(
                                                text = "${topPlace.name} · ${topPlace.district}",
                                                color = colors.foreground,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (nearestHit?.office != null) {
                                            val suffix = if (viaName != null) " (via $viaName)" else ""
                                            Text(
                                                text = "Nearest PO: ${nearestHit.office.name} · ${formatShortDistance(nearestHit.distanceKm)}$suffix",
                                                color = colors.mutedForeground,
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (effCode.isNotBlank()) {
                                        Text(
                                            text = effCode,
                                            color = colors.foreground,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.muted)
                                                .padding(horizontal = 7.dp, vertical = 4.dp),
                                        )
                                    }
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                }

                                if (matchedPlaces.size > 1) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        matchedPlaces.drop(1).take(3).forEach { alt ->
                                            Text(
                                                text = "${alt.name} (${alt.district.ifBlank { alt.dsDivision }})",
                                                color = colors.foreground,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.muted)
                                                    .border(1.dp, colors.border, CircleShape)
                                                    .clickable { onOpenPlace(alt) }
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (isWide) {
                    val rows = results.chunked(2)
                    items(rows, key = { pair -> pair.joinToString("_") { it.id } }, contentType = { "office_card_row" }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            pair.forEach { office ->
                                Box(modifier = Modifier.weight(1f)) {
                                    PostOfficeCardItem(
                                        office = office,
                                        officeRepo = officeRepo,
                                        onOpenOffice = onOpenOffice,
                                        onCallPhone = onCallPhone,
                                        onDirections = { onOpenDirections(office) },
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    items(results, key = { it.id }, contentType = { "office_card" }) { office ->
                        PostOfficeCardItem(
                            office = office,
                            officeRepo = officeRepo,
                            onOpenOffice = onOpenOffice,
                            onCallPhone = onCallPhone,
                            onDirections = { onOpenDirections(office) },
                        )
                    }
                }

                if (results.size < totalCount) {
                    item(key = "load_more") {
                        Button(
                            onClick = { pageLimit += 60 },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.card,
                                contentColor = colors.foreground,
                            ),
                            border = BorderStroke(1.5.dp, colors.frame),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        ) {
                            Text("Load more (${results.size} of $totalCount)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showFiltersSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFiltersSheet = false },
            sheetState = sheetState,
            containerColor = colors.background,
            contentColor = colors.foreground,
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Filter offices", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = strings.clearAll,
                            color = colors.primary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                activeDivision = null
                                activeType = null
                                deliveryFilter = null
                                only24Hour = false
                                activeServiceTag = null
                            },
                        )
                    }
                }
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("24-Hour Post Offices Only", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = colors.foreground)
                            Text("Colombo GPO, Kandy, Galle & 24h counters", fontSize = 11.sp, color = colors.mutedForeground)
                        }
                        Switch(checked = only24Hour, onCheckedChange = { only24Hour = it })
                    }
                }
                val availableServices = officeRepo.getServices()
                if (availableServices.isNotEmpty()) {
                    item {
                        Text("SERVICES OFFERED", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableServices.forEach { svc ->
                                val sel = activeServiceTag == svc
                                Text(
                                    text = svc,
                                    color = if (sel) colors.secondaryForeground else colors.foreground,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (sel) colors.secondary else colors.card)
                                        .border(1.dp, colors.border, CircleShape)
                                        .clickable { activeServiceTag = if (sel) null else svc }
                                        .padding(horizontal = 11.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
                item {
                    Text("DELIVERY STATUS", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(null to "All", "yes" to strings.deliveryShort, "no" to strings.nonDeliveryShort).forEach { (v, lbl) ->
                            val sel = deliveryFilter == v
                            Text(
                                text = lbl,
                                color = if (sel) colors.secondaryForeground else colors.foreground,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) colors.secondary else colors.card)
                                    .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                    .clickable { deliveryFilter = v }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
                item {
                    Text("OFFICE TYPE", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        officeRepo.getTypes().forEach { type ->
                            val sel = activeType == type
                            Text(
                                text = type,
                                color = if (sel) colors.background else colors.foreground,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) colors.foreground else colors.card)
                                    .border(1.dp, colors.border, CircleShape)
                                    .clickable { activeType = if (sel) null else type }
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                item {
                    Text("POSTAL DIVISION", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        officeRepo.getDivisions().forEach { div ->
                            val sel = activeDivision == div
                            Text(
                                text = div,
                                color = if (sel) colors.background else colors.foreground,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) colors.foreground else colors.card)
                                    .border(1.dp, colors.border, CircleShape)
                                    .clickable { activeDivision = if (sel) null else div }
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                item {
                    Button(
                        onClick = { showFiltersSheet = false },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Show %,d results".format(totalCount), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (addOfficeDialogOpen && apiClient != null) {
        var newName by remember { mutableStateOf("") }
        var newCode by remember { mutableStateOf("") }
        var newDiv by remember { mutableStateOf("") }
        var newPhone by remember { mutableStateOf("") }
        var newHours by remember { mutableStateOf("") }
        var newNote by remember { mutableStateOf("") }
        var submitting by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { addOfficeDialogOpen = false },
            title = { Text("Suggest New Post Office", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Office Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newCode, onValueChange = { newCode = it }, label = { Text("Postal Code (5 digits)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newDiv, onValueChange = { newDiv = it }, label = { Text("Postal Division / District") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newPhone, onValueChange = { newPhone = it }, label = { Text("Telephone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newHours, onValueChange = { newHours = it }, label = { Text("Operating Hours") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newNote, onValueChange = { newNote = it }, label = { Text("Notes / Source") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    enabled = !submitting && newName.isNotBlank(),
                    onClick = {
                        submitting = true
                        scope.launch {
                            apiClient.submitSuggestion(
                                type = "ADD",
                                name = newName,
                                postalCode = newCode,
                                reason = newNote.ifBlank { "Community submission via Android" },
                                extraFields = mapOf(
                                    "Postal Division" to newDiv,
                                    "Telephone" to newPhone,
                                    "Operating Hours" to newHours,
                                ),
                            ).onSuccess { msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                addOfficeDialogOpen = false
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Submission failed", Toast.LENGTH_LONG).show()
                            }
                            submitting = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = Color.White),
                ) { Text(if (submitting) "Sending..." else "Submit for Review", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { addOfficeDialogOpen = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun RemovableFilterChip(label: String, onRemove: () -> Unit) {
    val colors = LocalLankaPostColors.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.primary.copy(alpha = 0.12f))
            .border(1.dp, colors.primary.copy(alpha = 0.35f), CircleShape)
            .clickable(onClick = onRemove)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, color = colors.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Icon(Icons.Outlined.Close, "Remove", tint = colors.primary, modifier = Modifier.size(12.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostOfficeCardItem(
    office: PostOfficeRecord,
    officeRepo: OfficeRepository,
    onOpenOffice: (PostOfficeRecord) -> Unit,
    onCallPhone: (String) -> Unit,
    onDirections: (() -> Unit)? = null,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var copied by remember { mutableStateOf(false) }
    var subsExpanded by remember { mutableStateOf(false) }
    var showAllSubs by remember { mutableStateOf(false) }

    if (copied) {
        LaunchedEffect(Unit) {
            delay(1600)
            copied = false
        }
    }

    val statusRes = remember(office.id, strings.code) {
        HolidaysEngine.getOfficeStatus(office, strings.code)
    }
    val statusLabel = when (statusRes.status) {
        "open" -> if (office.is24Hour) strings.statusOpen24h else strings.statusOpen
        "counter-only" -> strings.statusCounterOnly
        "holiday" -> strings.statusHoliday
        else -> strings.statusClosed
    }
    val (isDeliveryYes, isDeliveryNo) = remember(office.delivery) {
        val del = office.delivery.trim()
        val yes = del.startsWith("yes", ignoreCase = true) || del.startsWith("delivery", ignoreCase = true)
        val no = del.startsWith("no", ignoreCase = true) || del.startsWith("non", ignoreCase = true)
        yes to no
    }
    val metaLine = remember(office.id) {
        listOf(
            if (office.grade.isNotBlank()) "${office.type} · ${office.grade}" else office.type,
            office.division,
        ).filter { it.isNotBlank() }.joinToString(" · ")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .clickable { onOpenOffice(office) },
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = office.name,
                            color = colors.foreground,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (office.shortCode.isNotBlank()) {
                            Text(
                                text = office.shortCode,
                                color = colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(colors.muted)
                                    .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }

                    if (metaLine.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = metaLine,
                            color = colors.mutedForeground,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatusDotBadge(status = statusRes.status, label = statusLabel)
                        if (isDeliveryYes) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.muted.copy(alpha = 0.7f))
                                    .border(1.dp, colors.border, CircleShape)
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Outlined.CheckCircle, null, tint = colors.mutedForeground, modifier = Modifier.size(11.dp))
                                Text(strings.deliveryShort, color = colors.foreground, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        } else if (isDeliveryNo) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.secondary.copy(alpha = 0.16f))
                                    .border(1.dp, colors.secondary.copy(alpha = 0.45f), CircleShape)
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Outlined.HighlightOff, null, tint = colors.mutedForeground, modifier = Modifier.size(11.dp))
                                Text(strings.nonDeliveryShort, color = colors.foreground, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }

                // Dashed Copyable Postcode Badge
                if (office.postalCode.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (copied) colors.secondary.copy(alpha = 0.24f) else colors.background)
                            .border(1.5.dp, if (copied) colors.secondary else colors.frame.copy(alpha = 0.65f), RoundedCornerShape(7.dp))
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Postal Code", office.postalCode))
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                copied = true
                                Toast.makeText(context, "${strings.copied}: ${office.postalCode}", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = office.postalCode,
                            color = colors.foreground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Icon(
                            imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            contentDescription = strings.copyCode,
                            tint = if (copied) colors.foreground else colors.mutedForeground,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }

            // Controlling Office & RMSC Strip (stacked cleanly when both exist so long TPO hubs never crush Controlling Office)
            if (office.controllingName.isNotBlank() || office.rmsc.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.muted.copy(alpha = 0.55f))
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (office.controllingName.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    officeRepo.getBySlug(office.controllingSlug)?.let(onOpenOffice)
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Outlined.AccountBalance, null, tint = colors.primary, modifier = Modifier.size(13.dp))
                            Text(
                                text = "${strings.controlledBy}:",
                                color = colors.mutedForeground,
                                fontSize = 11.sp,
                            )
                            Text(
                                text = office.controllingName,
                                color = colors.foreground,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (office.controllingShortCode.isNotBlank()) {
                                Text(
                                    text = office.controllingShortCode,
                                    color = colors.foreground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(colors.card)
                                        .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                            if (office.controllingCode.isNotBlank()) {
                                Text(
                                    text = office.controllingCode,
                                    color = colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    if (office.rmsc.isNotBlank()) {
                        Text(
                            text = "RMSC: ${office.rmsc}",
                            color = if (office.controllingName.isNotBlank()) colors.mutedForeground else colors.foreground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = if (office.controllingName.isNotBlank()) 10.sp else 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Expandable Sub-Offices Drawer
            if (office.controlledOffices.isNotEmpty()) {
                val subUnit = if (office.controlledOffices.size == 1) strings.controlsSubSingular else strings.controlsSubs
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .clickable { subsExpanded = !subsExpanded }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (subsExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = colors.mutedForeground,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "${office.controlledOffices.size} $subUnit",
                        color = colors.mutedForeground,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (subsExpanded) {
                    val visibleSubs = if (showAllSubs) office.controlledOffices else office.controlledOffices.take(10)
                    Column(
                        modifier = Modifier
                            .padding(start = 6.dp, top = 4.dp)
                            .border(BorderStroke(0.dp, colors.background))
                            .padding(start = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        visibleSubs.forEach { sub ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { officeRepo.getBySlug(sub.slug)?.let(onOpenOffice) }
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(sub.name, color = colors.foreground, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                    if (sub.shortCode.isNotBlank()) {
                                        Text(
                                            sub.shortCode,
                                            color = colors.mutedForeground,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Text(
                                    sub.postalCode.ifBlank { "—" },
                                    color = colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        if (!showAllSubs && office.controlledOffices.size > 10) {
                            Text(
                                text = "+ ${office.controlledOffices.size - 10} more sub-offices",
                                color = colors.primary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { showAllSubs = true }
                                    .padding(vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }

        // Quick Action Bar
        HorizontalDivider(thickness = 1.dp, color = colors.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.muted.copy(alpha = 0.25f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (office.phone.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onCallPhone(office.phone) }
                        .padding(vertical = 9.dp, horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Phone, null, tint = colors.primary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = office.phone.split("/").first().trim(),
                        color = colors.foreground,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(modifier = Modifier.width(1.dp).height(34.dp).background(colors.border))
            }
            if (onDirections != null) {
                Row(
                    modifier = Modifier
                        .weight(0.95f)
                        .clickable(onClick = onDirections)
                        .padding(vertical = 9.dp, horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Directions, null, tint = colors.primary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.directions, color = colors.foreground, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Box(modifier = Modifier.width(1.dp).height(34.dp).background(colors.border))
            }
            Row(
                modifier = Modifier
                    .weight(0.85f)
                    .clickable { onOpenOffice(office) }
                    .padding(vertical = 9.dp, horizontal = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(strings.details, color = colors.foreground, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.mutedForeground, modifier = Modifier.size(15.dp))
            }
        }
    }
}
