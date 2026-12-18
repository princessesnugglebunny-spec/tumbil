package com.tumbil.core.weather

import kotlin.math.abs
import kotlin.math.roundToInt

/** Precipitation drawn in the sky. */
enum class Precipitation { NONE, RAIN, SNOW }

/** A fully resolved look for the animated sky. */
data class SkyScene(
    val skyTop: String,
    val skyMid: String,
    val skyHorizon: String,
    val sunColor: String,
    val sunVisible: Boolean,
    val sunBloom: Float,
    val sunHeight: Float,
    val cloudCoverage: Float,
    val cloudColor: String,
    val precipitation: Precipitation,
    val precipitationIntensity: Float,
    val lightning: Boolean,
    val stars: Float,
    val label: String,
)

/**
 * Resolves weather and time into a drawable scene.
 *
 * Time decides day or night (dawn, day, dusk, night); the weather decides
 * clouds, rain, snow, lightning and stars.
 */
object SkyRules {

    /** Day phase from the local hour. */
    fun phaseForHour(hour: Int): DayPhase = WeatherRules.phaseAt(hour, isDay = hour in 6..19)

    /** Sun (or moon) height above the horizon: 0 at 6 and 18, 1 at noon. */
    fun sunHeight(hour: Int): Float {
        require(hour in 0..23) { "Hour must be 0..23" }
        val h = hour.toFloat()
        return if (h in 6f..18f) 1f - abs(h - 12f) / 6f else 0f
    }

    /** Blends two #RRGGBB colours. */
    fun blend(from: String, to: String, amount: Float): String {
        require(amount in 0f..1f) { "Amount must be 0..1" }
        val a = rgb(from)
        val b = rgb(to)
        val channels = (0..2).map { index ->
            (a[index] + (b[index] - a[index]) * amount).roundToInt().coerceIn(0, 255)
        }
        return "#%02X%02X%02X".format(channels[0], channels[1], channels[2])
    }

    /** Relative luminance (0..1) of a #RRGGBB colour. */
    fun luminance(hex: String): Double {
        fun channel(value: Int): Double {
            val c = value / 255.0
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        val rgb = rgb(hex)
        return 0.2126 * channel(rgb[0]) + 0.7152 * channel(rgb[1]) + 0.0722 * channel(rgb[2])
    }

    /** Resolves the scene for [condition] at the local [hour]. */
    fun sceneFor(condition: WeatherCondition, hour: Int): SkyScene {
        val phase = phaseForHour(hour)
        val base = when (phase) {
            DayPhase.DAWN -> Base("#5B7FB8", "#C98FB0", "#FFC48A", "#FFD9A0", "#F3E7EE")
            DayPhase.DAY -> Base("#4A90D9", "#87C3EE", "#D8EEF9", "#FFE38A", "#FFFFFF")
            DayPhase.DUSK -> Base("#3E4C7A", "#B06A86", "#F2A25C", "#FFC46B", "#F0D9DE")
            DayPhase.NIGHT -> Base("#0B1026", "#1B2447", "#3A3F6B", "#F2EFE4", "#C9CEDC")
        }
        val night = phase == DayPhase.NIGHT
        val snow = condition == WeatherCondition.SNOW
        val severity = severity(condition)
        val coverage = coverage(condition)
        val tint = when {
            night -> "#0A0C14"
            snow -> "#DCE6EF"
            else -> "#5A6570"
        }
        val weight = if (night) severity * 0.6f else severity
        val cloudTint = when {
            night -> "#3A3F4C"
            snow -> "#E9EFF5"
            else -> "#8E98A3"
        }
        val precipitation = when (condition) {
            WeatherCondition.SNOW -> Precipitation.SNOW
            WeatherCondition.DRIZZLE, WeatherCondition.RAIN, WeatherCondition.THUNDER -> Precipitation.RAIN
            else -> Precipitation.NONE
        }
        return SkyScene(
            skyTop = blend(base.top, tint, weight),
            skyMid = blend(base.mid, tint, weight * 0.8f),
            skyHorizon = blend(base.horizon, tint, weight * 0.5f),
            sunColor = base.sun,
            sunVisible = condition != WeatherCondition.FOG && coverage < 0.9f,
            sunBloom = if (phase == DayPhase.DAWN || phase == DayPhase.DUSK) 1f else 0.6f,
            sunHeight = sunHeight(hour),
            cloudCoverage = coverage,
            cloudColor = blend(base.cloud, cloudTint, if (night) coverage * 0.7f else coverage),
            precipitation = precipitation,
            precipitationIntensity = intensity(condition),
            lightning = condition == WeatherCondition.THUNDER,
            stars = if (night) (1f - coverage).coerceIn(0f, 1f) else 0f,
            label = "${condition.label} ${
                when (phase) {
                    DayPhase.DAWN -> "dawn"
                    DayPhase.DAY -> "day"
                    DayPhase.DUSK -> "dusk"
                    DayPhase.NIGHT -> "night"
                }
            }",
        )
    }

    /** How much the weather mutes the base sky. */
    private fun severity(condition: WeatherCondition): Float = when (condition) {
        WeatherCondition.CLEAR -> 0f
        WeatherCondition.PARTLY_CLOUDY -> 0.08f
        WeatherCondition.CLOUDY -> 0.35f
        WeatherCondition.FOG -> 0.4f
        WeatherCondition.DRIZZLE -> 0.5f
        WeatherCondition.RAIN -> 0.65f
        WeatherCondition.SNOW -> 0.5f
        WeatherCondition.THUNDER -> 0.85f
    }

    /** Fraction of the sky covered by cloud. */
    private fun coverage(condition: WeatherCondition): Float = when (condition) {
        WeatherCondition.CLEAR -> 0.05f
        WeatherCondition.PARTLY_CLOUDY -> 0.4f
        WeatherCondition.CLOUDY -> 0.85f
        WeatherCondition.FOG -> 0.6f
        WeatherCondition.DRIZZLE -> 0.75f
        WeatherCondition.RAIN -> 0.9f
        WeatherCondition.SNOW -> 0.8f
        WeatherCondition.THUNDER -> 0.95f
    }

    /** Precipitation strength. */
    private fun intensity(condition: WeatherCondition): Float = when (condition) {
        WeatherCondition.DRIZZLE -> 0.45f
        WeatherCondition.RAIN -> 0.7f
        WeatherCondition.THUNDER -> 1f
        WeatherCondition.SNOW -> 0.6f
        else -> 0f
    }

    /** Parses #RRGGBB into three channels. */
    private fun rgb(hex: String): List<Int> {
        val clean = hex.removePrefix("#")
        require(clean.length == 6) { "Colour must be #RRGGBB: $hex" }
        return listOf(
            clean.substring(0, 2).toInt(16),
            clean.substring(2, 4).toInt(16),
            clean.substring(4, 6).toInt(16),
        )
    }

    /** Base colours for a phase. */
    private data class Base(
        val top: String,
        val mid: String,
        val horizon: String,
        val sun: String,
        val cloud: String,
    )
}
