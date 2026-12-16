package com.tumbil.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Brand colours derived from brand.json. */
object BrandColors {
    val Oxide = Color(0xFFC2410C)
    val Petrol = Color(0xFF0F766E)
    val Paper = Color(0xFFFAF7F2)
    val Stone = Color(0xFF1C1917)
    val Success = Color(0xFF15803D)
    val Warning = Color(0xFFB45309)
    val Danger = Color(0xFFB91C1C)
    val Card = Color(0xFFFFFFFF)
    val Muted = Color(0xFF78716C)
    val Line = Color(0xFFE7E2DA)
    val OxideSoft = Color(0xFFFBE9DF)
    val PetrolSoft = Color(0xFFDDEFEA)
    val Kraft = Color(0xFFF1E9DC)
    val Brass = Color(0xFFA16207)
    val Night = Color(0xFF141210)
    val NightCard = Color(0xFF201D1A)
    val NightLine = Color(0xFF33302B)
    val NightMuted = Color(0xFFA8A29E)
    val NightOxide = Color(0xFFFF9A6B)
    val NightPetrol = Color(0xFF5ED3C4)
}

/** Spacing scale for the Flow layout (4-based). */
object Space {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    /** Clearance above the bottom rail on scrolling lists. */
    val bottomInset = 96.dp
}

/** Corner radii. */
object Radius {
    val sm = 8.dp
    val md = 14.dp
    val lg = 20.dp
    val sheet = 28.dp
}

/** Motion durations in milliseconds. */
object Motion {
    const val FAST = 120
    const val BASE = 220
    const val HERO = 400
}
