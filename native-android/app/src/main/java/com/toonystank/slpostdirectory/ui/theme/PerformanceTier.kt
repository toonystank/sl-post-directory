package com.toonystank.slpostdirectory.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

@Immutable
data class PerformanceConfig(
    val isLegacyOrLowRam: Boolean = false,
    val reduceMotion: Boolean = false,
) {
    val idleCycleDelayMs: Long get() = if (isLegacyOrLowRam) 8500L else 5200L
    val routeFadeMs: Int get() = when {
        reduceMotion || isLegacyOrLowRam -> 0
        else -> 140
    }
    val animateSearchTransitions: Boolean get() = !reduceMotion && !isLegacyOrLowRam
    val animatePressSprings: Boolean get() = !reduceMotion && !isLegacyOrLowRam
}

val LocalPerformanceConfig = staticCompositionLocalOf { PerformanceConfig() }

fun detectPerformanceConfig(context: Context): PerformanceConfig {
    val am = runCatching { context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager }.getOrNull()
    val lowRam = am?.isLowRamDevice == true
    val memInfo = ActivityManager.MemoryInfo()
    val totalRamMb = runCatching {
        if (am != null) {
            am.getMemoryInfo(memInfo)
            if (memInfo.totalMem > 0L) memInfo.totalMem / (1024L * 1024L) else Long.MAX_VALUE
        } else {
            Long.MAX_VALUE
        }
    }.getOrDefault(Long.MAX_VALUE)
    val cores = Runtime.getRuntime().availableProcessors()
    val oldApi = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P // Android 9 and older
    val animScale = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
    val isBudgetOrLegacy = lowRam || oldApi || cores <= 4 || totalRamMb <= 4200L

    return PerformanceConfig(
        isLegacyOrLowRam = isBudgetOrLegacy,
        reduceMotion = animScale <= 0.01f,
    )
}

@Composable
fun rememberPerformanceConfig(): PerformanceConfig {
    val context = LocalContext.current
    return remember(context) { detectPerformanceConfig(context) }
}
