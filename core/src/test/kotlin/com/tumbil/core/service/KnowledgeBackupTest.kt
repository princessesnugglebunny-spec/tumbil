package com.tumbil.core.service

import com.tumbil.core.Fixtures
import com.tumbil.core.TestWorld
import com.tumbil.core.backup.BackupBundle
import com.tumbil.core.backup.BackupGateway
import com.tumbil.core.backup.BackupService
import com.tumbil.core.model.Money
import com.tumbil.core.model.StockStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Knowledge retrieval, stocktake and JSON backup. */
class KnowledgeBackupTest {

    private val world = TestWorld()

    @Test
    fun `knowledge is chunked and searchable`() {
        val text = "Washer pump replacement steps. ".repeat(40)
        val document = world.knowledge.addDocument("Washer notes", text, chunkSize = 100)
        assertTrue(document.chunks.size > 1)
        val hits = world.knowledge.search("pump replacement")
        assertTrue(hits.isNotEmpty())
        assertEquals("Washer notes", hits.first().documentTitle)
        assertTrue(world.knowledge.search("zzzz").isEmpty())
    }

    @Test
    fun `stocktake counts found items and reports value`() {
        val first = world.stock.add("Fridge", Money.of(120))
        world.stock.add("Washer", Money.of(80))
        world.stocktake.count(first.id, bay = "A1")
        val summary = world.stocktake.summary()
        assertEquals(1, summary.counted)
        assertEquals(1, summary.uncounted)
        assertEquals(Money.of(120), summary.totalValue)
        world.stocktake.count(first.id, found = false)
        assertEquals(1, world.stocktake.summary().missing)
    }

    @Test
    fun `backup round-trips through JSON`() {
        val bundle = BackupBundle(
            exportedAt = Fixtures.at,
            stock = listOf(Fixtures.stock()),
        )
        var restored: BackupBundle? = null
        val exporter = BackupService(object : BackupGateway {
            override fun snapshot(): BackupBundle = bundle
            override fun restore(bundle: BackupBundle) = error("not used")
        })
        val importer = BackupService(object : BackupGateway {
            override fun snapshot(): BackupBundle = error("not used")
            override fun restore(bundle: BackupBundle) {
                restored = bundle
            }
        })
        val json = exporter.exportJson()
        val imported = importer.importJson(json)
        assertEquals(bundle.stock, imported.stock)
        assertEquals(bundle, restored)
    }

    @Test
    fun `an older or newer bundle still decodes`() {
        val codec = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val legacy = codec.decodeFromString(
            BackupBundle.serializer(),
            """{"version":1,"exportedAt":"2026-12-16T00:00:00Z","stock":[]}""",
        )
        assertEquals(1, legacy.version)
        assertTrue(legacy.jobs.isEmpty())
        assertEquals(com.tumbil.core.model.AutomationSettings(), legacy.automation)
        val future = codec.decodeFromString(
            BackupBundle.serializer(),
            """{"version":1,"exportedAt":"2026-12-16T00:00:00Z","someFutureField":true}""",
        )
        assertTrue(future.stock.isEmpty())
    }

    @Test
    fun `stock counted is stamped on the item`() {
        val item = world.stock.add("Fridge", Money.of(120))
        world.stocktake.count(item.id, bay = "B2")
        val updated = world.stock.find(item.id)!!
        assertEquals("B2", updated.location)
        assertEquals(Fixtures.at, updated.lastCountedAt)
        assertEquals(StockStatus.IN_STOCK, updated.status)
    }
}
