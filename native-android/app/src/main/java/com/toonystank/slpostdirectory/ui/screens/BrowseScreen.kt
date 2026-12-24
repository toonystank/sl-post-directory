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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.HolidaysEngine
import com.toonystank.slpostdirectory.data.OfficeRepository
import com.toonystank.slpostdirectory.data.PostOfficeRecord
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.components.StatusDotBadge
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.delay

private val ALPHABET = ('A'..'Z').map { it.toString() }
private val DELIVERY_YES_REGEX = Regex("^(yes|delivery).*", RegexOption.IGNORE_CASE)
private val DELIVERY_NO_REGEX = Regex("^(no|non).*", RegexOption.IGNORE_CASE)
private val NON_PHONE_REGEX = Regex("[^0-9+]")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowseScreen(
    officeRepo: OfficeRepository,
    officesLoaded: Boolean,
    initialQuery: String,
    initialDivision: String?,
    initialOnly24Hour: Boolean = false,
    onOpenOffice: (PostOfficeRecord) -> Unit,
    onConsumeInitialFilters: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var query by remember { mutableStateOf(initialQuery) }
    var searchMode by remember { mutableStateOf("name") } // "name" | "division"
    var activeLetter by remember { mutableStateOf<String?>(null) }
    var activeDivision by remember { mutableStateOf(initialDivision) }
    var activeType by remember { mutableStateOf<String?>(null) }
    var deliveryFilter by remember { mutableStateOf<String?>(null) } // "yes" | "no" | null
    var only24Hour by remember { mutableStateOf(initialOnly24Hour) }
    var pageLimit by remember { mutableIntStateOf(60) }
    var showFiltersSheet by remember { mutableStateOf(false) }

    LaunchedEffect(initialQuery, initialDivision, initialOnly24Hour) {
        if (initialQuery.isNotBlank() || initialDivision != null || initialOnly24Hour) {
            query = initialQuery
            activeDivision = initialDivision
            only24Hour = initialOnly24Hour
            activeLetter = null
            pageLimit = 60
            onConsumeInitialFilters()
        }
    }

    var results by remember { mutableStateOf<List<PostOfficeRecord>>(emptyList()) }
    var totalCount by remember { mutableIntStateOf(0) }

    // Run 4,036-office search asynchronously on Dispatchers.Default (0 main-thread stalls while typing!)
    LaunchedEffect(
        officesLoaded, query, searchMode, activeLetter, activeDivision, activeType, deliveryFilter, only24Hour, pageLimit,
    ) {
        if (!officesLoaded) {
            results = emptyList()
            totalCount = 0
            return@LaunchedEffect
        }
        if (query.isNotEmpty()) {
            delay(70)
        }
        val (found, total) = officeRepo.searchAsync(
            query = query,
            mode = searchMode,
            letter = activeLetter,
            division = activeDivision,
            officeType = activeType,
            deliveryFilter = deliveryFilter,
            only24Hour = only24Hour,
            limit = pageLimit,
        )
        results = found
        totalCount = total
    }

    val activeFilterCount = listOfNotNull(
        activeLetter, activeDivision, activeType, deliveryFilter, if (only24Hour) "24h" else null,
    ).size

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
                .padding(horizontal = 16.dp, vertical = 10.dp),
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
                                text = if (searchMode == "division") "Town, city or division..." else "Office name or postcode...",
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
                    Text(
                        text = "%,d offices".format(totalCount),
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
                                pageLimit = 60
                            },
                        )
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
                items(ALPHABET) { ch ->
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

        if (results.isEmpty() && officesLoaded) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Nothing in the mailbag", color = colors.foreground, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "No post office matches that filter. Try clearing your search or filters.",
                        color = colors.mutedForeground,
                        fontSize = 13.sp,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(results, key = { it.id }, contentType = { "office_card" }) { office ->
                    PostOfficeCardItem(
                        office = office,
                        officeRepo = officeRepo,
                        onOpenOffice = onOpenOffice,
                        onCallPhone = { phone ->
                            val clean = phone.replace(NON_PHONE_REGEX, "")
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
                        },
                    )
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
                            },
                        )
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostOfficeCardItem(
    office: PostOfficeRecord,
    officeRepo: OfficeRepository,
    onOpenOffice: (PostOfficeRecord) -> Unit,
    onCallPhone: (String) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var copied by remember { mutableStateOf(false) }
    var subsExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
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
    val isDeliveryYes = remember(office.delivery) { DELIVERY_YES_REGEX.matches(office.delivery) }
    val isDeliveryNo = remember(office.delivery) { DELIVERY_NO_REGEX.matches(office.delivery) }
    val metaLine = listOf(
        if (office.grade.isNotBlank()) "${office.type} · ${office.grade}" else office.type,
        office.division,
    ).filter { it.isNotBlank() }.joinToString(" · ")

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

                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (metaLine.isNotBlank()) {
                            Text(text = metaLine, color = colors.mutedForeground, fontSize = 12.sp)
                        }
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
                                Text(strings.deliveryShort, color = colors.foreground, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                                Text(strings.nonDeliveryShort, color = colors.foreground, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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

            // Controlling Office & RMSC Strip
            if (office.controllingName.isNotBlank() || office.rmsc.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.muted.copy(alpha = 0.55f))
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (office.controllingName.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    officeRepo.getBySlug(office.controllingSlug)?.let(onOpenOffice)
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Outlined.AccountBalance, null, tint = colors.primary, modifier = Modifier.size(13.dp))
                            Text(
                                text = "${strings.controlledBy}: ",
                                color = colors.mutedForeground,
                                fontSize = 11.sp,
                            )
                            Text(
                                text = office.controllingName,
                                color = colors.foreground,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Text(
                            text = "RMSC: ${office.rmsc}",
                            color = colors.foreground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (office.controllingName.isNotBlank() && office.rmsc.isNotBlank()) {
                        Text(
                            text = office.rmsc,
                            color = colors.mutedForeground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // Expandable Sub-Offices Drawer
            if (office.controlledOffices.isNotEmpty()) {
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
                        text = "${office.controlledOffices.size} ${strings.controlsSubs}",
                        color = colors.mutedForeground,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (subsExpanded) {
                    Column(
                        modifier = Modifier
                            .padding(start = 6.dp, top = 4.dp)
                            .border(BorderStroke(0.dp, colors.background))
                            .padding(start = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        office.controlledOffices.take(8).forEach { sub ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { officeRepo.getBySlug(sub.slug)?.let(onOpenOffice) }
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(sub.name, color = colors.foreground, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    sub.postalCode.ifBlank { "—" },
                                    color = colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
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
        ) {
            if (office.phone.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onCallPhone(office.phone) }
                        .padding(vertical = 9.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Phone, null, tint = colors.primary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = office.phone,
                        color = colors.foreground,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(36.dp)
                        .background(colors.border),
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenOffice(office) }
                    .padding(vertical = 9.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(strings.details, color = colors.foreground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.mutedForeground, modifier = Modifier.size(16.dp))
            }
        }
    }
}
