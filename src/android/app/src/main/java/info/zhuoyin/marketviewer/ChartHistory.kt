package info.zhuoyin.marketviewer

import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.json.*

enum class ChartRange(val label: String, val period: String, val interval: String, val context: String, val axisPattern: String) {
    Day("1D", "1d", "5m", "Today", "HH:mm"),
    Week("1W", "5d", "30m", "Past Week", "EEE"),
    Month("1M", "1mo", "1d", "Past Month", "MMM d"),
    Quarter("3M", "3mo", "1d", "Past 3 Months", "MMM d"),
    Year("1Y", "1y", "1wk", "Past Year", "MMM"),
    FiveYears("5Y", "5y", "1mo", "Past 5 Years", "yyyy")
}

data class Candle(val time: Long, val open: Double, val high: Double, val low: Double, val close: Double, val volume: Long)
data class ExtendedPrice(val label: String, val price: Double, val time: Long?)
data class ChartHistory(
    val range: ChartRange, val bars: List<Candle>, val interval: String,
    val price: Double, val previous: Double?, val exchange: String, val currency: String,
    val regular: LongRange?, val marketTime: Long?, val zone: ZoneId, val extended: ExtendedPrice?,
    val open: Double?, val high: Double?, val low: Double?, val yearHigh: Double?, val yearLow: Double?, val volume: Long?,
    val venue: VenueInfo = VenueInfo(), val sales: List<LastSale> = emptyList(),
    val firstBarOpen: Boolean = false
) {
    fun barsIn(market: MarketSchedule): List<Candle> = bars.filter {
        it.time in market.window.start until market.window.end && it.time <= market.now.toEpochSecond()
    }

    fun axisLabel(symbol: String,time: Long, locale: Locale = Locale.US): String = if (range == ChartRange.Week) {
        resolveVenue(Ticker(symbol,""),venue).tradeDate(Instant.ofEpochSecond(time))
            .format(locale.dateFormat(range.axisPattern))
    } else timeLabel(time,if (locale.language == "zh" && range.axisPattern == "MMM d") "M/d" else range.axisPattern,locale)

    fun timeLabel(time: Long, pattern: String, locale: Locale = Locale.US): String = Instant.ofEpochSecond(time).atZone(zone)
        .format(locale.dateFormat(pattern))
}

internal fun Quote.dayWithoutCandles(ticker: Ticker): ChartHistory {
    val listing = resolveVenue(ticker,venue)
    return ChartHistory(ChartRange.Day,emptyList(),ChartRange.Day.interval,price,previous,listing.name,"",
        null,marketTime,listing.zone,null,regularOpen,regularHigh,regularLow,yearHigh,yearLow,regularVolume,venue)
}

private fun JsonObject.num(key: String) = (get(key) as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() && it > 0 }
private fun JsonObject.long(key: String) = (get(key) as? JsonPrimitive)?.longOrNull
private fun JsonObject.text(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull

fun parseHistory(body: String, range: ChartRange): ChartHistory? {
    val chart = (Json.parseToJsonElement(body) as? JsonObject)?.get("chart") as? JsonObject ?: throw IOException("Missing chart")
    val error = chart["error"] as? JsonObject
    if (error != null && error.text("code") != "Not Found") throw IOException("Chart service error")
    val row = (chart["result"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
    val meta = row["meta"] as? JsonObject ?: throw IOException("Missing chart metadata")
    val price = meta.num("regularMarketPrice") ?: return null
    val previous = if (range == ChartRange.Day) meta.num("chartPreviousClose") ?: meta.num("previousClose")
        else meta.num("previousClose")
    val periods = meta["currentTradingPeriod"] as? JsonObject
    val session = periods?.get("regular") as? JsonObject
    val regular = session?.long("start")?.let { start -> session.long("end")?.let { start until it } }
    val series = ((row["indicators"] as? JsonObject)?.get("quote") as? JsonArray)?.firstOrNull() as? JsonObject
    fun point(key: String, index: Int) = (series?.get(key) as? JsonArray)?.getOrNull(index) as? JsonPrimitive
    fun priceAt(key: String, index: Int) = point(key, index)?.doubleOrNull?.takeIf { it > 0 && it.isFinite() }
    val bars = buildList<Candle> {
        (row["timestamp"] as? JsonArray)?.forEachIndexed { index, stamp ->
            val time = (stamp as? JsonPrimitive)?.longOrNull ?: return@forEachIndexed
            val close = priceAt("close", index) ?: return@forEachIndexed
            val open = priceAt("open", index) ?: return@forEachIndexed
            val high = priceAt("high", index) ?: return@forEachIndexed
            val low = priceAt("low", index) ?: return@forEachIndexed
            if (high < maxOf(open,close) || low > minOf(open,close)) return@forEachIndexed
            add(Candle(time,open,high,low,close,
                point("volume", index)?.longOrNull?.coerceAtLeast(0) ?: 0))
        }
    }
    val step = if (bars.size <= 80) 1 else if (range == ChartRange.Day) 3 else (bars.size + 63) / 64
    val info = venueInfo(meta)
    val ticker = Ticker(meta.text("symbol").orEmpty(),"")
    val venue = resolveVenue(ticker,info)
    // Never roll an intraday candle across a trade date or regular-session edge.
    val groups = if (range == ChartRange.Week || range == ChartRange.Day) bars.groupBy {
        val stamp = Instant.ofEpochSecond(it.time)
        val schedule = marketSchedule(ticker,info,java.time.Clock.fixed(stamp,venue.zone))
        venue.tradeDate(stamp) to schedule?.session
    }.values else listOf(bars)
    val rolled = if (step == 1) bars else groups.flatMap { it.chunked(step) }.map { group ->
        Candle(group.first().time, group.first().open, group.maxOf(Candle::high), group.minOf(Candle::low),
            group.last().close, group.sumOf(Candle::volume))
    }
    val officialDate = meta.long("regularMarketTime")?.let { Instant.ofEpochSecond(it).atZone(venue.zone).toLocalDate() }
    val periodDate = regular?.let { Instant.ofEpochSecond(it.first).atZone(venue.zone).toLocalDate() }
    val day = if (range == ChartRange.Day && (officialDate == null || officialDate == periodDate)) bars.filter { regular != null && it.time in regular } else emptyList()
    val last = bars.lastOrNull()
    val extended = when {
        range != ChartRange.Day -> null
        last != null && regular != null && last.time !in regular ->
            ExtendedPrice(if (last.time < regular.first) "Pre-Market" else "After Hours", last.close, last.time)
        meta.num("postMarketPrice") != null -> ExtendedPrice("After Hours", meta.num("postMarketPrice")!!, meta.long("postMarketTime"))
        meta.num("preMarketPrice") != null -> ExtendedPrice("Pre-Market", meta.num("preMarketPrice")!!, meta.long("preMarketTime"))
        else -> null
    }
    val zone = try { ZoneId.of(meta.text("exchangeTimezoneName") ?: "UTC") } catch (_: java.time.DateTimeException) { ZoneId.of("UTC") }
    return ChartHistory(range, rolled, if (step == 1) range.interval else if (range == ChartRange.Day) "15m" else "${step}×${range.interval}",
        price, previous, meta.text("fullExchangeName") ?: meta.text("exchangeName").orEmpty(), meta.text("currency").orEmpty(),
        regular, meta.long("regularMarketTime"), zone, extended, meta.num("regularMarketOpen") ?: day.firstOrNull()?.open,
        meta.num("regularMarketDayHigh") ?: day.maxOfOrNull(Candle::high), meta.num("regularMarketDayLow") ?: day.minOfOrNull(Candle::low),
        meta.num("fiftyTwoWeekHigh"), meta.num("fiftyTwoWeekLow"), meta.long("regularMarketVolume"),info,firstBarOpen = meta.num("regularMarketOpen") == null && day.isNotEmpty())
}

internal data class RegularSession(val time: Long?, val label: String, val open: Double?, val high: Double?,
    val low: Double?, val close: Double, val previous: Double?, val volume: Long?, val firstBarOpen: Boolean,
    val yearHigh: Double?, val yearLow: Double?)

internal fun regularSession(history: ChartHistory?, quote: Quote?, zone: ZoneId, locale: Locale = Locale.US): RegularSession? {
    val time = listOfNotNull(history?.marketTime,quote?.marketTime).maxOrNull()
    fun date(stamp: Long?) = stamp?.let { Instant.ofEpochSecond(it).atZone(zone).toLocalDate() }
    val day = date(time)
    val chart = history?.takeIf { date(it.marketTime) == day }
    val sameDayQuote = quote?.takeIf { date(it.marketTime) == day }
    val live = sameDayQuote?.takeIf { (it.marketTime ?: 0) >= (chart?.marketTime ?: 0) }
    val close = live?.price ?: chart?.price ?: return null
    val officialOpen = sameDayQuote?.regularOpen
    val label = day?.let { "${if (locale.language == "zh") "常规时段" else "Regular session"} · ${it.format(locale.dateFormat("EEE MMM d"))}" } ?: "Session stats unavailable"
    return RegularSession(time,label,officialOpen ?: chart?.open,
        live?.regularHigh ?: chart?.high, live?.regularLow ?: chart?.low, close,
        sameDayQuote?.previous ?: chart?.previous,live?.regularVolume ?: chart?.volume,
        officialOpen == null && chart?.firstBarOpen == true,
        live?.yearHigh ?: history?.yearHigh ?: quote?.yearHigh,live?.yearLow ?: history?.yearLow ?: quote?.yearLow)
}
