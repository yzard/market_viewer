package info.zhuoyin.marketviewer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class WatchlistGestureTest {
    @get:Rule val ui = createEmptyComposeRule()

    @Test fun longPressEditsWhileSwipeRemovesAndTapOpensDetail() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FixtureApplication
        val saved = runBlocking { app.store.state.first() }
        val source = app.testSource
        val clock = app.clock
        val launch = app.lastLaunchRefresh
        val replay = app.replay
        val tickers = listOf("NVDA", "VOO").map { symbol -> defaults.first { it.symbol == symbol } }
        app.useReplay("2026-12-07T11:00")
        app.lastLaunchRefresh = app.clock.millis()
        app.testSource = object : MarketData by app.yahoo {
            override suspend fun history(symbol: String, range: ChartRange) = app.replay
        }
        fun state() = runBlocking { app.store.state.first() }
        try {
            runBlocking {
                app.store.changeSettings { it.copy(language = Language.English) }
                app.store.editList { tickers }
                app.store.select("NVDA")
                val quote = Quote(110.0, 100.0, listOf(100.0, 110.0), app.clock.millis())
                app.store.saveSnapshot { Snapshot(quotes = tickers.associate { it.symbol to quote }) }
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                val row = ui.onNodeWithTag("stockRow_VOO")
                val cap = ui.onNodeWithTag("rowChange_VOO", useUnmergedTree = true)
                for (target in listOf(row, cap)) {
                    target.performTouchInput { longClick() }
                    ui.onNodeWithContentDescription("Reorder VOO").assertIsDisplayed()
                    assertEquals(tickers, state().tickers)
                    assertEquals("NVDA", state().lastOpenedSymbol)
                    ui.onNodeWithText("Done").performClick()
                }
                cap.performClick()
                ui.onNodeWithTag("rowChangeText_VOO", useUnmergedTree = true).assertTextEquals("+10.00")
                row.performTouchInput { swipeLeft() }
                ui.waitUntil(5000) { state().tickers == tickers.take(1) }
                ui.onNodeWithText("Undo").performClick()
                ui.waitUntil(5000) { state().tickers == tickers }
                row.performClick()
                ui.onNodeWithTag("detailToolbar_VOO").assertIsDisplayed()
            }
        } finally {
            app.testSource = source
            app.clock = clock
            app.lastLaunchRefresh = launch
            app.replay = replay
            runBlocking {
                app.store.changeSettings { saved.settings }
                app.store.editList { saved.tickers }
                saved.lastOpenedSymbol?.let { app.store.select(it) }
                app.store.saveSnapshot { saved.snapshot }
            }
        }
    }
}
