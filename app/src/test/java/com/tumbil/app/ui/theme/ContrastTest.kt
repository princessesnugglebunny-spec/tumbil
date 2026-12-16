package com.tumbil.app.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Every semantic colour must stay readable in both themes. */
class ContrastTest {

    private fun luminance(colour: Color): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(colour.red) +
            0.7152 * channel(colour.green) +
            0.0722 * channel(colour.blue)
    }

    private fun ratio(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test
    fun `light semantics pass AA on paper and cards`() {
        val colours = with(LightSemantics) { listOf(accent, success, warning, danger, info, muted) }
        colours.forEach { colour ->
            assertTrue(ratio(colour, BrandColors.Paper) >= 4.5, "on paper: $colour")
            assertTrue(ratio(colour, BrandColors.Card) >= 4.5, "on card: $colour")
        }
    }

    @Test
    fun `dark semantics pass AA on oilcloth and cards`() {
        val colours = with(DarkSemantics) { listOf(accent, success, warning, danger, info, muted) }
        colours.forEach { colour ->
            assertTrue(ratio(colour, BrandColors.Night) >= 4.5, "on night: $colour")
            assertTrue(ratio(colour, BrandColors.NightCard) >= 4.5, "on card: $colour")
        }
    }

    @Test
    fun `ink on paper is the strong pair`() {
        assertTrue(ratio(BrandColors.Stone, BrandColors.Paper) >= 7.0)
    }
}
