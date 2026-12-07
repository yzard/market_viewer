package info.zhuoyin.marketviewer

import java.time.Clock
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class HandoffTest {
    private fun clock(time: String) = Clock.fixed(LocalDateTime.parse("2026-12-07T$time").atZone(eastern).toInstant(), eastern)
    private fun market(time: String, exchange: String) =
        requireNotNull(marketSchedule(Ticker(if (exchange == "PCX") "VOO" else "NVDA", ""), VenueInfo(exchange), clock(time)))
    private fun print(session: Session, time: String, price: Double) =
        SessionPrint(session, price, clock(time).instant().epochSecond, "fixture")

    @Test fun lastEligiblePrintSurvivesMissesAcrossHandoff() {
        for (exchange in listOf("NMS", "PCX")) {
            val overnight = print(Session.OVERNIGHT, "03:54:00", 137.02)
            val lastArca = print(Session.OVERNIGHT, "03:59:59", 137.58)
            val base = Quote(138.81, 140.0, emptyList(), 1, venue = VenueInfo(exchange))
            var held = mergeQuote(null, base.copy(print = overnight), market("03:54:00", exchange))
            assertEquals(overnight, held.print)
            val gap = market("03:56:00", exchange)
            repeat(3) {
                for (candidate in listOf(null, overnight.copy(time = overnight.time - 1), lastArca)) {
                    held = mergeQuote(held, base.copy(print = candidate), gap)
                    assertEquals(overnight, held.activePrint(gap))
                }
            }
            val last = market("03:59:59", exchange)
            held = mergeQuote(held, base.copy(print = lastArca), last)
            assertEquals(if (exchange == "PCX") lastArca else overnight, held.activePrint(last))
            val waiting = market("04:00:03", exchange)
            repeat(2) {
                held = mergeQuote(held, base.copy(print = lastArca), waiting)
                assertNull(held.activePrint(waiting))
                assertEquals(Session.PRE_MARKET, waiting.waitingSession(held))
                assertNull(Cell(168,162,WidgetSize.Small).sessionLine(held,waiting,false))
                for (size in listOf(WidgetSize.Medium,WidgetSize.Large)) {
                    assertEquals("☀ Pre · Awaiting quote", Cell(336,162,size).sessionLine(held,waiting,false)?.text)
                    assertEquals("☀ Pre · Awaiting", Cell(268,162,size).sessionLine(held,waiting,false)?.text)
                    assertEquals("☀ 盘前 · 等待报价", Cell(268,162,size).sessionLine(held,waiting,true)?.text)
                }
            }
            val open = market("04:00:36", exchange)
            val pre = print(Session.PRE_MARKET, "04:00:36", 139.40)
            held = mergeQuote(held, base.copy(print = pre), open)
            for (candidate in listOf(null, lastArca, pre.copy(time = pre.time - 1))) {
                held = mergeQuote(held, base.copy(print = candidate), open)
                assertEquals(pre, held.activePrint(open))
                assertNull(open.waitingSession(held))
            }
        }
    }
}
