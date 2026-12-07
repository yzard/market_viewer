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
            val (glyph, full, short, zh) = when (session) {
                Session.OVERNIGHT -> listOf("☾", "Overnight", "Night", "夜盘")
                Session.PRE_MARKET -> listOf("☀", "Pre", "Pre", "盘前")
                else -> listOf("◐", "Post", "Post", "盘后")
            }
            for (chinese in listOf(false, true)) {
                for (width in listOf(132, 168, 187, 188, 196, 240, 259, 260, 289, 290, 336)) {
                    val size = if (width < 240) WidgetSize.Small else WidgetSize.Medium
                    val cell = Cell(width, 162, size)
                    val tag = when {
                        width < 260 -> glyph
                        chinese -> "$glyph $zh"
                        width < 290 -> "$glyph $short"
                        else -> "$glyph $full"
                    }
                    assertEquals("$tag 101.25" + if (width >= 188) " +1.25%" else "",
                        cell.sessionLine(quote, schedule, chinese)?.text)
                }
            }
        }
    }

    @Test fun inactiveMissingAndStalePrintsLeaveTheSubtitleEmpty() {
        val now = clock("2026-12-06T22:48")
        val overnight = quote(Session.OVERNIGHT, now)
        for (size in listOf(WidgetSize.Small, WidgetSize.Medium)) {
            val cell = Cell(if (size == WidgetSize.Small) 168 else 336, 162, size)
            val active = marketSchedule(ticker, venue, now)
            assertNull(cell.sessionLine(null, active, false))
            assertNull(cell.sessionLine(overnight.copy(print = null), active, false))
            for (at in listOf("2026-12-07T12:00", "2026-12-07T20:30", "2026-12-07T22:48",
                    "2026-12-12T12:00", "2026-12-25T12:00")) {
                assertNull(cell.sessionLine(overnight, marketSchedule(ticker, venue, clock(at)), false))
            }
        }
    }
}
