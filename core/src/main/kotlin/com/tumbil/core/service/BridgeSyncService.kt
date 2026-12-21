package com.tumbil.core.service

import com.tumbil.core.bridge.BridgeCodec
import com.tumbil.core.bridge.BridgeDedupe
import com.tumbil.core.bridge.BridgeImportAction
import com.tumbil.core.bridge.BridgeImportRules
import com.tumbil.core.bridge.ChatMessageEvent
import com.tumbil.core.model.MessageSource

/** What one bridge sync did. */
data class BridgeSyncReport(
    val imported: Int = 0,
    val duplicates: Int = 0,
    val ignored: Int = 0,
    val failed: Int = 0,
) {
    /** One line for the UI. */
    fun summary(): String = buildString {
        append("Imported $imported \u00b7 ignored $ignored \u00b7 duplicates $duplicates")
        if (failed > 0) append(" \u00b7 failed $failed")
    }
}

/**
 * Imports Messenger bridge events into the inbox.
 *
 * The bridge is a sensor: this decides and writes, the module only reports.
 */
class BridgeSyncService(
    private val inbox: InboxService,
    private val conversations: InboxRepository,
) {

    private val dedupe = BridgeDedupe()

    /** Imports [lines] (BridgeCodec JSON) and reports the outcome. */
    fun sync(lines: List<String>, stockNames: List<String> = emptyList()): BridgeSyncReport {
        var imported = 0
        var duplicates = 0
        var ignored = 0
        var failed = 0
        lines.filter { it.isNotBlank() }.forEach { line ->
            val event = runCatching { BridgeCodec.decode(line) }.getOrElse {
                failed += 1
                return@forEach
            }
            if (event !is ChatMessageEvent) {
                ignored += 1
                return@forEach
            }
            if (!dedupe.first(event.threadId, event.at, event.body)) {
                duplicates += 1
                return@forEach
            }
            val all = conversations.conversations()
            val existing = all.firstOrNull {
                it.customerName.trim().equals(event.threadTitle.trim(), ignoreCase = true)
            }
            val decision = BridgeImportRules.decide(
                event,
                all,
                existing?.let { inbox.messages(it.id) }.orEmpty(),
                stockNames,
            )
            when (decision.action) {
                BridgeImportAction.NEW_CONVERSATION -> {
                    val created = inbox.open(decision.customerName)
                    inbox.postInbound(created.id, decision.body, event.at, MessageSource.BRIDGE)
                    imported += 1
                }
                BridgeImportAction.APPEND -> {
                    val target = decision.conversationId ?: existing?.id
                    if (target == null) {
                        failed += 1
                    } else {
                        inbox.postInbound(target, decision.body, event.at, MessageSource.BRIDGE)
                        imported += 1
                    }
                }
                BridgeImportAction.DUPLICATE -> duplicates += 1
                BridgeImportAction.IGNORED -> ignored += 1
            }
        }
        return BridgeSyncReport(imported, duplicates, ignored, failed)
    }
}
