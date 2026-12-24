package com.toonystank.slpostdirectory.ui.components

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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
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
 * Sri Lanka Post Circular Date Stamp (CDS) postmark (matches Postmark.tsx).
 */
@Composable
fun PostmarkStamp(
    code: String,
    label: String = "SRI LANKA",
    size: Dp = 58.dp,
    rotateDegrees: Float = -10f,
    toneRed: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    val ink = if (toneRed) colors.primary else colors.foreground

    Box(
        modifier = modifier
            .size(size)
            .rotate(rotateDegrees),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val c = Offset(this.size.width / 2f, this.size.height / 2f)
                    val rOuter = this.size.minDimension * 0.47f
                    val rMid = this.size.minDimension * 0.43f
                    val rInner = this.size.minDimension * 0.28f
                    val yTop = c.y - rInner * 0.42f
                    val yBot = c.y + rInner * 0.42f
                    val dx = rInner * 0.88f

                    val starsPath = Path().apply {
                        val outerR = this@drawWithCache.size.minDimension * 0.032f
                        val innerR = outerR * 0.45f
                        listOf(c.x - (rOuter + rInner) / 2f, c.x + (rOuter + rInner) / 2f).forEach { sx ->
                            for (i in 0 until 10) {
                                val a = -PI / 2 + i * PI / 5
                                val rad = if (i % 2 == 0) outerR else innerR
                                val px = sx + (cos(a) * rad).toFloat()
                                val py = c.y + (sin(a) * rad).toFloat()
                                if (i == 0) moveTo(px, py) else lineTo(px, py)
                            }
                            close()
                        }
                    }

                    val bg = colors.background
                    val inkOuter = ink.copy(alpha = 0.88f)
                    val inkMid = ink.copy(alpha = 0.65f)
                    val inkInner = ink.copy(alpha = 0.82f)
                    val sOuter = Stroke(width = 2.dp.toPx())
                    val sMid = Stroke(width = 0.8.dp.toPx())
                    val sInner = Stroke(width = 1.2.dp.toPx())
                    val bridgeW = 1.1.dp.toPx()

                    onDrawBehind {
                        drawCircle(bg, rOuter, c)
                        drawCircle(inkOuter, rOuter, c, style = sOuter)
                        drawCircle(inkMid, rMid, c, style = sMid)
                        drawCircle(inkInner, rInner, c, style = sInner)
                        drawLine(inkInner, Offset(c.x - dx, yTop), Offset(c.x + dx, yTop), strokeWidth = bridgeW)
                        drawLine(inkInner, Offset(c.x - dx, yBot), Offset(c.x + dx, yBot), strokeWidth = bridgeW)
                        drawPath(starsPath, inkOuter)
                    }
                },
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label.take(12),
                color = ink.copy(alpha = 0.85f),
                fontFamily = FontFamily.Monospace,
                fontSize = if (size >= 64.dp) 5.5.sp else 4.6.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                lineHeight = 6.sp,
            )
            Text(
                text = code.ifBlank { "LK" },
                color = ink,
                fontFamily = FontFamily.Monospace,
                fontSize = if (size >= 64.dp) 10.5.sp else 8.8.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                lineHeight = 11.sp,
            )
            Text(
                text = "SL POST",
                color = ink.copy(alpha = 0.72f),
                fontFamily = FontFamily.Monospace,
                fontSize = if (size >= 64.dp) 5.2.sp else 4.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                lineHeight = 5.5.sp,
            )
        }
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
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val yOffset by animateDpAsState(
        targetValue = if (isPressed) lipDepth - 1.dp else 0.dp,
        animationSpec = tween(durationMillis = if (isPressed) 55 else 110),
        label = "tactile3d",
    )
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
                .graphicsLayer { translationY = yOffset.toPx() }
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
