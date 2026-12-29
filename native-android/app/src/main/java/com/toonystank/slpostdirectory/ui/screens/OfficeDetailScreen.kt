package com.toonystank.slpostdirectory.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Schedule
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.HolidaysEngine
import com.toonystank.slpostdirectory.data.OfficeRepository
import com.toonystank.slpostdirectory.data.PostOfficeRecord
import com.toonystank.slpostdirectory.data.SubOfficeRecord
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.components.BrutalistCard
import com.toonystank.slpostdirectory.ui.components.PostalReceiptDivider
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.components.PostmarkStamp
import com.toonystank.slpostdirectory.ui.theme.LankaPostTheme
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.delay

@Composable
fun OfficeDetailScreen(
    office: PostOfficeRecord,
    officeRepo: OfficeRepository,
    isBookmarked: Boolean = false,
    onToggleBookmark: (() -> Unit)? = null,
    onOpenOffice: (PostOfficeRecord) -> Unit,
    onOpenDivision: (String) -> Unit,
) {
    OfficeDetailContent(
        office = office,
        isBookmarked = isBookmarked,
        onToggleBookmark = onToggleBookmark,
        onOpenOfficeSlug = { slug -> officeRepo.getBySlug(slug)?.let(onOpenOffice) },
        onOpenDivision = onOpenDivision,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OfficeDetailContent(
    office: PostOfficeRecord,
    isBookmarked: Boolean = false,
    onToggleBookmark: (() -> Unit)? = null,
    onOpenOfficeSlug: (String) -> Unit,
    onOpenDivision: (String) -> Unit,
    overrideStatus: Pair<String, String>? = null,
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
    val activeStatus = overrideStatus?.first ?: statusRes.status
    val statusLabel = overrideStatus?.second ?: when (statusRes.status) {
        "open" -> if (office.is24Hour) strings.statusOpen24h else strings.statusOpen
        "counter-only" -> strings.statusCounterOnly
        "holiday" -> statusRes.holidayName ?: strings.statusHoliday
        else -> strings.statusClosed
    }
    val isNonDelivery = office.delivery.matches(Regex("^(no|non).*", RegexOption.IGNORE_CASE))
    val hasDirectDelivery = office.delivery.isNotBlank() && !isNonDelivery

    val headerTint = if (colors.isDark) {
        colors.secondary.copy(alpha = 0.08f)
    } else {
        colors.secondary.copy(alpha = 0.11f)
    }
    val ledgerBorder = colors.frame.copy(alpha = if (colors.isDark) 0.45f else 0.16f)
    val ledgerHeaderBg = colors.muted.copy(alpha = if (colors.isDark) 0.45f else 0.55f)

    val rawHours = office.operatingHours.ifBlank { "Mon–Fri 8:30 AM – 4:30 PM · Sat 8:30 AM – 1:00 PM" }
    val hourRows = remember(rawHours) { parseOperatingHourLines(rawHours) }

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val horizontalPad = ((screenWidth - 780.dp) / 2).coerceAtLeast(16.dp)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
            // 1. Official Postal Receipt / Hero Stamp Dossier Card
            item {
                BrutalistCard(cornerRadius = 18.dp, shadowOffset = 4.dp) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        PostalStripeBar(type = "airmail", height = 7.dp)
                        HorizontalDivider(thickness = 1.dp, color = colors.frame.copy(alpha = 0.14f))

                        // Warm stationery header with generous breathing room for the circular postmark
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(headerTint)
                                .padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (office.grade.isNotBlank()) "${office.type} · ${office.grade}" else office.type,
                                        color = colors.foreground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.card.copy(alpha = 0.92f))
                                            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                    if (office.shortCode.isNotBlank()) {
                                        Text(
                                            text = office.shortCode,
                                            color = colors.foreground,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.8.sp,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.card)
                                                .border(1.25.dp, colors.frame.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }

                                Text(
                                    text = office.name,
                                    color = colors.foreground,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-0.5).sp,
                                    lineHeight = 30.sp,
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StatusPillBadge(status = activeStatus, label = statusLabel)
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
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                                contentDescription = null,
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

                            Spacer(Modifier.width(12.dp))

                            PostmarkStamp(
                                code = office.postalCode.ifBlank { "LK" },
                                label = office.name.uppercase(),
                                subLabel = office.shortCode.ifBlank { office.division.take(10) }.uppercase(),
                                lowerLabel = "SL POST",
                                bottomLabel = "SRI LANKA",
                                size = 88.dp,
                                rotateDegrees = -8f,
                                toneRed = true,
                            )
                        }

                        // Perforated receipt tear-line transitioning header tint to stationery white
                        PostalReceiptDivider(
                            topTint = headerTint,
                            bottomTint = colors.card,
                        )

                        // Dispatch body: Controlling Office · Postcode Voucher · Tactile Actions
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            // Controlling Office quick link inside the hero receipt card
                            if (office.controllingName.isNotBlank()) {
                                val canOpenControlling = office.controllingSlug.isNotBlank()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.background)
                                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                        .then(
                                            if (canOpenControlling) {
                                                Modifier.clickable { onOpenOfficeSlug(office.controllingSlug) }
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(colors.primary.copy(alpha = 0.10f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AccountBalance,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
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

                            // Recessed Postal Code Voucher Band (clean left postal-red accent, no heavy box-in-box)
                            if (office.postalCode.isNotBlank()) {
                                val copyPostalCode = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Postal Code", office.postalCode))
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    copied = true
                                    Toast.makeText(context, "${strings.copied}: ${office.postalCode}", Toast.LENGTH_SHORT).show()
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.background)
                                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                        .clickable(onClick = copyPostalCode)
                                        .padding(start = 10.dp, end = 12.dp, top = 11.dp, bottom = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.5.dp)
                                            .fillMaxHeight()
                                            .padding(vertical = 3.dp)
                                            .clip(CircleShape)
                                            .background(colors.primary),
                                    )
                                    Spacer(Modifier.width(11.dp))
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "POSTAL CODE",
                                                color = colors.mutedForeground,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 1.2.sp,
                                            )
                                            Text(
                                                text = office.postalCode,
                                                color = colors.foreground,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 27.sp,
                                                fontWeight = FontWeight.Black,
                                                letterSpacing = 3.sp,
                                                lineHeight = 30.sp,
                                            )
                                        }

                                        TactilePillButton(
                                            label = if (copied) strings.copied else strings.copyCode,
                                            icon = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                            faceColor = colors.secondary,
                                            lipColor = colors.yellowLip,
                                            contentColor = colors.secondaryForeground,
                                            onClick = copyPostalCode,
                                        )
                                    }
                                }
                            }

                            // Tactile Action Bar: Call · Maps · Share
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (office.phone.isNotBlank()) {
                                    ReceiptActionButton(
                                        label = strings.call,
                                        icon = Icons.Outlined.Phone,
                                        faceColor = colors.primary,
                                        lipColor = colors.redLip,
                                        contentColor = colors.primaryForeground,
                                        borderColor = null,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            val clean = office.phone.replace(Regex("[^0-9+]"), "")
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
                                        },
                                    )
                                }
                                ReceiptActionButton(
                                    label = strings.directions,
                                    icon = Icons.Outlined.Map,
                                    faceColor = colors.background,
                                    lipColor = colors.border,
                                    contentColor = colors.foreground,
                                    borderColor = colors.frame.copy(alpha = if (colors.isDark) 0.45f else 0.18f),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val geoUri = if (office.latitude != null && office.longitude != null) {
                                            Uri.parse("geo:${office.latitude},${office.longitude}?q=${Uri.encode("${office.name} Post Office Sri Lanka")}")
                                        } else {
                                            Uri.parse("geo:0,0?q=${Uri.encode("${office.name} Post Office ${office.division} Sri Lanka")}")
                                        }
                                        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                                    },
                                )
                                ReceiptActionButton(
                                    label = strings.share,
                                    icon = Icons.Outlined.Share,
                                    faceColor = colors.background,
                                    lipColor = colors.border,
                                    contentColor = colors.foreground,
                                    borderColor = colors.frame.copy(alpha = if (colors.isDark) 0.45f else 0.18f),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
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
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 2. Official Office Details Ledger Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.card)
                        .border(1.25.dp, ledgerBorder, RoundedCornerShape(16.dp)),
                ) {
                    // Ledger Header Strip with Delivery Status Pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ledgerHeaderBg)
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "OFFICE DETAILS",
                                color = colors.mutedForeground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                            )
                        }
                        if (hasDirectDelivery || isNonDelivery) {
                            val badgeColor = if (isNonDelivery) colors.statusClosing else colors.statusOpen
                            val badgeText = if (isNonDelivery) "Counter Only" else "Direct Delivery"
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(badgeColor.copy(alpha = 0.12f))
                                    .border(1.dp, badgeColor.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor),
                                )
                                Text(
                                    text = badgeText,
                                    color = badgeColor,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = colors.border)

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Row 1: Postal Division (tappable chip) · DPMG Region
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Postal Division", color = colors.mutedForeground, fontSize = 11.sp)
                                if (office.division.isNotBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(colors.primary.copy(alpha = 0.08f))
                                            .border(1.dp, colors.primary.copy(alpha = 0.20f), RoundedCornerShape(7.dp))
                                            .clickable { onOpenDivision(office.division) }
                                            .padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = office.division,
                                            color = colors.primary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                } else {
                                    Text("—", color = colors.foreground, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (office.dpmg.isNotBlank()) {
                                DetailCell(
                                    label = "DPMG Region",
                                    value = office.dpmg,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        HorizontalDivider(color = colors.border.copy(alpha = 0.65f))

                        // Row 2: RMSC / TPO Hub · Telephone (avoids empty "Fax —" dead space when Fax is blank)
                        val showPhoneInRow2 = office.phone.isNotBlank() && office.fax.isBlank()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            DetailCell(
                                label = "RMSC / TPO Hub",
                                value = office.rmsc.ifBlank { "—" },
                                mono = true,
                                modifier = Modifier.weight(1f),
                            )
                            if (showPhoneInRow2) {
                                DetailCell(
                                    label = "Telephone",
                                    value = office.phone,
                                    mono = true,
                                    copyable = true,
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Telephone", office.phone))
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        Toast.makeText(context, "${strings.copied}: ${office.phone}", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                DetailCell(
                                    label = "Delivery",
                                    value = if (isNonDelivery) "Non-Delivery / Counter" else if (office.delivery.isNotBlank()) "Direct Delivery" else "—",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        // Optional Row 3: Telephone & Fax when Fax is also present
                        if (office.fax.isNotBlank()) {
                            HorizontalDivider(color = colors.border.copy(alpha = 0.65f))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (office.phone.isNotBlank()) {
                                    DetailCell(
                                        label = "Telephone",
                                        value = office.phone,
                                        mono = true,
                                        copyable = true,
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Telephone", office.phone))
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            Toast.makeText(context, "${strings.copied}: ${office.phone}", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                DetailCell(
                                    label = "Fax",
                                    value = office.fax,
                                    mono = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        // Structured Working Hours Timetable (prevents awkward mid-time wrapping)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.background)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = colors.mutedForeground,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "WORKING HOURS",
                                    color = colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp,
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                hourRows.forEachIndexed { idx, (dayLabel, timeRange) ->
                                    if (dayLabel.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = dayLabel,
                                                color = colors.mutedForeground,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = timeRange,
                                                color = colors.foreground,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = timeRange,
                                            color = colors.foreground,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    if (idx < hourRows.lastIndex) {
                                        HorizontalDivider(color = colors.border.copy(alpha = 0.5f))
                                    }
                                }
                            }
                        }
                    }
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
                            .border(1.25.dp, ledgerBorder, RoundedCornerShape(16.dp)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ledgerHeaderBg)
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Hub,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "POSTAL NETWORK",
                                color = colors.mutedForeground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp,
                            )
                        }
                        HorizontalDivider(color = colors.border)

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (office.controllingName.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(colors.background)
                                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                        .clickable { onOpenOfficeSlug(office.controllingSlug) }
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
            }

            // 4. Controlled Sub-Offices
            if (office.controlledOffices.isNotEmpty()) {
                val subUnit = if (office.controlledOffices.size == 1) strings.controlsSubSingular else strings.controlsSubs
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.card)
                            .border(1.25.dp, ledgerBorder, RoundedCornerShape(16.dp)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ledgerHeaderBg)
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Hub,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "CONTROLLED OFFICES",
                                    color = colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp,
                                )
                            }
                            Text(
                                text = "${office.controlledOffices.size} $subUnit",
                                color = colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(colors.card)
                                    .border(1.dp, colors.border, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        HorizontalDivider(color = colors.border)

                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            office.controlledOffices.forEachIndexed { idx, sub ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenOfficeSlug(sub.slug) }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(sub.name, color = colors.foreground, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                                        Text(sub.type, color = colors.mutedForeground, fontSize = 11.sp)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = sub.postalCode.ifBlank { "—" },
                                            color = colors.foreground,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.background)
                                                .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 7.dp, vertical = 3.dp),
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = colors.mutedForeground,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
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
}

@Composable
private fun StatusPillBadge(
    status: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    val dotColor = when (status) {
        "open" -> colors.statusOpen
        "counter-only" -> colors.statusClosing
        "holiday" -> colors.statusHoliday
        else -> colors.statusClosed
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(dotColor.copy(alpha = if (colors.isDark) 0.16f else 0.11f))
            .border(1.dp, dotColor.copy(alpha = 0.30f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = label,
            color = dotColor,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TactilePillButton(
    label: String,
    icon: ImageVector,
    faceColor: Color,
    lipColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val lipDepth = 2.5.dp
    val yOffset by animateDpAsState(
        targetValue = if (isPressed) lipDepth - 0.5.dp else 0.dp,
        animationSpec = tween(durationMillis = if (isPressed) 50 else 100),
        label = "copyPillPress",
    )
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier
            .padding(bottom = lipDepth)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = lipDepth)
                .clip(shape)
                .background(lipColor),
        )
        Row(
            modifier = Modifier
                .graphicsLayer { translationY = yOffset.toPx() }
                .clip(shape)
                .background(faceColor)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                color = contentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ReceiptActionButton(
    label: String,
    icon: ImageVector,
    faceColor: Color,
    lipColor: Color,
    contentColor: Color,
    borderColor: Color?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val lipDepth = 3.dp
    val yOffset by animateDpAsState(
        targetValue = if (isPressed) lipDepth - 0.5.dp else 0.dp,
        animationSpec = tween(durationMillis = if (isPressed) 55 else 110),
        label = "actionBtnPress",
    )
    val shape = RoundedCornerShape(11.dp)

    Box(
        modifier = modifier
            .padding(bottom = lipDepth)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = lipDepth)
                .clip(shape)
                .background(lipColor),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .graphicsLayer { translationY = yOffset.toPx() }
                .clip(shape)
                .background(faceColor)
                .then(
                    if (borderColor != null) {
                        Modifier.border(1.dp, borderColor, shape)
                    } else {
                        Modifier
                    },
                ),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DetailCell(
    label: String,
    value: String,
    mono: Boolean = false,
    copyable: Boolean = false,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    Column(
        modifier = modifier.then(if (copyable) Modifier.clickable(onClick = onClick) else Modifier),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(text = label, color = colors.mutedForeground, fontSize = 11.sp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = value,
                color = colors.foreground,
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.SansSerif,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (copyable) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = colors.mutedForeground,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

private val HOUR_SEGMENT_REGEX = Regex(
    """^([A-Za-z]+(?:\s*[–\-]\s*[A-Za-z]+)?)\s+(.+)$""",
)

private fun parseOperatingHourLines(rawHours: String): List<Pair<String, String>> {
    val cleaned = rawHours
        .replace(Regex("""(\d)\s+(AM|PM)""", RegexOption.IGNORE_CASE), "$1\u00A0$2")
        .trim()
    if (cleaned.isEmpty()) return listOf("" to "—")

    val parts = cleaned.split(Regex("""\s*[·•;]\s*""")).filter { it.isNotBlank() }
    return parts.map { part ->
        val match = HOUR_SEGMENT_REGEX.matchEntire(part.trim())
        if (match != null && match.groupValues[2].any { it.isDigit() }) {
            match.groupValues[1] to match.groupValues[2]
        } else {
            "" to part.trim()
        }
    }
}

private val PreviewKopayOffice = PostOfficeRecord(
    id = "kopay-preview",
    slug = "kopay-40170",
    name = "Kopay",
    postalCode = "40170",
    shortCode = "KPY",
    type = "Post Office",
    grade = "Class I",
    division = "Jaffna",
    dpmg = "Northern",
    rmsc = "JAFFNA TPO",
    delivery = "Yes",
    phone = "021 222-6978",
    fax = "",
    operatingHours = "Mon–Fri 8:30 AM – 4:30 PM · Sat 8:30 AM – 1:00 PM",
    controlledOffices = listOf(
        SubOfficeRecord("achchelu-40167", "Achchelu", "40167", "", "No", "Sub Post Office"),
        SubOfficeRecord("kopay-north-40169", "Kopay North", "40169", "", "No", "Sub Post Office"),
        SubOfficeRecord("neervely", "Neervely", "40165", "", "Yes", "Sub Post Office"),
        SubOfficeRecord("siruppiddy-40163", "Siruppiddy", "40163", "", "No", "Sub Post Office"),
    ),
)

@Preview(name = "Kopay Receipt - Day Post", showBackground = true, widthDp = 392, heightDp = 840)
@Composable
private fun OfficeDetailKopayLightPreview() {
    LankaPostTheme(themeMode = "light") {
        OfficeDetailContent(
            office = PreviewKopayOffice,
            onOpenOfficeSlug = {},
            onOpenDivision = {},
            overrideStatus = "holiday" to "Christmas Day",
        )
    }
}

@Preview(name = "Kopay Receipt - Night Mail", showBackground = true, widthDp = 392, heightDp = 840)
@Composable
private fun OfficeDetailKopayDarkPreview() {
    LankaPostTheme(themeMode = "dark") {
        OfficeDetailContent(
            office = PreviewKopayOffice,
            onOpenOfficeSlug = {},
            onOpenDivision = {},
            overrideStatus = "open" to "Open",
        )
    }
}

@Preview(name = "Postmark Stamps Gallery", showBackground = true, backgroundColor = 0xFFFBF7EF, widthDp = 392)
@Composable
private fun PostmarkStampGalleryPreview() {
    LankaPostTheme(themeMode = "light") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LocalLankaPostColors.current.background)
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PostmarkStamp(
                code = "40170",
                label = "KOPAY",
                subLabel = "KPY",
                size = 88.dp,
                rotateDegrees = -8f,
                toneRed = true,
            )
            PostmarkStamp(
                code = "22200",
                label = "NUWARA ELIYA",
                subLabel = "NEL",
                size = 88.dp,
                rotateDegrees = 6f,
                toneRed = false,
            )
            PostmarkStamp(
                code = "LKR",
                label = "TARIFF 2026",
                subLabel = "RATES",
                size = 68.dp,
                rotateDegrees = -10f,
                toneRed = true,
            )
        }
    }
}
