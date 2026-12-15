package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.Routes
import com.tumbil.app.ui.components.ActionRow
import com.tumbil.app.ui.components.SectionTitle
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.DeliveryMethod
import com.tumbil.core.model.JobStage
import com.tumbil.core.rules.StageRules

/**
 * Compact CRM over the Marketplace WebView.
 *
 * Lets the operator book a pickup, advance a job or jump to a waiting thread
 * without losing the page they are browsing.
 */
@Composable
fun BenchSheet(container: AppContainer, onOpen: (String) -> Unit) {
    val data by container.repositories.data.collectAsState()
    val waiting = container.inbox.followUpQueue()
    val jobs = data.jobs.filter { it.stage != JobStage.SOLD }
    val deals = data.deals.filter { it.stage == DealStage.DEPOSIT || it.stage == DealStage.RESERVED }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Bench", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            Stamp("live")
        }
        Text(
            "Act without leaving Marketplace.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (waiting.isNotEmpty()) {
            SectionTitle("Waiting on you")
            waiting.take(2).forEach { clue ->
                ActionRow(clue.detail, "Inbox", "Open") { onOpen(Routes.INBOX) }
            }
        }

        if (deals.isNotEmpty()) {
            SectionTitle("Deals with money in")
            deals.take(3).forEach { deal ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(deal.buyerName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${deal.stage.label} \u00b7 ${deal.deposit?.aud() ?: "no deposit"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = {
                        container.deals.scheduleDelivery(deal.id, DeliveryMethod.PICKUP)
                    }) { Text("Book pickup") }
                    TextButton(onClick = { onOpen(Routes.deal(deal.id)) }) { Text("Open") }
                }
            }
        }

        if (jobs.isNotEmpty()) {
            SectionTitle("On the bench")
            jobs.take(3).forEach { job ->
                val item = data.stock.firstOrNull { it.id == job.stockItemId }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item?.name ?: job.id, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${job.stage.label} \u00b7 ${container.jobs.margin(job.id).aud()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val next = StageRules.next(job.stage)
                    if (next != null) {
                        TextButton(onClick = { container.jobs.advance(job.id, next) }) {
                            Text(next.label)
                        }
                    }
                }
            }
        }

        if (waiting.isEmpty() && deals.isEmpty() && jobs.isEmpty()) {
            Text(
                "Nothing on the bench.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Space.lg))
    }
}
