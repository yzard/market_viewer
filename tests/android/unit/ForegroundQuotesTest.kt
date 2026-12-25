package info.zhuoyin.marketviewer

import java.time.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class ForegroundQuotesTest {
    private val ticker = Ticker("NVDA","NVIDIA")
    private fun clock(time: String) = Clock.fixed(LocalDateTime.parse("2026-12-07T$time").atZone(eastern).toInstant(),eastern)
    private fun schedule(time: String) = marketSchedule(ticker,VenueInfo(),clock(time))!!

    @Test fun sessionCadencesAndRetryCap() {
        assertEquals(listOf(30_000L,15_000L,10_000L,15_000L,null),
            listOf("02:00","08:00","10:00","17:00","20:15").map { schedule(it).quoteCadence() })
        assertEquals(15_000L,marketSchedule(Ticker("BTC-USD",""),VenueInfo(),clock("20:15"))!!.quoteCadence())
        assertEquals(listOf(30000L,60000L,120000L,300000L,300000L),(1..5).map { retryDelay(it,1.0) })
    }
    @Test fun batchPriceReusesSparkAndCannotBeOverwrittenByAnOlderTrade() {
        val now = clock("10:00")
        val cached = Quote(90.0,85.0,listOf(88.0,90.0),now.millis()-10000,marketTime=now.instant().epochSecond-10)
        val tick = cached.copy(price=92.0,closes=emptyList(),fetched=now.millis(),marketTime=now.instant().epochSecond)
        val merged = receivedQuote(ticker,cached,tick,now)
        assertEquals(listOf(88.0,90.0,92.0),merged.closes)
        assertEquals(92.0,merged.price,0.0)
        assertFalse(needsChart(cached,schedule("10:00"),null,now.millis()))
        assertTrue(needsChart(null,schedule("10:00"),null,now.millis()))
        assertEquals(merged,receivedQuote(ticker,merged,cached.copy(fetched=now.millis()+10),now))
        assertEquals(merged,receivedQuote(ticker,merged,cached,now))
    }

    @Test fun christmasEveCloseRepairsSparseLinesAndReusesCompleteHalfDay() {
        val now = Clock.fixed(Instant.parse("2026-12-25T01:42:00Z"),eastern)
        val spy = Ticker("SPY","")
        val venue = VenueInfo("PCX","ETF","America/New_York")
        val market = marketSchedule(spy,venue,now)!!
        assertEquals(1798135200L,market.window.close)
        val cached = Quote(740.23,734.44,listOf(738.62,738.43,738.84),now.millis(),
            venue=venue,marketTime=market.window.close)
        assertTrue(needsChart(cached,market,null,now.millis()))
        assertFalse(needsChart(cached,market,now.millis()-1000,now.millis()))
        val complete = cached.copy(closes=List(43) { if (it in 40..41) null else 739.80 })
        assertFalse(needsChart(complete,market,null,now.millis()))
        assertTrue(needsChart(complete.copy(closes=List(43) { if (it < 2) 740.0 else null }),market,null,now.millis()))
        assertEquals(complete,newest(complete,cached))
    }

    @Test fun pollingDoesNotStretchOneFiveMinuteBarAcrossTheSparkline() {
        val now = clock("10:02")
        val start = clock("10:00").instant().epochSecond
        val initial = Quote(90.0,85.0,List(7) { 90.0 },now.millis(),marketTime=start)
        val latest = (1..12).fold(initial) { old,step ->
            mergeQuote(old,initial.copy(price=90.0+step,closes=emptyList(),marketTime=start+10*step),schedule("10:02"))
        }
        assertEquals(7,latest.closes.size)
        assertEquals(102.0,latest.closes.last()!!,0.0)
    }

    @Test fun timestampsPinBarsToTheSessionEvenWithGapsAndDelayedPrices() {
        val market = schedule("12:00")
        val start = market.window.regular
        val body = """{"chart":{"result":[{"meta":{"regularMarketPrice":92,"regularMarketTime":${start+1800}},
            "timestamp":[$start,${start+300},${start+1800}],
            "indicators":{"quote":[{"close":[89,90,92]}]}}]}}"""
        val row = YahooParser.chart(body,clock("10:00").millis())!!
        assertArrayEquals(floatArrayOf(0f,5f/390,30f/390),row.sparkPositions(market),.00001f)
        val tick = row.copy(price=93.0,marketTime=start+1810,closes=emptyList(),sparkTimes=emptyList())
        val updated = mergeQuote(row,tick,market)
        assertEquals(listOf(start,start+300,start+1810),updated.sparkTimes)
        val next = mergeQuote(updated,tick.copy(price=94.0,marketTime=start+2100),market)
        assertArrayEquals(floatArrayOf(0f,5f/390,1810f/23400,35f/390),next.sparkPositions(market),.00001f)
        assertEquals(30f/390,row.copy(sparkTimes=emptyList()).sparkPositions(market).last(),.00001f)
    }

    @Test fun earlyCloseUsesItsOwnWidthAndPremarketKeepsThePriorDay() {
        val now = Clock.fixed(Instant.parse("2026-12-24T16:15:00Z"),eastern)
        val half = marketSchedule(ticker,VenueInfo("NMS"),now)!!
        val start = half.window.regular
        val row = Quote(92.0,89.0,listOf(90.0,92.0),now.millis(),marketTime=start+6300)
        assertEquals(.5f,row.sparkPositions(half).last(),.00001f)
        assertEquals(0f,row.copy(marketTime=start).sparkPositions(half).last(),.00001f)
        val close = row.copy(marketTime=half.window.close)
        assertEquals(.5f,close.sparkPositions(half).last(),.00001f)
        val closed = marketSchedule(ticker,VenueInfo("NMS"),Clock.offset(now,Duration.ofHours(2)))
        assertEquals(1f,close.sparkPositions(closed).last(),.00001f)
        val pre = marketSchedule(ticker,VenueInfo("NMS"),Clock.offset(now,Duration.ofDays(4).minusHours(3)))
        assertEquals(1f,close.sparkPositions(pre).last(),.00001f)
    }

    @Test fun stoppedPollDoesNotFetchAgain() = runBlocking {
        var calls = 0
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            ForegroundPoller(clock("10:00")).run(listOf(ticker), { Snapshot() }, { calls++; emptyMap() }, {}, {})
        }
        job.cancelAndJoin()
        assertEquals(1,calls)
    }
    @Test fun regularTicksMergeOnlyChangedQuotesIntoLoadedData() = runBlocking {
        val start = clock("10:00")
        var elapsed = 0L
        val now = object : Clock() {
            override fun instant(): Instant = start.instant().plusMillis(elapsed)
            override fun getZone(): ZoneId = eastern
            override fun withZone(zone: ZoneId): Clock = Clock.offset(start.withZone(zone), Duration.ofMillis(elapsed))
        }
        val baseline = Quote(90.0, 85.0, listOf(88.0, 90.0), start.millis(),
            marketTime = start.instant().epochSecond, yearHigh = 100.0)
        var row = baseline
        val bar = Candle(start.instant().epochSecond, 88.0, 92.0, 87.0, 90.0, 100)
        var chart = row.dayWithoutCandles(ticker).copy(bars = listOf(bar))
        val calls = mutableListOf<Long>()
        var changes = 0
        val poller = ForegroundPoller(now) { duration ->
            elapsed += duration
            if (calls.size == 3) throw CancellationException("Test session ended")
        }
        try {
            poller.run(listOf(ticker), { Snapshot(quotes = mapOf(ticker.symbol to row)) }, { due ->
                assertEquals(listOf(ticker), due)
                calls += elapsed
                val incoming = if (calls.size == 1) baseline else baseline.copy(
                    price = 91.0, marketTime = start.instant().epochSecond + 10, yearHigh = null)
                mapOf(ticker.symbol to incoming.copy(fetched = now.millis()))
            }, { batch ->
                val merged = mergeQuote(row, batch.getValue(ticker.symbol), marketSchedule(ticker, VenueInfo(), now))
                if (merged !== row) {
                    changes++
                    row = merged
                    chart = chart.mergeTick(row, marketSchedule(ticker, VenueInfo(), now)!!)
                }
            }, {})
        } catch (_: CancellationException) { }
        assertEquals(listOf(0L, 10_000L, 20_000L), calls)
        assertEquals(1, changes)
        assertEquals(100.0, row.yearHigh)
        assertEquals(listOf(bar.copy(close = 91.0)), chart.bars)
    }

    @Test fun unchangedQuoteReusesStateAndChangedQuoteKeepsStaticFields() {
        val old = Quote(90.0,85.0,listOf(87.0,90.0),1,yearHigh = 100.0)
        assertSame(old,mergeQuote(old,old.copy(fetched = 2),schedule("10:00")))
        val merged = mergeQuote(old,old.copy(price = 91.0, fetched = 2, yearHigh = null),schedule("10:00"))
        assertEquals(100.0,merged.yearHigh)
        assertEquals(listOf(87.0,90.0,91.0),merged.closes)
    }
    @Test fun scaleReusesAxesInsideDomainAndExpandsForSpike() {
        val scale = PriceScale()
        val initial = scale.bounds(89.0..92.0)
        assertSame(initial,scale.bounds(89.0..91.0))
        assertTrue(scale.bounds(89.0..120.0).endInclusive > 120.0)
    }

    @Test fun inScaleAndSpikeUpdateOnlyTailAndRespectSession() {
        val market = schedule("10:04")
        val time = clock("10:00").instant().epochSecond
        val bar = Candle(time,90.0,92.0,89.0,90.0,100)
        val q = Quote(91.0,85.0,emptyList(),1,marketTime = time+60)
        val history = q.dayWithoutCandles(ticker).copy(bars = listOf(bar.copy(time=time-300),bar))
        val inside = history.mergeTick(q,market)
        assertSame(history.bars.first(),inside.bars.first())
        assertEquals(bar.copy(close = 91.0),inside.bars.last())
        assertEquals(110.0,history.mergeTick(q.copy(price=110.0),market).bars.last().high,0.0)
        assertSame(history,history.mergeTick(q,schedule("02:00")))
    }
}
