package com.tumbil.core.bridge

import com.tumbil.core.model.Conversation
import com.tumbil.core.model.Message
import com.tumbil.core.model.MessageDirection

/** What the inbox should do with a bridge message. */
enum class BridgeImportAction { NEW_CONVERSATION, APPEND, DUPLICATE, IGNORED }

/** One decision for one bridge event. The caller performs the write. */
data class BridgeImport(
    val action: BridgeImportAction,
    val conversationId: String?,
    val customerName: String,
    val body: String,
    val direction: MessageDirection,
    val reason: String,
)

/**
 * Decides how a captured Messenger message enters the CRM.
 *
 * Only Marketplace threads are imported; the check is stricter than
 * `ChatFilterRules` (which syncs the visible thread list) because a bridge
 * event must name an appliance, a stock item or Marketplace itself. The same
 * message is never imported twice, and a thread reuses its conversation by
 * case-insensitive customer name.
 */
object BridgeImportRules {

    /**
     * Decides one [event].
     *
     * [recentMessages] are the messages of the conversation being matched, so
     * a duplicate check cannot collide across buyers.
     */
    fun decide(
        event: ChatMessageEvent,
        conversations: List<Conversation> = emptyList(),
        recentMessages: List<Message> = emptyList(),
        stockNames: List<String> = emptyList(),
    ): BridgeImport {
        val body = event.body.trim()
        val direction = if (event.inbound) MessageDirection.INBOUND else MessageDirection.OUTBOUND
        if (body.isEmpty()) {
            return BridgeImport(BridgeImportAction.IGNORED, null, event.threadTitle, "", direction, "empty message")
        }
        val marketplace = event.marketplace ||
            MarketplaceThreadRules.isMarketplace(event.threadTitle, body, stockNames)
        if (!marketplace) {
            return BridgeImport(BridgeImportAction.IGNORED, null, event.threadTitle, body, direction, "not a marketplace thread")
        }
        val conversation = conversations.firstOrNull {
            it.customerName.trim().equals(event.threadTitle.trim(), ignoreCase = true)
        }
        if (recentMessages.any { it.body.trim() == body && it.at == event.at }) {
            return BridgeImport(
                BridgeImportAction.DUPLICATE,
                conversation?.id,
                conversation?.customerName ?: event.threadTitle,
                body,
                direction,
                "already imported",
            )
        }
        if (conversation == null) {
            return BridgeImport(
                BridgeImportAction.NEW_CONVERSATION,
                null,
                event.threadTitle.trim(),
                body,
                direction,
                "new buyer thread",
            )
        }
        return BridgeImport(
            BridgeImportAction.APPEND,
            conversation.id,
            conversation.customerName,
            body,
            direction,
            "existing thread",
        )
    }
}
