package com.tumbil.core.service

import com.tumbil.core.model.Customer
import com.tumbil.core.model.Segment
import com.tumbil.core.rules.SegmentRules

/** Customer records, segments and NPS capture. */
class CustomerService(private val customers: CustomerRepository) {

    /** Returns every customer. */
    fun all(): List<Customer> = customers.all()

    /** Returns the customer with [id], or null. */
    fun find(id: String): Customer? = customers.find(id)

    /** Returns the derived segments. */
    fun segments(): List<Segment> = SegmentRules.build(customers.all())

    /** Saves an edited customer. */
    fun update(customer: Customer): Customer {
        require(customer.name.isNotBlank()) { "Customer name is required" }
        customers.save(customer)
        return customer
    }

    /** Removes a customer record. */
    fun delete(id: String) {
        customers.delete(id)
    }

    /**
     * Records a 0..10 NPS score.
     *
     * Throws for an unknown customer or a score outside the range.
     */
    fun recordNps(customerId: String, score: Int): Customer {
        require(score in 0..10) { "NPS is 0 to 10" }
        val customer = customers.find(customerId)
            ?: throw IllegalArgumentException("Unknown customer $customerId")
        val updated = customer.copy(npsScore = score)
        customers.save(updated)
        return updated
    }
}
