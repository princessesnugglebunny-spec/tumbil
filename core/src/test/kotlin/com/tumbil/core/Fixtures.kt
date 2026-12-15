package com.tumbil.core

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.ChecklistEntry
import com.tumbil.core.model.Deal
import com.tumbil.core.model.Job
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockItem
import com.tumbil.core.rules.ChecklistTemplates
import kotlinx.datetime.Instant

/** Shared deterministic fixtures for core tests. */
object Fixtures {

    /** A fixed instant used by every fixture. */
    val at: Instant = Instant.parse("2026-12-15T00:00:00Z")

    /** Builds a stock item with sensible resale defaults. */
    fun stock(
        id: String = "s1",
        name: String = "Westinghouse 350L fridge",
        serial: String = "SN-123",
        category: ApplianceCategory = ApplianceCategory.FRIDGE,
        purchaseCost: Money = Money.of(120),
        salePrice: Money? = Money.of(450),
        condition: String = "used",
    ): StockItem = StockItem(
        id = id,
        name = name,
        serial = serial,
        purchaseCost = purchaseCost,
        condition = condition,
        category = category,
        salePrice = salePrice,
        createdAt = at,
    )

    /** Builds a job whose checklist follows the category template. */
    fun job(
        id: String = "j1",
        stockItemId: String = "s1",
        category: ApplianceCategory = ApplianceCategory.FRIDGE,
        laborMinutes: Int = 60,
    ): Job = Job(
        id = id,
        stockItemId = stockItemId,
        checklist = ChecklistTemplates.forCategory(category).mapIndexed { index, label ->
            ChecklistEntry(id = "c$index", label = label)
        },
        laborMinutes = laborMinutes,
        createdAt = at,
        updatedAt = at,
    )

    /** Builds a buyer deal for matching tests. */
    fun deal(
        id: String = "d1",
        category: ApplianceCategory = ApplianceCategory.FRIDGE,
        model: String? = null,
        serial: String? = null,
    ): Deal = Deal(
        id = id,
        buyerName = "Sam",
        wantedCategory = category,
        wantedModel = model,
        wantedSerial = serial,
        createdAt = at,
    )
}
