package info.zhuoyin.marketviewer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MarketTest {
    @get:Rule val temp = TemporaryFolder()
    private fun fixture(name: String) = javaClass.getResource("/$name.json")!!.readText()

    @Test fun chartPreservesNullBarsAndUsesSessionPreviousClose() {
        val quote = YahooParser.chart(fixture("chart"), 42)!!
        assertEquals(listOf(98.2, null, 100.3, 102.4), quote.closes)
        assertEquals(2.5, quote.percent!!, .00001)
        assertEquals(42L, quote.fetched)
    }
    @Test fun lastCloseSuppliesMissingPrice() {
        val body = fixture("chart").replace("102.5", "null")
        assertEquals(102.4, YahooParser.chart(body, 0)!!.price, .00001)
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
        val wanted = Settings(Interval.Manual, true, Theme.Dark)
        suspend fun openStore(action: suspend (MarketStore) -> Unit) {
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            try { action(MarketStore(PreferenceDataStoreFactory.create(scope = scope) { file })) }
            finally { scope.coroutineContext.job.cancelAndJoin() }
        }
        openStore {
            assertEquals(defaults, it.state.first().tickers)
            it.changeSettings { wanted }
            it.editList { emptyList() }
        }
        openStore {
            assertEquals(wanted, it.state.first().settings)
            assertTrue(it.state.first().tickers.isEmpty())
        }
    }
    @Test fun pixelLauncherAllocatesWholeWatchlistRows() {
        for (cell in listOf(Cell(172,224), Cell(360,224), Cell(360,464))) {
            val free = cell.height - 2 * cell.vertical - cell.headerHeight - cell.rowHeight * cell.visibleRows
            assertTrue(free in 0..12)
        }
    }

    @Test fun foldSizesAdaptHeaderRowsAndSparklines() {
        assertEquals(0, Cell(132,140).chartWidth)
        assertEquals(40, Cell(132,140).rowHeight)
        assertEquals(34, Cell(168,200).chartWidth)
        assertFalse(Cell(268,140).header)
        assertTrue(Cell(268,292).header)
        assertEquals(64, Cell(344,408).chartWidth)
    }
}
