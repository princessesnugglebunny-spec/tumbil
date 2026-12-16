package com.tumbil.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic colours that adapt to the theme.
 *
 * Screens use these for meaning (success, warning, danger, info, muted) instead
 * of the raw brand palette, so dark mode keeps its contrast.
 */
data class TumbilSemanticColors(
    val accent: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val info: Color,
    val muted: Color,
)

/** Light values, all measured at or above 4.5:1 on paper. */
val LightSemantics = TumbilSemanticColors(
    accent = BrandColors.Oxide,
    success = BrandColors.Success,
    warning = BrandColors.Warning,
    danger = BrandColors.Danger,
    info = BrandColors.Petrol,
    muted = Color(0xFF6B6560),
)

/** Dark values, all measured at or above 4.5:1 on oilcloth. */
val DarkSemantics = TumbilSemanticColors(
    accent = BrandColors.NightOxide,
    success = Color(0xFF4ADE80),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFFCA5A5),
    info = BrandColors.NightPetrol,
    muted = BrandColors.NightMuted,
)

/** Provides the semantics of the active theme. */
val LocalTumbilSemantics = staticCompositionLocalOf { LightSemantics }

/** Returns the semantic colours of the current theme. */
@Composable
fun MaterialTheme.tumbilColors(): TumbilSemanticColors = LocalTumbilSemantics.current
