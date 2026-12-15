package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.FlowTopBar
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.BrandColors
import com.tumbil.app.messaging.ReplyShare
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.MessageDirection

/** Local inbox list. */
@Composable
fun InboxScreen(container: AppContainer, onOpenConversation: (String) -> Unit, onBack: () -> Unit) {
    val data by container.repositories.data.collectAsState()
    var showNew by rememberSaveable { mutableStateOf(false) }
    val conversations = data.conversations.sortedByDescending { it.lastMessageAt }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            FlowTopBar("Inbox", subtitle = "${conversations.sumOf { it.unread }} unread", onBack = onBack)
            if (conversations.isEmpty()) {
                EmptyState(
                    title = "Inbox zero",
                    body = "Start a conversation when a buyer messages you, then keep the thread and lead in one place.",
                    actionLabel = "New conversation",
                    onAction = { showNew = true },
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(Space.lg, 0.dp, Space.lg, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    items(conversations, key = { it.id }) { conversation ->
                        val last = data.messages.filter { it.conversationId == conversation.id }.maxByOrNull { it.at }
                        TumbilCard(onClick = { onOpenConversation(conversation.id) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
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
                                    if (conversation.unread > 0) {
                                        StatusPill("${conversation.unread}", BrandColors.Oxide)
                                    }
                                    StatusPill(conversation.status.label, BrandColors.Petrol)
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
}

/** One conversation thread with templates and a composer. */
@Composable
fun ConversationScreen(container: AppContainer, conversationId: String, onBack: () -> Unit) {
    val data by container.repositories.data.collectAsState()
    val conversation = data.conversations.firstOrNull { it.id == conversationId }
    if (conversation == null) {
        Column {
            FlowTopBar("Conversation", onBack = onBack)
            EmptyState("Conversation not found", "It may have been removed.", actionLabel = "Back", onAction = onBack)
        }
        return
    }
    val messages = data.messages.filter { it.conversationId == conversationId }.sortedBy { it.at }
    val templates = data.templates
    val context = LocalContext.current
    val sla = container.inbox.slaStatus(conversationId)
    var composer by rememberSaveable { mutableStateOf("") }
    var showInbound by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().imePadding()) {
        FlowTopBar(
            title = conversation.customerName,
            subtitle = conversation.status.label,
            onBack = onBack,
            actions = {
                TextButton(onClick = { container.inbox.pause(conversation.id, !conversation.paused) }) {
                    Text(if (conversation.paused) "Resume" else "Pause")
                }
                TextButton(onClick = {
                    container.inbox.captureLead(conversation.id)
                }) { Text("Lead") }
            },
        )
        when {
            sla.needsStaffReply -> StatusBanner("Buyer is waiting \u2014 reply now", BrandColors.Warning)
            sla.needsCustomerNudge -> StatusBanner("Buyer has gone quiet \u2014 nudge due", BrandColors.Petrol)
            sla.quietHours -> StatusBanner("Quiet hours \u2014 nudges paused", BrandColors.Muted)
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(Space.lg),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            items(messages, key = { it.id }) { message ->
                val outbound = message.direction == MessageDirection.OUTBOUND
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (outbound) Arrangement.End else Arrangement.Start) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = if (outbound) 16.dp else 4.dp,
                            bottomEnd = if (outbound) 4.dp else 16.dp,
                        ),
                        color = if (outbound) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(0.82f),
                    ) {
                        Column(Modifier.padding(Space.md)) {
                            Text(message.body, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${message.source.label} \u00b7 ${message.at.toString().substringAfter('T').take(5)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        if (templates.isNotEmpty()) {
            androidx.compose.foundation.lazy.LazyRow(
                contentPadding = PaddingValues(horizontal = Space.lg),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                items(templates, key = { it.id }) { template ->
                    AssistChip(onClick = { composer = template.body }, label = { Text(template.name) })
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(Space.md),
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
            ) { Icon(Icons.Outlined.Send, contentDescription = "Send") }
        }
        Row(
            modifier = Modifier.padding(horizontal = Space.md),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            TextButton(onClick = { showInbound = true }) { Text("Log a buyer message") }
            TextButton(
                enabled = composer.isNotBlank(),
                onClick = { ReplyShare.send(context, composer, ReplyShare.Target.MESSENGER) },
            ) { Text("Send via Messenger") }
            TextButton(
                enabled = composer.isNotBlank(),
                onClick = { ReplyShare.send(context, composer, ReplyShare.Target.WHATSAPP) },
            ) { Text("WhatsApp") }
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

/** Slim coloured banner above a thread. */
@Composable
private fun StatusBanner(text: String, colour: androidx.compose.ui.graphics.Color) {
    Surface(color = colour.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.sm),
            style = MaterialTheme.typography.labelLarge,
            color = colour,
        )
    }
}
