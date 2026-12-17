package com.tumbil.core.weather

import kotlin.math.roundToInt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/** Weather as Tumbil understands it. */
enum class WeatherCondition(val label: String) {
    CLEAR("clear"),
    PARTLY_CLOUDY("partly cloudy"),
    CLOUDY("cloudy"),
    FOG("fog"),
    DRIZZLE("drizzle"),
    RAIN("rain"),
    THUNDER("storm"),
    SNOW("snow"),
}

/** Time of day for the background. */
enum class DayPhase { DAWN, DAY, DUSK, NIGHT }

/** Overall look of the animated background. */
enum class WeatherMood {
    CLEAR_DAY,
    CLEAR_NIGHT,
    CLOUDY_DAY,
    CLOUDY_NIGHT,
    RAIN,
    STORM,
    FOG,
    SNOW,
    DAWN,
    DUSK,
}

/** A weather reading from Open-Meteo. */
data class WeatherReading(
    val temperatureC: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val windKph: Double,
) {
    /** Short line such as `19° clear`. */
    fun summary(): String = "${temperatureC.roundToInt()}\u00b0 ${condition.label}"
}

/**
 * Maps Open-Meteo weather codes and decides the background mood.
 *
 * Pure: no network, no Android, no colours.
 */
object WeatherRules {

    private val json = Json { ignoreUnknownKeys = true }

    /** WMO weather code to a condition. */
    fun conditionFrom(code: Int): WeatherCondition = when (code) {
        0 -> WeatherCondition.CLEAR
        1, 2 -> WeatherCondition.PARTLY_CLOUDY
        3 -> WeatherCondition.CLOUDY
        45, 48 -> WeatherCondition.FOG
        51, 53, 55, 56, 57 -> WeatherCondition.DRIZZLE
        61, 63, 65, 66, 67, 80, 81, 82 -> WeatherCondition.RAIN
        71, 73, 75, 77, 85, 86 -> WeatherCondition.SNOW
        95, 96, 99 -> WeatherCondition.THUNDER
        else -> WeatherCondition.CLOUDY
    }

    /** Phase of the day from the local hour and the server's day flag. */
    fun phaseAt(hour: Int, isDay: Boolean): DayPhase {
        require(hour in 0..23) { "Hour must be 0..23" }
        if (!isDay) return DayPhase.NIGHT
        return when (hour) {
            in 5..7 -> DayPhase.DAWN
            in 8..16 -> DayPhase.DAY
            in 17..19 -> DayPhase.DUSK
            else -> DayPhase.NIGHT
        }
    }

    /** Background mood for a condition and phase. */
    fun moodFor(condition: WeatherCondition, phase: DayPhase): WeatherMood = when (condition) {
        WeatherCondition.THUNDER -> WeatherMood.STORM
        WeatherCondition.RAIN, WeatherCondition.DRIZZLE -> WeatherMood.RAIN
        WeatherCondition.SNOW -> WeatherMood.SNOW
        WeatherCondition.FOG -> WeatherMood.FOG
        WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY, WeatherCondition.CLOUDY ->
            when (phase) {
                DayPhase.DAWN -> WeatherMood.DAWN
                DayPhase.DUSK -> WeatherMood.DUSK
                DayPhase.NIGHT ->
                    if (condition == WeatherCondition.CLEAR) WeatherMood.CLEAR_NIGHT else WeatherMood.CLOUDY_NIGHT
                DayPhase.DAY ->
                    if (condition == WeatherCondition.CLOUDY) WeatherMood.CLOUDY_DAY else WeatherMood.CLEAR_DAY
            }
    }

    /** Reads Open-Meteo's `current` object, or null when it is unusable. */
    fun parseReading(raw: String): WeatherReading? {
        val current = runCatching {
            json.parseToJsonElement(raw).jsonObject["current"] as? JsonObject
        }.getOrNull() ?: return null
        val temperature = current.number("temperature_2m") ?: return null
        val code = current.integer("weather_code") ?: return null
        return WeatherReading(
            temperatureC = temperature,
            condition = conditionFrom(code),
            isDay = current.integer("is_day") == 1,
            windKph = current.number("wind_speed_10m") ?: 0.0,
        )
    }

    /** Numeric field of a JSON object, or null. */
    private fun JsonObject.number(key: String): Double? =
        (this[key] as? JsonPrimitive)?.doubleOrNull

    /** Integer field of a JSON object, or null. */
    private fun JsonObject.integer(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull
}
