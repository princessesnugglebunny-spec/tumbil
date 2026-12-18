package com.tumbil.app

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith

/**
 * Renders the Dashboard and saves a PNG the CI run publishes for review.
 *
 * The assertion is deliberately simple - a blank or single-colour screen fails -
 * because pixel-perfect reference images would be brittle across emulators.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: TestRule = RuleChain.outerRule(OnboardingSeenRule()).around(compose)

    @Test
    fun dashboardRendersToAnImage() {
        compose.onNodeWithText("Dashboard").assertIsDisplayed()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val colours = mutableSetOf<Int>()
        for (x in 0 until bitmap.width step 16) {
            for (y in 0 until bitmap.height step 16) {
                colours += bitmap.getPixel(x, y)
            }
        }
        assertTrue("screen looks blank: ${colours.size} distinct colours", colours.size > 20)
        val out = File(compose.activity.getExternalFilesDir(null), "dashboard.png")
        FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
