package com.tumbil.app.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import kotlin.time.Duration.Companion.days
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.Routes
import com.tumbil.app.ui.components.ActionRow
import com.tumbil.app.ui.components.AddStockDialog
import com.tumbil.app.ui.components.KpiTile
import com.tumbil.app.ui.components.MoneyText
import com.tumbil.app.ui.components.SectionTitle
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TicketCard
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.agent.BriefInputs
import com.tumbil.core.backup.BackupBundle
import com.tumbil.core.model.ActionProposal
import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.Deal
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.InvoiceStatus
import com.tumbil.core.model.Money
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.ProposalStatus
import com.tumbil.core.model.Reminder
import com.tumbil.core.model.ReminderKind
import com.tumbil.core.model.StockItem
import com.tumbil.core.rules.NudgeKind
import com.tumbil.core.rules.NudgeRules
import com.tumbil.core.rules.ReminderRules
import com.tumbil.core.service.InboxFollowUp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One recommended next action. */
internal data class NextAction(
    val title: String,
    val detail: String,
    val action: String,
    val route: String?,
    val copilot: Boolean = false,
)

/** Home: the next action, the brief, the numbers, and what needs the operator. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    container: AppContainer,
    onOpen: (String) -> Unit,
    onCopilot: () -> Unit,
) {
    val data by container.repositories.data.collectAsState()
    val kpis = remember(data) { container.dashboard.kpis() }
    val followUps = remember(data) { container.inbox.followUpQueue() }
    val lowParts = remember(data) { container.catalog.lowStock() }
    val matches = remember(data) { container.sniper.matches().take(3) }
    val proposals = data.proposals.filter { it.status == ProposalStatus.PENDING }
    val deposits = data.deals.filter { it.stage == DealStage.DEPOSIT || it.stage == DealStage.RESERVED }
    val deliveries = data.deliveries.filter { it.status == DeliveryStatus.SCHEDULED }
    val brief = remember(data) {
        container.agent.brief(
            BriefInputs(
                kpis = kpis,
                inboxFollowUps = followUps,
                dealsNeedingAction = deposits,
                deliveriesDue = deliveries,
                lowParts = lowParts,
                sniperMatches = matches,
            ),
        )
    }
    val reminders = remember(data) {
        ReminderRules.due(
            now = container.clock.now(),
            followUps = data.followUps,
            deliveries = data.deliveries,
            warranties = data.warranties,
        )
    }
    val nudges = remember(data) {
        NudgeRules.build(
            now = container.clock.now(),
            stock = data.stock,
            deals = data.deals,
            deliveries = data.deliveries,
            warranties = data.warranties,
            claims = data.warrantyClaims,
            conversations = data.conversations,
            messages = data.messages,
            catalogParts = data.catalogParts,
            staffResponseMinutes = data.slaPolicy.staffResponseMinutes,
        )
    }
    val recent = data.stock.sortedByDescending { it.createdAt }.take(3)
    val liveBackground by container.deviceSettings.liveBackgroundEnabled.collectAsState()
    val weather by container.weather.reading.collectAsState()
    val reading = weather
    val weatherLine = if (liveBackground && reading != null) {
        reading.summary() + (data.centerCity?.let { " \u00b7 ${it.name}" } ?: "")
    } else {
        null
    }
    val weekStart = container.clock.now() - 7.days
    val weekSold = data.deals.filter {
        val soldAt = it.soldAt
        it.stage == DealStage.SOLD && soldAt != null && soldAt >= weekStart
    }
    val weekProfit = weekSold.fold(Money.ZERO) { sum, deal -> sum + container.deals.profit(deal.id).profit }
    val activeJobs = data.jobs.count { it.stage != JobStage.SOLD }
    val balanceOnDeals = data.deals
        .filter { it.stage != DealStage.SOLD && it.stage != DealStage.LOST }
        .fold(Money.ZERO) { sum, deal ->
            sum + ((deal.saleAmount ?: Money.ZERO) - (deal.deposit ?: Money.ZERO)).atLeast(Money.ZERO)
        }
    val unpaidInvoices = data.invoices
        .filter { it.status == InvoiceStatus.ISSUED }
        .fold(Money.ZERO) { sum, invoice -> sum + invoice.totalIncGst() }
    val next = remember(data, followUps) {
        nextAction(data, proposals, followUps, deposits, deliveries, lowParts)
    }
    var showAddStock by rememberSaveable { mutableStateOf(false) }
    var showAllAttention by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
        contentPadding = PaddingValues(bottom = Space.bottomInset),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        item { TodayHeader(weatherLine) }

        item {
            NextActionTicket(
                next = next,
                modifier = Modifier.padding(horizontal = Space.lg),
                onOpen = onOpen,
                onCopilot = onCopilot,
            )
        }

        item {
            TumbilCard(Modifier.padding(horizontal = Space.lg)) {
                SectionTitle("Tools")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    AssistChip(onClick = { showAddStock = true }, label = { Text("Add stock") }, leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) })
                    AssistChip(onClick = onCopilot, label = { Text("Copilot") }, leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) })
                }
                DASHBOARD_GROUPS.forEach { group ->
                    Text(
                        group.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.sm),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        group.actions.forEach { action ->
                            AssistChip(
                                onClick = { onOpen(action.route) },
                                label = { Text(action.label) },
                                leadingIcon = { Icon(action.icon, contentDescription = null) },
                            )
                        }
                    }
                }
            }
        }
        item {
            TumbilCard(Modifier.padding(horizontal = Space.lg)) {
                Text(
                    "Last 7 days",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(Modifier.padding(top = Space.xs)) {
                    WeekStat("Sold", "${weekSold.size}", Modifier.weight(1f))
                    WeekStat(
                        "Profit",
                        weekProfit.aud(),
                        Modifier.weight(1f),
                        MaterialTheme.tumbilColors().success,
                    )
                    WeekStat("Active jobs", "$activeJobs", Modifier.weight(1f))
                }
            }
        }

        item {
            val total = kpis.funnel.values.sum()
            TumbilCard(Modifier.padding(horizontal = Space.lg), onClick = { onOpen(Routes.JOBS) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pipeline", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "$total jobs",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val busiest = (kpis.funnel.values.maxOrNull() ?: 0).coerceAtLeast(1)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = Space.sm).height(64.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(Space.xxs),
                ) {
                    JobStage.entries.forEach { stage ->
                        val count = kpis.funnel[stage] ?: 0
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "$count",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height((4 + 28 * count / busiest).dp)
                                    .background(
                                        if (count > 0) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                        } else {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                        },
                                        RoundedCornerShape(2.dp),
                                    ),
                            )
                            Text(
                                stage.label.take(3).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(Modifier.padding(horizontal = Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    KpiTile("Stock value", kpis.stockValue.aud(), hint = "${kpis.activeStock} items", modifier = Modifier.weight(1f))
                    KpiTile(
                        "Profit this month",
                        kpis.profitThisMonth.aud(),
                        hint = "${kpis.soldThisMonth} sold",
                        accent = MaterialTheme.tumbilColors().success,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    KpiTile(
                        "In the workshop",
                        "${kpis.activeJobs}",
                        hint = "jobs active",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpen(Routes.JOBS) },
                    )
                    KpiTile(
                        "Low parts",
                        "${kpis.lowParts}",
                        hint = "reorder soon",
                        accent = MaterialTheme.tumbilColors().warning,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpen(Routes.PARTS) },
                    )
                }
            }
        }

        item {
            TumbilCard(Modifier.padding(horizontal = Space.lg)) {
                Text("Money in play", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.padding(top = Space.xs)) {
                    WeekStat("Balance on deals", balanceOnDeals.aud(), Modifier.weight(1f))
                    WeekStat(
                        "Unpaid invoices",
                        unpaidInvoices.aud(),
                        Modifier.weight(1f),
                        MaterialTheme.tumbilColors().warning,
                    )
                }
            }
        }

        if (reminders.isNotEmpty()) {
            item {
                TumbilCard(Modifier.padding(horizontal = Space.lg)) {
                    SectionTitle("Reminders")
                    reminders.take(4).forEach { reminder -> ReminderRow(reminder) }
                }
            }
        }

        item {
            val attention = proposals.size + nudges.size
            TumbilCard(Modifier.padding(horizontal = Space.lg)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("What needs you", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    if (attention > 0) {
                        StatusPill("$attention", MaterialTheme.tumbilColors().accent)
                    }
                }
                if (proposals.isNotEmpty()) {
                    ActionRow(
                        "Agent actions waiting",
                        "${proposals.size} proposal${if (proposals.size == 1) "" else "s"} to review",
                        "Review",
                        onAction = onCopilot,
                    )
                }
                val shownNudges = if (showAllAttention) nudges else nudges.take(3)
                shownNudges.forEach { nudge ->
                    ActionRow(nudge.title, nudge.detail, "Open") { onOpen(nudgeRoute(nudge.kind)) }
                }
                if (nudges.size > 3) {
                    TextButton(onClick = { showAllAttention = !showAllAttention }) {
                        Text(if (showAllAttention) "Show less" else "Show all ${nudges.size}")
                    }
                }
                HorizontalDivider(
                    Modifier.padding(vertical = Space.xs),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                )
                brief.forEach { line ->
                    Text(
                        line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Space.xxs),
                    )
                }
                if (attention == 0 && brief.isEmpty()) {
                    Text(
                        "Nothing needs you right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (matches.isNotEmpty()) {
            item {
                TumbilCard(Modifier.padding(horizontal = Space.lg), onClick = { onOpen(Routes.SNIPER) }) {
                    SectionTitle("Sniper", action = "All", onAction = { onOpen(Routes.SNIPER) })
                    matches.forEach { match ->
                        Text(match.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${match.price?.aud() ?: "No price"} \u00b7 score ${match.score}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (recent.isNotEmpty()) {
            item {
                TumbilCard(Modifier.padding(horizontal = Space.lg)) {
                    SectionTitle("Recent stock", action = "All", onAction = { onOpen(Routes.JOBS) })
                    recent.forEach { item -> RecentRow(item) }
                }
            }
        }

        item {
            Column(Modifier.padding(horizontal = Space.lg)) { LearningSection(container) }
        }

    }
    }

    if (showAddStock) {
        AddStockDialog(
            onDismiss = { showAddStock = false },
            onAdd = { name, cost, category, salePrice, serial ->
                container.stock.add(
                    name = name,
                    purchaseCost = cost,
                    category = category,
                    salePrice = salePrice,
                    serial = serial,
                )
                showAddStock = false
            },
        )
    }
}

/** Greeting, date, level ring and streak. */
