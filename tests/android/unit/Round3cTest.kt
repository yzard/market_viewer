package info.zhuoyin.marketviewer

import java.time.Clock
import java.time.LocalDateTime
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class Round3cTest {
    private val ticker = Ticker("NVDA", "NVIDIA")
    private val clock = Clock.fixed(LocalDateTime.parse("2026-12-06T22:48").atZone(eastern).toInstant(), eastern)

    @Test fun chineseDefaultKeepsEnglishEditorialTradeAndWallDates() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.CHINA)
            val market = requireNotNull(marketSchedule(ticker, VenueInfo("NMS"), clock))
            assertEquals("December 6", market.now.format(editorialDateFormat))
            assertEquals("Mon Dec 7", market.tradeDate.format(tradeDayFormat))
            assertEquals("Sun 10:48 PM", market.now.format(widgetTimeFormat))
            assertEquals("Mon Dec 7 trading day · Sun 10:48 PM EST", market.listStatus(false))
            assertEquals("Mon Dec 7 day · Sun 10:48 PM", market.listStatus(true))
            assertEquals(market.listStatus(false), market.detailDayLine(false, null))
            val printTime = clock.instant().minusSeconds(120).epochSecond
            assertEquals("Mon Dec 7 trading day · Sun 10:46 PM EST", market.detailDayLine(false, printTime))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test fun closedFramesIdentifyTheNextTradingDayAndTheActualEvening() {
        val examples = mapOf(
            "2026-12-07T20:30" to "Tue Dec 8 starts 9 PM tonight · Mon 8:30 PM",
            "2026-12-05T14:00" to "Mon Dec 7 starts Sun 9 PM · Sat 2:00 PM",
            "2027-01-18T14:00" to "Holiday · Tue Jan 19 starts 9 PM tonight · Mon 2:00 PM",
            "2026-11-25T20:30" to "Holiday · Starts Thu 9 PM · Wed 8:30 PM"
        )
        for ((at, expected) in examples) {
            val fixed = Clock.fixed(LocalDateTime.parse(at).atZone(eastern).toInstant(), eastern)
            val market = requireNotNull(marketSchedule(ticker, VenueInfo("NMS"), fixed))
            assertEquals(at, expected, market.listStatus(true))
        }
    }

    @Test fun quoteOnlySnapshotSuppliesAnnualExtremesToStatistics() {
        val body = """{"quoteResponse":{"result":[{"symbol":"NVDA","regularMarketPrice":138.81,
            "fiftyTwoWeekHigh":153.13,"fiftyTwoWeekLow":75.61}]}}"""
        val snapshot = Snapshot(quotes = batchQuotes(body, clock.millis(), clock))
        val stats = requireNotNull(regularSession(null, snapshot.quotes[ticker.symbol], eastern))
        assertEquals(153.13, stats.yearHigh!!, 0.0)
        assertEquals(75.61, stats.yearLow!!, 0.0)
    }
}
