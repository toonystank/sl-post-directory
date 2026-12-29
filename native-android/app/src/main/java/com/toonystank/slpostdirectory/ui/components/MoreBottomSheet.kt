package com.toonystank.slpostdirectory.ui.components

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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.AuthSessionState
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreBottomSheet(
    totalOffices: Int,
    totalPlaces: Int = 66533,
    authSession: AuthSessionState = AuthSessionState(),
    locale: String,
    themeMode: String,
    currency: String,
    lkrPerUsd: Double,
    apiBaseUrl: String,
    defaultApiBaseUrl: String,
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var urlDraft by remember(apiBaseUrl) { mutableStateOf(apiBaseUrl) }
    var testMessage by remember { mutableStateOf<String?>(null) }
    var testOk by remember { mutableStateOf(true) }
    var testing by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background,
        contentColor = colors.foreground,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(strings.moreTitle, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }

            // 0. Style 1 Account & Control Desk Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1E1915))
                        .border(1.dp, Color(0xFF332B24), RoundedCornerShape(16.dp)),
                ) {
                    PostalStripeBar(type = "airmail", height = 5.dp)
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (authSession.isLoggedIn && authSession.user != null) {
                            val u = authSession.user
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = u.name.firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.name, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp)
                                    Text(
                                        text = "${u.email} · ${u.role.replace("_", " ")}",
                                        color = Color(0xFFCFC4B4),
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onDismiss(); onOpenProfile() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f), contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(Icons.Outlined.Person, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Profile & Saved", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                if (authSession.isStaff) {
                                    Button(
                                        onClick = { onDismiss(); onOpenAdmin() },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF5B700), contentColor = Color(0xFF1E1915)),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Outlined.AdminPanelSettings, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Admin Desk", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                            Button(
                                onClick = { onDismiss(); onSignOut() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color(0xFFFCA5A5)),
                                border = BorderStroke(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(38.dp),
                            ) {
                                Icon(Icons.Outlined.Logout, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sign Out", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text(
                                text = "ACCOUNT & CONTROL DESK",
                                color = Color(0xFFF5B700),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Sign in to sync saved post offices & villages, track edits, or open the Admin Panel.",
                                color = Color(0xFFE5DBC9),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                            Button(
                                onClick = { onDismiss(); onOpenLogin() },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(42.dp),
                            ) {
                                Icon(Icons.Outlined.Login, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sign In / Create Account", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // 1. Offline Pack Status Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("NATIVE OFFLINE PACK", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.CheckCircle, null, tint = colors.statusOpen, modifier = Modifier.size(14.dp))
                            Text("Bundled in APK", color = colors.statusOpen, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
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
                    // Language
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

                    // Appearance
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

                    // Currency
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

            // 3. Configurable Backend API Server URL (for easy future hosting migration!)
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
                        text = "Used for live COD/SLP/UPU tracking, RSS news, and LKR/USD rates. Change anytime when migrating hosting.",
                        color = colors.mutedForeground,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.background)
                            .border(1.5.dp, colors.frame, RoundedCornerShape(10.dp))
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
                        ) {
                            Text("Save", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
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
                        ) {
                            Text("Test", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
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
                        ) {
                            Text("Reset", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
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

            // 4. About Card with Airmail Stripe
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp)),
                ) {
                    PostalStripeBar(type = "airmail", height = 6.dp)
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.aboutTitle, color = colors.foreground, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Text(strings.disclaimer, color = colors.mutedForeground, fontSize = 12.sp, lineHeight = 17.sp)
                        Text(
                            text = "Lanka Post Native Android v2.0",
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
