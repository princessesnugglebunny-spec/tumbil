package com.tumbil.core.service

import com.tumbil.core.Fixtures
import com.tumbil.core.model.Customer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Customer segments and NPS capture. */
class CustomerServiceTest {

    private fun service(vararg customers: Customer): CustomerService {
        val repo = com.tumbil.core.fakes.MemoryCustomerRepository()
        customers.forEach(repo::save)
        return CustomerService(repo)
    }

    private fun customer(id: String, nps: Int? = null) = Customer(
        id = id,
        name = "Buyer $id",
        wants = listOf("fridge"),
        npsScore = nps,
        lastContactAt = Fixtures.at,
    )

    @Test
    fun `records an NPS score`() {
        val service = service(customer("c1"))
        val updated = service.recordNps("c1", 9)
        assertEquals(9, updated.npsScore)
        assertEquals(9, service.find("c1")!!.npsScore)
        assertTrue(service.segments().any { it.id == "promoters" })
    }

    @Test
    fun `rejects out-of-range scores and unknown customers`() {
        val service = service(customer("c1"))
        assertThrows(IllegalArgumentException::class.java) { service.recordNps("c1", 11) }
        assertThrows(IllegalArgumentException::class.java) { service.recordNps("c1", -1) }
        assertThrows(IllegalArgumentException::class.java) { service.recordNps("missing", 5) }
    }

    @Test
    fun `segments come from the stored customers`() {
        val service = service(customer("c1"), customer("c2", nps = 10))
        assertEquals(2, service.segments().first().customerIds.size)
        assertEquals(listOf("c2"), service.segments().single { it.id == "promoters" }.customerIds)
    }

    @Test
    fun `a customer can be edited and deleted`() {
        val service = service(customer("c1"))
        val edited = service.update(service.find("c1")!!.copy(name = "Sam Jones", phone = "0400"))
        assertEquals("Sam Jones", edited.name)
        assertEquals("Sam Jones", service.find("c1")!!.name)
        assertThrows(IllegalArgumentException::class.java) {
            service.update(edited.copy(name = " "))
        }
        service.delete("c1")
        assertEquals(null, service.find("c1"))
    }
}
