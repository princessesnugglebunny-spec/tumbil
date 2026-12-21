package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Reading the stock CSV. */
class StockCsvTest {

    @Test
    fun `a normal row parses`() {
        val text = """
            id,name,category,status,purchase,price,location,serial
            s1,Westinghouse fridge,fridge,in stock,120,450,Bay 2,SN-1
        """.trimIndent()
        val result = StockCsv.parse(text)
        assertEquals(1, result.rows.size)
        assertEquals(0, result.skipped)
        val row = result.rows.single()
        assertEquals("s1", row.id)
        assertEquals("Westinghouse fridge", row.name)
        assertEquals(ApplianceCategory.FRIDGE, row.category)
        assertEquals(Money.of(120), row.purchase)
        assertEquals(Money.of(450), row.price)
        assertEquals("Bay 2", row.location)
        assertEquals("SN-1", row.serial)
    }

    @Test
    fun `quoted fields survive commas and quotes`() {
        assertEquals(listOf("a", "b,c", "d\"e"), StockCsv.fields("""a,"b,c","d""e""""))
        val text = """
            id,name,category,status,purchase,price,location,serial
            s1,"Fridge, 350L",fridge,in stock,120,450,"Bay 2",SN-1
        """.trimIndent()
        assertEquals("Fridge, 350L", StockCsv.parse(text).rows.single().name)
    }

    @Test
    fun `broken rows are counted, not thrown`() {
        val text = """
            id,name,category,status,purchase,price,location,serial
            s1,Fridge,fridge,in stock,120,450,Bay 2,SN-1
            s2,Too short
            ,No id,fridge,in stock,120,450,Bay 2,SN-1
            s3,,fridge,in stock,120,450,Bay 2,SN-1
        """.trimIndent()
        val result = StockCsv.parse(text)
        assertEquals(1, result.rows.size)
        assertEquals(3, result.skipped)
    }

    @Test
    fun `empty text is empty and unknown values degrade`() {
        assertTrue(StockCsv.parse("").rows.isEmpty())
        val text = """
            id,name,category,status,purchase,price,location,serial
            s1,Fridge,spacecraft,in stock,,,,
        """.trimIndent()
        val row = StockCsv.parse(text).rows.single()
        assertEquals(ApplianceCategory.GENERIC, row.category)
        assertEquals(Money.ZERO, row.purchase)
        assertEquals(null, row.price)
    }
}
