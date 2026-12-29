package com.toonystank.slpostdirectory.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.AdminApiClient
import com.toonystank.slpostdirectory.data.AuthSessionState
import com.toonystank.slpostdirectory.data.ContributorReputationDto
import com.toonystank.slpostdirectory.data.OfficeRepository
import com.toonystank.slpostdirectory.data.PlaceRecord
import com.toonystank.slpostdirectory.data.PlaceRepository
import com.toonystank.slpostdirectory.data.PostOfficeRecord
import com.toonystank.slpostdirectory.data.TwoFactorSetupDto
import com.toonystank.slpostdirectory.data.UserBookmarkDto
import com.toonystank.slpostdirectory.data.UserContributionDto
import com.toonystank.slpostdirectory.data.UserHomeOfficeDto
import com.toonystank.slpostdirectory.data.UserProfileDto
import com.toonystank.slpostdirectory.data.UserSessionDto
import com.toonystank.slpostdirectory.data.UserStatsDto
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.components.RemoteImage
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private val EspressoHero = Color(0xFF1E1915)
private val GoldBadge = Color(0xFFF5B700)
private val SuperAdminRed = Color(0xFFB4161B)
private val EmeraldStatus = Color(0xFF15803D)
private val AmberWarn = Color(0xFFB45309)

private val SRI_LANKA_DISTRICTS = listOf(
    "Ampara", "Anuradhapura", "Badulla", "Batticaloa", "Colombo",
    "Galle", "Gampaha", "Hambantota", "Jaffna", "Kalutara",
    "Kandy", "Kegalle", "Kilinochchi", "Kurunegala", "Mannar",
    "Matale", "Matara", "Moneragala", "Mullaitivu", "Nuwara Eliya",
    "Polonnaruwa", "Puttalam", "Ratnapura", "Trincomalee", "Vavuniya",
)

private fun formatRelativeIso(iso: String?): String {
    if (iso.isNullOrBlank()) return "Recently"
    val parsed = runCatching {
        val clean = iso.replace("Z", "+0000").replace(Regex("\\.\\d+"), "")
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(clean)?.time
    }.getOrNull() ?: return iso.take(10)
    val mins = ((System.currentTimeMillis() - parsed) / 60_000L).coerceAtLeast(0L)
    return when {
        mins < 2 -> "Just now"
        mins < 60 -> "${mins}m ago"
        mins < 1440 -> "${mins / 60}h ago"
        mins < 43200 -> "${mins / 1440}d ago"
        else -> iso.take(10)
    }
}

@Composable
fun ProfileScreen(
    session: AuthSessionState,
    apiClient: AdminApiClient,
    officeRepo: OfficeRepository,
    placeRepo: PlaceRepository,
    cachedBookmarks: List<UserBookmarkDto>,
    onProfileUpdated: (UserProfileDto) -> Unit,
    onBookmarksSynced: (List<UserBookmarkDto>) -> Unit,
    onApplyPreferences: (locale: String, currency: String) -> Unit = { _, _ -> },
    onOpenExploreDirectory: () -> Unit = {},
    onOpenRoutingHub: () -> Unit = {},
    onOpenAdminDesk: () -> Unit,
    onOpenOffice: (PostOfficeRecord) -> Unit,
    onOpenPlace: (PlaceRecord) -> Unit,
    onOpenPlaceSearch: (String) -> Unit,
    onSignedOut: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var profile by remember(session.user) { mutableStateOf(session.user ?: UserProfileDto()) }
    var stats by remember { mutableStateOf(UserStatsDto()) }
    var reputation by remember { mutableStateOf(ContributorReputationDto()) }
    var bookmarks by remember { mutableStateOf(cachedBookmarks) }
    var sessions by remember { mutableStateOf<List<UserSessionDto>>(emptyList()) }
    var contributions by remember { mutableStateOf<List<UserContributionDto>>(emptyList()) }

    // 5 Web-matched tabs: overview | edit | contributions | security | preferences
    var activeTab by remember { mutableStateOf("overview") }
    var contribFilter by remember { mutableStateOf("ALL") }
    var loading by remember { mutableStateOf(true) }

    // Edit profile drafts
    var nameDraft by remember(profile.name) { mutableStateOf(profile.name) }
    var bioDraft by remember(profile.bio) { mutableStateOf(profile.bio.orEmpty()) }
    var districtDraft by remember(profile.district) { mutableStateOf(profile.district.orEmpty()) }
    var districtMenuOpen by remember { mutableStateOf(false) }
    var phoneDraft by remember(profile.phone) { mutableStateOf(profile.phone.orEmpty()) }
    var homeOfficeDraft by remember(profile.homePostOffice) { mutableStateOf(profile.homePostOffice) }
    var officeSearchDraft by remember { mutableStateOf("") }
    var savingProfile by remember { mutableStateOf(false) }

    // Preferences drafts
    var prefLocaleDraft by remember(profile.preferredLocale) { mutableStateOf(profile.preferredLocale.ifBlank { "en" }) }
    var prefCurrencyDraft by remember(profile.preferredCurrency) { mutableStateOf(profile.preferredCurrency.ifBlank { "LKR" }) }
    var savingPrefs by remember { mutableStateOf(false) }

    // Password change drafts
    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var confirmPw by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    var savingPw by remember { mutableStateOf(false) }

    // Native 2FA state
    var twoFaStep by remember { mutableStateOf("idle") } // idle | setup | backup
    var twoFaSetup by remember { mutableStateOf<TwoFactorSetupDto?>(null) }
    var twoFaCode by remember { mutableStateOf("") }
    var twoFaLoading by remember { mutableStateOf(false) }
    var twoFaError by remember { mutableStateOf<String?>(null) }
    var disable2FaDialogOpen by remember { mutableStateOf(false) }
    var disable2FaPassword by remember { mutableStateOf("") }

    suspend fun refreshAll() {
        loading = true
        apiClient.getProfile().onSuccess { res ->
            profile = res.profile
            stats = res.stats
            reputation = res.reputation
            onProfileUpdated(res.profile)
        }.onFailure { err ->
            if (err.message == "SESSION_EXPIRED") {
                Toast.makeText(context, "Session expired — please sign in again", Toast.LENGTH_LONG).show()
                onSignedOut()
                return
            }
        }
        apiClient.getBookmarks().onSuccess { list ->
            bookmarks = list
            onBookmarksSynced(list)
        }
        apiClient.getSessions().onSuccess { sessions = it }
        apiClient.getContributions().onSuccess { contributions = it }
        loading = false
    }

    LaunchedEffect(session.token) {
        refreshAll()
    }

    fun copyText(text: String, label: String = "Copied $text") {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
    }

    val initials = profile.name
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "U" }

    val rolePillBg = when (profile.role) {
        "SUPER_ADMIN" -> SuperAdminRed
        "ADMIN" -> GoldBadge.copy(alpha = 0.22f)
        "MODERATOR" -> EmeraldStatus.copy(alpha = 0.28f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    val rolePillFg = when (profile.role) {
        "SUPER_ADMIN" -> Color.White
        "ADMIN" -> GoldBadge
        "MODERATOR" -> Color(0xFF86EFAC)
        else -> Color(0xFFE5DBC9)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Web-Matched Identity Hero Card + Integrated 5-Tab Bar (matches Screenshot 2!)
        item(key = "hero_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(20.dp)),
            ) {
                // Dark Espresso Upper Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EspressoHero),
                ) {
                    PostalStripeBar(type = "airmail", height = 6.dp)
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Avatar + Name + Semantic Role Badge + Email + Refresh
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(SuperAdminRed)
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!profile.avatarUrl.isNullOrBlank()) {
                                    RemoteImage(
                                        url = profile.avatarUrl,
                                        contentDescription = profile.name,
                                        modifier = Modifier.fillMaxSize(),
                                        placeholderColor = SuperAdminRed,
                                    )
                                } else {
                                    Text(initials, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = profile.name,
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(rolePillBg)
                                            .padding(horizontal = 9.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = profile.role.replace("_", " "),
                                            color = rolePillFg,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                    if (profile.twoFactorEnabled) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(EmeraldStatus.copy(alpha = 0.3f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                text = "2FA ACTIVE",
                                                color = Color(0xFF86EFAC),
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = profile.email,
                                    color = Color(0xFFD6CBBC),
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!profile.bio.isNullOrBlank()) {
                                    Text(
                                        text = profile.bio!!,
                                        color = Color(0xFFBFB3A2),
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                val metaParts = buildList {
                                    if (!profile.district.isNullOrBlank()) add("${profile.district} District")
                                    profile.homePostOffice?.let { add("Home PO: ${it.name} (${it.postalCode})") }
                                }
                                if (metaParts.isNotEmpty()) {
                                    Text(
                                        text = metaParts.joinToString(" · "),
                                        color = GoldBadge,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            IconButton(
                                onClick = { scope.launch { refreshAll() } },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.Outlined.Refresh, "Refresh", tint = Color(0xFFCFC4B4), modifier = Modifier.size(18.dp))
                            }
                        }

                        // Fixed Web-Matched Reputation Tier Box (ZERO text collision!)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "LEVEL ${reputation.level} · TIER",
                                    color = GoldBadge,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${reputation.xp} XP",
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                            Text(
                                text = reputation.tier,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            LinearProgressIndicator(
                                progress = { (reputation.progressPct.coerceIn(0, 100)) / 100f },
                                color = GoldBadge,
                                trackColor = Color.White.copy(alpha = 0.15f),
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                            )
                            Text(
                                text = "${reputation.approvalRate}% approval rate · ${stats.approvedEdits} approved edits",
                                color = Color(0xFFBFB3A2),
                                fontSize = 11.5.sp,
                            )
                        }

                        // Quick Staff Mission Control CTA + Sign Out
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (profile.isModeratorPlus) {
                                Button(
                                    onClick = onOpenAdminDesk,
                                    colors = ButtonDefaults.buttonColors(containerColor = GoldBadge, contentColor = EspressoHero),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(42.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                ) {
                                    Icon(Icons.Outlined.AdminPanelSettings, null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Mission Control", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        apiClient.logout()
                                        onSignedOut()
                                    }
                                },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = (if (profile.isModeratorPlus) Modifier else Modifier.fillMaxWidth()).height(42.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                            ) {
                                Icon(Icons.Outlined.Logout, null, tint = Color(0xFFF5EFE6), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Sign Out", color = Color(0xFFF5EFE6), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        }
                    }
                }

                // Integrated 5-Tab Bar at Bottom of Hero Card (matches Web Screenshot 2!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.muted.copy(alpha = 0.45f))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        Triple("overview", "Overview & Saved", bookmarks.size),
                        Triple("edit", "Edit Profile", 0),
                        Triple("contributions", "My Contributions", contributions.size),
                        Triple("security", "Security & Devices", sessions.size),
                        Triple("preferences", "Preferences & Labs", 0),
                    ).forEach { (id, lbl, badgeCount) ->
                        val active = activeTab == id
                        val icon = when (id) {
                            "overview" -> Icons.Outlined.Bookmark
                            "edit" -> Icons.Outlined.Edit
                            "contributions" -> Icons.Outlined.Description
                            "security" -> Icons.Outlined.Security
                            else -> Icons.Outlined.Settings
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (active) colors.card else Color.Transparent)
                                .then(
                                    if (active) Modifier.border(1.dp, colors.border, RoundedCornerShape(11.dp))
                                    else Modifier
                                )
                                .clickable { activeTab = id }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                icon,
                                null,
                                tint = if (active) colors.primary else colors.mutedForeground,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = lbl,
                                color = if (active) colors.foreground else colors.mutedForeground,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            if (badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.muted)
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = "$badgeCount",
                                        color = colors.foreground,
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

        if (loading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary, modifier = Modifier.size(28.dp))
                }
            }
        }

        // ===== TAB 1: OVERVIEW & SAVED (matches Web Screenshot 2!) =====
        if (activeTab == "overview") {
            // 2x2 Summary KPI Grid
            item(key = "kpi_row_1") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccountKpiTile(
                        label = "Saved Locations",
                        value = "${bookmarks.size}",
                        sub = "Synced Web & Android",
                        modifier = Modifier.weight(1f),
                    )
                    AccountKpiTile(
                        label = "Approved Updates",
                        value = "${stats.approvedEdits}",
                        valueColor = colors.statusOpen,
                        sub = "${stats.pendingEdits} pending review",
                        modifier = Modifier.weight(1f),
                        onClick = { activeTab = "contributions" },
                    )
                }
            }
            item(key = "kpi_row_2") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccountKpiTile(
                        label = "Active Devices",
                        value = "${sessions.size}",
                        sub = "Manage sessions →",
                        subColor = colors.primary,
                        modifier = Modifier.weight(1f),
                        onClick = { activeTab = "security" },
                    )
                    AccountKpiTile(
                        label = "Account Security",
                        value = if (profile.twoFactorEnabled) "Protected" else "Enable 2FA",
                        valueColor = if (profile.twoFactorEnabled) colors.statusOpen else AmberWarn,
                        valueSize = 17,
                        sub = "Last sign-in ${formatRelativeIso(profile.lastLoginAt)}",
                        modifier = Modifier.weight(1f),
                        onClick = { activeTab = "security" },
                    )
                }
            }

            // Saved Post Offices & Villages Card (matches Web Screenshot 2!)
            item(key = "saved_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(18.dp)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Saved Post Offices & Villages", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            Text(
                                text = "Synced automatically across your browser and Android app.",
                                color = colors.mutedForeground,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenExploreDirectory,
                            border = BorderStroke(1.dp, colors.frame),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text("Explore Directory", color = colors.foreground, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = colors.border)

                    if (bookmarks.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.Bookmark, null, tint = colors.mutedForeground.copy(alpha = 0.5f), modifier = Modifier.size(30.dp))
                            Text("No saved locations yet", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                text = "Tap Save on any Post Office or Village to pin it here across devices.",
                                color = colors.mutedForeground,
                                fontSize = 12.sp,
                            )
                        }
                    } else {
                        bookmarks.forEachIndexed { idx, bm ->
                            if (idx > 0) HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (bm.targetType == "OFFICE") {
                                            val found = officeRepo.getBySlug(bm.targetSlug)
                                            if (found != null) onOpenOffice(found) else onOpenPlaceSearch(bm.label)
                                        } else {
                                            scope.launch {
                                                val found = placeRepo.getBySlug(bm.targetSlug, officeRepo)
                                                if (found != null) onOpenPlace(found) else onOpenPlaceSearch(bm.label)
                                            }
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (bm.targetType == "PLACE") GoldBadge.copy(alpha = 0.2f)
                                            else colors.primary.copy(alpha = 0.12f)
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        if (bm.targetType == "PLACE") Icons.Outlined.LocationOn else Icons.Outlined.Business,
                                        null,
                                        tint = if (bm.targetType == "PLACE") Color(0xFF9A6F00) else colors.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.label, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = listOfNotNull(
                                            if (bm.targetType == "PLACE") "Village / Place" else "Post Office",
                                            bm.subtitle?.takeIf { it.isNotBlank() },
                                        ).joinToString(" · "),
                                        color = colors.mutedForeground,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!bm.postalCode.isNullOrBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.muted)
                                            .clickable { copyText(bm.postalCode) }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(bm.postalCode, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 11.5.sp)
                                        Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(12.dp), tint = colors.mutedForeground)
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val prev = bookmarks
                                        bookmarks = bookmarks.filterNot { it.targetType == bm.targetType && it.targetSlug == bm.targetSlug }
                                        onBookmarksSynced(bookmarks)
                                        scope.launch {
                                            apiClient.deleteBookmark(bm.targetType, bm.targetSlug)
                                                .onFailure {
                                                    bookmarks = prev
                                                    onBookmarksSynced(prev)
                                                    Toast.makeText(context, "Could not remove bookmark", Toast.LENGTH_SHORT).show()
                                                }
                                        }
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, "Remove", tint = colors.mutedForeground, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Contributor Badges with Per-Badge Icons
            if (reputation.badges.isNotEmpty()) {
                item(key = "badges_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.WorkspacePremium, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                            Text("Contributor Badges", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                        reputation.badges.forEach { badge ->
                            val icon = when (badge.icon.lowercase()) {
                                "shield" -> Icons.Outlined.Shield
                                "map" -> Icons.Outlined.LocationOn
                                "star" -> Icons.Outlined.Star
                                "camera" -> Icons.Outlined.CameraAlt
                                else -> Icons.Outlined.WorkspacePremium
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (badge.earned) colors.statusOpen.copy(alpha = 0.08f)
                                        else colors.muted.copy(alpha = 0.5f)
                                    )
                                    .alpha(if (badge.earned) 1f else 0.65f)
                                    .padding(11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    icon,
                                    null,
                                    tint = if (badge.earned) colors.statusOpen else colors.mutedForeground,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(badge.label, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                    Text(badge.description, color = colors.mutedForeground, fontSize = 11.5.sp)
                                }
                                if (badge.earned) {
                                    Icon(Icons.Outlined.CheckCircle, null, tint = colors.statusOpen, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // ===== TAB 2: EDIT PROFILE (with 25-District Dropdown + Home Post Office Picker!) =====
        if (activeTab == "edit") {
            item(key = "edit_profile_card") {
                val officeMatches = remember(officeSearchDraft) {
                    if (officeSearchDraft.trim().length < 2) emptyList()
                    else officeRepo.search(query = officeSearchDraft, mode = "name", limit = 6).first
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Profile Details", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it.take(60) },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = phoneDraft,
                        onValueChange = { phoneDraft = it.take(24) },
                        label = { Text("Contact Phone (Optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Column {
                        OutlinedTextField(
                            value = bioDraft,
                            onValueChange = { bioDraft = it.take(280) },
                            label = { Text("Short Bio") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        )
                        Text(
                            text = "${bioDraft.length}/280",
                            color = colors.mutedForeground,
                            fontSize = 10.5.sp,
                            modifier = Modifier.align(Alignment.End).padding(top = 2.dp),
                        )
                    }

                    // 25-District Selector Dropdown
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = districtDraft.ifBlank { "Select district..." },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Home District") },
                            modifier = Modifier.fillMaxWidth().clickable { districtMenuOpen = true },
                            enabled = false,
                            shape = RoundedCornerShape(12.dp),
                        )
                        Box(modifier = Modifier.matchParentSize().clickable { districtMenuOpen = true })
                        DropdownMenu(
                            expanded = districtMenuOpen,
                            onDismissRequest = { districtMenuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("None") },
                                onClick = { districtDraft = ""; districtMenuOpen = false },
                            )
                            SRI_LANKA_DISTRICTS.forEach { d ->
                                DropdownMenuItem(
                                    text = { Text(d) },
                                    onClick = { districtDraft = d; districtMenuOpen = false },
                                )
                            }
                        }
                    }

                    // Home / Duty Post Office Picker (instant offline search!)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("HOME / DUTY POST OFFICE", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        val selPo = homeOfficeDraft
                        if (selPo != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.primary.copy(alpha = 0.08f))
                                    .border(1.dp, colors.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${selPo.name} (${selPo.postalCode})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    Icons.Outlined.Close,
                                    "Clear",
                                    tint = colors.mutedForeground,
                                    modifier = Modifier.size(18.dp).clickable { homeOfficeDraft = null },
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = officeSearchDraft,
                                onValueChange = { officeSearchDraft = it },
                                placeholder = { Text("Search post office or postcode...") },
                                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            )
                            if (officeMatches.isNotEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.background)
                                        .border(1.dp, colors.border, RoundedCornerShape(12.dp)),
                                ) {
                                    officeMatches.forEachIndexed { idx, o ->
                                        if (idx > 0) HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    homeOfficeDraft = UserHomeOfficeDto(o.id, o.slug, o.name, o.postalCode, o.rmsc)
                                                    officeSearchDraft = ""
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(o.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                            Text(o.postalCode, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = colors.mutedForeground)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            savingProfile = true
                            scope.launch {
                                apiClient.updateProfile(
                                    name = nameDraft,
                                    bio = bioDraft,
                                    district = districtDraft,
                                    phone = phoneDraft,
                                    postOfficeId = homeOfficeDraft?.id,
                                    includePostOfficeId = true,
                                ).onSuccess { updated ->
                                    profile = profile.copy(
                                        name = updated.name,
                                        bio = updated.bio,
                                        district = updated.district,
                                        phone = updated.phone,
                                        postOfficeId = homeOfficeDraft?.id,
                                        homePostOffice = homeOfficeDraft,
                                    )
                                    onProfileUpdated(profile)
                                    Toast.makeText(context, "Profile updated", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Save failed", Toast.LENGTH_SHORT).show()
                                }
                                savingProfile = false
                            }
                        },
                        enabled = !savingProfile && nameDraft.trim().length >= 2,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                    ) {
                        if (savingProfile) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text("Save Changes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // ===== TAB 3: MY CONTRIBUTIONS (with 5 status filters + parsed ADD name + tap-to-open!) =====
        if (activeTab == "contributions") {
            item(key = "contrib_filters") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("ALL" to "All", "PENDING" to "Pending", "MORE_INFO" to "More Info", "APPROVED" to "Approved", "REJECTED" to "Rejected")
                        .forEach { (key, lbl) ->
                            val active = contribFilter == key
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) colors.primary else colors.card)
                                    .border(1.dp, if (active) colors.primary else colors.border, CircleShape)
                                    .clickable { contribFilter = key }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Text(lbl, color = if (active) Color.White else colors.foreground, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                }
            }

            val filteredContribs = contributions.filter { contribFilter == "ALL" || it.status == contribFilter }
            if (filteredContribs.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("No matching contributions", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            text = "Total: ${stats.totalEdits} · Approved: ${stats.approvedEdits} · Pending: ${stats.pendingEdits}",
                            color = colors.mutedForeground,
                            fontSize = 12.sp,
                        )
                    }
                }
            } else {
                items(filteredContribs, key = { it.id }) { item ->
                    val displayName = item.postOffice?.name ?: runCatching {
                        JSONObject(item.changes).optString("name").takeIf { it.isNotBlank() }
                    }.getOrNull() ?: "New Post Office"
                    val slug = item.postOffice?.slug
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .clickable(enabled = !slug.isNullOrBlank()) {
                                slug?.let { s -> officeRepo.getBySlug(s)?.let(onOpenOffice) }
                            }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.type,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.foreground,
                                    modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(colors.muted).padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                                Text(displayName, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                text = item.status.replace("_", " "),
                                color = when (item.status) {
                                    "APPROVED" -> colors.statusOpen
                                    "REJECTED" -> colors.primary
                                    else -> colors.statusClosing
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        if (!item.reason.isNullOrBlank()) {
                            Text(item.reason, color = colors.mutedForeground, fontSize = 12.sp)
                        }
                        if (!item.moderatorNote.isNullOrBlank()) {
                            Text(
                                text = "Moderator feedback: ${item.moderatorNote}",
                                color = colors.foreground,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.muted)
                                    .padding(8.dp),
                            )
                        }
                        Text(
                            text = "Submitted ${formatRelativeIso(item.createdAt)}",
                            color = colors.mutedForeground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                        )
                    }
                }
            }
        }

        // ===== TAB 4: SECURITY, NATIVE 2FA & ACTIVE DEVICES =====
        if (activeTab == "security") {
            // 4A. Active Devices
            item(key = "active_devices_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Devices, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                            Text("Active Devices (${sessions.size})", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                        }
                        if (sessions.any { !it.isCurrent }) {
                            Text(
                                text = "Sign out others",
                                color = colors.primary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        apiClient.revokeAllOtherSessions()
                                            .onSuccess { cnt ->
                                                sessions = sessions.filter { it.isCurrent }
                                                Toast.makeText(context, "Signed out $cnt other device(s)", Toast.LENGTH_SHORT).show()
                                            }
                                            .onFailure { err -> Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show() }
                                    }
                                },
                            )
                        }
                    }

                    if (sessions.isEmpty()) {
                        Text("No active sessions found.", color = colors.mutedForeground, fontSize = 12.5.sp)
                    } else {
                        sessions.forEach { s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.background)
                                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    if (s.platform == "ANDROID") Icons.Outlined.PhoneAndroid else Icons.Outlined.Laptop,
                                    null,
                                    tint = if (s.platform == "ANDROID") colors.statusOpen else colors.foreground,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = s.deviceName + if (s.isCurrent) " (This Device)" else "",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            s.platform,
                                            "Active ${formatRelativeIso(s.lastActiveAt)}",
                                            s.ipAddress,
                                        ).joinToString(" · "),
                                        color = colors.mutedForeground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                    )
                                }
                                if (!s.isCurrent) {
                                    Text(
                                        text = "Revoke",
                                        color = colors.primary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clickable {
                                                scope.launch {
                                                    apiClient.revokeSession(s.id)
                                                        .onSuccess {
                                                            sessions = sessions.filterNot { it.id == s.id }
                                                            Toast.makeText(context, "Device signed out", Toast.LENGTH_SHORT).show()
                                                        }
                                                        .onFailure { err -> Toast.makeText(context, err.message ?: "Revoke failed", Toast.LENGTH_SHORT).show() }
                                                }
                                            }
                                            .padding(6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4B. Native Two-Factor Authentication Manager (Full Setup + Base32 Key + otpauth:// + Backup Codes + Disable!)
            item(key = "two_factor_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.VerifiedUser, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Text("Two-Factor Authentication (2FA)", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                    }

                    if (!twoFaError.isNullOrBlank()) {
                        Text(twoFaError!!, color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    when {
                        twoFaStep == "backup" && twoFaSetup != null -> {
                            Text("2FA Enabled! Save Your Backup Codes:", color = colors.statusOpen, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp)
                            Text("Each recovery code works once if you lose access to your authenticator app.", color = colors.mutedForeground, fontSize = 11.5.sp)
                            twoFaSetup!!.backupCodes.chunked(2).forEach { pair ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pair.forEach { code ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(colors.background)
                                                .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                                .padding(vertical = 7.dp, horizontal = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(code, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    copyText(twoFaSetup!!.backupCodes.joinToString("\n"), "Backup codes copied")
                                    twoFaStep = "idle"
                                    twoFaSetup = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(44.dp),
                            ) {
                                Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Codes & Finish", fontWeight = FontWeight.Bold)
                            }
                        }

                        twoFaStep == "setup" && twoFaSetup != null -> {
                            val setup = twoFaSetup!!
                            Text("Step 1 · Add key to Google Authenticator, Authy, or 1Password", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            if (setup.qrCodeUrl.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White)
                                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                ) {
                                    RemoteImage(
                                        url = setup.qrCodeUrl,
                                        contentDescription = "2FA QR Code",
                                        modifier = Modifier.size(164.dp),
                                        placeholderColor = Color.White,
                                    )
                                }
                            }
                            if (setup.secret.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.background)
                                        .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(setup.secret, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { copyText(setup.secret, "Setup key copied") }) {
                                        Text("Copy Key", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                            if (setup.otpauthUri.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(setup.otpauthUri)))
                                        }.onFailure {
                                            Toast.makeText(context, "No authenticator app registered — copy the setup key instead", Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Outlined.Key, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open Authenticator App", fontWeight = FontWeight.Bold)
                                }
                            }
                            Text("Step 2 · Enter 6-digit verification code", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            OutlinedTextField(
                                value = twoFaCode,
                                onValueChange = { twoFaCode = it.filter { c -> c.isDigit() }.take(6) },
                                label = { Text("6-Digit Code") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { twoFaStep = "idle"; twoFaSetup = null; twoFaCode = ""; twoFaError = null },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) { Text("Cancel") }
                                Button(
                                    onClick = {
                                        twoFaLoading = true
                                        twoFaError = null
                                        scope.launch {
                                            apiClient.verify2FA(twoFaCode)
                                                .onSuccess {
                                                    profile = profile.copy(
                                                        twoFactorEnabled = true,
                                                        backupCodeCount = setup.backupCodes.size,
                                                    )
                                                    onProfileUpdated(profile)
                                                    twoFaStep = "backup"
                                                    twoFaCode = ""
                                                }
                                                .onFailure { err -> twoFaError = err.message ?: "Invalid code" }
                                            twoFaLoading = false
                                        }
                                    },
                                    enabled = !twoFaLoading && twoFaCode.length == 6,
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) { Text(if (twoFaLoading) "Verifying..." else "Verify & Enable", fontWeight = FontWeight.Bold) }
                            }
                        }

                        profile.twoFactorEnabled -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.statusOpen.copy(alpha = 0.1f))
                                    .border(1.dp, colors.statusOpen.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Outlined.CheckCircle, null, tint = colors.statusOpen, modifier = Modifier.size(18.dp))
                                Column {
                                    Text("2FA is Active", color = colors.statusOpen, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                    Text("${profile.backupCodeCount} recovery backup code(s) remaining", color = colors.mutedForeground, fontSize = 11.5.sp)
                                }
                            }
                            OutlinedButton(
                                onClick = { disable2FaPassword = ""; twoFaError = null; disable2FaDialogOpen = true },
                                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(42.dp),
                            ) {
                                Text("Disable Two-Factor Auth", color = colors.primary, fontWeight = FontWeight.Bold)
                            }
                        }

                        else -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.secondary.copy(alpha = 0.18f))
                                    .border(1.dp, colors.secondary, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Outlined.WarningAmber, null, tint = AmberWarn, modifier = Modifier.size(18.dp))
                                Text("Two-Factor Auth is Disabled. Enable an authenticator app to secure Web & Android logins.", fontSize = 12.sp, lineHeight = 16.sp)
                            }
                            Button(
                                onClick = {
                                    twoFaLoading = true
                                    twoFaError = null
                                    scope.launch {
                                        apiClient.setup2FA()
                                            .onSuccess { dto ->
                                                twoFaSetup = dto
                                                twoFaStep = "setup"
                                            }
                                            .onFailure { err -> twoFaError = err.message ?: "Setup failed" }
                                        twoFaLoading = false
                                    }
                                },
                                enabled = !twoFaLoading,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(44.dp),
                            ) {
                                Icon(Icons.Outlined.QrCode2, null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (twoFaLoading) "Preparing..." else "Set Up Two-Factor Auth", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 4C. Change Password (with Confirm Password + Visibility Toggle!)
            item(key = "change_password_card") {
                val pwMatch = newPw.isEmpty() || confirmPw == newPw
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Security, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                            Text("Change Password", fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                        }
                        IconButton(onClick = { showPw = !showPw }, modifier = Modifier.size(30.dp)) {
                            Icon(if (showPw) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, null, modifier = Modifier.size(17.dp))
                        }
                    }
                    val vis = if (showPw) VisualTransformation.None else PasswordVisualTransformation()
                    OutlinedTextField(
                        value = currentPw,
                        onValueChange = { currentPw = it },
                        label = { Text("Current Password") },
                        visualTransformation = vis,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = newPw,
                        onValueChange = { newPw = it },
                        label = { Text("New Password (Min 8 chars)") },
                        visualTransformation = vis,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = confirmPw,
                        onValueChange = { confirmPw = it },
                        label = { Text("Confirm New Password") },
                        visualTransformation = vis,
                        isError = confirmPw.isNotEmpty() && !pwMatch,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Button(
                        onClick = {
                            savingPw = true
                            scope.launch {
                                apiClient.changePassword(currentPw, newPw)
                                    .onSuccess {
                                        currentPw = ""; newPw = ""; confirmPw = ""
                                        Toast.makeText(context, "Password updated & other devices signed out", Toast.LENGTH_SHORT).show()
                                    }
                                    .onFailure { err -> Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show() }
                                savingPw = false
                            }
                        },
                        enabled = !savingPw && currentPw.isNotBlank() && newPw.length >= 8 && confirmPw == newPw,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) {
                        Text(if (savingPw) "Updating..." else "Update Password", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // ===== TAB 5: PREFERENCES & BETA LABS (matches Web Tab 5!) =====
        if (activeTab == "preferences") {
            item(key = "regional_prefs_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Public, null, tint = colors.primary, modifier = Modifier.size(19.dp))
                        Column {
                            Text("Regional Preferences", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            Text("Synced across Web & Android devices.", color = colors.mutedForeground, fontSize = 11.5.sp)
                        }
                    }

                    Text("PREFERRED LANGUAGE", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.muted).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf("en" to "English", "si" to "සිංහල", "ta" to "தமிழ்").forEach { (code, lbl) ->
                            val act = prefLocaleDraft == code
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (act) colors.card else Color.Transparent)
                                    .clickable { prefLocaleDraft = code },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(lbl, color = if (act) colors.foreground else colors.mutedForeground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Text("PREFERRED CURRENCY", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.muted).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf("LKR" to "Rs. LKR", "USD" to "$ USD").forEach { (code, lbl) ->
                            val act = prefCurrencyDraft == code
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (act) colors.card else Color.Transparent)
                                    .clickable { prefCurrencyDraft = code },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(lbl, color = if (act) colors.foreground else colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Button(
                        onClick = {
                            savingPrefs = true
                            scope.launch {
                                apiClient.updateProfile(
                                    preferredLocale = prefLocaleDraft,
                                    preferredCurrency = prefCurrencyDraft,
                                ).onSuccess {
                                    profile = profile.copy(preferredLocale = prefLocaleDraft, preferredCurrency = prefCurrencyDraft)
                                    onProfileUpdated(profile)
                                    onApplyPreferences(prefLocaleDraft, prefCurrencyDraft)
                                    Toast.makeText(context, "Preferences synced across devices", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                }
                                savingPrefs = false
                            }
                        },
                        enabled = !savingPrefs,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) {
                        Text(if (savingPrefs) "Saving..." else "Sync Preferences", fontWeight = FontWeight.Bold)
                    }
                }
            }

            item(key = "beta_labs_card") {
                val canSelfToggle = profile.mailRoutingBetaAvailable && (profile.mailRoutingSelfOptIn || profile.isAdminPlus)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mail Routing Hub (Beta)", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            Text("Post Routes bag labels, 14 RMSC hubs, 00–91 prefixes, Staff Duty Station & Sorting Quiz.", color = colors.mutedForeground, fontSize = 11.5.sp)
                        }
                        Switch(
                            checked = profile.mailRoutingBetaEnabled,
                            enabled = canSelfToggle,
                            onCheckedChange = { next ->
                                scope.launch {
                                    apiClient.toggleBetaFeature(next)
                                        .onSuccess { resVal ->
                                            profile = profile.copy(mailRoutingBetaEnabled = resVal)
                                            onProfileUpdated(profile)
                                            Toast.makeText(context, if (resVal) "Mail Routing Beta enabled!" else "Mail Routing Beta disabled", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure { err -> Toast.makeText(context, err.message ?: "Not allowed", Toast.LENGTH_SHORT).show() }
                                }
                            },
                        )
                    }
                    if (!profile.mailRoutingBetaAvailable) {
                        Text("Beta is currently paused globally by administrators.", color = colors.statusClosing, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    } else if (!profile.mailRoutingSelfOptIn && !profile.isAdminPlus) {
                        Text("Self opt-in is invite-only. Contact an admin to enable access.", color = colors.mutedForeground, fontSize = 11.5.sp)
                    }
                    if (profile.mailRoutingBetaEnabled && profile.mailRoutingBetaAvailable) {
                        OutlinedButton(
                            onClick = onOpenRoutingHub,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                        ) {
                            Icon(Icons.Outlined.AltRoute, null, tint = colors.primary, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Post Routes Hub →", color = colors.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (disable2FaDialogOpen) {
        AlertDialog(
            onDismissRequest = { disable2FaDialogOpen = false },
            title = { Text("Disable Two-Factor Auth", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter your current password to remove 2FA protection.", fontSize = 13.sp)
                    OutlinedTextField(
                        value = disable2FaPassword,
                        onValueChange = { disable2FaPassword = it },
                        label = { Text("Current Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        twoFaLoading = true
                        scope.launch {
                            apiClient.disable2FA(disable2FaPassword)
                                .onSuccess {
                                    profile = profile.copy(twoFactorEnabled = false, backupCodeCount = 0)
                                    onProfileUpdated(profile)
                                    disable2FaDialogOpen = false
                                    Toast.makeText(context, "2FA disabled", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err -> Toast.makeText(context, err.message ?: "Incorrect password", Toast.LENGTH_SHORT).show() }
                            twoFaLoading = false
                        }
                    },
                    enabled = !twoFaLoading && disable2FaPassword.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = Color.White),
                ) { Text("Disable 2FA") }
            },
            dismissButton = {
                TextButton(onClick = { disable2FaDialogOpen = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun AccountKpiTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
    valueColor: Color? = null,
    subColor: Color? = null,
    valueSize: Int = 24,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalLankaPostColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, color = colors.mutedForeground, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = value,
            color = valueColor ?: colors.foreground,
            fontSize = valueSize.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = sub,
            color = subColor ?: colors.mutedForeground,
            fontSize = 11.sp,
            fontWeight = if (subColor != null) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
