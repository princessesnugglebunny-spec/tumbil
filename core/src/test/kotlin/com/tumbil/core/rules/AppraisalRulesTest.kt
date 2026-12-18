package com.tumbil.core.rules

import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The buy box: profit, margin, max offer and verdict. */
class AppraisalRulesTest {

    @Test
    fun `a clean flip meets the target`() {
        val appraisal = AppraisalRules.appraise(
            askingPrice = Money.of(100),
            expectedResale = Money.of(400),
            partsCost = Money.of(50),
            labourCost = Money.of(25),
            deliveryCost = Money.of(25),
        )
        assertEquals(Money.of(200), appraisal.totalCost)
        assertEquals(Money.of(200), appraisal.expectedProfit)
        assertEquals(50, appraisal.marginPercent)
        // 400 - 100 (parts/labour/delivery) - 120 (30% target) = 180
        assertEquals(Money.of(180), appraisal.maxOffer)
        assertEquals(Money.of(80), appraisal.headroom)
        assertEquals(AppraisalVerdict.BUY, appraisal.verdict)
        assertTrue(appraisal.reason.contains("headroom"))
    }

    @Test
    fun `a loss is a pass`() {
        val appraisal = AppraisalRules.appraise(
            askingPrice = Money.of(300),
            expectedResale = Money.of(250),
        )
        assertEquals(Money.of(-50), appraisal.expectedProfit)
        assertEquals(AppraisalVerdict.PASS, appraisal.verdict)
        assertTrue(appraisal.reason.contains("lose"))
    }

    @Test
    fun `a thin margin is flagged`() {
        val appraisal = AppraisalRules.appraise(
            askingPrice = Money.of(100),
            expectedResale = Money.of(110),
        )
        assertEquals(9, appraisal.marginPercent)
        assertEquals(AppraisalVerdict.THIN, appraisal.verdict)
    }

    @Test
    fun `demand lifts the score and the verdict`() {
        val cold = AppraisalRules.appraise(Money.of(100), Money.of(400), demandScore = 0)
        val hot = AppraisalRules.appraise(Money.of(100), Money.of(400), demandScore = 20)
        assertTrue(hot.flipScore > cold.flipScore)
        assertEquals(AppraisalVerdict.STRONG, hot.verdict)
    }

    @Test
    fun `the max offer never goes negative`() {
        val appraisal = AppraisalRules.appraise(
            askingPrice = Money.of(10),
            expectedResale = Money.of(100),
            partsCost = Money.of(200),
        )
        assertEquals(Money.ZERO, appraisal.maxOffer)
        assertEquals(AppraisalVerdict.PASS, appraisal.verdict)
    }

    @Test
    fun `the score is bounded`() {
        val appraisal = AppraisalRules.appraise(Money.ZERO, Money.of(1000), demandScore = 999)
        assertTrue(appraisal.flipScore in 0..100)
    }

    @Test
    fun `the numbers hold for arbitrary costs`() {
        val random = kotlin.random.Random(11)
        repeat(500) {
            val asking = Money(random.nextLong(0, 500_000))
            val resale = Money(random.nextLong(0, 1_000_000))
            val parts = Money(random.nextLong(0, 100_000))
            val labour = Money(random.nextLong(0, 100_000))
            val delivery = Money(random.nextLong(0, 50_000))
            val appraisal = AppraisalRules.appraise(asking, resale, parts, labour, delivery)
            assertEquals(asking + parts + labour + delivery, appraisal.totalCost)
            assertEquals(resale - appraisal.totalCost, appraisal.expectedProfit)
            assertTrue(appraisal.maxOffer.cents >= 0)
            assertTrue(appraisal.flipScore in 0..100)
        }
    }

    @Test
    fun `bad inputs are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            AppraisalRules.appraise(Money.of(-1), Money.of(100))
        }
        assertThrows(IllegalArgumentException::class.java) {
            AppraisalRules.appraise(Money.of(10), Money.of(100), targetMarginPercent = 95)
        }
    }
}
