package com.tumbil.core.rules

import com.tumbil.core.Fixtures
import com.tumbil.core.model.PhotoAsset
import com.tumbil.core.model.PhotoSlot
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Five-slot photo gate. */
class PhotoQaRulesTest {

    private fun photo(slot: PhotoSlot, valid: Boolean = true, id: String = slot.label): PhotoAsset =
        PhotoAsset(
            id = id,
            jobId = "j1",
            slot = slot,
            filename = "${slot.label}.jpg",
            path = if (valid) "/photos/${slot.label}.jpg" else "",
            validated = valid,
            capturedAt = Fixtures.at,
        )

    @Test
    fun `all five valid slots pass`() {
        val result = PhotoQaRules.evaluate(PhotoSlot.entries.map { photo(it) })
        assertTrue(result.passed)
        assertEquals(emptyList<PhotoSlot>(), result.missing)
    }

    @Test
    fun `missing slot fails and is named`() {
        val result = PhotoQaRules.evaluate(listOf(photo(PhotoSlot.FRONT), photo(PhotoSlot.LABEL)))
        assertEquals(false, result.passed)
        assertEquals(listOf(PhotoSlot.INTERIOR, PhotoSlot.CONTROLS, PhotoSlot.DAMAGE), result.missing)
    }

    @Test
    fun `invalid photo does not count and is listed`() {
        val withInvalidDuplicate = PhotoSlot.entries.map { photo(it) } +
            photo(PhotoSlot.DAMAGE, valid = false, id = "bad")
        val duplicate = PhotoQaRules.evaluate(withInvalidDuplicate)
        assertEquals(true, duplicate.passed)
        assertEquals(listOf("bad"), duplicate.invalidPhotoIds)

        val replaced = PhotoSlot.entries
            .filter { it != PhotoSlot.DAMAGE }
            .map { photo(it) } + photo(PhotoSlot.DAMAGE, valid = false, id = "bad")
        val missing = PhotoQaRules.evaluate(replaced)
        assertEquals(false, missing.passed)
        assertEquals(listOf(PhotoSlot.DAMAGE), missing.missing)
    }

    @Test
    fun `requirePassed throws with the missing slots`() {
        val error = assertThrows(PhotoQaException::class.java) {
            PhotoQaRules.requirePassed(listOf(photo(PhotoSlot.FRONT)))
        }
        assertEquals(4, error.missing.size)
    }
}
