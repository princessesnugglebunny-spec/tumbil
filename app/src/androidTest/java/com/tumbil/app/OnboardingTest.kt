package com.tumbil.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith

/** The first-run guided tour. */
@RunWith(AndroidJUnit4::class)
class OnboardingTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: TestRule = RuleChain.outerRule(OnboardingSeenRule(seen = false)).around(compose)

    @Test
    fun tourCompletesIntoTheApp() {
        compose.onNodeWithText("Marketplace in.", substring = true).assertIsDisplayed()
        repeat(5) { compose.onNodeWithText("Next").performClick() }
        compose.onNodeWithText("Start on the bench").performClick()
        repeat(4) { compose.onNodeWithText("Skip this step").performClick() }
        compose.onNodeWithText("MARKET").assertIsDisplayed()
    }
}
