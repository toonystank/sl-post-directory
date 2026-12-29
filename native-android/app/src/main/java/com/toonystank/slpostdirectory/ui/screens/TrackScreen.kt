package com.toonystank.slpostdirectory.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.BarcodeClassifier
import com.toonystank.slpostdirectory.data.CaptchaChallenge
import com.toonystank.slpostdirectory.data.OfficeRepository
import com.toonystank.slpostdirectory.data.PostOfficeRecord
import com.toonystank.slpostdirectory.data.TrackingApiClient
import com.toonystank.slpostdirectory.data.TrackingHistoryEntry
import com.toonystank.slpostdirectory.data.UnifiedTrackingResult
import com.toonystank.slpostdirectory.data.UpstreamHealthStatus
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.components.BrutalistCard
import com.toonystank.slpostdirectory.ui.components.PerforatedTicketDivider
import com.toonystank.slpostdirectory.ui.components.PillarBoxArt
import com.toonystank.slpostdirectory.ui.components.PostalStripeBar
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.launch

private data class SampleTrackCode(val code: String, val tag: String, val color: Color)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackScreen(
    trackingApi: TrackingApiClient,
    officeRepo: OfficeRepository,
    history: List<TrackingHistoryEntry>,
    initialQuery: String?,
    onSaveResultsToHistory: (List<UnifiedTrackingResult>) -> Unit,
    onDeleteHistoryItem: (String) -> Unit = {},
    onClearHistory: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenOffice: (PostOfficeRecord) -> Unit,
    onConsumeInitialQuery: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var input by remember { mutableStateOf(initialQuery.orEmpty()) }
    var loadingCod by remember { mutableStateOf(false) }
    var globalError by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<UnifiedTrackingResult>>(emptyList()) }
    var notFoundBarcodes by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var health by remember { mutableStateOf<UpstreamHealthStatus?>(null) }

    // Captcha queue state for SLP Courier and UPU Global
    var activeCaptchaService by remember { mutableStateOf<String?>(null) } // "slp" | "upu"
    var slpQueue by remember { mutableStateOf<List<String>>(emptyList()) }
    var upuQueue by remember { mutableStateOf<List<String>>(emptyList()) }
    var captchaChallenge by remember { mutableStateOf<CaptchaChallenge?>(null) }
    var captchaInput by remember { mutableStateOf("") }
    var captchaLoading by remember { mutableStateOf(false) }
    var captchaSubmitting by remember { mutableStateOf(false) }
    var captchaError by remember { mutableStateOf<String?>(null) }

    val parsedCodes = remember(input) { BarcodeClassifier.parseBarcodes(input) }
    val autoDetect = remember(parsedCodes, input) { BarcodeClassifier.getLiveAutoDetect(parsedCodes, input) }

    LaunchedEffect(Unit) {
        health = trackingApi.fetchHealth()
    }

    fun loadNextCaptcha(service: String) {
        activeCaptchaService = service
        captchaChallenge = null
        captchaInput = ""
        captchaError = null
        captchaLoading = true
        scope.launch {
            val res = trackingApi.fetchCaptcha(service)
            captchaLoading = false
            res.onSuccess { captchaChallenge = it }
                .onFailure { captchaError = it.message ?: "Could not load security code" }
        }
    }

    fun advanceCaptchaQueues(nextUpuCaptcha: CaptchaChallenge? = null) {
        when {
            slpQueue.isNotEmpty() -> loadNextCaptcha("slp")
            upuQueue.isNotEmpty() -> {
                if (nextUpuCaptcha != null) {
                    activeCaptchaService = "upu"
                    captchaChallenge = nextUpuCaptcha
                    captchaInput = ""
                    captchaError = null
                } else {
                    loadNextCaptcha("upu")
                }
            }
            else -> {
                activeCaptchaService = null
                captchaChallenge = null
                captchaInput = ""
                captchaError = null
            }
        }
    }

    fun runTracking(rawQuery: String) {
        val codes = BarcodeClassifier.parseBarcodes(rawQuery)
        if (codes.isEmpty()) {
            globalError = "Enter a valid Sri Lanka Post or UPU barcode (e.g., BD070817564LK)."
            return
        }
        globalError = null
        results = emptyList()
        notFoundBarcodes = emptyList()
        slpQueue = emptyList()
        upuQueue = emptyList()
        activeCaptchaService = null

        val intlCodes = codes.filter { BarcodeClassifier.classify(it) == "international" }
        val domesticCodes = codes.filter { BarcodeClassifier.classify(it) != "international" }

        if (domesticCodes.isEmpty()) {
            upuQueue = intlCodes
            loadNextCaptcha("upu")
            return
        }

        loadingCod = true
        scope.launch {
            val codRes = trackingApi.trackCodBatch(domesticCodes)
            loadingCod = false
            codRes.onSuccess { items ->
                val foundList = items.mapNotNull { it.result }
                if (foundList.isNotEmpty()) {
                    results = foundList
                    onSaveResultsToHistory(foundList)
                }
                val toSlp = items.filter { !it.found && it.eligibleForSlp }.map { it.barcode }
                val codNotFound = items.filter { !it.found && !it.eligibleForSlp }
                    .map { it.barcode to "Not found in COD database." }
                notFoundBarcodes = codNotFound
                slpQueue = toSlp
                upuQueue = intlCodes
                advanceCaptchaQueues()
            }.onFailure { err ->
                globalError = err.message ?: "Unable to connect to tracking server. Check Server URL in More."
                if (intlCodes.isNotEmpty()) {
                    upuQueue = intlCodes
                    loadNextCaptcha("upu")
                }
            }
        }
    }

    fun submitActiveCaptcha() {
        val svc = activeCaptchaService ?: return
        val challenge = captchaChallenge ?: return
        val code = if (svc == "slp") slpQueue.firstOrNull() else upuQueue.firstOrNull()
        if (code == null || captchaInput.isBlank()) return

        captchaSubmitting = true
        captchaError = null
        scope.launch {
            val res = trackingApi.submitCaptchaTrack(svc, code, captchaInput.trim(), challenge.token)
            captchaSubmitting = false
            res.onSuccess { outcome ->
                when (outcome.status) {
                    "invalid_captcha" -> {
                        captchaError = outcome.message ?: "Incorrect security code. Please retry."
                        captchaInput = ""
                        if (outcome.nextCaptcha != null) {
                            captchaChallenge = outcome.nextCaptcha
                        } else {
                            loadNextCaptcha(svc)
                        }
                    }
                    "error" -> {
                        captchaError = outcome.message ?: "Lookup failed. Please try again."
                    }
                    else -> {
                        if (outcome.status == "ok" && outcome.result != null) {
                            results = results.filterNot { it.barcode == outcome.result.barcode } + outcome.result
                            onSaveResultsToHistory(listOf(outcome.result))
                        } else {
                            notFoundBarcodes = notFoundBarcodes + (code to (outcome.message ?: "No record found."))
                        }
                        if (svc == "slp") slpQueue = slpQueue.drop(1) else upuQueue = upuQueue.drop(1)
                        advanceCaptchaQueues(nextUpuCaptcha = if (svc == "upu") outcome.nextCaptcha else null)
                    }
                }
            }.onFailure { err ->
                captchaError = err.message ?: "Network error while verifying security code."
            }
        }
    }

    LaunchedEffect(initialQuery) {
        if (!initialQuery.isNullOrBlank()) {
            input = initialQuery
            onConsumeInitialQuery()
            runTracking(initialQuery)
        }
    }

    val sampleCodes = listOf(
        SampleTrackCode("BD070817564LK", "COD", colors.codGreen),
        SampleTrackCode("NA055922175LK", "SLP", colors.primary),
        SampleTrackCode("LA001271923LK", "UPU", colors.airBlue),
    )

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val horizontalPad = ((screenWidth - 760.dp) / 2).coerceAtLeast(16.dp)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Crest + Title + Honest Server Health Pill (compact once results exist!)
        item(key = "track_header") {
            val h = health
            val degraded = remember(h) {
                if (h == null) emptyList()
                else buildList {
                    if (!h.codOk || h.codSlow) add("COD")
                    if (!h.slpOk || h.slpSlow) add("SLP")
                    if (!h.upuOk || h.upuSlow) add("UPU")
                }
            }
            val dotColor = when {
                h == null -> colors.mutedForeground
                degraded.isEmpty() -> colors.statusOpen
                else -> colors.secondary
            }
            val statusText = when {
                h == null -> "Checking carrier server status..."
                degraded.isEmpty() -> "COD · SLP · UPU tracking online"
                else -> "${degraded.joinToString(", ")} server slow / degraded"
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (results.isEmpty() && activeCaptchaService == null) {
                    BrutalistCard(
                        cornerRadius = 12.dp,
                        shadowOffset = 2.dp,
                        modifier = Modifier.width(50.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                            PillarBoxArt(width = 28.dp)
                        }
                    }
                    Text(
                        text = strings.trackTitle,
                        color = colors.foreground,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.card)
                        .border(1.dp, colors.border, CircleShape)
                        .padding(horizontal = 11.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Text(
                        text = statusText,
                        color = colors.mutedForeground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // 2. Floating Collector's Stamp Ticket
        item(key = "stamp_ticket") {
            BrutalistCard(cornerRadius = 16.dp, shadowOffset = 4.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PostalStripeBar(type = "airmail", height = 7.dp)
                    HorizontalDivider(thickness = 2.dp, color = colors.frame)

                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Barcode input box with auto-detect pill
                        val pillBg = when (autoDetect.tone) {
                            "cod" -> colors.codGreen
                            "slp" -> colors.primary
                            "intl" -> colors.airBlue
                            "batch" -> colors.secondary
                            else -> colors.muted
                        }
                        val pillFg = when (autoDetect.tone) {
                            "batch" -> colors.secondaryForeground
                            "idle" -> colors.foreground
                            else -> Color.White
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.background)
                                .border(2.dp, colors.frame, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (input.isEmpty()) {
                                    Text(
                                        text = "BD070817564LK, LA001271923LK...",
                                        color = colors.mutedForeground.copy(alpha = 0.75f),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = input,
                                    onValueChange = { input = it.uppercase() },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = colors.foreground,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.6.sp,
                                    ),
                                    cursorBrush = SolidColor(colors.primary),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        imeAction = ImeAction.Search,
                                    ),
                                    keyboardActions = KeyboardActions(onSearch = { runTracking(input) }),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (input.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear",
                                    tint = colors.mutedForeground,
                                    modifier = Modifier.size(16.dp).clickable {
                                        input = ""
                                        globalError = null
                                    },
                                )
                            }
                            Text(
                                text = autoDetect.pill,
                                color = pillFg,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(pillBg)
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                        }

                        // Helper readout + Paste link
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = autoDetect.hint,
                                color = colors.mutedForeground,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Row(
                                modifier = Modifier.clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.uppercase()
                                    if (!clip.isNullOrBlank()) {
                                        input = clip
                                        if (BarcodeClassifier.parseBarcodes(clip).isNotEmpty()) runTracking(clip)
                                    } else {
                                        Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Outlined.ContentPaste, null, tint = colors.primary, modifier = Modifier.size(13.dp))
                                Text(
                                    text = strings.paste,
                                    color = colors.primary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textDecoration = TextDecoration.Underline,
                                )
                            }
                        }

                        // Split Primary Action Bar: Scan Slip (Yellow) + Track Now (Red)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onOpenScanner,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.secondary,
                                    contentColor = colors.secondaryForeground,
                                ),
                                border = BorderStroke(2.dp, colors.frame),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(0.44f),
                            ) {
                                Icon(Icons.Outlined.CameraAlt, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(strings.scanSlip, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1)
                            }
                            Button(
                                onClick = { runTracking(input) },
                                enabled = !loadingCod,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.primaryForeground,
                                ),
                                border = BorderStroke(2.dp, colors.frame),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier.weight(0.56f),
                            ) {
                                if (loadingCod) {
                                    CircularProgressIndicator(
                                        color = colors.primaryForeground,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.checking, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                } else {
                                    Icon(Icons.Outlined.Search, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(strings.trackNow, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                    Spacer(Modifier.width(3.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(14.dp))
                                }
                            }
                        }

                        if (!globalError.isNullOrBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.primary.copy(alpha = 0.12f))
                                    .border(1.5.dp, colors.primary, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Outlined.WarningAmber, null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                Text(globalError!!, color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Perforated Semicircular Notch Tear-Line
                    PerforatedTicketDivider()

                    // Bottom Stub: Try Samples + Prefix Legend
                    Column(
                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp, top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            item {
                                Text("TRY:", color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            items(sampleCodes) { s ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.background)
                                        .border(1.dp, colors.frame.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                        .clickable {
                                            input = s.code
                                            runTracking(s.code)
                                        }
                                        .padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(s.code, color = colors.foreground, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = s.tag,
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(s.color)
                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = colors.border)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LegendRow(colors.codGreen, "COD:", "BD (only), RA, NA, BG · Instant")
                            LegendRow(colors.primary, "SLP Courier:", "NA, BF, RA, BG · Auto-detected")
                            LegendRow(colors.airBlue, "UPU Global:", "LA, LP, EE, CP, VV & overseas · Built-in")
                        }
                    }
                }
            }
        }

        // 3. Active SLP / UPU Security Code Prompt (when required by upstream SL Post / UPU server)
        val activeCode = when (activeCaptchaService) {
            "slp" -> slpQueue.firstOrNull()
            "upu" -> upuQueue.firstOrNull()
            else -> null
        }
        if (activeCaptchaService != null && activeCode != null) {
            item(key = "captcha_prompt") {
                val isUpu = activeCaptchaService == "upu"
                val accent = if (isUpu) colors.airBlue else colors.primary
                BrutalistCard(cornerRadius = 14.dp, shadowOffset = 3.dp) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.fillMaxWidth().height(5.dp).background(accent))
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(
                                        text = if (isUpu) "UPU GLOBAL TRACK & TRACE" else "SLP COURIER VERIFICATION",
                                        color = accent,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(activeCode, color = colors.foreground, fontFamily = FontFamily.Monospace, fontSize = 15.sp, fontWeight = FontWeight.Black)
                                }
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Reload CAPTCHA",
                                    tint = colors.foreground,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(colors.muted)
                                        .clickable { loadNextCaptcha(activeCaptchaService!!) }
                                        .padding(5.dp),
                                )
                            }

                            if (captchaLoading) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
                                    Text("Loading security code image...", color = colors.mutedForeground, fontSize = 12.sp)
                                }
                            } else if (captchaChallenge != null) {
                                val bitmap = remember(captchaChallenge!!.imageDataUri) { decodeDataUriBitmap(captchaChallenge!!.imageDataUri) }
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "Security code",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(68.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White)
                                            .border(1.dp, colors.border, RoundedCornerShape(8.dp)),
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.background)
                                            .border(1.5.dp, colors.frame, RoundedCornerShape(10.dp))
                                            .padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        if (captchaInput.isEmpty()) Text("Type security code...", color = colors.mutedForeground, fontSize = 13.sp)
                                        BasicTextField(
                                            value = captchaInput,
                                            onValueChange = { captchaInput = it },
                                            singleLine = true,
                                            textStyle = TextStyle(color = colors.foreground, fontFamily = FontFamily.Monospace, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
                                            cursorBrush = SolidColor(accent),
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                            keyboardActions = KeyboardActions(onDone = { submitActiveCaptcha() }),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    Button(
                                        onClick = { submitActiveCaptcha() },
                                        enabled = !captchaSubmitting && captchaInput.isNotBlank(),
                                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text(if (captchaSubmitting) "..." else "Verify", fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }

                            if (!captchaError.isNullOrBlank()) {
                                Text(captchaError!!, color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                if (!isUpu) {
                                    Text(
                                        text = "Try UPU Global instead →",
                                        color = colors.airBlue,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            slpQueue = slpQueue.drop(1)
                                            upuQueue = listOf(activeCode) + upuQueue
                                            advanceCaptchaQueues()
                                        },
                                    )
                                }
                                Text(
                                    text = "Skip",
                                    color = colors.mutedForeground,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        if (isUpu) upuQueue = upuQueue.drop(1) else slpQueue = slpQueue.drop(1)
                                        advanceCaptchaQueues()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Bulk Summary Strip + Live Tracking Result Cards
        if (results.size > 1) {
            item(key = "bulk_summary") {
                val deliveredCnt = results.count { it.statusCategory == "delivered" || it.statusCategory == "settled" }
                val transitCnt = results.size - deliveredCnt
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.secondary.copy(alpha = 0.22f))
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${results.size} Parcels Tracked",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = colors.foreground,
                    )
                    Text(
                        text = "$deliveredCnt delivered · $transitCnt active",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                    )
                }
            }
        }

        items(results, key = { "res_${it.barcode}" }) { res ->
            TrackingResultCardView(
                result = res,
                officeRepo = officeRepo,
                onOpenOffice = onOpenOffice,
            )
        }

        // 5. Not Found Items (with option to try UPU Global)
        if (notFoundBarcodes.isNotEmpty()) {
            items(notFoundBarcodes, key = { "nf_${it.first}" }) { (code, reason) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(code, color = colors.foreground, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        Text(reason, color = colors.mutedForeground, fontSize = 11.5.sp)
                    }
                    Text(
                        text = "Try UPU →",
                        color = colors.airBlue,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.airBlue.copy(alpha = 0.12f))
                            .clickable {
                                notFoundBarcodes = notFoundBarcodes.filterNot { it.first == code }
                                upuQueue = upuQueue + code
                                if (activeCaptchaService == null) advanceCaptchaQueues()
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // 6. Recent Tracking History
        if (history.isNotEmpty()) {
            item(key = "history_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.History, null, tint = colors.mutedForeground, modifier = Modifier.size(16.dp))
                        Text("Recent Parcels (${history.size})", color = colors.foreground, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Row(
                        modifier = Modifier.clickable(onClick = onClearHistory),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, null, tint = colors.mutedForeground, modifier = Modifier.size(15.dp))
                        Text("Clear", color = colors.mutedForeground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            items(history, key = { "hist_${it.barcode}" }) { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                        .clickable {
                            results = listOf(entry.result)
                            input = entry.barcode
                        }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.barcode, color = colors.foreground, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${entry.service.uppercase()} · ${entry.statusLabel}", color = colors.mutedForeground, fontSize = 11.5.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Refresh",
                            color = colors.primary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.primary.copy(alpha = 0.1f))
                                .clickable {
                                    input = entry.barcode
                                    runTracking(entry.barcode)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Remove",
                            tint = colors.mutedForeground,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable { onDeleteHistoryItem(entry.barcode) }
                                .padding(3.dp),
                        )
                    }
                }
            }
        }

        item(key = "track_footer") {
            Text(
                text = "Live data relayed from Sri Lanka Post COD (bepost.lk), SLP Courier & UPU Global Track & Trace.",
                color = colors.mutedForeground,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun LegendRow(dotColor: Color, boldLabel: String, desc: String) {
    val colors = LocalLankaPostColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
        Text(boldLabel, color = colors.foreground, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
        Text(desc, color = colors.mutedForeground, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TrackingResultCardView(
    result: UnifiedTrackingResult,
    officeRepo: OfficeRepository,
    onOpenOffice: (PostOfficeRecord) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val context = LocalContext.current

    val accentColor = when (result.service) {
        "cod" -> colors.codGreen
        "upu" -> colors.airBlue
        else -> colors.primary
    }
    val statusBg = when (result.statusCategory) {
        "delivered", "settled" -> colors.codGreen
        "returned", "error" -> colors.primary
        "out_for_delivery", "arrived" -> colors.secondary
        else -> colors.muted
    }
    val statusFg = when (result.statusCategory) {
        "delivered", "settled", "returned", "error" -> Color.White
        "out_for_delivery", "arrived" -> colors.secondaryForeground
        else -> colors.foreground
    }

    BrutalistCard(cornerRadius = 16.dp, shadowOffset = 3.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth().height(5.dp).background(accentColor))
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (result.service) {
                                "cod" -> "COD PARCEL · SRI LANKA POST"
                                "upu" -> "UPU GLOBAL TRACK & TRACE"
                                else -> "SLP COURIER · SRI LANKA POST"
                            },
                            color = colors.mutedForeground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = result.barcode,
                            color = colors.foreground,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Text(
                        text = result.statusLabel,
                        color = statusFg,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(statusBg)
                            .border(1.5.dp, colors.frame, RoundedCornerShape(7.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                // 4/5-Step ProgressStepper
                if (result.steps.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.background)
                            .border(1.5.dp, colors.frame.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        result.steps.forEachIndexed { idx, step ->
                            val isDone = step.state == "completed"
                            val isAct = step.state == "active"
                            val isErr = step.state == "error"
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            when {
                                                isErr -> colors.primary
                                                isDone -> accentColor
                                                isAct -> colors.secondary
                                                else -> colors.muted
                                            },
                                        )
                                        .border(1.5.dp, colors.frame, RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isDone) {
                                        Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    } else {
                                        Text(
                                            text = "${idx + 1}",
                                            color = if (isErr) Color.White else if (isAct) colors.secondaryForeground else colors.mutedForeground,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = step.label,
                                    color = if (isDone || isAct) colors.foreground else colors.mutedForeground,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    lineHeight = 12.sp,
                                )
                            }
                            if (idx < result.steps.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 12.dp)
                                        .width(12.dp)
                                        .height(2.5.dp)
                                        .background(if (isDone) accentColor else colors.border),
                                )
                            }
                        }
                    }
                }

                // Key Office, UPU Route & Date Summary
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (!result.originCountry.isNullOrBlank() || !result.destinationCountry.isNullOrBlank()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Route", color = colors.mutedForeground, fontSize = 12.sp)
                            Text(
                                text = "${result.originCountry ?: "Origin"} → ${result.destinationCountry ?: "Destination"}",
                                color = colors.foreground,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    result.mailClass?.takeIf { it.isNotBlank() }?.let { mc ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Mail Class", color = colors.mutedForeground, fontSize = 12.sp)
                            Text(mc, color = colors.foreground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    result.deliveryEstimate?.takeIf { it.isNotBlank() }?.let { est ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Estimated Delivery", color = colors.mutedForeground, fontSize = 12.sp)
                            Text(est, color = colors.statusOpen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    result.acceptingOffice?.takeIf { it.isNotBlank() }?.let { officeName ->
                        TrackMetaRow("Accepted At", "$officeName${result.dateAccepted?.let { " · $it" } ?: ""}", result.acceptingOfficeQuery ?: officeName, officeRepo, onOpenOffice)
                    }
                    result.deliveryOffice?.takeIf { it.isNotBlank() }?.let { officeName ->
                        TrackMetaRow("Delivery Office", "$officeName${result.receivedDate?.let { " · $it" } ?: ""}", result.deliveryOfficeQuery ?: officeName, officeRepo, onOpenOffice)
                    }
                    result.settledOffice?.takeIf { it.isNotBlank() }?.let { officeName ->
                        TrackMetaRow("Settled At", "$officeName${result.settledDate?.let { " · $it" } ?: ""}", result.settledOfficeQuery ?: officeName, officeRepo, onOpenOffice)
                    }
                    result.extraFields.forEach { ef ->
                        if (ef.value.isNotBlank()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ef.label, color = colors.mutedForeground, fontSize = 12.sp)
                                Text(ef.value, color = colors.foreground, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Carrier / Customs Notices
                if (result.notices.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.secondary.copy(alpha = 0.16f))
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        result.notices.forEach { note ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Outlined.Info, null, tint = colors.primary, modifier = Modifier.size(14.dp).padding(top = 2.dp))
                                Text(note, color = colors.foreground, fontSize = 11.5.sp, lineHeight = 16.sp)
                            }
                        }
                    }
                }

                // Full Timeline Events (NEWEST FIRST — reversed from chronological API order, no 12-item cap!)
                if (result.events.isNotEmpty()) {
                    val newestFirst = remember(result.events) { result.events.reversed() }
                    HorizontalDivider(color = colors.border)
                    Text(
                        text = "TRACKING TIMELINE (${newestFirst.size} EVENTS)",
                        color = colors.mutedForeground,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        newestFirst.forEachIndexed { idx, ev ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .size(if (idx == 0) 10.dp else 8.dp)
                                        .clip(CircleShape)
                                        .background(if (idx == 0) accentColor else colors.mutedForeground.copy(alpha = 0.65f)),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(ev.dateTime, color = colors.mutedForeground, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                    Text(
                                        text = ev.title,
                                        color = colors.foreground,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (idx == 0) FontWeight.ExtraBold else FontWeight.Bold,
                                    )
                                    val hint = ev.officeQuery?.takeIf { it.isNotBlank() } ?: ev.location
                                    if (ev.location.isNotBlank()) {
                                        val matchedOffice = remember(hint) { officeRepo.findByNameHint(hint) }
                                        Text(
                                            text = ev.location,
                                            color = if (matchedOffice != null) colors.primary else colors.mutedForeground,
                                            fontSize = 11.5.sp,
                                            textDecoration = if (matchedOffice != null) TextDecoration.Underline else TextDecoration.None,
                                            modifier = if (matchedOffice != null) Modifier.clickable { onOpenOffice(matchedOffice) } else Modifier,
                                        )
                                    }
                                    if (ev.remarks.isNotBlank()) {
                                        Text(ev.remarks, color = colors.mutedForeground, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // Copy Barcode · Copy Link · Share · UPU Portal Row
                HorizontalDivider(color = colors.border)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.background)
                            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Tracking Barcode", result.barcode))
                                Toast.makeText(context, "Copied ${result.barcode}", Toast.LENGTH_SHORT).show()
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.ContentCopy, null, tint = colors.foreground, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy ID", color = colors.foreground, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.background)
                            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                            .clickable {
                                val link = "https://lankapost.lk/track/${result.barcode}"
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Tracking Link", link))
                                Toast.makeText(context, "Copied tracking link!", Toast.LENGTH_SHORT).show()
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Link, null, tint = colors.foreground, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Link", color = colors.foreground, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.background)
                            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                            .clickable {
                                val msg = "Parcel ${result.barcode} (${result.service.uppercase()}): ${result.statusLabel}\nhttps://lankapost.lk/track/${result.barcode}"
                                runCatching {
                                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, msg)
                                    }, "Share status"))
                                }
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Share, null, tint = colors.foreground, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share", color = colors.foreground, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (result.service == "upu") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.airBlue.copy(alpha = 0.10f))
                            .clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BarcodeClassifier.getUpuTrackingUrl(result.barcode))))
                                }
                            }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, tint = colors.airBlue, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Open Official UPU Global Portal", color = colors.airBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackMetaRow(
    label: String,
    displayValue: String,
    officeHint: String,
    officeRepo: OfficeRepository,
    onOpenOffice: (PostOfficeRecord) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val matched = remember(officeHint) { officeRepo.findByNameHint(officeHint) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = colors.mutedForeground, fontSize = 12.sp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = displayValue,
            color = if (matched != null) colors.primary else colors.foreground,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textDecoration = if (matched != null) TextDecoration.Underline else TextDecoration.None,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (matched != null) Modifier.clickable { onOpenOffice(matched) } else Modifier,
        )
    }
}

private fun decodeDataUriBitmap(dataUri: String): android.graphics.Bitmap? = runCatching {
    val base64Part = dataUri.substringAfter("base64,", dataUri)
    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()
