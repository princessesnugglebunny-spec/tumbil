package com.tumbil.core.service

import com.tumbil.core.model.Conversation
import com.tumbil.core.model.ConversationStatus
import com.tumbil.core.model.Customer
import com.tumbil.core.model.IdGenerator
import com.tumbil.core.model.Message
import com.tumbil.core.model.MessageDirection
import com.tumbil.core.model.MessageSource
import com.tumbil.core.model.Money
import com.tumbil.core.model.ReplyTemplate
import com.tumbil.core.model.SlaPolicy
import com.tumbil.core.rules.ChatDistillRules
import com.tumbil.core.rules.ChatFacts
import com.tumbil.core.rules.NotificationText
import com.tumbil.core.rules.ReplyCoachRules
import com.tumbil.core.rules.ReplyDraft
import com.tumbil.core.support.TimeSource
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** SLA state of one conversation at a point in time. */
data class SlaStatus(
    val needsStaffReply: Boolean,
    val needsCustomerNudge: Boolean,
    val quietHours: Boolean,
    val lastMessageAt: Instant?,
)

/** A computed inbox item for the Today list. */
data class InboxFollowUp(
    val kind: String,
    val refId: String,
    val detail: String,
)

/** Outcome of capturing an external message. */
data class CaptureResult(
    val conversation: Conversation,
    val message: Message,
    val duplicate: Boolean,
)

/** Local inbox: conversations, messages, templates, SLA and lead capture. */
class InboxService(
    private val inbox: InboxRepository,
    private val customers: CustomerRepository,
    private val ids: IdGenerator,
    private val time: TimeSource,
    private val slaPolicy: () -> SlaPolicy = { SlaPolicy() },
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) {

    /** Returns conversations, most recent first. */
    fun conversations(): List<Conversation> =
        inbox.conversations().sortedByDescending { it.lastMessageAt }

    /** Opens a conversation for [customerName]. */
    fun open(customerName: String, channel: String = "marketplace"): Conversation {
        require(customerName.isNotBlank()) { "Customer name is required" }
        val conversation = Conversation(
            id = ids.next(),
            customerName = customerName.trim(),
            channel = channel,
            status = ConversationStatus.OPEN,
            lastMessageAt = time.now(),
        )
        inbox.saveConversation(conversation)
        return conversation
    }

    /** Returns the messages of [conversationId], oldest first. */
    fun messages(conversationId: String): List<Message> =
        inbox.messages(conversationId).sortedBy { it.at }

    /** Records an incoming buyer message and flags the conversation for staff. */
    fun postInbound(
        conversationId: String,
        body: String,
        at: Instant = time.now(),
        source: MessageSource = MessageSource.MANUAL,
    ): Message {
        require(body.isNotBlank()) { "Message body is required" }
        val conversation = requireConversation(conversationId)
        val message = Message(ids.next(), conversationId, MessageDirection.INBOUND, body.trim(), at, source)
        inbox.saveMessage(message)
        inbox.saveConversation(
            conversation.copy(
                status = ConversationStatus.WAITING_STAFF,
                lastMessageAt = message.at,
                unread = conversation.unread + 1,
            ),
        )
        return message
    }

    /**
     * Captures an externally received message (notification, web capture).
     *
     * Reuses the conversation with the same customer name or opens one, and
     * ignores a repeat of the latest message within two minutes. Returns null
     * when the text carries no real content.
     */
    fun captureInbound(
        sender: String,
        body: String,
        at: Instant = time.now(),
        source: MessageSource = MessageSource.NOTIFICATION,
        channel: String = "marketplace",
    ): CaptureResult? {
        require(sender.isNotBlank()) { "Sender is required" }
        val cleaned = NotificationText.clean(body) ?: return null
        val existing = inbox.conversations()
            .firstOrNull { it.customerName.equals(sender.trim(), ignoreCase = true) }
        val conversation = existing ?: Conversation(
            id = ids.next(),
            customerName = sender.trim(),
            channel = channel,
            status = ConversationStatus.OPEN,
            lastMessageAt = at,
        ).also { inbox.saveConversation(it) }
        val last = messages(conversation.id).lastOrNull()
        if (last != null && last.body == cleaned && (at - last.at).inWholeSeconds in 0..120) {
            return CaptureResult(conversation, last, duplicate = true)
        }
        val message = postInbound(conversation.id, cleaned, at, source)
        return CaptureResult(conversation, message, duplicate = false)
    }

    /** Sends an outbound reply and clears the unread count. */
    fun reply(conversationId: String, body: String): Message {
        require(body.isNotBlank()) { "Reply body is required" }
        val conversation = requireConversation(conversationId)
        val message = Message(ids.next(), conversationId, MessageDirection.OUTBOUND, body.trim(), time.now())
        inbox.saveMessage(message)
        inbox.saveConversation(
            conversation.copy(
                status = ConversationStatus.WAITING_CUSTOMER,
                lastMessageAt = message.at,
                unread = 0,
            ),
        )
        return message
    }

    /** Clears the unread count of [conversationId]. */
    fun markRead(conversationId: String): Conversation {
        val conversation = requireConversation(conversationId)
        val updated = conversation.copy(unread = 0)
        inbox.saveConversation(updated)
        return updated
    }

    /** Pauses or resumes automated nudges for [conversationId]. */
    fun pause(conversationId: String, paused: Boolean): Conversation {
        val conversation = requireConversation(conversationId)
        val updated = conversation.copy(paused = paused)
        inbox.saveConversation(updated)
        return updated
    }

    /** Closes [conversationId]. */
    fun close(conversationId: String): Conversation {
        val conversation = requireConversation(conversationId)
        val updated = conversation.copy(status = ConversationStatus.CLOSED)
        inbox.saveConversation(updated)
        return updated
    }

    /** Creates (or returns) the customer lead captured from a conversation. */
    fun captureLead(conversationId: String): Customer {
        val conversation = requireConversation(conversationId)
        val existing = customers.all().firstOrNull {
            it.name.equals(conversation.customerName, ignoreCase = true) && it.channel == conversation.channel
        }
        if (existing != null) {
            inbox.saveConversation(conversation.copy(leadCaptured = true))
            return existing
        }
        val customer = Customer(
            id = ids.next(),
            name = conversation.customerName,
            channel = conversation.channel,
            lastContactAt = conversation.lastMessageAt,
            status = "captured",
        )
        customers.save(customer)
        inbox.saveConversation(conversation.copy(leadCaptured = true))
        return customer
    }

    /** Returns every reply template. */
    fun templates(): List<ReplyTemplate> = inbox.templates()

    /** Adds a reusable reply template. */
    fun addTemplate(name: String, body: String): ReplyTemplate {
        require(name.isNotBlank()) { "Template name is required" }
        require(body.isNotBlank()) { "Template body is required" }
        val template = ReplyTemplate(ids.next(), name.trim(), body.trim())
        inbox.saveTemplate(template)
        return template
    }

    /** Computes the SLA state of one conversation. */
    fun slaStatus(conversationId: String, at: Instant = time.now()): SlaStatus {
        val conversation = requireConversation(conversationId)
        val policy = slaPolicy()
        val last = messages(conversationId).lastOrNull()
        val quiet = policy.isQuietHour(at.toLocalDateTime(zone).hour)
        if (last == null) return SlaStatus(false, false, quiet, null)
        val minutes = (at - last.at).inWholeMinutes
        val staffReply = last.direction == MessageDirection.INBOUND &&
            minutes >= policy.staffResponseMinutes && !conversation.paused
        val customerNudge = last.direction == MessageDirection.OUTBOUND &&
            minutes >= policy.customerSilenceMinutes && !conversation.paused
        return SlaStatus(staffReply, customerNudge, quiet, last.at)
    }

    /** Builds the Today list of inbox items that need action. */
    fun followUpQueue(at: Instant = time.now()): List<InboxFollowUp> =
        conversations().mapNotNull { conversation ->
            if (conversation.status == ConversationStatus.CLOSED) return@mapNotNull null
            val status = slaStatus(conversation.id, at)
            when {
                status.needsStaffReply -> InboxFollowUp(
                    "staff_reply_due",
                    conversation.id,
                    "${conversation.customerName} is waiting on a reply",
                )
                status.needsCustomerNudge -> InboxFollowUp(
                    "customer_nudge_due",
                    conversation.id,
                    "${conversation.customerName} has gone quiet \u2014 nudge due",
                )
                else -> null
            }
        }

    /**
     * Distills [conversationId] into reviewable deal facts.
     *
     * It writes nothing: the review queue decides what becomes a deal field.
     */
    fun distill(conversationId: String): ChatFacts {
        requireConversation(conversationId)
        return ChatDistillRules.distill(messages(conversationId).map { it.body })
    }

    /**
     * Drafts a reply for [conversationId] from its distilled facts.
     *
     * It sends nothing: the operator edits and sends the draft.
     */
    fun draftReply(
        conversationId: String,
        itemName: String? = null,
        askingPrice: Money? = null,
        suburb: String? = null,
    ): ReplyDraft {
        val facts = distill(conversationId)
        return ReplyCoachRules.draft(facts, itemName, askingPrice, suburb, facts.pickup)
    }

    /** Returns the conversation with [id] or throws. */
    private fun requireConversation(id: String): Conversation =
        inbox.findConversation(id) ?: throw IllegalArgumentException("Unknown conversation $id")
}
