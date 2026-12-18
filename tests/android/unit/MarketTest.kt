package info.zhuoyin.marketviewer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlin.math.pow
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MarketTest {
    @get:Rule val temp = TemporaryFolder()
    private fun fixture(name: String) = javaClass.getResource("/$name.json")!!.readText()

    @Test fun emptyStoreUsesFreshInstallDefaults() = runBlocking {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val store = MarketStore(PreferenceDataStoreFactory.create(scope = scope) { File(temp.root, "new.preferences_pb") })
            assertEquals(Settings(Interval.Fifteen, false, Theme.System), store.state.first().settings)
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun snapshotIsSharedAcrossReadersAndInvalidatedByQuoteChanges() = runBlocking {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val store = MarketStore(PreferenceDataStoreFactory.create(scope = scope) { File(temp.root, "cache.preferences_pb") })
            val quote = Quote(110.0, 105.0, listOf(105.0, 110.0), 10L)
            store.saveSnapshot { Snapshot(quotes = mapOf("NVDA" to quote)) }
            val first = store.state.first().snapshot
            store.select("NVDA")
            assertSame(first, store.state.first().snapshot)
            store.saveSnapshot { it.copy(quotes = mapOf("NVDA" to quote.copy(price = 123.0))) }
            assertEquals(123.0, store.state.first().snapshot.quotes.getValue("NVDA").price, 0.0)
            store.editList { it.filterNot { ticker -> ticker.symbol == "NVDA" } }
            assertTrue(store.state.first().snapshot.quotes.isEmpty())
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun headerPrefersFirstUsMarketOtherwiseFirstAvailable() {
        val clock = java.time.Clock.fixed(java.time.Instant.parse("2026-12-07T15:00:00Z"), eastern)
        fun header(vararg symbols: String) = MarketState(tickers = symbols.map { Ticker(it, "") }).headerSchedule(clock)
        assertNull(header())
        assertEquals(CalendarKind.CRYPTO, header("UNKNOWN", "BTC-USD", "SHOP.TO")?.venue?.kind)
        assertEquals("Nasdaq", header("BTC-USD", "NVDA", "VOO")?.venue?.name)
    }

    @Test fun unavailableSymbolNeverShowsAPartialQuote() {
        assertNull(YahooParser.chart(fixture("unlisted"), 0))
        assertNull(parseHistory(fixture("unlisted"), ChartRange.Day))
        val snapshot = Snapshot(mapOf("TESTNA" to Quote(12.0, null, listOf(12.0), 0)))
        assertNull(snapshot.availableQuote("TESTNA"))
        assertEquals("—", formatPrice(snapshot.availableQuote("TESTNA")?.price))
    }

    @Test fun rangeRequestParameters() {
        assertEquals(listOf("1d/5m", "5d/30m", "1mo/1d", "3mo/1d", "1y/1wk", "5y/1mo"),
            ChartRange.entries.map { "${it.period}/${it.interval}" })
    }

    @Test fun historyDropsMissingCloseAndKeepsWicksAndVolumesAligned() {
        val chart = parseHistory(fixture("history"), ChartRange.Day)!!
        assertEquals(listOf(Candle(600,99.0,101.0,98.0,100.0,10),
            Candle(1800,103.0,104.0,100.0,101.0,19)), chart.bars)
        assertEquals(ExtendedPrice("After Hours",101.0,1800), chart.extended)
        assertEquals(99.0, chart.open!!, 0.0)
        assertEquals(101.0, chart.high!!, 0.0)
    }

    @Test fun extendedDayRollupPreservesFirstLastExtremaAndVolume() {
        val prices = (1..90).joinToString(",")
        val body = """{"chart":{"result":[{"meta":{"regularMarketPrice":90},"timestamp":[$prices],"indicators":{"quote":[{"open":[$prices],"high":[$prices],"low":[$prices],"close":[$prices],"volume":[$prices]}]}}]}}"""
        val chart = parseHistory(body, ChartRange.Day)!!
        assertEquals("15m",chart.interval)
        assertEquals(30,chart.bars.size)
        assertEquals(Candle(1,1.0,3.0,1.0,3.0,6), chart.bars.first())
        assertEquals(90.0,chart.bars.last().close,0.0)
    }
    @Test fun chartPreservesNullBarsAndUsesSessionPreviousClose() {
        val quote = YahooParser.chart(fixture("chart"), 42)!!
        assertEquals(listOf(98.2, null, 100.3, 102.4), quote.closes)
        assertEquals(2.5, quote.percent!!, .00001)
        assertEquals(42L, quote.fetched)
    }
    @Test fun missingRegularPriceLeavesQuoteUnavailable() {
        val body = fixture("chart").replace("102.5", "null")
        assertNull(YahooParser.chart(body, 0))
    }
    @Test fun previousCloseFallback() {
        assertEquals(99.0, YahooParser.chart(fixture("chart").replace("100.0","null"), 0)!!.previous!!, 0.0)
    }
    @Test fun missingChartHasNoQuote() { assertNull(YahooParser.chart(fixture("missing"), 0)) }
    @Test fun emptyPriceAndBarsHaveNoQuote() {
        assertNull(YahooParser.chart("""{"chart":{"result":[{"meta":{},"indicators":{}}]}}""", 0))
    }
    @Test fun zeroBaselineDoesNotProduceInfinity() {
        val quote = YahooParser.chart(fixture("chart").replace("100.0", "0").replace("99.0","null"), 0)!!
        assertEquals("N/A", formatChange(quote.percent, true))
    }
    @Test fun searchDropsDuplicatesAndUsesShortNameFallback() {
        val rows = YahooParser.search(fixture("search"))
        assertEquals(listOf("NVDA","NVO"), rows.map(Ticker::symbol))
        assertEquals("NASDAQ · EQUITY", rows.first().exchange)
        assertEquals("Novo Nordisk", rows.last().name)
    }
    @Test fun newsRejectsMissingAndUnsafeLinks() {
        val items = YahooParser.news(fixture("news"))
        assertEquals(2, items.size)
        assertEquals("Example wire", items.first().publisher)
        assertEquals(1764979200L, items.first().time)
        assertEquals("https://example.org/photo.jpg", items.first().image)
        assertNull(items.last().image)
    }
    @Test fun formattingMatchesSignedCapsulesAndUnavailablePrices() {
        assertEquals("—", formatPrice(null))
        assertEquals("0.8730", formatPrice(.873))
        assertEquals("+1.24%", formatChange(1.24, true))
        assertEquals("0.00%", formatChange(0.0, true))
        assertEquals("-2.00", formatChange(-2.0, false))
    }
    @Test fun lotDetailsHaveDistinctSurfacesAndReadableText() {
        fun luminance(color: Int): Double {
            fun channel(shift: Int): Double {
                val value = (color ushr shift and 255) / 255.0
                return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
        }
        fun contrast(first: Int, second: Int): Double {
            val a = luminance(first)
            val b = luminance(second)
            return (maxOf(a,b) + 0.05) / (minOf(a,b) + 0.05)
        }
        for (dark in listOf(false,true)) {
            val p = Palette(dark)
            assertTrue(contrast(p.canvas, p.lotBackground) >= 1.1)
            assertTrue(contrast(p.lotBadgeText, p.lotBadge) >= 4.5)
            assertTrue(contrast(p.lotValue, p.lotBackground) >= 4.5)
            assertTrue(contrast(p.lotCaption, p.lotBackground) >= 4.5)
        }
    }

    @Test fun invertSwapsGainAndLossButKeepsNeutral() {
        for (dark in listOf(false,true)) {
            val palette = Palette(dark)
            assertEquals("green", palette.market(1.0, false).family)
            assertEquals(palette.market(1.0, true), palette.market(-1.0, false))
            assertEquals(palette.market(-1.0, true), palette.market(1.0, false))
            assertEquals(palette.market(null, true), palette.market(0.0, false))
        }
    }
    @Test fun allIntervalsSelectTheRightScheduler() {
        assertEquals(listOf(Schedule.Alarm,Schedule.Alarm,Schedule.Periodic,Schedule.Periodic,Schedule.Periodic,Schedule.None),
            Interval.entries.map(Interval::schedule))
        assertEquals(listOf(1,5,15,30,60,0), Interval.entries.map(Interval::minutes))
    }
    @Test fun systemThemeFollowsDeviceAndExplicitThemeOverridesIt() {
        assertTrue(Theme.System.dark(true)); assertFalse(Theme.System.dark(false))
        assertTrue(Theme.Dark.dark(false)); assertFalse(Theme.Light.dark(true))
    }
    @Test fun settingsAndEmptyWatchlistSurviveReopeningDataStore() = runBlocking {
        val file = File(temp.root, "market.preferences_pb")
        val wanted = Settings(Interval.Manual, true, Theme.Dark, Language.Chinese)
        val position = Position(12.25,118.421,"2024-06-03")
        suspend fun openStore(action: suspend (MarketStore) -> Unit) {
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            try { action(MarketStore(PreferenceDataStoreFactory.create(scope = scope) { file })) }
            finally { scope.coroutineContext.job.cancelAndJoin() }
        }
        openStore {
            assertEquals(defaults, it.state.first().tickers)
            it.changeSettings { wanted }
            it.position("VOO") { position }
            it.move("QQQ", "VOO")
        }
        openStore {
            val reordered = listOf(defaults[1], defaults[0]) + defaults.drop(2)
            assertEquals(reordered, it.state.first().tickers)
            it.editList { list -> list - defaults[0] }
            it.addOrRestore(defaults[0], 1, null, true) { symbol -> assertEquals("VOO",symbol) }
            assertEquals("VOO", it.state.first().lastOpenedSymbol)
            assertEquals(reordered, it.state.first().tickers)
            val added = Ticker("TEST", "Test")
            val store = it
            val requested = mutableListOf<String>()
            suspend fun fetch(symbol: String) {
                requested += symbol
                store.saveSnapshot { snapshot -> snapshot.copy(quotes = snapshot.quotes +
                    (symbol to Quote(99.25,98.0,listOf(98.0,99.25),1))) }
            }
            store.addOrRestore(added,Int.MAX_VALUE,null,false,::fetch)
            store.editList { list -> list - defaults[0] }
            store.addOrRestore(defaults[0],1,null,true,::fetch)
            assertEquals(listOf("TEST","VOO"),requested)
            assertEquals(99.25,store.state.first().snapshot.availableQuote("VOO")?.price)
            assertEquals(99.25,store.state.first().snapshot.availableQuote("TEST")?.price)
            assertEquals(reordered + added, it.state.first().tickers)
            it.editList { emptyList() }
        }
        openStore {
            assertEquals(position,it.state.first().positions["VOO"])
            assertEquals(wanted, it.state.first().settings)
            assertTrue(it.state.first().tickers.isEmpty())
        }
    }
    @Test fun referenceAndCompactWidgetsFitDenseRows() {
        // Each row describes width, height, extended count and regular count.
        val compact = listOf(listOf(168,162,5,5), listOf(132,140,4,4), listOf(152,180,5,5),
            listOf(168,200,6,6), listOf(196,156,4,4))
        val large = listOf(listOf(336,346,8,9), listOf(268,292,7,7), listOf(312,368,9,9),
            listOf(344,408,10,10), listOf(396,320,7,8))
        for (size in WidgetSize.entries) {
            for ((width, height, extended, regular) in if (size == WidgetSize.Large) large else compact) {
                val cell = Cell(width, height, size, 28f)
                assertEquals(if (size == WidgetSize.Small) minOf(5, extended) else extended, cell.visibleRows(true))
                assertEquals(if (size == WidgetSize.Small) minOf(5, regular) else regular, cell.visibleRows(false))
            }
        }
    }
    @Test fun foldSizesAdaptHeaderRowsAndSparklines() {
        assertEquals(28, Cell(132, 140, WidgetSize.Small).chartWidth)
        assertEquals(31f, Cell(132, 140, WidgetSize.Small).rowHeight(false))
        assertEquals(28, Cell(168, 200, WidgetSize.Small).chartWidth)
        assertFalse(Cell(268, 140, WidgetSize.Medium).header)
        assertTrue(Cell(268, 292, WidgetSize.Large).header)
        assertEquals(56, Cell(344, 408, WidgetSize.Large).chartWidth)
    }
}
