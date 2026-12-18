package info.zhuoyin.marketviewer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.time.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PositionFlowTest {
    @get:Rule val ui = createEmptyComposeRule()

    @Test fun addEditConfirmClearAndSplitNote() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FixtureApplication
        val old = runBlocking { app.store.state.first() }
        val oldClock = app.clock
        val nvda = defaults.first { it.symbol == "NVDA" }
        app.useReplay("2026-12-07T11:00")
        app.testSource = object : MarketData by app.yahoo {
            override suspend fun splits(symbol: String, from: LocalDate, zone: ZoneId, clock: Clock) =
                listOf(SplitEvent(symbol, "2024-06-10", 10.0, 1.0))
        }
        fun click(text: String) = ui.onNodeWithText(text).performScrollTo().performClick()
        try {
            runBlocking {
                app.store.editList { listOf(nvda) }
                app.store.position("NVDA") { null }
                app.store.changeSettings { it.copy(language = Language.English) }
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNodeWithContentDescription("NVDA,", substring = true).performClick()
                click("Add position")
                ui.onNodeWithTag("importLots").assertDoesNotExist()
                ui.onNodeWithTag("lotEntryCost").performTextInput("1184")
                ui.onNodeWithTag("lotEntryShares").performTextInput("10")
                ui.onNodeWithTag("lotEntryShares").performImeAction()
                ui.waitUntil(6000) { runBlocking { app.store.state.first().positions["NVDA"]?.shares == 10.0 } }
                val lotId = runBlocking { app.store.state.first().lots.single { it.symbol == "NVDA" }.id }
                ui.onNodeWithTag("lotShares_$lotId").performTextReplacement("12")
                ui.onNodeWithTag("lotShares_$lotId").performImeAction()
                ui.waitUntil(6000) { runBlocking { app.store.state.first().positions["NVDA"]?.shares == 12.0 } }
                ui.onNodeWithText("Done").performClick()
                runBlocking {
                    app.store.updateLot(lotId) { it.copy(date = "2024-06-03", basisDate = "2024-06-05", checkedDate = null) }
                    app.checkSplits()
                }
                ui.onNodeWithText("Adjusted for 10-for-1 split on Jun 10, 2024").performScrollTo().assertIsDisplayed()
                ui.onNodeWithTag("positionCard_default").performScrollTo().performClick()
                ui.onNodeWithTag("editHoldings").performClick()
                ui.onNodeWithTag("expand_NVDA").performClick()
                ui.onNodeWithTag("lotDelete_$lotId").performClick()
                ui.waitUntil(6000) { runBlocking { app.store.state.first().lots.none { it.symbol == "NVDA" } } }
                ui.onNodeWithTag("finishHoldings").performClick()
                ui.onNodeWithTag("portfolioExit").performClick()
                ui.onNodeWithText("Add position").performScrollTo().assertIsDisplayed()
            }
        } finally {
            app.testSource = null
            app.replay = null
            app.clock = oldClock
            runBlocking {
                app.store.position("NVDA") { old.positions["NVDA"] }
                app.store.changeSettings { old.settings }
                app.store.editList { old.tickers }
                app.store.saveSnapshot { old.snapshot }
            }
        }
    }
}
