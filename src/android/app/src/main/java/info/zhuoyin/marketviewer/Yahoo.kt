package info.zhuoyin.marketviewer

import java.io.IOException
import java.time.Clock
import java.net.URI
import java.util.Locale
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

private fun JsonElement?.obj() = this as? JsonObject
private fun JsonElement?.array() = this as? JsonArray
private fun JsonElement?.string() = (this as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonElement?.number() = (this as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() && it > 0 }
internal fun webLink(value: String): String? = try {
    value.takeIf { URI(it).let { uri -> uri.scheme in setOf("https", "http") && !uri.host.isNullOrBlank() } }
} catch (_: java.net.URISyntaxException) { null }

object YahooParser {
    fun chart(body: String, fetched: Long): Quote? {
        val chart = Json.parseToJsonElement(body).obj()?.get("chart").obj() ?: throw IOException("Missing chart")
        val error = chart["error"].obj()
        if (error != null && error["code"].string() != "Not Found") throw IOException("Chart service error")
        val result = chart["result"].array()?.firstOrNull().obj() ?: return null
        val meta = result["meta"].obj() ?: return null
        val closes = result["indicators"].obj()?.get("quote").array()?.firstOrNull().obj()
            ?.get("close").array()?.map { it.number() }.orEmpty()
        val times = result["timestamp"].array().orEmpty().mapNotNull { it.string().toLongOrNull() }
        val price = meta["regularMarketPrice"].number() ?: return null
        return Quote(price, meta["chartPreviousClose"].number() ?: meta["previousClose"].number(), closes, fetched,
            sparkTimes = times.takeIf { it.size == closes.size }.orEmpty(),
            venue = venueInfo(meta), currency = meta.str("currency"), marketTime = meta.str("regularMarketTime").toLongOrNull(),
            regularOpen = meta["regularMarketOpen"].number(), regularHigh = meta["regularMarketDayHigh"].number(),
            regularLow = meta["regularMarketDayLow"].number(), regularVolume = meta.str("regularMarketVolume").toLongOrNull(),
            yearHigh = meta["fiftyTwoWeekHigh"].number(),yearLow = meta["fiftyTwoWeekLow"].number())
    }

    fun search(body: String): List<Ticker> {
        val quotes = Json.parseToJsonElement(body).obj()?.get("quotes").array() ?: throw IOException("Missing search results")
        return quotes.mapNotNull {
            val row = it.obj() ?: return@mapNotNull null
            val symbol = row["symbol"].string().trim().uppercase(Locale.ROOT)
            if (symbol.isEmpty()) return@mapNotNull null
            Ticker(symbol, row["longname"].string().ifBlank { row["shortname"].string().ifBlank { symbol } },
                listOf(row["exchDisp"].string(), row["quoteType"].string()).filter { part -> part.isNotBlank() }.joinToString(" · "),
                row["exchange"].string(),row["quoteType"].string())
        }.distinctBy { it.symbol }
    }

    fun news(body: String): List<Article> {
        val items = Json.parseToJsonElement(body).obj()?.get("news").array() ?: throw IOException("Missing news")
        return items.mapNotNull {
            val row = it.obj() ?: return@mapNotNull null
            val link = webLink(row["link"].string()) ?: return@mapNotNull null
            val title = row["title"].string().takeIf(String::isNotBlank) ?: return@mapNotNull null
            val image = row["thumbnail"].obj()?.get("resolutions").array()?.lastOrNull().obj()?.get("url").string()
            Article(title, link, row["publisher"].string(), row["providerPublishTime"].string().toLongOrNull() ?: 0, webLink(image),
                row["relatedTickers"].array().orEmpty().map { symbol -> symbol.string() }.filter(String::isNotBlank))
        }.distinctBy { it.link }
    }
}

private class MissingChart : IOException("Chart unavailable")

interface MarketData {
    val quoteRetryAfter: Long get() = 0L
    suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean = false): Map<String,Quote> = emptyMap()
    fun lastSales(ticker: Ticker, info: VenueInfo, schedule: MarketSchedule): Flow<List<LastSale>> = flowOf(emptyList())
    suspend fun quote(ticker: Ticker): Quote?
    suspend fun history(symbol: String, range: ChartRange): ChartHistory?
    suspend fun priorDay(symbol: String, window: TradeWindow): ChartHistory? = null
    suspend fun yearEnd(symbol: String, date: java.time.LocalDate, zone: java.time.ZoneId): YearEndClose? = null
    suspend fun splits(symbol: String, from: java.time.LocalDate, zone: java.time.ZoneId, clock: Clock): List<SplitEvent> = emptyList()
    suspend fun search(query: String): List<Ticker>
    suspend fun symbolNews(symbol: String): List<Article> = news()
    suspend fun news(): List<Article>
}

class Yahoo internal constructor(
    private val session: YahooSession,
    fallbackGet: suspend (HttpUrl) -> String,
) : MarketData {
    constructor() : this(yahooSession(), marketHttp::get)

    private val fallbackGet: suspend (HttpUrl) -> String = { url -> session.limits.request(url,fallbackGet) }
    private val batchLock = Mutex()
    private val missingAt = mutableMapOf<String,Long>()
    override val quoteRetryAfter get() = session.nextAttempt
    private val search = "https://query1.finance.yahoo.com/v1/finance/search".toHttpUrl()

    private suspend fun <T> fetch(url: HttpUrl, parse: (String) -> T): T = withContext(Dispatchers.IO) {
        suspend fun read(host: HttpUrl): T = try {
            parse(session.fetch(host))
        } catch (_: SerializationException) { throw IOException("Invalid Yahoo response") }

        try { read(url) }
        catch (error: IOException) {
            if (error is YahooSessionUnavailable) throw error
            read(url.newBuilder().host("query2.finance.yahoo.com").build())
        }
    }

    // The public v8 endpoint also serves charts without a Yahoo session.
    private suspend fun <T> fetchChart(url: HttpUrl, parse: (String) -> T): T = try { fetch(url,parse) }
        catch (_: YahooSessionUnavailable) {
            withContext(Dispatchers.IO) {
                try { parse(fallbackGet(url)) }
                catch (_: SerializationException) { throw IOException("Invalid public chart") }
            }
        }

    private fun chartUrl(symbol: String, range: ChartRange) =
        "https://query1.finance.yahoo.com/v8/finance/chart/".toHttpUrl().newBuilder().addPathSegment(symbol)
            .addQueryParameter("range", range.period).addQueryParameter("interval", range.interval)

    private fun nasdaqUrl(ticker: Ticker, type: String, route: String) =
        "https://api.nasdaq.com/api/quote/".toHttpUrl().newBuilder().addPathSegment(ticker.symbol).addPathSegment(route)
            .addQueryParameter("assetclass", if (type == "ETF" || ticker.assetType == "ETF" || ticker.symbol in setOf("VOO","QQQ","SPY")) "etf" else "stocks").build()

    private val fallbackTimes = java.util.concurrent.ConcurrentHashMap<String,Long>()
    private val regularCache = java.util.concurrent.ConcurrentHashMap<String,Quote>()
    private var chartRetryAfter = 0L

    private val nasdaqLock = kotlinx.coroutines.sync.Mutex()

    private suspend fun nasdaqChart(url: HttpUrl, symbol: String, schedule: MarketSchedule): List<LastSale> = nasdaqLock.withLock {
        if (System.currentTimeMillis() < chartRetryAfter) return@withLock emptyList()
        try {
            NasdaqSales.chart(fallbackGet(url),symbol,schedule)
        } catch (error: HttpFailure) {
            if (error.status == 429 || error.retryMillis > 0) {
                chartRetryAfter = System.currentTimeMillis() + maxOf(60_000L,error.retryMillis)
            }
            emptyList()
        } catch (_: IOException) {
            emptyList()
        } catch (_: SerializationException) {
            emptyList()
        }
    }

    override fun lastSales(ticker: Ticker, info: VenueInfo, schedule: MarketSchedule) = flow {
        val url = nasdaqUrl(ticker,info.type,"chart")
        val standard = nasdaqChart(url,ticker.symbol,schedule)
        if (standard.isNotEmpty()) emit(standard)
        currentCoroutineContext().ensureActive()
        val real = nasdaqChart(url.newBuilder().addQueryParameter("charttype","real").build(),ticker.symbol,schedule)
        emit(bestSeries(standard,real))
    }.flowOn(Dispatchers.IO)

    private inline fun <T> optional(read: () -> T): T? = try { read() }
        catch (_: IOException) { null } catch (_: SerializationException) { null }

    override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) =
        quoteBatches(tickers,clock,liveOnly) {}

    private suspend fun primary(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean): Map<String,Quote> = batchLock.withLock {
        val result = mutableMapOf<String,Quote>()
        val now = clock.millis()
        missingAt.entries.removeAll { now - it.value !in 0 until 5_000L }
        val batch = tickers.filter { ticker ->
            val cached = regularCache[ticker.symbol]
            val fresh = cached != null && now - cached.fetched in 0 until 5_000L &&
                marketSchedule(ticker,cached.venue,clock)?.session ==
                marketSchedule(ticker,cached.venue,Clock.fixed(java.time.Instant.ofEpochMilli(cached.fetched),clock.zone))?.session
            if (fresh) result[ticker.symbol] = requireNotNull(cached)
            !fresh && ticker.symbol !in missingAt
        }
        if (batch.isNotEmpty()) {
            val url = "https://query1.finance.yahoo.com/v7/finance/quote".toHttpUrl().newBuilder()
                .addQueryParameter("symbols",batch.joinToString(",") { it.symbol }).addQueryParameter("overnightPrice","true").apply {
                    if (liveOnly) addQueryParameter("fields",listOf("symbol","exchange","quoteType","exchangeTimezoneName",
                        "currency","regularMarketOpen","fiftyTwoWeekHigh","fiftyTwoWeekLow","regularMarketPrice","regularMarketTime","regularMarketPreviousClose","regularMarketDayHigh","regularMarketDayLow","regularMarketVolume",
                        "preMarketPrice","preMarketTime","preMarketChange","preMarketChangePercent","postMarketPrice","postMarketTime","postMarketChange","postMarketChangePercent",
                        "overnightMarketPrice","overnightMarketTime","overnightMarketChange","overnightMarketChangePercent","quoteSourceName").joinToString(","))
                }.build()
            val rows = withTimeoutOrNull(6_000L) {
                optional { fetch(url) { batchQuotes(it,clock.millis(),clock) } }
            }.orEmpty()
            for (ticker in batch) {
                val row = rows[ticker.symbol]
                if (row == null) {
                    missingAt[ticker.symbol] = clock.millis()
                    continue
                }
                rememberQuote(ticker,row,clock)
                result[ticker.symbol] = row
            }
        }
        result
    }

    private fun rememberQuote(ticker: Ticker, incoming: Quote, clock: Clock): Quote =
        regularCache.compute(ticker.symbol) { _, old ->
            if (old != null && incoming.fetched < old.fetched) old
            else incoming.retainPrint(old,marketSchedule(ticker,incoming.venue,clock))
        }!!

    suspend fun quoteBatches(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean,
        publish: suspend (Map<String,Quote>) -> Unit): Map<String,Quote> = withContext(Dispatchers.IO) {
        val unique = tickers.distinctBy(Ticker::symbol)
        val result = mutableMapOf<String,Quote>()
        for (batch in unique.chunked(50)) {
            val rows = primary(batch,clock,liveOnly)
            result.putAll(rows)
            if (rows.isNotEmpty()) publish(rows.mapValues { (symbol,row) -> regularCache[symbol] ?: row })
        }
        // All primary batches get priority. Bound the whole fallback pass, not each symbol in turn.
        val completed = Channel<Pair<String,Quote>>(Channel.UNLIMITED)
        val primaryRows = result.toMap()
        launch {
            try {
                withTimeoutOrNull(3_000L) {
                    for (group in unique.chunked(4)) {
                        group.map { ticker -> async {
                            val row = fallback(ticker,primaryRows[ticker.symbol],clock)
                            if (row != null) completed.send(ticker.symbol to rememberQuote(ticker,row,clock))
                        } }.awaitAll()
                    }
                }
            } finally {
                completed.close()
            }
        }
        for ((symbol,row) in completed) {
            result[symbol] = row
            publish(mapOf(symbol to row))
        }
        result.mapValues { (symbol,row) -> regularCache[symbol] ?: row }
    }

    private suspend fun fallback(ticker: Ticker, row: Quote?, clock: Clock): Quote? {
        val info = row?.venue ?: VenueInfo(ticker.exchangeCode,ticker.assetType)
        val schedule = marketSchedule(ticker,info,clock) ?: return null
        if (row != null && (schedule.session != Session.OVERNIGHT || row.print != null)) return null
        if (!schedule.session.active) return null
        val now = clock.millis()
        val claimed = synchronized(fallbackTimes) {
            val last = fallbackTimes[ticker.symbol]
            if (last != null && now - last in 0 until 60_000) false else {
                fallbackTimes[ticker.symbol] = now
                true
            }
        }
        if (!claimed) {
            return regularCache[ticker.symbol]?.takeIf { row == null && it.activePrint(schedule) != null }
        }
        val listing = GoogleFinance.listing(ticker.copy(exchange = info.exchange.ifBlank { ticker.exchange }))
        var fetchedHtml = false
        var payload: String? = null
        suspend fun html(): String? {
            if (!fetchedHtml) {
                fetchedHtml = true
                payload = listing?.let { optional { fallbackGet(googleUrl(it)) } }
            }
            return payload
        }
        suspend fun googleRegular() = html()?.let { optional { GoogleFinance.quote(it,requireNotNull(listing),clock.millis()) } }
        if (schedule.session != Session.OVERNIGHT) {
            return googleRegular()
        }
        val print = optional { NasdaqSales.quote(fallbackGet(nasdaqUrl(ticker,info.type,"info")),ticker.symbol,schedule) }
            ?: html()?.let { optional { GoogleFinance.overnight(it,requireNotNull(listing),schedule) } }
        val regular = row ?: regularCache[ticker.symbol] ?: googleRegular() ?: return null
        if (print != null) return regular.copy(print = print,fetched = clock.millis())
        if (row != null) return null
        return googleRegular() ?: regular.takeIf { it.activePrint(schedule) != null }
    }

    private fun googleUrl(listing: String) = "https://www.google.com/finance/quote/".toHttpUrl().newBuilder()
        .addPathSegment(listing).addQueryParameter("hl","en").build()

    private fun periodUrl(symbol: String, from: Long, until: Long, daily: Boolean) =
        "https://query1.finance.yahoo.com/v8/finance/chart/".toHttpUrl().newBuilder().addPathSegment(symbol)
            .addQueryParameter("period1", from.toString()).addQueryParameter("period2", until.toString())
            .addQueryParameter("interval", if (daily) "1d" else "5m")
            .addQueryParameter("includePrePost", (!daily).toString()).build()

    override suspend fun priorDay(symbol: String, window: TradeWindow): ChartHistory? =
        fetchChart(periodUrl(symbol, window.start, window.end, false)) { parseHistory(it, ChartRange.Day) }

    override suspend fun yearEnd(symbol: String, date: java.time.LocalDate, zone: java.time.ZoneId): YearEndClose? {
        val end = date.withDayOfYear(1)
        val url = periodUrl(symbol, end.minusDays(17).atStartOfDay(zone).toEpochSecond(), end.atStartOfDay(zone).toEpochSecond(), true)
            .newBuilder().addQueryParameter("events", "split").build()
        return fetchChart(url) { parseYearEnd(it, symbol, date, zone) }
    }

    override suspend fun history(symbol: String, range: ChartRange): ChartHistory? {
        val url = chartUrl(symbol, range).addQueryParameter("includePrePost", (range == ChartRange.Day).toString()).build()
        return try { fetchChart(url) { parseHistory(it, range) ?: throw MissingChart() } }
        catch (_: MissingChart) { null }
        catch (error: HttpFailure) { if (error.status == 404) null else throw error }
    }

    override suspend fun quote(ticker: Ticker): Quote? = withContext(Dispatchers.IO) {
        val chart = chartUrl(ticker.symbol, ChartRange.Day).build()
        try {
            fetchChart(chart) { YahooParser.chart(it, System.currentTimeMillis()) ?: throw MissingChart() }
        } catch (error: IOException) {
            if (error is MissingChart || (error is HttpFailure && error.status == 404)) return@withContext null
            val listing = GoogleFinance.listing(ticker) ?: throw error
            GoogleFinance.quote(fallbackGet(googleUrl(listing)),listing,System.currentTimeMillis())
        }
    }

    override suspend fun splits(symbol: String, from: java.time.LocalDate, zone: java.time.ZoneId, clock: Clock): List<SplitEvent> {
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/".toHttpUrl().newBuilder().addPathSegment(symbol)
            .addQueryParameter("period1", from.atStartOfDay(zone).toEpochSecond().toString())
            .addQueryParameter("period2", (clock.instant().epochSecond + 1).toString())
            .addQueryParameter("interval","1d").addQueryParameter("events","split").build()
        return fetchChart(url) { parseSplits(it,symbol,zone) }
    }

    override suspend fun search(query: String) = fetch(search.newBuilder().addQueryParameter("q", query)
        .addQueryParameter("quotesCount", "12").addQueryParameter("newsCount", "0").build(), YahooParser::search)

    override suspend fun news() = headlines("market", "SPY", 15)
    override suspend fun symbolNews(symbol: String) = headlines(symbol, symbol, 10)

    private suspend fun headlines(query: String, rssSymbol: String, count: Int): List<Article> = withContext(Dispatchers.IO) {
        try { fetch(search.newBuilder().addQueryParameter("q",query).addQueryParameter("quotesCount","0")
            .addQueryParameter("newsCount",count.toString()).build(), YahooParser::news) }
        catch (_: IOException) {
            YahooRss.articles(fallbackGet("https://feeds.finance.yahoo.com/rss/2.0/headline?region=US&lang=en-US".toHttpUrl().newBuilder().addQueryParameter("s",rssSymbol).build()))
        }
    }
}
