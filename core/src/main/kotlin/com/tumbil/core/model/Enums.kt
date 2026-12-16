package com.tumbil.core.model

/** The whiteware categories Tumbil understands. */
enum class ApplianceCategory(val label: String) {
    FRIDGE("fridge"),
    WASHER("washer"),
    OVEN("oven"),
    DISHWASHER("dishwasher"),
    DRYER("dryer"),
    FREEZER("freezer"),
    GENERIC("generic");

    companion object {
        /** Resolves a free-text category label, falling back to [GENERIC]. */
        fun fromLabel(label: String): ApplianceCategory =
            entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) } ?: GENERIC
    }
}

/** Lifecycle of a piece of stock. */
enum class StockStatus(val label: String) {
    IN_STOCK("in stock"),
    LISTED("listed"),
    RESERVED("reserved"),
    SOLD("sold"),
    WRITTEN_OFF("written off"),
}

/** Ordered refurbishment stages for a job. */
enum class JobStage(val label: String) {
    RECEIVED("Received"),
    DIAGNOSING("Diagnosing"),
    PARTS_ORDERED("Parts Ordered"),
    REPAIR("Repair"),
    POLISH("Polish"),
    PHOTO_QA("Photo QA"),
    LISTED("Listed"),
    SOLD("Sold"),
}

/** State of one checklist line. */
enum class ChecklistStatus(val label: String) {
    PENDING("pending"),
    PASS("pass"),
    FIX("fix"),
    SKIP("skip"),
}

/** Procurement state of a needed part. */
enum class PartStatus(val label: String) {
    NEEDED("needed"),
    ORDERED("ordered"),
    RECEIVED("received"),
    FITTED("fitted"),
}

/** Buyer pipeline stages for a deal. */
enum class DealStage(val label: String) {
    ENQUIRY("Enquiry"),
    NEGOTIATING("Negotiating"),
    DEPOSIT("Deposit"),
    RESERVED("Reserved"),
    SOLD("Sold"),
    LOST("Lost"),
}

/** The five required photo slots for the listing QA gate. */
enum class PhotoSlot(val label: String) {
    FRONT("front"),
    LABEL("label"),
    INTERIOR("interior"),
    CONTROLS("controls"),
    DAMAGE("damage"),
}

/** State of an inbox conversation. */
enum class ConversationStatus(val label: String) {
    OPEN("open"),
    WAITING_CUSTOMER("waiting on customer"),
    WAITING_STAFF("waiting on staff"),
    CLOSED("closed"),
}

/** Direction of a message in a conversation. */
enum class MessageDirection { INBOUND, OUTBOUND }

/** How a deal is handed over. */
enum class DeliveryMethod(val label: String) {
    PICKUP("pickup"),
    DELIVERY("delivery"),
}

/** State of a scheduled handover. */
enum class DeliveryStatus(val label: String) {
    SCHEDULED("scheduled"),
    OUT("out for delivery"),
    DELIVERED("delivered"),
    FAILED("failed"),
}

/** State of a warranty record. */
enum class WarrantyStatus(val label: String) {
    ACTIVE("active"),
    CLAIMED("claimed"),
    EXPIRED("expired"),
}

/** State of a GST invoice. */
enum class InvoiceStatus(val label: String) {
    DRAFT("draft"),
    ISSUED("issued"),
    PAID("paid"),
    VOID("void"),
}

/** Review state of an agent-proposed action. */
enum class ProposalStatus(val label: String) {
    PENDING("pending"),
    APPROVED("approved"),
    REJECTED("rejected"),
    EXECUTED("executed"),
    FAILED("failed"),
}

/** Intent recognised in a buyer or owner message. */
enum class AgentIntent(val label: String) {
    PRICE("price"),
    DELIVERY("delivery"),
    PICKUP("pickup"),
    WARRANTY("warranty"),
    AVAILABILITY("availability"),
    GENERAL("general"),
}

/** Role of an agent conversation message. */
enum class AgentRole { USER, ASSISTANT, TOOL, SYSTEM }

/** Gamification sources and their XP value. */
enum class XpEventType(val xp: Int, val label: String) {
    STOCK_ADDED(10, "Stock added"),
    JOB_STAGE(5, "Job advanced"),
    CHECKLIST_ITEM(2, "Checklist item cleared"),
    PHOTO_QA_PASSED(15, "Photo QA passed"),
    LISTING_CREATED(10, "Listing drafted"),
    DEAL_CREATED(5, "Deal opened"),
    DEPOSIT_RECORDED(10, "Deposit taken"),
    SALE_COMPLETED(25, "Sale completed"),
    INVOICE_ISSUED(10, "Invoice issued"),
    SNIPER_MATCH(3, "Sniper match"),
    AGENT_APPROVAL(2, "Agent action approved"),
    ONBOARDING_COMPLETED(20, "First run completed"),
}

/** Cadence of a gamification quest. */
enum class QuestPeriod { DAILY, WEEKLY }
