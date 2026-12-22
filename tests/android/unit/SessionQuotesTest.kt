package info.zhuoyin.marketviewer

import java.time.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class SessionQuotesTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-07T02:25:00Z"),eastern)
    private val market = marketSchedule(Ticker("NVDA",""),VenueInfo("NMS"),clock)!!
    private fun fixture(name: String) = javaClass.getResource("/overnight-$name")!!.readText()

    @Test fun yahooPreservesTheRegularCloseAndReadsOvernightFieldsAsAUnit() {
        val quote = batchQuotes(fixture("yahoo.json"),0,clock).getValue("NVDA")
        assertEquals(138.81,quote.price,0.0)
        assertEquals(140.05,quote.regularOpen!!,0.0)
        assertEquals(150.57,quote.previous!!,0.0)
        assertEquals(SessionPrint(Session.OVERNIGHT,138.06,1796610059,"BOATS Real Time Price",-0.75,-0.5403069),quote.print)
        assertEquals("NMS",quote.venue.exchange)
        val stale = fixture("yahoo.json").replace("1796610059","1796418001")
        assertNull(batchQuotes(stale,0,clock).getValue("NVDA").print)
    }

    @Test fun nasdaqRequiresTheCorrectSymbolSessionAndTradeTime() {
        val body = fixture("nasdaq.json")
        val print = NasdaqSales.quote(body,"NVDA",market)!!
        assertEquals(138.28,print.price,0.0)
        assertEquals(-0.35,print.change!!,.000001)
        assertEquals("Nasdaq last sale",print.source)
        assertNull(NasdaqSales.quote(body,"VOO",market))
        assertNull(NasdaqSales.quote(body.replace("Global Trading Session","Closed"),"NVDA",market))
        assertNull(NasdaqSales.quote(body.replace("Dec 6","Dec 4"),"NVDA",market))
    }

    @Test fun googleRequiresMatchingListingVisiblePriceAndOvernightMinute() {
        val html = fixture("google.html")
        val print = GoogleFinance.overnight(html,"NVDA:NASDAQ",market)!!
        assertEquals(138.0,print.price,0.0)
        assertEquals(1796609911,print.time)
        assertEquals("Google Finance",print.source)
        assertNull(GoogleFinance.overnight(html,"VOO:NYSEARCA",market))
        assertNull(GoogleFinance.overnight(html.replace("9:18","8:18"),"NVDA:NASDAQ",market))
        assertNull(GoogleFinance.overnight(html.replace("138.00","133.00"),"NVDA:NASDAQ",market))
    }

    @Test fun nasdaqWallTimeAndVisibleLabelMustAgree() {
        val body = """{"data":{"symbol":"NVDA","timeAsOf":"Dec 6, 2026 9:20 PM ET","chart":[
            {"x":1796590800000,"y":136.05,"z":{"dateTime":"9:00 PM ET"}},
            {"x":1796590860000,"y":137.09,"z":{"dateTime":"9:01 PM ET"}}]}}"""
        assertEquals(listOf(LastSale(market.window.start,136.05),LastSale(market.window.start+60,137.09)),NasdaqSales.chart(body,"NVDA",market))
        assertEquals(1,NasdaqSales.chart(body.replace("9:00 PM","4:00 PM"),"NVDA",market).size)
        assertTrue(NasdaqSales.chart(body.replace("Dec 6","Dec 4"),"NVDA",market).isEmpty())
        assertTrue(NasdaqSales.chart(body,"VOO",market).isEmpty())
    }

    @Test fun priceIsPublishedBeforeSlowFallbackAndOverlappingPollDoesNotRefetch() = runBlocking {
        val jar = SessionCookies()
        var requests = 0
        val session = YahooSession({ url ->
            when (url.encodedPath) {
                "/" -> {
                    jar.saveFromResponse(url,listOf(okhttp3.Cookie.Builder().name("session").value("test").domain("yahoo.com").build()))
                    ""
                }
                "/v1/test/getcrumb" -> "test"
                else -> { requests++; fixture("yahoo.json") }
            }
        },jar,{ clock.millis() },{})
        val waiting = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val progress = CompletableDeferred<Quote>()
        val client = Yahoo(session) {
            waiting.complete(Unit)
            release.await()
            throw java.io.IOException("unavailable")
        }
        val ticker = Ticker("NVDA","")
        val work = async {
            client.quoteBatches(listOf(ticker,Ticker("AMD","")),clock,false) {
                progress.complete(it.getValue("NVDA"))
            }
        }
        withTimeout(5000) {
            waiting.await()
            assertEquals(138.81,progress.await().price,0.0)
            assertFalse(work.isCompleted)
            assertEquals(progress.await(),client.sessionQuotes(listOf(ticker),clock,true)["NVDA"])
            assertEquals(1,requests)
        }
        release.complete(Unit)
        assertEquals(setOf("NVDA"),work.await().keys)
    }

    @Test fun foregroundAndWidgetShareFreshRowsAndOnlyRequestMissingSymbols() = kotlinx.coroutines.runBlocking {
        val jar = SessionCookies()
        val requests = mutableListOf<String>()
        val session = YahooSession({ url ->
            when (url.encodedPath) {
                "/" -> {
                    jar.saveFromResponse(url,listOf(okhttp3.Cookie.Builder().name("session").value("test").domain("yahoo.com").build()))
                    ""
                }
                "/v1/test/getcrumb" -> "test"
                else -> {
                    val symbols = requireNotNull(url.queryParameter("symbols"))
                    requests += symbols
                    fixture("yahoo.json").replace("NVDA",symbols.substringAfterLast(','))
                }
            }
        },jar,{ clock.millis() },{})
        val client = Yahoo(session) { throw java.io.IOException("offline") }
        val ticker = Ticker("NVDA","")
        val first = client.sessionQuotes(listOf(ticker,ticker),clock,true)
        val next = client.sessionQuotes(listOf(ticker,Ticker("AMD","")),Clock.offset(clock,Duration.ofSeconds(1)),false)
        assertEquals(first.getValue("NVDA").fetched,next.getValue("NVDA").fetched)
        client.sessionQuotes(listOf(ticker),Clock.offset(clock,Duration.ofSeconds(10)),true)
        assertEquals(listOf("NVDA","AMD","NVDA"),requests)
    }

    @Test fun missingRowsDoNotImmediatelyRepeatAtLaunchAndBatchesStopAtFifty() = runBlocking {
        val jar = SessionCookies()
        val sizes = mutableListOf<Int>()
        val session = YahooSession({ url ->
            when (url.encodedPath) {
                "/" -> {
                    jar.saveFromResponse(url,listOf(okhttp3.Cookie.Builder().name("session").value("test").domain("yahoo.com").build()))
                    ""
                }
                "/v1/test/getcrumb" -> "test"
                else -> {
                    sizes += requireNotNull(url.queryParameter("symbols")).split(',').size
                    """{"quoteResponse":{"result":[]}}"""
                }
            }
        },jar,{ clock.millis() },{})
        val client = Yahoo(session) { throw java.io.IOException("offline") }
        val weekend = Clock.fixed(Instant.parse("2026-12-05T17:00:00Z"),eastern)
        val symbols = (1..51).map { Ticker("TEST$it","") }
        client.sessionQuotes(symbols,weekend,false)
        client.sessionQuotes(symbols,weekend,true)
        client.sessionQuotes(symbols.take(1),Clock.offset(weekend,Duration.ofSeconds(6)),true)
        assertEquals(listOf(50,1,1),sizes)
    }

    @Test fun batchFallsBackPerSymbolAndKeepsRegularFields() = kotlinx.coroutines.runBlocking {
        val jar = SessionCookies()
        var batches = 0
        val urls = mutableListOf<String>()
        val session = YahooSession({ url ->
            when (url.encodedPath) {
                "/" -> {
                    jar.saveFromResponse(url,listOf(okhttp3.Cookie.Builder().name("session").value("test")
                        .domain("yahoo.com").build()))
                    ""
                }
                "/v1/test/getcrumb" -> "test"
                else -> {
                    batches++
                    assertEquals("true",url.queryParameter("overnightPrice"))
                    fixture("yahoo.json").replace("1796610059","1796418001")
                }
            }
        },jar,{ 0 },{})
        var nasdaq = fixture("nasdaq.json")
        val client = Yahoo(session) { url ->
            urls += url.host
            when (url.host) {
                "api.nasdaq.com" -> nasdaq
                "www.google.com" -> fixture("google.html")
                else -> error("Unexpected provider")
            }
        }
        var pollingClock = clock
        suspend fun one() = client.sessionQuotes(listOf(Ticker("NVDA","")),pollingClock).getValue("NVDA")
        val freshest = one().print
        assertEquals("Nasdaq last sale",freshest?.source)
        assertEquals(listOf("api.nasdaq.com"),urls)
        nasdaq = nasdaq.replace("Global Trading Session","Closed")
        pollingClock = java.time.Clock.offset(clock,java.time.Duration.ofMinutes(1))
        val refreshed = one()
        assertEquals(freshest, refreshed.print) // The Google fallback has an older trade.
        assertEquals(138.81,refreshed.price,0.0)
        assertEquals(listOf("api.nasdaq.com","api.nasdaq.com","www.google.com"),urls)
        assertEquals(freshest, one().print) // Same result inside the fallback throttle.
        assertEquals(2,batches)
    }

    @Test fun fridayCandlesStayOutsideMondayAndWeekLabelsUseTheTradeDate() {
        val times = "1796418000,1796608800,1796619600"
        val body = """{"chart":{"result":[{"meta":{"symbol":"NVDA","exchangeName":"NMS","regularMarketPrice":138.81},
            "timestamp":[$times],"indicators":{"quote":[{"open":[1,2,3],"high":[1,2,3],"low":[1,2,3],"close":[1,2,3]}]}}]}}"""
        val day = parseHistory(body,ChartRange.Day)!!
        assertEquals(listOf(1796608800L),day.barsIn(market).map { it.time })
        val week = parseHistory(body,ChartRange.Week)!!
        assertEquals(listOf("Fri","Mon","Mon"),week.bars.map { week.axisLabel("NVDA",it.time) })
    }

    @Test fun partialYahooBarsCannotCreateOvernightCandles() {
        val body = """{"chart":{"result":[{"meta":{"symbol":"NVDA","exchangeName":"NMS","regularMarketPrice":138.81},
            "timestamp":[1796608800],"indicators":{"quote":[{"close":[136.05]}]}}]}}"""
        assertTrue(parseHistory(body,ChartRange.Day)!!.bars.isEmpty())
    }
}
