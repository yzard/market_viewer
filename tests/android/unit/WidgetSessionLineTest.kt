package info.zhuoyin.marketviewer

import java.time.Clock
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class WidgetSessionLineTest {
    private val ticker = Ticker("NVDA", "NVIDIA Corporation")
    private val venue = VenueInfo("NMS")
    private fun clock(at: String) = Clock.fixed(LocalDateTime.parse(at).atZone(eastern).toInstant(), eastern)
    private fun quote(session: Session, clock: Clock) = Quote(100.0, 90.0, emptyList(), clock.millis(),
        venue = venue, print = SessionPrint(session, 101.25, clock.instant().epochSecond, "fixture"))

    @Test fun currentSessionAndWidthSelectTheMarkerPriceAndPercentage() {
        for ((session, at) in listOf(Session.OVERNIGHT to "2026-12-06T22:48",
                Session.PRE_MARKET to "2026-12-07T08:00", Session.AFTER_HOURS to "2026-12-07T17:00")) {
            val now = clock(at)
            val quote = quote(session, now)
            val schedule = marketSchedule(ticker, venue, now)
            for (level in 0..5) {
                val line = sessionLine(quote, schedule, level)
                assertEquals(session, line?.session)
                assertEquals(if (level == 0) "101.25 +1.25%" else "101.25", line?.text)
            }
        }
    }

    @Test fun inactiveMissingAndStalePrintsLeaveTheSubtitleEmpty() {
        val now = clock("2026-12-06T22:48")
        val overnight = quote(Session.OVERNIGHT, now)
        val active = marketSchedule(ticker, venue, now)
        assertNull(sessionLine(null, active, 0))
        assertNull(sessionLine(overnight.copy(print = null), active, 0))
        for (at in listOf("2026-12-07T12:00", "2026-12-07T20:30", "2026-12-07T22:48",
                "2026-12-12T12:00", "2026-12-25T12:00")) {
            assertNull(sessionLine(overnight, marketSchedule(ticker, venue, clock(at)), 0))
        }
    }
}
