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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import com.toonystank.slpostdirectory.data.PostOfficeRecord
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.components.BrutalistCard
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.components.PostmarkStamp
import com.toonystank.slpostdirectory.ui.components.StatusDotBadge
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.delay

@Composable
fun OfficeDetailScreen(
    office: PostOfficeRecord,
    officeRepo: OfficeRepository,
    onOpenOffice: (PostOfficeRecord) -> Unit,
    onOpenDivision: (String) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    val statusRes = remember(office.id, strings.code) { HolidaysEngine.getOfficeStatus(office, strings.code) }
    val statusLabel = when (statusRes.status) {
        "open" -> if (office.is24Hour) strings.statusOpen24h else strings.statusOpen
        "counter-only" -> strings.statusCounterOnly
        "holiday" -> statusRes.holidayName ?: strings.statusHoliday
        else -> strings.statusClosed
    }
    val isNonDelivery = office.delivery.matches(Regex("^(no|non).*", RegexOption.IGNORE_CASE))

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Hero Stamp Dossier Card
        item {
            BrutalistCard(cornerRadius = 16.dp, shadowOffset = 4.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PostalStripeBar(type = "airmail", height = 6.dp)
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = if (office.grade.isNotBlank()) "${office.type} · ${office.grade}" else office.type,
                                        color = colors.foreground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(colors.muted)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                    if (office.shortCode.isNotBlank()) {
                                        Text(
                                            text = office.shortCode,
                                            color = colors.foreground,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .border(1.dp, colors.frame, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = office.name,
                                    color = colors.foreground,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    lineHeight = 27.sp,
                                )
                                StatusDotBadge(status = statusRes.status, label = statusLabel)
                            }
                            Spacer(Modifier.width(8.dp))
                            PostmarkStamp(
                                code = office.postalCode.ifBlank { "LK" },
                                label = office.name.uppercase(),
                                size = 70.dp,
                                rotateDegrees = -10f,
                                toneRed = true,
                            )
                        }

                        // Controlling Office quick link inside the hero stamp card
                        if (office.controllingName.isNotBlank()) {
                            val canOpenControlling = office.controllingSlug.isNotBlank()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.muted.copy(alpha = 0.55f))
                                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                    .then(
                                        if (canOpenControlling) {
                                            Modifier.clickable {
                                                officeRepo.getBySlug(office.controllingSlug)?.let(onOpenOffice)
                                            }
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AccountBalance,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (strings.code == "en") strings.controlledBy.uppercase() else strings.controlledBy,
                                        color = colors.mutedForeground,
                                        fontFamily = if (strings.code == "en") FontFamily.Monospace else FontFamily.SansSerif,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = if (strings.code == "en") 0.8.sp else 0.sp,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = office.controllingName,
                                            color = colors.foreground,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            textDecoration = if (canOpenControlling) TextDecoration.Underline else TextDecoration.None,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (office.controllingShortCode.isNotBlank()) {
                                            Text(
                                                text = office.controllingShortCode,
                                                color = colors.foreground,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(colors.card)
                                                    .border(1.dp, colors.border, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (office.controllingCode.isNotBlank()) {
                                        Text(
                                            text = office.controllingCode,
                                            color = colors.mutedForeground,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    if (canOpenControlling) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = colors.mutedForeground,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Large Copyable Postcode Box
                        if (office.postalCode.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.background)
                                    .border(1.5.dp, colors.frame, RoundedCornerShape(12.dp))
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Postal Code", office.postalCode))
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        copied = true
                                        Toast.makeText(context, "${strings.copied}: ${office.postalCode}", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = "POSTAL CODE",
                                        color = colors.mutedForeground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.9.sp,
                                    )
                                    Text(
                                        text = office.postalCode,
                                        color = colors.foreground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 2.sp,
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.secondary)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                        contentDescription = null,
                                        tint = colors.secondaryForeground,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = if (copied) strings.copied else strings.copyCode,
                                        color = colors.secondaryForeground,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }

                        // Native Actions Row: Call · Google Maps · Share
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (office.phone.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.primary)
                                        .clickable {
                                            val clean = office.phone.replace(Regex("[^0-9+]"), "")
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
                                        }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Outlined.Phone, null, tint = colors.primaryForeground, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(strings.call, color = colors.primaryForeground, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.background)
                                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                    .clickable {
                                        val geoUri = if (office.latitude != null && office.longitude != null) {
                                            Uri.parse("geo:${office.latitude},${office.longitude}?q=${Uri.encode("${office.name} Post Office Sri Lanka")}")
                                        } else {
                                            Uri.parse("geo:0,0?q=${Uri.encode("${office.name} Post Office ${office.division} Sri Lanka")}")
                                        }
                                        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                                    }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Outlined.Map, null, tint = colors.foreground, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(strings.directions, color = colors.foreground, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.background)
                                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                    .clickable {
                                        val shareText = buildString {
                                            append("${office.name} (${office.type})")
                                            if (office.postalCode.isNotBlank()) append("\nPostal Code: ${office.postalCode}")
                                            if (office.division.isNotBlank()) append("\nDivision: ${office.division}")
                                            if (office.phone.isNotBlank()) append("\nPhone: ${office.phone}")
                                            if (office.operatingHours.isNotBlank()) append("\nHours: ${office.operatingHours}")
                                        }
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, strings.share))
                                    }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Outlined.Share, null, tint = colors.foreground, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(strings.share, color = colors.foreground, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 2. Office Details Grid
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
                Text(
                    text = "OFFICE DETAILS",
                    color = colors.mutedForeground,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DetailCell(
                        label = "Postal Division",
                        value = office.division.ifBlank { "—" },
                        clickable = office.division.isNotBlank(),
                        onClick = { onOpenDivision(office.division) },
                        modifier = Modifier.weight(1f),
                    )
                    DetailCell(
                        label = "DPMG Region",
                        value = office.dpmg.ifBlank { "—" },
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DetailCell(
                        label = "RMSC / TPO Hub",
                        value = office.rmsc.ifBlank { "—" },
                        mono = true,
                        modifier = Modifier.weight(1f),
                    )
                    DetailCell(
                        label = "Delivery",
                        value = if (isNonDelivery) "Non-Delivery / Counter" else if (office.delivery.isNotBlank()) "Direct Delivery" else "—",
                        modifier = Modifier.weight(1f),
                    )
                }

                if (office.phone.isNotBlank() || office.fax.isNotBlank()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DetailCell("Telephone", office.phone.ifBlank { "—" }, mono = true, modifier = Modifier.weight(1f))
                        DetailCell("Fax", office.fax.ifBlank { "—" }, mono = true, modifier = Modifier.weight(1f))
                    }
                }

                HorizontalDivider(color = colors.border)
                DetailCell(
                    label = "Working Hours",
                    value = office.operatingHours.ifBlank { "Mon–Fri 8:30 AM – 4:30 PM · Sat 8:30 AM – 1:00 PM" },
                )
            }
        }

        // 3. Controlling Office & Non-Delivery Notice
        if (office.controllingName.isNotBlank() || isNonDelivery) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "POSTAL NETWORK",
                        color = colors.mutedForeground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (office.controllingName.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.background)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .clickable { officeRepo.getBySlug(office.controllingSlug)?.let(onOpenOffice) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Outlined.AccountBalance, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.controlledBy, color = colors.mutedForeground, fontSize = 11.sp)
                                Text(
                                    text = "${office.controllingName}${if (office.controllingCode.isNotBlank()) " (${office.controllingCode})" else ""}",
                                    color = colors.foreground,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.mutedForeground)
                        }
                    }
                    if (isNonDelivery) {
                        Text(
                            text = if (office.controllingName.isNotBlank()) {
                                "Non-Delivery Office: Street-addressed mail is forwarded via Controlling Office ${office.controllingName}."
                            } else {
                                "Non-Delivery Office: Counter service only — verify local delivery office for street mail."
                            },
                            color = colors.foreground,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.secondary.copy(alpha = 0.16f))
                                .padding(10.dp),
                        )
                    }
                }
            }
        }

        // 4. Controlled Sub-Offices
        if (office.controlledOffices.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Controls ${office.controlledOffices.size} ${strings.controlsSubs}",
                        color = colors.foreground,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    office.controlledOffices.forEachIndexed { idx, sub ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { officeRepo.getBySlug(sub.slug)?.let(onOpenOffice) }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sub.name, color = colors.foreground, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                Text(sub.type, color = colors.mutedForeground, fontSize = 11.sp)
                            }
                            Text(
                                text = sub.postalCode.ifBlank { "—" },
                                color = colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        if (idx < office.controlledOffices.lastIndex) {
                            HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailCell(
    label: String,
    value: String,
    mono: Boolean = false,
    clickable: Boolean = false,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    Column(
        modifier = modifier.then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Text(text = label, color = colors.mutedForeground, fontSize = 11.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            color = if (clickable) colors.primary else colors.foreground,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.SansSerif,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
