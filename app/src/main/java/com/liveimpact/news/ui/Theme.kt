package com.liveimpact.news.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.liveimpact.news.domain.ImpactLevel

val HighImpactColor = Color(0xFFEF4444)
val HighImpactTextLight = Color(0xFFB91C1C)
val HighImpactContainerDark = Color(0xFF3F1518)
val HighImpactContainerLight = Color(0xFFFEE2E2)

val MidImpactColor = Color(0xFFF59E0B)
val MidImpactTextLight = Color(0xFFB45309)
val MidImpactContainerDark = Color(0xFF3B280C)
val MidImpactContainerLight = Color(0xFFFEF3C7)

val LowImpactColor = Color(0xFF14B8A6)
val LowImpactTextLight = Color(0xFF0F766E)
val LowImpactContainerDark = Color(0xFF0E3430)
val LowImpactContainerLight = Color(0xFFCCFBF1)

val LiveGreen = Color(0xFF22C55E)
val LiveGreenTextLight = Color(0xFF15803D)

val MarketUpDark = Color(0xFF34D399)
val MarketUpLight = Color(0xFF047857)
val MarketDownDark = Color(0xFFF87171)
val MarketDownLight = Color(0xFFB91C1C)

val DarkHeadingText = Color(0xFFFFFFFF)
val DarkBodyText = Color(0xFFF2F2F2)
val DarkSecondaryText = Color(0xFFB3B3B3)
val DarkDisabledText = Color(0xFF777777)
val DarkPlaceholderText = Color(0xFF888888)
val DarkIconTint = Color(0xFFEAEAEA)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF262626),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFEAEAEA),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF222222),
    onSecondaryContainer = Color(0xFFF2F2F2),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF171717),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF222222),
    onSurfaceVariant = Color(0xFFB3B3B3),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF171717),
    surfaceContainerHigh = Color(0xFF1E1E1E),
    surfaceContainerHighest = Color(0xFF262626),
    outline = Color(0xFF2A2A2A),
    outlineVariant = Color(0xFF262626),
    error = HighImpactColor,
    onError = Color(0xFFFFFFFF)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF111111),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5E5E5),
    onPrimaryContainer = Color(0xFF111111),
    secondary = Color(0xFF404040),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0F0F0),
    onSecondaryContainer = Color(0xFF111111),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF0A0A0A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0A0A0A),
    surfaceVariant = Color(0xFFF0F0F0),
    onSurfaceVariant = Color(0xFF525252),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F7F7),
    surfaceContainer = Color(0xFFF2F2F2),
    surfaceContainerHigh = Color(0xFFECECEC),
    surfaceContainerHighest = Color(0xFFE5E5E5),
    outline = Color(0xFFD4D4D4),
    outlineVariant = Color(0xFFE5E5E5),
    error = HighImpactTextLight,
    onError = Color.White
)

private val EditorialTypography = Typography(
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp
    )
)

@Composable
fun impactAccentColor(level: ImpactLevel): Color = when (level) {
    ImpactLevel.HIGH -> HighImpactColor
    ImpactLevel.MID -> MidImpactColor
    ImpactLevel.LOW -> LowImpactColor
}

@Composable
fun impactTextColor(level: ImpactLevel, darkTheme: Boolean): Color = when (level) {
    ImpactLevel.HIGH -> if (darkTheme) HighImpactColor else HighImpactTextLight
    ImpactLevel.MID -> if (darkTheme) MidImpactColor else MidImpactTextLight
    ImpactLevel.LOW -> if (darkTheme) LowImpactColor else LowImpactTextLight
}

@Composable
fun impactContainerColor(level: ImpactLevel, darkTheme: Boolean): Color = when (level) {
    ImpactLevel.HIGH -> if (darkTheme) HighImpactContainerDark else HighImpactContainerLight
    ImpactLevel.MID -> if (darkTheme) MidImpactContainerDark else MidImpactContainerLight
    ImpactLevel.LOW -> if (darkTheme) LowImpactContainerDark else LowImpactContainerLight
}

@Composable
fun liveBadgeTextColor(darkTheme: Boolean): Color =
    if (darkTheme) LiveGreen else LiveGreenTextLight

@Composable
fun marketDeltaColor(isPositive: Boolean, darkTheme: Boolean): Color =
    if (isPositive) {
        if (darkTheme) MarketUpDark else MarketUpLight
    } else {
        if (darkTheme) MarketDownDark else MarketDownLight
    }

@Composable
fun LiveImpactNewsTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = EditorialTypography
    ) {
        CompositionLocalProvider(LocalContentColor provides colorScheme.onBackground) {
            content()
        }
    }
}
