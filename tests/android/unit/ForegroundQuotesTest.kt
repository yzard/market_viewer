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
