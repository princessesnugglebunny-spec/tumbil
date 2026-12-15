package com.tumbil.core.service

import com.tumbil.core.TestWorld
import com.tumbil.core.model.Money
import com.tumbil.core.model.PhotoSlot
import com.tumbil.core.rules.ImageQuality
import com.tumbil.core.rules.PhotoQaException
import com.tumbil.core.rules.QualityVerdict
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Photo QA gate and listing draft generation. */
class PhotoListingTest {

    private val world = TestWorld()

    private val good = ImageQuality(brightness = 128, blurScore = 500.0, verdict = QualityVerdict.GOOD, advice = "")
    private val blurry = ImageQuality(brightness = 128, blurScore = 10.0, verdict = QualityVerdict.BLURRY, advice = "")

    @Test
    fun `blurry photos are stored but not validated`() {
        val item = world.stock.add("Fridge", Money.of(120))
        val job = world.jobRepo.findByStock(item.id)!!
        val photo = world.photos.attach(job.id, PhotoSlot.FRONT, "front.jpg", "/photos/front.jpg", blurry)
        assertFalse(photo.validated)
        assertFalse(world.photos.qa(job.id).passed)
    }

    @Test
    fun `attaching to a slot replaces the previous photo`() {
        val item = world.stock.add("Fridge", Money.of(120))
        val job = world.jobRepo.findByStock(item.id)!!
        world.photos.attach(job.id, PhotoSlot.FRONT, "a.jpg", "/photos/a.jpg", good)
        world.photos.attach(job.id, PhotoSlot.FRONT, "b.jpg", "/photos/b.jpg", good)
        assertEquals(1, world.photos.forJob(job.id).size)
        assertEquals("b.jpg", world.photos.forJob(job.id).first().filename)
    }

    @Test
    fun `listing generation is blocked until the gate passes`() {
        val item = world.stock.add("Fridge", Money.of(120), salePrice = Money.of(450))
        val job = world.jobRepo.findByStock(item.id)!!
        assertThrows(PhotoQaException::class.java) { world.listings.generate(job.id) }
        PhotoSlot.entries.forEach { slot ->
            world.photos.attach(job.id, slot, "${slot.label}.jpg", "/photos/${slot.label}.jpg", good)
        }
        val draft = world.listings.generate(job.id)
        assertTrue(draft.title.contains("Untested"))
        assertEquals(5, draft.photoIds.size)
        val exported = world.listings.markExported(draft.id)
        assertTrue(exported.exported)
    }
}
