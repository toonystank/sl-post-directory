package com.toonystank.slpostdirectory.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.HolidaysEngine
import com.toonystank.slpostdirectory.data.OfficeRepository
import com.toonystank.slpostdirectory.data.PlaceRecord
import com.toonystank.slpostdirectory.data.PlaceRepository
import com.toonystank.slpostdirectory.data.PostOfficeRecord
import com.toonystank.slpostdirectory.data.VillageNearestOffice
import com.toonystank.slpostdirectory.data.formatDistanceLabel
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.components.BrutalistCard
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors

/**
 * Dedicated Native Sri Lanka Village / GN / DS Division detail page matching Web `/place/[slug]`
 * with Concept A ("Unified Stamp Spotlight"), controlling-office delivery beat resolution,
 * homonym disambiguation across districts, synced bookmarks, and full Top-5 nearest post offices.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceDetailScreen(
    place: PlaceRecord,
    officeRepo: OfficeRepository,
    placeRepo: PlaceRepository,
    isBookmarked: Boolean = false,
    onToggleBookmark: (() -> Unit)? = null,
    onOpenOffice: (PostOfficeRecord) -> Unit,
    onOpenPlace: (PlaceRecord) -> Unit,
    onBrowseDistrict: (String) -> Unit = {},
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var homonyms by remember(place.slug) { mutableStateOf<List<PlaceRecord>>(emptyList()) }
    LaunchedEffect(place.slug) {
        homonyms = placeRepo.findHomonyms(place, officeRepo, limit = 6)
    }

    val (primaryNearest, effectiveCode, viaControllingName) = remember(place.slug, place.nearestOffices) {
        place.resolveEffectivePrimary()
    }

    val localizedTitle = when (strings.code) {
        "si" -> place.nameSi.ifBlank { place.name }
        "ta" -> place.nameTa.ifBlank { place.name }
        else -> place.name
    }
    val secondaryTitle = when (strings.code) {
        "en" -> listOf(place.nameSi, place.nameTa).filter { it.isNotBlank() }.joinToString(" · ")
        else -> if (localizedTitle != place.name) place.name else ""
    }

    fun copyPostcode(code: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Postal Code", code))
        Toast.makeText(context, "Copied $code", Toast.LENGTH_SHORT).show()
    }

    fun openMapsDirections(lat: Double?, lon: Double?, label: String) {
        val originPart = if (place.latitude != 0.0 && place.longitude != 0.0) {
            "&origin=${place.latitude},${place.longitude}"
        } else ""
        val uri = if (lat != null && lon != null) {
            Uri.parse("https://www.google.com/maps/dir/?api=1$originPart&destination=$lat,$lon")
        } else {
            Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode("$label Post Office Sri Lanka")}")
        }
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            .onFailure { Toast.makeText(context, "No maps app installed", Toast.LENGTH_SHORT).show() }
    }

    fun dialPhone(phone: String) {
        val clean = phone.replace(Regex("[^0-9+]"), "")
        if (clean.isNotBlank()) {
            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))) }
        }
    }

    fun sharePlace() {
        val primaryName = primaryNearest?.office?.name.orEmpty()
        val msg = buildString {
            append("$localizedTitle (${place.district})")
            if (effectiveCode.isNotBlank()) append("\nPostal Code: $effectiveCode")
            if (primaryName.isNotBlank()) append("\nNearest Post Office: $primaryName")
            append("\nhttps://lankapost.lk/place/${place.slug}")
        }
        runCatching {
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
            }, "Share village postal code"))
        }
    }

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val horizontalPad = ((screenWidth - 780.dp) / 2).coerceAtLeast(16.dp)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Concept A: Unified Stamp Spotlight Hero Card
        item(key = "hero") {
            BrutalistCard(cornerRadius = 16.dp, shadowOffset = 4.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PostalStripeBar(type = "airmail", height = 6.dp)
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Top Meta Row: Place Type Badge + Admin Hierarchy + Save Bookmark
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.secondary)
                                        .border(1.5.dp, colors.frame, CircleShape)
                                        .padding(horizontal = 9.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Outlined.LocationOn, null, tint = colors.secondaryForeground, modifier = Modifier.size(12.dp))
                                    Text(
                                        text = place.placeType.replace("_", " "),
                                        color = colors.secondaryForeground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                                if (place.gnCode.isNotBlank()) {
                                    Text(
                                        text = "GN ${place.gnCode}",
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

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(colors.card)
                                        .border(1.dp, colors.border, CircleShape)
                                        .clickable { sharePlace() },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.Share, "Share", tint = colors.foreground, modifier = Modifier.size(15.dp))
                                }
                                if (onToggleBookmark != null) {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (isBookmarked) colors.primary.copy(alpha = 0.14f) else colors.card)
                                            .border(
                                                1.dp,
                                                if (isBookmarked) colors.primary else colors.border,
                                                CircleShape,
                                            )
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleBookmark()
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                            null,
                                            tint = if (isBookmarked) colors.primary else colors.foreground,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = if (isBookmarked) "Saved" else "Save",
                                            color = if (isBookmarked) colors.primary else colors.foreground,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }

                        // DS Division · District · Province
                        Text(
                            text = listOf(place.dsDivision, place.district, place.province)
                                .filter { it.isNotBlank() }
                                .distinct()
                                .joinToString(" · "),
                            color = colors.mutedForeground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )

                        // Title & Trilingual Script
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = localizedTitle,
                                color = colors.foreground,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.4).sp,
                                lineHeight = 30.sp,
                            )
                            if (secondaryTitle.isNotBlank()) {
                                Text(
                                    text = secondaryTitle,
                                    color = colors.mutedForeground,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        Text(
                            text = "No direct post office in $localizedTitle — Showing the nearest Sri Lanka Post offices",
                            color = colors.mutedForeground,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                        )

                        // Unified Recommended Nearest Delivery Postal Code Box
                        if (primaryNearest != null && primaryNearest.office != null) {
                            val primOffice = primaryNearest.office
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.secondary.copy(alpha = if (colors.isDark) 0.14f else 0.24f))
                                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                    .clickable { onOpenOffice(primOffice) }
                                    .padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(Icons.Outlined.CheckCircle, null, tint = colors.statusOpen, modifier = Modifier.size(13.dp))
                                            Text(
                                                text = if (viaControllingName != null) {
                                                    "NEAREST · VIA ${viaControllingName.uppercase()}"
                                                } else {
                                                    "NEAREST DELIVERY POSTAL CODE"
                                                },
                                                color = colors.statusOpen,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }
                                        Text(
                                            text = primOffice.name,
                                            color = colors.foreground,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            textDecoration = TextDecoration.Underline,
                                        )
                                        Text(
                                            text = formatDistanceLabel(primaryNearest.distanceKm, strings.code),
                                            color = colors.mutedForeground,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                        )
                                    }

                                    if (effectiveCode.isNotBlank()) {
                                        Spacer(Modifier.width(10.dp))
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.card)
                                                .border(1.5.dp, colors.frame, RoundedCornerShape(10.dp))
                                                .clickable { copyPostcode(effectiveCode) }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = effectiveCode,
                                                color = colors.foreground,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Black,
                                                letterSpacing = 1.sp,
                                            )
                                            Icon(Icons.Outlined.ContentCopy, "Copy", tint = colors.mutedForeground, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.card)
                                        .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                        .clickable { openMapsDirections(primOffice.latitude, primOffice.longitude, primOffice.name) }
                                        .padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Outlined.Directions, null, tint = colors.primary, modifier = Modifier.size(15.dp))
                                    Text("Directions to ${primOffice.name}", color = colors.foreground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Homonym Disambiguation Chips ("Also in other districts")
                        if (homonyms.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "ALSO IN OTHER DISTRICTS:",
                                    color = colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    homonyms.forEach { sib ->
                                        val (_, sibCode, _) = sib.resolveEffectivePrimary()
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(colors.background)
                                                .border(1.dp, colors.border, CircleShape)
                                                .clickable { onOpenPlace(sib) }
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(Icons.Outlined.NearMe, null, tint = colors.primary, modifier = Modifier.size(12.dp))
                                            Text(
                                                text = "${sib.name} (${sib.district} · ${sib.dsDivision})",
                                                color = colors.foreground,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            if (sibCode.isNotBlank()) {
                                                Text(
                                                    text = sibCode,
                                                    color = colors.mutedForeground,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = colors.border)

                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.Info, null, tint = colors.mutedForeground, modifier = Modifier.size(14.dp).padding(top = 1.dp))
                            Text(
                                text = "Distances are straight-line estimates. Official Sri Lanka Post delivery beats may differ — confirm with the local postmaster.",
                                color = colors.mutedForeground,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }
            }
        }

        // 2. Top-5 Nearest Post Offices Header
        item(key = "nearest_hdr") {
            Text(
                text = "NEAREST SRI LANKA POST OFFICES (${place.nearestOffices.size})",
                color = colors.mutedForeground,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }

        // 3. Top-5 Full Nearest Office Cards
        items(
            items = place.nearestOffices.mapNotNull { n -> n.office?.let { n to it } },
            key = { it.second.slug },
        ) { (hit, office) ->
            NearestOfficeDossierCard(
                hit = hit,
                office = office,
                locale = strings.code,
                onCopyCode = ::copyPostcode,
                onCall = ::dialPhone,
                onDirections = { openMapsDirections(office.latitude, office.longitude, office.name) },
                onOpenOffice = { onOpenOffice(office) },
                onOpenControlling = { slug -> officeRepo.getBySlug(slug)?.let(onOpenOffice) },
            )
        }

        if (place.district.isNotBlank()) {
            item(key = "browse_district_cta") {
                Button(
                    onClick = { onBrowseDistrict(place.district) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.card, contentColor = colors.foreground),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, colors.frame),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    Text("Browse all post offices in ${place.district} →", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NearestOfficeDossierCard(
    hit: VillageNearestOffice,
    office: PostOfficeRecord,
    locale: String,
    onCopyCode: (String) -> Unit,
    onCall: (String) -> Unit,
    onDirections: () -> Unit,
    onOpenOffice: () -> Unit,
    onOpenControlling: (String) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val statusRes = remember(office.id, locale) { HolidaysEngine.getOfficeStatus(office, locale) }
    val statusDotColor = when (statusRes.status) {
        "open" -> colors.statusOpen
        "counter-only" -> colors.statusClosing
        "holiday" -> colors.statusHoliday
        else -> colors.statusClosed
    }
    val statusText = when (statusRes.status) {
        "open" -> if (office.is24Hour) "Open 24h" else "Open"
        "counter-only" -> "Counter Only"
        "holiday" -> "Holiday"
        else -> "Closed"
    }
    val isNonDelivery = office.delivery.matches(Regex("^(no|non).*", RegexOption.IGNORE_CASE))
    val displayCode = office.postalCode.ifBlank { office.controllingCode }

    BrutalistCard(cornerRadius = 14.dp, shadowOffset = 3.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Ribbon: Role badges + Distance
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.secondary.copy(alpha = if (colors.isDark) 0.12f else 0.24f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (hit.isNearest) {
                        Text(
                            text = "NEAREST",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.primary)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (hit.isNearestDelivery) {
                        Text(
                            text = "Nearest Delivery PO",
                            color = colors.statusOpen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.statusOpen.copy(alpha = 0.14f))
                                .border(1.dp, colors.statusOpen.copy(alpha = 0.35f), CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (hit.isNearestMain) {
                        Text(
                            text = "Nearest Main PO",
                            color = colors.airBlue,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.airBlue.copy(alpha = 0.14f))
                                .border(1.dp, colors.airBlue.copy(alpha = 0.35f), CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Outlined.LocationOn, null, tint = colors.primary, modifier = Modifier.size(13.dp))
                    Text(
                        text = formatDistanceLabel(hit.distanceKm, locale),
                        color = colors.foreground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            HorizontalDivider(color = colors.border)

            // Main Office Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenOffice)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = office.name,
                                color = colors.foreground,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (office.shortCode.isNotBlank()) {
                                Text(
                                    text = office.shortCode,
                                    color = colors.foreground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(colors.muted)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = listOf(office.type, office.division).filter { it.isNotBlank() }.joinToString(" · "),
                                color = colors.mutedForeground,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(statusDotColor))
                            Text(statusText, color = statusDotColor, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        if (office.delivery.isNotBlank()) {
                            Text(
                                text = if (isNonDelivery) "Non-Delivery" else "Delivery",
                                color = if (isNonDelivery) colors.statusClosing else colors.statusOpen,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        (if (isNonDelivery) colors.statusClosing else colors.statusOpen).copy(alpha = 0.12f)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }

                    if (displayCode.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.background)
                                .border(1.2.dp, colors.border, RoundedCornerShape(8.dp))
                                .clickable { onCopyCode(displayCode) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = if (office.postalCode.isBlank() && office.controllingCode.isNotBlank()) "via $displayCode" else displayCode,
                                color = colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = if (office.postalCode.isBlank()) 12.5.sp else 15.sp,
                                fontWeight = FontWeight.Black,
                            )
                            Icon(Icons.Outlined.ContentCopy, "Copy", tint = colors.mutedForeground, modifier = Modifier.size(13.dp))
                        }
                    }
                }

                // Controlling Office Strip
                if (office.controllingName.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.muted.copy(alpha = 0.65f))
                            .clickable(enabled = office.controllingSlug.isNotBlank()) {
                                onOpenControlling(office.controllingSlug)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.AccountBalance, null, tint = colors.primary, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Controlled by: ${office.controllingName} ${office.controllingCode}".trim(),
                            color = colors.foreground,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        if (office.rmsc.isNotBlank()) {
                            Text(
                                text = office.rmsc,
                                color = colors.mutedForeground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.border)

            // Action Footer: Call | Directions | Details
            Row(modifier = Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
                if (office.phone.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { onCall(office.phone) },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Phone, null, tint = colors.primary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(office.phone, color = colors.foreground, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Box(modifier = Modifier.width(1.dp).height(22.dp).background(colors.border))
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(onClick = onDirections),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Directions, null, tint = colors.primary, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Directions", color = colors.foreground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Box(modifier = Modifier.width(1.dp).height(22.dp).background(colors.border))
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(onClick = onOpenOffice),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Details", color = colors.foreground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.mutedForeground, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
