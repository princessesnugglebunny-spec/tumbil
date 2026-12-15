package com.tumbil.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Device smoke tests: the app starts and the stock flow works end to end. */
@RunWith(AndroidJUnit4::class)
class AppSmokeTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun todayIsTheStartScreen() {
        compose.onNodeWithText("Today").assertIsDisplayed()
        compose.onNodeWithText("Your brief", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Market").assertIsDisplayed()
    }

    @Test
    fun addingStockOpensAJob() {
        val name = "Test fridge ${System.currentTimeMillis()}"
        compose.onNodeWithText("Jobs").performClick()
        compose.onNodeWithContentDescription("Add stock").performClick()
        compose.onNodeWithText("Name").performTextInput(name)
        compose.onNodeWithText("Add").performClick()
        compose.onNodeWithText(name).assertIsDisplayed()
    }
}
