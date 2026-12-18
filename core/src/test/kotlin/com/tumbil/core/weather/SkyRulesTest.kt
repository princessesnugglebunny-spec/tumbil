package com.tumbil.core.weather

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The resolved sky scenes. */
class SkyRulesTest {

    private fun channels(hex: String): List<Int> {
        val clean = hex.removePrefix("#")
        return listOf(
            clean.substring(0, 2).toInt(16),
            clean.substring(2, 4).toInt(16),
            clean.substring(4, 6).toInt(16),
        )
    }

    @Test
    fun `clear day is blue with a sun and no stars`() {
        val scene = SkyRules.sceneFor(WeatherCondition.CLEAR, 12)
        val top = channels(scene.skyTop)
        assertTrue(top[2] > top[0], scene.skyTop)
        assertTrue(scene.sunVisible)
        assertEquals(0f, scene.stars)
        assertTrue(scene.cloudCoverage < 0.1f)
        assertEquals(Precipitation.NONE, scene.precipitation)
        assertEquals("clear day", scene.label)
    }

    @Test
    fun `clear night is darker than dusk and full of stars`() {
        val night = SkyRules.sceneFor(WeatherCondition.CLEAR, 23)
        val dusk = SkyRules.sceneFor(WeatherCondition.CLEAR, 18)
        assertTrue(SkyRules.luminance(night.skyTop) < SkyRules.luminance(dusk.skyTop))
        assertTrue(night.stars > 0.8f)
        assertEquals(0f, SkyRules.sceneFor(WeatherCondition.CLEAR, 12).stars)
    }

    @Test
    fun `rain is darker than clear and storm darker than rain`() {
        val clear = SkyRules.sceneFor(WeatherCondition.CLEAR, 12)
        val rain = SkyRules.sceneFor(WeatherCondition.RAIN, 12)
        val storm = SkyRules.sceneFor(WeatherCondition.THUNDER, 12)
        assertTrue(SkyRules.luminance(rain.skyTop) < SkyRules.luminance(clear.skyTop))
        assertTrue(SkyRules.luminance(storm.skyTop) < SkyRules.luminance(rain.skyTop))
        assertEquals(Precipitation.RAIN, rain.precipitation)
        assertTrue(storm.lightning)
        assertTrue(storm.precipitationIntensity > rain.precipitationIntensity)
    }

    @Test
    fun `snow is a lighter version of rain`() {
        val rain = SkyRules.sceneFor(WeatherCondition.RAIN, 12)
        val snow = SkyRules.sceneFor(WeatherCondition.SNOW, 12)
        assertTrue(SkyRules.luminance(snow.skyTop) > SkyRules.luminance(rain.skyTop))
        assertEquals(Precipitation.SNOW, snow.precipitation)
    }

    @Test
    fun `overcast has more cloud than partly cloudy`() {
        assertTrue(
            SkyRules.sceneFor(WeatherCondition.CLOUDY, 12).cloudCoverage >
                SkyRules.sceneFor(WeatherCondition.PARTLY_CLOUDY, 12).cloudCoverage,
        )
    }

    @Test
    fun `dawn and dusk are warm at the horizon`() {
        listOf(6, 18).forEach { hour ->
            val horizon = channels(SkyRules.sceneFor(WeatherCondition.CLEAR, hour).skyHorizon)
            assertTrue(horizon[0] > horizon[2], "hour $hour: $horizon")
        }
    }

    @Test
    fun `the sun peaks at noon and is down at six and eighteen`() {
        assertEquals(1f, SkyRules.sunHeight(12), 0.001f)
        assertEquals(0f, SkyRules.sunHeight(6), 0.001f)
        assertEquals(0f, SkyRules.sunHeight(18), 0.001f)
        assertEquals(0f, SkyRules.sunHeight(2), 0.001f)
        assertThrows(IllegalArgumentException::class.java) { SkyRules.sunHeight(24) }
    }

    @Test
    fun `phases come from the hour`() {
        assertEquals(DayPhase.DAWN, SkyRules.phaseForHour(6))
        assertEquals(DayPhase.DAY, SkyRules.phaseForHour(12))
        assertEquals(DayPhase.DUSK, SkyRules.phaseForHour(18))
        assertEquals(DayPhase.NIGHT, SkyRules.phaseForHour(23))
        assertEquals(DayPhase.NIGHT, SkyRules.phaseForHour(2))
    }

    @Test
    fun `blend and luminance are sane`() {
        assertEquals("#000000", SkyRules.blend("#000000", "#FFFFFF", 0f))
        assertEquals("#FFFFFF", SkyRules.blend("#000000", "#FFFFFF", 1f))
        assertEquals("#808080", SkyRules.blend("#000000", "#FFFFFF", 0.5f))
        assertTrue(SkyRules.luminance("#FFFFFF") > SkyRules.luminance("#000000"))
        assertThrows(IllegalArgumentException::class.java) { SkyRules.blend("#000", "#FFFFFF", 0.5f) }
        assertThrows(IllegalArgumentException::class.java) { SkyRules.blend("#000000", "#FFFFFF", 1.5f) }
    }
}
