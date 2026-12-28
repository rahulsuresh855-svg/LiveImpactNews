package com.liveimpact.news.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.liveimpact.news.domain.ImpactLevel

val HighImpactColor = Color(0xFFEF4444)
val HighImpactContainerDark = Color(0xFF3F1518)
val HighImpactContainerLight = Color(0xFFFEE2E2)

val MidImpactColor = Color(0xFFF59E0B)
val MidImpactContainerDark = Color(0xFF3B280C)
val MidImpactContainerLight = Color(0xFFFEF3C7)

val LowImpactColor = Color(0xFF14B8A6)
val LowImpactContainerDark = Color(0xFF0E3430)
val LowImpactContainerLight = Color(0xFFCCFBF1)

val LiveGreen = Color(0xFF22C55E)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF0B192E),
    background = Color(0xFF090D16),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF111827),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1)
)

@Composable
fun impactAccentColor(level: ImpactLevel): Color = when (level) {
    ImpactLevel.HIGH -> HighImpactColor
    ImpactLevel.MID -> MidImpactColor
    ImpactLevel.LOW -> LowImpactColor
}

@Composable
fun impactContainerColor(level: ImpactLevel, darkTheme: Boolean): Color = when (level) {
    ImpactLevel.HIGH -> if (darkTheme) HighImpactContainerDark else HighImpactContainerLight
    ImpactLevel.MID -> if (darkTheme) MidImpactContainerDark else MidImpactContainerLight
    ImpactLevel.LOW -> if (darkTheme) LowImpactContainerDark else LowImpactContainerLight
}

@Composable
fun LiveImpactNewsTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        content = content
    )
}
