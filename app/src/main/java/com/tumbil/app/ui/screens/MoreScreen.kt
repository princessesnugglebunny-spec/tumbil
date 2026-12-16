package com.tumbil.app.ui.screens

import com.tumbil.app.ui.components.LedgerScaffold

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.tumbil.app.ui.Routes
import com.tumbil.app.ui.components.TumbilCard
import com.tumbil.app.ui.theme.Space
/** One tile in the More hub. */
private data class MoreTile(val title: String, val subtitle: String, val route: String, val icon: ImageVector)

/** The hub for everything that is not on the bottom bar. */
@Composable
fun MoreScreen(
    onOpen: (String) -> Unit,
    onCopilot: () -> Unit,
    onCommand: () -> Unit,
) {
    val tiles = listOf(
        MoreTile("Jobs", "Refurb pipeline", Routes.JOBS, Icons.Outlined.Build),
        MoreTile("Deals", "Buyers and money", Routes.DEALS, Icons.Outlined.Handshake),
        MoreTile("Inbox", "Buyer threads", Routes.INBOX, Icons.Outlined.Inbox),
        MoreTile("Bookings", "Next 14 days", Routes.BOOKINGS, Icons.Outlined.Event),
        MoreTile("Invoices", "GST and BAS", Routes.INVOICES, Icons.Outlined.Receipt),
        MoreTile("Parts", "Catalogue", Routes.PARTS, Icons.Outlined.Inventory2),
        MoreTile("Stocktake", "Count the shelf", Routes.STOCKTAKE, Icons.Outlined.QrCodeScanner),
        MoreTile("Customers", "Leads and buyers", Routes.CUSTOMERS, Icons.Outlined.People),
        MoreTile("Sniper", "Saved searches", Routes.SNIPER, Icons.Outlined.Storefront),
        MoreTile("Knowledge", "Manuals and notes", Routes.KNOWLEDGE, Icons.Outlined.Book),
        MoreTile("Progress", "XP, quests, badges", Routes.GAMIFY, Icons.Outlined.EmojiEvents),
        MoreTile("MCP tools", "Agent extensions", Routes.MCP, Icons.Outlined.Extension),
        MoreTile("Settings", "Agent, backup, permissions", Routes.SETTINGS, Icons.Outlined.Settings),
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                TumbilCard(modifier = Modifier.weight(1f), onClick = onCommand) {
                    Icon(Icons.Outlined.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Command", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Find or run",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TumbilCard(modifier = Modifier.weight(1f), onClick = onCopilot) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Copilot", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Ask the agent",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            tiles.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    pair.forEach { tile ->
                        TumbilCard(modifier = Modifier.weight(1f), onClick = { onOpen(tile.route) }) {
                            Icon(tile.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(tile.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                tile.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
