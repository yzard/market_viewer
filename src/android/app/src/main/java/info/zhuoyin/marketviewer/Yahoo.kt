package info.zhuoyin.marketviewer

import java.io.IOException
import java.net.URI
import java.util.Locale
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
        val price = meta["regularMarketPrice"].number() ?: return null
        return Quote(price, meta["chartPreviousClose"].number() ?: meta["previousClose"].number(), closes, fetched)
    }

    fun search(body: String): List<Ticker> {
        val quotes = Json.parseToJsonElement(body).obj()?.get("quotes").array() ?: throw IOException("Missing search results")
        return quotes.mapNotNull {
            val row = it.obj() ?: return@mapNotNull null
            val symbol = row["symbol"].string().trim().uppercase(Locale.ROOT)
            if (symbol.isEmpty()) return@mapNotNull null
            Ticker(symbol, row["longname"].string().ifBlank { row["shortname"].string().ifBlank { symbol } },
                listOf(row["exchDisp"].string(), row["quoteType"].string()).filter { part -> part.isNotBlank() }.joinToString(" · "))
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
    suspend fun quote(ticker: Ticker): Quote?
    suspend fun history(symbol: String, range: ChartRange): ChartHistory?
    suspend fun search(query: String): List<Ticker>
    suspend fun news(): List<Article>
}

class Yahoo internal constructor(
    private val session: YahooSession,
    private val fallbackGet: (HttpUrl) -> String,
) : MarketData {
    constructor() : this(yahooSession(), marketHttp::get)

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

    private fun chartUrl(symbol: String, range: ChartRange) =
        "https://query1.finance.yahoo.com/v8/finance/chart/".toHttpUrl().newBuilder().addPathSegment(symbol)
            .addQueryParameter("range", range.period).addQueryParameter("interval", range.interval)

    override suspend fun history(symbol: String, range: ChartRange): ChartHistory? {
        val url = chartUrl(symbol, range).addQueryParameter("includePrePost", (range == ChartRange.Day).toString()).build()
        return try { fetch(url) { parseHistory(it, range) ?: throw MissingChart() } }
        catch (_: MissingChart) { null }
        catch (error: HttpFailure) { if (error.status == 404) null else throw error }
    }

    override suspend fun quote(ticker: Ticker): Quote? = withContext(Dispatchers.IO) {
        val chart = chartUrl(ticker.symbol, ChartRange.Day).build()
        try {
            fetch(chart) { YahooParser.chart(it, System.currentTimeMillis()) ?: throw MissingChart() }
        } catch (error: IOException) {
            if (error is MissingChart || (error is HttpFailure && error.status == 404)) return@withContext null
            val listing = GoogleFinance.listing(ticker) ?: throw error
            val url = "https://www.google.com/finance/quote/".toHttpUrl().newBuilder()
                .addPathSegment(listing).addQueryParameter("hl", "en").build()
            GoogleFinance.quote(fallbackGet(url), listing, System.currentTimeMillis())
        }
    }

    override suspend fun search(query: String) = fetch(search.newBuilder().addQueryParameter("q", query)
        .addQueryParameter("quotesCount", "12").addQueryParameter("newsCount", "0").build(), YahooParser::search)

    override suspend fun news(): List<Article> = withContext(Dispatchers.IO) {
        try { fetch(search.newBuilder().addQueryParameter("q","market").addQueryParameter("quotesCount","0")
            .addQueryParameter("newsCount","15").build(), YahooParser::news) }
        catch (_: IOException) {
            YahooRss.articles(fallbackGet("https://feeds.finance.yahoo.com/rss/2.0/headline?s=SPY&region=US&lang=en-US".toHttpUrl()))
        }
    }
}
