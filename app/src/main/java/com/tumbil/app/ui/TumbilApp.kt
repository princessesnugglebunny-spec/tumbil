package com.tumbil.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.tumbil.core.model.ProposalStatus
import com.tumbil.core.rules.DeepLinkKind
import com.tumbil.core.weather.SkyRules
import com.tumbil.core.weather.WeatherCondition
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tumbil.app.AppContainer
import com.tumbil.app.ui.components.AgentBar
import com.tumbil.app.ui.components.LiveBackground
import com.tumbil.app.ui.components.BottomDestination
import com.tumbil.app.ui.components.TumbilBottomBar
import com.tumbil.app.ui.screens.ConversationScreen
import com.tumbil.app.ui.screens.CopilotSheet
import com.tumbil.app.ui.screens.BookingsScreen
import com.tumbil.app.ui.screens.CustomersScreen
import com.tumbil.app.ui.screens.DealDetailScreen
import com.tumbil.app.ui.screens.DealsScreen
import com.tumbil.app.ui.screens.InboxScreen
import com.tumbil.app.ui.screens.InvoiceDetailScreen
import com.tumbil.app.ui.screens.InvoicesScreen
import com.tumbil.app.ui.screens.JobDetailScreen
import com.tumbil.app.ui.screens.JobsScreen
import com.tumbil.app.ui.screens.KnowledgeScreen
import com.tumbil.app.ui.screens.LicensesScreen
import com.tumbil.app.ui.screens.MarketplaceScreen
import com.tumbil.app.ui.screens.McpScreen
import com.tumbil.app.ui.screens.PartsScreen
import com.tumbil.app.ui.screens.SettingsScreen
import com.tumbil.app.ui.screens.ResearchScreen
import com.tumbil.app.ui.screens.SniperScreen
import com.tumbil.app.ui.screens.StocktakeScreen
import com.tumbil.app.ui.screens.DashboardScreen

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
    val liveBackground by container.deviceSettings.liveBackgroundEnabled.collectAsState()
    val weather by container.weather.reading.collectAsState()
    LaunchedEffect(route, liveBackground, data.centerCity) {
        if (route == Routes.DASHBOARD && liveBackground) {
            container.weather.refresh(data.centerCity)
        }
    }
    val sky = SkyRules.sceneFor(
        condition = weather?.condition ?: WeatherCondition.CLEAR,
        hour = java.time.LocalTime.now().hour,
    )
    val destinations = listOf(
        BottomDestination(Routes.DASHBOARD, "Dashboard", Icons.Outlined.SpaceDashboard),
        BottomDestination(Routes.MARKETPLACE, "Market", Icons.Outlined.Storefront),
    )
    val barTitle = container.agentBarTitle
    val pendingLink = container.deepLinkIntent.pending
    LaunchedEffect(pendingLink, data) {
        val link = container.deepLinkIntent.consume() ?: return@LaunchedEffect
        val target = when (link.kind) {
            DeepLinkKind.DEAL -> Routes.deal(link.id)
            DeepLinkKind.JOB -> Routes.job(link.id)
            DeepLinkKind.INVOICE -> Routes.invoice(link.id)
            DeepLinkKind.STOCK -> data.jobs.firstOrNull { it.stockItemId == link.id }?.let { Routes.job(it.id) }
            DeepLinkKind.ROUTE -> routeFor(link.id)
        }
        if (target != null) nav.navigate(target)
    }

    /** Screens a `tumbil://route/<key>` link may open. */
    fun routeFor(key: String): String? = when (key.lowercase()) {
        "dashboard" -> Routes.DASHBOARD
        "marketplace" -> Routes.MARKETPLACE
        "jobs" -> Routes.JOBS
        "inbox" -> Routes.INBOX
        "sniper" -> Routes.SNIPER
        "knowledge" -> Routes.KNOWLEDGE
        "settings" -> Routes.SETTINGS
        else -> null
    }

    Scaffold(
        topBar = {
            AgentBar(
                title = barTitle.title ?: Routes.title(route),
                subtitle = barTitle.subtitle,
                pendingProposals = data.proposals.count { it.status == ProposalStatus.PENDING },
                onSpark = { copilotOpen = true },
                onSearch = { paletteOpen = true },
                onBack = if (route in Routes.root) null else ({ nav.popBackStack() }),
            )
        },
        bottomBar = {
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
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (liveBackground) {
                LiveBackground(scene = sky, modifier = Modifier.matchParentSize())
            }
            NavHost(
                navController = nav,
                startDestination = Routes.DASHBOARD,
                modifier = Modifier.fillMaxSize(),
            ) {
            composable(Routes.DASHBOARD) {
                DashboardScreen(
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
                    onLeave = {
                        if (!nav.popBackStack(Routes.DASHBOARD, inclusive = false)) {
                            nav.navigate(Routes.DASHBOARD)
                        }
                    },
                )
            }
            composable(Routes.JOBS) {
                JobsScreen(container, onOpenJob = { nav.navigate(Routes.job(it)) })
            }
            composable(Routes.DEALS) {
                DealsScreen(container, onOpenDeal = { nav.navigate(Routes.deal(it)) })
            }
            composable(
                Routes.JOB,
                arguments = listOf(navArgument("jobId") { type = NavType.StringType }),
            ) { entry ->
                JobDetailScreen(
                    container = container,
                    jobId = entry.arguments?.getString("jobId").orEmpty(),
                    onDeleted = { nav.popBackStack() },
                    onResearch = { nav.navigate(Routes.RESEARCH) },
                )
            }
            composable(
                Routes.DEAL,
                arguments = listOf(navArgument("dealId") { type = NavType.StringType }),
            ) { entry ->
                DealDetailScreen(
                    container = container,
                    dealId = entry.arguments?.getString("dealId").orEmpty(),
                    onOpenJob = { nav.navigate(Routes.job(it)) },
                    onDeleted = { nav.popBackStack() },
                )
            }
            composable(Routes.INBOX) {
                InboxScreen(
                    container = container,
                    onOpenConversation = { nav.navigate(Routes.conversation(it)) },
                )
            }
            composable(
                Routes.CONVERSATION,
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType }),
            ) { entry ->
                ConversationScreen(
                    container = container,
                    conversationId = entry.arguments?.getString("conversationId").orEmpty(),
                    onDeleted = { nav.popBackStack() },
                )
            }
            composable(Routes.INVOICES) {
                InvoicesScreen(
                    container = container,
                    onOpenInvoice = { nav.navigate(Routes.invoice(it)) },
                )
            }
            composable(
                Routes.INVOICE,
                arguments = listOf(navArgument("invoiceId") { type = NavType.StringType }),
            ) { entry ->
                InvoiceDetailScreen(
                    container = container,
                    invoiceId = entry.arguments?.getString("invoiceId").orEmpty(),
                    onDeleted = { nav.popBackStack() },
                )
            }
            composable(Routes.PARTS) { PartsScreen(container) }
            composable(Routes.STOCKTAKE) { StocktakeScreen(container) }
            composable(Routes.CUSTOMERS) { CustomersScreen(container) }
            composable(Routes.KNOWLEDGE) { KnowledgeScreen(container) }
            composable(Routes.SNIPER) {
                SniperScreen(
                    container = container,
                    onScan = {
                        nav.navigate(Routes.MARKETPLACE) {
                            popUpTo(Routes.DASHBOARD)
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(Routes.SETTINGS) { SettingsScreen(container, onOpen = { nav.navigate(it) }) }
            composable(Routes.MCP) { McpScreen(container) }
            composable(Routes.BOOKINGS) { BookingsScreen(container) }
            composable(Routes.RESEARCH) { ResearchScreen(container) }
            composable(Routes.LICENSES) { LicensesScreen() }
            }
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
