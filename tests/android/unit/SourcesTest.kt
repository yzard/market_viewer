package info.zhuoyin.marketviewer

import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import okhttp3.Cookie
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test

class SourcesTest {
    private val chart = "https://query1.finance.yahoo.com/v8/finance/chart/VOO?range=1d".toHttpUrl()
    private fun cookie(jar: SessionCookies, url: HttpUrl) {
        jar.saveFromResponse(url, listOf(Cookie.parse(url, "A=sample; Domain=yahoo.com; Path=/; Secure")!!))
    }

    @Test fun refreshesRejectedSessionOnceAndReusesEncodedCrumb() = runBlocking {
        val jar = SessionCookies()
        var opens = 0
        var requests = 0
        val pauses = mutableListOf<Long>()
        val session = YahooSession({ url ->
            when (url.host) {
                "fc.yahoo.com" -> { opens++; cookie(jar, url); throw HttpFailure(404, 0) }
                else -> if (url.encodedPath.endsWith("getcrumb")) "a+/=" else {
                    assertEquals("a+/=", url.queryParameter("crumb"))
                    assertTrue(url.encodedQuery!!.contains("%2B"))
                    assertEquals(1, jar.loadForRequest(url).size)
                    if (++requests == 1) throw HttpFailure(401, 0)
                    "chart"
                }
            }
        }, jar, { 0 }, { pauses.add(it) })
        assertEquals(listOf("chart","chart"), listOf(async { session.fetch(chart) }, async { session.fetch(chart) }).awaitAll())
        assertEquals(2, opens)
        assertEquals(1, pauses.size)
        assertTrue(jar.loadForRequest("https://www.google.com/".toHttpUrl()).isEmpty())
    }

    @Test fun retryAfterBlocksBothYahooHostsAndPublicChartsWithoutBlockingGoogle() = runBlocking {
        val jar = SessionCookies()
        var now = 1_000L
        var attempts = 0
        val session = YahooSession({ url ->
            when {
                url.host == "fc.yahoo.com" -> { cookie(jar,url); "" }
                url.encodedPath.endsWith("getcrumb") -> "token"
                else -> { attempts++; throw HttpFailure(503, 95_000) }
            }
        },jar,{ now },{})
        var publicCharts = 0
        val client = Yahoo(session) { url ->
            if (url.host == "www.google.com") javaClass.getResource("/google.html")!!.readText()
            else { publicCharts++; throw IOException("unexpected quote request") }
        }
        repeat(2) {
            assertEquals("Google Finance",client.quote(defaults.first())!!.source)
            now += 45_000
        }
        assertEquals(1,attempts)
        assertEquals(0,publicCharts)
        assertEquals(96_000L,client.quoteRetryAfter)
        now = 96_000
        client.quote(defaults.first())
        assertEquals(2,attempts)
    }

    @Test fun rejectedBootstrapSharesCooldownAcrossWatchlist() {
        val jar = SessionCookies()
        var opens = 0
        var now = 0L
        val session = YahooSession({ url ->
            if (url.host == "fc.yahoo.com") { opens++; cookie(jar, url); "" } else throw HttpFailure(429, 0)
        }, jar, { now }, {})
        repeat(11) { assertThrows(IOException::class.java) { runBlocking { session.fetch(chart) } } }
        assertEquals(1, opens)
        now += 60_001
        assertThrows(IOException::class.java) { runBlocking { session.fetch(chart) } }
        assertEquals(2, opens)
    }

    @Test fun failedSessionUsesGoogleAndRssWithoutRepeatingSetup() = runBlocking {
        val jar = SessionCookies()
        var opens = 0
        val session = YahooSession({ url ->
            if (url.host == "fc.yahoo.com") { opens++; cookie(jar, url); "" }
            else throw IOException("No session")
        }, jar, { 0 }, { fail("Long Retry-After must defer refresh") })
        val client = Yahoo(session) { url ->
            when (url.host) {
                "query1.finance.yahoo.com" -> throw IOException("Chart unavailable")
                "www.google.com" -> javaClass.getResource("/google.html")!!.readText()
                "feeds.finance.yahoo.com" -> "<rss><channel><item><title>Markets</title>" +
                    "<link>https://example.org/markets</link></item></channel></rss>"
                else -> error("Unexpected host")
            }
        }
        assertEquals("Google Finance", client.quote(defaults.first())!!.source)
        assertEquals("Markets", client.news().single().title)
        assertEquals(1, opens)
    }

    @Test fun transientChartFailureTriesQuery2WithTheSameSession() = runBlocking {
        val jar = SessionCookies()
        val hosts = mutableListOf<String>()
        val session = YahooSession({ url ->
            hosts += url.host
            when {
                url.host == "fc.yahoo.com" -> { cookie(jar, url); "" }
                url.encodedPath.endsWith("getcrumb") -> "sample"
                url.host.startsWith("query1") -> throw HttpFailure(503, 0)
                else -> javaClass.getResource("/chart.json")!!.readText()
            }
        }, jar, { 0 }, {})
        val client = Yahoo(session) { error("Unexpected fallback") }
        assertEquals(102.5, client.quote(defaults.first())!!.price, 0.0)
        assertEquals(listOf("fc.yahoo.com", "query1.finance.yahoo.com", "query1.finance.yahoo.com", "query2.finance.yahoo.com"), hosts)
    }

    @Test fun rejectsHtmlInsteadOfUsingAnErrorPageAsACrumb() {
        val jar = SessionCookies()
        val session = YahooSession({ url ->
            if (url.host == "fc.yahoo.com") { cookie(jar,url); "" } else "<html>Oops</html>"
        }, jar, { 0 }, {})
        assertThrows(IOException::class.java) { runBlocking { session.fetch(chart) } }
    }

    @Test fun googleMatchesListingAndUsesOnlyRegularSessionBars() {
        val html = javaClass.getResource("/google.html")!!.readText()
        val quote = GoogleFinance.quote(html,"VOO:NYSEARCA",42)
        assertEquals(669.37, quote.price, 0.0)
        assertEquals(679.48, quote.previous!!, 0.0)
        assertEquals(listOf(674.94, null, 669.37), quote.closes)
        assertThrows(IOException::class.java) { GoogleFinance.quote(html,"VOO:NASDAQ",42) }
        assertTrue(GoogleFinance.quote(html.substringBefore("<script id="),"VOO:NYSEARCA",42).closes.isEmpty())
    }

    @Test fun rssDecodesEscapedTitlesAndDropsUnsafeLinks() {
        val xml = """<rss><channel><item><title>S&amp;P 500</title><link>https://example.org/a</link>
            <pubDate>Fri, 4 Dec 2026 12:00:00 GMT</pubDate></item><item><title>Bad</title>
            <link>javascript:bad</link></item></channel></rss>"""
        val article = YahooRss.articles(xml).single()
        assertEquals("S&P 500", article.title)
        assertTrue(article.time > 0)
        assertThrows(IOException::class.java) { YahooRss.articles("<!DOCTYPE html>$xml") }
    }
}
