package com.tumbil.app.ui.screens

import com.tumbil.app.ui.format.TumbilDates
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlin.time.Duration.Companion.days
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.EmptyState
import com.tumbil.app.ui.components.Stamp
import com.tumbil.app.ui.components.DeliveryScheduleDialog
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.Money
import com.tumbil.core.rules.BookingRules

/** Upcoming handovers and follow-ups for the next fortnight. */
@Composable
fun BookingsScreen(container: AppContainer) {
    val data by container.repositories.data.collectAsState()
    val bookings = BookingRules.upcoming(
        now = container.clock.now(),
        deliveries = data.deliveries,
        followUps = data.followUps,
    )
    val route = data.deliveries
        .filter { it.status == DeliveryStatus.SCHEDULED }
        .mapNotNull { delivery -> delivery.scheduledAt?.let { at -> at to delivery } }
        .sortedBy { it.first }
        .groupBy { (at, _) -> at.toString().take(10) }
    var showNew by remember { mutableStateOf(false) }
    var pickingDeal by remember { mutableStateOf(false) }
    var deliveryFor by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Space.lg, vertical = Space.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${bookings.size} upcoming",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { pickingDeal = true }) { Text("New handover") }
            TextButton(onClick = { showNew = true }) { Text("New follow-up") }
        }
        if (bookings.isEmpty()) {
            EmptyState(
                title = "Nothing booked",
                body = "Schedule a pickup or add a follow-up and it lands here.",
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                if (route.isNotEmpty()) {
                    item {
                        TumbilCard {
                            Text("Route", style = MaterialTheme.typography.titleMedium)
                            route.forEach { (day, entries) ->
                                Row(
                                    Modifier.padding(top = Space.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        day,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        entries.fold(Money.ZERO) { sum, entry -> sum + entry.second.cost }.aud(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                entries.forEach { (at, delivery) ->
                                    Text(
                                        "${at.toString().substringAfter('T').take(5)} \u00b7 ${delivery.method.label}",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        delivery.address ?: "No address",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                items(bookings) { booking ->
                    TumbilCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(booking.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    booking.detail,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    TumbilDates.date(booking.at),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Stamp(booking.kind.label, rotate = 0f)
                            }
                        }
                    }
                }
            }
        }
        if (pickingDeal) {
            val openDeals = data.deals.filter {
                it.stage != DealStage.SOLD && it.stage != DealStage.LOST
            }
            AlertDialog(
                onDismissRequest = { pickingDeal = false },
                title = { Text("Book a handover") },
                text = {
                    Column {
                        if (openDeals.isEmpty()) {
                            Text("No open deals - open one from Deals first.")
                        }
                        openDeals.forEach { deal ->
                            TextButton(onClick = {
                                deliveryFor = deal.id
                                pickingDeal = false
                            }) { Text("${deal.buyerName} \u00b7 ${deal.stage.label}") }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { pickingDeal = false }) { Text("Cancel") }
                },
            )
        }

        val dealId = deliveryFor
        if (dealId != null) {
            DeliveryScheduleDialog(
                centreCity = data.centerCity,
                onDismiss = { deliveryFor = null },
                onSchedule = { method, address, scheduledAt, cost, stairs, removeOldUnit ->
                    container.deals.scheduleDelivery(
                        dealId,
                        method,
                        address,
                        scheduledAt,
                        cost,
                        stairs,
                        removeOldUnit,
                    )
                    deliveryFor = null
                },
            )
        }

        if (showNew) {
            var title by rememberSaveable { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showNew = false },
                title = { Text("New follow-up") },
                text = {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Task") },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    TextButton(enabled = title.isNotBlank(), onClick = {
                        container.deals.addFollowUp(title.trim(), container.clock.now() + 1.days)
                        showNew = false
                    }) { Text("Add") }
                },
                dismissButton = {
                    TextButton(onClick = { showNew = false }) { Text("Cancel") }
                },
            )
        }
    }
}
