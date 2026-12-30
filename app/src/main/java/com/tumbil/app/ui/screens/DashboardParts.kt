package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TicketCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.app.ui.theme.tumbilColors
import com.tumbil.core.model.KnowledgeItem
import com.tumbil.core.model.Money
import com.tumbil.core.model.Reminder
import com.tumbil.core.model.StockItem
import com.tumbil.core.rules.NudgeKind
import com.tumbil.app.ui.Routes
import com.tumbil.core.model.CatalogPart
import com.tumbil.core.model.Deal
import com.tumbil.core.model.Delivery
import com.tumbil.core.model.JobStage
import com.tumbil.core.rules.NudgeKind
import com.tumbil.core.service.DashboardService
import com.tumbil.core.service.InboxFollowUp
import com.tumbil.core.service.TumbilRepository
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

@Composable
internal fun TodayHeader(weatherLine: String? = null) {
    Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md)) {
        Text(greeting(), style = MaterialTheme.typography.headlineMedium)
        Text(
            LocalDate.now().format(DateTimeFormatter.ofPattern("EEE d MMM", Locale("en", "AU"))).uppercase() +
                (weatherLine?.let { " \u00b7 $it" } ?: ""),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The one thing to do next, on a ticket. */
@Composable
internal fun NextActionTicket(
    next: NextAction,
    modifier: Modifier = Modifier,
    onOpen: (String) -> Unit,
    onCopilot: () -> Unit,
) {
    TicketCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Stamp("next")
            Spacer(Modifier.weight(1f))
            Text(
                "LIVE LEDGER",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Space.md))
        Text(next.title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(Space.xs))
        Text(
            next.detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.md))
        Button(
            onClick = { if (next.copilot) onCopilot() else next.route?.let(onOpen) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(next.action) }
    }
}

/** One reminder line. */
@Composable
internal fun ReminderRow(reminder: Reminder) {
    Row(Modifier.fillMaxWidth().padding(vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(reminder.title, style = MaterialTheme.typography.titleMedium)
            Text(
                reminder.detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatusPill(
            reminder.kind.label,
            if (reminder.kind == ReminderKind.WARRANTY) MaterialTheme.tumbilColors().warning else MaterialTheme.tumbilColors().info,
        )
    }
}

/** One recent stock line. */
@Composable
internal fun RecentRow(item: StockItem) {
    Row(Modifier.fillMaxWidth().padding(vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium)
            Text(
                item.category.label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        MoneyText(item.salePrice ?: item.purchaseCost)
    }
}

/** Chooses the most useful next action from the current state. */
internal fun nextAction(
    data: BackupBundle,
    proposals: List<ActionProposal>,
    followUps: List<InboxFollowUp>,
    deposits: List<Deal>,
    deliveries: List<Delivery>,
    lowParts: List<CatalogPart>,
): NextAction {
    if (proposals.isNotEmpty()) {
        return NextAction(
            "Review ${proposals.size} agent action${if (proposals.size == 1) "" else "s"}",
            "Tumbil has proposals waiting for your stamp.",
            "Review",
            null,
            copilot = true,
        )
    }
    if (followUps.isNotEmpty()) {
        return NextAction(followUps.first().detail, "A buyer is waiting in the inbox.", "Open inbox", Routes.INBOX)
    }
    if (deposits.isNotEmpty()) {
        return NextAction(
            "Hand over ${deposits.first().buyerName}'s item",
            "Deposit taken \u2014 arrange pickup or delivery.",
            "Open deal",
            Routes.DEALS,
        )
    }
    if (deliveries.isNotEmpty()) {
        return NextAction(
            "Delivery scheduled",
            "${deliveries.size} handover${if (deliveries.size == 1) "" else "s"} coming up.",
            "Open deals",
            Routes.DEALS,
        )
    }
    val qaJob = data.jobs.firstOrNull { it.stage == JobStage.PHOTO_QA }
    val qaStock = qaJob?.let { job -> data.stock.firstOrNull { it.id == job.stockItemId } }
    if (qaJob != null && qaStock != null) {
        return NextAction(
            "List ${qaStock.name}",
            "Photo QA is done \u2014 generate the listing copy.",
            "Open job",
            Routes.job(qaJob.id),
        )
    }
    if (lowParts.isNotEmpty()) {
        return NextAction(
            "${lowParts.size} part${if (lowParts.size == 1) "" else "s"} low",
            "Reorder before the next repair.",
            "Open parts",
            Routes.PARTS,
        )
    }
    return NextAction(
        "Nothing urgent",
        "Add a piece of stock or browse Marketplace for the next flip.",
        "Browse Marketplace",
        Routes.MARKETPLACE,
    )
}

/** Time-of-day greeting. */
internal fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Late one"
}

/** Screen that answers a nudge. */
internal fun nudgeRoute(kind: NudgeKind): String = when (kind) {
    NudgeKind.HANDOVER, NudgeKind.WARRANTY_CLAIM -> Routes.DEALS
    NudgeKind.BUYER_WAITING -> Routes.INBOX
    NudgeKind.STALE_LISTING, NudgeKind.AGING_STOCK -> Routes.JOBS
    NudgeKind.LOW_PARTS -> Routes.PARTS
}

/** One destination on the dashboard. */
private data class DashboardAction(
    val label: String,
    val route: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

/** A titled group of destinations. */
private data class DashboardGroup(
    val label: String,
    val actions: List<DashboardAction>,
)

/** Every section that used to live in the More hub, grouped by what it is for. */
private val DASHBOARD_GROUPS = listOf(
    DashboardGroup(
        "Workshop",
        listOf(
            DashboardAction("Jobs", Routes.JOBS, Icons.Outlined.Build),
            DashboardAction("Parts", Routes.PARTS, Icons.Outlined.Inventory2),
            DashboardAction("Stocktake", Routes.STOCKTAKE, Icons.Outlined.QrCodeScanner),
        ),
    ),
    DashboardGroup(
        "Buyers",
        listOf(
            DashboardAction("Deals", Routes.DEALS, Icons.Outlined.Handshake),
            DashboardAction("Inbox", Routes.INBOX, Icons.Outlined.Inbox),
            DashboardAction("Customers", Routes.CUSTOMERS, Icons.Outlined.People),
            DashboardAction("Bookings", Routes.BOOKINGS, Icons.Outlined.Event),
        ),
    ),
    DashboardGroup(
        "Money",
        listOf(DashboardAction("Invoices", Routes.INVOICES, Icons.Outlined.Receipt)),
    ),
    DashboardGroup(
        "Market and setup",
        listOf(
            DashboardAction("Research", Routes.RESEARCH, Icons.Outlined.Public),
            DashboardAction("Sniper", Routes.SNIPER, Icons.Outlined.Storefront),
            DashboardAction("Knowledge", Routes.KNOWLEDGE, Icons.Outlined.Book),
            DashboardAction("MCP", Routes.MCP, Icons.Outlined.Extension),
            DashboardAction("Settings", Routes.SETTINGS, Icons.Outlined.Settings),
        ),
    ),
)

/** Three compact numbers for the week. */
@Composable
internal fun WeekStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    colour: Color = Color.Unspecified,
) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = colour, maxLines = 1)
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
