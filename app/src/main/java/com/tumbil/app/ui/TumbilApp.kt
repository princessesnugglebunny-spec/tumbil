package com.tumbil.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.screens.ConversationScreen
import com.tumbil.app.ui.screens.CopilotSheet
import com.tumbil.app.ui.screens.CustomersScreen
import com.tumbil.app.ui.screens.DealDetailScreen
import com.tumbil.app.ui.screens.DealsScreen
import com.tumbil.app.ui.screens.GamifyScreen
import com.tumbil.app.ui.screens.InboxScreen
import com.tumbil.app.ui.screens.InvoiceDetailScreen
import com.tumbil.app.ui.screens.InvoicesScreen
import com.tumbil.app.ui.screens.JobDetailScreen
import com.tumbil.app.ui.screens.JobsScreen
import com.tumbil.app.ui.screens.KnowledgeScreen
import com.tumbil.app.ui.screens.MarketplaceScreen
import com.tumbil.app.ui.screens.MoreScreen
import com.tumbil.app.ui.screens.PartsScreen
import com.tumbil.app.ui.screens.SettingsScreen
import com.tumbil.app.ui.screens.SniperScreen
import com.tumbil.app.ui.screens.StocktakeScreen
import com.tumbil.app.ui.screens.TodayScreen

/** One bottom-bar destination. */
private data class Destination(val route: String, val label: String, val icon: ImageVector)

/** Root composable: navigation, bottom bar and the Copilot sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TumbilApp(container: AppContainer) {
    val nav = rememberNavController()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    var copilotOpen by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val destinations = listOf(
        Destination(Routes.TODAY, "Today", Icons.Outlined.WbSunny),
        Destination(Routes.MARKETPLACE, "Market", Icons.Outlined.Storefront),
        Destination(Routes.JOBS, "Jobs", Icons.Outlined.Build),
        Destination(Routes.DEALS, "Deals", Icons.Outlined.Handshake),
        Destination(Routes.MORE, "More", Icons.Outlined.Menu),
    )

    Scaffold(
        bottomBar = {
            if (route in Routes.root) {
                NavigationBar {
                    destinations.forEach { destination ->
                        NavigationBarItem(
                            selected = route == destination.route,
                            onClick = {
                                nav.navigate(destination.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(destination.icon, contentDescription = destination.label) },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.TODAY,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.TODAY) {
                TodayScreen(
                    container = container,
                    onOpen = { nav.navigate(it) },
                    onCopilot = { copilotOpen = true },
                )
            }
            composable(Routes.MARKETPLACE) {
                MarketplaceScreen(
                    container = container,
                    onCopilot = { copilotOpen = true },
                    onOpenInbox = { nav.navigate(Routes.INBOX) },
                )
            }
            composable(Routes.JOBS) {
                JobsScreen(container, onOpenJob = { nav.navigate(Routes.job(it)) })
            }
            composable(Routes.DEALS) {
                DealsScreen(container, onOpenDeal = { nav.navigate(Routes.deal(it)) })
            }
            composable(Routes.MORE) {
                MoreScreen(
                    onOpen = { nav.navigate(it) },
                    onCopilot = { copilotOpen = true },
                )
            }
            composable(
                Routes.JOB,
                arguments = listOf(navArgument("jobId") { type = NavType.StringType }),
            ) { entry ->
                JobDetailScreen(
                    container = container,
                    jobId = entry.arguments?.getString("jobId").orEmpty(),
                    onBack = { nav.popBackStack() },
                    onCopilot = { copilotOpen = true },
                )
            }
            composable(
                Routes.DEAL,
                arguments = listOf(navArgument("dealId") { type = NavType.StringType }),
            ) { entry ->
                DealDetailScreen(
                    container = container,
                    dealId = entry.arguments?.getString("dealId").orEmpty(),
                    onBack = { nav.popBackStack() },
                    onOpenJob = { nav.navigate(Routes.job(it)) },
                )
            }
            composable(Routes.INBOX) {
                InboxScreen(
                    container = container,
                    onOpenConversation = { nav.navigate(Routes.conversation(it)) },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(
                Routes.CONVERSATION,
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType }),
            ) { entry ->
                ConversationScreen(
                    container = container,
                    conversationId = entry.arguments?.getString("conversationId").orEmpty(),
                    onBack = { nav.popBackStack() },
                )
            }
            composable(Routes.INVOICES) {
                InvoicesScreen(
                    container = container,
                    onOpenInvoice = { nav.navigate(Routes.invoice(it)) },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(
                Routes.INVOICE,
                arguments = listOf(navArgument("invoiceId") { type = NavType.StringType }),
            ) { entry ->
                InvoiceDetailScreen(
                    container = container,
                    invoiceId = entry.arguments?.getString("invoiceId").orEmpty(),
                    onBack = { nav.popBackStack() },
                )
            }
            composable(Routes.PARTS) { PartsScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.STOCKTAKE) { StocktakeScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.CUSTOMERS) { CustomersScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.KNOWLEDGE) { KnowledgeScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.SNIPER) {
                SniperScreen(
                    container = container,
                    onBack = { nav.popBackStack() },
                    onScan = { nav.navigate(Routes.MARKETPLACE) },
                )
            }
            composable(Routes.GAMIFY) { GamifyScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.SETTINGS) { SettingsScreen(container, onBack = { nav.popBackStack() }) }
        }
    }

    if (copilotOpen) {
        ModalBottomSheet(
            onDismissRequest = { copilotOpen = false },
            sheetState = sheetState,
        ) {
            CopilotSheet(container)
        }
    }
}
