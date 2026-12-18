package info.zhuoyin.marketviewer

import android.view.WindowManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ScreenshotPrivacyDeviceTest {
    @get:Rule val ui = createEmptyComposeRule()

    @Test fun protectedWindowAndSanitizedNavigation() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FixtureApplication
        val old = runBlocking { app.store.state.first() }
        val clock = app.clock
        val lot = Lot("screenshot-fixture", "NVDA", 73129.0, 32.0, "2026-12-07")
        app.useReplay("2026-12-07T11:00")
        try {
            runBlocking {
                app.store.changeSettings { it.copy(language = Language.English) }
                app.store.editList { listOf(defaults.first { it.symbol == lot.symbol }) }
                app.store.addLot(lot)
            }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                lateinit var original: MainActivity
                scenario.onActivity {
                    original = it
                    assertTrue(it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
                }
                fun menu(item: String) {
                    ui.onNodeWithContentDescription("More").performClick()
                    ui.onNodeWithText("Hide positions").assertDoesNotExist()
                    ui.onNodeWithText("Show positions").assertDoesNotExist()
                    ui.onNodeWithText(item).performClick()
                }
                fun noShares() = ui.onNodeWithText("73129", substring = true, useUnmergedTree = true).assertDoesNotExist()
                ui.onAllNodesWithText("73129", substring = true, useUnmergedTree = true).onFirst().assertExists()
                val bounds = ui.onNodeWithTag("stockRow_NVDA").fetchSemanticsNode().boundsInRoot
                fun captureHasContent(): Boolean {
                    ui.waitForIdle()
                    val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
                        ?: return false
                    try {
                        // Include the single stock row even when it sits above the middle of a tall screen.
                        val colors = mutableSetOf<Int>()
                        val start = minOf(bounds.top.toInt(), bitmap.height / 5).coerceAtLeast(0)
                        for (y in start until bitmap.height * 4 / 5 step 5) {
                            for (x in bitmap.width / 16 until bitmap.width * 15 / 16 step 5) {
                                colors.add(bitmap.getPixel(x, y))
                            }
                        }
                        return colors.size > 8
                    } finally {
                        bitmap.recycle()
                    }
                }
                assertTrue("Protected content was captured", !captureHasContent())
                ui.onNodeWithContentDescription("Hide positions").performClick()
                ui.waitUntil(8000) { ui.onAllNodesWithContentDescription("Show positions").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
                noShares()
                ui.waitUntil(5000) { captureHasContent() }
                scenario.onActivity {
                    assertTrue(original === it)
                    assertTrue(it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE == 0)
                }
                assertEquals(bounds, ui.onNodeWithTag("stockRow_NVDA").fetchSemanticsNode().boundsInRoot)
                run {
                    menu("Portfolio")
                    ui.onNodeWithTag("editHoldings").assertDoesNotExist()
                    ui.onAllNodesWithText("••••", useUnmergedTree = true).onFirst().assertExists()
                    ui.onNodeWithTag("pnlScrollRow_NVDA").assertDoesNotExist()
                    ui.onNodeWithText("Positions hidden", substring = true).assertDoesNotExist()
                    ui.onNodeWithTag("lotEntryShares").assertDoesNotExist()
                    noShares()
                    androidx.test.uiautomator.UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
                    ui.waitForIdle()
                }
                ui.onNodeWithTag("stockRow_NVDA").performClick()
                ui.onNodeWithTag("detailToolbar_NVDA").assertIsDisplayed()
                ui.onNodeWithText("Watchlist").assertDoesNotExist()
                ui.onNodeWithContentDescription("Remove NVDA from watchlist").assertDoesNotExist()
                ui.onNodeWithText("1M").performClick()
                ui.onNodeWithText("1M").assertIsSelected()
                ui.onNodeWithText("•••• shares · Avg ••••").performScrollTo().assertIsDisplayed()
                val statsY = ui.onNodeWithTag("statsHeader").fetchSemanticsNode().positionInRoot.y
                noShares()
                ui.onNodeWithContentDescription("Show positions").performClick()
                ui.waitUntil(8000) { ui.onAllNodesWithText("73129", substring = true, useUnmergedTree = true).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
                ui.onAllNodesWithText("73129", substring = true, useUnmergedTree = true).onFirst().assertExists()
                ui.onNodeWithText("1M").assertIsSelected()
                assertEquals(statsY, ui.onNodeWithTag("statsHeader").fetchSemanticsNode().positionInRoot.y, 1f)
                scenario.onActivity {
                    assertTrue(original === it)
                    assertTrue(it.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
                }
                assertTrue(!captureHasContent())
            }
        } finally {
            app.replay = null
            app.clock = clock
            runBlocking {
                app.store.deleteLot(lot.id)
                app.store.changeSettings { old.settings }
                app.store.editList { old.tickers }
                app.store.saveSnapshot { old.snapshot }
            }
        }
    }
}
