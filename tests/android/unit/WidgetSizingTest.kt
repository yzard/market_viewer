package info.zhuoyin.marketviewer

import java.time.Clock
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class WidgetSizingTest {
    @Test fun wholeRowsFillSmallCellsAtEveryResizeHeight() {
        for (radius in listOf(16f,24f,28f,32f)) for (height in 110..480) {
            val cell = Cell(168, height, WidgetSize.Small, radius)
            val count = cell.visibleRows(true)
            assertTrue(count in 1..5)
            assertEquals(count, cell.visibleRows(false))
            val extra = height - cell.top - cell.bottom - count * cell.rowHeight(true) - (count - 1) * .5f
            assertTrue(extra >= 0 && extra < 2.5f)
        }
        assertEquals(8, Cell(344,260,WidgetSize.Medium,28f).visibleRows(true))
        val large = Cell(344,520,WidgetSize.Large,28f)
        assertEquals(13, large.visibleRows(true))
        assertEquals(14, large.visibleRows(false))
    }

    @Test fun orientationBoundsIgnoreInvalidAndSwappedOptions() {
        val small = WidgetSize.Small
        val expected = Cell(168,260,small) to Cell(196,156,small)
        assertEquals(expected, orientationCells(small,168,196,156,260))
        assertEquals(expected, orientationCells(small,196,168,260,156))
        val single = Cell(168,200,small)
        assertEquals(single to single, orientationCells(small,168,0,200,0))
        assertEquals(Cell(268,292,WidgetSize.Large), orientationCells(WidgetSize.Large,0,0,0,0).first)
    }

    @Test fun exactSchedulingHandlesDeniedAndConcurrentlyRevokedAccess() {
        assertFalse(tryScheduleExact(false) { error("Denied") })
        assertFalse(tryScheduleExact(true) { throw SecurityException("Revoked") })
        assertTrue(tryScheduleExact(true) {})
    }

    @Test fun screenOffFloorRespectsTheLastAttemptAndLaterMarketDeadlines() {
        val clock = Clock.fixed(Instant.parse("2026-12-07T17:00:00Z"), eastern)
        val state = MarketState(settings = Settings(interval = Interval.One),
            snapshot = Snapshot(attempted = clock.millis()))
        assertEquals(clock.millis() + 60_000, shortRefreshDue(state, clock, true))
        assertEquals(clock.millis() + 300_000, shortRefreshDue(state, clock, false))
    }
}
