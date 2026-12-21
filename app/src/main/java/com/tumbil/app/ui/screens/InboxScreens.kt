package com.tumbil.app.ui.screens

import com.tumbil.app.ui.format.TumbilDates
import com.tumbil.app.ui.theme.tumbilColors

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.messaging.ReplyShare
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TumbilCard
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.tumbil.core.rules.ChatFacts
import com.tumbil.core.rules.ReplyDraft
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.DealStage
import com.tumbil.core.rules.BuyerReliabilityRules
import com.tumbil.core.rules.BuyerRisk
import com.tumbil.core.agent.AgentSnapshot
import com.tumbil.core.model.ConversationStatus
import com.tumbil.core.model.Message
import com.tumbil.core.model.MessageDirection
import kotlinx.coroutines.launch

/** Thread colour for a conversation status. */
@Composable
private fun threadColour(status: ConversationStatus): Color = when (status) {
    ConversationStatus.OPEN -> MaterialTheme.tumbilColors().info
    ConversationStatus.WAITING_STAFF -> MaterialTheme.tumbilColors().warning
    ConversationStatus.WAITING_CUSTOMER -> MaterialTheme.tumbilColors().muted
    ConversationStatus.CLOSED -> MaterialTheme.colorScheme.outline
}

/** Local inbox list, styled as a stack of thread cards. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(container: AppContainer, onOpenConversation: (String) -> Unit) {
    val data by container.repositories.data.collectAsState()
    val haptic = LocalHapticFeedback.current
    var showNew by rememberSaveable { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    val conversations = data.conversations.sortedByDescending { it.lastMessageAt }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (conversations.isEmpty()) {
                EmptyState(
                    title = "Inbox zero",
                    body = "Start a conversation when a buyer messages you, then keep the thread and lead in one place.",
                    actionLabel = "New conversation",
                    onAction = { showNew = true },
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(Space.lg, Space.sm, Space.lg, Space.bottomInset),
                    verticalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    items(conversations, key = { it.id }) { conversation ->
                        val last = data.messages.filter { it.conversationId == conversation.id }.maxByOrNull { it.at }
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    deleteTarget = conversation.id
                                }
                                false
                            },
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            backgroundContent = {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .padding(horizontal = Space.lg),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    Text(
                                        "Delete",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                            },
                        ) {
                        TumbilCard(onClick = { onOpenConversation(conversation.id) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .width(3.dp)
                                        .height(40.dp)
                                        .background(threadColour(conversation.status), RoundedCornerShape(2.dp)),
                                )
                                Spacer(Modifier.width(Space.sm))
                                Column(Modifier.weight(1f)) {
                                    Text(conversation.customerName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        last?.body ?: "No messages yet",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        TumbilDates.date(conversation.lastMessageAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (conversation.unread > 0) {
                                        StatusPill("${conversation.unread} new", MaterialTheme.tumbilColors().accent)
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { showNew = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(Space.lg),
        ) { Icon(Icons.Outlined.Add, contentDescription = "New conversation") }
    }

    if (showNew) {
        var name by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNew = false },
            title = { Text("New conversation") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Buyer name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val created = container.inbox.open(name.trim())
                        showNew = false
                        onOpenConversation(created.id)
                    },
                ) { Text("Start") }
            },
            dismissButton = { TextButton(onClick = { showNew = false }) { Text("Cancel") } },
        )
    }

    val target = deleteTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete this conversation?") },
            text = { Text("The thread and its messages are removed. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    container.repositories.inbox.deleteConversation(target)
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
        )
    }
}

/** One conversation thread with templates, composer and reply handoff. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
fun ConversationScreen(container: AppContainer, conversationId: String, onDeleted: () -> Unit = {}) {
    val data by container.repositories.data.collectAsState()
    val conversation = data.conversations.firstOrNull { it.id == conversationId }
    if (conversation == null) {
        EmptyState("Conversation not found", "It may have been removed.")
        return
    }
    val messages = data.messages.filter { it.conversationId == conversationId }.sortedBy { it.at }
    val templates = data.templates
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sla = container.inbox.slaStatus(conversationId)
    var composer by rememberSaveable { mutableStateOf("") }
    var showInbound by rememberSaveable { mutableStateOf(false) }
    var suggesting by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    var coaching by remember { mutableStateOf<CoachState?>(null) }
    val clipboard = LocalClipboardManager.current

    fun suggestReply() {
        if (!container.aiReady()) return
        val buyer = messages.lastOrNull { it.direction == MessageDirection.INBOUND }?.body ?: return
        suggesting = true
        hint = null
        scope.launch {
            val snapshot = AgentSnapshot.build(
                data = data,
                kpis = container.dashboard.kpis(),
                knowledge = container.knowledge.search(buyer, limit = 2),
                memory = container.agent.memory(),
            )
            val result = container.llm.complete(
                "You are Tumbil, a whitegoods reseller in Australia. Draft one short, warm reply to the buyer in Australian English. No emoji, no markdown, no signature.",
                "Buyer message: $buyer\n\nWorkspace:\n$snapshot",
            )
            result.onSuccess { composer = it.trim() }
                .onFailure { error -> hint = error.message }
            suggesting = false
        }
    }

    val barTitle = container.agentBarTitle
    LaunchedEffect(conversation.id) {
        barTitle.set(conversation.customerName, conversation.status.label)
    }
    DisposableEffect(conversation.id) {
        onDispose { barTitle.clearIf(conversation.customerName) }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        val customer = data.customers.firstOrNull { it.name.equals(conversation.customerName, true) }
        val reliability = BuyerReliabilityRules.assess(
            completedDeals = data.deals.count {
                it.buyerName.equals(conversation.customerName, true) && it.stage == DealStage.SOLD
            },
            noShows = customer?.noShowCount ?: 0,
            messages = messages.count { it.direction == MessageDirection.INBOUND },
            replies = messages.count { it.direction == MessageDirection.OUTBOUND },
        )
        Row(
            Modifier.padding(horizontal = Space.lg, vertical = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPill(
                reliability.risk.name.lowercase(),
                when (reliability.risk) {
                    BuyerRisk.TRUSTED -> MaterialTheme.tumbilColors().success
                    BuyerRisk.OK -> MaterialTheme.tumbilColors().info
                    BuyerRisk.CAUTION -> MaterialTheme.tumbilColors().warning
                    BuyerRisk.RISK -> MaterialTheme.tumbilColors().danger
                },
            )
            Spacer(Modifier.padding(horizontal = Space.xs))
            Text(
                "${reliability.score} \u00b7 ${reliability.reasons.joinToString(", ")}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        when {
            sla.needsStaffReply -> StatusBanner("Buyer is waiting \u2014 reply now", MaterialTheme.tumbilColors().warning)
            sla.needsCustomerNudge -> StatusBanner("Buyer has gone quiet \u2014 nudge due", MaterialTheme.tumbilColors().info)
            sla.quietHours -> StatusBanner("Quiet hours \u2014 nudges paused", MaterialTheme.tumbilColors().muted)
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            items(messages, key = { it.id }) { message -> MessageRow(message) }
        }
        if (templates.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = Space.lg),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                items(templates, key = { it.id }) { template ->
                    AssistChip(onClick = { composer = template.body }, label = { Text(template.name) })
                }
            }
        }
        val coach = coaching
        if (coach != null) {
            TumbilCard(Modifier.padding(horizontal = Space.md, vertical = Space.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Stamp(coach.facts.intent.name.lowercase(), rotate = -3f)
                    Spacer(Modifier.weight(1f))
                    StatusPill(
                        "${coach.facts.confidence}%",
                        if (coach.facts.scamSignals.isEmpty()) {
                            MaterialTheme.tumbilColors().success
                        } else {
                            MaterialTheme.tumbilColors().danger
                        },
                    )
                    TextButton(onClick = { coaching = null }) { Text("Close") }
                }
                listOfNotNull(
                    coach.facts.item?.let { "Item: $it" },
                    coach.facts.offer?.let { "Offer: ${it.aud()}" },
                    coach.facts.budget?.let { "Budget: ${it.aud()}" },
                    coach.facts.suburb?.let { "Suburb: $it" },
                    coach.facts.pickup?.let { "Pickup: $it" },
                ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                coach.facts.scamSignals.forEach {
                    Text(
                        "Caution: $it",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.tumbilColors().danger,
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = Space.xs))
                SelectionContainer { Text(coach.draft.text, style = MaterialTheme.typography.bodyMedium) }
                Row {
                    TextButton(onClick = { clipboard.setText(AnnotatedString(coach.draft.text)) }) {
                        Text("Copy")
                    }
                    TextButton(onClick = {
                        composer = coach.draft.text
                        coaching = null
                    }) { Text("Use") }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.md, vertical = Space.sm),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            OutlinedTextField(
                value = composer,
                onValueChange = { composer = it },
                placeholder = { Text("Reply\u2026") },
                modifier = Modifier.weight(1f),
                maxLines = 4,
            )
            IconButton(
                enabled = composer.isNotBlank(),
                onClick = {
                    container.inbox.reply(conversation.id, composer)
                    composer = ""
                },
            ) { Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send") }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.md),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
            verticalArrangement = Arrangement.Center,
        ) {
            TextButton(onClick = { showInbound = true }) { Text("Log message") }
            TextButton(onClick = {
                val stock = data.stock.firstOrNull { item ->
                    messages.any { it.body.contains(item.name, ignoreCase = true) }
                }
                coaching = CoachState(
                    facts = container.inbox.distill(conversation.id),
                    draft = container.inbox.draftReply(
                        conversation.id,
                        itemName = stock?.name,
                        askingPrice = stock?.salePrice,
                        suburb = data.centerCity?.name,
                    ),
                )
            }) { Text("Coach") }
            if (container.aiReady()) {
                TextButton(enabled = !suggesting, onClick = { suggestReply() }) {
                    Text(if (suggesting) "Drafting\u2026" else "Draft reply")
                }
            }
            TextButton(
                enabled = composer.isNotBlank(),
                onClick = { ReplyShare.send(context, composer, ReplyShare.Target.MESSENGER) },
            ) { Text("Messenger") }
            TextButton(
                enabled = composer.isNotBlank(),
                onClick = { ReplyShare.send(context, composer, ReplyShare.Target.WHATSAPP) },
            ) { Text("WhatsApp") }
            TextButton(onClick = { container.inbox.pause(conversation.id, !conversation.paused) }) {
                Text(if (conversation.paused) "Resume" else "Pause")
            }
            TextButton(onClick = { container.inbox.captureLead(conversation.id) }) { Text("Lead") }
            TextButton(onClick = { showDelete = true }) { Text("Delete") }
        }
        hint?.let {
            Text(
                it,
                modifier = Modifier.padding(horizontal = Space.md, vertical = Space.xs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(Space.sm))
        if (showDelete) {
            AlertDialog(
                onDismissRequest = { showDelete = false },
                title = { Text("Delete this conversation?") },
                text = { Text("The thread and its messages are removed. This cannot be undone.") },
                confirmButton = {
                    TextButton(onClick = {
                        showDelete = false
                        container.repositories.inbox.deleteConversation(conversation.id)
                        onDeleted()
                    }) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { showDelete = false }) { Text("Cancel") }
                },
            )
        }
    }

    if (showInbound) {
        var text by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showInbound = false },
            title = { Text("Buyer message") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Paste what the buyer wrote") },
                    maxLines = 5,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = text.isNotBlank(),
                    onClick = {
                        container.inbox.postInbound(conversation.id, text)
                        showInbound = false
                    },
                ) { Text("Log") }
            },
            dismissButton = { TextButton(onClick = { showInbound = false }) { Text("Cancel") } },
        )
    }
}

/** One message bubble with its source and time. */
@Composable
private fun MessageRow(message: Message) {
    val outbound = message.direction == MessageDirection.OUTBOUND
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (outbound) Arrangement.End else Arrangement.Start) {
        if (outbound) {
            Surface(
                shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(0.82f),
            ) {
                Column(Modifier.padding(Space.md)) {
                    Text(message.body, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${message.source.label} \u00b7 ${TumbilDates.time(message.at)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(0.82f),
            ) {
                Column(Modifier.padding(Space.md)) {
                    Text(message.body, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${message.source.label} \u00b7 ${TumbilDates.time(message.at)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Slim coloured banner above a thread. */
@Composable
private fun StatusBanner(text: String, colour: Color) {
    Surface(color = colour.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.sm),
            style = MaterialTheme.typography.labelLarge,
            color = colour,
        )
    }
}

/** Distilled facts and the drafted reply shown by the coach. */
private data class CoachState(val facts: ChatFacts, val draft: ReplyDraft)
