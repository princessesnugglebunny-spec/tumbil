package com.tumbil.core.rules

import com.tumbil.core.model.Deal
import com.tumbil.core.model.Job
import com.tumbil.core.model.StockItem
import com.tumbil.core.model.Warranty

/** The contents of a handover / warranty card. */
data class WarrantyCard(
    val title: String,
    val itemName: String,
    val serial: String,
    val buyerName: String,
    val soldOn: String,
    val expiresOn: String,
    val days: Int,
    val terms: String,
    val partsFitted: List<String>,
    val laborMinutes: Int,
    val checksPassed: Int,
    val checksTotal: Int,
) {
    /** Lines a renderer prints, in order. */
    fun lines(): List<String> = buildList {
        add("Model: $itemName")
        if (serial.isNotBlank()) add("Serial: $serial")
        add("Buyer: $buyerName")
        add("Sold: $soldOn")
        add("Warranty: $days days, until $expiresOn")
        add("Terms: $terms")
        if (partsFitted.isNotEmpty()) add("Parts fitted: ${partsFitted.joinToString(", ")}")
        if (laborMinutes > 0) add("Refurb labour: $laborMinutes min")
        if (checksTotal > 0) add("Bench checks: $checksPassed/$checksTotal passed")
    }
}

/** Builds the handover record for a completed sale. */
object WarrantyCardRules {

    /**
     * Assembles a card from the sold item, its deal, the warranty and the job.
     *
     * [job] is optional: a sale can exist without its refurb record.
     */
    fun build(item: StockItem, deal: Deal, warranty: Warranty, job: Job?): WarrantyCard = WarrantyCard(
        title = "Handover record",
        itemName = item.name,
        serial = item.serial,
        buyerName = deal.buyerName,
        soldOn = warranty.soldAt.toString().take(10),
        expiresOn = warranty.warrantyUntil.toString().take(10),
        days = WarrantyRules.days(item.category),
        terms = warranty.terms,
        partsFitted = job?.fittedParts() ?: emptyList(),
        laborMinutes = job?.laborMinutes ?: 0,
        checksPassed = job?.passedChecks() ?: 0,
        checksTotal = job?.checklist?.size ?: 0,
    )
}
