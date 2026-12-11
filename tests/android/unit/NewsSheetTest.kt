package info.zhuoyin.marketviewer

import org.junit.Assert.assertEquals
import org.junit.Test

class NewsSheetTest {
    @Test fun newsFiltersIncludesWholeWatchlistInOrder() {
        val watchlist = listOf(
            Ticker("NVDA", "NVIDIA Corporation"),
            Ticker("AMD", "Advanced Micro Devices, Inc."),
            Ticker("VOO", "Vanguard S&P 500 ETF"),
            Ticker("QQQ", "Invesco QQQ Trust"),
            Ticker("MSFT", "Microsoft Corporation"),
        )
        assertEquals(
            listOf("All", "NVDA", "AMD", "VOO", "QQQ", "MSFT"),
            newsFilters(watchlist),
        )
    }

    @Test fun newsFiltersDeduplicatesAndHandlesEmptyWatchlist() {
        val duplicated = listOf(
            Ticker("NVDA", "NVIDIA"),
            Ticker("AMD", "AMD"),
            Ticker("NVDA", "NVIDIA duplicate"),
            Ticker("ALL", "Allstate"),
        )
        assertEquals(listOf("All", "NVDA", "AMD", "ALL"), newsFilters(duplicated))
        assertEquals(listOf("All"), newsFilters(emptyList()))
    }

    @Test fun symbolNewsShownMatchesDetailLimit() {
        assertEquals(8, SymbolNewsShown)
    }
}
