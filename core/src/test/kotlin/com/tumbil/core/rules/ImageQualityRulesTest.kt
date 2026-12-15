package com.tumbil.core.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Pixel-based photo quality. */
class ImageQualityRulesTest {

    private fun solid(width: Int, height: Int, argb: Int): IntArray = IntArray(width * height) { argb }

    private fun checker(width: Int, height: Int): IntArray = IntArray(width * height) { index ->
        val x = index % width
        val y = index / width
        if ((x + y) % 2 == 0) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    }

    @Test
    fun `flat bright image is blurry`() {
        val quality = ImageQualityRules.analyse(solid(32, 32, 0xFF808080.toInt()), 32, 32)
        assertEquals(QualityVerdict.BLURRY, quality.verdict)
        assertEquals(128, quality.brightness)
    }

    @Test
    fun `checkerboard is sharp`() {
        val quality = ImageQualityRules.analyse(checker(32, 32), 32, 32)
        assertTrue(quality.blurScore > ImageQualityRules.BLUR_THRESHOLD)
        assertEquals(QualityVerdict.GOOD, quality.verdict)
    }

    @Test
    fun `dark image is reported dark`() {
        val quality = ImageQualityRules.analyse(solid(8, 8, 0xFF050505.toInt()), 8, 8)
        assertEquals(QualityVerdict.DARK, quality.verdict)
    }

    @Test
    fun `too small an image is rejected`() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException::class.java) {
            ImageQualityRules.analyse(IntArray(4), 2, 2)
        }
    }

    @Test
    fun `luminance and contrast follow perceived brightness`() {
        assertEquals(255, ImageQualityRules.luminance(0xFFFFFFFF.toInt()))
        assertEquals(0, ImageQualityRules.luminance(0xFF000000.toInt()))
        assertTrue(ImageQualityRules.contrast(0xFFFFFFFF.toInt(), 0xFF000000.toInt()) > 200)
    }
}
