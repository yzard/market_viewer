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
