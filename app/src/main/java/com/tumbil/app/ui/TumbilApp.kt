package com.tumbil.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.tumbil.core.model.ProposalStatus
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.AgentBar
import com.tumbil.app.ui.components.BottomDestination
import com.tumbil.app.ui.components.TumbilBottomBar
import com.tumbil.app.ui.screens.ConversationScreen
import com.tumbil.app.ui.screens.CopilotSheet
import com.tumbil.app.ui.screens.BookingsScreen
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
import com.tumbil.app.ui.screens.McpScreen
import com.tumbil.app.ui.screens.MoreScreen
import com.tumbil.app.ui.screens.PartsScreen
import com.tumbil.app.ui.screens.SettingsScreen
import com.tumbil.app.ui.screens.SniperScreen
import com.tumbil.app.ui.screens.StocktakeScreen
import com.tumbil.app.ui.screens.TodayScreen

/** Root composable: navigation, bottom bar and the Copilot sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TumbilApp(container: AppContainer) {
    val nav = rememberNavController()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    var copilotOpen by rememberSaveable { mutableStateOf(false) }
    var copilotSeed by rememberSaveable { mutableStateOf<String?>(null) }
    var paletteOpen by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val data by container.repositories.data.collectAsState()
    val xpSnackbar = remember { SnackbarHostState() }
    var seenEvents by remember { mutableStateOf(data.xpEvents.size) }

    LaunchedEffect(data.xpEvents.size) {
        val size = data.xpEvents.size
        if (size > seenEvents) {
            seenEvents = size
            val event = data.xpEvents.last()
            xpSnackbar.showSnackbar("+${event.type.xp} XP \u00b7 ${event.type.label}")
        }
    }
    val destinations = listOf(
        BottomDestination(Routes.TODAY, "Today", Icons.Outlined.WbSunny),
        BottomDestination(Routes.MARKETPLACE, "Market", Icons.Outlined.Storefront),
        BottomDestination(Routes.MORE, "More", Icons.Outlined.Menu),
    )
    val showAgentBar = route == Routes.TODAY || route == Routes.MORE

    Scaffold(
        snackbarHost = { SnackbarHost(xpSnackbar) },
        topBar = {
            if (showAgentBar) {
                AgentBar(
                    title = if (route == Routes.TODAY) "Today" else "More",
                    pendingProposals = data.proposals.count { it.status == ProposalStatus.PENDING },
                    onSpark = { copilotOpen = true },
                )
            }
        },
        bottomBar = {
            if (route in Routes.root) {
                TumbilBottomBar(
                    destinations = destinations,
                    currentRoute = route,
                    onNavigate = { target ->
                        nav.navigate(target) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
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
                    onOpen = { nav.navigate(it) },
                )
            }
            composable(Routes.JOBS) {
                JobsScreen(container, onOpenJob = { nav.navigate(Routes.job(it)) }, onBack = { nav.popBackStack() })
            }
            composable(Routes.DEALS) {
                DealsScreen(container, onOpenDeal = { nav.navigate(Routes.deal(it)) }, onBack = { nav.popBackStack() })
            }
            composable(Routes.MORE) {
                MoreScreen(
                    onOpen = { nav.navigate(it) },
                    onCopilot = { copilotOpen = true },
                    onCommand = { paletteOpen = true },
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
            composable(Routes.MCP) { McpScreen(container, onBack = { nav.popBackStack() }) }
            composable(Routes.BOOKINGS) { BookingsScreen(container, onBack = { nav.popBackStack() }) }
        }
    }

    if (paletteOpen) {
        CommandPalette(
            container = container,
            onDismiss = { paletteOpen = false },
            onNavigate = { nav.navigate(it) },
            onCopilot = { prompt ->
                paletteOpen = false
                copilotSeed = prompt
                copilotOpen = true
            },
        )
    }

    if (copilotOpen) {
        ModalBottomSheet(
            onDismissRequest = {
                copilotOpen = false
                copilotSeed = null
            },
            sheetState = sheetState,
        ) {
            CopilotSheet(container, initialPrompt = copilotSeed)
        }
    }
}
