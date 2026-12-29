package com.toonystank.slpostdirectory.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.toonystank.slpostdirectory.data.AdminApiClient
import com.toonystank.slpostdirectory.data.AdminEditFieldDto
import com.toonystank.slpostdirectory.data.AdminEditRequestDto
import com.toonystank.slpostdirectory.data.AdminOfficeRowDto
import com.toonystank.slpostdirectory.data.AdminPhotoDto
import com.toonystank.slpostdirectory.data.AdminPlaceRowDto
import com.toonystank.slpostdirectory.data.AdminQueueResponseDto
import com.toonystank.slpostdirectory.data.AdminSummaryResponseDto
import com.toonystank.slpostdirectory.data.AuthSessionState
import com.toonystank.slpostdirectory.data.OfficeRepository
import com.toonystank.slpostdirectory.data.SiteSettingsDto
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.components.RemoteImage
import com.toonystank.slpostdirectory.ui.components.StampMark
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import kotlin.coroutines.resume

internal val DeskEspresso = Color(0xFF1E1915)
internal val DeskEspressoRaised = Color(0xFF2B241E)
internal val DeskEspressoBorder = Color(0xFF3E342C)
internal val DeskGold = Color(0xFFF5B700)
internal val DeskCrimson = Color(0xFFB4161B)

internal enum class AdminSection(val label: String) {
    DESK("Mission Control"),
    OFFICES("Offices & GPS"),
    PLACES("Places Manager"),
    QUEUE("Moderation Queue"),
    NEWSROOM("Newsroom"),
    VARIABLES("Site Variables"),
    USERS("Users & Access"),
    ACTIVITY("Audit Log"),
    SYSTEM("System & Backups"),
}

internal val KNOWN_OFFICE_SERVICES = listOf(
    "Speed Post",
    "EMS",
    "COD",
    "Registered Post",
    "Western Union",
    "Bill Payments",
    "Telemail",
    "24-Hour Counter",
    "Philatelic Bureau",
    "Savings Bank",
)

@SuppressLint("MissingPermission")
internal suspend fun fetchFreshPhoneLocation(context: Context): Location? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val activeProvider = when {
        runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) -> LocationManager.GPS_PROVIDER
        runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) -> LocationManager.NETWORK_PROVIDER
        else -> null
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && activeProvider != null) {
        val fresh = withTimeoutOrNull(4500L) {
            suspendCancellableCoroutine<Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                runCatching {
                    lm.getCurrentLocation(activeProvider, signal, context.mainExecutor) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        if (fresh != null) return fresh
    }

    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
    var best: Location? = null
    for (p in providers) {
        val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
        if (best == null || loc.accuracy < best.accuracy) best = loc
    }
    return best
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminDashboardScreen(
    session: AuthSessionState,
    apiClient: AdminApiClient,
    officeRepo: OfficeRepository? = null,
    themeMode: String = "system",
    onToggleTheme: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onExitToPublic: () -> Unit = {},
    onSignOut: () -> Unit = {},
) {
    val colors = LocalLankaPostColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isAdminPlus = session.isAdmin
    val isSuperAdmin = session.isSuperAdmin
    val roleLabel = (session.user?.role ?: "STAFF").replace("_", " ")
    val firstName = session.user?.name?.trim()?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "Staff"

    var section by remember { mutableStateOf(AdminSection.DESK) }
    var moreSheetOpen by remember { mutableStateOf(false) }
    var commandPaletteOpen by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }

    var summary by remember { mutableStateOf(AdminSummaryResponseDto()) }
    var queue by remember { mutableStateOf(AdminQueueResponseDto()) }
    var allPhotos by remember { mutableStateOf<List<AdminPhotoDto>>(emptyList()) }
    var siteSettings by remember { mutableStateOf(SiteSettingsDto()) }

    // Queue sub-tab + filters
    var queueSubTab by remember { mutableStateOf("edits") } // edits | photos | reviews
    var editStatusFilter by remember { mutableStateOf("ALL") } // ALL | PENDING | MORE_INFO
    var photoStatusFilter by remember { mutableStateOf("PENDING") } // PENDING | ALL
    var noteActionTarget by remember { mutableStateOf<Pair<AdminEditRequestDto, String>?>(null) }
    var moderatorNoteDraft by remember { mutableStateOf("") }
    var previewPhoto by remember { mutableStateOf<AdminPhotoDto?>(null) }

    // Offices state
    var officeQuery by remember { mutableStateOf("") }
    var officeFilter by remember { mutableStateOf("approx_gps") } // approx_gps | all | no_gps | no_hours | has_services
    var officePage by remember { mutableIntStateOf(1) }
    var offices by remember { mutableStateOf<List<AdminOfficeRowDto>>(emptyList()) }
    var officesTotal by remember { mutableIntStateOf(0) }
    var officesLoading by remember { mutableStateOf(false) }

    // Office modals
    var addOfficeOpen by remember { mutableStateOf(false) }
    var editingOfficeId by remember { mutableStateOf<String?>(null) }
    var deleteOfficeTarget by remember { mutableStateOf<AdminOfficeRowDto?>(null) }

    // GPS pin confirmation flow
    var pendingPinRequestOffice by remember { mutableStateOf<AdminOfficeRowDto?>(null) }
    var gpsConfirmData by remember { mutableStateOf<Pair<AdminOfficeRowDto, Location>?>(null) }
    var capturingGpsForOfficeId by remember { mutableStateOf<String?>(null) }

    // Places state
    var placeQuery by remember { mutableStateOf("") }
    var placeFilter by remember { mutableStateOf("all") } // all | indexable | missing_script
    var placePage by remember { mutableIntStateOf(1) }
    var places by remember { mutableStateOf<List<AdminPlaceRowDto>>(emptyList()) }
    var placesTotal by remember { mutableIntStateOf(0) }
    var placesLoading by remember { mutableStateOf(false) }
    var editingPlace by remember { mutableStateOf<AdminPlaceRowDto?>(null) }

    // Newsroom quick open composer trigger
    var openNewDispatchRequest by remember { mutableStateOf(false) }

    val stats = summary.stats

    suspend fun loadCoreData() {
        loading = true
        apiClient.getAdminSummaryFull().onSuccess { summary = it }
        apiClient.getAdminQueue().onSuccess { queue = it }
        if (isSuperAdmin) {
            apiClient.getSiteSettings().onSuccess { siteSettings = it }
        }
        loading = false
    }

    suspend fun loadOffices() {
        officesLoading = true
        apiClient.searchAdminOffices(
            query = officeQuery,
            filter = officeFilter,
            page = officePage,
            limit = 25,
        ).onSuccess { (list, tot) ->
            offices = list
            officesTotal = tot
        }
        officesLoading = false
    }

    suspend fun loadPlaces() {
        placesLoading = true
        apiClient.searchAdminPlaces(
            query = placeQuery,
            indexableOnly = placeFilter == "indexable",
            missingScript = placeFilter == "missing_script",
            page = placePage,
        ).onSuccess { (list, tot) ->
            places = list
            placesTotal = tot
        }
        placesLoading = false
    }

    fun captureGpsForOffice(office: AdminOfficeRowDto) {
        capturingGpsForOfficeId = office.id
        scope.launch {
            val loc = fetchFreshPhoneLocation(context)
            capturingGpsForOfficeId = null
            if (loc == null) {
                Toast.makeText(context, "Unable to read GPS fix. Enable Location & try again.", Toast.LENGTH_LONG).show()
                return@launch
            }
            if (loc.latitude < 5.5 || loc.latitude > 10.1 || loc.longitude < 79.3 || loc.longitude > 82.2) {
                Toast.makeText(
                    context,
                    "GPS (${"%.4f".format(loc.latitude)}, ${"%.4f".format(loc.longitude)}) is outside Sri Lanka.",
                    Toast.LENGTH_LONG,
                ).show()
                return@launch
            }
            gpsConfirmData = office to loc
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val target = pendingPinRequestOffice
        pendingPinRequestOffice = null
        if (granted && target != null) {
            captureGpsForOffice(target)
        } else {
            Toast.makeText(context, "Location permission is required to pin GPS.", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestPinOffice(office: AdminOfficeRowDto) {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            captureGpsForOffice(office)
        } else {
            pendingPinRequestOffice = office
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            )
        }
    }

    LaunchedEffect(Unit) {
        loadCoreData()
    }

    LaunchedEffect(section, officeQuery, officeFilter, officePage) {
        if (section == AdminSection.OFFICES) {
            delay(180)
            loadOffices()
        }
    }

    LaunchedEffect(section, placeQuery, placeFilter, placePage) {
        if (section == AdminSection.PLACES) {
            delay(180)
            loadPlaces()
        }
    }

    LaunchedEffect(section, queueSubTab, photoStatusFilter) {
        if (section == AdminSection.QUEUE && queueSubTab == "photos") {
            apiClient.getAdminPhotos(
                status = if (photoStatusFilter == "PENDING") "PENDING" else null,
            ).onSuccess { allPhotos = it }
        }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            // Dedicated Dark Mission Control Header (matches Web AdminShell.tsx)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DeskEspresso)
                    .statusBarsPadding(),
            ) {
                PostalStripeBar(type = "airmail", height = 4.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(DeskEspressoRaised)
                            .border(1.dp, DeskEspressoBorder, RoundedCornerShape(10.dp))
                            .clickable(onClick = onExitToPublic),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowBack,
                            contentDescription = "Exit Mission Control",
                            tint = Color(0xFFEBE2D3),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    StampMark(size = 30.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = section.label,
                            color = Color.White,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = roleLabel,
                            color = DeskGold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                    }
                    // Command Palette button
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(DeskEspressoRaised)
                            .border(1.dp, DeskEspressoBorder, RoundedCornerShape(10.dp))
                            .clickable { commandPaletteOpen = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Command Palette",
                            tint = Color(0xFFEBE2D3),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    // Dark-toned Theme Toggle (matches fixed Web tone="dark")
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(DeskEspressoRaised)
                            .border(1.dp, DeskEspressoBorder, CircleShape)
                            .clickable(onClick = onToggleTheme),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (colors.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "Toggle Theme",
                            tint = DeskGold,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        },
        bottomBar = {
            // Dedicated 5-Tab Admin Bottom Bar (matches Web Screenshot 4!)
            AdminBottomNavBar(
                activeSection = section,
                queueCount = stats.totalQueue,
                onSelect = { target ->
                    if (target == null) {
                        moreSheetOpen = true
                    } else {
                        section = target
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(colors.background),
        ) {
            when (section) {
                AdminSection.DESK -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Pill Badge + Welcome Back + Action Pills (Web Screenshot 4!)
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.primary.copy(alpha = 0.09f))
                                            .border(1.dp, colors.primary.copy(alpha = 0.25f), CircleShape)
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(
                                            text = "POSTAL CONTROL DESK · $roleLabel",
                                            color = colors.primary,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp,
                                        )
                                    }
                                    IconButton(
                                        onClick = { scope.launch { loadCoreData() } },
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            Icons.Outlined.Refresh,
                                            contentDescription = "Refresh",
                                            tint = colors.mutedForeground,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                Text(
                                    text = "Welcome back, $firstName",
                                    color = colors.foreground,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.5).sp,
                                )
                                Text(
                                    text = "Live network coverage, pending moderation triage, and directory health.",
                                    color = colors.mutedForeground,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                )

                                // Quick Action Pills (exact Web layout!)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    // 1. Pin GPS (N) — white bordered pill
                                    Surface(
                                        onClick = {
                                            officeFilter = "approx_gps"
                                            officePage = 1
                                            section = AdminSection.OFFICES
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.card,
                                        border = BorderStroke(1.dp, colors.border),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(Icons.Outlined.MyLocation, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = "Pin GPS (${stats.needsPinCount})",
                                                color = colors.foreground,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }

                                    // 2. New Dispatch — red filled pill
                                    Surface(
                                        onClick = {
                                            openNewDispatchRequest = true
                                            section = AdminSection.NEWSROOM
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = DeskCrimson,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(Icons.Outlined.Description, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = "New Dispatch",
                                                color = Color.White,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }

                                    // 3. Add Office — gold filled pill (Admin+)
                                    if (isAdminPlus) {
                                        Surface(
                                            onClick = { addOfficeOpen = true },
                                            shape = RoundedCornerShape(12.dp),
                                            color = DeskGold,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(Icons.Outlined.Add, null, tint = Color(0xFF1A1714), modifier = Modifier.size(16.dp))
                                                Text(
                                                    text = "Add Office",
                                                    color = Color(0xFF1A1714),
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (loading && stats.totalOffices == 0) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = colors.primary, modifier = Modifier.size(28.dp))
                                }
                            }
                        }

                        // Full-Width Web-Style KPI Card 1: Post Offices & GPS
                        item {
                            MissionControlKpiCard(
                                title = "Post Offices & GPS",
                                icon = Icons.Outlined.Business,
                                iconTint = colors.primary,
                                iconBg = colors.primary.copy(alpha = 0.10f),
                                onClick = { section = AdminSection.OFFICES },
                            ) {
                                Text(
                                    text = "%,d".format(stats.totalOffices),
                                    color = colors.foreground,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${"%.1f".format(stats.gpsPct * 100f)}% GPS pinned",
                                        color = colors.statusOpen,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "${stats.needsPinCount} left",
                                        color = colors.mutedForeground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.5.sp,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { stats.gpsPct.coerceIn(0f, 1f) },
                                    color = colors.statusOpen,
                                    trackColor = colors.muted,
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                                )
                            }
                        }

                        // Full-Width Web-Style KPI Card 2: Villages & Localities
                        item {
                            MissionControlKpiCard(
                                title = "Villages & Localities",
                                icon = Icons.Outlined.LocationOn,
                                iconTint = Color(0xFFB48200),
                                iconBg = DeskGold.copy(alpha = 0.18f),
                                onClick = { section = AdminSection.PLACES },
                            ) {
                                Text(
                                    text = "%,d".format(stats.totalPlaces),
                                    color = colors.foreground,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "%,d Tier-1 indexed hubs".format(stats.indexablePlaces),
                                    color = colors.mutedForeground,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Open Places Manager →",
                                    color = colors.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        // Full-Width Web-Style KPI Card 3: Moderation Queue
                        item {
                            MissionControlKpiCard(
                                title = "Moderation Queue",
                                icon = Icons.Outlined.Shield,
                                iconTint = colors.primary,
                                iconBg = colors.primary.copy(alpha = 0.10f),
                                onClick = { section = AdminSection.QUEUE },
                            ) {
                                Text(
                                    text = "${stats.totalQueue}",
                                    color = colors.primary,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        "${stats.pendingEdits} edits",
                                        "${stats.pendingPhotos} photos",
                                        "${stats.pendingReviews} reviews",
                                    ).forEach { chip ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.muted)
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                text = chip,
                                                color = colors.mutedForeground,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Full-Width Web-Style KPI Card 4: Accounts & Newsroom
                        item {
                            MissionControlKpiCard(
                                title = "Accounts & Sessions",
                                icon = Icons.Outlined.Group,
                                iconTint = colors.statusOpen,
                                iconBg = colors.statusOpen.copy(alpha = 0.12f),
                                onClick = { if (isSuperAdmin) section = AdminSection.USERS else section = AdminSection.NEWSROOM },
                            ) {
                                Text(
                                    text = "${stats.totalUsers}",
                                    color = colors.foreground,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = "${stats.twoFactorAdoptionPct}% 2FA enabled · ${stats.activeSessionsCount} active sessions · ${stats.publishedNews} published dispatches",
                                    color = colors.mutedForeground,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                )
                            }
                        }

                        // Priority Triage List
                        item {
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
                                    Text("Priority Triage", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = colors.foreground)
                                    Text(
                                        text = "Open Queue →",
                                        color = colors.primary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { section = AdminSection.QUEUE },
                                    )
                                }
                                if (summary.priorityEdits.isEmpty()) {
                                    Text(
                                        text = "All caught up — no pending edit suggestions.",
                                        color = colors.statusOpen,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                } else {
                                    summary.priorityEdits.take(5).forEach { edit ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.muted.copy(alpha = 0.55f))
                                                .clickable {
                                                    queueSubTab = "edits"
                                                    section = AdminSection.QUEUE
                                                }
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${edit.type} · ${edit.postOffice?.name ?: "New Office"}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = colors.foreground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "By ${edit.requestedBy?.name ?: "Contributor"}",
                                                    color = colors.mutedForeground,
                                                    fontSize = 11.5.sp,
                                                )
                                            }
                                            Icon(Icons.Outlined.ChevronRight, null, tint = colors.mutedForeground, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        // Recent Staff Activity
                        item {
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
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Outlined.History, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                        Text("Recent Staff Activity", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = colors.foreground)
                                    }
                                    Text(
                                        text = "Full log →",
                                        color = colors.primary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { section = AdminSection.ACTIVITY },
                                    )
                                }
                                if (summary.recentActivity.isEmpty()) {
                                    Text("No recent staff actions logged.", color = colors.mutedForeground, fontSize = 12.5.sp)
                                } else {
                                    summary.recentActivity.take(5).forEach { log ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.muted.copy(alpha = 0.45f))
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(
                                                    text = log.action.replace("_", " "),
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.5.sp,
                                                    color = colors.primary,
                                                )
                                                Text(
                                                    text = log.user?.name ?: "System",
                                                    fontSize = 11.sp,
                                                    color = colors.mutedForeground,
                                                )
                                            }
                                            if (!log.details.isNullOrBlank()) {
                                                Text(
                                                    text = log.details,
                                                    fontSize = 12.sp,
                                                    color = colors.foreground,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ===== MODERATION QUEUE (EDITS + PHOTOS + REVIEWS) =====
                AdminSection.QUEUE -> {
                    val filteredEdits = remember(queue.edits, editStatusFilter) {
                        when (editStatusFilter) {
                            "PENDING" -> queue.edits.filter { it.status == "PENDING" }
                            "MORE_INFO" -> queue.edits.filter { it.status == "MORE_INFO" }
                            else -> queue.edits
                        }
                    }
                    val displayPhotos = if (photoStatusFilter == "PENDING") {
                        allPhotos.ifEmpty { queue.photos }.filter { it.status == "PENDING" }
                    } else {
                        allPhotos.ifEmpty { queue.photos }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Sub-tabs: Edits | Photos | Reviews
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.muted)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(
                                    Triple("edits", "Edits", queue.edits.size),
                                    Triple("photos", "Photos", queue.photos.size),
                                    Triple("reviews", "Reviews", queue.reviews.size),
                                ).forEach { (id, title, count) ->
                                    val active = queueSubTab == id
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (active) colors.card else Color.Transparent)
                                            .clickable { queueSubTab = id }
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "$title ($count)",
                                            color = if (active) colors.primary else colors.mutedForeground,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                            }
                        }

                        if (queueSubTab == "edits") {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("ALL" to "All Open", "PENDING" to "Pending", "MORE_INFO" to "More Info").forEach { (id, lbl) ->
                                        FilterPillChip(lbl, editStatusFilter == id) { editStatusFilter = id }
                                    }
                                }
                            }
                            if (filteredEdits.isEmpty()) {
                                item { EmptyQueueBanner("No open edit suggestions in this filter.") }
                            }
                            items(filteredEdits, key = { "edit_${it.id}" }) { edit ->
                                EditModerationCard(
                                    edit = edit,
                                    onApprove = {
                                        scope.launch {
                                            apiClient.moderateEdit(edit.id, "APPROVE").onSuccess {
                                                queue = queue.copy(edits = queue.edits.filterNot { it.id == edit.id })
                                                summary = summary.copy(
                                                    stats = stats.copy(pendingEdits = (stats.pendingEdits - 1).coerceAtLeast(0)),
                                                )
                                                Toast.makeText(context, "Approved & published!", Toast.LENGTH_SHORT).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, err.message ?: "Approval failed", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    },
                                    onMoreInfo = {
                                        moderatorNoteDraft = edit.moderatorNote.orEmpty()
                                        noteActionTarget = edit to "MORE_INFO"
                                    },
                                    onReject = {
                                        moderatorNoteDraft = ""
                                        noteActionTarget = edit to "REJECT"
                                    },
                                )
                            }
                        }

                        if (queueSubTab == "photos") {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterPillChip("Pending", photoStatusFilter == "PENDING") { photoStatusFilter = "PENDING" }
                                    FilterPillChip("Recent All", photoStatusFilter == "ALL") { photoStatusFilter = "ALL" }
                                }
                            }
                            if (displayPhotos.isEmpty()) {
                                item { EmptyQueueBanner("No community photos waiting for moderation.") }
                            }
                            items(displayPhotos, key = { "photo_${it.id}" }) { photo ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.card)
                                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    RemoteImage(
                                        url = photo.url,
                                        contentDescription = photo.caption ?: photo.postOffice?.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(175.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { previewPhoto = photo },
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = photo.postOffice?.name ?: "Post Office Photo",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 14.sp,
                                                color = colors.foreground,
                                            )
                                            if (!photo.caption.isNullOrBlank()) {
                                                Text(photo.caption, fontSize = 12.sp, color = colors.mutedForeground)
                                            }
                                        }
                                        Text(
                                            text = photo.status,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (photo.status == "APPROVED") colors.statusOpen else colors.primary,
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (photo.status != "APPROVED") {
                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        apiClient.approvePhoto(photo.id).onSuccess {
                                                            queue = queue.copy(photos = queue.photos.filterNot { it.id == photo.id })
                                                            allPhotos = allPhotos.map { if (it.id == photo.id) it.copy(status = "APPROVED") else it }
                                                            summary = summary.copy(
                                                                stats = stats.copy(pendingPhotos = (stats.pendingPhotos - 1).coerceAtLeast(0)),
                                                            )
                                                            Toast.makeText(context, "Photo approved", Toast.LENGTH_SHORT).show()
                                                        }.onFailure { err ->
                                                            Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.statusOpen, contentColor = Color.White),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(Icons.Outlined.Check, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Approve", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    apiClient.deletePhoto(photo.id).onSuccess {
                                                        queue = queue.copy(photos = queue.photos.filterNot { it.id == photo.id })
                                                        allPhotos = allPhotos.filterNot { it.id == photo.id }
                                                        if (photo.status == "PENDING") {
                                                            summary = summary.copy(
                                                                stats = stats.copy(pendingPhotos = (stats.pendingPhotos - 1).coerceAtLeast(0)),
                                                            )
                                                        }
                                                        Toast.makeText(context, "Photo removed", Toast.LENGTH_SHORT).show()
                                                    }.onFailure { err ->
                                                        Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.4f)),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Outlined.Delete, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Delete", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        if (queueSubTab == "reviews") {
                            if (queue.reviews.isEmpty()) {
                                item { EmptyQueueBanner("No pending community reviews.") }
                            }
                            items(queue.reviews, key = { "rev_${it.id}" }) { rev ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(colors.card)
                                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = rev.postOffice?.name ?: "Post Office Review",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp,
                                            color = colors.foreground,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Row {
                                            repeat(5) { idx ->
                                                Icon(
                                                    imageVector = Icons.Outlined.Star,
                                                    contentDescription = null,
                                                    tint = if (idx < rev.rating) DeskGold else colors.border,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text("${rev.authorName}: ${rev.content}", fontSize = 12.5.sp, color = colors.foreground)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    apiClient.moderateReview(rev.id, "APPROVE").onSuccess {
                                                        queue = queue.copy(reviews = queue.reviews.filterNot { it.id == rev.id })
                                                        summary = summary.copy(
                                                            stats = stats.copy(pendingReviews = (stats.pendingReviews - 1).coerceAtLeast(0)),
                                                        )
                                                        Toast.makeText(context, "Review published", Toast.LENGTH_SHORT).show()
                                                    }.onFailure { err ->
                                                        Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = colors.statusOpen, contentColor = Color.White),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Approve", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    apiClient.moderateReview(rev.id, "REJECT").onSuccess {
                                                        queue = queue.copy(reviews = queue.reviews.filterNot { it.id == rev.id })
                                                        summary = summary.copy(
                                                            stats = stats.copy(pendingReviews = (stats.pendingReviews - 1).coerceAtLeast(0)),
                                                        )
                                                        Toast.makeText(context, "Review deleted", Toast.LENGTH_SHORT).show()
                                                    }.onFailure { err ->
                                                        Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.4f)),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Delete", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                    }
                                }
                            }
                        }
                    }
                }

                // ===== OFFICES & FIELD GPS PINNER =====
                AdminSection.OFFICES -> {
                    val totalPages = ((officesTotal + 24) / 25).coerceAtLeast(1)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedTextField(
                                        value = officeQuery,
                                        onValueChange = {
                                            officeQuery = it
                                            officePage = 1
                                        },
                                        placeholder = { Text("Search post office or postcode...") },
                                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    if (isAdminPlus) {
                                        Button(
                                            onClick = { addOfficeOpen = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = DeskGold, contentColor = Color(0xFF1A1714)),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                        ) {
                                            Icon(Icons.Outlined.Add, "Add Office", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    listOf(
                                        "approx_gps" to "Needs Exact Pin",
                                        "all" to "All Offices",
                                        "no_gps" to "Missing GPS",
                                        "no_hours" to "Missing Hours",
                                        "has_services" to "Has Services",
                                    ).forEach { (id, lbl) ->
                                        FilterPillChip(lbl, officeFilter == id) {
                                            officeFilter = id
                                            officePage = 1
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "%,d matching · Page $officePage / $totalPages".format(officesTotal),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = colors.mutedForeground,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { if (officePage > 1) officePage-- },
                                            enabled = officePage > 1,
                                            modifier = Modifier.size(30.dp),
                                        ) { Icon(Icons.Outlined.ChevronLeft, "Previous") }
                                        IconButton(
                                            onClick = { if (officePage < totalPages) officePage++ },
                                            enabled = officePage < totalPages,
                                            modifier = Modifier.size(30.dp),
                                        ) { Icon(Icons.Outlined.ChevronRight, "Next") }
                                    }
                                }
                            }
                        }

                        if (officesLoading && offices.isEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = colors.primary, modifier = Modifier.size(26.dp))
                                }
                            }
                        }

                        items(offices, key = { it.id }) { o ->
                            val isCapturing = capturingGpsForOfficeId == o.id
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.card)
                                    .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = o.name,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.5.sp,
                                        color = colors.foreground,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = o.postalCode.ifBlank { "Uncoded" },
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = colors.primary,
                                    )
                                }
                                Text(
                                    text = if (o.latitude != null && o.longitude != null) {
                                        "GPS: ${"%.5f".format(o.latitude)}, ${"%.5f".format(o.longitude)} (${o.coordPrecision ?: "SET"})"
                                    } else "GPS: Missing coordinates",
                                    color = if (o.coordPrecision == "ADMIN_VERIFIED") colors.statusOpen else colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                )
                                if (!o.operatingHours.isNullOrBlank()) {
                                    Text("Hours: ${o.operatingHours}", fontSize = 11.5.sp, color = colors.mutedForeground)
                                }
                                if (isAdminPlus) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Button(
                                            onClick = { requestPinOffice(o) },
                                            enabled = !isCapturing,
                                            colors = ButtonDefaults.buttonColors(containerColor = DeskEspresso, contentColor = DeskGold),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier.weight(1.3f).height(38.dp),
                                        ) {
                                            Icon(Icons.Outlined.MyLocation, null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = if (isCapturing) "Reading GPS..." else "Pin GPS",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp,
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { editingOfficeId = o.id },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier.weight(1f).height(38.dp),
                                        ) {
                                            Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                        IconButton(
                                            onClick = { deleteOfficeTarget = o },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(1.dp, colors.primary.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                                        ) {
                                            Icon(Icons.Outlined.Delete, "Delete Office", tint = colors.primary, modifier = Modifier.size(17.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ===== 66.5k PLACES MANAGER =====
                AdminSection.PLACES -> {
                    val totalPages = ((placesTotal + 24) / 25).coerceAtLeast(1)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = placeQuery,
                                    onValueChange = {
                                        placeQuery = it
                                        placePage = 1
                                    },
                                    placeholder = { Text("Search any of 66,533 villages or GN divisions...") },
                                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    FilterPillChip("All Places", placeFilter == "all") { placeFilter = "all"; placePage = 1 }
                                    FilterPillChip("Tier-1 Indexable", placeFilter == "indexable") { placeFilter = "indexable"; placePage = 1 }
                                    FilterPillChip("Missing SI/TA", placeFilter == "missing_script") { placeFilter = "missing_script"; placePage = 1 }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "%,d matching · Page $placePage / $totalPages".format(placesTotal),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = colors.mutedForeground,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { if (placePage > 1) placePage-- },
                                            enabled = placePage > 1,
                                            modifier = Modifier.size(30.dp),
                                        ) { Icon(Icons.Outlined.ChevronLeft, "Previous") }
                                        IconButton(
                                            onClick = { if (placePage < totalPages) placePage++ },
                                            enabled = placePage < totalPages,
                                            modifier = Modifier.size(30.dp),
                                        ) { Icon(Icons.Outlined.ChevronRight, "Next") }
                                    }
                                }
                            }
                        }

                        if (placesLoading && places.isEmpty()) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = colors.primary, modifier = Modifier.size(26.dp))
                                }
                            }
                        }

                        items(places, key = { it.id }) { p ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.card)
                                    .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.name, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, color = colors.foreground)
                                        val scripts = listOfNotNull(p.nameSi?.takeIf { it.isNotBlank() }, p.nameTa?.takeIf { it.isNotBlank() }).joinToString(" · ")
                                        if (scripts.isNotBlank()) {
                                            Text(scripts, fontSize = 12.sp, color = colors.mutedForeground)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(p.placeType, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = colors.mutedForeground)
                                        if (p.indexable) {
                                            Text("TIER-1", fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = colors.statusOpen)
                                        }
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append("${p.dsDivision} · ${p.district}")
                                        if (!p.gnCode.isNullOrBlank()) append(" · GN ${p.gnCode}")
                                    },
                                    fontSize = 12.sp,
                                    color = colors.mutedForeground,
                                )
                                p.nearestOffices.firstOrNull()?.let { top ->
                                    Text(
                                        text = "Nearest PO: ${top.name} (${top.postalCode.ifBlank { "via main" }}) · ${"%.1f".format(top.distanceKm)} km",
                                        color = colors.statusOpen,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                apiClient.recomputePlaceNearest(p.slug).onSuccess { refreshed ->
                                                    places = places.map {
                                                        if (it.id == p.id) it.copy(nearestOffices = refreshed) else it
                                                    }
                                                    Toast.makeText(
                                                        context,
                                                        "Recomputed top-${refreshed.size} nearest POs for ${p.name}",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                }.onFailure { err ->
                                                    Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).height(38.dp),
                                    ) {
                                        Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Recompute", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                    if (isAdminPlus) {
                                        Button(
                                            onClick = { editingPlace = p },
                                            colors = ButtonDefaults.buttonColors(containerColor = DeskEspresso, contentColor = Color.White),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f).height(38.dp),
                                        ) {
                                            Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Edit Place", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ===== MORE SUB-VIEWS (in AdminMoreViews.kt) =====
                AdminSection.NEWSROOM -> {
                    AdminNewsroomView(
                        apiClient = apiClient,
                        autoOpenComposer = openNewDispatchRequest,
                        onConsumeAutoOpen = { openNewDispatchRequest = false },
                    )
                }

                AdminSection.VARIABLES -> {
                    AdminVariablesView(apiClient = apiClient, isAdminPlus = isAdminPlus)
                }

                AdminSection.USERS -> {
                    AdminUsersView(session = session, apiClient = apiClient)
                }

                AdminSection.ACTIVITY -> {
                    AdminActivityLogView(apiClient = apiClient)
                }

                AdminSection.SYSTEM -> {
                    AdminSystemView(
                        apiClient = apiClient,
                        siteSettings = siteSettings,
                        onSettingsUpdated = { siteSettings = it },
                    )
                }
            }
        }
    }

    // ===== MODALS & DIALOGS =====

    // 1. Admin More Bottom Sheet
    if (moreSheetOpen) {
        AdminMoreBottomSheet(
            isAdminPlus = isAdminPlus,
            isSuperAdmin = isSuperAdmin,
            onDismiss = { moreSheetOpen = false },
            onSelectSection = { target ->
                moreSheetOpen = false
                section = target
            },
            onOpenAddOffice = {
                moreSheetOpen = false
                addOfficeOpen = true
            },
            onOpenProfile = {
                moreSheetOpen = false
                onOpenProfile()
            },
            onExitToPublic = {
                moreSheetOpen = false
                onExitToPublic()
            },
            onSignOut = {
                moreSheetOpen = false
                onSignOut()
            },
        )
    }

    // 2. Command Palette Modal
    if (commandPaletteOpen) {
        AdminCommandPaletteDialog(
            officeRepo = officeRepo,
            isAdminPlus = isAdminPlus,
            isSuperAdmin = isSuperAdmin,
            onDismiss = { commandPaletteOpen = false },
            onNavigateSection = { target ->
                commandPaletteOpen = false
                section = target
            },
            onOpenAddOffice = {
                commandPaletteOpen = false
                addOfficeOpen = true
            },
            onOpenNewDispatch = {
                commandPaletteOpen = false
                openNewDispatchRequest = true
                section = AdminSection.NEWSROOM
            },
            onJumpOfficeSearch = { q ->
                commandPaletteOpen = false
                officeQuery = q
                officeFilter = "all"
                officePage = 1
                section = AdminSection.OFFICES
            },
        )
    }

    // 3. Moderator Note Dialog (More Info / Reject)
    noteActionTarget?.let { (edit, action) ->
        AlertDialog(
            onDismissRequest = { noteActionTarget = null },
            title = {
                Text(
                    text = if (action == "MORE_INFO") "Request More Information" else "Reject Suggestion",
                    fontWeight = FontWeight.ExtraBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${edit.type} · ${edit.postOffice?.name ?: "New Office"}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedTextField(
                        value = moderatorNoteDraft,
                        onValueChange = { moderatorNoteDraft = it },
                        label = { Text("Moderator Note (visible to contributor)") },
                        placeholder = {
                            Text(
                                if (action == "MORE_INFO") "Ask for a photo, source, or exact postcode..."
                                else "Optional reason for rejecting...",
                            )
                        },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            apiClient.moderateEdit(edit.id, action, moderatorNoteDraft).onSuccess {
                                if (action == "REJECT") {
                                    queue = queue.copy(edits = queue.edits.filterNot { it.id == edit.id })
                                    summary = summary.copy(
                                        stats = stats.copy(pendingEdits = (stats.pendingEdits - 1).coerceAtLeast(0)),
                                    )
                                } else {
                                    queue = queue.copy(
                                        edits = queue.edits.map {
                                            if (it.id == edit.id) it.copy(status = "MORE_INFO", moderatorNote = moderatorNoteDraft)
                                            else it
                                        },
                                    )
                                }
                                noteActionTarget = null
                                Toast.makeText(
                                    context,
                                    if (action == "MORE_INFO") "Requested more info" else "Suggestion rejected",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Action failed", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (action == "REJECT") DeskCrimson else DeskGold,
                        contentColor = if (action == "REJECT") Color.White else Color(0xFF1A1714),
                    ),
                ) {
                    Text(if (action == "MORE_INFO") "Send Request" else "Reject", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { noteActionTarget = null }) { Text("Cancel") }
            },
        )
    }

    // 4. Fullscreen Photo Preview Dialog
    previewPhoto?.let { photo ->
        AlertDialog(
            onDismissRequest = { previewPhoto = null },
            title = { Text(photo.postOffice?.name ?: "Photo Preview", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RemoteImage(
                        url = photo.url,
                        contentDescription = photo.caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    if (!photo.caption.isNullOrBlank()) {
                        Text(photo.caption, fontSize = 12.5.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { previewPhoto = null }) { Text("Close") }
            },
        )
    }

    // 5. GPS Pin Confirmation Dialog (shows accuracy & lat/lon before saving!)
    gpsConfirmData?.let { (office, loc) ->
        AlertDialog(
            onDismissRequest = { gpsConfirmData = null },
            title = { Text("Confirm Field GPS Pin", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(office.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        text = "Latitude: ${"%.6f".format(loc.latitude)}\nLongitude: ${"%.6f".format(loc.longitude)}\nAccuracy: ±${loc.accuracy.toInt()} meters",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                    )
                    Text(
                        text = "This marks the office as ADMIN_VERIFIED while preserving all custom fields and hours.",
                        fontSize = 12.sp,
                        color = colors.mutedForeground,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            apiClient.updateOfficeGps(
                                officeId = office.id,
                                name = office.name,
                                postalCode = office.postalCode,
                                latitude = loc.latitude,
                                longitude = loc.longitude,
                                operatingHours = office.operatingHours,
                            ).onSuccess {
                                offices = offices.map {
                                    if (it.id == office.id) it.copy(
                                        latitude = loc.latitude,
                                        longitude = loc.longitude,
                                        coordPrecision = "ADMIN_VERIFIED",
                                    ) else it
                                }
                                gpsConfirmData = null
                                Toast.makeText(context, "Pinned ${office.name}!", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "GPS pin failed", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.statusOpen, contentColor = Color.White),
                ) { Text("Save Pin", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { gpsConfirmData = null }) { Text("Cancel") }
            },
        )
    }

    // 6. Add / Edit Office Modal
    if (addOfficeOpen || editingOfficeId != null) {
        AdminOfficeEditorDialog(
            officeId = editingOfficeId,
            apiClient = apiClient,
            onDismiss = {
                addOfficeOpen = false
                editingOfficeId = null
            },
            onSaved = {
                addOfficeOpen = false
                editingOfficeId = null
                scope.launch {
                    loadCoreData()
                    if (section == AdminSection.OFFICES) loadOffices()
                }
            },
        )
    }

    // 7. Confirm Delete Office
    deleteOfficeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteOfficeTarget = null },
            title = { Text("Delete Post Office?", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text("Permanently remove ${target.name} (${target.postalCode.ifBlank { "uncoded" }})? This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            apiClient.deleteAdminOffice(target.id).onSuccess {
                                offices = offices.filterNot { it.id == target.id }
                                officesTotal = (officesTotal - 1).coerceAtLeast(0)
                                deleteOfficeTarget = null
                                Toast.makeText(context, "Deleted ${target.name}", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Delete failed", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeskCrimson, contentColor = Color.White),
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteOfficeTarget = null }) { Text("Cancel") }
            },
        )
    }

    // 8. Edit Place Modal
    editingPlace?.let { target ->
        AdminPlaceEditorDialog(
            place = target,
            apiClient = apiClient,
            onDismiss = { editingPlace = null },
            onSaved = { updated ->
                places = places.map { if (it.id == updated.id) updated else it }
                editingPlace = null
            },
        )
    }
}

// ===== SHARED ADMIN UI HELPERS =====

@Composable
private fun AdminBottomNavBar(
    activeSection: AdminSection,
    queueCount: Int,
    onSelect: (AdminSection?) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val isMoreActive = activeSection !in setOf(
        AdminSection.DESK, AdminSection.OFFICES, AdminSection.PLACES, AdminSection.QUEUE,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.card)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(color = colors.border, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AdminNavTabItem(
                label = "Desk",
                icon = Icons.Outlined.Dashboard,
                active = activeSection == AdminSection.DESK,
                badge = 0,
                onClick = { onSelect(AdminSection.DESK) },
                modifier = Modifier.weight(1f),
            )
            AdminNavTabItem(
                label = "Offices",
                icon = Icons.Outlined.Business,
                active = activeSection == AdminSection.OFFICES,
                badge = 0,
                onClick = { onSelect(AdminSection.OFFICES) },
                modifier = Modifier.weight(1f),
            )
            AdminNavTabItem(
                label = "Places",
                icon = Icons.Outlined.LocationOn,
                active = activeSection == AdminSection.PLACES,
                badge = 0,
                onClick = { onSelect(AdminSection.PLACES) },
                modifier = Modifier.weight(1f),
            )
            AdminNavTabItem(
                label = "Queue",
                icon = Icons.Outlined.Shield,
                active = activeSection == AdminSection.QUEUE,
                badge = queueCount,
                onClick = { onSelect(AdminSection.QUEUE) },
                modifier = Modifier.weight(1f),
            )
            AdminNavTabItem(
                label = "More",
                icon = Icons.Outlined.Menu,
                active = isMoreActive,
                badge = 0,
                onClick = { onSelect(null) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AdminNavTabItem(
    label: String,
    icon: ImageVector,
    active: Boolean,
    badge: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) colors.primary.copy(alpha = 0.14f) else Color.Transparent)
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) colors.primary else colors.mutedForeground,
                    modifier = Modifier.size(20.dp),
                )
            }
            if (badge > 0) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(DeskCrimson)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = if (badge > 99) "99+" else "$badge",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
        Text(
            text = label,
            color = if (active) colors.primary else colors.mutedForeground,
            fontSize = 10.5.sp,
            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun MissionControlKpiCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = colors.mutedForeground,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
        }
        content()
    }
}

@Composable
internal fun FilterPillChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) colors.primary else colors.card)
            .border(1.dp, if (active) colors.primary else colors.border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = if (active) Color.White else colors.foreground,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun EmptyQueueBanner(message: String) {
    val colors = LocalLankaPostColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(message, fontWeight = FontWeight.Bold, color = colors.statusOpen, fontSize = 13.sp)
    }
}

@Composable
private fun EditModerationCard(
    edit: AdminEditRequestDto,
    onApprove: () -> Unit,
    onMoreInfo: () -> Unit,
    onReject: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val diffRows = remember(edit.changes, edit.postOffice) {
        val currentMap = buildMap<String, String> {
            edit.postOffice?.let { po ->
                put("name", po.name)
                put("postalCode", po.postalCode)
                po.fields.forEach { put(it.name, it.value) }
            }
        }
        runCatching {
            val obj = JSONObject(edit.changes.ifBlank { "{}" })
            val out = mutableListOf<Triple<String, String, String>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val newVal = obj.opt(k)?.toString()?.takeIf { it != "null" }.orEmpty()
                if (newVal.isNotBlank()) {
                    val cleanKey = k.removePrefix("field_")
                    val oldVal = currentMap[cleanKey] ?: currentMap[k] ?: "—"
                    out += Triple(cleanKey, oldVal.ifBlank { "—" }, newVal)
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${edit.type} · ${edit.postOffice?.name ?: "New Post Office"}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.5.sp,
                    color = colors.foreground,
                )
                Text(
                    text = "By ${edit.requestedBy?.name ?: "Contributor"} (${edit.requestedBy?.email.orEmpty()})",
                    color = colors.mutedForeground,
                    fontSize = 11.5.sp,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (edit.status == "MORE_INFO") DeskGold.copy(alpha = 0.2f) else colors.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
                Text(
                    text = edit.status.replace("_", " "),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (edit.status == "MORE_INFO") Color(0xFF9A6F00) else colors.primary,
                )
            }
        }

        if (!edit.reason.isNullOrBlank()) {
            Text("Reason: ${edit.reason}", fontSize = 12.sp, color = colors.foreground)
        }
        if (!edit.moderatorNote.isNullOrBlank()) {
            Text("Staff note: ${edit.moderatorNote}", fontSize = 11.5.sp, color = colors.primary, fontWeight = FontWeight.SemiBold)
        }

        // Visual Before / After Diff Table
        if (diffRows.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.muted.copy(alpha = 0.55f))
                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "PROPOSED CHANGES",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.mutedForeground,
                )
                diffRows.forEach { (field, oldV, newV) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(field, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = colors.foreground)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "− $oldV",
                                color = colors.mutedForeground,
                                fontSize = 11.5.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "+ $newV",
                                color = colors.statusOpen,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = onApprove,
                colors = ButtonDefaults.buttonColors(containerColor = colors.statusOpen, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Outlined.Check, null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(3.dp))
                Text("Approve", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onMoreInfo,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Outlined.HelpOutline, null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(3.dp))
                Text("More Info", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onReject,
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(0.9f),
            ) {
                Icon(Icons.Outlined.Close, null, tint = colors.primary, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(3.dp))
                Text("Reject", color = colors.primary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminOfficeEditorDialog(
    officeId: String?,
    apiClient: AdminApiClient,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalLankaPostColors.current
    val isEdit = !officeId.isNullOrBlank()

    var loading by remember { mutableStateOf(isEdit) }
    var saving by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf("") }
    var postalCode by remember { mutableStateOf("") }
    var operatingHours by remember { mutableStateOf("") }
    var rmsc by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("") }
    var lonText by remember { mutableStateOf("") }
    var selectedServices by remember { mutableStateOf<Set<String>>(emptySet()) }
    var customFields by remember { mutableStateOf<List<AdminEditFieldDto>>(emptyList()) }
    var newFieldKey by remember { mutableStateOf("") }
    var newFieldVal by remember { mutableStateOf("") }

    LaunchedEffect(officeId) {
        if (!officeId.isNullOrBlank()) {
            loading = true
            apiClient.getAdminOffice(officeId).onSuccess { d ->
                name = d.name
                postalCode = d.postalCode
                operatingHours = d.operatingHours.orEmpty()
                rmsc = d.rmsc.orEmpty()
                latText = d.latitude?.let { "%.6f".format(it) }.orEmpty()
                lonText = d.longitude?.let { "%.6f".format(it) }.orEmpty()
                selectedServices = d.services.toSet()
                customFields = d.fields
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Could not load office", Toast.LENGTH_LONG).show()
                onDismiss()
            }
            loading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Post Office" else "Add New Post Office",
                fontWeight = FontWeight.ExtraBold,
            )
        },
        text = {
            if (loading) {
                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary)
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Office Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = postalCode,
                        onValueChange = { postalCode = it },
                        label = { Text("5-Digit Postal Code (blank if uncoded SPO)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = operatingHours,
                        onValueChange = { operatingHours = it },
                        label = { Text("Operating Hours") },
                        placeholder = { Text("e.g. Mon-Fri 8:30 AM - 5:00 PM") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = rmsc,
                        onValueChange = { rmsc = it },
                        label = { Text("Regional Sorting Hub (RMSC)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = { latText = it },
                            label = { Text("Latitude") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = lonText,
                            onValueChange = { lonText = it },
                            label = { Text("Longitude") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val loc = fetchFreshPhoneLocation(context)
                                if (loc != null) {
                                    latText = "%.6f".format(loc.latitude)
                                    lonText = "%.6f".format(loc.longitude)
                                    Toast.makeText(context, "Filled phone GPS (±${loc.accuracy.toInt()}m)", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Enable Location permission & GPS", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.MyLocation, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Use Current Phone GPS", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Text("Services Available", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        KNOWN_OFFICE_SERVICES.forEach { svc ->
                            val on = svc in selectedServices
                            FilterPillChip(svc, on) {
                                selectedServices = if (on) selectedServices - svc else selectedServices + svc
                            }
                        }
                    }

                    HorizontalDivider(color = colors.border)
                    Text("Custom Directory Fields (${customFields.size})", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    customFields.forEachIndexed { idx, field ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedTextField(
                                value = field.value,
                                onValueChange = { next ->
                                    customFields = customFields.toMutableList().also {
                                        it[idx] = field.copy(value = next)
                                    }
                                },
                                label = { Text(field.name) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = {
                                customFields = customFields.filterIndexed { i, _ -> i != idx }
                            }) {
                                Icon(Icons.Outlined.Delete, "Remove", tint = colors.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newFieldKey,
                            onValueChange = { newFieldKey = it },
                            placeholder = { Text("Field (e.g. Telephone)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = newFieldVal,
                            onValueChange = { newFieldVal = it },
                            placeholder = { Text("Value") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            if (newFieldKey.isNotBlank() && newFieldVal.isNotBlank()) {
                                customFields = customFields + AdminEditFieldDto(newFieldKey.trim(), newFieldVal.trim())
                                newFieldKey = ""
                                newFieldVal = ""
                            }
                        }) {
                            Icon(Icons.Outlined.Add, "Add Field", tint = colors.statusOpen)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && !loading && name.isNotBlank(),
                onClick = {
                    saving = true
                    scope.launch {
                        val lat = latText.trim().toDoubleOrNull()
                        val lon = lonText.trim().toDoubleOrNull()
                        val res = if (isEdit) {
                            apiClient.updateAdminOfficeFull(
                                officeId = officeId!!,
                                name = name,
                                postalCode = postalCode,
                                operatingHours = operatingHours,
                                rmsc = rmsc,
                                latitude = lat,
                                longitude = lon,
                                services = selectedServices.toList(),
                                customFields = customFields,
                            )
                        } else {
                            apiClient.createAdminOffice(
                                name = name,
                                postalCode = postalCode,
                                operatingHours = operatingHours,
                                rmsc = rmsc,
                                latitude = lat,
                                longitude = lon,
                                services = selectedServices.toList(),
                                customFields = customFields,
                            )
                        }
                        saving = false
                        res.onSuccess {
                            Toast.makeText(context, if (isEdit) "Office updated!" else "Office created!", Toast.LENGTH_SHORT).show()
                            onSaved()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Save failed", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = DeskCrimson, contentColor = Color.White),
            ) { Text(if (saving) "Saving..." else "Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun AdminPlaceEditorDialog(
    place: AdminPlaceRowDto,
    apiClient: AdminApiClient,
    onDismiss: () -> Unit,
    onSaved: (AdminPlaceRowDto) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(place.name) }
    var nameSi by remember { mutableStateOf(place.nameSi.orEmpty()) }
    var nameTa by remember { mutableStateOf(place.nameTa.orEmpty()) }
    var dsDivision by remember { mutableStateOf(place.dsDivision) }
    var district by remember { mutableStateOf(place.district) }
    var province by remember { mutableStateOf(place.province) }
    var latText by remember { mutableStateOf("%.6f".format(place.latitude)) }
    var lonText by remember { mutableStateOf("%.6f".format(place.longitude)) }
    var indexable by remember { mutableStateOf(place.indexable) }
    var saving by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Place · ${place.placeType}", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("English Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nameSi, onValueChange = { nameSi = it }, label = { Text("Sinhala Name (සිංහල)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = nameTa, onValueChange = { nameTa = it }, label = { Text("Tamil Name (தமிழ்)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dsDivision, onValueChange = { dsDivision = it }, label = { Text("DS Division") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = district, onValueChange = { district = it }, label = { Text("District") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = province, onValueChange = { province = it }, label = { Text("Province") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = latText, onValueChange = { latText = it }, label = { Text("Lat") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = lonText, onValueChange = { lonText = it }, label = { Text("Lon") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val loc = fetchFreshPhoneLocation(context)
                            if (loc != null) {
                                latText = "%.6f".format(loc.latitude)
                                lonText = "%.6f".format(loc.longitude)
                            } else {
                                Toast.makeText(context, "Unable to read GPS", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.MyLocation, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Capture Current Phone GPS", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Tier-1 SEO Indexable Hub", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Switch(checked = indexable, onCheckedChange = { indexable = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && name.isNotBlank(),
                onClick = {
                    val lat = latText.toDoubleOrNull() ?: place.latitude
                    val lon = lonText.toDoubleOrNull() ?: place.longitude
                    saving = true
                    scope.launch {
                        apiClient.updateAdminPlace(
                            slug = place.slug,
                            name = name,
                            nameSi = nameSi,
                            nameTa = nameTa,
                            dsDivision = dsDivision,
                            district = district,
                            province = province,
                            latitude = lat,
                            longitude = lon,
                            placeType = place.placeType,
                            indexable = indexable,
                            recomputeNearest = true,
                        ).onSuccess { updated ->
                            Toast.makeText(context, "Saved & recomputed nearest POs!", Toast.LENGTH_SHORT).show()
                            onSaved(updated)
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Save failed", Toast.LENGTH_LONG).show()
                        }
                        saving = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = DeskCrimson, contentColor = Color.White),
            ) { Text(if (saving) "Saving..." else "Save & Recompute", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun AdminCommandPaletteDialog(
    officeRepo: OfficeRepository?,
    isAdminPlus: Boolean,
    isSuperAdmin: Boolean,
    onDismiss: () -> Unit,
    onNavigateSection: (AdminSection) -> Unit,
    onOpenAddOffice: () -> Unit,
    onOpenNewDispatch: () -> Unit,
    onJumpOfficeSearch: (String) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    var query by remember { mutableStateOf("") }

    val quickActions = remember(isAdminPlus, isSuperAdmin) {
        buildList {
            add("Desk Overview" to { onNavigateSection(AdminSection.DESK) })
            add("Moderation Queue (Edits, Photos, Reviews)" to { onNavigateSection(AdminSection.QUEUE) })
            add("Post Offices & Field GPS Pinner" to { onNavigateSection(AdminSection.OFFICES) })
            add("Villages & Places Manager (66.5k)" to { onNavigateSection(AdminSection.PLACES) })
            add("Newsroom Dispatches" to { onNavigateSection(AdminSection.NEWSROOM) })
            add("Publish New Dispatch / Alert" to onOpenNewDispatch)
            if (isAdminPlus) add("Add New Post Office" to onOpenAddOffice)
            if (isAdminPlus) add("Site Variables & Tariff Overrides" to { onNavigateSection(AdminSection.VARIABLES) })
            if (isSuperAdmin) add("Users & Access Management" to { onNavigateSection(AdminSection.USERS) })
            add("Staff Audit Activity Log" to { onNavigateSection(AdminSection.ACTIVITY) })
            if (isSuperAdmin) add("System Settings & Backups" to { onNavigateSection(AdminSection.SYSTEM) })
        }
    }

    val matchingActions = remember(query, quickActions) {
        val q = query.trim().lowercase()
        if (q.isBlank()) quickActions else quickActions.filter { it.first.lowercase().contains(q) }
    }
    val matchingOffices = remember(query, officeRepo) {
        val q = query.trim()
        if (q.length < 2 || officeRepo == null) emptyList()
        else officeRepo.searchWithSuggestions(q, limit = 5).offices
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mission Control Search", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Jump to office, postcode, or admin tool...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
                if (matchingOffices.isNotEmpty()) {
                    Text(
                        text = "POST OFFICES",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.mutedForeground,
                    )
                    matchingOffices.forEach { o ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.muted.copy(alpha = 0.6f))
                                .clickable { onJumpOfficeSearch(o.name) }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(o.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(o.postalCode.ifBlank { "—" }, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, color = colors.primary)
                        }
                    }
                }
                Text(
                    text = "ADMIN TOOLS",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.mutedForeground,
                )
                matchingActions.forEach { (title, action) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .clickable(onClick = action)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.foreground)
                        Icon(Icons.Outlined.ChevronRight, null, tint = colors.mutedForeground, modifier = Modifier.size(17.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
