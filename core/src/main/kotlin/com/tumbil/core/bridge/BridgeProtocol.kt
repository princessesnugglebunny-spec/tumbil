package com.tumbil.core.bridge

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The Meta host a bridge event came from. */
@Serializable
enum class BridgeHost { ORCA, KATANA }

/** Login state of a Meta host. */
@Serializable
enum class SessionState { OK, CHECKPOINT, LOGGED_OUT }

/**
 * One event from the Tumbil Bridge module to the Tumbil app.
 *
 * The bridge is a sensor: it reports what the host app showed. It never
 * decides what the CRM does with it.
 */
@Serializable
sealed interface BridgeEvent {
    val host: BridgeHost
    val at: Instant
}

/** A message seen in a Messenger thread. */
@Serializable
data class ChatMessageEvent(
    override val host: BridgeHost,
    val threadId: String,
    val threadTitle: String,
    val sender: String,
    val body: String,
    val inbound: Boolean,
    val marketplace: Boolean,
    override val at: Instant,
) : BridgeEvent

/** A thread was opened or identified. */
@Serializable
data class ThreadEvent(
    override val host: BridgeHost,
    val threadId: String,
    val title: String,
    val listingTitle: String? = null,
    val marketplace: Boolean,
    override val at: Instant,
) : BridgeEvent

/** The host's login state changed. */
@Serializable
data class SessionEvent(
    override val host: BridgeHost,
    val state: SessionState,
    override val at: Instant,
) : BridgeEvent

/** One MCP tool the bridge exposes to the Tumbil agent. */
@Serializable
data class BridgeTool(
    val name: String,
    val description: String,
    val mutating: Boolean,
)

/**
 * The tools each host exposes, and whether they need approval.
 *
 * An unknown tool is treated as mutating: the safe default is to ask.
 */
object BridgeToolCatalog {

    /** Messenger tools. */
    val ORCA: List<BridgeTool> = listOf(
        BridgeTool("orca.threads", "List Marketplace threads", mutating = false),
        BridgeTool("orca.ack", "Clear the buffered events after import", mutating = true),
        BridgeTool("orca.messages", "Read one thread's messages", mutating = false),
        BridgeTool("orca.reply", "Put a reply in the thread draft; the operator sends it", mutating = true),
        BridgeTool("orca.diagnostics", "Host version, hook state and buffer counts", mutating = false),
    )

    /** Facebook tools. */
    val KATANA: List<BridgeTool> = listOf(
        BridgeTool("katana.threads", "List Marketplace threads", mutating = false),
        BridgeTool("katana.diagnostics", "Host version, hook state and buffer counts", mutating = false),
        BridgeTool("katana.listings", "Read saved Marketplace listings", mutating = false),
        BridgeTool("katana.listingFill", "Fill the Marketplace composer from a Tumbil draft", mutating = true),
        BridgeTool("katana.sessionState", "Read the login state", mutating = false),
    )

    /** Every tool from both hosts. */
    fun all(): List<BridgeTool> = ORCA + KATANA

    /** True when [name] may change data and needs approval. */
    fun isMutating(name: String): Boolean = all().firstOrNull { it.name == name }?.mutating ?: true
}

/** Encodes and decodes bridge events for the IPC channel. */
object BridgeCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Serialises [event] to one JSON line. */
    fun encode(event: BridgeEvent): String = json.encodeToString(BridgeEvent.serializer(), event)

    /** Parses one JSON line back to an event. */
    fun decode(line: String): BridgeEvent = json.decodeFromString(BridgeEvent.serializer(), line)
}
