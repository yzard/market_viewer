package info.zhuoyin.marketviewer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class StockSmokeTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun stocksRenderAndSettingsOpen() {
        ui.waitUntil(10000) { ui.onAllNodesWithText("VOO", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("VOO", useUnmergedTree = true).assertIsDisplayed()
        ui.onNodeWithContentDescription("More").performClick()
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("Widget refresh interval").performClick()
        ui.onNodeWithText("Manual only").performClick()
        ui.onNodeWithText("Manual only").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("VOO", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun dragRemoveUndoAndDoneUpdateTheOrderedWatchlist() {
        val app = ui.activity.application as MarketApplication
        val before = runBlocking { app.store.state.first() }
        fun order() = runBlocking { app.store.state.first().tickers }
        try {
            ui.onNodeWithContentDescription("More").performClick()
            ui.onNodeWithText("Edit Watchlist").performClick()
            ui.onNodeWithContentDescription("Reorder NVDA").performTouchInput {
                down(center)
                repeat(18) { moveBy(androidx.compose.ui.geometry.Offset(0f, -height * .2f), 25) }
                up()
            }
            ui.waitUntil(5000) { order().first().symbol == "NVDA" }
            ui.onNodeWithContentDescription("Remove VOO").performClick()
            ui.onNodeWithText("Undo").performClick()
            ui.waitUntil(5000) { order().take(2).map(Ticker::symbol) == listOf("NVDA", "VOO") }
            ui.onNodeWithText("Done").performClick()
            ui.activityRule.scenario.recreate()
            ui.onNodeWithContentDescription("More").assertIsDisplayed()
            org.junit.Assert.assertEquals(listOf("NVDA", "VOO", "QQQ", "IBKR"), order().take(4).map(Ticker::symbol))
            ui.onNodeWithContentDescription("Search").performClick()
            ui.onNodeWithContentDescription("Add MSFT to watchlist").performClick()
            ui.waitUntil(5000) { order().last().symbol == "MSFT" }
        } finally { runBlocking { app.store.editList { before.tickers } } }
    }

    @Test fun closedSessionKeepsPriceAndOffersWeeklyCandles() {
        val app = ui.activity.application as MarketApplication
        val original = runBlocking { app.store.state.first() }
        val ticker = Ticker("TESTCLOSED", "Closed session fixture")
        try {
            runBlocking { app.store.editList { listOf(ticker) + it } }
            ui.onNodeWithText(ticker.symbol, useUnmergedTree = true).performClick()
            ui.waitUntil(5000) { ui.onAllNodesWithText("View 1W").fetchSemanticsNodes().isNotEmpty() }
            ui.onNode(hasText("104.00") and hasAnyAncestor(hasTestTag("detailHeader")), useUnmergedTree = true).assertIsDisplayed()
            ui.onNodeWithText("View 1W").performClick()
            ui.waitUntil(5000) { ui.onAllNodes(hasContentDescription("Candlestick chart for TESTCLOSED, 1W", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        } finally { runBlocking { app.store.editList { original.tickers } } }
    }

    @Test fun savedQuotesRenderInBothThemesWithAnUnavailableRow() {
        val app = ui.activity.application as MarketApplication
        val previous = runBlocking { app.store.state.first() }
        try {
            runBlocking { app.store.changeSettings { it.copy(interval = Interval.Manual) } }
            ui.waitForIdle()
            runBlocking {
                app.busy.first { !it }
                app.store.saveSnapshot { previewMarketState().snapshot.copy(attempted = System.currentTimeMillis()) }
            }
            for (theme in listOf(Theme.Dark, Theme.Light)) {
                runBlocking { app.store.changeSettings { it.copy(theme = theme) } }
                ui.waitUntil(5000) { ui.onAllNodesWithText("669.37", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
                ui.onNodeWithText("N/A", useUnmergedTree = true).assertIsDisplayed()
                val image = ui.onRoot().captureToImage().asAndroidBitmap()
                val output = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
                if (output != null) File(output, "Stocks-${theme.name}.png").outputStream().use {
                    image.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        } finally {
            runBlocking {
                app.store.saveSnapshot { previous.snapshot }
                app.store.changeSettings { previous.settings }
            }
        }
    }
}
