package info.zhuoyin.marketviewer

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class PortfolioTest {
    private val date = LocalDate.parse("2026-12-09")
    private val clock = Clock.fixed(date.atTime(12,0).atZone(eastern).toInstant(),eastern)
    private val nvda = defaults.first { it.symbol == "NVDA" }
    private val market = requireNotNull(marketSchedule(nvda,VenueInfo("NMS"),clock))

    @Test fun workedPortfolioUsesEachMetricsDollarBasis() {
        fun row(s: String, qty: Int, cost: Double, entry: String, price: Double, prev: Double, ye: Double?): Holding {
            val ticker = Ticker(s,s)
            val cached = ye?.let { YearEndClose(2025,"2025-12-31",it,date.toString()) }
            return holding(ticker,listOf(Lot("v1-$s",s,qty.toDouble(),cost,entry)),Quote(price,prev,emptyList(),0),market,date,cached)
        }
        val rows = listOf(row("NVDA",100,118.40,"2024-06-03",138.81,134.97,134.25),
            row("VOO",25,512.30,"2025-03-14",669.37,679.49,612.80),
            row("QQQ",12,455.0,"2024-11-20",590.20,588.10,520.40),
            row("AAPL",40,228.50,"2026-02-10",245.10,243.70,null),
            row("TSLA",15,410.00,"2025-12-01",352.40,360.0,445.0),
            row("AMD",30,142.0,date.toString(),143.10,140.0,null))
        val t = totals(rows + rows[0].copy(currency="CAD"))
        assertEquals(57080.65,t.value!!,.001)
        assertEquals(49657.50,t.cost!!,.001)
        assertEquals(131.20,t.today!!.amount,.001)
        assertEquals(2015.85,t.ytd!!.amount,.001)
        assertEquals(3.66,t.ytd.percent!!,.005)
        assertEquals(7423.15,t.open!!.amount,.001)
        assertEquals(14.95,t.open.percent!!,.005)
        assertNull(totals(emptyList()).value)
        assertNull(totals(listOf(rows.first().copy(ytd=null))).ytd)
    }

    @Test fun yearEndSelectsLastValidRegularCloseAndInvalidatesAfterSplit() {
        val body = """{"chart":{"result":[{"meta":{"symbol":"NVDA","exchangeTimezoneName":"America/New_York"},
            "timestamp":[1767105000,1767191400,1767364200],"indicators":{"quote":[{"close":[135,137,140]}],"adjclose":[{"adjclose":[1,2,3]}]}}]}}"""
        val ye = parseYearEnd(body,"NVDA",date,eastern)!!
        assertEquals(137.0,ye.close,0.0)
        assertEquals("2025-12-31",ye.date)
        assertNull(parseYearEnd(body,"VOO",date,eastern))
        val lot = Lot("v1-NVDA","NVDA",12.0,45.0,"2024-06-02")
        assertTrue(ye.usable(listOf(lot),date))
        val split = lot.adjust(listOf(SplitEvent("NVDA","2026-07-06",2.0,1.0)),date)
        assertFalse(ye.copy(fetchedOn="2026-06-01").usable(listOf(split),date))
        assertNull(holding(nvda,listOf(lot),null,market,date,null).today)
    }

    @Test fun staleThresholdUsesNewestWatchedResponseAfterForegroundAttempt() {
        val q = Quote(10.0,9.0,emptyList(),clock.millis()-STALE_AFTER_MS)
        val s = MarketState(tickers=listOf(nvda),snapshot=Snapshot(quotes=mapOf("NVDA" to q,"OTHER" to q.copy(fetched=clock.millis())),failed=setOf("NVDA")))
        assertNull(s.quoteBanner(clock.millis()-1,true))
        assertNull(s.quoteBanner(clock.millis(),false))
        assertEquals(QuoteBanner.Stale,s.quoteBanner(clock.millis(),true))
        assertEquals(QuoteBanner.Empty,s.copy(snapshot=Snapshot(failed=setOf("NVDA"))).quoteBanner(clock.millis(),true))
        assertTrue(needsWakeRefresh(s,clock))
        assertFalse(needsWakeRefresh(s.copy(snapshot=Snapshot(quotes=mapOf("NVDA" to q.copy(fetched=clock.millis())))),clock))
        assertFalse(needsWakeRefresh(s.copy(tickers=emptyList()),clock))
    }

    @Test fun chartUsesSelectedTradingDayCloseAndExchangeWindows() {
        val monday = market.venue.window(LocalDate.parse("2026-12-07"))
        fun local(stamp: Long) = Instant.ofEpochSecond(stamp).atZone(eastern).toLocalDateTime().toString()
        assertEquals("2026-12-06T21:00",local(monday.start))
        assertEquals("2026-12-07T20:00",local(monday.end))
        assertEquals("2026-11-27T17:00",local(market.venue.window(LocalDate.parse("2026-11-27")).end))
        val days = priorWindows(market.venue,market.venue.window(LocalDate.parse("2027-01-04")))
        assertEquals(5,days.size)
        assertEquals("2026-12-31",days.first().date.toString())
        assertEquals(.89,historicalGain(140.04,138.81)!!.percent!!,.005)
        assertNull(historicalGain(140.04,null))
    }
}
