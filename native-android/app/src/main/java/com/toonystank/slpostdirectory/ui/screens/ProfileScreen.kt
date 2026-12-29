package com.toonystank.slpostdirectory.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.WorkspacePremium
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
import com.toonystank.slpostdirectory.data.UserBookmarkDto
import com.toonystank.slpostdirectory.data.UserContributionDto
import com.toonystank.slpostdirectory.data.UserProfileDto
import com.toonystank.slpostdirectory.data.UserSessionDto
import com.toonystank.slpostdirectory.data.UserStatsDto
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.launch

private val EspressoHero = Color(0xFF1E1915)
private val GoldBadge = Color(0xFFF5B700)

@Composable
fun ProfileScreen(
    session: AuthSessionState,
    apiClient: AdminApiClient,
    officeRepo: OfficeRepository,
    placeRepo: PlaceRepository,
    cachedBookmarks: List<UserBookmarkDto>,
    onProfileUpdated: (UserProfileDto) -> Unit,
    onBookmarksSynced: (List<UserBookmarkDto>) -> Unit,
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

    var activeTab by remember { mutableStateOf("saved") } // saved | edit | edits | security
    var loading by remember { mutableStateOf(true) }

    // Edit profile draft
    var nameDraft by remember(profile.name) { mutableStateOf(profile.name) }
    var bioDraft by remember(profile.bio) { mutableStateOf(profile.bio.orEmpty()) }
    var districtDraft by remember(profile.district) { mutableStateOf(profile.district.orEmpty()) }
    var phoneDraft by remember(profile.phone) { mutableStateOf(profile.phone.orEmpty()) }
    var savingProfile by remember { mutableStateOf(false) }

    // Password change draft
    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var savingPw by remember { mutableStateOf(false) }

    suspend fun refreshAll() {
        loading = true
        apiClient.getProfile().onSuccess { res ->
            profile = res.profile
            stats = res.stats
            reputation = res.reputation
            onProfileUpdated(res.profile)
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

    fun copyCode(code: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Postal Code", code))
        Toast.makeText(context, "Copied $code", Toast.LENGTH_SHORT).show()
    }

    val initials = profile.name
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "U" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Style 1 Warm Espresso Identity Hero
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(EspressoHero)
                    .border(1.dp, Color(0xFF332B24), RoundedCornerShape(18.dp)),
            ) {
                PostalStripeBar(type = "airmail", height = 6.dp)
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(initials, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = profile.name,
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = profile.email,
                                color = Color(0xFFCFC4B4),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(GoldBadge.copy(alpha = 0.2f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = profile.role.replace("_", " "),
                                        color = GoldBadge,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (profile.twoFactorEnabled) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color(0xFF15803D).copy(alpha = 0.35f))
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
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
                        }
                        IconButton(onClick = { scope.launch { refreshAll() } }) {
                            Icon(Icons.Outlined.Refresh, "Refresh", tint = Color(0xFFCFC4B4))
                        }
                    }

                    // Reputation Tier Progress
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = "LVL ${reputation.level} · ${reputation.tier}",
                                color = GoldBadge,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${reputation.xp} XP · ${reputation.approvalRate}% approved",
                                color = Color(0xFFE5DBC9),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (reputation.progressPct.coerceIn(0, 100)) / 100f },
                            color = GoldBadge,
                            trackColor = Color.White.copy(alpha = 0.15f),
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        )
                    }

                    // Staff CTA: Admin Control Desk
                    if (profile.isModeratorPlus) {
                        Button(
                            onClick = onOpenAdminDesk,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldBadge, contentColor = EspressoHero),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                        ) {
                            Icon(Icons.Outlined.AdminPanelSettings, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Admin Control Desk", fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp)
                        }
                    }
                }
            }
        }

        // 2. Tabs Strip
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
                    "saved" to "Saved (${bookmarks.size})",
                    "edit" to "Profile",
                    "edits" to "Edits (${contributions.size})",
                    "security" to "Devices",
                ).forEach { (id, lbl) ->
                    val active = activeTab == id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) colors.card else Color.Transparent)
                            .clickable { activeTab = id },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = lbl,
                            color = if (active) colors.foreground else colors.mutedForeground,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (loading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary, modifier = Modifier.size(28.dp))
                }
            }
        }

        // TAB 1: SAVED OFFICES & VILLAGES + BADGES
        if (activeTab == "saved") {
            if (bookmarks.isEmpty()) {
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
                        Icon(Icons.Outlined.Bookmark, null, tint = colors.mutedForeground, modifier = Modifier.size(32.dp))
                        Text("No saved offices or villages yet", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            "Tap Save on any Post Office or Village to sync it across your Android app and Web browser.",
                            color = colors.mutedForeground,
                            fontSize = 12.sp,
                        )
                    }
                }
            } else {
                items(bookmarks, key = { it.id.ifBlank { "${it.targetType}:${it.targetSlug}" } }) { bm ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                            .clickable {
                                if (bm.targetType == "OFFICE") {
                                    officeRepo.getBySlug(bm.targetSlug)?.let(onOpenOffice)
                                } else {
                                    scope.launch {
                                        val found = placeRepo.getBySlug(bm.targetSlug, officeRepo)
                                        if (found != null) {
                                            onOpenPlace(found)
                                        } else {
                                            onOpenPlaceSearch(bm.label)
                                        }
                                    }
                                }
                            }
                            .padding(12.dp),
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
                                if (bm.targetType == "PLACE") Icons.Outlined.LocationOn else Icons.Outlined.Bookmark,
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
                                    .clickable { copyCode(bm.postalCode) }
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
                                        }
                                }
                            },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, "Remove", tint = colors.mutedForeground, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (reputation.badges.isNotEmpty()) {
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.WorkspacePremium, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                            Text("Contributor Badges", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                        reputation.badges.forEach { badge ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (badge.earned) colors.statusOpen.copy(alpha = 0.08f)
                                        else colors.muted.copy(alpha = 0.5f)
                                    )
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    null,
                                    tint = if (badge.earned) colors.statusOpen else colors.mutedForeground.copy(alpha = 0.4f),
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(badge.label, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(badge.description, color = colors.mutedForeground, fontSize = 11.5.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // TAB 2: EDIT PROFILE
        if (activeTab == "edit") {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Edit, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Text("Edit Account Details", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = bioDraft,
                        onValueChange = { bioDraft = it.take(280) },
                        label = { Text("Bio (Optional)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = districtDraft,
                        onValueChange = { districtDraft = it },
                        label = { Text("Home District (e.g. Kandy, Colombo)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = phoneDraft,
                        onValueChange = { phoneDraft = it.take(24) },
                        label = { Text("Contact Phone (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Button(
                        onClick = {
                            savingProfile = true
                            scope.launch {
                                apiClient.updateProfile(
                                    name = nameDraft,
                                    bio = bioDraft,
                                    district = districtDraft,
                                    phone = phoneDraft,
                                ).onSuccess { updated ->
                                    profile = profile.copy(
                                        name = updated.name,
                                        bio = updated.bio,
                                        district = updated.district,
                                        phone = updated.phone,
                                    )
                                    onProfileUpdated(profile)
                                    Toast.makeText(context, "Profile saved", Toast.LENGTH_SHORT).show()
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
                        else Text("Save Profile Changes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // TAB 3: MY CONTRIBUTIONS
        if (activeTab == "edits") {
            if (contributions.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("No directory contributions yet", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            "Total: ${stats.totalEdits} · Approved: ${stats.approvedEdits}",
                            color = colors.mutedForeground,
                            fontSize = 12.sp,
                        )
                    }
                }
            } else {
                items(contributions, key = { it.id }) { item ->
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
                            Text(
                                text = item.postOffice?.name ?: "New Post Office",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = item.status.replace("_", " "),
                                color = when (item.status) {
                                    "APPROVED" -> colors.statusOpen
                                    "REJECTED" -> colors.primary
                                    else -> colors.statusClosing
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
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
                    }
                }
            }
        }

        // TAB 4: SECURITY, ACTIVE DEVICES & BETA
        if (activeTab == "security") {
            // Active Devices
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
                            Icon(Icons.Outlined.Devices, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                            Text("Active Devices (${sessions.size})", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                        if (sessions.any { !it.isCurrent }) {
                            Text(
                                text = "Sign out others",
                                color = colors.primary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        apiClient.revokeAllOtherSessions().onSuccess { cnt ->
                                            sessions = sessions.filter { it.isCurrent }
                                            Toast.makeText(context, "Signed out $cnt other device(s)", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                            )
                        }
                    }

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
                                    text = s.deviceName + if (s.isCurrent) " (This phone)" else "",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = listOfNotNull(s.platform, s.ipAddress).joinToString(" · "),
                                    color = colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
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
                                                apiClient.revokeSession(s.id).onSuccess {
                                                    sessions = sessions.filterNot { it.id == s.id }
                                                    Toast.makeText(context, "Device signed out", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                        .padding(6.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Change Password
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Security, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Text("Change Password", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                    OutlinedTextField(
                        value = currentPw,
                        onValueChange = { currentPw = it },
                        label = { Text("Current Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = newPw,
                        onValueChange = { newPw = it },
                        label = { Text("New Password (Min 8 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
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
                                        currentPw = ""
                                        newPw = ""
                                        Toast.makeText(context, "Password updated & other devices signed out", Toast.LENGTH_SHORT).show()
                                    }
                                    .onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                    }
                                savingPw = false
                            }
                        },
                        enabled = !savingPw && currentPw.isNotBlank() && newPw.length >= 8,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) {
                        Text(if (savingPw) "Updating..." else "Update Password", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Beta Toggle + Sign Out
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mail Routing Hub (Beta)", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            Text("Experimental postal routing & RMSC sorting tools", color = colors.mutedForeground, fontSize = 11.5.sp)
                        }
                        Switch(
                            checked = profile.mailRoutingBetaEnabled,
                            onCheckedChange = { next ->
                                scope.launch {
                                    apiClient.toggleBetaFeature(next)
                                        .onSuccess { resVal ->
                                            profile = profile.copy(mailRoutingBetaEnabled = resVal)
                                            onProfileUpdated(profile)
                                        }
                                        .onFailure { err ->
                                            Toast.makeText(context, err.message ?: "Not allowed", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                apiClient.logout()
                                onSignedOut()
                            }
                        },
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                    ) {
                        Icon(Icons.Outlined.Logout, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out of This Device", color = colors.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
