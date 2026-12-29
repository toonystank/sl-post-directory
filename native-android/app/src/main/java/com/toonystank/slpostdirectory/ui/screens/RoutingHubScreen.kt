package com.toonystank.slpostdirectory.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.AuthSessionState
import com.toonystank.slpostdirectory.data.MailRoutingEngine
import com.toonystank.slpostdirectory.data.OfficeRepository
import com.toonystank.slpostdirectory.data.PostOfficeRecord
import com.toonystank.slpostdirectory.data.SortingQuizQuestion
import com.toonystank.slpostdirectory.data.StaffStationDto
import com.toonystank.slpostdirectory.ui.components.BrutalistCard
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors

/**
 * Full native Post Routes Hub (Beta) matching Web /routing (RoutingHubClient.tsx):
 * 1. Route & Bag Finder (Origin + Destination, Bag Label, Hop Chain, Warnings)
 * 2. Hubs & Prefixes (14 CME/RMSC/TPO Sorting Hubs + 27 Prefix Zones)
 * 3. Field Guide (Official SL Post sorting rules)
 * 4. Sorting Quiz (Interactive postcode & RMSC sorting practice)
 */
@Composable
fun RoutingHubScreen(
    authSession: AuthSessionState,
    officeRepo: OfficeRepository,
    staffStation: StaffStationDto?,
    initialDestinationSlug: String? = null,
    onOpenLogin: () -> Unit,
    onOpenProfileLabs: () -> Unit,
    onOpenOffice: (PostOfficeRecord) -> Unit,
    onOpenStaffStationPicker: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val context = LocalContext.current
    val user = authSession.user
    val hasBetaAccess = authSession.isStaff || (user?.mailRoutingBetaEnabled == true && user.mailRoutingBetaAvailable)

    if (!hasBetaAccess) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(colors.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                BrutalistCard(cornerRadius = 16.dp, shadowOffset = 4.dp) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        PostalStripeBar(type = "airmail", height = 6.dp)
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.AltRoute, null, tint = colors.primary, modifier = Modifier.size(22.dp))
                                Text("Post Routes Hub", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = colors.foreground)
                                Text(
                                    text = "BETA",
                                    color = Color(0xFF9A6F00),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(colors.secondary.copy(alpha = 0.28f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = "Plan Sri Lanka Post mail-bag dispatch routes, CME/RMSC transit chains, postal prefix zones (00–91), and practice sorting quizzes.",
                                color = colors.mutedForeground,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                            )
                            if (!authSession.isLoggedIn) {
                                Button(
                                    onClick = onOpenLogin,
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                ) {
                                    Text("Sign In to Opt Into Routing Beta", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Button(
                                    onClick = onOpenProfileLabs,
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                ) {
                                    Text("Enable Mail Routing Beta in Profile Labs →", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    var activeTab by remember { mutableStateOf("route") } // route | hubs | guide | quiz
    var originOffice by remember(staffStation?.slug) {
        mutableStateOf(staffStation?.slug?.let { officeRepo.getBySlug(it) })
    }
    var destOffice by remember(initialDestinationSlug) {
        mutableStateOf(
            initialDestinationSlug?.let { officeRepo.getBySlug(it) }
                ?: officeRepo.searchWithSuggestions("Kandy", limit = 1).offices.firstOrNull(),
        )
    }
    var pickingTarget by remember { mutableStateOf<String?>(null) } // "origin" | "dest"
    var prefixQuery by remember { mutableStateOf("") }

    // Quiz state
    var quizQuestions by remember {
        mutableStateOf<List<SortingQuizQuestion>>(
            MailRoutingEngine.generateSortingQuiz(officeRepo.getCachedOfficesSync(), 5),
        )
    }
    var quizIndex by remember { mutableIntStateOf(0) }
    var selectedAnswer by remember { mutableStateOf<Int?>(null) }
    var quizScore by remember { mutableIntStateOf(0) }

    val routePlan = remember(originOffice?.slug, destOffice?.slug) {
        destOffice?.let { dest ->
            MailRoutingEngine.computeMailRoute(originOffice, dest, officeRepo.getCachedOfficesSync())
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Dark Espresso Hero Banner
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(DeskEspresso)
                    .border(1.dp, DeskEspressoBorder, RoundedCornerShape(18.dp)),
            ) {
                PostalStripeBar(type = "airmail", height = 5.dp)
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "POSTAL OPERATIONS · BETA LABS",
                            color = DeskGold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(DeskEspressoRaised)
                                .border(1.dp, DeskEspressoBorder, CircleShape)
                                .clickable(onClick = onOpenStaffStationPicker)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Outlined.LocationOn, null, tint = DeskGold, modifier = Modifier.size(13.dp))
                            Text(
                                text = staffStation?.name ?: "Pin Duty Station",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        text = "Sri Lanka Post Mail Routing Hub",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Compute CME/RMSC transit chains, sorting bag labels, prefix zones (00–91), and staff sorting drills offline.",
                        color = Color(0xFFCFC4B4),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
        }

        // 2. 4-Tab Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "route" to "Route & Bag",
                    "hubs" to "Hubs & Prefixes",
                    "guide" to "Field Guide",
                    "quiz" to "Sorting Quiz",
                ).forEach { (id, lbl) ->
                    val active = activeTab == id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (active) colors.primary else colors.card)
                            .border(1.dp, if (active) colors.primary else colors.border, RoundedCornerShape(11.dp))
                            .clickable { activeTab = id }
                            .padding(horizontal = 13.dp, vertical = 9.dp),
                    ) {
                        Text(lbl, color = if (active) Color.White else colors.foreground, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // ===== TAB 1: ROUTE & BAG FINDER =====
        if (activeTab == "route") {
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
                    RouteEndpointPickerRow(
                        label = "ORIGIN OFFICE (OPTIONAL)",
                        office = originOffice,
                        placeholder = "Any origin (Inbound CME chain)",
                        onPick = { pickingTarget = "origin" },
                        onClear = if (originOffice != null) { { originOffice = null } } else null,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        OutlinedButton(
                            onClick = {
                                val tmp = originOffice
                                originOffice = destOffice
                                destOffice = tmp
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp),
                        ) {
                            Icon(Icons.Outlined.SwapVert, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Swap", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    RouteEndpointPickerRow(
                        label = "DESTINATION OFFICE *",
                        office = destOffice,
                        placeholder = "Select destination post office...",
                        onPick = { pickingTarget = "dest" },
                        onClear = null,
                    )
                }
            }

            if (routePlan != null) {
                item {
                    BrutalistCard(cornerRadius = 16.dp, shadowOffset = 3.dp) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            PostalStripeBar(type = "par_avion", height = 5.dp)
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = routePlan.scopeLabel.uppercase(),
                                        color = colors.primary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = routePlan.destinationCode,
                                        color = colors.foreground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                }

                                // Official Bag Label Card
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.secondary.copy(alpha = if (colors.isDark) 0.16f else 0.25f))
                                        .border(1.5.dp, colors.frame.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "DISPATCH BAG LABEL",
                                        color = colors.mutedForeground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = routePlan.bagLabel,
                                        color = colors.foreground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        lineHeight = 18.sp,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("Bag Label", routePlan.bagLabel))
                                                Toast.makeText(context, "Copied bag label!", Toast.LENGTH_SHORT).show()
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f).height(36.dp),
                                            contentPadding = PaddingValues(0.dp),
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Copy Label", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, "${routePlan.bagLabel}\nRoute: ${routePlan.hops.joinToString(" → ") { it.label }}")
                                                }
                                                runCatching { context.startActivity(Intent.createChooser(share, "Share Bag Route")) }
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f).height(36.dp),
                                            contentPadding = PaddingValues(0.dp),
                                        ) {
                                            Icon(Icons.Outlined.Share, null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Share Route", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                // Warnings
                                routePlan.warning?.let { w ->
                                    RouteNoticeBanner(w, colors.statusClosing)
                                }
                                routePlan.duplicateNote?.let { dup ->
                                    RouteNoticeBanner(dup, colors.primary)
                                }

                                // Hop-by-hop visual chain
                                Text(
                                    text = "TRANSIT CHAIN (${routePlan.hops.size} HOPS)",
                                    color = colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                routePlan.hops.forEachIndexed { idx, hop ->
                                    val targetRecord = hop.slug?.let { officeRepo.getBySlug(it) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.background)
                                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                            .then(if (targetRecord != null) Modifier.clickable { onOpenOffice(targetRecord) } else Modifier)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (idx == routePlan.hops.lastIndex) colors.statusOpen
                                                    else if (idx == 0) colors.primary
                                                    else DeskEspresso,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("${idx + 1}", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(hop.label, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = colors.foreground)
                                            Text(
                                                text = listOf(hop.role, hop.code.takeIf { it.isNotBlank() }).filterNotNull().joinToString(" · "),
                                                color = colors.mutedForeground,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.5.sp,
                                            )
                                        }
                                        if (targetRecord != null) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.mutedForeground, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ===== TAB 2: HUBS & PREFIX ZONES =====
        if (activeTab == "hubs") {
            item {
                Text("14 SORTING HUBS (CME · RMSC · TPO)", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.mutedForeground)
            }
            items(MailRoutingEngine.SORTING_HUBS, key = { it.id }) { hub ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Hub, null, tint = if (hub.kind == "CME") colors.primary else colors.statusOpen, modifier = Modifier.size(18.dp))
                        Column {
                            Text(hub.name, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, color = colors.foreground)
                            Text("${hub.kind} · ${hub.region}", fontSize = 11.5.sp, color = colors.mutedForeground)
                        }
                    }
                    Text(
                        text = hub.code,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        color = colors.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.muted)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text("27 POSTAL PREFIX ZONES (00xxx – 91xxx)", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.mutedForeground)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = prefixQuery,
                    onValueChange = { prefixQuery = it },
                    placeholder = { Text("Filter prefix (e.g. 20, Kandy, Galle)...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
            }

            val filteredZones = MailRoutingEngine.POSTAL_PREFIX_ZONES.filter { z ->
                val q = prefixQuery.trim().lowercase()
                q.isBlank() || z.prefix.contains(q) || z.region.lowercase().contains(q) || z.hub.lowercase().contains(q)
            }
            items(filteredZones, key = { it.prefix }) { z ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(DeskEspresso)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text("${z.prefix}xxx", color = DeskGold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(z.region, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = colors.foreground)
                        Text(z.hub, fontSize = 11.5.sp, color = colors.mutedForeground)
                    }
                }
            }
        }

        // ===== TAB 3: FIELD GUIDE =====
        if (activeTab == "guide") {
            val rules = listOf(
                "1. Postcode Prefix Routing (First 2 Digits)" to
                    "Every Sri Lanka 5-digit postcode begins with a 2-digit district prefix (00–01 Colombo, 10–12 Western, 20–22 Central, 30–32 Eastern, 40–43 Northern, 50–51 North Central, 60–61 North Western, 70–71 Sabaragamuwa, 80–82 Southern, 90–91 Uva). First-pass sorting splits mail into these regional bags.",
                "2. Central Mail Exchange (CME 01000)" to
                    "Cross-province mail routes via Colombo Central Mail Exchange unless a direct regional RMSC or TPO railway/highway trunk exists between neighboring hubs.",
                "3. Same Controlling Office Beats" to
                    "Sub Post Offices (SPOs) under the same Controlling Post Office (Main PO) exchange local mail directly through their controlling office without dispatching back to the RMSC.",
                "4. Non-Delivery Sub Post Offices" to
                    "Non-delivery SPOs handle counter acceptance, bill payments, and postal banking, while physical street delivery is performed by their Controlling Post Office. Always verify the controlling office on street-addressed parcels.",
                "5. Duplicate Place & Office Names" to
                    "Many villages and Sub Post Offices share names across districts (e.g., Weligama, Medagama, Bowala). Always verify both the 5-digit postcode and Postal Division before bagging.",
            )
            items(rules) { (title, body) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = colors.foreground)
                    Text(body, fontSize = 12.5.sp, color = colors.mutedForeground, lineHeight = 18.sp)
                }
            }
        }

        // ===== TAB 4: SORTING QUIZ =====
        if (activeTab == "quiz") {
            item {
                if (quizQuestions.isEmpty()) {
                    Text("Load the offline office directory first to run the sorting quiz.", color = colors.mutedForeground)
                } else if (quizIndex >= quizQuestions.size) {
                    BrutalistCard(cornerRadius = 16.dp, shadowOffset = 3.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.School, null, tint = colors.statusOpen, modifier = Modifier.size(36.dp))
                            Text("Drill Complete!", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = colors.foreground)
                            Text(
                                text = "Score: $quizScore / ${quizQuestions.size}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = colors.primary,
                            )
                            Button(
                                onClick = {
                                    quizQuestions = MailRoutingEngine.generateSortingQuiz(officeRepo.getCachedOfficesSync(), 5)
                                    quizIndex = 0
                                    selectedAnswer = null
                                    quizScore = 0
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start New Sorting Drill", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    val q = quizQuestions[quizIndex]
                    BrutalistCard(cornerRadius = 16.dp, shadowOffset = 3.dp) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(q.badge, color = colors.primary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                Text("Q${quizIndex + 1}/${quizQuestions.size} · Score $quizScore", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = colors.mutedForeground)
                            }
                            Text(q.prompt, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp, color = colors.foreground, lineHeight = 21.sp)

                            q.options.forEachIndexed { optIdx, opt ->
                                val answered = selectedAnswer != null
                                val isChosen = selectedAnswer == optIdx
                                val isRight = optIdx == q.correctIndex
                                val bg = when {
                                    answered && isRight -> colors.statusOpen.copy(alpha = 0.16f)
                                    answered && isChosen && !isRight -> colors.primary.copy(alpha = 0.14f)
                                    else -> colors.background
                                }
                                val border = when {
                                    answered && isRight -> colors.statusOpen
                                    answered && isChosen && !isRight -> colors.primary
                                    else -> colors.border
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bg)
                                        .border(1.5.dp, border, RoundedCornerShape(10.dp))
                                        .clickable(enabled = !answered) {
                                            selectedAnswer = optIdx
                                            if (optIdx == q.correctIndex) quizScore++
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(opt, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = colors.foreground)
                                    if (answered && isRight) {
                                        Icon(Icons.Outlined.CheckCircle, null, tint = colors.statusOpen, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            if (selectedAnswer != null) {
                                Text(q.explanation, fontSize = 12.5.sp, color = colors.mutedForeground)
                                Button(
                                    onClick = {
                                        quizIndex++
                                        selectedAnswer = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeskEspresso, contentColor = DeskGold),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(if (quizIndex == quizQuestions.lastIndex) "See Score" else "Next Question →", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Office Picker Modal for Origin / Destination
    if (pickingTarget != null) {
        OfficeSelectorSheet(
            title = if (pickingTarget == "origin") "Select Origin Post Office" else "Select Destination Post Office",
            officeRepo = officeRepo,
            onDismiss = { pickingTarget = null },
            onSelect = { office ->
                if (pickingTarget == "origin") originOffice = office else destOffice = office
                pickingTarget = null
            },
        )
    }
}

@Composable
private fun RouteEndpointPickerRow(
    label: String,
    office: PostOfficeRecord?,
    placeholder: String,
    onPick: () -> Unit,
    onClear: (() -> Unit)?,
) {
    val colors = LocalLankaPostColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.mutedForeground)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.background)
                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                .clickable(onClick = onPick)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = office?.name ?: placeholder,
                    fontWeight = if (office != null) FontWeight.ExtraBold else FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = if (office != null) colors.foreground else colors.mutedForeground,
                )
                if (office != null) {
                    Text(
                        text = listOf(office.postalCode, office.division, office.rmsc).filter { it.isNotBlank() }.joinToString(" · "),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = colors.mutedForeground,
                    )
                }
            }
            if (onClear != null) {
                IconButton(onClick = onClear, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Outlined.Close, "Clear", tint = colors.mutedForeground, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun RouteNoticeBanner(text: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Outlined.WarningAmber, null, tint = accent, modifier = Modifier.size(16.dp))
        Text(text, fontSize = 12.sp, color = accent, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffStationPickerSheet(
    currentStation: StaffStationDto?,
    officeRepo: OfficeRepository,
    onSelectStation: (StaffStationDto) -> Unit,
    onClearStation: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    var query by remember { mutableStateOf("") }
    val matches = remember(query) {
        officeRepo.searchWithSuggestions(query.ifBlank { "Colombo" }, limit = 30).offices
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Pin Duty Post Office", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = colors.foreground)
                    Text("Pre-fills origin for routing & highlights home office.", fontSize = 12.sp, color = colors.mutedForeground)
                }
                if (currentStation != null) {
                    Text(
                        text = "Clear",
                        color = colors.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        modifier = Modifier.clickable { onClearStation(); onDismiss() },
                    )
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search post office name or postcode...") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(340.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(matches, key = { it.slug }) { o ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.card)
                            .border(1.dp, if (currentStation?.slug == o.slug) colors.statusOpen else colors.border, RoundedCornerShape(10.dp))
                            .clickable {
                                onSelectStation(
                                    StaffStationDto(
                                        id = o.id,
                                        slug = o.slug,
                                        name = o.name,
                                        postalCode = o.postalCode.ifBlank { o.controllingCode },
                                        shortCode = o.shortCode,
                                        division = o.division,
                                        rmsc = o.rmsc,
                                    ),
                                )
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(o.name, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = colors.foreground)
                            Text(listOf(o.type, o.division).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 11.5.sp, color = colors.mutedForeground)
                        }
                        Text(o.postalCode.ifBlank { "—" }, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, color = colors.primary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OfficeSelectorSheet(
    title: String,
    officeRepo: OfficeRepository,
    onDismiss: () -> Unit,
    onSelect: (PostOfficeRecord) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    var query by remember { mutableStateOf("") }
    val matches = remember(query) {
        officeRepo.searchWithSuggestions(query, limit = 30).offices
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = colors.foreground)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search name, postcode or short code...") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(matches, key = { it.slug }) { o ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .clickable { onSelect(o) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(o.name, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = colors.foreground)
                            Text(listOf(o.division, o.rmsc).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 11.5.sp, color = colors.mutedForeground)
                        }
                        Text(o.postalCode.ifBlank { "—" }, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, color = colors.primary)
                    }
                }
            }
        }
    }
}
