package info.zhuoyin.marketviewer

import java.time.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
data class YearEndClose(val year: Int, val date: String, val close: Double, val fetchedOn: String) {
    fun usable(lots: List<Lot>, tradeDate: LocalDate) = year == tradeDate.year - 1 &&
        lots.filter { it.date < tradeDate.withDayOfYear(1).toString() }.none { l -> l.history.any { it.event.date > fetchedOn } }
    fun usable(position: Position, tradeDate: LocalDate) = year == tradeDate.year - 1 &&
        position.history.none { it.event.date > fetchedOn }
}

internal fun parseIsoDate(raw: String?): LocalDate? =
    raw?.trim()?.takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

internal fun parseYearEnd(body: String, symbol: String, today: LocalDate, fallback: ZoneId): YearEndClose? {
    val chart = Json.parseToJsonElement(body).jsonObject["chart"] as? JsonObject
    val row = (chart?.get("result") as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
    val meta = row["meta"] as? JsonObject ?: return null
    if (meta.str("symbol") != symbol) return null
    val zone = try { ZoneId.of(meta.str("exchangeTimezoneName")) } catch (_: DateTimeException) { fallback }
    val quote = ((row["indicators"] as? JsonObject)?.get("quote") as? JsonArray)?.firstOrNull() as? JsonObject
    val closes = quote?.get("close") as? JsonArray ?: return null
    return (row["timestamp"] as? JsonArray)?.mapIndexedNotNull { i, time ->
        val stamp = (time as? JsonPrimitive)?.longOrNull ?: return@mapIndexedNotNull null
        val price = (closes.getOrNull(i) as? JsonPrimitive)?.doubleOrNull ?: return@mapIndexedNotNull null
        val date = Instant.ofEpochSecond(stamp).atZone(zone).toLocalDate()
        if (date.year != today.year - 1 || !price.isFinite() || price <= 0) null
        else YearEndClose(date.year, date.toString(), price, today.toString())
    }?.maxByOrNull { it.date }
}

internal data class Gain(val amount: Double, val basis: Double) {
    val percent get() = if (basis > 0) amount / basis * 100 else null
}

internal data class Holding(val ticker: Ticker, val lots: List<Lot>, val position: Position, val currency: String, val mark: Returns,
    val today: Gain?, val ytd: Gain?, val open: Gain?, val date: LocalDate, val openedThisYear: Boolean, val tax: TaxShare?) {
    /** Position open date; null when entryDate is blank or not a real yyyy-MM-dd date. */
    val openDate: LocalDate? = parseIsoDate(position.entryDate)
}

internal fun holding(ticker: Ticker, lots: List<Lot>, quote: Quote?, market: MarketSchedule?, date: LocalDate, prior: YearEndClose?): Holding {
    val pos = lots.mergedPosition()
    val mark = returns(lots, quote, market)
    val value = mark.value
    val jan1 = date.withDayOfYear(1).toString()
    val pre = lots.filter { it.date < jan1 }
    val post = lots.filter { it.date >= jan1 }
    val opened = pre.isEmpty()
    val open = mark.unrealized?.let { Gain(it, pos.totalCost) }
    val ytd = if (opened) open else prior?.takeIf { it.usable(lots, date) && value != null }?.let {
        val basis = pre.sumOf { l -> it.close * l.shares } + post.sumOf(Lot::totalCost)
        Gain(requireNotNull(value) - basis, basis)
    }
    val currency = quote?.currency?.takeIf(String::isNotBlank)
        ?: if (market?.venue?.kind == CalendarKind.US || ticker.symbol.endsWith("-USD")) "USD" else "?"
    return Holding(ticker, lots, pos, currency, mark, mark.day?.let { Gain(it, requireNotNull(value) - it) },
        ytd, open, date, opened, null)
}

internal data class PortfolioTotals(val value: Double?, val cost: Double?, val today: Gain?, val ytd: Gain?, val open: Gain?)
internal fun totals(rows: List<Holding>): PortfolioTotals {
    val priced = rows.filter { it.currency == "USD" && it.mark.value != null }
    fun sum(metric: (Holding) -> Gain?) = priced.mapNotNull(metric).reduceOrNull { a,b -> Gain(a.amount+b.amount, a.basis+b.basis) }
    return PortfolioTotals(priced.mapNotNull { it.mark.value }.reduceOrNull(Double::plus),
        priced.map { it.position.totalCost }.reduceOrNull(Double::plus), sum(Holding::today), sum(Holding::ytd), sum(Holding::open))
}

internal data class AccountHolding(val account: InvestmentAccount, val row: Holding)

internal data class AllAccounts(
    val rows: List<Holding>,
    val details: Map<String,List<AccountHolding>>,
    val tax: TaxShare?,
    val partial: Boolean,
)

internal fun AccountBook.overview(
    holdings: Map<String,List<Holding>>, year: Int, merge: (Holding,List<Lot>) -> Holding,
): AllAccounts {
    val estimates = allEstimates(holdings,year)
    val details = entries.flatMap { account ->
        val estimate = estimates[account.id]
        holdings[account.id].orEmpty().map { row ->
            AccountHolding(account,row.copy(tax=estimate?.forLots(row.lots)))
        }
    }.groupBy { it.row.ticker.symbol }
    val rows = details.values.map { children ->
        val first = children.first().row
        if (children.size == 1) first else {
            val tax = children.mapNotNull { it.row.tax }.reduceOrNull(TaxShare::plus)
            merge(first,children.flatMap { it.row.lots }).copy(tax=tax)
        }
    }
    val partial = details.values.any { group -> group.any { it.row.tax == null } } ||
        estimates.values.any { it.combined?.partial == true }
    return AllAccounts(rows,details,rows.mapNotNull(Holding::tax).reduceOrNull(TaxShare::plus),partial)
}

internal data class OverviewGroup(
    val account: InvestmentAccount?,
    val symbol: String?,
    val totals: PortfolioTotals,
    val tax: Double?,
    val holdings: List<AccountHolding>,
) {
    val key get() = account?.id ?: requireNotNull(symbol)
}

internal fun AllAccounts.distribution(accounts: List<InvestmentAccount>, bySymbol: Boolean): List<OverviewGroup> {
    val groups = if (bySymbol) rows.map { row ->
        val symbol = row.ticker.symbol
        OverviewGroup(null,symbol,totals(listOf(row)),row.tax?.total,details.getValue(symbol))
    } else {
        val holdings = details.values.flatten().groupBy { it.account.id }
        accounts.map { account ->
            val children = holdings[account.id].orEmpty()
            val total = if (children.isEmpty()) PortfolioTotals(0.0,0.0,null,null,Gain(0.0,0.0))
                else totals(children.map { it.row })
            val tax = if (children.isEmpty()) 0.0 else children.mapNotNull { it.row.tax?.total }.reduceOrNull(Double::plus)
            OverviewGroup(account,null,total,tax,children)
        }
    }
    return groups.sortedByDescending { it.totals.value }
}
