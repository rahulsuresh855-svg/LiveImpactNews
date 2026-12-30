package com.liveimpact.news.ui

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

object LiquidGlassTokens {
    val CornerPill = 24.dp
    val CornerCapsule = 32.dp
    val CornerControl = 12.dp
    val CornerCard = 16.dp
    val CornerChrome = 24.dp
    val CornerSheet = 28.dp

    val SpacingXs = 6.dp
    val SpacingSm = 10.dp
    val SpacingMd = 16.dp
    val SpacingLg = 24.dp

    val TouchTargetMin = 48.dp
    const val TabularNumerals = "tnum"
}

enum class LiquidGlassTier {
    /** Floating navigation bar, reader toolbar, floating briefing bar. */
    CHROME,
    /** Modal bottom sheets, dialogs, floating banners. */
    ELEVATED,
    /** Charcoal editorial news cards (no blur). */
    CARD,
    /** Minimal rounded category pills and market capsules. */
    PILL
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

object GlassMotion {
    fun <T> snappy(reducedMotion: Boolean) =
        if (reducedMotion) snap<T>()
        else spring<T>(dampingRatio = 0.80f, stiffness = 480f)

    fun <T> gentle(reducedMotion: Boolean) =
        if (reducedMotion) snap<T>()
        else spring<T>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
}

/**
 * Applies Android 12+ (API 31+) RenderEffect blur to the underlying screen container
 * when a modal sheet, dialog, or reader overlay is active.
 */
fun Modifier.liquidGlassBackdropBlur(
    active: Boolean,
    reducedMotion: Boolean = false
): Modifier = composed {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return@composed this
    }
    val blurRadius by animateFloatAsState(
        targetValue = if (active) 20f else 0f,
        animationSpec = GlassMotion.gentle(reducedMotion),
        label = "backdrop_blur_radius"
    )
    if (blurRadius <= 0.5f) {
        this
    } else {
        this.graphicsLayer {
            renderEffect = AndroidRenderEffect
                .createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP)
                .asComposeRenderEffect()
        }
    }
}

/**
 * Pure AMOLED black (#000000) dark canvas and clean alabaster (#FAFAFA) light canvas
 * with ultra-restrained top ambient depth—no navy blue.
 */
@Composable
fun LiquidGlassBackdrop(
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val backdropBrush = remember(darkTheme) {
        if (darkTheme) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0A0A0A),
                    Color(0xFF000000),
                    Color(0xFF000000)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFF5F5F7),
                    Color(0xFFFAFAFA),
                    Color(0xFFFAFAFA)
                )
            )
        }
    }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(backdropBrush),
            content = content
        )
    }
}

@Composable
fun glassFillColor(
    tier: LiquidGlassTier,
    darkTheme: Boolean,
    accentTint: Color? = null,
    forBackdropBlur: Boolean = false
): Color {
    val base = when (tier) {
        LiquidGlassTier.CHROME -> if (darkTheme) {
            Color(0xFF171717).copy(alpha = if (forBackdropBlur) 0.68f else 0.90f)
        } else {
            Color.White.copy(alpha = if (forBackdropBlur) 0.72f else 0.90f)
        }
        LiquidGlassTier.ELEVATED -> if (darkTheme) {
            Color(0xFF161616).copy(alpha = if (forBackdropBlur) 0.80f else 0.94f)
        } else {
            Color.White.copy(alpha = if (forBackdropBlur) 0.84f else 0.96f)
        }
        LiquidGlassTier.CARD -> if (darkTheme) {
            Color(0xFF171717)
        } else {
            Color(0xFFFFFFFF)
        }
        LiquidGlassTier.PILL -> if (darkTheme) {
            Color(0xFF171717)
        } else {
            Color(0xFFF0F0F2)
        }
    }
    if (accentTint == null) return base
    return Color(
        red = base.red * 0.88f + accentTint.red * 0.12f,
        green = base.green * 0.88f + accentTint.green * 0.12f,
        blue = base.blue * 0.88f + accentTint.blue * 0.12f,
        alpha = base.alpha
    )
}

@Composable
fun glassLuminousBorder(
    darkTheme: Boolean,
    accentColor: Color? = null,
    subtle: Boolean = false,
    width: Dp = 1.dp
): BorderStroke {
    if (subtle) {
        val subtleColor = if (darkTheme) {
            accentColor?.copy(alpha = 0.35f) ?: Color.White.copy(alpha = 0.08f)
        } else {
            accentColor?.copy(alpha = 0.30f) ?: Color.Black.copy(alpha = 0.07f)
        }
        return BorderStroke(width = width, color = subtleColor)
    }
    val topLeft = when {
        accentColor != null -> accentColor.copy(alpha = if (darkTheme) 0.55f else 0.45f)
        darkTheme -> Color.White.copy(alpha = 0.22f)
        else -> Color.White.copy(alpha = 0.95f)
    }
    val bottomRight = when {
        accentColor != null -> accentColor.copy(alpha = if (darkTheme) 0.14f else 0.16f)
        darkTheme -> Color.White.copy(alpha = 0.06f)
        else -> Color.Black.copy(alpha = 0.10f)
    }
    return BorderStroke(
        width = width,
        brush = Brush.linearGradient(colors = listOf(topLeft, bottomRight))
    )
}

@Composable
fun LiquidGlassSurface(
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    tier: LiquidGlassTier = LiquidGlassTier.CARD,
    shape: Shape = RoundedCornerShape(LiquidGlassTokens.CornerCard),
    accentTint: Color? = null,
    borderColor: Color? = null,
    shadowElevation: Dp = 0.dp,
    hazeState: HazeState? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val useHaze = hazeState != null
    val isGlassChrome = tier == LiquidGlassTier.CHROME || tier == LiquidGlassTier.ELEVATED
    val fillColor = glassFillColor(
        tier = tier,
        darkTheme = darkTheme,
        accentTint = accentTint,
        forBackdropBlur = useHaze
    )
    val fallbackFill = glassFillColor(
        tier = tier,
        darkTheme = darkTheme,
        accentTint = accentTint,
        forBackdropBlur = false
    )
    val border = glassLuminousBorder(
        darkTheme = darkTheme,
        accentColor = borderColor,
        subtle = !isGlassChrome
    )
    val topReflectionColor = if (isGlassChrome) {
        if (darkTheme) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.85f)
    } else {
        Color.Transparent
    }

    val hazeModifier = if (hazeState != null) {
        Modifier
            .clip(shape)
            .hazeChild(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = if (darkTheme) Color(0xFF0A0A0A) else Color(0xFFFAFAFA),
                    tint = HazeTint(fillColor),
                    blurRadius = 22.dp,
                    noiseFactor = 0.02f,
                    fallbackTint = HazeTint(fallbackFill)
                )
            )
    } else {
        Modifier
    }

    Surface(
        modifier = modifier.then(hazeModifier),
        shape = shape,
        color = if (useHaze) Color.Transparent else fillColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = border,
        shadowElevation = shadowElevation
    ) {
        if (isGlassChrome) {
            Box(
                modifier = Modifier.drawBehind {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, topReflectionColor, Color.Transparent)
                        ),
                        topLeft = Offset.Zero,
                        size = Size(size.width, 1.dp.toPx())
                    )
                },
                content = content
            )
        } else {
            Box(content = content)
        }
    }
}

@Composable
fun LiquidGlassPill(
    selected: Boolean,
    onClick: () -> Unit,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    contentDescriptionText: String? = null,
    paddingValues: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.96f else 1f,
        animationSpec = GlassMotion.snappy(reducedMotion),
        label = "pill_press_scale"
    )

    val targetFill = when {
        selected && accentColor != null -> accentColor.copy(alpha = if (darkTheme) 0.20f else 0.14f)
        selected -> if (darkTheme) Color.White else Color(0xFF111111)
        else -> glassFillColor(LiquidGlassTier.PILL, darkTheme)
    }
    val fill by animateColorAsState(
        targetValue = targetFill,
        animationSpec = GlassMotion.snappy(reducedMotion),
        label = "pill_fill"
    )
    val targetContentColor = when {
        selected && accentColor != null -> if (darkTheme) Color.White else accentColor
        selected -> if (darkTheme) Color.Black else Color.White
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = GlassMotion.snappy(reducedMotion),
        label = "pill_content"
    )
    val border = glassLuminousBorder(
        darkTheme = darkTheme,
        accentColor = if (selected) accentColor else null,
        subtle = true
    )

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .then(
                if (scale != 1f) {
                    Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(LiquidGlassTokens.CornerPill))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics {
                this.selected = selected
                if (contentDescriptionText != null) {
                    contentDescription = contentDescriptionText
                }
            },
        shape = RoundedCornerShape(LiquidGlassTokens.CornerPill),
        color = fill,
        contentColor = contentColor,
        border = border
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .padding(paddingValues),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

data class FloatingNavItem(
    val id: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun FloatingGlassNavBar(
    items: List<FloatingNavItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    darkTheme: Boolean,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            darkTheme = darkTheme,
            tier = LiquidGlassTier.CHROME,
            shape = RoundedCornerShape(LiquidGlassTokens.CornerCapsule),
            shadowElevation = 10.dp,
            hazeState = hazeState,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val isSelected = item.id == selectedId
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            if (darkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = GlassMotion.snappy(reducedMotion),
                        label = "nav_pill_bg"
                    )
                    val tintColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = GlassMotion.snappy(reducedMotion),
                        label = "nav_item_tint"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(LiquidGlassTokens.CornerPill))
                            .background(pillColor)
                            .clickable(role = Role.Tab) { onSelect(item.id) }
                            .semantics {
                                selected = isSelected
                                contentDescription = item.label
                            }
                            .padding(vertical = 7.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = tintColor,
                                modifier = Modifier.size(21.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = tintColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
