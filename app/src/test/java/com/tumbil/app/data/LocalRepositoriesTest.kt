package com.tumbil.app.data

import com.tumbil.core.backup.BackupBundle
import com.tumbil.core.backup.BackupGateway
import com.tumbil.core.backup.BackupService
import com.tumbil.core.model.Conversation
import com.tumbil.core.model.GamifyState
import com.tumbil.core.model.Job
import com.tumbil.core.model.MemoryEdge
import com.tumbil.core.model.MemoryNode
import com.tumbil.core.model.Message
import com.tumbil.core.model.MessageDirection
import com.tumbil.core.model.Money
import com.tumbil.core.model.ReplyTemplate
import com.tumbil.core.model.StockItem
import com.tumbil.core.rules.ParsedCity
import kotlinx.datetime.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The real repository implementations and a full backup round-trip. */
class LocalRepositoriesTest {

    private val at = Instant.parse("2026-12-16T00:00:00Z")

    private fun empty() = BackupBundle(exportedAt = at)

    @Test
    fun writesAreVisibleThroughEveryInterface() {
        val repos = LocalRepositories(empty())
        val item = StockItem("s1", "Fridge", purchaseCost = Money.of(120), createdAt = at)
        repos.stock.save(item)
        assertEquals(item, repos.stock.find("s1"))

        val job = Job("j1", "s1", createdAt = at, updatedAt = at)
        repos.jobs.save(job)
        assertEquals(job, repos.jobs.findByStock("s1"))

        val conversation = Conversation("c1", "Sam", lastMessageAt = at)
        repos.inbox.saveConversation(conversation)
        repos.inbox.saveMessage(Message("m1", "c1", MessageDirection.INBOUND, "Hi", at))
        assertEquals(1, repos.inbox.messages("c1").size)

        repos.agent.saveMemoryNode(MemoryNode("node-a", "A"))
        repos.agent.saveMemoryEdge(MemoryEdge("e1", "node-a", "node-a", "rel"))
        assertEquals(1, repos.agent.memoryEdges().size)

        repos.gamify.saveState(GamifyState(xp = 10))
        assertEquals(10, repos.gamify.state().xp)
    }

    @Test
    fun aBackupRoundTripsThroughTheRealRepositories() {
        val source = LocalRepositories(empty())
        source.stock.save(StockItem("s1", "Fridge", purchaseCost = Money.of(120), createdAt = at))
        source.inbox.saveTemplate(ReplyTemplate("t1", "Greeting", "Hello there"))
        source.gamify.saveState(GamifyState(xp = 42))
        source.settings.saveCenterCity(ParsedCity("Sydney", "NSW"))
        source.agent.saveMemoryNode(MemoryNode("node-fridge", "Fridge"))
        source.agent.saveMemoryEdge(MemoryEdge("e1", "node-fridge", "node-fridge", "is"))

        val exporter = BackupService(object : BackupGateway {
            override fun snapshot(): BackupBundle = source.data.value
            override fun restore(bundle: BackupBundle) = Unit
        })
        val json = exporter.exportJson()

        val target = LocalRepositories(empty())
        BackupService(object : BackupGateway {
            override fun snapshot(): BackupBundle = error("not used")
            override fun restore(bundle: BackupBundle) {
                target.restore(bundle)
            }
        }).importJson(json)

        assertEquals("Fridge", target.stock.find("s1")!!.name)
        assertEquals(42, target.gamify.state().xp)
        assertEquals("Sydney", target.settings.centerCity()!!.name)
        assertEquals("Hello there", target.inbox.templates().single().body)
        assertEquals(1, target.agent.memoryEdges().size)
    }

    @Test
    fun deletingAConversationRemovesItsMessages() {
        val repos = LocalRepositories(empty())
        repos.inbox.saveConversation(Conversation("c1", "Sam", lastMessageAt = at))
        repos.inbox.saveMessage(Message("m1", "c1", MessageDirection.INBOUND, "Hi", at))
        repos.inbox.deleteConversation("c1")
        assertTrue(repos.inbox.conversations().isEmpty())
        assertTrue(repos.inbox.messages("c1").isEmpty())
    }
}
