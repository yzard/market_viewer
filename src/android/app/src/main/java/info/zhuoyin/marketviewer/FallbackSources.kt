package info.zhuoyin.marketviewer

import java.io.IOException
import java.io.StringReader
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*
import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xml.sax.SAXException

internal object GoogleFinance {
    fun listing(ticker: Ticker): String? {
        val exchange = when (val market = ticker.exchangeCode.ifBlank { ticker.exchange.substringBefore(" · ") }.uppercase()) {
            "NMS", "NGM", "NCM", "NASDAQ", "NASDAQGS", "NASDAQGM", "NASDAQCM" -> "NASDAQ"
            "NYSE", "NYSEARCA" -> market
            "NYQ" -> "NYSE"
            "ASE", "NYSEAMERICAN" -> "NYSEAMERICAN"
            "BATS", "BTS" -> "BATS"
            "PCX", "ARCX", "NYSE ARCA" -> "NYSEARCA"
            "" -> when (ticker.symbol) {
                "VOO", "SPY" -> "NYSEARCA"
                "BRK-B" -> "NYSE"
                "QQQ", "IBKR", "NVDA", "SPCX", "AMD", "AAPL", "GOOG", "AMZN", "META", "TSLA",
                "MSFT", "AVGO", "NFLX" -> "NASDAQ"
                else -> return null
            }
            else -> return null
        }
        return "${ticker.symbol.replace('-', '.')}:$exchange"
    }

    private fun JsonElement?.at(index: Int) = (this as? JsonArray)?.getOrNull(index)
    private fun JsonElement?.text() = (this as? JsonPrimitive)?.contentOrNull
    private fun JsonElement?.price() = (this as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() && it > 0 }
    private fun JsonElement?.listing() = "${at(0).text()}:${at(1).text()}"

    private fun payload(html: String, key: String): JsonElement? {
        val marker = "AF_initDataCallback({key: '$key'"
        val start = html.indexOf(marker)
        if (start < 0) return null
        val end = html.indexOf("</script>", start)
        if (end < 0) return null
        val data = html.substring(start, end).substringAfter("data:", "").substringBefore(", sideChannel:")
        return try { Json.parseToJsonElement(data).at(0).at(0) }
        catch (_: SerializationException) { null }
    }

    fun overnight(html: String, listing: String, schedule: MarketSchedule): SessionPrint? {
        val meta = payload(html,"ds:2").at(0)
        if (meta.at(1).listing() != listing || schedule.session != Session.OVERNIGHT) return null
        val values = meta.at(16)
        val price = values.at(0).price() ?: return null
        val stamp = meta.at(18).at(0).text()?.toLongOrNull() ?: return null
        if (!schedule.accepts(stamp,Session.OVERNIGHT)) return null
        val time = java.time.Instant.ofEpochSecond(stamp).atZone(eastern)
            .format(DateTimeFormatter.ofPattern("h:mm a",java.util.Locale.US))
        val visible = html.substringBeforeLast("</body>").replace('\u00a0',' ').replace('\u202f',' ')
        val marker = Regex("""Overnight\s*·\s*${Regex.escape(time)}\s*<""").find(visible) ?: return null
        val rowStart = visible.lastIndexOf("class=\"B0rt4b\"",marker.range.first)
        if (rowStart < 0 || marker.range.first-rowStart > 2000) return null
        val printed = Regex("""<span>[$]([0-9,.]+)</span>""").find(visible.substring(rowStart,marker.range.first))
            ?.groupValues?.get(1)?.replace(",","")?.toDoubleOrNull() ?: return null
        if (kotlin.math.abs(printed-price) >= 0.0051) return null
        return SessionPrint(Session.OVERNIGHT,price,stamp,"Google Finance",values.at(1).text()?.toDoubleOrNull(),values.at(2).text()?.toDoubleOrNull())
    }

    fun quote(html: String, listing: String, fetched: Long): Quote {
        val meta = payload(html, "ds:2").at(0)
        if (meta.at(1).listing() != listing) throw IOException("Google Finance listing unavailable")
        val price = meta.at(5).at(0).price() ?: throw IOException("Google Finance price unavailable")
        val history = payload(html, "ds:9")
        val sessions = history.takeIf { it.at(0).listing() == listing }.at(3) as? JsonArray
        val regular = sessions?.firstOrNull { it.at(0).at(0).text() == "1" }
        val bars = (regular.at(1) as? JsonArray).orEmpty().map { it.at(1).at(0).price() }
        return Quote(price, meta.at(7).price(), bars, fetched, "Google Finance",
            venue = VenueInfo(listing.substringAfterLast(':'), zone = meta.at(12).text().orEmpty()),
            marketTime = meta.at(17).at(0).text()?.toLongOrNull())
    }
}

internal object YahooRss {
    fun articles(xml: String): List<Article> {
        if (xml.contains("<!DOCTYPE", ignoreCase = true)) throw IOException("Unexpected RSS document type")
        val document = try {
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(InputSource(StringReader(xml)))
        } catch (_: SAXException) { throw IOException("Invalid Yahoo RSS feed") }
        if (document.documentElement.tagName != "rss") throw IOException("Missing Yahoo RSS feed")
        val entries = document.getElementsByTagName("item")
        return (0 until entries.length).mapNotNull { index ->
            val item = entries.item(index) as Element
            fun field(name: String) = item.getElementsByTagName(name).item(0)?.textContent?.trim().orEmpty()
            val title = field("title").ifEmpty { return@mapNotNull null }
            val link = webLink(field("link")) ?: return@mapNotNull null
            val time = try { ZonedDateTime.parse(field("pubDate"), DateTimeFormatter.RFC_1123_DATE_TIME).toEpochSecond() }
                catch (_: DateTimeParseException) { 0L }
            Article(title, link, field("source").ifEmpty { "Yahoo Finance RSS" }, time, null)
        }.distinctBy(Article::link)
    }
}
