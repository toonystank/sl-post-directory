package com.toonystank.slpostdirectory.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DirectionsBoat
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.LocalPostOffice
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import com.toonystank.slpostdirectory.ui.theme.servicePaletteFor
import java.util.Locale

private val POPULAR_COUNTRY_CODES = listOf("GB", "US", "AU", "AE", "CA", "JP", "IN", "SG", "DE", "TW")
private val COD_AMOUNT_PRESETS = listOf(1000, 2500, 5000, 10000, 25000, 50000)

private fun serviceIconFor(serviceId: String): ImageVector = when (serviceId) {
    "ems" -> Icons.Outlined.Bolt
    "air_parcel", "parcel" -> Icons.Outlined.Inventory2
    "air_letter" -> Icons.Outlined.Flight
    "air_printed" -> Icons.Outlined.MenuBook
    "u_packet" -> Icons.Outlined.LocalOffer
    "tds" -> Icons.Outlined.VerifiedUser
    "sea_parcel" -> Icons.Outlined.DirectionsBoat
    "sea_letter", "letter" -> Icons.Outlined.Mail
    "sea_printed" -> Icons.Outlined.Book
    "open_article" -> Icons.Outlined.Description
    "courier", "speed_post" -> Icons.Outlined.LocalShipping
    "state" -> Icons.Outlined.AccountBalance
    "newspaper" -> Icons.Outlined.Newspaper
    "postcard" -> Icons.Outlined.LocalPostOffice
    "cod" -> Icons.Outlined.Payments
    else -> Icons.Outlined.Mail
}

private fun formatWeightDraft(grams: Int, unit: String): String {
    if (grams <= 0) return ""
    return if (unit == "g") {
        grams.toString()
    } else {
        String.format(Locale.US, "%.3f", grams / 1000.0).trimEnd('0').trimEnd('.')
    }
}

private fun formatCompactRs(amount: Int): String = when {
    amount >= 1000 && amount % 1000 == 0 -> "Rs. ${amount / 1000}k"
    amount >= 1000 -> "Rs. ${String.format(Locale.US, "%.1f", amount / 1000.0)}k"
    else -> "Rs. $amount"
}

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

    val startMode = initialMode.ifBlank { "intl" }
    val defaultStartWeight = initialWeightGrams ?: when (startMode) {
        "cod" -> 250
        "local" -> 30
        else -> 20
    }

    var mode by rememberSaveable { mutableStateOf(startMode) } // intl | cod | local
    var weightGrams by rememberSaveable { mutableIntStateOf(defaultStartWeight) }
    var weightUnit by rememberSaveable { mutableStateOf("g") } // g | kg
    var weightDraft by rememberSaveable { mutableStateOf(formatWeightDraft(defaultStartWeight, "g")) }
    var countryCode by rememberSaveable { mutableStateOf(initialCountryCode ?: "GB") }
    var transport by rememberSaveable { mutableStateOf("air") } // air | sea
    var selectedIntlId by rememberSaveable { mutableStateOf("ems") }
    var selectedLocalId by rememberSaveable { mutableStateOf("letter") }
    var intlRegistered by rememberSaveable { mutableStateOf(false) }
    var localRegistered by rememberSaveable { mutableStateOf(false) }
    var localAr by rememberSaveable { mutableStateOf(false) }
    var codAmount by rememberSaveable { mutableIntStateOf(initialCodAmount ?: 2500) }
    var codAmountDraft by rememberSaveable { mutableStateOf((initialCodAmount ?: 2500).toString()) }
    var receiptExpanded by rememberSaveable { mutableStateOf(false) }
    var showWhyNote by rememberSaveable { mutableStateOf(false) }
    var countrySheetOpen by remember { mutableStateOf(false) }

    fun applyWeightGrams(nextG: Int, nextUnit: String = weightUnit) {
        weightGrams = nextG
        weightUnit = nextUnit
        weightDraft = formatWeightDraft(nextG, nextUnit)
    }

    LaunchedEffect(initialMode, initialCountryCode, initialWeightGrams, initialCodAmount) {
        if (initialCountryCode != null || initialWeightGrams != null || initialCodAmount != null || initialMode.isNotBlank()) {
            val nextMode = if (initialMode in listOf("intl", "cod", "local")) initialMode else mode
            mode = nextMode
            receiptExpanded = false
            if (initialCountryCode != null) countryCode = initialCountryCode
            if (initialWeightGrams != null && initialWeightGrams > 0) {
                applyWeightGrams(initialWeightGrams, "g")
            } else if (initialMode.isNotBlank()) {
                val defW = when (nextMode) {
                    "cod" -> 250
                    "local" -> 30
                    else -> 20
                }
                applyWeightGrams(defW, "g")
            }
            if (initialCodAmount != null && initialCodAmount > 0) {
                codAmount = initialCodAmount
                codAmountDraft = initialCodAmount.toString()
            }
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
    val localizedCountry = ratesEngine.getLocalizedCountryName(activeCountry.code, activeCountry.name, strings.code)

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
    val activeTagline = ratesEngine.getServiceTagline(activeServiceId, strings.code)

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
    val isIntlRegActive = mode == "intl" && activeIntlQuote?.service?.supportsRegistration == true && intlRegistered && activeIntlQuote.available
    val bannerTitle = when (mode) {
        "intl" -> if (isIntlRegActive) "Registered ${activeTagline.shortName}" else activeTagline.name
        "cod" -> "SLP Courier COD"
        else -> activeTagline.name
    }
    val activeMaxWeightGrams = when (mode) {
        "intl" -> activeIntlQuote?.result?.maxWeight ?: activeIntlQuote?.service?.maxWeight ?: 30000
        "cod" -> 40000
        else -> activeLocalQuote?.result?.maxWeight ?: 20000
    }

    val weightPresets = when (mode) {
        "local" -> listOf(30, 100, 250, 1000, 5000)
        else -> listOf(250, 500, 1000, 2000, 5000)
    }

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val gridCols = if (screenWidth >= 640.dp) 3 else 2
    val horizontalPad = ((screenWidth - 760.dp) / 2).coerceAtLeast(14.dp)

    fun shareQuote() {
        val totalText = bannerTotal?.let { ratesEngine.formatMoney(it, currency, lkrPerUsd) } ?: "N/A"
        val destText = if (mode == "intl") localizedCountry else "Sri Lanka Domestic"
        val msg = "Sri Lanka Post ($bannerTitle, ${ratesEngine.formatWeight(weightGrams)} → $destText): $totalText"
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
            }
            context.startActivity(Intent.createChooser(intent, "Share Postage Rate"))
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(start = horizontalPad, end = horizontalPad, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Segmented Mode Control (matches Web PostageCalculator)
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
                    Triple("intl", strings.modeIntl, Pair(Icons.Outlined.Flight, colors.airBlue)),
                    Triple("cod", strings.modeCod, Pair(Icons.Outlined.Payments, colors.codGreen)),
                    Triple("local", strings.modeLocal, Pair(Icons.Outlined.Mail, colors.primary)),
                ).forEach { (id, label, iconAndColor) ->
                    val active = mode == id
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) iconAndColor.second else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                mode = id
                                receiptExpanded = false
                                showWhyNote = false
                                val defW = when (id) {
                                    "cod" -> 250
                                    "local" -> 30
                                    else -> 20
                                }
                                applyWeightGrams(defW, "g")
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = iconAndColor.first,
                            contentDescription = null,
                            tint = if (active) Color.White else colors.mutedForeground,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = label,
                            color = if (active) Color.White else colors.mutedForeground,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // 2. Top Summary Slot: Green COD Card OR Collapsible Info/Receipt Drawer (matches Web)
        item(key = "summary_banner") {
            if (mode == "cod") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.codGreen)
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier.size(32.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.Payments, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                                Column {
                                    Text("COD Fee Breakdown", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                    val subAmt = if (currency == "USD") {
                                        "Rs. ${String.format(Locale.US, "%,d", codAmount)} (${ratesEngine.formatMoney(codAmount, "USD", lkrPerUsd)})"
                                    } else {
                                        "Collect Rs. ${String.format(Locale.US, "%,d", codAmount)}"
                                    }
                                    Text(
                                        text = codQuote.error ?: "${ratesEngine.formatWeight(weightGrams)} · $subAmt",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.5.sp,
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(strings.total, color = Color.White.copy(alpha = 0.78f), fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (codQuote.error != null) "—" else ratesEngine.formatMoney(codQuote.totalCost, currency, lkrPerUsd),
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "SLP COURIER" to codQuote.courierFee,
                                "PMT MO FEE" to codQuote.moneyOrderFee,
                                "COD SERVICE" to codQuote.codServiceFee,
                            ).forEach { (lbl, fee) ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.Black.copy(alpha = 0.16f))
                                        .padding(vertical = 7.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(lbl, color = Color.White.copy(alpha = 0.75f), fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, maxLines = 1)
                                    Text(
                                        text = if (codQuote.error != null) "—" else ratesEngine.formatMoney(fee, currency, lkrPerUsd),
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Net Remittance to Sender", color = Color.White.copy(alpha = 0.92f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (codQuote.error != null) "—" else ratesEngine.formatMoney(codQuote.netRemittance, currency, lkrPerUsd),
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.22f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = "Share COD Quote",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp).clickable { shareQuote() },
                                )
                            }
                        }
                    }

                    if (codQuote.subPostOfficeWarning && codQuote.error == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.secondary.copy(alpha = 0.2f))
                                .border(1.dp, colors.secondary, RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(Icons.Outlined.WarningAmber, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Sub-Post Offices cap Money Orders at Rs. 25,000. Use a Main Post Office for amounts up to Rs. 100,000.",
                                color = colors.foreground,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }
            } else {
                // Collapsible Info / Receipt Card (Intl & Local)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                receiptExpanded = !receiptExpanded
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = if (colors.isDark) activePalette.darkAccent else activePalette.fill,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = buildString {
                                    append(bannerTitle)
                                    if (bannerTotal != null) {
                                        append(" · ")
                                        append(ratesEngine.formatMoney(bannerTotal, currency, lkrPerUsd))
                                    } else if (!bannerError.isNullOrBlank()) {
                                        append(" · ")
                                        append(bannerError)
                                    }
                                },
                                color = colors.foreground,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = if (receiptExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.mutedForeground,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    AnimatedVisibility(visible = receiptExpanded) {
                        Column {
                            PostalStripeBar(type = activePalette.stripeType ?: "airmail", height = 4.dp)
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(activePalette.fill)
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Icon(serviceIconFor(activeServiceId), null, tint = Color.White, modifier = Modifier.size(12.dp))
                                                    Text(bannerTitle, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                                                }
                                            }
                                            if (mode == "intl") {
                                                Text(
                                                    text = "${countryFlagEmoji(activeCountry.code)} $localizedCountry",
                                                    color = colors.mutedForeground,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Text(
                                            text = activeTagline.cardHint,
                                            color = colors.mutedForeground,
                                            fontSize = 12.sp,
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        AnimatedContent(
                                            targetState = bannerTotal,
                                            transitionSpec = {
                                                (slideInVertically { it / 3 } + fadeIn(tween(140))) togetherWith
                                                    (slideOutVertically { -it / 3 } + fadeOut(tween(120)))
                                            },
                                            label = "priceRoll",
                                        ) { tot ->
                                            Text(
                                                text = tot?.let { ratesEngine.formatMoney(it, currency, lkrPerUsd) } ?: "—",
                                                color = if (colors.isDark) activePalette.darkAccent else activePalette.fill,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }
                                        if (currency == "USD" && bannerTotal != null) {
                                            Text(
                                                text = "≈ Rs. ${String.format(Locale.US, "%,d", bannerTotal)} · 1 USD ≈ Rs. ${lkrPerUsd.toInt()}",
                                                color = colors.mutedForeground,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.sp,
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = colors.border)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val baseCost = if (mode == "intl") activeIntlQuote?.result?.baseCost else activeLocalQuote?.result?.baseCost
                                    val regFee = if (mode == "intl") activeIntlQuote?.result?.registrationFee else activeLocalQuote?.result?.registrationFee
                                    val arFee = if (mode == "local") activeLocalQuote?.result?.arReceiptFee else 0
                                    val breakdownText = if (bannerError != null) {
                                        bannerError
                                    } else {
                                        buildList {
                                            baseCost?.let { add("Base ${ratesEngine.formatMoney(it, currency, lkrPerUsd)}") }
                                            if ((regFee ?: 0) > 0) add("+Reg ${ratesEngine.formatMoney(regFee!!, currency, lkrPerUsd)}")
                                            if ((arFee ?: 0) > 0) add("+AR ${ratesEngine.formatMoney(arFee!!, currency, lkrPerUsd)}")
                                        }.joinToString(" · ")
                                    }
                                    Text(
                                        text = breakdownText,
                                        color = if (bannerError != null) colors.primary else colors.mutedForeground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.5.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Max ${ratesEngine.formatWeight(activeMaxWeightGrams)}",
                                            color = colors.foreground,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (bannerTotal != null) {
                                            Icon(
                                                imageVector = Icons.Outlined.Share,
                                                contentDescription = "Share Quote",
                                                tint = colors.primary,
                                                modifier = Modifier.size(16.dp).clickable { shareQuote() },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Compact Input Card: Country Selector (Intl) / Amount (COD) + Editable Weight Bar + Presets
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
                // Country Selector (matches Web clean zone-free trigger!)
                if (mode == "intl") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.background)
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                            .clickable { countrySheetOpen = true }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(countryFlagEmoji(activeCountry.code), fontSize = 20.sp)
                            Text(
                                text = buildString {
                                    append(localizedCountry)
                                    if (activeCountry.suspensionStatus == "suspended") append(" (Suspended)")
                                    else if (!activeCountry.restrictionNote.isNullOrBlank()) append(" (Note)")
                                },
                                color = colors.foreground,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Change", color = colors.primary, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                            Icon(Icons.Outlined.KeyboardArrowDown, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                        }
                    }

                    val noteText = when {
                        transport == "sea" && activeCountry.seaMailAvailable == false && !activeCountry.seaMailNote.isNullOrBlank() -> activeCountry.seaMailNote
                        !activeCountry.restrictionNote.isNullOrBlank() -> activeCountry.restrictionNote
                        else -> null
                    }
                    if (noteText != null) {
                        val isSusp = activeCountry.suspensionStatus == "suspended"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSusp) colors.primary.copy(alpha = 0.1f) else colors.secondary.copy(alpha = 0.18f))
                                .border(1.dp, if (isSusp) colors.primary.copy(alpha = 0.45f) else colors.secondary, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(Icons.Outlined.WarningAmber, null, tint = if (isSusp) colors.primary else colors.statusClosing, modifier = Modifier.size(15.dp))
                            Text(noteText, color = if (isSusp) colors.primary else colors.foreground, fontSize = 11.5.sp, lineHeight = 15.sp)
                        }
                    }
                }

                // COD Collection Amount Input + Progressive Steppers + 6 Presets
                if (mode == "cod") {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("AMOUNT TO COLLECT", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("Max Rs. 100,000", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.background)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp)),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(colors.card)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val next = ratesEngine.stepCodAmount(codAmount, up = false)
                                        codAmount = next
                                        codAmountDraft = next.toString()
                                    },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Outlined.Remove, "Decrease amount", tint = colors.foreground, modifier = Modifier.size(18.dp)) }

                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Rs.", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(4.dp))
                                BasicTextField(
                                    value = codAmountDraft,
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(6)
                                        codAmountDraft = digits
                                        codAmount = digits.toIntOrNull() ?: 0
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = TextStyle(
                                        color = colors.foreground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center,
                                    ),
                                    cursorBrush = SolidColor(colors.primary),
                                    modifier = Modifier.width(86.dp),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(colors.card)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val next = ratesEngine.stepCodAmount(codAmount, up = true)
                                        codAmount = next
                                        codAmountDraft = next.toString()
                                    },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Outlined.Add, "Increase amount", tint = colors.foreground, modifier = Modifier.size(18.dp)) }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(COD_AMOUNT_PRESETS) { amt ->
                                val act = codAmount == amt
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (act) colors.foreground else colors.background)
                                        .border(1.dp, if (act) colors.foreground else colors.border, RoundedCornerShape(9.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            codAmount = amt
                                            codAmountDraft = amt.toString()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = formatCompactRs(amt),
                                        color = if (act) colors.background else colors.foreground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                        }
                    }
                }

                // Weight Stepper Bar with Fixed Decimal Draft State & Inline g/kg Chip (matches Web Screenshot 5!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.background)
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(colors.card)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                applyWeightGrams(ratesEngine.stepWeight(weightGrams, up = false))
                            },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Outlined.Remove, "Decrease weight", tint = colors.foreground, modifier = Modifier.size(18.dp)) }

                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Scale, null, tint = colors.mutedForeground, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        BasicTextField(
                            value = weightDraft,
                            onValueChange = { raw ->
                                if (weightUnit == "g") {
                                    val digits = raw.filter { it.isDigit() }.take(5)
                                    weightDraft = digits
                                    weightGrams = digits.toIntOrNull()?.coerceAtMost(99999) ?: 0
                                } else {
                                    val sb = StringBuilder()
                                    var seenDot = false
                                    for (ch in raw) {
                                        if (ch.isDigit()) sb.append(ch)
                                        else if (ch == '.' && !seenDot) { sb.append('.'); seenDot = true }
                                    }
                                    val clean = sb.toString().take(6)
                                    weightDraft = clean
                                    val kg = clean.toDoubleOrNull()
                                    weightGrams = if (kg != null && kg > 0.0) (kg * 1000.0).toInt().coerceAtMost(99999) else 0
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (weightUnit == "kg") KeyboardType.Decimal else KeyboardType.Number,
                            ),
                            textStyle = TextStyle(
                                color = colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                            ),
                            cursorBrush = SolidColor(colors.primary),
                            modifier = Modifier.width(66.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(colors.card)
                                .border(1.dp, colors.border, RoundedCornerShape(7.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val nextUnit = if (weightUnit == "g") "kg" else "g"
                                    applyWeightGrams(weightGrams, nextUnit)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = weightUnit,
                                color = colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(colors.card)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                applyWeightGrams(ratesEngine.stepWeight(weightGrams, up = true))
                            },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Outlined.Add, "Increase weight", tint = colors.foreground, modifier = Modifier.size(18.dp)) }
                }

                // 5 Quick Weight Presets Row (matches Web Screenshot 5!)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    weightPresets.forEach { preset ->
                        val act = weightGrams == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (act) colors.foreground else colors.background)
                                .border(1.dp, if (act) colors.foreground else colors.border, RoundedCornerShape(9.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    applyWeightGrams(preset, weightUnit)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = ratesEngine.formatWeight(preset),
                                color = if (act) colors.background else colors.foreground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
        }

        // 4. Section Header + Compact Air/Sea Pill (matches Web Screenshot 5!)
        if (mode != "cod") {
            item(key = "service_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (mode == "intl" && transport == "sea") "SELECT SEA MAIL SERVICE" else "SELECT POSTAL SERVICE",
                        color = colors.mutedForeground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                    )
                    if (mode == "intl") {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.card)
                                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            listOf(
                                Triple("air", strings.air, Icons.Outlined.Flight),
                                Triple("sea", strings.sea, Icons.Outlined.DirectionsBoat),
                            ).forEach { (id, lbl, icon) ->
                                val act = transport == id
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (act) colors.airBlue else Color.Transparent)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (transport != id) {
                                                transport = id
                                                intlRegistered = false
                                                selectedIntlId = if (id == "air") "ems" else if (weightGrams > 2000) "sea_parcel" else "sea_letter"
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(icon, null, tint = if (act) Color.White else colors.mutedForeground, modifier = Modifier.size(13.dp))
                                    Text(lbl, color = if (act) Color.White else colors.mutedForeground, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Service Cards Grid (matching Web Screenshot 5: Icons + Concise Hint + Price Bottom + Cheapest Badge!)
        if (mode == "intl") {
            val validQuotes = visibleIntlQuotes.filter { it.available && it.result.error == null && it.result.totalCost > 0 }
            val cheapestPrice = if (validQuotes.size > 1) validQuotes.minOfOrNull { it.result.totalCost } else null
            val rows = visibleIntlQuotes.chunked(gridCols)
            items(rows, key = { row -> row.joinToString("_") { it.service.id } }) { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { q ->
                        val isSelected = q.service.id == activeIntlQuote?.service?.id
                        val isDimmed = !q.available || q.result.error != null
                        val isCheapest = !isDimmed && cheapestPrice != null && q.result.totalCost == cheapestPrice
                        val tagline = ratesEngine.getServiceTagline(q.service.id, strings.code, q.service.shortName)
                        val note = if (intlRegistered && q.service.supportsRegistration && q.available) "Reg" else null
                        WebMatchedServiceTile(
                            serviceId = q.service.id,
                            title = tagline.shortName,
                            hint = tagline.cardHint,
                            priceText = if (isDimmed) null else ratesEngine.formatMoney(q.result.totalCost, currency, lkrPerUsd),
                            statusText = if (!q.available) q.shortUnavailableTag ?: "Unavailable" else q.result.error,
                            note = note,
                            selected = isSelected,
                            isCheapest = isCheapest,
                            cheapestLabel = strings.cheapest.uppercase(Locale.US),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedIntlId = q.service.id
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(gridCols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            // Bottom 2-col Option Row matching Web Screenshot 5: Registered + Service Weight Limit!
            item(key = "intl_bottom_options") {
                val canReg = activeIntlQuote?.service?.supportsRegistration == true && activeIntlQuote.available
                val regFeeStr = ratesEngine.formatMoney(ratesBundle.extraFees.foreignRegisteredPost, currency, lkrPerUsd, plus = true)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (canReg) colors.card else colors.muted.copy(alpha = 0.55f))
                            .border(1.dp, if (canReg && intlRegistered) colors.primary else colors.border, RoundedCornerShape(14.dp))
                            .clickable(enabled = canReg) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                intlRegistered = !intlRegistered
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .alpha(if (canReg) 1f else 0.55f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Checkbox(
                            checked = canReg && intlRegistered,
                            onCheckedChange = if (canReg) { { intlRegistered = it } } else null,
                            enabled = canReg,
                            colors = CheckboxDefaults.colors(checkedColor = colors.primary),
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Registered", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.foreground, maxLines = 1)
                            Text(
                                text = if (canReg) regFeeStr else "Tracked / N/A",
                                fontSize = 10.5.sp,
                                color = colors.mutedForeground,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "SERVICE WEIGHT LIMIT",
                            color = colors.mutedForeground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = "Max ${ratesEngine.formatWeight(activeMaxWeightGrams)}",
                            color = colors.foreground,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }

            // "Missing? Why" Expandable Explainer (matches Web Screenshot 5!)
            item(key = "missing_why") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showWhyNote = !showWhyNote }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Outlined.Info, null, tint = colors.primary, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (showWhyNote) "Hide note" else "Missing? Why",
                            color = colors.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    AnimatedVisibility(visible = showWhyNote) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.card)
                                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("Why a country or service may be unavailable:", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "1) Direct air/sea dispatch required (unavailable for landlocked states or routes without active sea-bag dispatch). 2) U-Packet & TDS require bilateral UPU agreements. 3) 19 EU states restrict commercial parcels €45–€150. 4) Airspace/conflict suspensions apply to Israel, Lebanon, Russia & Ukraine.",
                                color = colors.mutedForeground,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }
            }
        } else if (mode == "local") {
            val validDom = localQuotes.filter { it.result.error == null && it.result.totalCost > 0 }
            val cheapestDom = if (validDom.size > 1) validDom.minOfOrNull { it.result.totalCost } else null
            val rows = localQuotes.chunked(gridCols)
            items(rows, key = { row -> row.joinToString("_") { it.service.id } }) { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { q ->
                        val isSelected = q.service.id == activeLocalQuote?.service?.id
                        val isDimmed = q.result.error != null
                        val isCheapest = !isDimmed && cheapestDom != null && q.result.totalCost == cheapestDom
                        val tagline = ratesEngine.getServiceTagline(q.service.id, strings.code, q.service.shortName)
                        val note = if (q.service.flatRate) "Flat" else null
                        WebMatchedServiceTile(
                            serviceId = q.service.id,
                            title = tagline.shortName,
                            hint = tagline.cardHint,
                            priceText = if (isDimmed) null else ratesEngine.formatMoney(q.result.totalCost, currency, lkrPerUsd),
                            statusText = q.result.error,
                            note = note,
                            selected = isSelected,
                            isCheapest = isCheapest,
                            cheapestLabel = strings.cheapest.uppercase(Locale.US),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedLocalId = q.service.id
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(gridCols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            // Domestic Add-ons Row below grid (USD-aware!)
            item(key = "local_addons") {
                val canReg = activeLocalQuote?.service?.supportsRegistration == true
                val canAr = activeLocalQuote?.service?.supportsAr == true
                val regFee = ratesEngine.formatMoney(ratesBundle.extraFees.registeredPost, currency, lkrPerUsd, plus = true)
                val arFee = ratesEngine.formatMoney(ratesBundle.extraFees.arReceipt, currency, lkrPerUsd, plus = true)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple(strings.registeredPost, if (canReg) regFee else "N/A for service", canReg to localRegistered),
                        Triple(strings.arReceipt, if (canAr) arFee else "N/A for service", canAr to localAr),
                    ).forEachIndexed { idx, (lbl, sub, flags) ->
                        val (enabled, checked) = flags
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (enabled) colors.card else colors.muted.copy(alpha = 0.55f))
                                .border(1.dp, if (enabled && checked) colors.primary else colors.border, RoundedCornerShape(14.dp))
                                .clickable(enabled = enabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (idx == 0) localRegistered = !localRegistered else localAr = !localAr
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .alpha(if (enabled) 1f else 0.55f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Checkbox(
                                checked = enabled && checked,
                                onCheckedChange = if (enabled) {
                                    { if (idx == 0) localRegistered = it else localAr = it }
                                } else null,
                                enabled = enabled,
                                colors = CheckboxDefaults.colors(checkedColor = colors.primary),
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(lbl, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(sub, fontSize = 10.5.sp, color = colors.mutedForeground, fontFamily = FontFamily.Monospace, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // 6. Clean Centered Tariff Footer (zero clipping!)
        item(key = "tariff_footer") {
            Text(
                text = "SL Post Tariff · Effective Feb 9, 2026",
                color = colors.mutedForeground,
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
            )
        }
    }

    // Ranked Country Picker Sheet (horizontal popular pills + fuzzy/alias/SI/TA search + Suspended/Note badges)
    if (countrySheetOpen) {
        CountryPickerSheet(
            ratesEngine = ratesEngine,
            countries = ratesBundle.emsCountries,
            selectedCode = activeCountry.code,
            locale = strings.code,
            onSelect = { code ->
                countryCode = code
                countrySheetOpen = false
            },
            onDismiss = { countrySheetOpen = false },
        )
    }
}

@Composable
private fun WebMatchedServiceTile(
    serviceId: String,
    title: String,
    hint: String,
    priceText: String?,
    statusText: String?,
    note: String?,
    selected: Boolean,
    isCheapest: Boolean,
    cheapestLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    val palette = servicePaletteFor(serviceId)
    val icon = serviceIconFor(serviceId)

    if (priceText == null) {
        Column(
            modifier = modifier
                .heightIn(min = 86.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.muted.copy(alpha = 0.7f))
                .border(
                    BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.border),
                    RoundedCornerShape(16.dp),
                )
                .clickable(onClick = onClick)
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(24.dp).clip(CircleShape).background(colors.foreground.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, null, tint = colors.mutedForeground, modifier = Modifier.size(13.dp)) }
                Text(
                    text = statusText ?: "Unavailable",
                    color = colors.primary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = 0.1f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Column {
                Text(title, color = colors.foreground.copy(alpha = 0.85f), fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(hint, color = colors.mutedForeground, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        return
    }

    val ringColor = if (colors.isDark) colors.secondary else colors.foreground
    Box(
        modifier = modifier
            .then(
                if (selected) Modifier.border(2.dp, ringColor, RoundedCornerShape(17.dp)).padding(2.dp)
                else Modifier
            ),
    ) {
        // Tactile 3D lip under tile matching Web boxShadow: 0 3px 0 0 var(--cl)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.lip)
                .padding(bottom = 3.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 86.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.fill)
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onClick),
            ) {
                if (palette.stripeType != null) {
                    PostalStripeBar(type = palette.stripeType, height = 3.dp)
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(icon, null, tint = Color.White, modifier = Modifier.size(13.5.dp))
                            }
                            Text(
                                text = title,
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            Box(
                                modifier = Modifier.size(18.dp).clip(CircleShape).background(Color.White),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.Check, null, tint = palette.fill, modifier = Modifier.size(12.dp))
                            }
                        }
                    }

                    Text(
                        text = hint,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = priceText,
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (note != null) {
                                Text(note, color = Color.White.copy(alpha = 0.85f), fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            if (isCheapest) {
                                Text(
                                    text = cheapestLabel,
                                    color = Color.White,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.28f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountryPickerSheet(
    ratesEngine: RatesEngine,
    countries: List<EmsCountry>,
    selectedCode: String,
    locale: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val popular = remember(countries) {
        POPULAR_COUNTRY_CODES.mapNotNull { code -> countries.firstOrNull { it.code == code } }
    }
    val filtered = remember(countries, query, locale) {
        ratesEngine.searchCountries(countries, query, locale)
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
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.82f).dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Select Destination Country", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)

            // Search Box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.card)
                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Search, null, tint = colors.mutedForeground, modifier = Modifier.size(18.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Search country, UK, Dubai, USA...", color = colors.mutedForeground, fontSize = 13.5.sp)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.foreground, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear",
                        tint = colors.mutedForeground,
                        modifier = Modifier.size(18.dp).clickable { query = "" },
                    )
                }
            }

            // Compact Horizontal Popular Pills (matches Web CountrySelector!)
            if (query.isBlank() && popular.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(popular, key = { it.code }) { c ->
                        val act = c.code == selectedCode
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (act) colors.primary else colors.card)
                                .border(1.dp, if (act) colors.primary else colors.border, CircleShape)
                                .clickable { onSelect(c.code) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(countryFlagEmoji(c.code), fontSize = 13.sp)
                            Text(
                                text = ratesEngine.getLocalizedCountryName(c.code, c.name, locale),
                                color = if (act) Color.White else colors.foreground,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Text(
                text = if (query.isBlank()) "ALL COUNTRIES (${filtered.size})" else "${filtered.size} MATCHING",
                color = colors.mutedForeground,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("No countries match \"$query\"", color = colors.mutedForeground, fontSize = 13.5.sp)
                    TextButton(onClick = { query = "" }) { Text("Clear search", fontWeight = FontWeight.Bold) }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered, key = { it.code }) { c ->
                        val act = c.code == selectedCode
                        val locName = ratesEngine.getLocalizedCountryName(c.code, c.name, locale)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (act) colors.primary.copy(alpha = 0.1f) else colors.card)
                                .border(1.dp, if (act) colors.primary else colors.border, RoundedCornerShape(12.dp))
                                .clickable { onSelect(c.code) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(countryFlagEmoji(c.code), fontSize = 18.sp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(locName, color = colors.foreground, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                if (locName != c.name) {
                                    Text(c.name, color = colors.mutedForeground, fontSize = 11.sp)
                                }
                            }
                            if (c.suspensionStatus == "suspended") {
                                Text(
                                    text = "Suspended",
                                    color = colors.primary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = 0.12f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            } else if (!c.restrictionNote.isNullOrBlank()) {
                                Text(
                                    text = "Note",
                                    color = colors.statusClosing,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.secondary.copy(alpha = 0.25f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                            if (act) {
                                Icon(Icons.Outlined.Check, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
