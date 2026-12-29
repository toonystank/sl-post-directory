package com.toonystank.slpostdirectory.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsBoat
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.EmsCountry
import com.toonystank.slpostdirectory.data.RatesAssetBundle
import com.toonystank.slpostdirectory.data.RatesEngine
import com.toonystank.slpostdirectory.data.countryFlagEmoji
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.components.Tactile3DTile
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import com.toonystank.slpostdirectory.ui.theme.servicePaletteFor

private val POPULAR_COUNTRY_CODES = listOf("GB", "US", "AU", "CA", "AE", "JP", "TW", "IN", "SG", "DE")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    ratesEngine: RatesEngine,
    ratesBundle: RatesAssetBundle?,
    currency: String,
    lkrPerUsd: Double,
    initialMode: String,
    initialCountryCode: String?,
    initialWeightGrams: Int?,
    initialCodAmount: Int? = null,
    onConsumeInitialArgs: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    var mode by rememberSaveable { mutableStateOf(initialMode.ifBlank { "intl" }) } // "intl" | "cod" | "local"
    var weightGrams by rememberSaveable { mutableIntStateOf(initialWeightGrams ?: 500) }
    var weightUnit by rememberSaveable { mutableStateOf("g") } // "g" | "kg"
    var countryCode by rememberSaveable { mutableStateOf(initialCountryCode ?: "GB") }
    var transport by rememberSaveable { mutableStateOf("air") } // "air" | "sea"
    var selectedIntlId by rememberSaveable { mutableStateOf("ems") }
    var selectedLocalId by rememberSaveable { mutableStateOf("letter") }
    var intlRegistered by rememberSaveable { mutableStateOf(false) }
    var localRegistered by rememberSaveable { mutableStateOf(false) }
    var localAr by rememberSaveable { mutableStateOf(false) }
    var codAmount by rememberSaveable { mutableIntStateOf(initialCodAmount ?: 2500) }
    var receiptExpanded by rememberSaveable { mutableStateOf(false) }
    var countrySheetOpen by remember { mutableStateOf(false) }

    LaunchedEffect(initialMode, initialCountryCode, initialWeightGrams, initialCodAmount) {
        if (initialCountryCode != null || initialWeightGrams != null || initialCodAmount != null || initialMode.isNotBlank()) {
            if (initialMode in listOf("intl", "cod", "local")) {
                mode = initialMode
                receiptExpanded = false
            }
            if (initialCountryCode != null) countryCode = initialCountryCode
            if (initialWeightGrams != null && initialWeightGrams > 0) weightGrams = initialWeightGrams
            if (initialCodAmount != null && initialCodAmount > 0) codAmount = initialCodAmount
            onConsumeInitialArgs()
        }
    }

    if (ratesBundle == null) {
        Box(modifier = Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
            Text("Loading 2026 Sri Lanka Post tariffs...", color = colors.mutedForeground)
        }
        return
    }

    val activeCountry = remember(ratesBundle, countryCode) {
        ratesBundle.emsCountries.firstOrNull { it.code == countryCode }
            ?: ratesBundle.emsCountries.firstOrNull { it.code == "GB" }
            ?: ratesBundle.emsCountries.first()
    }

    val intlQuotes = remember(ratesBundle, activeCountry, weightGrams, intlRegistered) {
        ratesEngine.calculateAllInternational(ratesBundle, activeCountry, weightGrams, intlRegistered)
    }
    val visibleIntlQuotes = remember(intlQuotes, transport) {
        intlQuotes.filter { it.service.transport == transport }
    }
    val activeIntlQuote = remember(visibleIntlQuotes, selectedIntlId) {
        visibleIntlQuotes.firstOrNull { it.service.id == selectedIntlId } ?: visibleIntlQuotes.firstOrNull()
    }

    val localQuotes = remember(ratesBundle, weightGrams, localRegistered, localAr) {
        ratesEngine.calculateAllDomestic(ratesBundle, weightGrams, localRegistered, localAr)
    }
    val activeLocalQuote = remember(localQuotes, selectedLocalId) {
        localQuotes.firstOrNull { it.service.id == selectedLocalId } ?: localQuotes.firstOrNull()
    }

    val codQuote = remember(ratesBundle, weightGrams, codAmount) {
        ratesEngine.calculateCod(ratesBundle, weightGrams, codAmount)
    }

    val activeServiceId = when (mode) {
        "intl" -> activeIntlQuote?.service?.id ?: "ems"
        "cod" -> "cod"
        else -> activeLocalQuote?.service?.id ?: "letter"
    }
    val activePalette = servicePaletteFor(activeServiceId)
    val bannerStripe = activePalette.stripeType ?: "airmail"

    val bannerTotal: Int? = when (mode) {
        "intl" -> activeIntlQuote?.takeIf { it.available && it.result.error == null }?.result?.totalCost
        "cod" -> codQuote.takeIf { it.error == null }?.totalCost
        else -> activeLocalQuote?.takeIf { it.result.error == null }?.result?.totalCost
    }
    val bannerError: String? = when (mode) {
        "intl" -> activeIntlQuote?.let { if (!it.available) it.unavailableReason else it.result.error }
        "cod" -> codQuote.error
        else -> activeLocalQuote?.result?.error
    }
    val bannerBadge = when (mode) {
        "intl" -> activeIntlQuote?.service?.shortName ?: "EMS"
        "cod" -> "SLP COURIER COD"
        else -> activeLocalQuote?.service?.shortName?.ifBlank { activeLocalQuote.service.name } ?: "Letter"
    }
    val bannerSub = when (mode) {
        "intl" -> activeIntlQuote?.result?.tierLabel?.ifBlank { activeIntlQuote.service.description } ?: ""
        "cod" -> "${codQuote.tierLabel} · Collect Rs. %,d".format(codAmount)
        else -> activeLocalQuote?.result?.tierLabel?.ifBlank { activeLocalQuote.service.description } ?: ""
    }

    val weightPresets = when (mode) {
        "cod" -> listOf(250, 500, 1000, 2000, 5000)
        "local" -> listOf(30, 100, 250, 1000, 5000)
        else -> listOf(250, 500, 1000, 2000, 5000)
    }

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val horizontalPad = ((screenWidth - 760.dp) / 2).coerceAtLeast(16.dp)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Segmented 3-Mode Control (International · COD · Local)
        item(key = "mode_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.muted)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf(
                    Triple("intl", strings.modeIntl, colors.airBlue),
                    Triple("cod", strings.modeCod, colors.codGreen),
                    Triple("local", strings.modeLocal, colors.primary),
                ).forEach { (id, label, activeCol) ->
                    val selected = mode == id
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) activeCol else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                mode = id
                                receiptExpanded = false
                                weightGrams = when (id) {
                                    "cod" -> 250
                                    "local" -> 30
                                    else -> 250
                                }
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val icon = when (id) {
                            "intl" -> Icons.Outlined.Flight
                            "cod" -> Icons.Outlined.Payments
                            else -> Icons.Outlined.Mail
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) Color.White else colors.mutedForeground,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = label,
                            color = if (selected) Color.White else colors.mutedForeground,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // 2. Top Summary Slot: Compact Money-Green COD Fee Breakdown (COD) OR Collapsible Receipt Banner (Intl/Local)
        item(key = "receipt_banner", contentType = "summary") {
            if (mode == "cod") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Compact Money-Green COD Fee Breakdown card with 3D lip
                    Box(modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp)) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .offset(y = 3.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.codGreenLip),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.codGreen)
                                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // Header: Icon + COD Fee Breakdown + Tier | Total Postage & Fees + Share
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.20f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Payments,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "COD Fee Breakdown",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = codQuote.error ?: "${ratesEngine.formatWeight(weightGrams)} · Collect Rs. %,d".format(codAmount),
                                            color = Color.White.copy(alpha = 0.84f),
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${strings.total.uppercase()} FEES",
                                            color = Color.White.copy(alpha = 0.78f),
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (codQuote.error == null) {
                                                ratesEngine.formatMoney(codQuote.totalCost, currency, lkrPerUsd)
                                            } else "—",
                                            color = Color.White,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Black,
                                        )
                                    }
                                    if (codQuote.error == null) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.16f))
                                                .clickable {
                                                    val text = "Lanka Post 2026 COD Estimate (${ratesEngine.formatWeight(weightGrams)}, Collect Rs. %,d)\nSLP Courier: %s\nPMT MO Fee: %s\nCOD Service: %s\nTotal Fees: %s\nNet Remittance: %s".format(
                                                        codAmount,
                                                        ratesEngine.formatMoney(codQuote.courierFee, currency, lkrPerUsd),
                                                        ratesEngine.formatMoney(codQuote.moneyOrderFee, currency, lkrPerUsd),
                                                        ratesEngine.formatMoney(codQuote.codServiceFee, currency, lkrPerUsd),
                                                        ratesEngine.formatMoney(codQuote.totalCost, currency, lkrPerUsd),
                                                        ratesEngine.formatMoney(codQuote.netRemittance, currency, lkrPerUsd),
                                                    )
                                                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_TEXT, text)
                                                    }, "Share COD quote"))
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Share,
                                                contentDescription = "Share COD quote",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            // Compact 3-Item Fee Strip (SLP Courier · PMT MO · COD Service)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                CodCompactPill(
                                    label = "SLP COURIER",
                                    value = if (codQuote.error == null) ratesEngine.formatMoney(codQuote.courierFee, currency, lkrPerUsd) else "—",
                                    modifier = Modifier.weight(1f),
                                )
                                CodCompactPill(
                                    label = "PMT MO FEE",
                                    value = if (codQuote.error == null) ratesEngine.formatMoney(codQuote.moneyOrderFee, currency, lkrPerUsd) else "—",
                                    modifier = Modifier.weight(1f),
                                )
                                CodCompactPill(
                                    label = "COD SERVICE",
                                    value = if (codQuote.error == null) ratesEngine.formatMoney(codQuote.codServiceFee, currency, lkrPerUsd) else "—",
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            // Compact Net Remittance Bar
                            HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Net Remittance to Sender",
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (codQuote.error == null) {
                                        ratesEngine.formatMoney(codQuote.netRemittance, currency, lkrPerUsd)
                                    } else "—",
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.22f))
                                        .padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    if (codQuote.subPostOfficeWarning && codQuote.error == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.secondary.copy(alpha = 0.2f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.WarningAmber, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Sub-Post Offices cap Money Orders at Rs. 25,000. Use a Main Post Office for amounts up to Rs. 100,000.",
                                color = colors.foreground,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }
            } else {
                val accentColor = if (colors.isDark) activePalette.darkAccent else activePalette.fill
                if (!receiptExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                            .clickable { receiptExpanded = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Info, null, tint = accentColor, modifier = Modifier.size(16.dp))
                            Text(
                                text = "$bannerBadge · ${bannerTotal?.let { ratesEngine.formatMoney(it, currency, lkrPerUsd) } ?: "—"}",
                                color = colors.foreground,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Icon(Icons.Outlined.KeyboardArrowDown, null, tint = colors.mutedForeground, modifier = Modifier.size(18.dp))
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.card)
                            .border(2.dp, accentColor, RoundedCornerShape(16.dp))
                            .animateContentSize(tween(180, easing = FastOutSlowInEasing)),
                    ) {
                        PostalStripeBar(type = bannerStripe, height = 4.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { receiptExpanded = false }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Outlined.Info, null, tint = accentColor, modifier = Modifier.size(14.dp))
                                Text("Receipt & Breakdown", color = colors.foreground, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (bannerTotal != null) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = "Share quote",
                                        tint = colors.mutedForeground,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                val text = "Lanka Post 2026 Estimate\n$bannerBadge (${ratesEngine.formatWeight(weightGrams)})\nTotal: ${ratesEngine.formatMoney(bannerTotal, currency, lkrPerUsd)}"
                                                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, text)
                                                }, "Share quote"))
                                            },
                                    )
                                }
                                Icon(Icons.Outlined.KeyboardArrowUp, null, tint = colors.mutedForeground, modifier = Modifier.size(18.dp))
                            }
                        }

                        HorizontalDivider(color = colors.border.copy(alpha = 0.7f))

                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Row 1: Location/Country pill + Weight pill
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.background)
                                        .border(1.dp, colors.border, CircleShape)
                                        .then(if (mode == "intl") Modifier.clickable { countrySheetOpen = true } else Modifier)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = if (mode == "intl") countryFlagEmoji(activeCountry.code) else countryFlagEmoji("LK"),
                                        fontSize = 13.sp,
                                    )
                                    Text(
                                        text = if (mode == "intl") activeCountry.name else "Sri Lanka Inland",
                                        color = colors.foreground,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (mode == "intl") {
                                        Icon(Icons.Outlined.KeyboardArrowDown, null, tint = colors.mutedForeground, modifier = Modifier.size(14.dp))
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.background)
                                        .border(1.dp, colors.border, CircleShape)
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Outlined.Scale, null, tint = colors.mutedForeground, modifier = Modifier.size(12.dp))
                                    Text(
                                        text = ratesEngine.formatWeight(weightGrams),
                                        color = colors.foreground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }

                            // Row 2: Solid Service Pill + Huge Tabular Price
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = bannerBadge,
                                        color = Color.White,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(activePalette.fill)
                                            .padding(horizontal = 9.dp, vertical = 3.dp),
                                    )
                                    Text(
                                        text = bannerError ?: bannerSub,
                                        color = if (bannerError != null) colors.primary else colors.mutedForeground,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${strings.total} · $currency",
                                        color = colors.mutedForeground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    val formattedBannerPrice = bannerTotal?.let { ratesEngine.formatMoney(it, currency, lkrPerUsd) } ?: "—"
                                    AnimatedContent(
                                        targetState = formattedBannerPrice,
                                        transitionSpec = {
                                            (slideInVertically(tween(160)) { it / 3 } + fadeIn(tween(160))) togetherWith
                                                (slideOutVertically(tween(120)) { -it / 3 } + fadeOut(tween(100)))
                                        },
                                        label = "receiptPriceAnim",
                                    ) { priceStr ->
                                        Text(
                                            text = priceStr,
                                            color = if (bannerError != null) colors.mutedForeground else accentColor,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = (-0.5).sp,
                                        )
                                    }
                                    if (currency == "USD" && bannerTotal != null) {
                                        Text(
                                            text = "≈ Rs. %,d".format(bannerTotal),
                                            color = colors.mutedForeground,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                        )
                                    }
                                }
                            }

                            // Fee breakdown strip
                            HorizontalDivider(color = colors.border)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val breakdown = when (mode) {
                                    "intl" -> activeIntlQuote?.takeIf { it.available && it.result.error == null }?.result?.let { r ->
                                        buildString {
                                            append("Base ${ratesEngine.formatMoney(r.baseCost, currency, lkrPerUsd)}")
                                            if (r.registrationFee > 0) append(" · Reg ${ratesEngine.formatMoney(r.registrationFee, currency, lkrPerUsd, plus = true)}")
                                        }
                                    } ?: ""
                                    else -> activeLocalQuote?.takeIf { it.result.error == null }?.result?.let { r ->
                                        buildString {
                                            append("Base ${ratesEngine.formatMoney(r.baseCost, currency, lkrPerUsd)}")
                                            if (r.registrationFee > 0) append(" · Reg ${ratesEngine.formatMoney(r.registrationFee, currency, lkrPerUsd, plus = true)}")
                                            if (r.arReceiptFee > 0) append(" · AR ${ratesEngine.formatMoney(r.arReceiptFee, currency, lkrPerUsd, plus = true)}")
                                        }
                                    } ?: ""
                                }
                                Text(
                                    text = breakdown.ifBlank { "Offline 2026 Tariff" },
                                    color = colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "Feb 2026 ✓",
                                    color = colors.statusOpen,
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

        // 3. Unified Input Controls Card (Country/Amount + Weight Stepper + Presets)
        item(key = "input_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Country Selector (Intl)
                if (mode == "intl") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.background)
                            .border(1.5.dp, colors.frame, RoundedCornerShape(12.dp))
                            .clickable { countrySheetOpen = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(countryFlagEmoji(activeCountry.code), fontSize = 18.sp)
                            Column {
                                Text(activeCountry.name, color = colors.foreground, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    text = "Group ${activeCountry.group ?: "—"} · ${activeCountry.code}",
                                    color = colors.mutedForeground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                )
                            }
                        }
                        Text("Change ▾", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }

                    // Restriction / suspension notice
                    val note = if (transport == "sea" && activeCountry.seaMailAvailable == false && !activeCountry.seaMailNote.isNullOrBlank()) {
                        activeCountry.seaMailNote
                    } else activeCountry.restrictionNote
                    if (!note.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.secondary.copy(alpha = 0.18f))
                                .padding(9.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.WarningAmber, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                            Text(note, color = colors.foreground, fontSize = 11.5.sp, lineHeight = 16.sp)
                        }
                    }

                    // Air | Sea Transport Switch + Foreign Reg toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.muted)
                                .padding(3.dp),
                        ) {
                            listOf("air" to strings.air, "sea" to strings.sea).forEach { (tId, tLabel) ->
                                val act = transport == tId
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (act) colors.card else Color.Transparent)
                                        .clickable {
                                            transport = tId
                                            selectedIntlId = if (tId == "air") "ems" else if (weightGrams > 2000) "sea_parcel" else "sea_letter"
                                        }
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (tId == "air") Icons.Outlined.Flight else Icons.Outlined.DirectionsBoat,
                                        contentDescription = null,
                                        tint = if (act) colors.foreground else colors.mutedForeground,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = tLabel,
                                        color = if (act) colors.foreground else colors.mutedForeground,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        val supportsReg = activeIntlQuote?.service?.supportsRegistration == true
                        if (supportsReg) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (intlRegistered) colors.airBlue else colors.background)
                                    .border(1.dp, if (intlRegistered) colors.airBlue else colors.border, RoundedCornerShape(10.dp))
                                    .clickable { intlRegistered = !intlRegistered }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (intlRegistered) Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "+Reg (Rs. ${ratesBundle.extraFees.foreignRegisteredPost})",
                                    color = if (intlRegistered) Color.White else colors.foreground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // COD Amount Input
                if (mode == "cod") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("AMOUNT TO COLLECT (LKR)", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("Max Rs. 100,000", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.background)
                                .border(1.5.dp, colors.frame, RoundedCornerShape(12.dp))
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StepperIconButton(Icons.Outlined.Remove) { codAmount = (codAmount - 500).coerceAtLeast(500) }
                            BasicTextField(
                                value = if (codAmount > 0) codAmount.toString() else "",
                                onValueChange = { s ->
                                    val digits = s.filter { it.isDigit() }
                                    codAmount = (digits.toIntOrNull() ?: 0).coerceAtMost(100_000)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = TextStyle(
                                    color = colors.foreground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                ),
                                cursorBrush = SolidColor(colors.primary),
                                modifier = Modifier.weight(1f),
                            )
                            StepperIconButton(Icons.Outlined.Add) { codAmount = (codAmount + 500).coerceAtMost(100_000) }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1000, 2500, 5000, 10000, 25000).forEach { amt ->
                                val act = codAmount == amt
                                Text(
                                    text = if (amt % 1000 == 0) "${amt / 1000}k" else "${amt / 1000.0}k",
                                    color = if (act) Color.White else colors.foreground,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (act) colors.codGreen else colors.background)
                                        .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                        .clickable { codAmount = amt }
                                        .padding(vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                // Weight Stepper & Quick Presets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("WEIGHT (${weightUnit.uppercase()})", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Switch to ${if (weightUnit == "g") "kg" else "g"}",
                            color = colors.primary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { weightUnit = if (weightUnit == "g") "kg" else "g" },
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.background)
                            .border(1.5.dp, colors.frame, RoundedCornerShape(12.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StepperIconButton(Icons.Outlined.Remove) {
                            val step = if (weightGrams > 1000) 500 else if (weightGrams > 250) 50 else 20
                            weightGrams = (weightGrams - step).coerceAtLeast(10)
                        }
                        val displayVal = if (weightUnit == "g") {
                            if (weightGrams > 0) weightGrams.toString() else ""
                        } else {
                            if (weightGrams > 0) (weightGrams / 1000.0).toString().removeSuffix(".0") else ""
                        }
                        BasicTextField(
                            value = displayVal,
                            onValueChange = { raw ->
                                if (weightUnit == "g") {
                                    val d = raw.filter { it.isDigit() }
                                    weightGrams = (d.toIntOrNull() ?: 0).coerceAtMost(40000)
                                } else {
                                    val parsed = raw.toDoubleOrNull()
                                    if (parsed != null) weightGrams = (parsed * 1000).toInt().coerceIn(0, 40000)
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = TextStyle(
                                color = colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                            ),
                            cursorBrush = SolidColor(colors.primary),
                            modifier = Modifier.weight(1f),
                        )
                        StepperIconButton(Icons.Outlined.Add) {
                            val step = if (weightGrams >= 1000) 500 else if (weightGrams >= 250) 50 else 20
                            weightGrams = (weightGrams + step).coerceAtMost(40000)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        weightPresets.forEach { w ->
                            val act = weightGrams == w
                            Text(
                                text = ratesEngine.formatWeight(w),
                                color = if (act) colors.background else colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (act) colors.foreground else colors.background)
                                    .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        weightGrams = w
                                    }
                                    .padding(vertical = 6.dp),
                            )
                        }
                    }
                }

                // Local Add-Ons (Registered Post & AR Receipt)
                if (mode == "local") {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val canReg = activeLocalQuote?.service?.supportsRegistration == true
                        val canAr = activeLocalQuote?.service?.supportsAr == true
                        AddonToggleChip(
                            label = "${strings.registeredPost} (+Rs. ${ratesBundle.extraFees.registeredPost})",
                            checked = localRegistered && canReg,
                            enabled = canReg,
                            onClick = { localRegistered = !localRegistered },
                            modifier = Modifier.weight(1f),
                        )
                        AddonToggleChip(
                            label = "${strings.arReceipt} (+Rs. ${ratesBundle.extraFees.arReceipt})",
                            checked = localAr && canAr,
                            enabled = canAr,
                            onClick = { localAr = !localAr },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // 4. Service Grid (Intl / Local; COD Breakdown is pinned compact & green at top slot #2!)
        if (mode == "intl") {
            val cheapestId = visibleIntlQuotes
                .filter { it.available && it.result.error == null && it.result.totalCost > 0 }
                .minByOrNull { it.result.totalCost }
                ?.takeIf { visibleIntlQuotes.count { q -> q.available && q.result.error == null } > 1 }
                ?.service?.id

            val rows = visibleIntlQuotes.chunked(2)
            items(
                items = rows,
                key = { pair -> "intl_${pair.joinToString("_") { it.service.id }}" },
                contentType = { "service_row" },
            ) { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { quote ->
                        val isSelected = activeIntlQuote?.service?.id == quote.service.id
                        val isValid = quote.available && quote.result.error == null
                        ServiceTileCard(
                            serviceId = quote.service.id,
                            name = quote.service.shortName,
                            hint = quote.service.description,
                            priceText = if (isValid) ratesEngine.formatMoney(quote.result.totalCost, currency, lkrPerUsd) else null,
                            statusTag = if (!quote.available) quote.shortUnavailableTag ?: "Unavailable" else quote.result.error,
                            selected = isSelected,
                            isCheapest = quote.service.id == cheapestId,
                            onClick = { selectedIntlId = quote.service.id },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else if (mode == "local") {
            val cheapestId = localQuotes
                .filter { it.result.error == null && it.result.totalCost > 0 }
                .minByOrNull { it.result.totalCost }
                ?.service?.id
            val rows = localQuotes.chunked(2)
            items(
                items = rows,
                key = { pair -> "local_${pair.joinToString("_") { it.service.id }}" },
                contentType = { "service_row" },
            ) { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { quote ->
                        val isSelected = activeLocalQuote?.service?.id == quote.service.id
                        val isValid = quote.result.error == null
                        ServiceTileCard(
                            serviceId = quote.service.id,
                            name = quote.service.shortName.ifBlank { quote.service.name },
                            hint = quote.service.description,
                            priceText = if (isValid) ratesEngine.formatMoney(quote.result.totalCost, currency, lkrPerUsd) else null,
                            statusTag = quote.result.error,
                            selected = isSelected,
                            isCheapest = quote.service.id == cheapestId,
                            onClick = { selectedLocalId = quote.service.id },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        item(key = "calc_footer") {
            Text(
                text = "Official Sri Lanka Post Tariff · Effective Feb 9, 2026 · Works 100% offline",
                color = colors.mutedForeground,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
        }
    }

    // Searchable Country Picker Sheet
    if (countrySheetOpen) {
        CountryPickerSheet(
            countries = ratesBundle.emsCountries,
            selectedCode = activeCountry.code,
            onSelect = { code ->
                countryCode = code
                countrySheetOpen = false
            },
            onDismiss = { countrySheetOpen = false },
        )
    }
}

@Composable
private fun ServiceTileCard(
    serviceId: String,
    name: String,
    hint: String,
    priceText: String?,
    statusTag: String?,
    selected: Boolean,
    isCheapest: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    val palette = servicePaletteFor(serviceId)
    val strings = LocalAppStrings.current

    if (priceText == null) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .background(colors.muted.copy(alpha = 0.72f))
                .border(1.dp, if (selected) colors.primary else colors.border, RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .padding(11.dp)
                .height(82.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.LocalShipping, null, tint = colors.mutedForeground, modifier = Modifier.size(16.dp))
                Text(
                    text = statusTag ?: "—",
                    color = colors.primary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column {
                Text(name, color = colors.foreground.copy(alpha = 0.8f), fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(hint, color = colors.mutedForeground, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        return
    }

    Tactile3DTile(
        lipColor = palette.lip,
        faceColor = palette.fill,
        cornerRadius = 16.dp,
        lipDepth = 3.dp,
        selectedRingColor = if (selected) colors.secondary else null,
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (palette.stripeType != null) {
                PostalStripeBar(type = palette.stripeType, height = 4.dp)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (palette.stripeType != null) 96.dp else 100.dp)
                    .padding(11.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = name,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Box(
                            modifier = Modifier.size(20.dp).clip(CircleShape).background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Check, null, tint = palette.fill, modifier = Modifier.size(13.dp))
                        }
                    } else if (isCheapest) {
                        Text(
                            text = strings.cheapest.uppercase(),
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Column {
                    Text(
                        text = priceText,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                    )
                    Text(
                        text = hint,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun StepperIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val colors = LocalLankaPostColors.current
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.muted)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = colors.foreground, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun AddonToggleChip(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (checked) colors.airBlue else colors.background)
            .border(1.dp, if (checked) colors.airBlue else colors.border, RoundedCornerShape(10.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> colors.mutedForeground.copy(alpha = 0.5f)
                checked -> Color.White
                else -> colors.foreground
            },
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CodCompactPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Color.Black.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.78f),
            fontFamily = FontFamily.Monospace,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountryPickerSheet(
    countries: List<EmsCountry>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var search by remember { mutableStateOf("") }

    val filtered = remember(countries, search) {
        val q = search.trim().lowercase()
        val sorted = countries.sortedBy { it.name }
        if (q.isEmpty()) sorted
        else sorted.filter { it.name.lowercase().contains(q) || it.code.lowercase().contains(q) }
    }
    val popular = remember(countries) {
        POPULAR_COUNTRY_CODES.mapNotNull { code -> countries.firstOrNull { it.code == code } }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background,
        contentColor = colors.foreground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(540.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Choose Destination Country", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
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
                    if (search.isEmpty()) Text("Search country or code...", color = colors.mutedForeground, fontSize = 13.sp)
                    BasicTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.foreground, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (search.isNotEmpty()) {
                    Icon(Icons.Outlined.Close, null, tint = colors.mutedForeground, modifier = Modifier.size(16.dp).clickable { search = "" })
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (search.isBlank() && popular.isNotEmpty()) {
                    item {
                        Text("POPULAR", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    items(popular, key = { "pop_${it.code}" }) { c ->
                        CountryRow(c, c.code == selectedCode) { onSelect(c.code) }
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("ALL COUNTRIES (${countries.size})", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                items(filtered, key = { it.code }) { c ->
                    CountryRow(c, c.code == selectedCode) { onSelect(c.code) }
                }
            }
        }
    }
}

@Composable
private fun CountryRow(country: EmsCountry, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalLankaPostColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.secondary.copy(alpha = 0.25f) else colors.card)
            .border(1.dp, if (selected) colors.frame else colors.border.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(countryFlagEmoji(country.code), fontSize = 18.sp)
            Column {
                Text(country.name, color = colors.foreground, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                if (country.suspensionStatus == "suspended") {
                    Text("Suspended", color = colors.primary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(country.code, color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
    }
}
