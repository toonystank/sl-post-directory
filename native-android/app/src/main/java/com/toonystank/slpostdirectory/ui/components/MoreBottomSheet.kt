package com.toonystank.slpostdirectory.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.BuildConfig
import com.toonystank.slpostdirectory.data.AuthSessionState
import com.toonystank.slpostdirectory.data.StaffStationDto
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoreBottomSheet(
    totalOffices: Int,
    totalPlaces: Int = 66533,
    authSession: AuthSessionState = AuthSessionState(),
    staffStation: StaffStationDto? = null,
    locale: String,
    themeMode: String,
    currency: String,
    lkrPerUsd: Double,
    apiBaseUrl: String,
    defaultApiBaseUrl: String,
    isSyncingOffline: Boolean = false,
    onSyncOfflineData: () -> Unit = {},
    onOpenBrowse: () -> Unit = {},
    onOpenRouting: () -> Unit = {},
    onOpenNews: () -> Unit = {},
    onOpenStaffStation: () -> Unit = {},
    onClearStaffStation: () -> Unit = {},
    onOpenLogin: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenAdmin: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onSetLocale: (String) -> Unit,
    onSetThemeMode: (String) -> Unit,
    onSetCurrency: (String) -> Unit,
    onSaveApiBaseUrl: (String) -> Unit,
    onResetApiBaseUrl: () -> Unit,
    onTestServerUrl: suspend (String) -> Result<String>,
    onDismiss: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var urlDraft by remember(apiBaseUrl) { mutableStateOf(apiBaseUrl) }
    var testMessage by remember { mutableStateOf<String?>(null) }
    var testOk by remember { mutableStateOf(true) }
    var testing by remember { mutableStateOf(false) }

    fun openExternal(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background,
        contentColor = colors.foreground,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(strings.moreTitle, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }

            // 1. Offline Pack + Live Sync Card (matches Web MoreSheet)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("OFFLINE & LIVE SYNC", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.CheckCircle, null, tint = colors.statusOpen, modifier = Modifier.size(14.dp))
                            Text("Ready Offline", color = colors.statusOpen, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Text(
                        text = "%,d post offices · %,d villages · 2026 tariffs · EN / සිං / த".format(
                            totalOffices.coerceAtLeast(4036),
                            totalPlaces.coerceAtLeast(66533),
                        ),
                        color = colors.foreground,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedButton(
                        onClick = onSyncOfflineData,
                        enabled = !isSyncingOffline,
                        border = BorderStroke(1.dp, colors.border),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(36.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    ) {
                        Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isSyncingOffline) "Syncing live data..." else "Sync Latest Offices & Tariffs",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // 2. Preferences Card (Language, Appearance, Currency)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.language, color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.muted).padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf("en" to "English", "si" to "සිංහල", "ta" to "தமிழ்").forEach { (code, lbl) ->
                                val act = locale == code
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (act) colors.card else Color.Transparent)
                                        .clickable { onSetLocale(code) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(lbl, color = if (act) colors.foreground else colors.mutedForeground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.appearance, color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.muted).padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                Triple("light", strings.light, Icons.Outlined.LightMode),
                                Triple("dark", strings.dark, Icons.Outlined.DarkMode),
                                Triple("system", strings.system, Icons.Outlined.PhoneAndroid),
                            ).forEach { (mode, lbl, icon) ->
                                val act = themeMode == mode
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (act) colors.card else Color.Transparent)
                                        .clickable { onSetThemeMode(mode) },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(icon, null, tint = if (act) colors.foreground else colors.mutedForeground, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(lbl, color = if (act) colors.foreground else colors.mutedForeground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(strings.currency, color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("1 USD ≈ Rs. ${lkrPerUsd.toInt()}", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.muted).padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf("LKR" to "Rs LKR", "USD" to "$ USD").forEach { (code, lbl) ->
                                val act = currency == code
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (act) colors.card else Color.Transparent)
                                        .clickable { onSetCurrency(code) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(lbl, color = if (act) colors.foreground else colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Postal Staff Duty Station (when Mail Routing Beta enabled or already pinned)
            if (authSession.user?.mailRoutingBetaEnabled == true || staffStation != null) {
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.LocationOn, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                Text("POSTAL DUTY STATION", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (staffStation == null) "Set Station" else "Change",
                                    color = colors.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { onDismiss(); onOpenStaffStation() },
                                )
                                if (staffStation != null) {
                                    Text(
                                        text = "Clear",
                                        color = colors.mutedForeground,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { onClearStaffStation() },
                                    )
                                }
                            }
                        }
                        if (staffStation != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.statusOpen.copy(alpha = 0.12f))
                                    .border(1.dp, colors.statusOpen.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                            ) {
                                Text(
                                    text = staffStation.name + if (staffStation.shortCode.isNotBlank()) " [${staffStation.shortCode}]" else "",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                                Text(
                                    text = listOf(staffStation.postalCode, staffStation.division, staffStation.rmsc)
                                        .filter { it.isNotBlank() }.joinToString(" · "),
                                    color = colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                )
                            }
                        } else {
                            Text(
                                text = "Pin your duty post office for 1-tap dispatch routing and bag labels.",
                                color = colors.mutedForeground,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }

            // 4. Quick Links & Account Card (matching Web MoreSheet)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDismiss(); onOpenBrowse() }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Outlined.FolderOpen, null, tint = colors.mutedForeground, modifier = Modifier.size(19.dp))
                        Text("Browse Directory", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDismiss(); onOpenRouting() }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Outlined.AltRoute, null, tint = colors.primary, modifier = Modifier.size(19.dp))
                            Text("Post Routes / Mail Routing", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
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
                    HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDismiss(); onOpenNews() }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Outlined.Newspaper, null, tint = colors.mutedForeground, modifier = Modifier.size(19.dp))
                        Text("Postal News & Guides", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    HorizontalDivider(color = colors.border.copy(alpha = 0.6f))

                    if (authSession.isLoggedIn && authSession.user != null) {
                        val u = authSession.user
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onDismiss(); onOpenProfile() }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(u.name.firstOrNull()?.uppercaseChar()?.toString() ?: "U", color = Color.White, fontWeight = FontWeight.ExtraBold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(u.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Profile, Saved & Devices", color = colors.mutedForeground, fontSize = 11.5.sp)
                            }
                        }
                        if (authSession.isStaff) {
                            HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onDismiss(); onOpenAdmin() }
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(Icons.Outlined.AdminPanelSettings, null, tint = colors.primary, modifier = Modifier.size(19.dp))
                                Text("Mission Control (Admin Desk)", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onDismiss(); onSignOut() }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Outlined.Logout, null, tint = colors.primary, modifier = Modifier.size(19.dp))
                            Text("Sign Out", color = colors.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onDismiss(); onOpenLogin() }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Outlined.Login, null, tint = colors.primary, modifier = Modifier.size(19.dp))
                            Text("Sign In / Create Account", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 5. Configurable Backend API Server URL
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
                    Text(strings.serverConfig, color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Used for live tracking, news, sync, and account sessions.",
                        color = colors.mutedForeground,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.background)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        BasicTextField(
                            value = urlDraft,
                            onValueChange = { urlDraft = it; testMessage = null },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            cursorBrush = SolidColor(colors.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onSaveApiBaseUrl(urlDraft)
                                testOk = true
                                testMessage = "Saved server URL"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.primaryForeground),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) { Text("Save", fontWeight = FontWeight.Bold, fontSize = 12.5.sp) }
                        Button(
                            onClick = {
                                testing = true
                                testMessage = "Testing..."
                                scope.launch {
                                    val res = onTestServerUrl(urlDraft)
                                    testing = false
                                    testOk = res.isSuccess
                                    testMessage = res.fold(onSuccess = { it }, onFailure = { "Error: ${it.message}" })
                                }
                            },
                            enabled = !testing,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.background, contentColor = colors.foreground),
                            border = BorderStroke(1.dp, colors.border),
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("Test", fontWeight = FontWeight.Bold, fontSize = 12.5.sp) }
                        Button(
                            onClick = {
                                onResetApiBaseUrl()
                                urlDraft = defaultApiBaseUrl
                                testOk = true
                                testMessage = "Reset to default"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.background, contentColor = colors.mutedForeground),
                            border = BorderStroke(1.dp, colors.border),
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("Reset", fontWeight = FontWeight.Bold, fontSize = 12.5.sp) }
                    }
                    if (!testMessage.isNullOrBlank()) {
                        Text(
                            text = testMessage!!,
                            color = if (testOk) colors.statusOpen else colors.primary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // 6. About & Legal Links Card (matches Web MoreSheet + Play Store compliance)
            item {
                val base = apiBaseUrl.trimEnd('/')
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp)),
                ) {
                    PostalStripeBar(type = "airmail", height = 6.dp)
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.aboutTitle, color = colors.foreground, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Text(strings.disclaimer, color = colors.mutedForeground, fontSize = 12.sp, lineHeight = 17.sp)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                "GitHub" to "https://github.com/toonystank/sl-post-directory",
                                "About & Contact" to "$base/about",
                                "Privacy Policy" to "$base/privacy",
                                "Terms of Use" to "$base/terms",
                            ).forEach { (label, url) ->
                                Text(
                                    text = label,
                                    color = colors.foreground,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = TextDecoration.Underline,
                                    modifier = Modifier.clickable { openExternal(url) },
                                )
                            }
                        }
                        Text(
                            text = "Lanka Post Android v${BuildConfig.VERSION_NAME}",
                            color = colors.mutedForeground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                        )
                    }
                }
            }
        }
    }
}
