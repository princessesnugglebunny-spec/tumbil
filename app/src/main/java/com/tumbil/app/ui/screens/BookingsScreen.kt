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
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.DeliveryStatus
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
    Column(Modifier.fillMaxSize()) {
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
    }
}
