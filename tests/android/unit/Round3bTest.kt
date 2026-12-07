package info.zhuoyin.marketviewer

import java.time.Clock
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class Round3bTest {
    private val ticker = Ticker("NVDA","NVIDIA")
    private fun clock(at: String) = Clock.fixed(LocalDateTime.parse(at).atZone(eastern).toInstant(),eastern)
    private fun market(at: String, exchange: String = "NMS") =
        requireNotNull(marketSchedule(ticker,VenueInfo(exchange),clock(at)))
    private val overnight = market("2026-12-06T21:25")
    private fun fixture(name: String) = javaClass.getResource("/$name.json")!!.readText()

    @Test fun chartQueriesSelectLatestActualPrintThenMostCompleteSeries() = runBlocking {
        val default = fixture("nasdaq-chart-default")
        val real = fixture("nasdaq-chart-real")
        suspend fun load(first: String, second: String): List<LastSale> {
            val requests = mutableListOf<String?>()
            val yahoo = Yahoo(YahooSession({ error("Unexpected Yahoo request") },SessionCookies(),{ 0 },{})) { url ->
                requests += url.queryParameter("charttype")
                if (requests.size == 1) first else second
            }
            val points = yahoo.lastSales(ticker,VenueInfo("NMS"),overnight).last()
            assertEquals(listOf(null,"real"),requests)
            return points
        }
        val expected = NasdaqSales.chart(real,"NVDA",overnight)
        val newerSingleton = default.replace("1796590800000","1796590920000").replace("9:00 PM","9:02 PM")
        assertEquals(NasdaqSales.chart(newerSingleton,"NVDA",overnight),load(real,newerSingleton))
        assertEquals(expected,load(default,real))
        assertEquals(expected,load(real,default))
        assertEquals(expected,load(real,real.replace("9:00 PM ET","4:00 PM ET")))
        assertEquals(expected,load("{}",real))
        assertEquals(expected,load(real,"{}"))
    }

    @Test fun chartStreamsTheDefaultResponseBeforeTheRealRequestReturns() = runBlocking {
        val realGate = CountDownLatch(1)
        val standard = fixture("nasdaq-chart-default")
        val real = fixture("nasdaq-chart-real")
        val yahoo = Yahoo(YahooSession({ error("Unexpected Yahoo request") }, SessionCookies(), { 0 }, {})) { url ->
            if (url.queryParameter("charttype") == null) standard else {
                check(realGate.await(5, TimeUnit.SECONDS))
                real
            }
        }
        val updates = Channel<List<LastSale>>(Channel.UNLIMITED)
        val job = launch { yahoo.lastSales(ticker, VenueInfo("NMS"), overnight).collect { updates.send(it) } }
        try {
            assertEquals(NasdaqSales.chart(standard, "NVDA", overnight), withTimeout(3000) { updates.receive() })
        } finally {
            realGate.countDown()
        }
        assertEquals(NasdaqSales.chart(real, "NVDA", overnight), withTimeout(3000) { updates.receive() })
        job.join()
    }

    @Test fun chartRateLimitStopsSecondRequestAndNextRefresh() = runBlocking {
        var calls = 0
        val yahoo = Yahoo(YahooSession({ error("Unexpected Yahoo request") },SessionCookies(),{ 0 },{})) {
            calls++
            throw HttpFailure(429,90_000)
        }
        repeat(2) { assertTrue(yahoo.lastSales(ticker,VenueInfo("NMS"),overnight).last().isEmpty()) }
        assertEquals(1,calls)
    }

    @Test fun staleStartsOneSecondBeyondTenMinutesOfHeaderLag() {
        val end = NasdaqSales.chart(fixture("nasdaq-chart-real"),"NVDA",overnight).last().time
        assertFalse(staleSales(end,end-30))
        assertFalse(staleSales(end,end+600))
        assertTrue(staleSales(end,end+601))
        assertFalse(staleSales(null,end))
        assertFalse(staleSales(end,null))
    }

    @Test fun liveChartOnlyAndReplayShareRegularStatsAndIdleReadout() {
        val chart = parseHistory(fixture("nvda-dec4"),ChartRange.Day)!!
        val live = batchQuotes(fixture("overnight-yahoo"),0,clock("2026-12-06T21:25")).getValue("NVDA")
        val replayTime = market("2027-01-18T14:00").window.close
        val cases = listOf(
            regularSession(null,live,eastern) to "Fri Dec 4",
            regularSession(null,YahooParser.chart(fixture("nvda-dec4"),0),eastern) to "Fri Dec 4",
            regularSession(chart.copy(open = 139.595, firstBarOpen = true),live,eastern) to "Fri Dec 4",
            regularSession(chart,null,eastern) to "Fri Dec 4",
            regularSession(chart.copy(marketTime = replayTime),live,eastern) to "Fri Jan 15",
        )
        for ((stats,date) in cases) {
            assertEquals("Regular session · $date",stats!!.label)
            assertEquals(listOf(140.05,141.18,136.51,138.81,150.57),listOf(stats.open,stats.high,stats.low,stats.close,stats.previous))
            assertEquals(345830899L,stats.volume)
            assertEquals("O 140.05  H 141.18  L 136.51  C 138.81",readoutText(stats,null,null))
            assertFalse(stats.firstBarOpen)
            assertEquals("O 133.63  H 133.63  L 133.63  C 133.63",readoutText(stats,chart.bars.last(),null))
            assertEquals("Last 137.09",readoutText(stats,null,LastSale(overnight.window.start,137.09)))
        }
        val newDay = regularSession(chart,live.copy(marketTime = replayTime,regularOpen = null),eastern)!!
        assertNull(newDay.open)
    }

    @Test fun missingOfficialOpenUsesFirstRegularBarBeforeRollup() {
        val body = fixture("nvda-dec4").replace("\"regularMarketOpen\":140.05,","")
        val chart = parseHistory(body,ChartRange.Day)!!
        val stats = regularSession(chart,null,eastern)!!
        assertEquals(139.595,stats.open!!,.00001)
        assertTrue(stats.firstBarOpen)
        assertEquals("O 139.60  H 141.18  L 136.51  C 138.81",readoutText(stats,null,null))
    }

    @Test fun holidayWeekendPauseAndEarlyCloseHeaderMatrix() {
        val rows = mapOf(
            "2026-12-07T20:30" to "Paused · Tue Dec 8 trading day starts 9:00 PM tonight",
            "2026-12-08T20:30" to "Paused · Wed Dec 9 trading day starts 9:00 PM tonight",
            "2026-12-09T20:30" to "Paused · Thu Dec 10 trading day starts 9:00 PM tonight",
            "2026-12-10T20:30" to "Paused · Fri Dec 11 trading day starts 9:00 PM tonight",
            "2026-12-04T20:30" to "Mon Dec 7 trading day starts Sun 9:00 PM",
            "2026-12-05T12:00" to "Mon Dec 7 trading day starts Sun 9:00 PM",
            "2026-12-06T12:00" to "Mon Dec 7 trading day starts 9:00 PM tonight",
            "2027-01-17T14:00" to "Holiday weekend · Tue Jan 19 trading day starts Mon Jan 18, 9:00 PM",
            "2027-01-18T14:00" to "Holiday · Tue Jan 19 trading day starts 9:00 PM tonight",
            "2026-12-24T18:00" to "Holiday · Mon Dec 28 trading day starts Sun Dec 27, 9:00 PM",
            "2026-12-25T14:00" to "Holiday · Mon Dec 28 trading day starts Sun 9:00 PM",
            "2027-01-01T14:00" to "Holiday · Mon Jan 4 trading day starts Sun 9:00 PM",
            "2026-11-25T20:30" to "Holiday · Fri Nov 27 trading day starts Thu Nov 26, 9:00 PM",
            "2026-11-26T14:00" to "Holiday · Fri Nov 27 trading day starts 9:00 PM tonight",
            "2026-11-27T14:00" to "Fri Nov 27 trading day · Fri 2:00 PM EST · Ends 5:00 PM",
            "2026-11-27T17:00" to "Mon Nov 30 trading day starts Sun 9:00 PM",
        )
        rows.forEach { (at,expected) -> assertEquals(at,expected,market(at).detailDayLine(false, null)) }
    }

    @Test fun handoffHeaderAndLatestEligibleTradeForBothVenues() {
        for (venue in listOf("NMS","PCX")) {
            for (time in listOf("03:54:59","03:55:00","03:59:59","04:00:00")) {
                val m = market("2026-12-07T$time",venue)
                assertEquals(if (time == "04:00:00") "Pre-Market" else "Overnight",m.session.label)
                assertEquals("Mon Dec 7 trading day · Mon ${if (time == "04:00:00") "4:00" else time.take(5).trimStart('0')} AM EST",m.detailDayLine(false, null))
                assertEquals(time < (if (venue == "NMS") "03:55:00" else "04:00:00"),m.accepts(m.now.toEpochSecond(),Session.OVERNIGHT))
                assertEquals(time == "04:00:00",m.accepts(m.now.toEpochSecond(),Session.PRE_MARKET))
            }
        }
    }

    @Test fun widgetDateAndPerSizeOvernightCaptionsSurviveMidnight() {
        val close = "Close · Fri Dec 4"
        for (at in listOf("2026-12-06T21:00","2026-12-06T23:59","2026-12-07T00:00")) {
            val m = market(at)
            assertEquals("Dec 7",m.widgetDate)
            fun footer(width: Int,size: WidgetSize) = widgetCaption(Cell(width,162,size),m,close,"Sun 10:01 PM")
            assertEquals("☾ Overnight" to "Close · Fri Dec 4",footer(168,WidgetSize.Small))
            assertEquals("☾ Night" to "Fri Dec 4",footer(132,WidgetSize.Small))
            assertEquals("☾ Mon Dec 7 trading day · Close · Fri Dec 4" to "Sun 10:01 PM ↻",footer(336,WidgetSize.Medium))
            assertEquals("☾ Dec 7 trading day · Fri Dec 4" to "Sun 10:01 PM ↻",footer(268,WidgetSize.Medium))
            for (width in listOf(268,336))
                assertEquals("Close · Fri Dec 4" to "☾ Mon Dec 7 trading day",footer(width,WidgetSize.Large))
            val zh = m.copy(locale = java.util.Locale.SIMPLIFIED_CHINESE)
            assertEquals("☾ 12/7 周一交易日 · 收盘 · 12/4 周五",
                widgetCaption(Cell(268,162,WidgetSize.Medium),zh,"收盘 · 12/4 周五","周日 22:01").first)
        }
        assertEquals("Jan 18",market("2027-01-18T14:00").widgetDate)
    }
}
