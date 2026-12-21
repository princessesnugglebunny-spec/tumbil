package com.tumbil.app.ui

/** Every navigation destination in the app. */
object Routes {
    const val DASHBOARD = "dashboard"
    const val MARKETPLACE = "marketplace"
    const val JOBS = "jobs"
    const val DEALS = "deals"
    const val JOB = "job/{jobId}"
    const val DEAL = "deal/{dealId}"
    const val INBOX = "inbox"
    const val CONVERSATION = "conversation/{conversationId}"
    const val INVOICES = "invoices"
    const val INVOICE = "invoice/{invoiceId}"
    const val PARTS = "parts"
    const val STOCKTAKE = "stocktake"
    const val CUSTOMERS = "customers"
    const val SNIPER = "sniper"
    const val KNOWLEDGE = "knowledge"
    const val SETTINGS = "settings"
    const val MCP = "mcp"
    const val BOOKINGS = "bookings"
    const val RESEARCH = "research"
    const val LICENSES = "licenses"
    const val COPILOT = "copilot"

    /** Route for one job detail. */
    fun job(id: String) = "job/$id"

    /** Route for one deal detail. */
    fun deal(id: String) = "deal/$id"

    /** Route for one conversation. */
    fun conversation(id: String) = "conversation/$id"

    /** Route for one invoice detail. */
    fun invoice(id: String) = "invoice/$id"

    /** Root destinations that show the bottom bar. */
    val root: Set<String> = setOf(DASHBOARD, MARKETPLACE)

    /** Human title for [route], used by the global agent bar. */
    fun title(route: String?): String = when (route) {
        DASHBOARD -> "Dashboard"
        MARKETPLACE -> "Marketplace"
        JOBS -> "Jobs"
        DEALS -> "Deals"
        INBOX -> "Inbox"
        INVOICES -> "Invoices"
        PARTS -> "Parts"
        STOCKTAKE -> "Stocktake"
        CUSTOMERS -> "Customers"
        SNIPER -> "Sniper"
        KNOWLEDGE -> "Knowledge"
        SETTINGS -> "Settings"
        MCP -> "MCP tools"
        BOOKINGS -> "Bookings"
        RESEARCH -> "Research"
        LICENSES -> "Licences"
        JOB -> "Job"
        DEAL -> "Deal"
        CONVERSATION -> "Conversation"
        INVOICE -> "Invoice"
        else -> "Tumbil"
    }
}
