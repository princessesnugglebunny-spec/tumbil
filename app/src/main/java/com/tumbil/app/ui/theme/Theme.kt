package com.tumbil.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightScheme = lightColorScheme(
    primary = BrandColors.Oxide,
    onPrimary = Color.White,
    primaryContainer = BrandColors.OxideSoft,
    onPrimaryContainer = Color(0xFF3A1205),
    secondary = BrandColors.Petrol,
    onSecondary = Color.White,
    secondaryContainer = BrandColors.PetrolSoft,
    onSecondaryContainer = Color(0xFF062E29),
    tertiary = BrandColors.Brass,
    onTertiary = Color.White,
    background = BrandColors.Paper,
    onBackground = BrandColors.Stone,
    surface = BrandColors.Paper,
    onSurface = BrandColors.Stone,
    surfaceVariant = BrandColors.Card,
    onSurfaceVariant = BrandColors.Muted,
    surfaceContainer = BrandColors.Kraft,
    outline = BrandColors.Line,
    error = BrandColors.Danger,
)

private val DarkScheme = darkColorScheme(
    primary = BrandColors.NightOxide,
    onPrimary = Color(0xFF3A1205),
    primaryContainer = Color(0xFF55210D),
    onPrimaryContainer = Color(0xFFFFDBCC),
    secondary = BrandColors.NightPetrol,
    onSecondary = Color(0xFF062E29),
    secondaryContainer = Color(0xFF0B4038),
    onSecondaryContainer = Color(0xFFD3F4EE),
    tertiary = Color(0xFFFFC46B),
    onTertiary = Color(0xFF3A2A00),
    background = BrandColors.Night,
    onBackground = Color(0xFFF5F0EA),
    surface = BrandColors.Night,
    onSurface = Color(0xFFF5F0EA),
    surfaceVariant = BrandColors.NightCard,
    onSurfaceVariant = BrandColors.NightMuted,
    surfaceContainer = Color(0xFF191614),
    outline = BrandColors.NightLine,
    error = Color(0xFFFFB4AB),
)

/** Rounded but not bubbly shapes. */
val TumbilShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.sm),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(Radius.md),
    large = RoundedCornerShape(Radius.lg),
    extraLarge = RoundedCornerShape(Radius.sheet),
)

/** Applies the Tumbil design system. */
@Composable
fun TumbilTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalTumbilSemantics provides if (darkTheme) DarkSemantics else LightSemantics,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = TumbilTypography,
            shapes = TumbilShapes,
            content = content,
        )
    }
}
