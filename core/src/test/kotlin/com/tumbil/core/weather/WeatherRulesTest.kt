package com.tumbil.core.weather

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** Weather code mapping and background moods. */
class WeatherRulesTest {

    private val payload = """
        {"latitude":-38.1,"current":{"time":"2026-12-17T10:00","temperature_2m":18.6,
         "weather_code":0,"is_day":1,"wind_speed_10m":12.3}}
    """.trimIndent()

    @Test
    fun `WMO codes map to conditions`() {
        assertEquals(WeatherCondition.CLEAR, WeatherRules.conditionFrom(0))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WeatherRules.conditionFrom(2))
        assertEquals(WeatherCondition.CLOUDY, WeatherRules.conditionFrom(3))
        assertEquals(WeatherCondition.FOG, WeatherRules.conditionFrom(45))
        assertEquals(WeatherCondition.DRIZZLE, WeatherRules.conditionFrom(55))
        assertEquals(WeatherCondition.RAIN, WeatherRules.conditionFrom(63))
        assertEquals(WeatherCondition.RAIN, WeatherRules.conditionFrom(80))
        assertEquals(WeatherCondition.SNOW, WeatherRules.conditionFrom(73))
        assertEquals(WeatherCondition.THUNDER, WeatherRules.conditionFrom(95))
        assertEquals(WeatherCondition.CLOUDY, WeatherRules.conditionFrom(123))
    }

    @Test
    fun `phase follows the hour and the day flag`() {
        assertEquals(DayPhase.DAWN, WeatherRules.phaseAt(6, true))
        assertEquals(DayPhase.DAY, WeatherRules.phaseAt(12, true))
        assertEquals(DayPhase.DUSK, WeatherRules.phaseAt(18, true))
        assertEquals(DayPhase.NIGHT, WeatherRules.phaseAt(23, true))
        assertEquals(DayPhase.NIGHT, WeatherRules.phaseAt(12, false))
        assertThrows(IllegalArgumentException::class.java) { WeatherRules.phaseAt(24, true) }
    }

    @Test
    fun `mood combines condition and phase`() {
        assertEquals(WeatherMood.RAIN, WeatherRules.moodFor(WeatherCondition.RAIN, DayPhase.NIGHT))
        assertEquals(WeatherMood.STORM, WeatherRules.moodFor(WeatherCondition.THUNDER, DayPhase.DAY))
        assertEquals(WeatherMood.SNOW, WeatherRules.moodFor(WeatherCondition.SNOW, DayPhase.DAY))
        assertEquals(WeatherMood.FOG, WeatherRules.moodFor(WeatherCondition.FOG, DayPhase.DAY))
        assertEquals(WeatherMood.CLEAR_DAY, WeatherRules.moodFor(WeatherCondition.CLEAR, DayPhase.DAY))
        assertEquals(WeatherMood.CLEAR_NIGHT, WeatherRules.moodFor(WeatherCondition.CLEAR, DayPhase.NIGHT))
        assertEquals(WeatherMood.CLOUDY_DAY, WeatherRules.moodFor(WeatherCondition.CLOUDY, DayPhase.DAY))
        assertEquals(WeatherMood.CLOUDY_NIGHT, WeatherRules.moodFor(WeatherCondition.PARTLY_CLOUDY, DayPhase.NIGHT))
        assertEquals(WeatherMood.DAWN, WeatherRules.moodFor(WeatherCondition.CLEAR, DayPhase.DAWN))
        assertEquals(WeatherMood.DUSK, WeatherRules.moodFor(WeatherCondition.CLEAR, DayPhase.DUSK))
    }

    @Test
    fun `a reading is parsed and summarised`() {
        val reading = WeatherRules.parseReading(payload)!!
        assertEquals(18.6, reading.temperatureC)
        assertEquals(WeatherCondition.CLEAR, reading.condition)
        assertEquals(true, reading.isDay)
        assertEquals(12.3, reading.windKph)
        assertEquals("19\u00b0 clear", reading.summary())
    }

    @Test
    fun `bad payloads are rejected`() {
        assertNull(WeatherRules.parseReading("not json"))
        assertNull(WeatherRules.parseReading("""{"current":{}}"""))
        assertNull(WeatherRules.parseReading("""{"current":{"weather_code":0}}"""))
        assertNull(WeatherRules.parseReading("""{"latitude":1}"""))
    }

    @Test
    fun `night and missing wind degrade`() {
        val reading = WeatherRules.parseReading(
            """{"current":{"temperature_2m":9,"weather_code":3,"is_day":0}}""",
        )!!
        assertEquals(false, reading.isDay)
        assertEquals(0.0, reading.windKph)
    }
}
