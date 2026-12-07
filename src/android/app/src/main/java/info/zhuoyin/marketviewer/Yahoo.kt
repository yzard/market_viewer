package info.zhuoyin.marketviewer

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*

private fun JsonElement?.obj() = this as? JsonObject
private fun JsonElement?.array() = this as? JsonArray
private fun JsonElement?.string() = (this as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonElement?.number() = (this as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() && it > 0 }
private fun webLink(value: String): String? = try {
    value.takeIf { URI(it).let { uri -> uri.scheme in setOf("https", "http") && !uri.host.isNullOrBlank() } }
} catch (_: java.net.URISyntaxException) { null }

private class MissingQuote : IOException("Quote unavailable")

object YahooParser {
    fun chart(body: String, fetched: Long): Quote? {
        val chart = Json.parseToJsonElement(body).obj()?.get("chart").obj() ?: throw IOException("Missing chart")
        val error = chart["error"].obj()
        if (error != null && error["code"].string() != "Not Found") throw IOException("Chart service error")
        val result = chart["result"].array()?.firstOrNull().obj() ?: return null
        val meta = result["meta"].obj() ?: return null
        val closes = result["indicators"].obj()?.get("quote").array()?.firstOrNull().obj()
            ?.get("close").array()?.map { it.number() }.orEmpty()
        val price = meta["regularMarketPrice"].number() ?: closes.lastOrNull { it != null } ?: return null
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

class Yahoo {
    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private suspend fun <T> fetch(path: String, parse: (String) -> T): T = withContext(Dispatchers.IO) {
        var failure = IOException("Yahoo Finance unavailable")
        for (host in listOf("query1", "query2")) {
            val connection = URL("https://$host.finance.yahoo.com$path").openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 5000
                connection.readTimeout = 7500
                connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
                if (connection.responseCode == 404 && path.startsWith("/v8/finance/chart/")) throw MissingQuote()
                if (connection.responseCode != 200) throw IOException("Yahoo HTTP ${connection.responseCode}")
                return@withContext parse(connection.inputStream.bufferedReader().use { it.readText() })
            } catch (error: IOException) { failure = error }
            catch (error: SerializationException) { failure = IOException("Invalid Yahoo response", error) }
            finally { connection.disconnect() }
        }
        throw failure
    }

    suspend fun quote(symbol: String): Quote? = try {
        fetch("/v8/finance/chart/${encode(symbol)}?range=1d&interval=5m") {
            YahooParser.chart(it, System.currentTimeMillis()) ?: throw MissingQuote()
        }
    } catch (_: MissingQuote) { null }
    suspend fun search(query: String) = fetch("/v1/finance/search?q=${encode(query)}&quotesCount=12&newsCount=0", YahooParser::search)
    suspend fun news() = fetch("/v1/finance/search?q=market&quotesCount=0&newsCount=15", YahooParser::news)
}
