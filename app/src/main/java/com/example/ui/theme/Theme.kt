package com.example.ui.theme

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.InfinitySettings

data class DynamicInfinityTokens(
    val borderColor: Color = InfinityBorderSubtle,
    val borderWidth: Dp = 1.dp,
    val glassAlpha: Float = 0.94f,
    val secondaryMetal: Color = Color(0xFFC5CAD6),
    val accentColor: Color = InfinityOnlineGreen,
    val cardColor: Color = InfinitySurfaceCard,
    val textSecondaryColor: Color = InfinityTextSecondary,
    val backgroundMode: String = "Degradado Metálico",
    val appEmblemStyle: String = "Oro Imperial",
    val cornerRadiusDp: Dp = 16.dp
)

val LocalInfinityTokens = staticCompositionLocalOf { DynamicInfinityTokens() }

fun parseHexColor(hex: String, fallback: Color): Color {
    return runCatching { Color(AndroidColor.parseColor(hex.trim())) }.getOrDefault(fallback)
}

@Composable
fun InfinityTheme(
    settings: InfinitySettings = InfinitySettings(),
    content: @Composable () -> Unit
) {
    val primary = parseHexColor(settings.primaryHex, InfinityGold)
    val secondary = parseHexColor(settings.secondaryHex, InfinityGoldMuted)
    val accent = parseHexColor(settings.accentHex, InfinityOnlineGreen)
    val background = parseHexColor(settings.backgroundHex, InfinityVoidBg)
    val surface = parseHexColor(settings.surfaceHex, InfinitySurfaceDark)
    val card = parseHexColor(settings.cardHex, InfinitySurfaceCard)
    val border = parseHexColor(settings.borderHex, InfinityBorderSubtle)
    val text = parseHexColor(settings.textHex, InfinityTextPrimary)
    val textSec = parseHexColor(settings.textSecondaryHex, InfinityTextSecondary)

    val isLightBg = settings.themePreset == "BLANCO_TECNICO" || background.luminance() > 0.5f
    val onPrimaryColor = if (primary.luminance() > 0.45f) Color(0xFF141118) else Color.White
    val onSecondaryColor = if (secondary.luminance() > 0.45f) Color(0xFF141118) else Color.White

    val colorScheme = if (isLightBg) {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimaryColor,
            primaryContainer = surface,
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = onSecondaryColor,
            secondaryContainer = card,
            onSecondaryContainer = text,
            tertiary = accent,
            onTertiary = Color.White,
            background = background,
            onBackground = text,
            surface = surface,
            onSurface = text,
            surfaceVariant = card,
            onSurfaceVariant = if (settings.highContrastBoost) text else textSec,
            outline = border,
            error = InfinityErrorRed,
            onError = Color.White
        )
    } else {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimaryColor,
            primaryContainer = surface,
            onPrimaryContainer = primary,
            secondary = secondary,
            onSecondary = onSecondaryColor,
            secondaryContainer = card,
            onSecondaryContainer = text,
            tertiary = accent,
            onTertiary = InfinityOnGold,
            background = background,
            onBackground = text,
            surface = surface,
            onSurface = text,
            surfaceVariant = card,
            onSurfaceVariant = if (settings.highContrastBoost) text else textSec,
            outline = border,
            error = InfinityErrorRed,
            onError = text
        )
    }

    val scale = settings.fontScale.coerceIn(0.85f, 1.35f)
    val chosenFamily = when (settings.uiFontFamily) {
        "Mono" -> MonoFontFamily
        "Sans" -> BodyFontFamily
        else -> DisplayFontFamily
    }
    val scaledTypography = InfinityTypography.copy(
        headlineSmall = InfinityTypography.headlineSmall.copy(fontFamily = chosenFamily, fontSize = (22f * scale).sp),
        titleMedium = InfinityTypography.titleMedium.copy(fontFamily = chosenFamily, fontSize = (16f * scale).sp),
        bodyLarge = InfinityTypography.bodyLarge.copy(fontFamily = if (settings.uiFontFamily == "Mono") MonoFontFamily else BodyFontFamily, fontSize = (15f * scale).sp),
        bodyMedium = InfinityTypography.bodyMedium.copy(fontFamily = if (settings.uiFontFamily == "Mono") MonoFontFamily else BodyFontFamily, fontSize = (13.5f * scale).sp)
    )

    val r = settings.cornerRadiusDp.coerceIn(4f, 28f)
    val dynamicShapes = Shapes(
        small = RoundedCornerShape((r * 0.65f).dp),
        medium = RoundedCornerShape(r.dp),
        large = RoundedCornerShape((r * 1.4f).coerceAtMost(32f).dp),
        extraLarge = RoundedCornerShape((r * 1.6f).coerceAtMost(36f).dp)
    )

    val tokens = DynamicInfinityTokens(
        borderColor = border,
        borderWidth = settings.borderThicknessDp.coerceIn(0.5f, 3f).dp,
        glassAlpha = settings.glassAlpha.coerceIn(0.55f, 1f),
        secondaryMetal = secondary,
        accentColor = accent,
        cardColor = card,
        textSecondaryColor = textSec,
        backgroundMode = settings.backgroundMode,
        appEmblemStyle = settings.appEmblemStyle,
        cornerRadiusDp = r.dp
    )

    CompositionLocalProvider(LocalInfinityTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = scaledTypography,
            shapes = dynamicShapes,
            content = content
        )
    }
}
