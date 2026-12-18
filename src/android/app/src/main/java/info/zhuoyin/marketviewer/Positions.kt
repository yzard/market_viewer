package info.zhuoyin.marketviewer

import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
data class SplitEvent(val symbol: String, val date: String, val numerator: Double, val denominator: Double) {
    val id get() = "$symbol:$date:${decimal(numerator)}:${decimal(denominator)}"
}
internal fun decimal(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
private fun roundShares(value: Double) = BigDecimal.valueOf(value).setScale(6,RoundingMode.HALF_UP).toDouble()

@Serializable
data class AppliedSplit(val event: SplitEvent, val beforeShares: Double, val beforeCost: Double,
                        val afterShares: Double, val afterCost: Double)
@Serializable
data class Position(val shares: Double, val avgCost: Double, val entryDate: String,
    val totalCost: Double = shares * avgCost, val history: List<AppliedSplit> = emptyList(),
    val dismissed: String? = null, val checkedDate: String? = null)
@Serializable
data class PositionBook(val version: Int = 1, val positions: Map<String,Position> = emptyMap())

@Serializable
data class Lot(
    val id: String,
    val symbol: String,
    val shares: Double,
    val unitCost: Double,
    val date: String,
    val totalCost: Double = shares * unitCost,
    val history: List<AppliedSplit> = emptyList(),
    val dismissed: String? = null,
    val checkedDate: String? = null,
    val basisDate: String? = null,
    val accountId: String = DEFAULT_ACCOUNT,
)

@Serializable
data class LotBook(val version: Int = VERSION, val lots: List<Lot> = emptyList()) {
    companion object { const val VERSION = 2 }
}

private val lotCodec = Json { ignoreUnknownKeys = true; encodeDefaults = true }

internal fun Lot.asPosition() = Position(shares, unitCost, date, totalCost, history, dismissed, checkedDate)

internal fun List<Lot>.merged(): Map<String, Position> =
    groupBy(Lot::symbol).mapValues { (_, group) -> group.mergedPosition() }

internal fun List<Lot>.mergedPosition(): Position {
    val shares = sumOf(Lot::shares)
    val cost = sumOf(Lot::totalCost)
    val history = flatMap(Lot::history).groupBy { it.event.id }.map { (_, applied) ->
        val before = applied.sumOf(AppliedSplit::beforeShares)
        val after = applied.sumOf(AppliedSplit::afterShares)
        AppliedSplit(
            applied.first().event,
            before,
            if (before > 0) applied.sumOf { it.beforeShares * it.beforeCost } / before else 0.0,
            after,
            if (after > 0) applied.sumOf { it.afterShares * it.afterCost } / after else 0.0,
        )
    }.sortedBy { it.event.date }
    val latest = history.lastOrNull()?.event?.id
    val dismissed = latest?.takeIf { id -> filter { l -> l.history.any { it.event.id == id } }.all { it.dismissed == id } }
    val avgCost = when {
        size == 1 && first().totalCost == first().shares * first().unitCost -> first().unitCost
        shares > 0 -> cost / shares
        else -> 0.0
    }
    return Position(
        shares = shares,
        avgCost = avgCost,
        entryDate = minOf(Lot::date),
        totalCost = cost,
        history = history,
        dismissed = dismissed,
        checkedDate = mapNotNull(Lot::checkedDate).minOrNull(),
    )
}

internal fun migrateLots(v1: PositionBook, watchlist: List<String>, today: LocalDate): LotBook {
    val held = v1.positions.keys
    val order = watchlist.filter(held::contains) + (held - watchlist.toSet()).sorted()
    return LotBook(lots = order.map { symbol ->
        val p = v1.positions.getValue(symbol)
        Lot(
            id = "v1-$symbol",
            symbol = symbol,
            shares = p.shares,
            unitCost = p.avgCost,
            date = parseIsoDate(p.entryDate)?.toString() ?: today.toString(),
            totalCost = p.totalCost,
            history = p.history,
            dismissed = p.dismissed,
            checkedDate = p.checkedDate,
        )
    })
}

internal fun decodeLots(raw: String?): LotBook? = raw?.let {
    try {
        val book = lotCodec.decodeFromString<LotBook>(it)
        book.copy(lots = book.lots.distinctBy(Lot::id))
    } catch (_: IllegalArgumentException) {
        null
    }
}

internal fun encodeLots(book: LotBook): String =
    lotCodec.encodeToString(LotBook.serializer(), book.copy(version = LotBook.VERSION))

internal data class Returns(val mark: Double?, val value: Double?, val day: Double?, val dayPercent: Double?,
    val unrealized: Double?, val unrealizedPercent: Double?, val basisSession: Session?, val sameDay: Boolean)

internal fun returns(position: Position, quote: Quote?, market: MarketSchedule?): Returns {
    val print = quote.activePrint(market)
    val mark = print?.price ?: quote?.price
    val value = mark?.times(position.shares)
    val unrealized = value?.minus(position.totalCost)
    val sameDay = market?.tradeDate?.toString() == position.entryDate
    val basis = when {
        sameDay -> position.avgCost
        quote?.marketTime != null && market != null && quote.marketTime < market.window.regular -> quote.price
        else -> quote?.previous
    }
    val day = if (sameDay) unrealized else if (mark != null && basis != null) (mark - basis) * position.shares else null
    return Returns(mark,value,day,if (day != null && basis != null && basis > 0) day / (basis*position.shares)*100 else null,
        unrealized,if (unrealized != null && position.totalCost > 0) unrealized / position.totalCost * 100 else null,
        print?.session,sameDay)
}

internal fun returns(lots: List<Lot>, quote: Quote?, market: MarketSchedule?): Returns {
    if (lots.isEmpty()) return Returns(null, null, null, null, null, null, null, false)
    val print = quote.activePrint(market)
    val mark = print?.price ?: quote?.price
    val totalShares = lots.sumOf(Lot::shares)
    val totalCost = lots.sumOf(Lot::totalCost)
    val value = mark?.times(totalShares)
    val unrealized = value?.minus(totalCost)
    val perLot = lots.map { returns(it.asPosition(), quote, market) }
    val sameDay = perLot.any { it.sameDay }
    val day = if (mark != null && perLot.all { it.day != null }) perLot.sumOf { requireNotNull(it.day) } else null
    val dayBasis = if (day != null && value != null) value - day else null
    return Returns(
        mark = mark,
        value = value,
        day = day,
        dayPercent = if (day != null && dayBasis != null && dayBasis > 0) day / dayBasis * 100 else null,
        unrealized = unrealized,
        unrealizedPercent = if (unrealized != null && totalCost > 0) unrealized / totalCost * 100 else null,
        basisSession = print?.session,
        sameDay = sameDay,
    )
}

/** Venue trade date used for split decisions. Same value as checkSplits' "today". */
internal fun splitTradeDate(state: MarketState, symbol: String, clock: Clock): LocalDate {
    val ticker = state.tickers.find { it.symbol == symbol } ?: Ticker(symbol, "")
    return resolveVenue(ticker, state.snapshot.quotes[symbol]?.venue ?: VenueInfo()).tradeDate(clock.instant())
}

/** Splits with ex-date <= cutoff are already reflected in shares/unitCost. */
internal val Lot.splitCutoff: String
    get() = basisDate?.let(::parseIsoDate)?.toString()?.let { maxOf(it, date) } ?: date

/** User typed shares and/or cost on [basis]. Stores the values verbatim. */
internal fun Lot.entered(shares: Double, unitCost: Double, basis: LocalDate): Lot =
    copy(
        shares = shares,
        unitCost = unitCost,
        totalCost = shares * unitCost,
        basisDate = basis.toString(),
        checkedDate = null,
    )

/** User changed 持仓日期. Does not touch shares/unitCost/totalCost/history. */
internal fun Lot.redated(date: String, basis: LocalDate): Lot =
    copy(date = date, basisDate = basisDate ?: basis.toString(), checkedDate = null)

internal fun Lot.adjust(events: List<SplitEvent>, today: LocalDate): Lot {
    val cutoff = splitCutoff
    var result = this
    for (event in events.sortedBy { it.date }) {
        if (event.symbol != symbol || event.date <= cutoff || event.date > today.toString() ||
            !event.numerator.isFinite() || !event.denominator.isFinite() || event.numerator <= 0 ||
            event.denominator <= 0 || event.numerator == event.denominator ||
            result.history.any { it.event.id == event.id }) continue
        val ratio = event.numerator / event.denominator
        if (!(result.shares * ratio).isFinite() || !(result.unitCost / ratio).isFinite()) continue
        val shares = roundShares(result.shares * ratio)
        if (shares <= 0) continue
        val cost = roundShares(result.unitCost / ratio)
        result = result.copy(
            shares = shares,
            unitCost = cost,
            history = result.history + AppliedSplit(event, result.shares, result.unitCost, shares, cost),
        )
    }
    return result
}

internal fun Position.adjust(symbol: String, events: List<SplitEvent>, today: LocalDate): Position {
    var result = this
    for (event in events.sortedBy { it.date }) {
        if (event.symbol != symbol || event.date <= entryDate || event.date > today.toString() ||
            !event.numerator.isFinite() || !event.denominator.isFinite() || event.numerator <= 0 ||
            event.denominator <= 0 || event.numerator == event.denominator || result.history.any { it.event.id == event.id }) continue
        val ratio = event.numerator / event.denominator
        if (!(result.shares * ratio).isFinite() || !(result.avgCost / ratio).isFinite()) continue
        val shares = roundShares(result.shares * ratio)
        if (shares <= 0) continue
        val cost = roundShares(result.avgCost / ratio)
        result = result.copy(shares = shares,avgCost = cost,history = result.history +
            AppliedSplit(event,result.shares,result.avgCost,shares,cost))
    }
    return result
}

internal fun parseSplits(body: String, symbol: String, zone: ZoneId): List<SplitEvent> {
    val chart = Json.parseToJsonElement(body).jsonObject["chart"] as? JsonObject ?: throw IOException("Missing split response")
    val row = (chart["result"] as? JsonArray)?.singleOrNull() as? JsonObject ?: throw IOException("Missing split result")
    if ((row["meta"] as? JsonObject)?.str("symbol") != symbol) throw IOException("Split symbol mismatch")
    val splits = (row["events"] as? JsonObject)?.get("splits") as? JsonObject ?: return emptyList()
    return splits.values.mapNotNull { item ->
        val split = item as? JsonObject ?: return@mapNotNull null
        val stamp = split.str("date").toLongOrNull() ?: return@mapNotNull null
        val date = try { Instant.ofEpochSecond(stamp).atZone(zone).toLocalDate() } catch (_: DateTimeException) { return@mapNotNull null }
        SplitEvent(symbol,date.toString(),split.str("numerator").toDoubleOrNull() ?: return@mapNotNull null,
            split.str("denominator").toDoubleOrNull() ?: return@mapNotNull null)
    }
}
