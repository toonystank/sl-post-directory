package com.toonystank.slpostdirectory.ui.components

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.R
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import com.toonystank.slpostdirectory.ui.theme.LocalPerformanceConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Red perforated postage stamp mark with envelope + yellow flight line (matches StampLogo.tsx).
 * Uses drawWithCache so geometry is computed once per size (zero allocations during redraw).
 */
@Composable
fun StampMark(
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    Spacer(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height
                val s = w / 40f

                val flap = Path().apply {
                    moveTo(10.5f * s, 14.8f * s)
                    lineTo(20f * s, 21.5f * s)
                    lineTo(29.5f * s, 14.8f * s)
                }
                val flight = Path().apply {
                    moveTo(7f * s, 31f * s)
                    quadraticTo(14f * s, 29.5f * s, 21f * s, 25f * s)
                }
                val innerStroke = Stroke(width = 0.9f * s)
                val envStroke = Stroke(width = 1.8f * s, join = StrokeJoin.Round)
                val flightStroke = Stroke(width = 1.8f * s, cap = StrokeCap.Round)
                val perfRadius = 1.65f * s
                val primary = colors.primary
                val fg = colors.primaryForeground
                val fgSoft = fg.copy(alpha = 0.55f)
                val secondary = colors.secondary
                val perfColor = colors.background

                onDrawBehind {
                    drawRect(color = primary, size = Size(w, h))
                    drawRect(fgSoft, Offset(4.5f * s, 4.5f * s), Size(31f * s, 31f * s), style = innerStroke)
                    drawRoundRect(fg, Offset(10f * s, 14f * s), Size(20f * s, 13f * s), CornerRadius(1f * s, 1f * s), style = envStroke)
                    drawPath(flap, fg, style = envStroke)
                    drawPath(flight, secondary, style = flightStroke)

                    var i = 2f
                    while (i <= 38f) {
                        drawCircle(perfColor, perfRadius, Offset(i * s, 0f))
                        drawCircle(perfColor, perfRadius, Offset(i * s, 40f * s))
                        drawCircle(perfColor, perfRadius, Offset(0f, i * s))
                        drawCircle(perfColor, perfRadius, Offset(40f * s, i * s))
                        i += 4f
                    }
                }
            },
    )
}

@Composable
fun StampLogo(
    size: Dp = 30.dp,
    withWordmark: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StampMark(size = size)
        if (withWordmark) {
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = "Lanka Post",
                    color = colors.foreground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                    lineHeight = 16.sp,
                )
                Text(
                    text = "DIRECTORY",
                    color = colors.mutedForeground,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.8.sp,
                    lineHeight = 11.sp,
                )
            }
        }
    }
}

/**
 * Diagonal repeating postal stripes: airmail (red/yellow), par-avion (red/blue), ems (orange/blue).
 * Cached into two compound Paths via drawWithCache (0 allocations per scroll frame!).
 */
@Composable
fun PostalStripeBar(
    type: String = "airmail",
    height: Dp = 6.dp,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    val (c1, c2, gap) = when (type) {
        "par_avion" -> Triple(Color(0xFFD7263D), Color(0xFF1D4E9E), colors.stripeGap)
        "ems" -> Triple(Color(0xFFFF6600), Color(0xFF0035AD), colors.stripeGap)
        else -> Triple(colors.primary, colors.secondary, colors.card)
    }
    Spacer(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .drawWithCache {
                val stripeW = 10.dp.toPx()
                val gapW = 5.dp.toPx()
                val step = (stripeW + gapW) * 2
                val path1 = Path()
                val path2 = Path()
                var x = -size.height * 2
                val limit = size.width + size.height * 2
                while (x < limit) {
                    path1.moveTo(x, size.height)
                    path1.lineTo(x + size.height, 0f)
                    path1.lineTo(x + size.height + stripeW, 0f)
                    path1.lineTo(x + stripeW, size.height)
                    path1.close()

                    val x2 = x + stripeW + gapW
                    path2.moveTo(x2, size.height)
                    path2.lineTo(x2 + size.height, 0f)
                    path2.lineTo(x2 + size.height + stripeW, 0f)
                    path2.lineTo(x2 + stripeW, size.height)
                    path2.close()
                    x += step
                }
                onDrawBehind {
                    clipRect {
                        drawRect(color = gap)
                        drawPath(path1, color = c1)
                        drawPath(path2, color = c2)
                    }
                }
            },
    )
}

/**
 * Exact 3D Sri Lankan hexagonal concrete pillar postbox rendered from web PillarBox.tsx SVG.
 */
@Composable
fun PillarBoxArt(
    width: Dp = 66.dp,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalLankaPostColors.current.isDark
    val height = width * (330f / 240f)
    Image(
        painter = painterResource(
            if (isDark) R.drawable.art_pillar_box_dark else R.drawable.art_pillar_box_light,
        ),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(width = width, height = height),
    )
}

/**
 * Authentic Sri Lanka Post Circular Date Stamp (CDS) postmark (matches Postmark.tsx).
 * Draws concentric double outer rim, cardinal ticks, 5-point postal stars, curved outer-ring
 * inscriptions, clipped double steel-handstamp bridge bars, and proportionally scaled typography
 * directly on nativeCanvas so text never cramps, overlaps, or breaks under system font scaling.
 */
@Composable
fun PostmarkStamp(
    code: String,
    label: String = "SRI LANKA",
    size: Dp = 76.dp,
    rotateDegrees: Float = -9f,
    toneRed: Boolean = false,
    subLabel: String = "",
    lowerLabel: String = "SL POST",
    bottomLabel: String = "SRI LANKA",
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    val ink = if (toneRed) colors.primary else colors.foreground
    val displayCode = code.trim().ifBlank { "LK" }.uppercase()
    val cleanLabel = label.trim().uppercase()
    val topInscription = when {
        cleanLabel.isBlank() -> "SRI LANKA · POST"
        cleanLabel.contains("POST") ||
            cleanLabel.contains("GPO") ||
            cleanLabel.contains("TARIFF") ||
            cleanLabel.length > 10 -> cleanLabel.take(18)
        else -> "$cleanLabel · POST"
    }
    val bottomInscription = bottomLabel.trim().uppercase().ifBlank { "SRI LANKA" }
    val upperCrescentText = subLabel.trim().uppercase().take(10)
    val lowerCrescentText = lowerLabel.trim().uppercase().take(10)

    Spacer(
        modifier = modifier
            .size(size)
            .rotate(rotateDegrees)
            .drawWithCache {
                val minDim = this.size.minDimension
                val u = minDim / 100f
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f

                val rOuter = 47.0f * u
                val rMid = 43.6f * u
                val rCore = 27.6f * u
                val rClip = 27.1f * u
                val rRingCenter = (rMid + rCore) / 2f // 35.6u

                val inkWash = ink.copy(alpha = if (colors.isDark) 0.08f else 0.04f)
                val inkOuter = ink.copy(alpha = 0.90f)
                val inkMid = ink.copy(alpha = 0.70f)
                val inkTick = ink.copy(alpha = 0.52f)
                val inkCore = ink.copy(alpha = 0.86f)
                val inkHairline = ink.copy(alpha = 0.62f)
                val inkGuide = ink.copy(alpha = 0.45f)

                val sOuter = Stroke(width = 2.35f * u)
                val sMid = Stroke(width = 0.85f * u)
                val sCore = Stroke(width = 1.45f * u)

                // Native clip path for double steel-handstamp bridge bars inside the inner core
                val coreClipPath = android.graphics.Path().apply {
                    addCircle(cx, cy, rClip, android.graphics.Path.Direction.CW)
                }

                val bridgeOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkCore.toArgb()
                    style = Paint.Style.STROKE
                    strokeWidth = 1.4f * u
                }
                val bridgeHairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkHairline.toArgb()
                    style = Paint.Style.STROKE
                    strokeWidth = 0.58f * u
                }

                val boldMono = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)

                // Curved top ring inscription (clockwise, baseline at r=34.1u, centered symmetrically in annular track)
                val rTopArc = 34.1f * u
                val topArcPath = android.graphics.Path().apply {
                    addArc(
                        RectF(cx - rTopArc, cy - rTopArc, cx + rTopArc, cy + rTopArc),
                        198f,
                        144f,
                    )
                }
                val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink.copy(alpha = 0.92f).toArgb()
                    typeface = boldMono
                    textAlign = Paint.Align.CENTER
                    isSubpixelText = true
                    letterSpacing = 0.11f
                    textSize = (if (topInscription.length > 14) 5.8f else 6.5f) * u
                }
                val maxTopArcLen = rTopArc * (132f * PI.toFloat() / 180f)
                val measuredTop = topPaint.measureText(topInscription)
                if (measuredTop > maxTopArcLen && measuredTop > 0f) {
                    topPaint.textSize = (topPaint.textSize * (maxTopArcLen / measuredTop)).coerceAtLeast(4.2f * u)
                }

                // Curved bottom ring inscription (counter-clockwise, reads upright L->R, baseline at r=37.4u)
                val rBotArc = 37.4f * u
                val botArcPath = android.graphics.Path().apply {
                    addArc(
                        RectF(cx - rBotArc, cy - rBotArc, cx + rBotArc, cy + rBotArc),
                        162f,
                        -144f,
                    )
                }
                val botPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink.copy(alpha = 0.88f).toArgb()
                    typeface = boldMono
                    textAlign = Paint.Align.CENTER
                    isSubpixelText = true
                    letterSpacing = 0.14f
                    textSize = 6.1f * u
                }
                val maxBotArcLen = rBotArc * (132f * PI.toFloat() / 180f)
                val measuredBot = botPaint.measureText(bottomInscription)
                if (measuredBot > maxBotArcLen && measuredBot > 0f) {
                    botPaint.textSize = (botPaint.textSize * (maxBotArcLen / measuredBot)).coerceAtLeast(4.2f * u)
                }

                // Central postal code inside bridge band (y = 40.3u .. 59.7u)
                val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink.toArgb()
                    typeface = boldMono
                    isFakeBoldText = true
                    textAlign = Paint.Align.CENTER
                    isSubpixelText = true
                    letterSpacing = 0.06f
                    textSize = when {
                        displayCode.length <= 3 -> 13.4f * u
                        displayCode.length <= 4 -> 12.6f * u
                        displayCode.length == 5 -> 11.6f * u
                        else -> 9.8f * u
                    }
                }
                val maxCodeWidth = 44.0f * u
                val measuredCode = codePaint.measureText(displayCode)
                if (measuredCode > maxCodeWidth && measuredCode > 0f) {
                    codePaint.textSize = (codePaint.textSize * (maxCodeWidth / measuredCode)).coerceAtLeast(7.2f * u)
                }
                val codeBounds = Rect()
                codePaint.getTextBounds(displayCode, 0, displayCode.length, codeBounds)
                val codeBaselineY = cy - codeBounds.exactCenterY()

                // Upper inner crescent text (centered cleanly at y = 31.4u)
                val upperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink.copy(alpha = 0.86f).toArgb()
                    typeface = boldMono
                    textAlign = Paint.Align.CENTER
                    isSubpixelText = true
                    letterSpacing = 0.08f
                    textSize = 5.4f * u
                }
                var upperBaselineY = cy - 18.6f * u
                if (upperCrescentText.isNotEmpty()) {
                    val maxUpperWidth = 31.5f * u
                    val mUp = upperPaint.measureText(upperCrescentText)
                    if (mUp > maxUpperWidth && mUp > 0f) {
                        upperPaint.textSize = (upperPaint.textSize * (maxUpperWidth / mUp)).coerceAtLeast(3.8f * u)
                    }
                    val upBounds = Rect()
                    upperPaint.getTextBounds(upperCrescentText, 0, upperCrescentText.length, upBounds)
                    upperBaselineY = (cy - 18.4f * u) - upBounds.exactCenterY()
                }

                // Lower inner crescent text (centered cleanly at y = 68.4u)
                val lowerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink.copy(alpha = 0.80f).toArgb()
                    typeface = boldMono
                    textAlign = Paint.Align.CENTER
                    isSubpixelText = true
                    letterSpacing = 0.08f
                    textSize = 5.0f * u
                }
                var lowerBaselineY = cy + 18.4f * u
                if (lowerCrescentText.isNotEmpty()) {
                    val maxLowerWidth = 31.5f * u
                    val mLo = lowerPaint.measureText(lowerCrescentText)
                    if (mLo > maxLowerWidth && mLo > 0f) {
                        lowerPaint.textSize = (lowerPaint.textSize * (maxLowerWidth / mLo)).coerceAtLeast(3.6f * u)
                    }
                    val loBounds = Rect()
                    lowerPaint.getTextBounds(lowerCrescentText, 0, lowerCrescentText.length, loBounds)
                    lowerBaselineY = (cy + 18.4f * u) - loBounds.exactCenterY()
                }

                val yTopOuter = cy - 11.6f * u
                val yTopInner = cy - 9.7f * u
                val yBotInner = cy + 9.7f * u
                val yBotOuter = cy + 11.6f * u

                // Rasterize the full circular date stamp once per size/theme/label into an offscreen bitmap
                // so scrolling never re-runs clipPath + two drawTextOnPath calls on the GPU/Skia thread.
                val bmpW = this.size.width.toInt().coerceIn(1, 1024)
                val bmpH = this.size.height.toInt().coerceIn(1, 1024)
                val bitmap = android.graphics.Bitmap.createBitmap(
                    bmpW,
                    bmpH,
                    android.graphics.Bitmap.Config.ARGB_8888,
                )
                val bc = android.graphics.Canvas(bitmap)
                val scaleX = bmpW.toFloat() / this.size.width.coerceAtLeast(1f)
                val scaleY = bmpH.toFloat() / this.size.height.coerceAtLeast(1f)
                if (scaleX != 1f || scaleY != 1f) {
                    bc.scale(scaleX, scaleY)
                }

                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                }
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                }

                // Subtle rubber-stamp ink wash + concentric outer/inner rings
                fillPaint.color = inkWash.toArgb()
                bc.drawCircle(cx, cy, rOuter, fillPaint)

                strokePaint.color = inkOuter.toArgb()
                strokePaint.strokeWidth = sOuter.width
                bc.drawCircle(cx, cy, rOuter, strokePaint)

                strokePaint.color = inkMid.toArgb()
                strokePaint.strokeWidth = sMid.width
                bc.drawCircle(cx, cy, rMid, strokePaint)

                strokePaint.color = inkCore.toArgb()
                strokePaint.strokeWidth = sCore.width
                bc.drawCircle(cx, cy, rCore, strokePaint)

                // Cardinal micro-ticks at 12 & 6 o'clock
                strokePaint.color = inkTick.toArgb()
                strokePaint.strokeWidth = 0.9f * u
                bc.drawLine(cx, cy - rOuter, cx, cy - rMid, strokePaint)
                bc.drawLine(cx, cy + rMid, cx, cy + rOuter, strokePaint)

                // 5-point postal stars at 9 & 3 o'clock
                val nativeStarsPath = android.graphics.Path().apply {
                    val starOuter = 2.65f * u
                    val starInner = starOuter * 0.44f
                    listOf(cx - rRingCenter, cx + rRingCenter).forEach { sx ->
                        for (i in 0 until 10) {
                            val angle = -PI / 2.0 + i * PI / 5.0
                            val rad = if (i % 2 == 0) starOuter else starInner
                            val px = sx + (cos(angle) * rad).toFloat()
                            val py = cy + (sin(angle) * rad).toFloat()
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                }
                fillPaint.color = inkOuter.toArgb()
                bc.drawPath(nativeStarsPath, fillPaint)

                if (upperCrescentText.isEmpty()) {
                    val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = inkGuide.toArgb()
                        style = Paint.Style.STROKE
                        strokeWidth = 0.7f * u
                        pathEffect = android.graphics.DashPathEffect(floatArrayOf(1.8f * u, 1.8f * u), 0f)
                    }
                    val gr = 23.6f * u
                    bc.drawArc(
                        RectF(cx - gr, cy - gr, cx + gr, cy + gr),
                        216f,
                        108f,
                        false,
                        guidePaint,
                    )
                }

                // Double steel-handstamp bridge bars clipped cleanly to inner core circle
                bc.save()
                bc.clipPath(coreClipPath)
                bc.drawLine(cx - rCore, yTopOuter, cx + rCore, yTopOuter, bridgeOuterPaint)
                bc.drawLine(cx - rCore, yTopInner, cx + rCore, yTopInner, bridgeHairPaint)
                bc.drawLine(cx - rCore, yBotInner, cx + rCore, yBotInner, bridgeHairPaint)
                bc.drawLine(cx - rCore, yBotOuter, cx + rCore, yBotOuter, bridgeOuterPaint)
                bc.restore()

                // Curved top & bottom annular ring inscriptions
                bc.drawTextOnPath(topInscription, topArcPath, 0f, 0f, topPaint)
                bc.drawTextOnPath(bottomInscription, botArcPath, 0f, 0f, botPaint)

                // Central postal code & upper/lower crescent labels
                bc.drawText(displayCode, cx, codeBaselineY, codePaint)
                if (upperCrescentText.isNotEmpty()) {
                    bc.drawText(upperCrescentText, cx, upperBaselineY, upperPaint)
                }
                if (lowerCrescentText.isNotEmpty()) {
                    bc.drawText(lowerCrescentText, cx, lowerBaselineY, lowerPaint)
                }

                val cachedImage = bitmap.asImageBitmap()
                val dstSize = androidx.compose.ui.unit.IntSize(
                    this.size.width.toInt().coerceAtLeast(1),
                    this.size.height.toInt().coerceAtLeast(1),
                )

                onDrawBehind {
                    drawImage(image = cachedImage, dstSize = dstSize)
                }
            },
    )
}

/**
 * Clean perforated postal receipt tear-line that sits neatly inside a framed BrutalistCard
 * without colliding with the outer 2dp card border.
 */
@Composable
fun PostalReceiptDivider(
    modifier: Modifier = Modifier,
    topTint: Color = Color.Transparent,
    bottomTint: Color = Color.Transparent,
) {
    val colors = LocalLankaPostColors.current
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp),
    ) {
        val cy = size.height / 2f
        if (topTint != Color.Transparent) {
            drawRect(color = topTint, topLeft = Offset.Zero, size = Size(size.width, cy))
        }
        if (bottomTint != Color.Transparent) {
            drawRect(color = bottomTint, topLeft = Offset(0f, cy), size = Size(size.width, size.height - cy))
        }
        val inset = 13.dp.toPx()
        val dotR = 3.dp.toPx()
        val ringStroke = Stroke(width = 1.dp.toPx())
        val dashAlpha = if (colors.isDark) 0.52f else 0.34f
        drawCircle(color = colors.background, radius = dotR, center = Offset(inset, cy))
        drawCircle(color = colors.border, radius = dotR, center = Offset(inset, cy), style = ringStroke)
        drawCircle(color = colors.background, radius = dotR, center = Offset(size.width - inset, cy))
        drawCircle(color = colors.border, radius = dotR, center = Offset(size.width - inset, cy), style = ringStroke)
        drawLine(
            color = colors.frame.copy(alpha = dashAlpha),
            start = Offset(inset + 9.dp.toPx(), cy),
            end = Offset(size.width - inset - 9.dp.toPx(), cy),
            strokeWidth = 1.3.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = dash,
        )
    }
}

/**
 * Exact 1894 Nuwara Eliya Post Office panoramic illustration rendered from web NuwaraEliyaPostOffice.tsx.
 */
@Composable
fun NuwaraEliyaBackdrop(
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val isDark = LocalLankaPostColors.current.isDark
    Image(
        painter = painterResource(
            if (isDark) R.drawable.art_nuwara_eliya_dark else R.drawable.art_nuwara_eliya_light,
        ),
        contentDescription = null,
        contentScale = contentScale,
        modifier = modifier,
    )
}

/**
 * Tactile 3D push-button tile with static darker lip backing + GPU-only physical press travel.
 */
@Composable
fun Tactile3DTile(
    lipColor: Color,
    faceColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    lipDepth: Dp = 4.dp,
    stripeFrame: String? = null, // "par_avion" | "ems" | null
    selectedRingColor: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val perf = LocalPerformanceConfig.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val yOffsetState = if (perf.animatePressSprings) {
        val isPressed by interactionSource.collectIsPressedAsState()
        animateDpAsState(
            targetValue = if (isPressed) lipDepth - 1.dp else 0.dp,
            animationSpec = tween(durationMillis = if (isPressed) 55 else 110),
            label = "tactile3d",
        )
    } else {
        null
    }
    val shape = RoundedCornerShape(cornerRadius)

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
        // Static 3D backing lip
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = lipDepth)
                .clip(shape)
                .background(lipColor),
        )

        // Movable face (GPU translationY — 0 relayout frames on tap!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (yOffsetState != null) {
                        Modifier.graphicsLayer { translationY = yOffsetState.value.toPx() }
                    } else {
                        Modifier
                    },
                )
                .clip(shape)
                .then(
                    if (selectedRingColor != null) {
                        Modifier.border(2.5.dp, selectedRingColor, shape)
                    } else {
                        Modifier
                    }
                )
                .background(if (stripeFrame != null) Color.Transparent else faceColor),
        ) {
            if (stripeFrame != null) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    PostalStripeBar(
                        type = stripeFrame,
                        height = 140.dp,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp)
                            .clip(RoundedCornerShape((cornerRadius - 4.dp).coerceAtLeast(8.dp)))
                            .background(faceColor),
                        content = content,
                    )
                }
            } else {
                content()
            }
        }
    }
}

/**
 * Neo-brutalist stamp card with 2dp crisp ink/bronze border and stepped hard block shadow.
 * Draws the stepped block shadow directly in drawBehind (half the layout nodes vs. nested Box!).
 */
@Composable
fun BrutalistCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    shadowOffset: Dp = 3.dp,
    borderColor: Color? = null,
    backgroundColor: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val actualBorder = borderColor ?: colors.frame
    val actualBg = (backgroundColor ?: colors.card).compositeOver(colors.card)
    val shadowColor = colors.shadowInk

    Box(
        modifier = modifier
            .padding(end = shadowOffset, bottom = shadowOffset)
            .drawBehind {
                val off = shadowOffset.toPx()
                val rad = cornerRadius.toPx()
                drawRoundRect(
                    color = shadowColor,
                    topLeft = Offset(off, off),
                    size = size,
                    cornerRadius = CornerRadius(rad, rad),
                )
            }
            .clip(shape)
            .background(actualBg)
            .border(BorderStroke(2.dp, actualBorder), shape),
        content = content,
    )
}

/**
 * Perforated ticket tear-line with semicircular edge notches (matches TrackerClient.tsx).
 */
@Composable
fun PerforatedTicketDivider(modifier: Modifier = Modifier) {
    val colors = LocalLankaPostColors.current
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f) }
    Canvas(modifier = modifier.fillMaxWidth().height(20.dp)) {
        val cy = size.height / 2f
        val notchR = 8.dp.toPx()

        drawLine(
            color = colors.frame.copy(alpha = 0.4f),
            start = Offset(notchR + 4.dp.toPx(), cy),
            end = Offset(size.width - notchR - 4.dp.toPx(), cy),
            strokeWidth = 2.dp.toPx(),
            pathEffect = dash,
        )

        drawCircle(color = colors.background, radius = notchR, center = Offset(0f, cy))
        drawCircle(
            color = colors.frame,
            radius = notchR,
            center = Offset(0f, cy),
            style = Stroke(width = 2.dp.toPx()),
        )
        drawCircle(color = colors.background, radius = notchR, center = Offset(size.width, cy))
        drawCircle(
            color = colors.frame,
            radius = notchR,
            center = Offset(size.width, cy),
            style = Stroke(width = 2.dp.toPx()),
        )
    }
}

@Composable
fun StatusDotBadge(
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
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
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
        )
    }
}
