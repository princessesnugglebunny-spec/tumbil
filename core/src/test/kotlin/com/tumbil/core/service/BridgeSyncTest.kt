package com.tumbil.core.service

import com.tumbil.core.Fixtures
import com.tumbil.core.TestWorld
import com.tumbil.core.bridge.BridgeCodec
import com.tumbil.core.bridge.BridgeHost
import com.tumbil.core.bridge.ChatMessageEvent
import com.tumbil.core.model.MessageSource
import kotlinx.datetime.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Bridge events entering the inbox. */
class BridgeSyncTest {

    private val world = TestWorld()

    private fun event(
        thread: String,
        body: String,
        at: Instant = Fixtures.at,
        marketplace: Boolean = true,
    ): String = BridgeCodec.encode(
        ChatMessageEvent(
            host = BridgeHost.ORCA,
            threadId = thread.lowercase(),
            threadTitle = thread,
            sender = thread,
            body = body,
            inbound = true,
            marketplace = marketplace,
            at = at,
        ),
    )

    @Test
    fun `a marketplace message opens a conversation`() {
        val report = world.bridgeSync.sync(listOf(event("Sam", "Is the fridge still available?")))
        assertEquals(1, report.imported)
        val conversation = world.inboxRepo.conversations().single()
        assertEquals("Sam", conversation.customerName)
        assertEquals(MessageSource.BRIDGE, world.inboxRepo.messages(conversation.id).single().source)
    }

    @Test
    fun `the same message is not imported twice`() {
        val line = event("Sam", "Hello")
        world.bridgeSync.sync(listOf(line))
        val again = world.bridgeSync.sync(listOf(line))
        assertEquals(0, again.imported)
        assertEquals(1, again.duplicates)
    }

    @Test
    fun `personal messages and bad lines are not imported`() {
        val report = world.bridgeSync.sync(
            listOf(event("Mum", "Dinner?", marketplace = false), "not json"),
        )
        assertEquals(0, report.imported)
        assertEquals(1, report.ignored)
        assertEquals(1, report.failed)
        assertTrue(world.inboxRepo.conversations().isEmpty())
    }

    @Test
    fun `an existing thread is appended`() {
        val conversation = world.inbox.open("Sam")
        world.inbox.postInbound(conversation.id, "Is it available?")
        val report = world.bridgeSync.sync(listOf(event("Sam", "Still interested")))
        assertEquals(1, report.imported)
        assertEquals(2, world.inboxRepo.messages(conversation.id).size)
    }
}
