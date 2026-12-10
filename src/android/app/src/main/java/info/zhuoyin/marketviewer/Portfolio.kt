package info.zhuoyin.marketviewer

import java.time.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
data class YearEndClose(val year: Int, val date: String, val close: Double, val fetchedOn: String) {
    fun usable(position: Position, tradeDate: LocalDate) = year == tradeDate.year - 1 &&
        position.history.none { it.event.date > fetchedOn }
}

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

internal data class Holding(val ticker: Ticker, val position: Position, val currency: String, val mark: Returns,
    val today: Gain?, val ytd: Gain?, val open: Gain?, val date: LocalDate, val openedThisYear: Boolean)

internal fun holding(ticker: Ticker, pos: Position, quote: Quote?, market: MarketSchedule?, date: LocalDate, prior: YearEndClose?): Holding {
    val mark = returns(pos, quote, market)
    val value = mark.value
    val opened = pos.entryDate >= date.withDayOfYear(1).toString()
    val open = mark.unrealized?.let { Gain(it, pos.totalCost) }
    val ytd = if (opened) open else prior?.takeIf { it.usable(pos, date) && value != null }?.let {
        val basis = it.close * pos.shares
        Gain(requireNotNull(value) - basis, basis)
    }
    val currency = quote?.currency?.takeIf(String::isNotBlank)
        ?: if (market?.venue?.kind == CalendarKind.US || ticker.symbol.endsWith("-USD")) "USD" else "?"
    return Holding(ticker, pos, currency, mark, mark.day?.let { Gain(it, requireNotNull(value) - it) },
        ytd, open, date, opened)
}

internal data class PortfolioTotals(val value: Double?, val cost: Double?, val today: Gain?, val ytd: Gain?, val open: Gain?)
internal fun totals(rows: List<Holding>): PortfolioTotals {
    val priced = rows.filter { it.currency == "USD" && it.mark.value != null }
    fun sum(metric: (Holding) -> Gain?) = priced.mapNotNull(metric).reduceOrNull { a,b -> Gain(a.amount+b.amount, a.basis+b.basis) }
    return PortfolioTotals(priced.mapNotNull { it.mark.value }.reduceOrNull(Double::plus),
        priced.map { it.position.totalCost }.reduceOrNull(Double::plus), sum(Holding::today), sum(Holding::ytd), sum(Holding::open))
}
