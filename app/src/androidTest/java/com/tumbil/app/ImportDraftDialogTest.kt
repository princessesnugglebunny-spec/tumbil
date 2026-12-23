package com.tumbil.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tumbil.app.ui.components.ImportDraftDialog
import com.tumbil.app.ui.theme.TumbilTheme
import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import com.tumbil.core.rules.ImportDraft
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The import review sheet. */
@RunWith(AndroidJUnit4::class)
class ImportDraftDialogTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun editingAndSavingReturnsTheDraft() {
        var saved: ImportDraft? = null
        compose.setContent {
            TumbilTheme {
                ImportDraftDialog(
                    draft = ImportDraft(
                        title = "Fridge",
                        price = Money.of(100),
                        category = ApplianceCategory.FRIDGE,
                        location = "Traralgon, VIC",
                    ),
                    onDismiss = {},
                    onSave = { saved = it },
                )
            }
        }
        compose.onNodeWithText("Fridge").performTextReplacement("Westinghouse fridge")
        compose.onNodeWithTag("category-WASHER").performScrollTo().performClick()
        compose.onNodeWithTag("category-WASHER").assertIsSelected()
        compose.onNodeWithText("Save stock").performClick()
        assertEquals("Westinghouse fridge", saved!!.title)
        assertEquals(Money.of(100), saved!!.price)
        assertEquals(ApplianceCategory.WASHER, saved!!.category)
        assertEquals("Traralgon, VIC", saved!!.location)
    }

    @Test
    fun cancelDoesNotSave() {
        var saved: ImportDraft? = null
        compose.setContent {
            TumbilTheme {
                ImportDraftDialog(
                    draft = ImportDraft(title = "Fridge"),
                    onDismiss = {},
                    onSave = { saved = it },
                )
            }
        }
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(null, saved)
    }
}
