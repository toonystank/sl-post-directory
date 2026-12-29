package com.toonystank.slpostdirectory.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.toonystank.slpostdirectory.data.AdminApiClient
import com.toonystank.slpostdirectory.data.AdminOfficeRowDto
import com.toonystank.slpostdirectory.data.AdminPlaceRowDto
import com.toonystank.slpostdirectory.data.AdminQueueResponseDto
import com.toonystank.slpostdirectory.data.AdminSummaryStatsDto
import com.toonystank.slpostdirectory.data.AdminUserRowDto
import com.toonystank.slpostdirectory.data.AuthSessionState
import com.toonystank.slpostdirectory.data.SiteSettingsDto
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DeskEspresso = Color(0xFF1E1915)
private val DeskGold = Color(0xFFF5B700)

@SuppressLint("MissingPermission")
private fun getLastKnownSriLankaLocation(context: Context): Pair<Double, Double>? {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
    var best: Location? = null
    for (p in providers) {
        val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
        if (best == null || loc.accuracy < best.accuracy) best = loc
    }
    return best?.let { it.latitude to it.longitude }
}

@Composable
fun AdminDashboardScreen(
    session: AuthSessionState,
    apiClient: AdminApiClient,
) {
    val colors = LocalLankaPostColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isAdminPlus = session.isAdmin
    val isSuperAdmin = session.isSuperAdmin

    var activeTab by remember { mutableStateOf("overview") } // overview | queue | offices | places | users
    var loading by remember { mutableStateOf(true) }

    var stats by remember { mutableStateOf(AdminSummaryStatsDto()) }
    var queue by remember { mutableStateOf(AdminQueueResponseDto()) }

    // Offices state + GPS pinning
    var officeQuery by remember { mutableStateOf("") }
    var officeNeedsPinOnly by remember { mutableStateOf(true) }
    var offices by remember { mutableStateOf<List<AdminOfficeRowDto>>(emptyList()) }
    var officesTotal by remember { mutableStateOf(0) }
    var pendingPinOffice by remember { mutableStateOf<AdminOfficeRowDto?>(null) }

    // Places state
    var placeQuery by remember { mutableStateOf("") }
    var places by remember { mutableStateOf<List<AdminPlaceRowDto>>(emptyList()) }
    var placesTotal by remember { mutableStateOf(0) }

    // Users & Settings state (Super Admin)
    var users by remember { mutableStateOf<List<AdminUserRowDto>>(emptyList()) }
    var userQuery by remember { mutableStateOf("") }
    var siteSettings by remember { mutableStateOf(SiteSettingsDto()) }

    // Alert Composer dialog
    var alertDialogOpen by remember { mutableStateOf(false) }
    var alertTitle by remember { mutableStateOf("") }
    var alertExcerpt by remember { mutableStateOf("") }
    var alertBody by remember { mutableStateOf("") }

    fun pinOfficeWithPhoneGps(office: AdminOfficeRowDto) {
        val loc = getLastKnownSriLankaLocation(context)
        if (loc == null) {
            Toast.makeText(context, "Unable to read GPS fix. Enable Location & try again.", Toast.LENGTH_LONG).show()
            return
        }
        val (lat, lon) = loc
        if (lat < 5.5 || lat > 10.1 || lon < 79.3 || lon > 82.2) {
            Toast.makeText(
                context,
                "GPS fix (${"%.4f".format(lat)}, ${"%.4f".format(lon)}) is outside Sri Lanka.",
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        scope.launch {
            apiClient.updateOfficeGps(
                officeId = office.id,
                name = office.name,
                postalCode = office.postalCode,
                latitude = lat,
                longitude = lon,
                operatingHours = office.operatingHours,
            ).onSuccess {
                offices = offices.map {
                    if (it.id == office.id) it.copy(latitude = lat, longitude = lon, coordPrecision = "ADMIN_VERIFIED")
                    else it
                }
                Toast.makeText(
                    context,
                    "Pinned ${office.name} at ${"%.5f".format(lat)}, ${"%.5f".format(lon)}!",
                    Toast.LENGTH_LONG,
                ).show()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "GPS pin failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val target = pendingPinOffice
        pendingPinOffice = null
        if (granted && target != null) {
            pinOfficeWithPhoneGps(target)
        } else {
            Toast.makeText(context, "Location permission is required to pin GPS.", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestPinOffice(office: AdminOfficeRowDto) {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            pinOfficeWithPhoneGps(office)
        } else {
            pendingPinOffice = office
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    suspend fun loadOverviewAndQueue() {
        loading = true
        apiClient.getAdminSummary().onSuccess { stats = it }
        apiClient.getAdminQueue().onSuccess { queue = it }
        if (isSuperAdmin) {
            apiClient.getSiteSettings().onSuccess { siteSettings = it }
        }
        loading = false
    }

    LaunchedEffect(Unit) {
        loadOverviewAndQueue()
    }

    LaunchedEffect(activeTab, officeQuery, officeNeedsPinOnly) {
        if (activeTab == "offices") {
            delay(200)
            apiClient.searchAdminOffices(
                query = officeQuery,
                filter = if (officeNeedsPinOnly) "approx_gps" else "all",
            ).onSuccess { (list, tot) ->
                offices = list
                officesTotal = tot
            }
        }
    }

    LaunchedEffect(activeTab, placeQuery) {
        if (activeTab == "places") {
            delay(200)
            apiClient.searchAdminPlaces(placeQuery).onSuccess { (list, tot) ->
                places = list
                placesTotal = tot
            }
        }
    }

    LaunchedEffect(activeTab, userQuery) {
        if (activeTab == "users" && isSuperAdmin) {
            delay(200)
            apiClient.getAdminUsers(userQuery).onSuccess { users = it }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Style 1 Control Desk Masthead
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(DeskEspresso)
                    .border(1.dp, Color(0xFF332B24), RoundedCornerShape(18.dp)),
            ) {
                PostalStripeBar(type = "airmail", height = 6.dp)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "POSTAL CONTROL DESK · ${(session.user?.role ?: "STAFF").replace("_", " ")}",
                            color = DeskGold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Admin Operations",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    IconButton(onClick = { scope.launch { loadOverviewAndQueue() } }) {
                        Icon(Icons.Outlined.Refresh, "Refresh", tint = Color(0xFFCFC4B4))
                    }
                }
            }
        }

        // 2. Scrollable Tab Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val tabs = buildList {
                    add("overview" to "Overview")
                    add("queue" to "Queue (${stats.totalQueue})")
                    add("offices" to "Offices & GPS")
                    add("places" to "Places (66.5k)")
                    if (isSuperAdmin) add("users" to "Users & System")
                }
                tabs.forEach { (id, lbl) ->
                    val active = activeTab == id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) colors.primary else colors.card)
                            .border(1.dp, if (active) colors.primary else colors.border, RoundedCornerShape(12.dp))
                            .clickable { activeTab = id }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = lbl,
                            color = if (active) Color.White else colors.foreground,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (loading && activeTab == "overview") {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary, modifier = Modifier.size(28.dp))
                }
            }
        }

        // ===== TAB 1: OVERVIEW =====
        if (activeTab == "overview") {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminKpiCard(
                        title = "POST OFFICES",
                        value = "%,d".format(stats.totalOffices),
                        subtitle = "${stats.needsPinCount} need exact pin",
                        modifier = Modifier.weight(1f),
                        onClick = { activeTab = "offices" },
                    )
                    AdminKpiCard(
                        title = "VILLAGES & PLACES",
                        value = "%,d".format(stats.totalPlaces),
                        subtitle = "${stats.indexablePlaces} Tier-1 hubs",
                        modifier = Modifier.weight(1f),
                        onClick = { activeTab = "places" },
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminKpiCard(
                        title = "PENDING QUEUE",
                        value = "${stats.totalQueue}",
                        subtitle = "${stats.pendingEdits}E · ${stats.pendingPhotos}P · ${stats.pendingReviews}R",
                        accentValue = true,
                        modifier = Modifier.weight(1f),
                        onClick = { activeTab = "queue" },
                    )
                    AdminKpiCard(
                        title = "ACCOUNTS & 2FA",
                        value = "${stats.totalUsers}",
                        subtitle = "${stats.twoFactorAdoptionPct}% 2FA · ${stats.activeSessionsCount} live",
                        modifier = Modifier.weight(1f),
                        onClick = { if (isSuperAdmin) activeTab = "users" },
                    )
                }
            }

            // GPS Coverage Progress Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("GPS Pin Coverage", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        Text(
                            text = "${"%.1f".format(stats.gpsPct * 100f)}%",
                            color = colors.statusOpen,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { stats.gpsPct.coerceIn(0f, 1f) },
                        color = colors.statusOpen,
                        trackColor = colors.muted,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    )
                    Text(
                        text = "${stats.verifiedGpsCount} verified · ${stats.needsPinCount} waiting for field GPS pin",
                        color = colors.mutedForeground,
                        fontSize = 12.sp,
                    )
                    if (isAdminPlus) {
                        Button(
                            onClick = {
                                officeNeedsPinOnly = true
                                activeTab = "offices"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                        ) {
                            Icon(Icons.Outlined.MyLocation, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pin Nearby Office Using Phone GPS", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }

            // Quick Breaking Alert Publisher
            item {
                OutlinedButton(
                    onClick = { alertDialogOpen = true },
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Outlined.Campaign, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Publish Breaking Postal Alert", color = colors.primary, fontWeight = FontWeight.Bold)
                }
            }
        }

        // ===== TAB 2: TRIAGE QUEUE =====
        if (activeTab == "queue") {
            if (queue.edits.isEmpty() && queue.photos.isEmpty() && queue.reviews.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .padding(28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Moderation queue is all clear!", fontWeight = FontWeight.Bold, color = colors.statusOpen)
                    }
                }
            }

            items(queue.edits, key = { "edit_${it.id}" }) { edit ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "${edit.type} · ${edit.postOffice?.name ?: "New Post Office"}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(edit.status, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, color = colors.primary, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "By ${edit.requestedBy?.name ?: "Contributor"}",
                        color = colors.mutedForeground,
                        fontSize = 11.5.sp,
                    )
                    if (!edit.reason.isNullOrBlank()) {
                        Text("Note: ${edit.reason}", fontSize = 12.sp, color = colors.foreground)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    apiClient.moderateEdit(edit.id, "APPROVE").onSuccess {
                                        queue = queue.copy(edits = queue.edits.filterNot { it.id == edit.id })
                                        stats = stats.copy(pendingEdits = (stats.pendingEdits - 1).coerceAtLeast(0))
                                        Toast.makeText(context, "Approved & published", Toast.LENGTH_SHORT).show()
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
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    apiClient.moderateEdit(edit.id, "REJECT").onSuccess {
                                        queue = queue.copy(edits = queue.edits.filterNot { it.id == edit.id })
                                        stats = stats.copy(pendingEdits = (stats.pendingEdits - 1).coerceAtLeast(0))
                                        Toast.makeText(context, "Rejected", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Close, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reject", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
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
                    Text(
                        text = "REVIEW (${rev.rating}★) · ${rev.postOffice?.name ?: ""}",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                    )
                    Text("${rev.authorName}: ${rev.content}", fontSize = 12.5.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    apiClient.moderateReview(rev.id, "APPROVE").onSuccess {
                                        queue = queue.copy(reviews = queue.reviews.filterNot { it.id == rev.id })
                                        Toast.makeText(context, "Review approved", Toast.LENGTH_SHORT).show()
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
                                        Toast.makeText(context, "Review deleted", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) { Text("Delete", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        // ===== TAB 3: OFFICES & ON-SITE GPS PINNER =====
        if (activeTab == "offices") {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = officeQuery,
                        onValueChange = { officeQuery = it },
                        placeholder = { Text("Search post office or postcode...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(true to "Needs Exact Pin", false to "All Offices").forEach { (pinOnly, lbl) ->
                                val act = officeNeedsPinOnly == pinOnly
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (act) colors.primary else colors.card)
                                        .border(1.dp, if (act) colors.primary else colors.border, RoundedCornerShape(10.dp))
                                        .clickable { officeNeedsPinOnly = pinOnly }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(lbl, color = if (act) Color.White else colors.foreground, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text("$officesTotal found", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = colors.mutedForeground)
                    }
                }
            }

            items(offices, key = { it.id }) { o ->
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
                        Text(o.name, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(o.postalCode.ifBlank { "—" }, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Text(
                        text = if (o.latitude != null && o.longitude != null) {
                            "GPS: ${"%.4f".format(o.latitude)}, ${"%.4f".format(o.longitude)} (${o.coordPrecision ?: "SET"})"
                        } else "GPS: Missing",
                        color = if (o.coordPrecision == "ADMIN_VERIFIED") colors.statusOpen else colors.mutedForeground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                    )
                    if (isAdminPlus) {
                        Button(
                            onClick = { requestPinOffice(o) },
                            colors = ButtonDefaults.buttonColors(containerColor = DeskEspresso, contentColor = DeskGold),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(40.dp),
                        ) {
                            Icon(Icons.Outlined.MyLocation, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pin Here Using Phone GPS", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // ===== TAB 4: 66.5k PLACES EXPLORER =====
        if (activeTab == "places") {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = placeQuery,
                        onValueChange = { placeQuery = it },
                        placeholder = { Text("Search any of 66,533 villages or GN divisions...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Text("%,d matching places".format(placesTotal), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = colors.mutedForeground)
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
                        Text(p.name, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(p.placeType, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = colors.mutedForeground)
                    }
                    Text("${p.dsDivision} · ${p.district}", fontSize = 12.sp, color = colors.mutedForeground)
                    p.nearestOffices.firstOrNull()?.let { top ->
                        Text(
                            text = "Nearest PO: ${top.name} (${top.postalCode.ifBlank { "via main" }}) · ${top.distanceKm} km",
                            color = colors.statusOpen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                apiClient.recomputePlaceNearest(p.slug).onSuccess { cnt ->
                                    Toast.makeText(context, "Recomputed top-$cnt nearest offices for ${p.name}", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                    ) {
                        Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Recompute Top-5 Nearest POs", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // ===== TAB 5: SUPER ADMIN USERS & SYSTEM =====
        if (activeTab == "users" && isSuperAdmin) {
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
                    Text("Sitewide Feature Toggles", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Display Ads Sitewide", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = siteSettings.adsEnabled,
                            onCheckedChange = { next ->
                                scope.launch {
                                    apiClient.updateSiteSettings(adsEnabled = next).onSuccess { siteSettings = it }
                                }
                            },
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Mail Routing Beta Available", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = siteSettings.mailRoutingBetaAvailable,
                            onCheckedChange = { next ->
                                scope.launch {
                                    apiClient.updateSiteSettings(mailRoutingBetaAvailable = next).onSuccess { siteSettings = it }
                                }
                            },
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = userQuery,
                    onValueChange = { userQuery = it },
                    placeholder = { Text("Search users by name or email...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
            }

            items(users, key = { it.id }) { u ->
                val isSelf = u.id == session.user?.id
                val suspended = u.status == "SUSPENDED"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(u.name, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                            Text(u.email, color = colors.mutedForeground, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            text = if (suspended) "SUSPENDED" else u.role,
                            color = if (suspended) colors.primary else colors.statusOpen,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "${if (u.twoFactorEnabled) "2FA On" else "2FA Off"} · ${u._count.sessions} active sessions · ${u._count.edits} edits",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        color = colors.mutedForeground,
                    )
                    if (!isSelf) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val nextStatus = if (suspended) "ACTIVE" else "SUSPENDED"
                                    scope.launch {
                                        apiClient.updateAdminUser(u.id, status = nextStatus).onSuccess {
                                            users = users.map { if (it.id == u.id) it.copy(status = nextStatus) else it }
                                            Toast.makeText(context, "Updated ${u.email} → $nextStatus", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(if (suspended) "Reactivate" else "Suspend", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        apiClient.updateAdminUser(u.id, revokeSessions = true).onSuccess {
                                            Toast.makeText(context, "Revoked all sessions for ${u.email}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Revoke Sessions", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (alertDialogOpen) {
        AlertDialog(
            onDismissRequest = { alertDialogOpen = false },
            title = { Text("Publish Breaking Alert", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = alertTitle,
                        onValueChange = { alertTitle = it },
                        label = { Text("Headline") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = alertExcerpt,
                        onValueChange = { alertExcerpt = it },
                        label = { Text("Short Summary") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = alertBody,
                        onValueChange = { alertBody = it },
                        label = { Text("Details") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            apiClient.publishAlert(alertTitle, alertExcerpt, alertBody)
                                .onSuccess {
                                    alertDialogOpen = false
                                    alertTitle = ""
                                    alertExcerpt = ""
                                    alertBody = ""
                                    Toast.makeText(context, "Breaking alert published!", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Publish failed", Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    enabled = alertTitle.trim().length >= 3 && alertBody.trim().length >= 5,
                ) {
                    Text("Publish")
                }
            },
            dismissButton = {
                TextButton(onClick = { alertDialogOpen = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun AdminKpiCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    accentValue: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
        Text(
            text = value,
            color = if (accentValue) colors.primary else colors.foreground,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(subtitle, color = colors.mutedForeground, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
