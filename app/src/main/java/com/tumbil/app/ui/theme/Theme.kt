package com.tumbil.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightScheme = lightColorScheme(
    primary = BrandColors.Oxide,
    onPrimary = Color.White,
    primaryContainer = BrandColors.OxideSoft,
    onPrimaryContainer = Color(0xFF3A1205),
    secondary = BrandColors.Petrol,
    onSecondary = Color.White,
    secondaryContainer = BrandColors.PetrolSoft,
    onSecondaryContainer = Color(0xFF062E29),
    background = BrandColors.Paper,
    onBackground = BrandColors.Stone,
    surface = BrandColors.Paper,
    onSurface = BrandColors.Stone,
    surfaceVariant = BrandColors.Card,
    onSurfaceVariant = BrandColors.Muted,
    outline = BrandColors.Line,
    error = BrandColors.Danger,
    tertiary = BrandColors.Warning,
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
    background = BrandColors.Night,
    onBackground = Color(0xFFF5F0EA),
    surface = BrandColors.Night,
    onSurface = Color(0xFFF5F0EA),
    surfaceVariant = BrandColors.NightCard,
    onSurfaceVariant = BrandColors.NightMuted,
    outline = BrandColors.NightLine,
    error = Color(0xFFFFB4AB),
    tertiary = Color(0xFFFFC46B),
)

/** Typography tuned for compact, one-thumb screens. */
val TumbilTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.5.sp),
)

/** Rounded but not bubbly shapes. */
val TumbilShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Applies the Tumbil design system. */
@Composable
fun TumbilTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = TumbilTypography,
        shapes = TumbilShapes,
        content = content,
    )
}
