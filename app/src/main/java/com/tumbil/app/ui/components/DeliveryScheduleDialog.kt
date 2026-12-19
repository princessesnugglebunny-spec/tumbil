package com.tumbil.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.tumbil.app.marketplace.CityTables
import com.tumbil.app.ui.theme.Space
import com.tumbil.core.model.DeliveryMethod
import com.tumbil.core.model.Money
import com.tumbil.core.rules.DeliveryFeeRules
import com.tumbil.core.rules.MarketplaceRules
import com.tumbil.core.rules.ParsedCity
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/**
 * Schedules a pickup or delivery.
 *
 * Collects the address, the time, the cost (with a distance-based estimate when
 * the address names a known city) and the two logistics flags.
 */
@Composable
fun DeliveryScheduleDialog(
    centreCity: ParsedCity?,
    onDismiss: () -> Unit,
    onSchedule: (
        method: DeliveryMethod,
        address: String?,
        scheduledAt: Instant?,
        cost: Money,
        stairs: Boolean,
        removeOldUnit: Boolean,
    ) -> Unit,
) {
    val context = LocalContext.current
    val cityIndex = remember { CityTables.load(context) }
    var method by remember { mutableStateOf(DeliveryMethod.DELIVERY) }
    var address by rememberSaveable { mutableStateOf("") }
    var whenText by rememberSaveable { mutableStateOf("") }
    var cost by rememberSaveable { mutableStateOf("") }
    var stairs by rememberSaveable { mutableStateOf(false) }
    var removeOldUnit by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val city = remember(address) { cityOf(address) }
    val distance = remember(city, centreCity, cityIndex) {
        val from = centreCity?.let { cityIndex.points[it.key()] }
        val to = city?.let { cityIndex.points[it.key()] }
        if (from != null && to != null) MarketplaceRules.distanceKm(from, to) else null
    }
    val quote = remember(distance, stairs) {
        distance?.let { DeliveryFeeRules.quote(it, stairFlights = if (stairs) 1 else 0) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule handover") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    DeliveryMethod.entries.forEach { option ->
                        FilterChip(
                            selected = method == option,
                            onClick = { method = option },
                            label = { Text(option.label) },
                        )
                    }
                }
                if (method == DeliveryMethod.DELIVERY) {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Address") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (quote != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Estimate ${quote.fee.aud()} (${quote.reason})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { cost = quote.fee.plain() }) { Text("Use") }
                        }
                    } else if (centreCity == null) {
                        Text(
                            "Set your centre city in Settings to estimate the fee.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                OutlinedTextField(
                    value = whenText,
                    onValueChange = { whenText = it },
                    label = { Text("When (optional, 2026-12-19 14:00)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cost,
                    onValueChange = { cost = it },
                    label = { Text("Cost (A$)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Upstairs", modifier = Modifier.weight(1f))
                    Switch(checked = stairs, onCheckedChange = { stairs = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Remove old unit", modifier = Modifier.weight(1f))
                    Switch(checked = removeOldUnit, onCheckedChange = { removeOldUnit = it })
                }
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val scheduled = parseWhen(whenText)
                if (whenText.isNotBlank() && scheduled == null) {
                    error = "Use yyyy-MM-dd HH:mm"
                } else {
                    onSchedule(
                        method,
                        address.trim().ifBlank { null },
                        scheduled,
                        Money.parse(cost) ?: Money.ZERO,
                        stairs,
                        removeOldUnit,
                    )
                }
            }) { Text("Schedule") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/** Parses "2026-12-19 14:00" in the device time zone, or null. */
private fun parseWhen(text: String): Instant? {
    if (text.isBlank()) return null
    return runCatching {
        LocalDateTime.parse(text.trim().replace(' ', 'T'))
            .toInstant(TimeZone.currentSystemDefault())
    }.getOrNull()
}

/** Last "City, ST" part of an address, if any. */
private fun cityOf(address: String): ParsedCity? {
    val parts = address.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.size >= 2) {
        MarketplaceRules.parseCity("${parts[parts.size - 2]}, ${parts.last()}")?.let { return it }
    }
    return MarketplaceRules.parseCity(address)
}
