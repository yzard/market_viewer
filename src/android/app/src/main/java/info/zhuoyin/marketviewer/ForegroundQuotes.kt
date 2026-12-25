package info.zhuoyin.marketviewer

import java.io.IOException
import java.time.Clock
import kotlin.random.Random
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay

internal fun MarketSchedule.quoteCadence(): Long? = when {
    !session.active -> null
    venue.kind == CalendarKind.CRYPTO -> 15_000L
    session == Session.REGULAR -> 10_000L
    session == Session.OVERNIGHT -> 30_000L
    else -> 15_000L
}

internal fun retryDelay(failures: Int, jitter: Double): Long {
    val base = listOf(30_000L, 60_000L, 120_000L, 300_000L)[(failures - 1).coerceIn(0, 3)]
    return (base * jitter.coerceIn(.85, 1.15)).toLong().coerceAtMost(300_000L)
}

internal fun Quote.retainPrint(old: Quote?, market: MarketSchedule?): Quote {
    val previous = old.activePrint(market)
    val arriving = activePrint(market)
    val latest = if (previous != null && (arriving == null || previous.time > arriving.time)) previous else arriving
    return if (latest == print) this else copy(print = latest)
}

internal fun newest(live: Quote?, saved: Quote?): Quote? = when {
    live == null -> saved
    saved == null || live.fetched > saved.fetched -> live
    live.fetched == saved.fetched && live.closes.count { it != null } > saved.closes.count { it != null } -> live
    else -> saved
}

internal fun needsChart(cached: Quote?, market: MarketSchedule?, lastChart: Long?, now: Long): Boolean {
    // A recent batch price says nothing about the coverage of its cached 5-minute line.
    if (market != null && market.venue.kind == CalendarKind.US && now >= market.window.close * 1000) {
        val close = market.window.close
        if (lastChart != null && lastChart >= close * 1000 && now - lastChart in 0 until 300_000L) return false
        val expected = ((close - market.window.regular) / 300).toInt()
        val series = cached?.closes.orEmpty()
        return series.size < expected || series.count { it != null } < expected / 2
    }
    if (lastChart != null && now - lastChart in 0 until 300_000L) return false
    if (cached == null || cached.closes.isEmpty()) return true
    if (market?.session != Session.REGULAR) return false
    return lastChart != null || now - cached.fetched !in 0 until 300_000L
}

internal fun Quote.withChart(chart: Quote) = copy(
    sparkTimes = if (chart.closes.isEmpty()) sparkTimes else chart.sparkTimes,
    closes = chart.closes.ifEmpty { closes }, previous = previous ?: chart.previous,
    yearHigh = yearHigh ?: chart.yearHigh, yearLow = yearLow ?: chart.yearLow,
    venue = venue.copy(periods = chart.venue.periods.ifEmpty { venue.periods }))

internal fun receivedQuote(ticker: Ticker, old: Quote?, incoming: Quote, clock: Clock): Quote {
    if (old != null && incoming.fetched < old.fetched) return old
    val market = marketSchedule(ticker,incoming.venue,clock)
    val merged = mergeQuote(old,incoming,market)
    if (old?.marketTime != null && incoming.marketTime != null && incoming.marketTime < old.marketTime) return merged
    val row = if (incoming.closes.isEmpty()) merged else merged.withChart(incoming)
    return if (row.fetched < incoming.fetched) row.copy(fetched=incoming.fetched) else row
}

internal fun mergeQuote(old: Quote?, incoming: Quote, market: MarketSchedule?): Quote {
    val row = incoming.retainPrint(old, market)
    if (old == null) return row
    if (row.marketTime != null && old.marketTime != null && row.marketTime < old.marketTime)
        return if (old.print == row.print) old else old.copy(print = row.print, fetched = maxOf(old.fetched, row.fetched))
    var times = old.sparkTimes
    val closes = when {
        old.closes.isEmpty() -> {
            times = incoming.sparkTimes
            incoming.closes
        }
        market?.session == Session.REGULAR && incoming.price != old.price -> {
            // A quote poll is not a new history bar. Update the current bucket in place.
            val previous = times.lastOrNull() ?: old.marketTime
            val stamp = incoming.marketTime
            val replace = previous != null && stamp != null && previous / 300 == stamp / 300
            val keep = if (replace) old.closes.size - 1 else old.closes.size
            times = if (times.size == old.closes.size && stamp != null)
                (times.take(keep) + stamp).takeLast(390) else emptyList()
            (old.closes.take(keep) + incoming.price).takeLast(390)
        }
        else -> old.closes
    }
    val newDay = if (old.marketTime != null && incoming.marketTime != null && old.marketTime != incoming.marketTime) {
        val zone = runCatching { java.time.ZoneId.of(old.venue.zone) }.getOrDefault(eastern)
        java.time.Instant.ofEpochSecond(old.marketTime).atZone(zone).toLocalDate() !=
            java.time.Instant.ofEpochSecond(incoming.marketTime).atZone(zone).toLocalDate()
    } else false
    val merged = old.copy(
        source = incoming.source, sparkTimes = if (newDay) incoming.sparkTimes else times,
        regularOpen = if (newDay) incoming.regularOpen else old.regularOpen ?: incoming.regularOpen,
        yearHigh = if (newDay) incoming.yearHigh ?: old.yearHigh else old.yearHigh ?: incoming.yearHigh,
        yearLow = if (newDay) incoming.yearLow ?: old.yearLow else old.yearLow ?: incoming.yearLow,
        currency = old.currency.ifBlank { incoming.currency },
        venue = if (old.venue.exchange.isBlank() && incoming.venue.exchange.isNotBlank())
            incoming.venue.copy(periods = old.venue.periods.ifEmpty { incoming.venue.periods }) else old.venue,
        price = incoming.price, previous = incoming.previous ?: old.previous,
        print = row.print, marketTime = incoming.marketTime ?: old.marketTime, closes = if (newDay) incoming.closes else closes,
        regularHigh = incoming.regularHigh ?: old.regularHigh, regularLow = incoming.regularLow ?: old.regularLow,
        regularVolume = incoming.regularVolume ?: old.regularVolume)
    return if (merged == old) old else merged.copy(fetched = incoming.fetched)
}

internal fun ChartHistory.mergeTick(quote: Quote, market: MarketSchedule): ChartHistory {
    val last = bars.lastOrNull() ?: return this
    if (range != ChartRange.Day) return this
    val bounds = when (market.session) {
        Session.REGULAR -> market.window.regular until market.window.close
        Session.PRE_MARKET -> market.window.pre until market.window.regular
        Session.AFTER_HOURS -> market.window.close until market.window.end
        else -> return this
    }
    val print = quote.activePrint(market)
    val stamp = (if (market.session == Session.REGULAR) quote.marketTime else print?.time) ?: return this
    val price = (if (market.session == Session.REGULAR) quote.price else print?.price) ?: return this
    if (stamp !in bounds || last.time !in bounds || stamp < last.time || stamp > market.now.toEpochSecond() || price <= 0) return this
    val seconds = if (interval == "15m") 900L else 300L
    val bucket = stamp - stamp.mod(seconds)
    val next = if (bucket > last.time) bars + Candle(bucket,price,price,price,price,0) else {
        if (price == last.close) return this
        bars.dropLast(1) + last.copy(high = maxOf(last.high,price), low = minOf(last.low,price), close = price)
    }
    return copy(bars = next)
}

internal data class PollStatus(val success: Long = 0, val failures: Int = 0, val updating: Boolean = false)

internal class ForegroundPoller(
    private val clock: Clock,
    private val sleep: suspend (Long) -> Unit = { delay(it) }
) {
    private val next = mutableMapOf<String,Long>()
    private val settled = mutableMapOf<String,Long>()
    private var retryAt = 0L
    private var failures = 0

    fun reset() {
        retryAt = 0
        failures = 0
        next.clear()
    }

    suspend fun run(tickers: List<Ticker>, snapshot: () -> Snapshot,
                    fetch: suspend (List<Ticker>) -> Map<String,Quote>,
                    publish: suspend (Map<String,Quote>) -> Unit, status: (PollStatus) -> Unit) {
        while (true) {
            currentCoroutineContext().ensureActive()
            val now = clock.millis()
            val cached = snapshot()
            val due = mutableListOf<Ticker>()
            val deadlines = mutableListOf<Long>()
            val markets = tickers.associateWith { marketSchedule(it,cached.quotes[it.symbol]?.venue ?: VenueInfo(),clock) }
            for ((ticker, market) in markets) {
                val cadence = market?.quoteCadence()
                val settlement = market?.let { it.window.end * 1000 + 120_000 }
                if (cadence == null && market != null) {
                    if (settlement != null && now >= settlement && (settled[ticker.symbol] ?: 0) < settlement &&
                        (cached.quotes[ticker.symbol]?.fetched ?: 0) < settlement) due += ticker
                    deadlines += listOfNotNull(settlement,market.nextOpen?.times(1000)).filter { it > now }.minOrNull() ?: now + 300_000
                } else if ((next[ticker.symbol] ?: 0) <= now) due += ticker
                else deadlines += next.getValue(ticker.symbol)
            }
            if (due.isNotEmpty() && now >= retryAt) {
                val rows = try { fetch(due) } catch (_: IOException) { emptyMap() }
                val completed = clock.millis()
                if (rows.isEmpty()) {
                    failures++
                    retryAt = completed + retryDelay(failures, Random.nextDouble(.85,1.15))
                    status(PollStatus(failures = failures))
                } else {
                    failures = 0
                    retryAt = 0
                    publish(rows)
                    status(PollStatus(success = completed))
                }
                for (ticker in due) {
                    val market = markets[ticker]
                    val deadline = completed + (market?.quoteCadence() ?: 60_000)
                    next[ticker.symbol] = deadline
                    if (ticker.symbol in rows && market != null && !market.session.active) settled[ticker.symbol] = completed
                    deadlines += deadline
                }
            }
            val wake = if (retryAt > clock.millis()) retryAt else deadlines.minOrNull() ?: now + 60_000
            sleep((wake - clock.millis()).coerceAtLeast(100))
        }
    }
}

internal class PriceScale {
    private var current: ClosedFloatingPointRange<Double>? = null

    fun bounds(data: ClosedFloatingPointRange<Double>?): ClosedFloatingPointRange<Double> {
        if (data == null) return 0.0..1.0
        val last = current
        if (last != null) {
            val margin = (last.endInclusive-last.start)*.01
            if (data.start > last.start+margin && data.endInclusive < last.endInclusive-margin) return last
        }
        val pad = maxOf((data.endInclusive-data.start)*.05,data.endInclusive*.001,.00005)
        return (data.start-pad..data.endInclusive+pad).also { current = it }
    }
}
