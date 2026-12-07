package info.zhuoyin.marketviewer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ChartProgressTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FixtureApplication
    private val default = CompletableDeferred<List<LastSale>>()
    private val real = CompletableDeferred<List<LastSale>>()
    private val nvda = Ticker("NVDA", "NVIDIA Corporation")
    private val amd = Ticker("AMD", "Advanced Micro Devices")

    private fun detail(at: String, inspect: (MarketSchedule) -> Unit) {
        val before = runBlocking { app.store.state.first() }
        val clock = app.clock
        try {
            app.useReplay(at)
            val history = requireNotNull(app.replay)
            val market = requireNotNull(marketSchedule(nvda, history.venue, app.clock))
            app.testSource = object : MarketData by app.yahoo {
                override suspend fun history(symbol: String, range: ChartRange) = history
                override fun lastSales(ticker: Ticker, info: VenueInfo, schedule: MarketSchedule) = flow {
                    if (ticker == nvda) {
                        emit(default.await())
                        emit(real.await())
                    }
                }
            }
            runBlocking {
                app.store.changeSettings { it.copy(interval = Interval.Manual) }
                app.store.editList { listOf(nvda, amd) }
                app.store.select(nvda.symbol)
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNodeWithContentDescription("NVDA,", substring = true).performClick()
                inspect(market)
            }
        } finally {
            default.cancel()
            real.cancel()
            app.testSource = null
            app.replay = null
            app.clock = clock
            runBlocking {
                app.store.editList { before.tickers }
                app.store.changeSettings { before.settings }
                before.lastOpenedSymbol?.let { app.store.select(it) }
            }
        }
    }

    @Test fun eachResponsePublishesWhileTheNextRequestIsHeld() = detail("2026-12-04T17:45") { market ->
        val count = app.replay!!.barsIn(market).size
        assertTrue(count > 0)
        fun visible(points: Int) = ui.onNodeWithContentDescription("$count candles, $points Nasdaq", substring = true).assertIsDisplayed()
        visible(0)
        ui.onNodeWithText("Loading overnight prints…").assertExists()
        val first = LastSale(market.window.start + 60, 140.0)
        default.complete(listOf(first))
        visible(1)
        assertFalse(real.isCompleted)
        real.complete(listOf(first, first.copy(time = first.time + 60)))
        visible(2)
    }

    @Test fun bothTimeoutsLeaveTheYahooCandlesVisible() = detail("2026-12-04T17:45") { market ->
        val count = app.replay!!.barsIn(market).size
        assertTrue(count > 0)
        val candles = ui.onNodeWithContentDescription("$count candles, 0 Nasdaq", substring = true)
        candles.assertIsDisplayed()
        default.complete(emptyList())
        candles.assertIsDisplayed()
        real.complete(emptyList())
        ui.onNodeWithText("Yahoo candles · No Nasdaq prints").assertExists()
        candles.assertIsDisplayed()
        ui.onNodeWithTag("chartSkeleton").assertDoesNotExist()
    }

    @Test fun overnightWithNoCandlesKeepsStructureThroughBothTimeouts() = detail("2026-12-06T21:10") {
        val chart = ui.onNodeWithContentDescription("0 candles, 0 Nasdaq", substring = true)
        chart.assertIsDisplayed()
        ui.onNodeWithText("Loading overnight prints…").assertExists()
        default.complete(emptyList())
        chart.assertIsDisplayed()
        ui.onNodeWithTag("chartSkeleton").assertDoesNotExist()
        real.complete(emptyList())
        ui.onNodeWithText("No overnight chart data yet").assertExists()
        chart.assertIsDisplayed()
    }

    @Test fun anotherSymbolIgnoresThePreviousSeries() = detail("2026-12-04T17:45") { market ->
        default.complete(listOf(LastSale(market.window.start + 60, 140.0)))
        ui.onNodeWithContentDescription("1 Nasdaq last sale points", substring = true).assertExists()
        ui.onNodeWithContentDescription("Back to Stocks").performClick()
        ui.onNodeWithContentDescription("AMD,", substring = true).performClick()
        real.complete(listOf(LastSale(market.window.start + 120, 250.0)))
        ui.onNode(hasContentDescription("chart for AMD", substring = true) and
            hasContentDescription("0 Nasdaq", substring = true)).assertIsDisplayed()
    }
}
