package com.tumbil.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

/** Device smoke tests: the app starts and the stock flow works end to end. */
@RunWith(AndroidJUnit4::class)
class AppSmokeTest {

    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val chain: TestRule = RuleChain.outerRule(OnboardingSeenRule()).around(compose)

    @Test
    fun marketplaceShowsTheHarnessRail() {
        compose.onNodeWithText("MARKET").performClick()
        compose.onNodeWithText("Home").assertIsDisplayed()
        compose.onNodeWithText("Tools").assertIsDisplayed()
        compose.onNodeWithText("Chats").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun marketplaceToolsShowTheSiteToggleAndLog() {
        compose.onNodeWithText("MARKET").performClick()
        compose.onNodeWithText("Tools").performClick()
        compose.onNodeWithText("Switch to desktop site").assertIsDisplayed()
        compose.onNodeWithText("Page log").performClick()
        compose.onNodeWithText("Copy").assertIsDisplayed()
    }

    @Test
    fun commandPaletteOpens() {
        compose.onNodeWithText("Search or command").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("copilot")
        compose.onNodeWithText("Ask Copilot").assertIsDisplayed()
    }

    @Test
    fun sniperSearchCanBeSaved() {
        compose.onNodeWithText("Sniper").performScrollTo().performClick()
        compose.onNodeWithText("New search").performClick()
        compose.onNodeWithText("Name").performTextInput("Fridges")
        compose.onNodeWithText("Query").performTextInput("fridge")
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("Fridges").assertIsDisplayed()
    }

    @Test
    fun chatsOpensTheMarketplaceInbox() {
        compose.onNodeWithText("MARKET").performClick()
        compose.onNodeWithText("Home").assertIsDisplayed()
        compose.onNodeWithText("Chats").performScrollTo().performClick()
        val deadline = System.currentTimeMillis() + 15_000
        var opened = false
        while (System.currentTimeMillis() < deadline && !opened) {
            opened = com.tumbil.app.marketplace.PageLog.lines()
                .any { it.contains("/marketplace/you/inbox") }
            if (!opened) Thread.sleep(250)
        }
        assertTrue("the inbox URL was not opened", opened)
    }

    @Test
    fun canReturnToDashboardFromMarketplace() {
        compose.onNodeWithText("MARKET").performClick()
        compose.onNodeWithText("Marketplace").assertIsDisplayed()
        compose.onNodeWithText("DASHBOARD").performClick()
        compose.onNodeWithText("Dashboard").assertIsDisplayed()
    }

    @Test
    fun dashboardIsTheStartScreen() {
        compose.onNodeWithText("Dashboard").assertIsDisplayed()
        compose.onNodeWithText("MARKET").assertIsDisplayed()
    }

    @Test
    fun jobDetailOpensWithTabs() {
        val name = "Tab fridge ${System.currentTimeMillis()}"
        compose.onNodeWithText("Jobs").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Add stock").performClick()
        compose.onNodeWithText("Name").performTextInput(name)
        compose.onNodeWithText("Add").performClick()
        compose.onNodeWithText(name).performClick()
        compose.onNodeWithText("OVERVIEW").assertIsDisplayed()
        compose.onNodeWithText("CHECKLIST").assertIsDisplayed()
    }

    @Test
    fun copilotAnswersInRuleMode() {
        compose.onNodeWithContentDescription("Copilot").performClick()
        compose.onNodeWithTag("copilot-input").performTextInput("hello")
        compose.onNodeWithContentDescription("Send").performClick()
        compose.onNodeWithText("I can help with", substring = true).assertIsDisplayed()
    }

    @Test
    fun addingStockOpensAJob() {
        val name = "Test fridge ${System.currentTimeMillis()}"
        compose.onNodeWithText("Jobs").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Add stock").performClick()
        compose.onNodeWithText("Name").performTextInput(name)
        compose.onNodeWithText("Add").performClick()
        compose.onNodeWithText(name).assertIsDisplayed()
    }
}

/** Marks the first-run tour as seen before the activity launches. */
class OnboardingSeenRule(private val seen: Boolean = true) : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            InstrumentationRegistry.getInstrumentation().targetContext
                .getSharedPreferences("tumbil_device", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("onboarding_seen", seen)
                .commit()
            base.evaluate()
        }
    }
}
