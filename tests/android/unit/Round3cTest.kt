package info.zhuoyin.marketviewer

import java.time.Clock
import java.time.LocalDateTime
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class Round3cTest {
    private val ticker = Ticker("NVDA", "NVIDIA")
    private val clock = Clock.fixed(LocalDateTime.parse("2026-12-06T22:48").atZone(eastern).toInstant(), eastern)

    @Test fun appLanguageControlsMarketDates() {
        val market = requireNotNull(marketSchedule(ticker, VenueInfo("NMS"), clock))
        val english = Language.English.resolve(Locale.CHINA)
        val chinese = Language.Chinese.resolve(Locale.US)
        assertEquals("December 6", market.now.format(english.dateFormat("MMMM d")))
        assertEquals("12月6日", market.now.format(chinese.dateFormat("MMMM d")))
        assertEquals("Mon Dec 7 trading day · Sun 10:48 PM EST", market.copy(locale = english).listStatus(false))
        assertEquals("12月7日 周一交易日 · 周日 22:48 美东时间", market.copy(locale = chinese).listStatus(false))
        assertEquals(chinese, Language.System.resolve(Locale.TAIWAN))
        assertEquals(english, Language.System.resolve(Locale.GERMANY))
    }

    @Test fun winterAndSummerUseTheSameChineseZoneName() {
        for ((date, abbreviation) in listOf("2026-07-06" to "EDT", "2026-12-07" to "EST")) {
            val instant = LocalDateTime.parse("${date}T04:00").atZone(eastern).toInstant()
            val en = requireNotNull(marketSchedule(ticker, VenueInfo("NMS"), Clock.fixed(instant,eastern)))
            val zh = en.copy(locale = Locale.SIMPLIFIED_CHINESE)
            assertTrue(en.timeLabel().endsWith(abbreviation))
            assertTrue(zh.listStatus(false).endsWith("04:00 美东时间"))
            assertEquals("美东", zh.zoneLabel(instant.epochSecond,true))
            assertTrue(en.listStatus(true).contains(" trading day · "))
            assertTrue(zh.listStatus(true).contains("交易日 · "))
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
