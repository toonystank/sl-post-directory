package com.toonystank.slpostdirectory

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.toonystank.slpostdirectory.data.AdminApiClient
import com.toonystank.slpostdirectory.data.AppPreferences
import com.toonystank.slpostdirectory.data.AuthSessionState
import com.toonystank.slpostdirectory.data.AuthSessionStore
import com.toonystank.slpostdirectory.data.GuideArticle
import com.toonystank.slpostdirectory.data.NewsRepository
import com.toonystank.slpostdirectory.data.OfficeRepository
import com.toonystank.slpostdirectory.data.PlaceRecord
import com.toonystank.slpostdirectory.data.PlaceRepository
import com.toonystank.slpostdirectory.data.PostOfficeRecord
import com.toonystank.slpostdirectory.data.RatesAssetBundle
import com.toonystank.slpostdirectory.data.RatesEngine
import com.toonystank.slpostdirectory.data.StaffStationDto
import com.toonystank.slpostdirectory.data.TrackingApiClient
import com.toonystank.slpostdirectory.data.TrackingHistoryEntry
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.i18n.stringsForLocale
import com.toonystank.slpostdirectory.ui.components.AppTab
import com.toonystank.slpostdirectory.ui.components.MobileBottomTabBar
import com.toonystank.slpostdirectory.ui.components.MobileTopAppBar
import com.toonystank.slpostdirectory.ui.components.MoreBottomSheet
import com.toonystank.slpostdirectory.ui.screens.AdminDashboardScreen
import com.toonystank.slpostdirectory.ui.screens.BrowseScreen
import com.toonystank.slpostdirectory.ui.screens.CalculatorScreen
import com.toonystank.slpostdirectory.ui.screens.GuideDetailScreen
import com.toonystank.slpostdirectory.ui.screens.HomeScreen
import com.toonystank.slpostdirectory.ui.screens.LoginScreen
import com.toonystank.slpostdirectory.ui.screens.NewsScreen
import com.toonystank.slpostdirectory.ui.screens.OfficeDetailScreen
import com.toonystank.slpostdirectory.ui.screens.PlaceDetailScreen
import com.toonystank.slpostdirectory.ui.screens.ProfileScreen
import com.toonystank.slpostdirectory.ui.screens.RoutingHubScreen
import com.toonystank.slpostdirectory.ui.screens.ScannerScreen
import com.toonystank.slpostdirectory.ui.screens.StaffStationPickerSheet
import com.toonystank.slpostdirectory.ui.screens.TrackScreen
import com.toonystank.slpostdirectory.ui.theme.LankaPostTheme
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import com.toonystank.slpostdirectory.ui.theme.LocalPerformanceConfig
import com.toonystank.slpostdirectory.ui.theme.rememberPerformanceConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val deepLinkUriState = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        deepLinkUriState.value = intent?.data

        val prefs = AppPreferences(applicationContext)
        val authStore = AuthSessionStore(applicationContext)
        val officeRepo = OfficeRepository(applicationContext)
        val placeRepo = PlaceRepository(applicationContext)
        val ratesEngine = RatesEngine(applicationContext)
        val trackingApi = TrackingApiClient { prefs.getApiBaseUrl() }
        val adminApi = AdminApiClient(
            getBaseUrl = { prefs.getApiBaseUrl() },
            getToken = { authStore.getBearerToken() },
        )
        val newsRepo = NewsRepository(
            context = applicationContext,
            getBaseUrl = { prefs.getApiBaseUrl() },
            prefs = prefs,
        )

        enableEdgeToEdge()

        setContent {
            LankaPostRootApp(
                prefs = prefs,
                authStore = authStore,
                officeRepo = officeRepo,
                placeRepo = placeRepo,
                ratesEngine = ratesEngine,
                trackingApi = trackingApi,
                adminApi = adminApi,
                newsRepo = newsRepo,
                incomingDeepLink = deepLinkUriState.value,
                onConsumeDeepLink = { deepLinkUriState.value = null },
                onThemeChanged = { dark ->
                    enableEdgeToEdge(
                        statusBarStyle = if (dark) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                        },
                        navigationBarStyle = if (dark) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                        },
                    )
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let { deepLinkUriState.value = it }
    }
}

private val TERMINAL_TRACK_STATUSES = setOf("delivered", "settled", "returned", "not_found", "error")

private enum class OverlayPage { NONE, LOGIN, PROFILE, ADMIN, ROUTING }

@Composable
private fun LankaPostRootApp(
    prefs: AppPreferences,
    authStore: AuthSessionStore,
    officeRepo: OfficeRepository,
    placeRepo: PlaceRepository,
    ratesEngine: RatesEngine,
    trackingApi: TrackingApiClient,
    adminApi: AdminApiClient,
    newsRepo: NewsRepository,
    incomingDeepLink: Uri?,
    onConsumeDeepLink: () -> Unit,
    onThemeChanged: (Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var themeMode by remember { mutableStateOf(prefs.getThemeMode()) }
    var locale by remember { mutableStateOf(prefs.getLocale()) }
    var currency by remember { mutableStateOf(prefs.getCurrency()) }
    var lkrPerUsd by remember { mutableDoubleStateOf(prefs.getLkrPerUsd()) }
    var apiBaseUrl by remember { mutableStateOf(prefs.getApiBaseUrl()) }
    var staffStation by remember { mutableStateOf(prefs.getStaffStation()) }

    // Authenticated Account & Bookmarks state
    var authSession by remember { mutableStateOf(authStore.loadSession()) }
    var userBookmarks by remember { mutableStateOf(authStore.loadCachedBookmarks()) }
    var overlayPage by remember { mutableStateOf(OverlayPage.NONE) }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var officeStack by remember { mutableStateOf<List<PostOfficeRecord>>(emptyList()) }
    var placeStack by remember { mutableStateOf<List<PlaceRecord>>(emptyList()) }
    var activeGuide by remember { mutableStateOf<GuideArticle?>(null) }
    var moreSheetOpen by remember { mutableStateOf(false) }
    var staffStationSheetOpen by remember { mutableStateOf(false) }
    var scannerOpen by remember { mutableStateOf(false) }
    var isSyncingOffline by remember { mutableStateOf(false) }

    // Cross-tab handoff parameters
    var pendingCalcMode by remember { mutableStateOf("") }
    var pendingCalcCountry by remember { mutableStateOf<String?>(null) }
    var pendingCalcWeight by remember { mutableStateOf<Int?>(null) }
    var pendingCalcCodAmount by remember { mutableStateOf<Int?>(null) }
    var pendingBrowseQuery by remember { mutableStateOf("") }
    var pendingBrowseDivision by remember { mutableStateOf<String?>(null) }
    var pendingBrowse24h by remember { mutableStateOf(false) }
    var pendingBrowseNearMe by remember { mutableStateOf(false) }
    var pendingTrackQuery by remember { mutableStateOf<String?>(null) }
    var pendingRoutingDestSlug by remember { mutableStateOf<String?>(null) }

    // Offline + Online Data States
    var officesLoaded by remember { mutableStateOf(false) }
    var placesLoaded by remember { mutableStateOf(false) }
    var totalOffices by remember { mutableIntStateOf(4049) }
    var totalPlaces by remember { mutableIntStateOf(66533) }
    var divisions by remember { mutableStateOf<List<String>>(emptyList()) }
    var ratesBundle by remember { mutableStateOf<RatesAssetBundle?>(null) }
    var guides by remember { mutableStateOf<List<GuideArticle>>(emptyList()) }
    var refreshingNews by remember { mutableStateOf(false) }
    var trackingHistory by remember { mutableStateOf<List<TrackingHistoryEntry>>(emptyList()) }
    var searchHistory by remember { mutableStateOf<List<String>>(emptyList()) }

    // Live Offline Connectivity Observer
    var isOffline by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        fun checkOnline(): Boolean {
            val active = cm?.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        isOffline = !checkOnline()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { isOffline = false }
            override fun onLost(network: Network) { isOffline = !checkOnline() }
        }
        runCatching { cm?.registerDefaultNetworkCallback(cb) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(cb) } }
    }

    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }
    LaunchedEffect(effectiveDark) {
        onThemeChanged(effectiveDark)
    }

    fun syncLiveAssets(showToast: Boolean = false) {
        if (isSyncingOffline) return
        isSyncingOffline = true
        scope.launch {
            val syncedCount = officeRepo.syncLiveIndex(apiBaseUrl, prefs)
            totalOffices = syncedCount
            divisions = officeRepo.getDivisions()
            ratesBundle = ratesEngine.syncLiveConfig(apiBaseUrl, prefs)
            guides = newsRepo.fetchLiveAndMerged(locale)
            trackingApi.fetchExchangeRate()?.let { rate ->
                lkrPerUsd = rate
                prefs.setLkrPerUsd(rate)
            }
            isSyncingOffline = false
            if (showToast) {
                Toast.makeText(context, "Synced %,d offices & latest 2026 tariffs!".format(syncedCount), Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Load offline datasets & refresh live index, tariffs, news, and authenticated profile/bookmarks
    LaunchedEffect(Unit) {
        launch(Dispatchers.IO) {
            val savedTrack = prefs.getTrackingHistory()
            val savedSearch = prefs.getSearchHistory()
            withContext(Dispatchers.Main) {
                trackingHistory = savedTrack
                searchHistory = savedSearch
            }
        }
        launch {
            ratesBundle = ratesEngine.loadBundle(prefs)
            ratesBundle = ratesEngine.syncLiveConfig(apiBaseUrl, prefs)
        }
        launch {
            guides = newsRepo.loadBundledGuides()
            guides = newsRepo.fetchLiveAndMerged(locale)
        }
        launch {
            delay(80)
            val loaded = officeRepo.loadOffices()
            totalOffices = loaded.size
            divisions = officeRepo.getDivisions()
            officesLoaded = true
            // Live ETag sync brings 4,049+ latest offices & GPS pins seamlessly!
            val liveCount = officeRepo.syncLiveIndex(apiBaseUrl, prefs)
            totalOffices = liveCount
            divisions = officeRepo.getDivisions()
        }
        launch {
            delay(130)
            val pCount = placeRepo.ensureLoaded()
            if (pCount > 0) {
                totalPlaces = pCount
                placesLoaded = true
            }
        }
        launch {
            if (!prefs.isExchangeRateFresh()) {
                delay(300)
                trackingApi.fetchExchangeRate()?.let { rate ->
                    lkrPerUsd = rate
                    prefs.setLkrPerUsd(rate)
                }
            }
        }
        if (authSession.isLoggedIn) {
            launch {
                adminApi.getProfile().onSuccess { res ->
                    authSession = authSession.copy(user = res.profile)
                    authStore.updateCachedUser(res.profile)
                }.onFailure { err ->
                    if (err.message == "SESSION_EXPIRED") {
                        authStore.clearSession()
                        authSession = AuthSessionState()
                        userBookmarks = emptyList()
                    }
                }
                adminApi.getBookmarks().onSuccess { list ->
                    userBookmarks = list
                    authStore.saveCachedBookmarks(list)
                }
            }
        }
    }

    // Re-fetch localized news articles when user switches language EN / SI / TA
    LaunchedEffect(locale) {
        guides = newsRepo.fetchLiveAndMerged(locale)
    }

    // Handle HTTPS Deep Links from AndroidManifest (lankapost.lk/*)
    LaunchedEffect(incomingDeepLink, officesLoaded, placesLoaded) {
        val uri = incomingDeepLink ?: return@LaunchedEffect
        val segments = uri.pathSegments.filter { it.isNotBlank() }
        // Strip optional locale prefix (en / si / ta)
        val path = if (segments.firstOrNull() in setOf("en", "si", "ta")) segments.drop(1) else segments
        val head = path.firstOrNull()?.lowercase().orEmpty()
        val tail = path.getOrNull(1)

        when (head) {
            "track" -> {
                overlayPage = OverlayPage.NONE
                officeStack = emptyList()
                placeStack = emptyList()
                activeGuide = null
                pendingTrackQuery = tail ?: uri.getQueryParameter("q")
                currentTab = AppTab.TRACK
                onConsumeDeepLink()
            }
            "office" -> {
                if (!officesLoaded) return@LaunchedEffect
                if (!tail.isNullOrBlank()) {
                    officeRepo.getBySlug(tail)?.let { rec ->
                        overlayPage = OverlayPage.NONE
                        placeStack = emptyList()
                        activeGuide = null
                        officeStack = listOf(rec)
                    }
                }
                onConsumeDeepLink()
            }
            "place" -> {
                if (!officesLoaded || !placesLoaded) return@LaunchedEffect
                if (!tail.isNullOrBlank()) {
                    placeRepo.getBySlug(tail, officeRepo)?.let { p ->
                        overlayPage = OverlayPage.NONE
                        officeStack = emptyList()
                        activeGuide = null
                        placeStack = listOf(p)
                    }
                }
                onConsumeDeepLink()
            }
            "blog", "news" -> {
                overlayPage = OverlayPage.NONE
                officeStack = emptyList()
                placeStack = emptyList()
                if (!tail.isNullOrBlank()) {
                    guides.firstOrNull { it.slug == tail }?.let { activeGuide = it }
                }
                currentTab = AppTab.NEWS
                onConsumeDeepLink()
            }
            "calculator", "rates" -> {
                overlayPage = OverlayPage.NONE
                officeStack = emptyList()
                placeStack = emptyList()
                activeGuide = null
                pendingCalcMode = when (tail?.lowercase()) {
                    "cod" -> "cod"
                    "local", "domestic" -> "local"
                    else -> "intl"
                }
                currentTab = AppTab.RATES
                onConsumeDeepLink()
            }
            "routing" -> {
                officeStack = emptyList()
                placeStack = emptyList()
                activeGuide = null
                overlayPage = OverlayPage.ROUTING
                onConsumeDeepLink()
            }
            "account" -> {
                overlayPage = if (authSession.isLoggedIn) OverlayPage.PROFILE else OverlayPage.LOGIN
                onConsumeDeepLink()
            }
            "dashboard" -> {
                overlayPage = when {
                    !authSession.isLoggedIn -> OverlayPage.LOGIN
                    authSession.isStaff -> OverlayPage.ADMIN
                    else -> OverlayPage.PROFILE
                }
                onConsumeDeepLink()
            }
            else -> onConsumeDeepLink()
        }
    }

    val activeParcel = remember(trackingHistory) {
        trackingHistory.firstOrNull { !TERMINAL_TRACK_STATUSES.contains(it.statusCategory) }
            ?: trackingHistory.firstOrNull()
    }
    val hasActiveParcel = remember(trackingHistory) {
        trackingHistory.any { !TERMINAL_TRACK_STATUSES.contains(it.statusCategory) }
    }

    val isSubPage = overlayPage != OverlayPage.NONE || officeStack.isNotEmpty() || placeStack.isNotEmpty() || activeGuide != null
    val subPageTitle = when {
        overlayPage == OverlayPage.LOGIN -> "Sign In"
        overlayPage == OverlayPage.PROFILE -> "My Account"
        overlayPage == OverlayPage.ADMIN -> "Mission Control"
        overlayPage == OverlayPage.ROUTING -> "Post Routes"
        officeStack.isNotEmpty() -> officeStack.last().name
        placeStack.isNotEmpty() -> placeStack.last().name
        activeGuide != null -> "Postal Dispatch"
        else -> ""
    }

    BackHandler(enabled = scannerOpen || moreSheetOpen || staffStationSheetOpen || isSubPage || currentTab != AppTab.HOME) {
        when {
            scannerOpen -> scannerOpen = false
            moreSheetOpen -> moreSheetOpen = false
            staffStationSheetOpen -> staffStationSheetOpen = false
            overlayPage == OverlayPage.ADMIN -> overlayPage = OverlayPage.PROFILE
            overlayPage != OverlayPage.NONE -> overlayPage = OverlayPage.NONE
            officeStack.isNotEmpty() -> officeStack = officeStack.dropLast(1)
            placeStack.isNotEmpty() -> placeStack = placeStack.dropLast(1)
            activeGuide != null -> activeGuide = null
            currentTab != AppTab.HOME -> currentTab = AppTab.HOME
        }
    }

    val perf = rememberPerformanceConfig()
    val saveableStateHolder = rememberSaveableStateHolder()

    LankaPostTheme(themeMode = themeMode) {
        CompositionLocalProvider(
            LocalAppStrings provides stringsForLocale(locale),
            LocalPerformanceConfig provides perf,
        ) {
            val colors = LocalLankaPostColors.current

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Hide public top bar when inside dedicated dark Mission Control Admin Desk!
                    if (overlayPage != OverlayPage.ADMIN) {
                        MobileTopAppBar(
                            currentTab = currentTab,
                            isSubPage = isSubPage,
                            subPageTitle = subPageTitle,
                            currency = currency,
                            authSession = authSession,
                            staffStation = staffStation,
                            onBack = {
                                when {
                                    overlayPage != OverlayPage.NONE -> overlayPage = OverlayPage.NONE
                                    officeStack.isNotEmpty() -> officeStack = officeStack.dropLast(1)
                                    placeStack.isNotEmpty() -> placeStack = placeStack.dropLast(1)
                                    activeGuide != null -> activeGuide = null
                                }
                            },
                            onLogoClick = {
                                overlayPage = OverlayPage.NONE
                                officeStack = emptyList()
                                placeStack = emptyList()
                                activeGuide = null
                                currentTab = AppTab.HOME
                            },
                            onSetCurrency = { next ->
                                currency = next
                                prefs.setCurrency(next)
                            },
                            onCycleLocale = {
                                locale = when (locale) {
                                    "en" -> "si"
                                    "si" -> "ta"
                                    else -> "en"
                                }
                                prefs.setLocale(locale)
                            },
                            onOpenStaffStation = { staffStationSheetOpen = true },
                            onOpenAccountOrLogin = {
                                overlayPage = if (authSession.isLoggedIn) OverlayPage.PROFILE else OverlayPage.LOGIN
                            },
                            onOpenMore = { moreSheetOpen = true },
                        )
                    }

                    // Slim Offline Indicator Banner (offline directory & 2026 rates still work!)
                    if (isOffline && overlayPage != OverlayPage.ADMIN) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF1E1915))
                                .padding(horizontal = 14.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "OFFLINE MODE · Directory, 66.5k villages & 2026 tariffs available offline",
                                color = Color(0xFFF5B700),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    val routeKey = when {
                        overlayPage == OverlayPage.LOGIN -> "overlay:login"
                        overlayPage == OverlayPage.PROFILE -> "overlay:profile"
                        overlayPage == OverlayPage.ADMIN -> "overlay:admin"
                        overlayPage == OverlayPage.ROUTING -> "overlay:routing"
                        officeStack.isNotEmpty() -> "office:${officeStack.last().slug}"
                        placeStack.isNotEmpty() -> "place:${placeStack.last().slug}"
                        activeGuide != null -> "guide:${activeGuide!!.slug}"
                        else -> "tab:${currentTab.name}"
                    }

                    val fadeMs = perf.routeFadeMs
                    val renderRoute: @Composable (String) -> Unit = { targetRoute ->
                        saveableStateHolder.SaveableStateProvider(targetRoute) {
                            when {
                                targetRoute == "overlay:login" -> {
                                    LoginScreen(
                                        apiClient = adminApi,
                                        apiBaseUrl = apiBaseUrl,
                                        onLoginSuccess = { newSession ->
                                            authSession = newSession
                                            authStore.saveSession(newSession)
                                            overlayPage = if (newSession.isStaff) OverlayPage.ADMIN else OverlayPage.PROFILE
                                            scope.launch {
                                                adminApi.getBookmarks().onSuccess { list ->
                                                    userBookmarks = list
                                                    authStore.saveCachedBookmarks(list)
                                                }
                                            }
                                        },
                                        onBack = { overlayPage = OverlayPage.NONE },
                                    )
                                }
                                targetRoute == "overlay:profile" -> {
                                    ProfileScreen(
                                        session = authSession,
                                        apiClient = adminApi,
                                        officeRepo = officeRepo,
                                        placeRepo = placeRepo,
                                        cachedBookmarks = userBookmarks,
                                        onProfileUpdated = { updated ->
                                            authSession = authSession.copy(user = updated)
                                            authStore.updateCachedUser(updated)
                                        },
                                        onBookmarksSynced = { list ->
                                            userBookmarks = list
                                            authStore.saveCachedBookmarks(list)
                                        },
                                        onApplyPreferences = { nextLoc, nextCur ->
                                            if (nextLoc in setOf("en", "si", "ta")) {
                                                locale = nextLoc
                                                prefs.setLocale(nextLoc)
                                            }
                                            if (nextCur in setOf("LKR", "USD")) {
                                                currency = nextCur
                                                prefs.setCurrency(nextCur)
                                            }
                                        },
                                        onOpenAdminDesk = { overlayPage = OverlayPage.ADMIN },
                                        onOpenExploreDirectory = {
                                            overlayPage = OverlayPage.NONE
                                            officeStack = emptyList()
                                            placeStack = emptyList()
                                            currentTab = AppTab.BROWSE
                                        },
                                        onOpenRoutingHub = {
                                            pendingRoutingDestSlug = null
                                            overlayPage = OverlayPage.ROUTING
                                        },
                                        onOpenOffice = { office ->
                                            overlayPage = OverlayPage.NONE
                                            placeStack = emptyList()
                                            officeStack = listOf(office)
                                        },
                                        onOpenPlace = { place ->
                                            overlayPage = OverlayPage.NONE
                                            officeStack = emptyList()
                                            placeStack = listOf(place)
                                        },
                                        onOpenPlaceSearch = { placeName ->
                                            overlayPage = OverlayPage.NONE
                                            officeStack = emptyList()
                                            placeStack = emptyList()
                                            pendingBrowseQuery = placeName
                                            currentTab = AppTab.BROWSE
                                        },
                                        onSignedOut = {
                                            authStore.clearSession()
                                            authSession = AuthSessionState()
                                            userBookmarks = emptyList()
                                            overlayPage = OverlayPage.NONE
                                        },
                                    )
                                }
                                targetRoute == "overlay:admin" -> {
                                    AdminDashboardScreen(
                                        session = authSession,
                                        apiClient = adminApi,
                                        officeRepo = officeRepo,
                                        themeMode = themeMode,
                                        onToggleTheme = {
                                            val next = if (effectiveDark) "light" else "dark"
                                            themeMode = next
                                            prefs.setThemeMode(next)
                                        },
                                        onOpenProfile = { overlayPage = OverlayPage.PROFILE },
                                        onExitToPublic = { overlayPage = OverlayPage.NONE },
                                        onSignOut = {
                                            scope.launch {
                                                adminApi.logout()
                                                authStore.clearSession()
                                                authSession = AuthSessionState()
                                                userBookmarks = emptyList()
                                                overlayPage = OverlayPage.NONE
                                            }
                                        },
                                    )
                                }
                                targetRoute == "overlay:routing" -> {
                                    RoutingHubScreen(
                                        authSession = authSession,
                                        officeRepo = officeRepo,
                                        staffStation = staffStation,
                                        initialDestinationSlug = pendingRoutingDestSlug,
                                        onOpenLogin = { overlayPage = OverlayPage.LOGIN },
                                        onOpenProfileLabs = { overlayPage = OverlayPage.PROFILE },
                                        onOpenOffice = { office ->
                                            overlayPage = OverlayPage.NONE
                                            placeStack = emptyList()
                                            officeStack = listOf(office)
                                        },
                                        onOpenStaffStationPicker = { staffStationSheetOpen = true },
                                    )
                                }
                                targetRoute.startsWith("office:") && officeStack.isNotEmpty() -> {
                                    val activeOffice = officeStack.last()
                                    val isBookmarked = userBookmarks.any {
                                        it.targetType == "OFFICE" && it.targetSlug == activeOffice.slug
                                    }
                                    OfficeDetailScreen(
                                        office = activeOffice,
                                        officeRepo = officeRepo,
                                        placeRepo = placeRepo,
                                        apiClient = adminApi,
                                        authSession = authSession,
                                        staffStation = staffStation,
                                        isBookmarked = isBookmarked,
                                        onToggleBookmark = {
                                            if (!authSession.isLoggedIn) {
                                                overlayPage = OverlayPage.LOGIN
                                                return@OfficeDetailScreen
                                            }
                                            scope.launch {
                                                if (isBookmarked) {
                                                    val next = userBookmarks.filterNot {
                                                        it.targetType == "OFFICE" && it.targetSlug == activeOffice.slug
                                                    }
                                                    userBookmarks = next
                                                    authStore.saveCachedBookmarks(next)
                                                    adminApi.deleteBookmark("OFFICE", activeOffice.slug)
                                                    Toast.makeText(context, "Removed from saved", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    adminApi.saveBookmark(
                                                        targetType = "OFFICE",
                                                        targetSlug = activeOffice.slug,
                                                        label = activeOffice.name,
                                                        subtitle = activeOffice.division.ifBlank { activeOffice.type },
                                                        postalCode = activeOffice.postalCode.ifBlank { activeOffice.controllingCode },
                                                    ).onSuccess { saved ->
                                                        val next = listOf(saved) + userBookmarks.filterNot {
                                                            it.targetType == "OFFICE" && it.targetSlug == activeOffice.slug
                                                        }
                                                        userBookmarks = next
                                                        authStore.saveCachedBookmarks(next)
                                                        Toast.makeText(context, "Saved ${activeOffice.name}", Toast.LENGTH_SHORT).show()
                                                    }.onFailure { err ->
                                                        Toast.makeText(context, err.message ?: "Save failed", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        },
                                        onOpenOffice = { next -> officeStack = officeStack + next },
                                        onOpenPlace = { place ->
                                            officeStack = emptyList()
                                            placeStack = listOf(place)
                                        },
                                        onOpenDivision = { div ->
                                            officeStack = emptyList()
                                            placeStack = emptyList()
                                            pendingBrowseQuery = ""
                                            pendingBrowseDivision = div
                                            currentTab = AppTab.BROWSE
                                        },
                                        onPinAsStation = { o ->
                                            val st = StaffStationDto(
                                                id = o.id,
                                                slug = o.slug,
                                                name = o.name,
                                                postalCode = o.postalCode.ifBlank { o.controllingCode },
                                                shortCode = o.shortCode,
                                                division = o.division,
                                                rmsc = o.rmsc,
                                            )
                                            staffStation = st
                                            prefs.setStaffStation(st)
                                            Toast.makeText(context, "Pinned ${o.name} as Duty Station!", Toast.LENGTH_SHORT).show()
                                        },
                                        onOpenRouteToOffice = { o ->
                                            pendingRoutingDestSlug = o.slug
                                            officeStack = emptyList()
                                            overlayPage = OverlayPage.ROUTING
                                        },
                                        onOpenLogin = { overlayPage = OverlayPage.LOGIN },
                                    )
                                }
                                targetRoute.startsWith("place:") && placeStack.isNotEmpty() -> {
                                    val activePlace = placeStack.last()
                                    val isBookmarked = userBookmarks.any {
                                        it.targetType == "PLACE" && it.targetSlug == activePlace.slug
                                    }
                                    val (_, effectiveCode, _) = activePlace.resolveEffectivePrimary()
                                    PlaceDetailScreen(
                                        place = activePlace,
                                        officeRepo = officeRepo,
                                        placeRepo = placeRepo,
                                        isBookmarked = isBookmarked,
                                        onToggleBookmark = {
                                            if (!authSession.isLoggedIn) {
                                                overlayPage = OverlayPage.LOGIN
                                                return@PlaceDetailScreen
                                            }
                                            scope.launch {
                                                if (isBookmarked) {
                                                    val next = userBookmarks.filterNot {
                                                        it.targetType == "PLACE" && it.targetSlug == activePlace.slug
                                                    }
                                                    userBookmarks = next
                                                    authStore.saveCachedBookmarks(next)
                                                    adminApi.deleteBookmark("PLACE", activePlace.slug)
                                                    Toast.makeText(context, "Removed from saved", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    adminApi.saveBookmark(
                                                        targetType = "PLACE",
                                                        targetSlug = activePlace.slug,
                                                        label = activePlace.name,
                                                        subtitle = listOf(activePlace.dsDivision, activePlace.district)
                                                            .filter { it.isNotBlank() }
                                                            .joinToString(" · "),
                                                        postalCode = effectiveCode,
                                                    ).onSuccess { saved ->
                                                        val next = listOf(saved) + userBookmarks.filterNot {
                                                            it.targetType == "PLACE" && it.targetSlug == activePlace.slug
                                                        }
                                                        userBookmarks = next
                                                        authStore.saveCachedBookmarks(next)
                                                        Toast.makeText(context, "Saved ${activePlace.name}", Toast.LENGTH_SHORT).show()
                                                    }.onFailure { err ->
                                                        Toast.makeText(context, err.message ?: "Save failed", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        },
                                        onOpenOffice = { next -> officeStack = officeStack + next },
                                        onOpenPlace = { next -> placeStack = placeStack + next },
                                        onBrowseDistrict = { dist ->
                                            placeStack = emptyList()
                                            officeStack = emptyList()
                                            pendingBrowseQuery = ""
                                            pendingBrowseDivision = dist
                                            currentTab = AppTab.BROWSE
                                        },
                                    )
                                }
                                targetRoute.startsWith("guide:") && activeGuide != null -> {
                                    GuideDetailScreen(
                                        article = activeGuide!!,
                                        apiBaseUrl = apiBaseUrl,
                                    )
                                }
                                targetRoute == "tab:${AppTab.HOME.name}" -> {
                                    HomeScreen(
                                        officeRepo = officeRepo,
                                        placeRepo = placeRepo,
                                        ratesEngine = ratesEngine,
                                        officesLoaded = officesLoaded,
                                        placesLoaded = placesLoaded,
                                        totalOffices = totalOffices,
                                        divisions = divisions,
                                        latestGuides = guides,
                                        activeParcel = activeParcel,
                                        staffStation = staffStation,
                                        searchHistory = searchHistory,
                                        currency = currency,
                                        lkrPerUsd = lkrPerUsd,
                                        onAddSearchHistory = { term -> searchHistory = prefs.addSearchHistory(term) },
                                        onRemoveSearchHistory = { term -> searchHistory = prefs.removeSearchHistory(term) },
                                        onOpenCalculator = { mode, country, weight, codAmt ->
                                            pendingCalcMode = mode
                                            pendingCalcCountry = country
                                            pendingCalcWeight = weight
                                            pendingCalcCodAmount = codAmt
                                            currentTab = AppTab.RATES
                                        },
                                        onOpenBrowse = { q, div, only24h ->
                                            pendingBrowseQuery = q
                                            pendingBrowseDivision = div
                                            pendingBrowse24h = only24h
                                            pendingBrowseNearMe = false
                                            currentTab = AppTab.BROWSE
                                        },
                                        onOpenNearMe = {
                                            pendingBrowseQuery = ""
                                            pendingBrowseDivision = null
                                            pendingBrowse24h = false
                                            pendingBrowseNearMe = true
                                            currentTab = AppTab.BROWSE
                                        },
                                        onOpenRouting = {
                                            pendingRoutingDestSlug = null
                                            overlayPage = OverlayPage.ROUTING
                                        },
                                        onOpenOffice = { office -> officeStack = listOf(office) },
                                        onOpenPlace = { place -> placeStack = listOf(place) },
                                        onOpenTrack = { q ->
                                            pendingTrackQuery = q
                                            currentTab = AppTab.TRACK
                                        },
                                        onOpenScanner = { scannerOpen = true },
                                        onOpenNews = { currentTab = AppTab.NEWS },
                                        onOpenGuide = { g -> activeGuide = g },
                                    )
                                }
                                targetRoute == "tab:${AppTab.RATES.name}" -> {
                                    CalculatorScreen(
                                        ratesEngine = ratesEngine,
                                        ratesBundle = ratesBundle,
                                        currency = currency,
                                        lkrPerUsd = lkrPerUsd,
                                        initialMode = pendingCalcMode,
                                        initialCountryCode = pendingCalcCountry,
                                        initialWeightGrams = pendingCalcWeight,
                                        initialCodAmount = pendingCalcCodAmount,
                                        onConsumeInitialArgs = {
                                            pendingCalcMode = ""
                                            pendingCalcCountry = null
                                            pendingCalcWeight = null
                                            pendingCalcCodAmount = null
                                        },
                                    )
                                }
                                targetRoute == "tab:${AppTab.BROWSE.name}" -> {
                                    BrowseScreen(
                                        officeRepo = officeRepo,
                                        placeRepo = placeRepo,
                                        apiClient = adminApi,
                                        isLoggedIn = authSession.isLoggedIn,
                                        officesLoaded = officesLoaded,
                                        placesLoaded = placesLoaded,
                                        initialQuery = pendingBrowseQuery,
                                        initialDivision = pendingBrowseDivision,
                                        initialOnly24Hour = pendingBrowse24h,
                                        initialOpenNearMe = pendingBrowseNearMe,
                                        onOpenOffice = { office -> officeStack = listOf(office) },
                                        onOpenPlace = { place -> placeStack = listOf(place) },
                                        onOpenLogin = { overlayPage = OverlayPage.LOGIN },
                                        onConsumeInitialFilters = {
                                            pendingBrowseQuery = ""
                                            pendingBrowseDivision = null
                                            pendingBrowse24h = false
                                            pendingBrowseNearMe = false
                                        },
                                    )
                                }
                                targetRoute == "tab:${AppTab.TRACK.name}" -> {
                                    TrackScreen(
                                        trackingApi = trackingApi,
                                        officeRepo = officeRepo,
                                        history = trackingHistory,
                                        initialQuery = pendingTrackQuery,
                                        onSaveResultsToHistory = { newResults ->
                                            val byCode = LinkedHashMap<String, TrackingHistoryEntry>()
                                            newResults.forEach { r ->
                                                byCode[r.barcode] = TrackingHistoryEntry(
                                                    barcode = r.barcode,
                                                    service = r.service,
                                                    statusLabel = r.statusLabel,
                                                    statusCategory = r.statusCategory,
                                                    checkedAt = r.checkedAt,
                                                    result = r,
                                                )
                                            }
                                            trackingHistory.forEach { old ->
                                                if (!byCode.containsKey(old.barcode)) byCode[old.barcode] = old
                                            }
                                            val updated = byCode.values.take(10)
                                            trackingHistory = updated
                                            prefs.saveTrackingHistory(updated)
                                        },
                                        onDeleteHistoryItem = { barcode ->
                                            val updated = trackingHistory.filterNot { it.barcode == barcode }
                                            trackingHistory = updated
                                            prefs.saveTrackingHistory(updated)
                                        },
                                        onClearHistory = {
                                            trackingHistory = emptyList()
                                            prefs.saveTrackingHistory(emptyList())
                                        },
                                        onOpenScanner = { scannerOpen = true },
                                        onOpenOffice = { office -> officeStack = listOf(office) },
                                        onConsumeInitialQuery = { pendingTrackQuery = null },
                                    )
                                }
                                else -> {
                                    NewsScreen(
                                        articles = guides,
                                        isRefreshing = refreshingNews,
                                        onRefresh = {
                                            refreshingNews = true
                                            scope.launch {
                                                guides = newsRepo.fetchLiveAndMerged(locale)
                                                refreshingNews = false
                                            }
                                        },
                                        onOpenArticle = { g -> activeGuide = g },
                                    )
                                }
                            }
                        }
                    }

                    if (fadeMs <= 0) {
                        Box(modifier = Modifier.weight(1f)) {
                            renderRoute(routeKey)
                        }
                    } else {
                        AnimatedContent(
                            targetState = routeKey,
                            transitionSpec = {
                                fadeIn(tween(fadeMs, easing = FastOutSlowInEasing)) togetherWith
                                    fadeOut(tween((fadeMs * 0.75f).toInt(), easing = FastOutSlowInEasing))
                            },
                            modifier = Modifier.weight(1f),
                            label = "mainRouteTransition",
                        ) { targetRoute ->
                            renderRoute(targetRoute)
                        }
                    }

                    // Keep Bottom Tab Bar visible on normal routes AND Profile (matching Web Screenshot 2!)
                    if (overlayPage == OverlayPage.NONE || overlayPage == OverlayPage.PROFILE) {
                        MobileBottomTabBar(
                            currentTab = if (overlayPage == OverlayPage.PROFILE) null else currentTab,
                            hasActiveParcel = hasActiveParcel,
                            onSelectTab = { tab ->
                                overlayPage = OverlayPage.NONE
                                officeStack = emptyList()
                                placeStack = emptyList()
                                activeGuide = null
                                currentTab = tab
                            },
                        )
                    }
                }

                if (moreSheetOpen) {
                    MoreBottomSheet(
                        totalOffices = totalOffices,
                        totalPlaces = totalPlaces,
                        authSession = authSession,
                        staffStation = staffStation,
                        locale = locale,
                        themeMode = themeMode,
                        currency = currency,
                        lkrPerUsd = lkrPerUsd,
                        apiBaseUrl = apiBaseUrl,
                        defaultApiBaseUrl = prefs.getDefaultApiBaseUrl(),
                        isSyncingOffline = isSyncingOffline,
                        onSyncOfflineData = { syncLiveAssets(showToast = true) },
                        onOpenBrowse = {
                            overlayPage = OverlayPage.NONE
                            officeStack = emptyList()
                            placeStack = emptyList()
                            currentTab = AppTab.BROWSE
                        },
                        onOpenRouting = {
                            pendingRoutingDestSlug = null
                            overlayPage = OverlayPage.ROUTING
                        },
                        onOpenNews = {
                            overlayPage = OverlayPage.NONE
                            officeStack = emptyList()
                            placeStack = emptyList()
                            currentTab = AppTab.NEWS
                        },
                        onOpenStaffStation = { staffStationSheetOpen = true },
                        onClearStaffStation = {
                            staffStation = null
                            prefs.setStaffStation(null)
                        },
                        onOpenLogin = { overlayPage = OverlayPage.LOGIN },
                        onOpenProfile = { overlayPage = OverlayPage.PROFILE },
                        onOpenAdmin = { overlayPage = OverlayPage.ADMIN },
                        onSignOut = {
                            scope.launch {
                                adminApi.logout()
                                authStore.clearSession()
                                authSession = AuthSessionState()
                                userBookmarks = emptyList()
                                overlayPage = OverlayPage.NONE
                            }
                        },
                        onSetLocale = {
                            locale = it
                            prefs.setLocale(it)
                        },
                        onSetThemeMode = {
                            themeMode = it
                            prefs.setThemeMode(it)
                        },
                        onSetCurrency = {
                            currency = it
                            prefs.setCurrency(it)
                        },
                        onSaveApiBaseUrl = { raw ->
                            apiBaseUrl = prefs.setApiBaseUrl(raw)
                        },
                        onResetApiBaseUrl = {
                            apiBaseUrl = prefs.resetApiBaseUrl()
                        },
                        onTestServerUrl = { url ->
                            trackingApi.testConnection(url)
                        },
                        onDismiss = { moreSheetOpen = false },
                    )
                }

                if (staffStationSheetOpen) {
                    StaffStationPickerSheet(
                        currentStation = staffStation,
                        officeRepo = officeRepo,
                        onSelectStation = { st ->
                            staffStation = st
                            prefs.setStaffStation(st)
                            Toast.makeText(context, "Duty Station: ${st.name}", Toast.LENGTH_SHORT).show()
                        },
                        onClearStation = {
                            staffStation = null
                            prefs.setStaffStation(null)
                        },
                        onDismiss = { staffStationSheetOpen = false },
                    )
                }

                AnimatedVisibility(
                    visible = scannerOpen,
                    enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
                    exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(160)),
                ) {
                    ScannerScreen(
                        trackingApi = trackingApi,
                        onBarcodesConfirmed = { codes ->
                            scannerOpen = false
                            overlayPage = OverlayPage.NONE
                            officeStack = emptyList()
                            placeStack = emptyList()
                            activeGuide = null
                            pendingTrackQuery = codes.joinToString(" ")
                            currentTab = AppTab.TRACK
                        },
                        onAddressDetected = { query ->
                            scannerOpen = false
                            overlayPage = OverlayPage.NONE
                            officeStack = emptyList()
                            placeStack = emptyList()
                            activeGuide = null
                            pendingBrowseQuery = query
                            currentTab = AppTab.BROWSE
                        },
                        onClose = { scannerOpen = false },
                    )
                }
            }
        }
    }
}
