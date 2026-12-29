package com.toonystank.slpostdirectory.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.toonystank.slpostdirectory.R
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors
import com.toonystank.slpostdirectory.ui.theme.LocalPerformanceConfig
import kotlinx.coroutines.delay

enum class HeroIdleScene(val durationMs: Int) {
    DROP(1550),
    PARCEL(1650),
    CHIME(1600),
    PLANE(1850),
    FLYBY(1800),
    CANCEL(1700),
}

class HeroSceneController {
    var activeScene by mutableStateOf<HeroIdleScene?>(null)
    val progress = Animatable(0f)
    var triggerCount by mutableIntStateOf(0)
    private var nextIndex = 0

    private val cycleOrder = listOf(
        HeroIdleScene.DROP,
        HeroIdleScene.CHIME,
        HeroIdleScene.PLANE,
        HeroIdleScene.PARCEL,
        HeroIdleScene.CANCEL,
        HeroIdleScene.FLYBY,
    )

    fun nextScene(): HeroIdleScene {
        val scene = cycleOrder[nextIndex % cycleOrder.size]
        nextIndex++
        return scene
    }

    fun triggerInteractive() {
        triggerCount++
    }
}

@Composable
fun rememberHeroSceneController(isPaused: Boolean = false): HeroSceneController {
    val controller = remember { HeroSceneController() }
    val perf = LocalPerformanceConfig.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecycleResumed = false
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val effectivelyPaused = isPaused || !isLifecycleResumed
    var handledTriggerCount by remember { mutableIntStateOf(0) }

    // Auto-play welcome scene, pause completely when search is expanded, scrolled, or app backgrounded (0% idle CPU/GPU)
    LaunchedEffect(controller.triggerCount, effectivelyPaused, perf.reduceMotion) {
        if (effectivelyPaused) {
            controller.activeScene = null
            return@LaunchedEffect
        }
        if (controller.triggerCount > handledTriggerCount) {
            handledTriggerCount = controller.triggerCount
            val scene = controller.nextScene()
            controller.activeScene = scene
            controller.progress.snapTo(0f)
            controller.progress.animateTo(1f, animationSpec = tween(scene.durationMs, easing = LinearEasing))
            controller.activeScene = null
            if (perf.reduceMotion) return@LaunchedEffect
        } else {
            if (perf.reduceMotion) return@LaunchedEffect
            delay(if (perf.isLegacyOrLowRam) 2400L else 1800L)
        }
        while (true) {
            val scene = controller.nextScene()
            controller.activeScene = scene
            controller.progress.snapTo(0f)
            controller.progress.animateTo(1f, animationSpec = tween(scene.durationMs, easing = LinearEasing))
            controller.activeScene = null
            delay(perf.idleCycleDelayMs)
        }
    }
    return controller
}

/**
 * Full-width background flyby layer for origami Paper Plane & Flying Airmail Envelope scenes.
 * Reads progress strictly inside Canvas draw phase (0 recompositions per frame!).
 */
@Composable
fun HeroBackgroundFlybyLayer(
    controller: HeroSceneController,
    modifier: Modifier = Modifier,
) {
    val scene = controller.activeScene
    if (scene != HeroIdleScene.PLANE && scene != HeroIdleScene.FLYBY) return

    val colors = LocalLankaPostColors.current
    val wingTop = remember { Path() }
    val wingFold = remember { Path() }
    val trail = remember { Path() }
    val flap = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 9f), 0f) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(132.dp),
    ) {
        val p = controller.progress.value
        val w = size.width
        val h = size.height
        val alpha = when {
            p < 0.16f -> (p / 0.16f) * 0.92f
            p > 0.84f -> ((1f - p) / 0.16f) * 0.92f
            else -> 0.92f
        }.coerceIn(0f, 1f)

        val x = (-0.12f + p * 1.24f) * w
        val y = (0.72f - p * 0.56f) * h

        if (scene == HeroIdleScene.PLANE) {
            val yScale = 1f - p * 0.3f
            drawCircle(colors.foreground.copy(alpha = alpha * 0.6f), 3.4.dp.toPx(), Offset(x - 0.07f * w, y + 6.dp.toPx() * yScale))
            drawCircle(colors.secondary.copy(alpha = alpha * 0.9f), 2.9.dp.toPx(), Offset(x - 0.13f * w, y + 11.dp.toPx() * yScale))
            drawCircle(colors.primary.copy(alpha = alpha * 0.85f), 2.4.dp.toPx(), Offset(x - 0.19f * w, y + 15.dp.toPx() * yScale))

            val planeW = 42.dp.toPx()
            val planeH = 28.dp.toPx()
            wingTop.reset()
            wingTop.moveTo(planeW * 0.06f, planeH * 0.56f)
            wingTop.lineTo(planeW * 0.95f, planeH * 0.14f)
            wingTop.lineTo(planeW * 0.44f, planeH * 0.78f)
            wingTop.close()

            wingFold.reset()
            wingFold.moveTo(planeW * 0.44f, planeH * 0.78f)
            wingFold.lineTo(planeW * 0.95f, planeH * 0.14f)
            wingFold.lineTo(planeW * 0.56f, planeH * 0.92f)
            wingFold.close()

            withTransform({
                translate(left = x - planeW / 2f, top = y - planeH / 2f)
                rotate(degrees = -12f, pivot = Offset(planeW / 2f, planeH / 2f))
            }) {
                drawPath(wingTop, color = Color(0xFFFFFDF8).copy(alpha = alpha))
                drawPath(wingFold, color = Color(0xFFD7263D).copy(alpha = alpha))
                drawPath(
                    wingTop,
                    color = Color(0xFF1D4E9E).copy(alpha = alpha),
                    style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round),
                )
            }
        } else {
            val envW = 36.dp.toPx()
            val envH = 23.dp.toPx()
            trail.reset()
            trail.moveTo(x - envW * 1.4f, y + envH * 0.65f)
            trail.quadraticTo(x - envW * 0.7f, y + envH * 0.85f, x - envW * 0.15f, y + envH * 0.25f)

            drawPath(
                path = trail,
                color = colors.foreground.copy(alpha = alpha * 0.48f),
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, pathEffect = dashEffect),
            )

            flap.reset()
            flap.moveTo(2f, 2f)
            flap.lineTo(envW / 2f, envH * 0.58f)
            flap.lineTo(envW - 2f, 2f)

            withTransform({
                translate(left = x - envW / 2f, top = y - envH / 2f)
                rotate(degrees = -10f, pivot = Offset(envW / 2f, envH / 2f))
            }) {
                val cr = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                drawRoundRect(color = Color(0xFFFAF4EC).copy(alpha = alpha), size = Size(envW, envH), cornerRadius = cr)
                drawRoundRect(
                    color = Color(0xFF1D4E9E).copy(alpha = alpha),
                    size = Size(envW, envH),
                    cornerRadius = cr,
                    style = Stroke(width = 1.8.dp.toPx()),
                )
                drawPath(flap, color = Color(0xFFD7263D).copy(alpha = alpha), style = Stroke(width = 1.8.dp.toPx()))
                drawRect(
                    color = Color(0xFFD7263D).copy(alpha = alpha),
                    topLeft = Offset(envW * 0.72f, envH * 0.16f),
                    size = Size(envW * 0.16f, envH * 0.24f),
                )
            }
        }
    }
}

/**
 * Interactive animated Sri Lankan PillarBox + Colombo GPO & Kandy Postmarks cluster.
 * All per-frame reads happen strictly inside graphicsLayer & Canvas draw blocks (0 recompositions/frame!)
 * for rock-solid 60fps on older and low-RAM Android devices.
 */
@Composable
fun AnimatedHeroPostalCluster(
    controller: HeroSceneController,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLankaPostColors.current
    val haptic = LocalHapticFeedback.current
    val scene = controller.activeScene

    // Reusable paths so draw loops allocate 0 Path objects per frame
    val wavePath = remember { Path() }
    val sheenPath = remember { Path() }
    val letterFlap = remember { Path() }

    Box(
        modifier = modifier
            .width(126.dp)
            .height(114.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    controller.triggerInteractive()
                },
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Ambient radial glow & cancellation waves & ripple rings behind cluster
        if (scene != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = controller.progress.value
                val glowAlpha = kotlin.math.sin((p * Math.PI).toFloat()) * 0.32f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFD92D2E).copy(alpha = glowAlpha),
                            Color(0xFFFACC15).copy(alpha = glowAlpha * 0.45f),
                            Color.Transparent,
                        ),
                    ),
                    radius = size.minDimension * 0.56f,
                    center = center,
                )

                if (scene == HeroIdleScene.PARCEL && p > 0.55f) {
                    val t = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
                    drawCircle(
                        color = colors.primary.copy(alpha = (1f - t) * 0.72f),
                        radius = size.minDimension * (0.28f + t * 0.34f),
                        center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }

                if (scene == HeroIdleScene.CANCEL) {
                    val waveAlpha = kotlin.math.sin((p * Math.PI).toFloat()) * 0.75f
                    val shiftX = (-14f + p * 38f).dp.toPx()
                    val step8 = 8.dp.toPx()
                    val step16 = 16.dp.toPx()
                    val amp = 5.dp.toPx()
                    val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    val color = colors.foreground.copy(alpha = waveAlpha)

                    for (i in 0..3) {
                        val y0 = size.height * (0.22f + i * 0.12f)
                        wavePath.reset()
                        wavePath.moveTo(shiftX, y0)
                        var x = shiftX
                        repeat(4) {
                            wavePath.quadraticTo(x + step8, y0 - amp, x + step16, y0)
                            x += step16
                        }
                        drawPath(wavePath, color = color, style = stroke)
                    }
                }

                if ((scene == HeroIdleScene.DROP && p > 0.60f) || (scene == HeroIdleScene.CANCEL && p < 0.75f)) {
                    val t = if (scene == HeroIdleScene.DROP) ((p - 0.60f) / 0.40f) else (p / 0.75f)
                    drawCircle(
                        color = colors.primary.copy(alpha = (1f - t).coerceIn(0f, 1f) * 0.7f),
                        radius = 26.dp.toPx() * (0.8f + t * 0.62f),
                        center = Offset(size.width - 31.dp.toPx(), 31.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }

                if ((scene == HeroIdleScene.FLYBY && p > 0.20f) || (scene == HeroIdleScene.CANCEL && p > 0.25f)) {
                    val t = ((p - 0.22f) / 0.65f).coerceIn(0f, 1f)
                    drawCircle(
                        color = colors.secondary.copy(alpha = (1f - t) * 0.85f),
                        radius = 25.dp.toPx() * (0.8f + t * 0.62f),
                        center = Offset(30.dp.toPx(), size.height - 34.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
        }

        // Colombo GPO Postmark (Top-Right) — GPU graphicsLayer read (0 recompositions!)
        Image(
            painter = painterResource(
                if (colors.isDark) R.drawable.art_postmark_colombo_dark else R.drawable.art_postmark_colombo_light,
            ),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(64.dp)
                .graphicsLayer {
                    val sc = controller.activeScene
                    if (sc == null) {
                        scaleX = 1f; scaleY = 1f; rotationZ = 0f
                        return@graphicsLayer
                    }
                    val p = controller.progress.value
                    var s = 1f
                    var rot = 0f
                    when (sc) {
                        HeroIdleScene.DROP -> when {
                            p in 0.62f..0.76f -> { val t = (p - 0.62f) / 0.14f; s = 1f + 0.16f * t; rot = -6f * t }
                            p > 0.76f -> { val t = (p - 0.76f) / 0.24f; s = 1.16f - 0.16f * t; rot = -6f * (1f - t) }
                        }
                        HeroIdleScene.CANCEL -> when {
                            p < 0.28f -> { val t = p / 0.28f; s = 1f + 0.17f * t; rot = -7f * t }
                            p < 0.62f -> { val t = (p - 0.28f) / 0.34f; s = 1.17f - 0.17f * t; rot = -7f * (1f - t) }
                        }
                        HeroIdleScene.PLANE -> {
                            val wv = kotlin.math.sin((p * Math.PI).toFloat())
                            s = 1f + 0.07f * wv; rot = 8f * wv
                        }
                        HeroIdleScene.CHIME -> {
                            val wv = kotlin.math.sin((p * Math.PI).toFloat())
                            s = 1f + 0.05f * wv; rot = 5f * wv
                        }
                        else -> {}
                    }
                    scaleX = s; scaleY = s; rotationZ = rot
                },
        )

        // Kandy Postmark (Bottom-Left) — GPU graphicsLayer read (0 recompositions!)
        Image(
            painter = painterResource(
                if (colors.isDark) R.drawable.art_postmark_kandy_dark else R.drawable.art_postmark_kandy_light,
            ),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 4.dp)
                .size(62.dp)
                .graphicsLayer {
                    val sc = controller.activeScene
                    if (sc == null) {
                        scaleX = 1f; scaleY = 1f; rotationZ = 0f
                        return@graphicsLayer
                    }
                    val p = controller.progress.value
                    var s = 1f
                    var rot = 0f
                    when (sc) {
                        HeroIdleScene.FLYBY -> when {
                            p in 0.15f..0.38f -> { val t = (p - 0.15f) / 0.23f; s = 1f + 0.15f * t; rot = 7f * t }
                            p in 0.38f..0.75f -> { val t = (p - 0.38f) / 0.37f; s = 1.15f - 0.15f * t; rot = 7f * (1f - t) }
                        }
                        HeroIdleScene.CANCEL -> when {
                            p in 0.22f..0.48f -> { val t = (p - 0.22f) / 0.26f; s = 1f + 0.16f * t; rot = 7f * t }
                            p > 0.48f -> { val t = ((p - 0.48f) / 0.36f).coerceAtMost(1f); s = 1.16f - 0.16f * t; rot = 7f * (1f - t) }
                        }
                        HeroIdleScene.CHIME -> {
                            val wv = kotlin.math.sin((p * Math.PI).toFloat())
                            s = 1f + 0.05f * wv; rot = -5f * wv
                        }
                        else -> {}
                    }
                    scaleX = s; scaleY = s; rotationZ = rot
                },
        )

        // Exact 3D PillarBox with GPU-only squash-and-settle transform
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .width(74.dp)
                .height(102.dp)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.94f)
                    val sc = controller.activeScene
                    if (sc != HeroIdleScene.DROP && sc != HeroIdleScene.PARCEL) {
                        scaleY = 1f; translationY = 0f
                        return@graphicsLayer
                    }
                    val p = controller.progress.value
                    if (sc == HeroIdleScene.DROP) {
                        scaleY = when {
                            p in 0.58f..0.72f -> 1f - 0.035f * ((p - 0.58f) / 0.14f)
                            p in 0.72f..0.86f -> 0.965f + 0.045f * ((p - 0.72f) / 0.14f)
                            p > 0.86f -> 1.01f - 0.01f * ((p - 0.86f) / 0.14f)
                            else -> 1f
                        }
                        translationY = if (p in 0.58f..0.75f) 4f * ((p - 0.58f) / 0.17f) else 0f
                    } else {
                        scaleY = when {
                            p in 0.58f..0.71f -> 1f - 0.06f * ((p - 0.58f) / 0.13f)
                            p in 0.71f..0.85f -> 0.94f + 0.078f * ((p - 0.71f) / 0.14f)
                            p > 0.85f -> 1.018f - 0.018f * ((p - 0.85f) / 0.15f)
                            else -> 1f
                        }
                        translationY = if (p in 0.58f..0.75f) 7f * ((p - 0.58f) / 0.17f) else 0f
                    }
                },
        ) {
            PillarBoxArt(width = 74.dp, modifier = Modifier.align(Alignment.BottomCenter))

            // Animated overlays anchored directly to PillarBox coordinates (draw-phase only!)
            if (scene == HeroIdleScene.DROP || scene == HeroIdleScene.PARCEL || scene == HeroIdleScene.CHIME) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val p = controller.progress.value
                    val sx = size.width / 240f
                    val sy = size.height / 330f

                    if (scene == HeroIdleScene.CHIME) {
                        val hornCenter = Offset(110f * sx, 147f * sy)
                        if (p > 0.05f) {
                            val t1 = ((p - 0.05f) / 0.72f).coerceIn(0f, 1f)
                            drawCircle(
                                color = Color(0xFFFACC15).copy(alpha = (1f - t1) * 0.9f),
                                radius = (18f + t1 * 44f) * sx,
                                center = hornCenter,
                                style = Stroke(width = 2.6.dp.toPx()),
                            )
                        }
                        if (p > 0.28f) {
                            val t2 = ((p - 0.28f) / 0.72f).coerceIn(0f, 1f)
                            drawCircle(
                                color = Color(0xFFFACC15).copy(alpha = (1f - t2) * 0.9f),
                                radius = (18f + t2 * 44f) * sx,
                                center = hornCenter,
                                style = Stroke(width = 2.6.dp.toPx()),
                            )
                        }
                        clipRect(left = 54f * sx, top = 54f * sy, right = 182f * sx, bottom = 244f * sy) {
                            val sweep = -120f + p * 340f
                            sheenPath.reset()
                            sheenPath.moveTo(sweep * sx, 40f * sy)
                            sheenPath.lineTo((sweep + 46f) * sx, 40f * sy)
                            sheenPath.lineTo((sweep - 26f) * sx, 250f * sy)
                            sheenPath.lineTo((sweep - 72f) * sx, 250f * sy)
                            sheenPath.close()
                            val sheenAlpha = kotlin.math.sin((p * Math.PI).toFloat()) * 0.36f
                            drawPath(sheenPath, color = Color.White.copy(alpha = sheenAlpha))
                        }
                    }

                    if (scene == HeroIdleScene.DROP || scene == HeroIdleScene.PARCEL) {
                        val isLetter = scene == HeroIdleScene.DROP
                        val slotBottomY = 107f * sy
                        clipRect(left = -60f * sx, top = -100f * sy, right = 300f * sx, bottom = slotBottomY) {
                            val itemAlpha = when {
                                p < 0.16f -> p / 0.16f
                                p > 0.86f -> (1f - p) / 0.14f
                                else -> 1f
                            }.coerceIn(0f, 1f)

                            val eased = FastOutSlowInEasing.transform((p / 0.62f).coerceIn(0f, 1f))
                            val slideIntoSlot = ((p - 0.60f) / 0.40f).coerceIn(0f, 1f)
                            val dx = (if (isLetter) -34f else 36f) * (1f - eased) * sx
                            val dy = (-68f * (1f - eased) + 32f * slideIntoSlot) * sy
                            val rot = (if (isLetter) -16f else 15f) * (1f - eased)
                            val itemScale = 1.08f - 0.16f * eased - 0.12f * slideIntoSlot

                            val wBox = 56f * sx
                            val hBox = 30f * sy
                            val cx = 110f * sx + dx
                            val cy = 92f * sy + dy

                            withTransform({
                                translate(left = cx - wBox / 2f, top = cy - hBox / 2f)
                                rotate(degrees = rot, pivot = Offset(wBox / 2f, hBox / 2f))
                                scale(scaleX = itemScale, scaleY = itemScale, pivot = Offset(wBox / 2f, hBox / 2f))
                            }) {
                                if (isLetter) {
                                    val cr = CornerRadius(3f * sx, 3f * sx)
                                    drawRoundRect(Color(0xFFFFFDF8).copy(alpha = itemAlpha), size = Size(wBox, hBox), cornerRadius = cr)
                                    drawRoundRect(Color(0xFF1D4E9E).copy(alpha = itemAlpha), size = Size(wBox, hBox), cornerRadius = cr, style = Stroke(width = 2.6f * sx))
                                    letterFlap.reset()
                                    letterFlap.moveTo(2f * sx, 2f * sy)
                                    letterFlap.lineTo(wBox / 2f, hBox * 0.6f)
                                    letterFlap.lineTo(wBox - 2f * sx, 2f * sy)
                                    drawPath(letterFlap, color = Color(0xFFD7263D).copy(alpha = itemAlpha), style = Stroke(width = 2.4f * sx))
                                    drawRect(Color(0xFFD7263D).copy(alpha = itemAlpha), Offset(wBox * 0.74f, hBox * 0.16f), Size(wBox * 0.16f, hBox * 0.34f))
                                } else {
                                    val cr = CornerRadius(3.5f * sx, 3.5f * sx)
                                    drawRoundRect(Color(0xFFD6A874).copy(alpha = itemAlpha), size = Size(wBox, hBox), cornerRadius = cr)
                                    drawRect(Color(0xFFD7263D).copy(alpha = itemAlpha), Offset(0f, hBox * 0.38f), Size(wBox, hBox * 0.24f))
                                    drawRect(Color(0xFFFACC15).copy(alpha = itemAlpha), Offset(wBox * 0.42f, 0f), Size(wBox * 0.18f, hBox))
                                    drawRoundRect(Color(0xFF6B4423).copy(alpha = itemAlpha), size = Size(wBox, hBox), cornerRadius = cr, style = Stroke(width = 2.4f * sx))
                                }
                            }
                        }

                        if (p > 0.60f) {
                            val sp = ((p - 0.60f) / 0.38f).coerceIn(0f, 1f)
                            val sparkAlpha = kotlin.math.sin((sp * Math.PI).toFloat())
                            val dist = (6f + sp * 16f) * sx
                            val slotX = 110f * sx
                            val slotY = 98f * sy
                            val sparkColor = Color(0xFFFACC15).copy(alpha = sparkAlpha)
                            val sw = 2.5.dp.toPx()

                            drawLine(sparkColor, Offset(slotX - 21.6f * sx, slotY - 6.6f * sy), Offset(slotX - (21.6f * sx + 0.9f * dist), slotY - (6.6f * sy + 0.55f * dist)), sw, StrokeCap.Round)
                            drawLine(sparkColor, Offset(slotX + 21.6f * sx, slotY - 6.6f * sy), Offset(slotX + (21.6f * sx + 0.9f * dist), slotY - (6.6f * sy + 0.55f * dist)), sw, StrokeCap.Round)
                            drawLine(sparkColor, Offset(slotX, slotY - 12.6f * sy), Offset(slotX, slotY - (12.6f * sy + 1.05f * dist)), sw, StrokeCap.Round)
                        }
                    }
                }
            }
        }
    }
}
