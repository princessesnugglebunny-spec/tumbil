package com.tumbil.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.Routes
import com.tumbil.app.ui.components.ActionRow
import com.tumbil.app.ui.components.AddStockDialog
import com.tumbil.app.ui.components.KpiTile
import com.tumbil.app.ui.components.MoneyText
import com.tumbil.app.ui.components.ProgressRing
import com.tumbil.app.ui.components.SectionTitle
import com.tumbil.app.ui.components.StatusPill
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.BrandColors
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.agent.BriefInputs
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.ReminderKind
import com.tumbil.core.model.ProposalStatus
import com.tumbil.core.rules.ReminderRules
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Home: the brief, the numbers, and what needs the operator next. */
@Composable
fun TodayScreen(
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
    val gamify = remember(data) { container.gamify.state() }
    val level = remember(data) { container.gamify.level() }
    val recent = data.stock.sortedByDescending { it.createdAt }.take(3)
    val reminders = remember(data) {
        ReminderRules.due(
            now = container.clock.now(),
            followUps = data.followUps,
            deliveries = data.deliveries,
            warranties = data.warranties,
        )
    }
    var showAddStock by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        greeting(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("Today", style = MaterialTheme.typography.displaySmall)
                    Text(
                        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale("en", "AU"))),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ProgressRing(
                    progress = level.progress.toFloat(),
                    size = 56.dp,
                    label = "L${level.level}",
                )
            }
            Spacer(Modifier.height(Space.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                StatusPill("${gamify.streakDays}-day streak", BrandColors.Warning)
                StatusPill("${gamify.xp} XP", BrandColors.Petrol)
                if (gamify.badges.isNotEmpty()) {
                    StatusPill("${gamify.badges.size} badges", BrandColors.Oxide)
                }
            }
        }

        item {
            TumbilCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = BrandColors.Oxide)
                    Text(
                        " Your brief",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Spacer(Modifier.height(Space.sm))
                brief.forEach { line ->
                    Text(
                        "\u2022 $line",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                KpiTile(
                    label = "Stock value",
                    value = kpis.stockValue.aud(),
                    hint = "${kpis.activeStock} items",
                    modifier = Modifier.weight(1f),
                )
                KpiTile(
                    label = "Profit this month",
                    value = kpis.profitThisMonth.aud(),
                    hint = "${kpis.soldThisMonth} sold",
                    accent = BrandColors.Success,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                KpiTile(
                    label = "In the workshop",
                    value = "${kpis.activeJobs}",
                    hint = "jobs active",
                    modifier = Modifier.weight(1f),
                    onClick = { onOpen(Routes.JOBS) },
                )
                KpiTile(
                    label = "Low parts",
                    value = "${kpis.lowParts}",
                    hint = "reorder soon",
                    accent = BrandColors.Warning,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpen(Routes.PARTS) },
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                AssistChip(onClick = { showAddStock = true }, label = { Text("Add stock") }, leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) })
                AssistChip(onClick = onCopilot, label = { Text("Copilot") }, leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) })
                AssistChip(onClick = { onOpen(Routes.MARKETPLACE) }, label = { Text("Browse") }, leadingIcon = { Icon(Icons.Outlined.Storefront, contentDescription = null) })
            }
        }

        if (proposals.isNotEmpty() || followUps.isNotEmpty() || deposits.isNotEmpty() || deliveries.isNotEmpty()) {
            item {
                TumbilCard {
                    SectionTitle("Needs you")
                    if (proposals.isNotEmpty()) {
                        ActionRow(
                            title = "Agent actions waiting",
                            subtitle = "${proposals.size} proposal${if (proposals.size == 1) "" else "s"} to review",
                            actionLabel = "Review",
                            onAction = onCopilot,
                        )
                    }
                    followUps.take(2).forEach { followUp ->
                        ActionRow(
                            title = followUp.detail,
                            subtitle = "Inbox",
                            actionLabel = "Open",
                            onAction = { onOpen(Routes.INBOX) },
                        )
                    }
                    if (deposits.isNotEmpty()) {
                        ActionRow(
                            title = "Deals ready to move",
                            subtitle = "${deposits.size} with a deposit or reservation",
                            actionLabel = "Open",
                            onAction = { onOpen(Routes.DEALS) },
                        )
                    }
                    if (deliveries.isNotEmpty()) {
                        ActionRow(
                            title = "Deliveries scheduled",
                            subtitle = "${deliveries.size} upcoming handover${if (deliveries.size == 1) "" else "s"}",
                            actionLabel = "Open",
                            onAction = { onOpen(Routes.DEALS) },
                        )
                    }
                }
            }
        }

        if (reminders.isNotEmpty()) {
            item {
                TumbilCard {
                    SectionTitle("Reminders")
                    reminders.take(4).forEach { reminder ->
                        Row(Modifier.fillMaxWidth().padding(vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(reminder.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    reminder.detail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(reminder.kind.label, if (reminder.kind == ReminderKind.WARRANTY) BrandColors.Warning else BrandColors.Petrol)
                        }
                    }
                }
            }
        }

        if (matches.isNotEmpty()) {
            item {
                TumbilCard(onClick = { onOpen(Routes.SNIPER) }) {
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
                TumbilCard {
                    SectionTitle("Recent stock", action = "All", onAction = { onOpen(Routes.JOBS) })
                    recent.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = Space.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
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
                }
            }
        }

        item {
            TumbilCard {
                SectionTitle("Today's quests", action = "Progress", onAction = { onOpen(Routes.GAMIFY) })
                gamify.quests.forEach { quest ->
                    Text(quest.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (quest.progress.toFloat() / quest.target).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "${quest.progress}/${quest.target} \u00b7 ${quest.xp} XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Space.sm))
                }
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

/** Time-of-day greeting. */
private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Late one"
}
