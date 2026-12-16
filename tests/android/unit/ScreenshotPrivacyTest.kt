package info.zhuoyin.marketviewer

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenshotPrivacyTest {
    @Test fun publicModelIsIdenticalWithOrWithoutHoldings() {
        val quote = Quote(45.0, 40.0, emptyList(), 100L)
        val public = MarketState(
            tickers = listOf(Ticker("WATCH", "Example")),
            settings = Settings(language = Language.Chinese),
            snapshot = Snapshot(quotes = mapOf("WATCH" to quote)),
        )
        val lots = listOf(
            Lot("a", "WATCH", 213.0, 3.4, "2026-01-02"),
            Lot("b", "WATCH", 187.0, 9.5, "2026-01-05"),
            Lot("c", "PRIVATE", 10.0, 12.0, "2025-01-02"),
        )
        val private = public.copy(
            lots = lots, positions = lots.merged(), lastOpenedSymbol = "PRIVATE",
            yearEnds = mapOf("PRIVATE" to YearEndClose(2025, "2025-12-31", 12.0, "2026-01-05")),
            snapshot = public.snapshot.copy(
                quotes = public.snapshot.quotes + ("PRIVATE" to quote), failed = setOf("PRIVATE"),
            ),
        )
        assertEquals(public, private.forScreenshot())
        assertEquals(public, public.forScreenshot())
        assertEquals(3, private.lots.size)
    }
}
