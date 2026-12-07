package info.zhuoyin.marketviewer

import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
data class SessionPrint(val session: Session, val price: Double, val time: Long, val source: String,
    val change: Double? = null, val percent: Double? = null)

data class LastSale(val time: Long, val price: Double)

internal fun JsonObject.str(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject.value(key: String) = str(key).replace(",","").removePrefix("$").removeSuffix("%")
    .toDoubleOrNull()?.takeIf(Double::isFinite)

internal fun venueInfo(meta: JsonObject): VenueInfo {
    val periods = mutableListOf<ProviderPeriod>()
    fun collect(node: JsonElement?, session: Session) {
        when (node) {
            is JsonArray -> node.forEach { collect(it,session) }
            is JsonObject -> {
                val start = node.str("start").toLongOrNull() ?: return
                val end = node.str("end").toLongOrNull() ?: return
                if (end > start) periods.add(ProviderPeriod(session,start,end))
            }
            else -> Unit
        }
    }
    for (key in listOf("currentTradingPeriod","tradingPeriods")) {
        val block = meta[key]
        if (block is JsonObject) {
            collect(block["pre"],Session.PRE_MARKET)
            collect(block["regular"],Session.REGULAR)
            collect(block["post"],Session.AFTER_HOURS)
        } else collect(block,Session.REGULAR)
    }
    return VenueInfo(meta.str("exchangeName").ifBlank { meta.str("exchange") },
        meta.str("instrumentType").ifBlank { meta.str("quoteType") },meta.str("exchangeTimezoneName"),periods.distinct().sortedBy { it.start })

}

internal fun batchQuotes(body: String, fetched: Long, clock: Clock): Map<String,Quote> {
    val rows = ((Json.parseToJsonElement(body) as? JsonObject)?.get("quoteResponse") as? JsonObject)?.get("result") as? JsonArray
    return rows.orEmpty().mapNotNull { element ->
        val row = element as? JsonObject ?: return@mapNotNull null
        val symbol = row.str("symbol").takeIf(String::isNotBlank) ?: return@mapNotNull null
        val price = row.value("regularMarketPrice")?.takeIf { it > 0 } ?: return@mapNotNull null
        val info = venueInfo(row)
        val schedule = marketSchedule(Ticker(symbol,""),info,clock)
        val prefix = when (schedule?.session) {
            Session.OVERNIGHT -> "overnightMarket"
            Session.PRE_MARKET -> "preMarket"
            Session.AFTER_HOURS -> "postMarket"
            else -> null
        }
        val print = prefix?.let {
            val value = row.value(it+"Price")?.takeIf { v -> v > 0 } ?: return@let null
            val time = row.str(it+"Time").toLongOrNull() ?: return@let null
            if (!schedule!!.accepts(time,schedule.session)) return@let null
            SessionPrint(schedule.session,value,time,row.str("quoteSourceName").ifBlank { "Yahoo Finance" },
                row.value(it+"Change"),row.value(it+"ChangePercent"))
        }
        symbol to Quote(price,row.value("regularMarketPreviousClose"),emptyList(),fetched,
            venue = info, currency = row.str("currency"), print = print, marketTime = row.str("regularMarketTime").toLongOrNull(),
            regularOpen = row.value("regularMarketOpen"),regularHigh = row.value("regularMarketDayHigh"),
            regularLow = row.value("regularMarketDayLow"),regularVolume = row.str("regularMarketVolume").toLongOrNull(),
            yearHigh = row.value("fiftyTwoWeekHigh")?.takeIf { it > 0 },yearLow = row.value("fiftyTwoWeekLow")?.takeIf { it > 0 })
    }.toMap()
}

internal object NasdaqSales {
    private val dateTime = DateTimeFormatter.ofPattern("MMM d, uuuu h:mm a",Locale.US)
    private val time = DateTimeFormatter.ofPattern("h:mm a",Locale.US)
    private fun timestamp(value: String): ZonedDateTime? = try {
        LocalDateTime.parse(value.removeSuffix(" ET"),dateTime).atZone(eastern)
    } catch (_: DateTimeException) { null }

    private fun data(body: String, symbol: String) =
        ((Json.parseToJsonElement(body) as? JsonObject)?.get("data") as? JsonObject)?.takeIf { it.str("symbol") == symbol }

    fun quote(body: String, symbol: String, schedule: MarketSchedule): SessionPrint? {
        val data = data(body,symbol) ?: return null
        if (schedule.session != Session.OVERNIGHT || data.str("marketStatus") != "Global Trading Session") return null
        val primary = data["primaryData"] as? JsonObject ?: return null
        val stamp = timestamp(primary.str("lastTradeTimestamp"))?.toEpochSecond() ?: return null
        val price = primary.value("lastSalePrice")?.takeIf { it > 0 } ?: return null
        if (!schedule.accepts(stamp,Session.OVERNIGHT)) return null
        val base = (data["secondaryData"] as? JsonObject)?.value("lastSalePrice")?.takeIf { it > 0 }
        return SessionPrint(Session.OVERNIGHT,price,stamp,"Nasdaq last sale",base?.let { price-it },base?.let { (price-it)/it*100 })
    }

    fun chart(body: String, symbol: String, schedule: MarketSchedule): List<LastSale> {
        val data = data(body,symbol) ?: return emptyList()
        val asOf = timestamp(data.str("timeAsOf"))?.toEpochSecond() ?: return emptyList()
        val rows = data["chart"] as? JsonArray ?: return emptyList()
        return rows.mapNotNull {
            val row = it as? JsonObject ?: return@mapNotNull null
            val wall = row.str("x").toLongOrNull()?.let { ms -> Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDateTime() }
                ?: return@mapNotNull null
            val label = (row["z"] as? JsonObject)?.str("dateTime")?.removeSuffix(" ET")
            if (wall.format(time) != label) return@mapNotNull null
            val stamp = wall.atZone(eastern).toEpochSecond()
            val price = row.value("y")?.takeIf { p -> p > 0 } ?: return@mapNotNull null
            if (stamp <= asOf && schedule.accepts(stamp,Session.OVERNIGHT)) LastSale(stamp,price) else null
        }.distinctBy { it.time }.sortedBy { it.time }
    }
}

internal fun bestSeries(first: List<LastSale>, second: List<LastSale>): List<LastSale> =
    listOf(first,second).maxWith(compareBy<List<LastSale>> { it.lastOrNull()?.time ?: Long.MIN_VALUE }.thenBy { it.size })

internal fun staleSales(last: Long?, quote: Long?): Boolean =
    last != null && quote != null && quote - last > 600

internal fun SessionPrint.percentFrom(regular: Quote?) =
    regular?.price?.takeIf { it > 0 }?.let { 100 * (price - it) / it } ?: percent
