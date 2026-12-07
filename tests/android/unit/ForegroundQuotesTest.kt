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
    @Test fun stoppedPollDoesNotFetchAgain() = runBlocking {
        var calls = 0
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            ForegroundPoller(clock("10:00")).run(listOf(ticker), { Snapshot() }, { calls++; emptyMap() }, {}, {})
        }
        job.cancelAndJoin()
        assertEquals(1,calls)
    }
    @Test fun unchangedQuoteReusesStateAndChangedQuoteKeepsStaticFields() {
        val old = Quote(90.0,85.0,listOf(87.0,90.0),1,yearHigh = 100.0)
        assertSame(old,mergeQuote(old,old.copy(fetched = 2),true))
        val merged = mergeQuote(old,old.copy(price = 91.0, fetched = 2, yearHigh = null),true)
        assertEquals(100.0,merged.yearHigh)
        assertEquals(listOf(87.0,90.0,91.0),merged.closes)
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
