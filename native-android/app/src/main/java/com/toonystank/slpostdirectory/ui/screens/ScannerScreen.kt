package com.toonystank.slpostdirectory.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.toonystank.slpostdirectory.data.BarcodeClassifier
import com.toonystank.slpostdirectory.data.TrackingApiClient
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

@kotlin.OptIn(ExperimentalLayoutApi::class)
@OptIn(ExperimentalGetImage::class)
@Composable
fun ScannerScreen(
    trackingApi: TrackingApiClient? = null,
    onBarcodesConfirmed: (List<String>) -> Unit,
    onAddressDetected: ((String) -> Unit)? = null,
    onClose: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var scanMode by remember { mutableStateOf("barcode") } // "barcode" | "address"
    val detectedCodes = remember { mutableStateListOf<String>() }
    var detectedAddress by remember { mutableStateOf<String?>(null) }
    var editingChipIndex by remember { mutableStateOf<Int?>(null) }
    var editChipDraft by remember { mutableStateOf("") }

    var torchEnabled by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var zoomLevel by remember { mutableFloatStateOf(1f) }
    var boundCamera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var ocrUploading by remember { mutableStateOf(false) }

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember { BarcodeScanning.getClient() }
    val textRecognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    DisposableEffect(Unit) {
        onDispose {
            barcodeScanner.close()
            textRecognizer.close()
            cameraExecutor.shutdown()
        }
    }

    // Gallery Photo Picker -> Server Gemini Vision OCR (/api/ocr/extract)
    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null || trackingApi == null) return@rememberLauncherForActivityResult
        ocrUploading = true
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            }
            if (bytes == null) {
                ocrUploading = false
                Toast.makeText(context, "Could not read selected photo", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            trackingApi.extractOcrFromImage(
                imageBytes = bytes,
                mimeType = mime,
                mode = if (scanMode == "address") "address" else "auto",
            ).onSuccess { res ->
                res.trackingCodes.forEach { code ->
                    val norm = code.trim().uppercase()
                    if (norm.isNotBlank() && !detectedCodes.contains(norm) && detectedCodes.size < 20) {
                        detectedCodes.add(norm)
                    }
                }
                val addr = listOfNotNull(res.destinationTown, res.postalCode).joinToString(" ").trim()
                if (addr.isNotBlank()) {
                    detectedAddress = addr
                }
                if (res.trackingCodes.isEmpty() && addr.isBlank()) {
                    Toast.makeText(context, "No barcode or Sri Lankan address detected in photo.", Toast.LENGTH_LONG).show()
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "AI OCR failed", Toast.LENGTH_LONG).show()
            }
            ocrUploading = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E0C0A)),
    ) {
        if (hasPermission) {
            var frameCounter = 0
            key(useFrontCamera) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                        val providerFuture = ProcessCameraProvider.getInstance(ctx)
                        providerFuture.addListener({
                            runCatching {
                                val cameraProvider = providerFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val analysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()

                                analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (mediaImage == null) {
                                        imageProxy.close()
                                        return@setAnalyzer
                                    }
                                    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                    frameCounter++
                                    val runOcrThisFrame = frameCounter % 5 == 0

                                    barcodeScanner.process(inputImage)
                                        .addOnSuccessListener { barcodes ->
                                            for (b in barcodes) {
                                                val raw = b.rawValue.orEmpty()
                                                val parsed = BarcodeClassifier.parseBarcodes(raw)
                                                for (code in parsed) {
                                                    if (!detectedCodes.contains(code) && detectedCodes.size < 20) {
                                                        detectedCodes.add(code)
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    }
                                                }
                                            }
                                        }
                                        .addOnCompleteListener {
                                            if (runOcrThisFrame) {
                                                textRecognizer.process(inputImage)
                                                    .addOnSuccessListener { visionText ->
                                                        val rawText = visionText.text
                                                        val extracted = BarcodeClassifier.extractBarcodesFromOcrText(rawText)
                                                        for (code in extracted) {
                                                            if (!detectedCodes.contains(code) && detectedCodes.size < 20) {
                                                                detectedCodes.add(code)
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            }
                                                        }
                                                        // Also repair OCR tokens line-by-line
                                                        rawText.split(Regex("\\s+")).forEach { tok ->
                                                            BarcodeClassifier.tryRepairOcrToken(tok)?.let { repaired ->
                                                                if (!detectedCodes.contains(repaired) && detectedCodes.size < 20) {
                                                                    detectedCodes.add(repaired)
                                                                }
                                                            }
                                                        }
                                                        if (scanMode == "address" && detectedAddress.isNullOrBlank()) {
                                                            val zipMatch = Regex("""\b(\d{5})\b""").find(rawText)?.groupValues?.get(1)
                                                            if (zipMatch != null) detectedAddress = zipMatch
                                                        }
                                                    }
                                                    .addOnCompleteListener { imageProxy.close() }
                                            } else {
                                                imageProxy.close()
                                            }
                                        }
                                }

                                cameraProvider.unbindAll()
                                val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                                boundCamera = cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    selector,
                                    preview,
                                    analysis,
                                )
                                boundCamera?.cameraControl?.setZoomRatio(zoomLevel)
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "Camera permission is needed to scan parcel barcodes and envelopes, or pick a photo from Gallery below.",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.secondary, contentColor = colors.secondaryForeground),
                ) {
                    Text("Grant Camera Permission", fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // Top Overlay Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.62f))
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (scanMode == "address") "Scan Envelope / Postcode" else "Scan Parcel Slip (up to 20)",
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text("CameraX · ML Kit · AI Vision OCR", color = Color.White.copy(alpha = 0.72f), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Zoom Toggle (1x -> 1.5x -> 2x)
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable {
                                zoomLevel = when (zoomLevel) {
                                    1f -> 1.5f
                                    1.5f -> 2f
                                    else -> 1f
                                }
                                boundCamera?.cameraControl?.setZoomRatio(zoomLevel)
                            }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${if (zoomLevel == 1.5f) "1.5" else "${zoomLevel.toInt()}"}x", color = colors.secondary, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    // Camera Flip
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable { useFrontCamera = !useFrontCamera; torchEnabled = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Cameraswitch, "Switch Camera", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    // Torch
                    if (!useFrontCamera) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .clickable {
                                    torchEnabled = !torchEnabled
                                    boundCamera?.cameraControl?.enableTorch(torchEnabled)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                                contentDescription = "Torch",
                                tint = if (torchEnabled) colors.secondary else Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    // Close
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Mode switcher + AI Photo Picker pill
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("barcode" to "Barcode & Slip", "address" to "Address / Zip").forEach { (id, lbl) ->
                    val act = scanMode == id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (act) colors.secondary else Color.White.copy(alpha = 0.14f))
                            .clickable { scanMode = id }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(lbl, color = if (act) colors.secondaryForeground else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                if (trackingApi != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.primary)
                            .clickable(enabled = !ocrUploading) { galleryPicker.launch("image/*") }
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (ocrUploading) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(13.dp))
                        } else {
                            Icon(Icons.Outlined.PhotoLibrary, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                        Text(if (ocrUploading) "AI..." else "Photo OCR", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // Center Reticle Frame
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.84f)
                .height(176.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(2.5.dp, colors.secondary, RoundedCornerShape(20.dp)),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.9f)
                    .height(2.dp)
                    .background(colors.primary),
            )
        }

        // Bottom Detected Codes / Address Sheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Color(0xEE14110E))
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!detectedAddress.isNullOrBlank() && onAddressDetected != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.statusOpen.copy(alpha = 0.22f))
                        .border(1.dp, colors.statusOpen, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DETECTED DESTINATION", color = colors.secondary, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        Text(detectedAddress!!, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                    Button(
                        onClick = { onAddressDetected(detectedAddress!!) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.statusOpen, contentColor = Color.White),
                        shape = RoundedCornerShape(8.dp),
                    ) { Text("Search PO →", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }

            if (detectedCodes.isEmpty()) {
                Text(
                    text = "Point at a Sri Lanka Post barcode, handwritten receipt, or tap Photo OCR to scan screenshots & WhatsApp slips.",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "DETECTED ${detectedCodes.size} / 20 PARCELS (TAP TO EDIT)",
                        color = colors.secondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Clear all",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        modifier = Modifier.clickable { detectedCodes.clear() },
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    detectedCodes.forEachIndexed { idx, code ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(1.dp, colors.secondary, RoundedCornerShape(8.dp))
                                .clickable {
                                    editingChipIndex = idx
                                    editChipDraft = code
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(code, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            Icon(Icons.Outlined.Edit, "Edit", tint = colors.secondary, modifier = Modifier.size(12.dp))
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Remove",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(13.dp).clickable { detectedCodes.removeAt(idx) },
                            )
                        }
                    }
                }
                Button(
                    onClick = { onBarcodesConfirmed(detectedCodes.toList()) },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.secondary, contentColor = colors.secondaryForeground),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (detectedCodes.size == 1) "Track ${detectedCodes.first()} →" else "Track ${detectedCodes.size} Parcels →",
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }

    // Editable Confirmation Dialog for fixing misread OCR digits
    editingChipIndex?.let { idx ->
        AlertDialog(
            onDismissRequest = { editingChipIndex = null },
            title = { Text("Edit Detected Barcode", fontWeight = FontWeight.ExtraBold) },
            text = {
                OutlinedTextField(
                    value = editChipDraft,
                    onValueChange = { editChipDraft = it.uppercase() },
                    label = { Text("Tracking Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = editChipDraft.trim().uppercase()
                        if (cleaned.isNotBlank() && idx in detectedCodes.indices) {
                            detectedCodes[idx] = cleaned
                        }
                        editingChipIndex = null
                    },
                ) { Text("Update", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editingChipIndex = null }) { Text("Cancel") }
            },
        )
    }
}
