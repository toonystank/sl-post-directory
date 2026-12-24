package com.toonystank.slpostdirectory.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class LankaPostColors(
    val isDark: Boolean,
    val background: Color,
    val foreground: Color,
    val card: Color,
    val primary: Color,
    val primaryForeground: Color,
    val secondary: Color,
    val secondaryForeground: Color,
    val muted: Color,
    val mutedForeground: Color,
    val border: Color,
    val frame: Color,
    val shadowInk: Color,
    val stripeGap: Color,
    val statusOpen: Color,
    val statusClosing: Color,
    val statusClosed: Color,
    val statusHoliday: Color,
    val bezelTop: Color,
    val bezelBottom: Color,
    val bezelLip: Color,
    val codGreen: Color,
    val codGreenLip: Color,
    val airBlue: Color,
    val airBlueLip: Color,
    val redLip: Color,
    val yellowLip: Color,
)

val DayPostColors = LankaPostColors(
    isDark = false,
    background = Color(0xFFFBF7EF),
    foreground = Color(0xFF1A1714),
    card = Color(0xFFFFFDF8),
    primary = Color(0xFFB4161B),
    primaryForeground = Color(0xFFFDFBF7),
    secondary = Color(0xFFF5B700),
    secondaryForeground = Color(0xFF1A1714),
    muted = Color(0xFFEFE8DA),
    mutedForeground = Color(0xFF6B6158),
    border = Color(0xFFE4DACB),
    frame = Color(0xFF1A1714),
    shadowInk = Color(0xFF1A1714),
    stripeGap = Color(0xFFFFFDF8),
    statusOpen = Color(0xFF1F7A3E),
    statusClosing = Color(0xFFAD6800),
    statusClosed = Color(0xFFB4161B),
    statusHoliday = Color(0xFF594B8A),
    bezelTop = Color(0xFFB4161B),
    bezelBottom = Color(0xFF961015),
    bezelLip = Color(0xFF740C10),
    codGreen = Color(0xFF15803D),
    codGreenLip = Color(0xFF0D5327),
    airBlue = Color(0xFF1D4E9E),
    airBlueLip = Color(0xFF102E63),
    redLip = Color(0xFF7E0E12),
    yellowLip = Color(0xFF9A6F00),
)

val NightMailColors = LankaPostColors(
    isDark = true,
    background = Color(0xFF14110E),
    foreground = Color(0xFFF5EFE6),
    card = Color(0xFF211C18),
    primary = Color(0xFFE52E35),
    primaryForeground = Color(0xFFFDFBF7),
    secondary = Color(0xFFFABA10),
    secondaryForeground = Color(0xFF14110E),
    muted = Color(0xFF2E2823),
    mutedForeground = Color(0xFFB8AFA4),
    border = Color(0xFF433B33),
    frame = Color(0xFF726150),
    shadowInk = Color(0xFF382F27),
    stripeGap = Color(0xFF312A24),
    statusOpen = Color(0xFF4ADE80),
    statusClosing = Color(0xFFFBBF24),
    statusClosed = Color(0xFFF87171),
    statusHoliday = Color(0xFFB7A5F5),
    bezelTop = Color(0xFFD9262D),
    bezelBottom = Color(0xFF9C141A),
    bezelLip = Color(0xFF5E0B0F),
    codGreen = Color(0xFF15803D),
    codGreenLip = Color(0xFF0D5327),
    airBlue = Color(0xFF1D4E9E),
    airBlueLip = Color(0xFF102E63),
    redLip = Color(0xFF7E0E12),
    yellowLip = Color(0xFF9A6F00),
)

@Immutable
data class ServicePalette(
    val fill: Color,
    val darkAccent: Color,
    val lip: Color,
    val stripeType: String? = null, // "ems" | "par_avion" | null
)

fun servicePaletteFor(serviceId: String): ServicePalette = when (serviceId) {
    "ems" -> ServicePalette(Color(0xFF0035AD), Color(0xFF6B8CFF), Color(0xFF002270), "ems")
    "air_parcel" -> ServicePalette(Color(0xFFB45309), Color(0xFFF59E0B), Color(0xFF7C3704))
    "air_letter" -> ServicePalette(Color(0xFF1D4E9E), Color(0xFF6E9BE8), Color(0xFF113168), "par_avion")
    "air_printed" -> ServicePalette(Color(0xFF2E4C96), Color(0xFF8EA6E6), Color(0xFF1D3268), "par_avion")
    "u_packet" -> ServicePalette(Color(0xFF0F766E), Color(0xFF2DD4BF), Color(0xFF0A4F4A))
    "tds" -> ServicePalette(Color(0xFF6D28D9), Color(0xFFA78BFA), Color(0xFF4B189C))
    "sea_parcel" -> ServicePalette(Color(0xFF0E4A6B), Color(0xFF38BDF8), Color(0xFF082F45))
    "sea_letter" -> ServicePalette(Color(0xFF0369A1), Color(0xFF38BDF8), Color(0xFF02466B))
    "sea_printed" -> ServicePalette(Color(0xFF155E75), Color(0xFF22D3EE), Color(0xFF0C3D4D))
    "letter" -> ServicePalette(Color(0xFFB4161B), Color(0xFFF0585C), Color(0xFF7E0E12))
    "open_article" -> ServicePalette(Color(0xFF0F766E), Color(0xFF2DD4BF), Color(0xFF0A4F4A))
    "parcel" -> ServicePalette(Color(0xFF15803D), Color(0xFF4ADE80), Color(0xFF0D5327))
    "courier", "speed_post" -> ServicePalette(Color(0xFFC2410C), Color(0xFFFB923C), Color(0xFF872B06))
    "state" -> ServicePalette(Color(0xFF7F1D1D), Color(0xFFFCA5A5), Color(0xFF521010))
    "newspaper" -> ServicePalette(Color(0xFF475569), Color(0xFFCBD5E1), Color(0xFF2D3748))
    "postcard" -> ServicePalette(Color(0xFFA16207), Color(0xFFFACC15), Color(0xFF6E4204))
    "cod" -> ServicePalette(Color(0xFF15803D), Color(0xFF4ADE80), Color(0xFF0D5327))
    else -> ServicePalette(Color(0xFFB4161B), Color(0xFFF0585C), Color(0xFF7E0E12))
}

val LocalLankaPostColors = staticCompositionLocalOf { DayPostColors }

private val LankaPostTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        letterSpacing = 0.6.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        letterSpacing = 0.5.sp,
    ),
)

@Composable
fun LankaPostTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }
    val lpColors = if (useDark) NightMailColors else DayPostColors

    val materialScheme = if (useDark) {
        darkColorScheme(
            primary = lpColors.primary,
            onPrimary = lpColors.primaryForeground,
            secondary = lpColors.secondary,
            onSecondary = lpColors.secondaryForeground,
            background = lpColors.background,
            onBackground = lpColors.foreground,
            surface = lpColors.card,
            onSurface = lpColors.foreground,
            surfaceVariant = lpColors.muted,
            onSurfaceVariant = lpColors.mutedForeground,
            outline = lpColors.border,
            error = lpColors.primary,
        )
    } else {
        lightColorScheme(
            primary = lpColors.primary,
            onPrimary = lpColors.primaryForeground,
            secondary = lpColors.secondary,
            onSecondary = lpColors.secondaryForeground,
            background = lpColors.background,
            onBackground = lpColors.foreground,
            surface = lpColors.card,
            onSurface = lpColors.foreground,
            surfaceVariant = lpColors.muted,
            onSurfaceVariant = lpColors.mutedForeground,
            outline = lpColors.border,
            error = lpColors.primary,
        )
    }

    CompositionLocalProvider(LocalLankaPostColors provides lpColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = LankaPostTypography,
            content = content,
        )
    }
}
