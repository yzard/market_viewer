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
        ui.onNodeWithText("REFRESH INTERVAL").assertIsDisplayed()
        ui.onNodeWithText("Manual only").performClick()
        ui.onNodeWithText("Manual only").assertIsSelected()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("VOO", useUnmergedTree = true).assertIsDisplayed()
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
