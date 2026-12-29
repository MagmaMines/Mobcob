package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

object Space {
    val xs = 4.dp
    val sm = 8.dp
    val item = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
}

val MobcobShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
private fun animateMobcobScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 280, easing = FastOutSlowInEasing)
    val primary by animateColorAsState(target.primary, spec, label = "theme_primary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "theme_on_primary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "theme_primary_container")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "theme_on_primary_container")
    val secondary by animateColorAsState(target.secondary, spec, label = "theme_secondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "theme_secondary_container")
    val tertiary by animateColorAsState(target.tertiary, spec, label = "theme_tertiary")
    val background by animateColorAsState(target.background, spec, label = "theme_background")
    val surface by animateColorAsState(target.surface, spec, label = "theme_surface")
    val surfaceLow by animateColorAsState(target.surfaceContainerLow, spec, label = "theme_surface_low")
    val surfaceMid by animateColorAsState(target.surfaceContainer, spec, label = "theme_surface_mid")
    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        secondaryContainer = secondaryContainer,
        tertiary = tertiary,
        background = background,
        surface = surface,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surfaceMid
    )
}

@Composable
fun MobcobBrowserTheme(
    paletteId: String = "ALPINE",
    themeMode: String = "SYSTEM",
    dynamicColor: Boolean = false,
    customAccentHex: Long = 0L,
    oledThemeBlack: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = oledThemeBlack || when (themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }

    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> colorSchemeForPalette(paletteId, darkTheme)
    }

    val oledBase = if (oledThemeBlack) {
        baseScheme.copy(
            background = OledBlack,
            surface = Color(0xFF0A0A0D),
            surfaceContainerLowest = OledBlack,
            surfaceContainerLow = Color(0xFF101015),
            surfaceContainer = Color(0xFF15151C),
            surfaceContainerHigh = Color(0xFF1D1D26),
            surfaceContainerHighest = Color(0xFF262632),
            outlineVariant = Color(0xFF23232E)
        )
    } else {
        baseScheme
    }

    // Always produce opaque blended containers so Material 3 luminance & contrast stay 100% crisp
    val accentAdjusted = if (customAccentHex != 0L) {
        val accent = Color(customAccentHex)
        val container = lerp(oledBase.surface, accent, if (darkTheme) 0.30f else 0.16f)
        oledBase.copy(
            primary = accent,
            onPrimary = contrastOn(accent),
            primaryContainer = container,
            onPrimaryContainer = contrastOn(container)
        )
    } else {
        oledBase
    }

    // Strict contrast guarantee: dark backgrounds ALWAYS get crisp white text; light backgrounds get deep slate
    val resolvedScheme = accentAdjusted.copy(
        onPrimary = contrastOn(accentAdjusted.primary),
        onSecondary = contrastOn(accentAdjusted.secondary),
        onTertiary = contrastOn(accentAdjusted.tertiary),
        onError = contrastOn(accentAdjusted.error),
        onBackground = if (darkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A),
        onSurface = if (darkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A),
        onSurfaceVariant = if (darkTheme) Color(0xFFCBD5E1) else Color(0xFF475569),
        onPrimaryContainer = contrastOn(accentAdjusted.primaryContainer),
        onSecondaryContainer = contrastOn(accentAdjusted.secondaryContainer),
        onErrorContainer = contrastOn(accentAdjusted.errorContainer)
    )

    MaterialTheme(
        colorScheme = animateMobcobScheme(resolvedScheme),
        typography = MobcobTypography,
        shapes = MobcobShapes
    ) {
        CompositionLocalProvider(
            LocalContentColor provides resolvedScheme.onSurface,
            content = content
        )
    }
}
