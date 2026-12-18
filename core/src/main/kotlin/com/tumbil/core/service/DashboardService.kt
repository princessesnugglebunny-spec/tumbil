package com.tumbil.core.service

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.DeliveryStatus
import com.tumbil.core.model.DealStage
import com.tumbil.core.model.JobStage
import com.tumbil.core.model.Money
import com.tumbil.core.model.ProposalStatus
import com.tumbil.core.model.StockStatus
import com.tumbil.core.rules.MoneyReview
import com.tumbil.core.rules.MoneyReviewRules
import com.tumbil.core.rules.SoldLine
import com.tumbil.core.support.TimeSource
import kotlin.time.Duration.Companion.days
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** One-screen business summary. */
data class DashboardKpis(
    val activeStock: Int,
    val stockValue: Money,
    val activeJobs: Int,
    val listedItems: Int,
    val soldThisMonth: Int,
    val profitThisMonth: Money,
    val agingStock: Int,
    val lowParts: Int,
    val openDeals: Int,
    val pendingDeliveries: Int,
    val unreadInbox: Int,
    val pendingProposals: Int,
    val funnel: Map<JobStage, Int>,
)

/** Aggregates stock, jobs, deals, inbox, catalogue and agent state. */
class DashboardService(
    private val stock: StockRepository,
    private val jobs: JobRepository,
    private val sales: SalesRepository,
    private val inbox: InboxRepository,
    private val catalog: CatalogRepository,
    private val agent: AgentRepository,
    private val deals: DealService,
    private val time: TimeSource,
) {

    /**
     * Computes the dashboard KPIs.
     *
     * [monthStart] and [monthEnd] bound "this month"; they default to the
     * current UTC calendar month.
     */
    fun kpis(monthStart: Instant? = null, monthEnd: Instant? = null): DashboardKpis {
        val now = time.now()
        val window = monthWindow(now)
        val start = monthStart ?: window.first
        val end = monthEnd ?: window.second
        val allStock = stock.all()
        val liveStock = allStock.filter { it.status != StockStatus.SOLD && it.status != StockStatus.WRITTEN_OFF }
        val allDeals = sales.deals()
        val sold = allDeals.filter { deal ->
            val at = deal.soldAt
            deal.stage == DealStage.SOLD && at != null && at >= start && at < end
        }
        return DashboardKpis(
            activeStock = liveStock.size,
            stockValue = liveStock.fold(Money.ZERO) { sum, item -> sum + item.purchaseCost },
            activeJobs = jobs.all().count { it.stage != JobStage.SOLD },
            listedItems = allStock.count { it.status == StockStatus.LISTED },
            soldThisMonth = sold.size,
            profitThisMonth = sold.fold(Money.ZERO) { sum, deal -> sum + deals.profit(deal.id).profit },
            agingStock = liveStock.count { it.createdAt < now - 30.days },
            lowParts = catalog.parts().count { it.isLowStock() },
            openDeals = allDeals.count { it.stage != DealStage.SOLD && it.stage != DealStage.LOST },
            pendingDeliveries = sales.deliveries()
                .count { it.status == DeliveryStatus.SCHEDULED || it.status == DeliveryStatus.OUT },
            unreadInbox = inbox.conversations().sumOf { it.unread },
            pendingProposals = agent.proposals().count { it.status == ProposalStatus.PENDING },
            funnel = JobStage.entries.associateWith { stage -> jobs.all().count { it.stage == stage } },
        )
    }

    /**
     * Profit, GST to set aside and dead stock for the last [days].
     *
     * Sold deals in the window are grouped by the category of the stock they
     * came from; dead stock is live stock older than 30 days.
     */
    fun moneyReview(days: Int = 7): MoneyReview {
        require(days > 0) { "Days must be positive" }
        val now = time.now()
        val from = now - days.days
        val lines = sales.deals()
            .filter { it.stage == DealStage.SOLD && it.soldAt != null && it.soldAt >= from && it.soldAt <= now }
            .map { deal ->
                SoldLine(
                    category = deal.stockItemId?.let(stock::find)?.category ?: ApplianceCategory.GENERIC,
                    revenue = deal.saleAmount ?: Money.ZERO,
                    profit = deals.profit(deal.id).profit,
                )
            }
        val dead = stock.all()
            .filter { it.status == StockStatus.IN_STOCK && it.createdAt < now - 30.days }
            .fold(Money.ZERO) { sum, item -> sum + item.purchaseCost }
        return MoneyReviewRules.review(lines, dead)
    }

    /** Returns the UTC calendar-month window containing [now]. */
    private fun monthWindow(now: Instant): Pair<Instant, Instant> {
        val date = now.toLocalDateTime(TimeZone.UTC).date
        val first = LocalDate(date.year, date.month, 1)
        val start = first.atStartOfDayIn(TimeZone.UTC)
        val next = first.plus(1, DateTimeUnit.MONTH)
        return start to next.atStartOfDayIn(TimeZone.UTC)
    }
}
