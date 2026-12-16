package info.zhuoyin.marketviewer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import kotlin.math.roundToInt

class AdaptiveWatchlistTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun resizingAnOpenDetailKeepsSelectionAndChartRange() {
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        assumeTrue(device.executeShellCommand("getprop ro.kernel.qemu").trim() == "1")
        val saved = device.executeShellCommand("wm size").lineSequence()
            .firstOrNull { it.startsWith("Override size:") }?.substringAfter(": ")?.trim() ?: "reset"
        val density = ui.activity.resources.displayMetrics.density
        val app = ui.activity.application as FixtureApplication
        val prefs = runBlocking { app.marketPreferences.data.first() }
        val clock = app.clock
        val history = app.replay
        fun resize(width: Int, height: Int) {
            device.executeShellCommand("wm size ${(width * density).roundToInt()}x${(height * density).roundToInt()}")
        }
        fun visible(label: String) = ui.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty()
        fun detail(symbol: String) = ui.onAllNodesWithTag("detailToolbar_$symbol").fetchSemanticsNodes().isNotEmpty()
        try {
            app.useReplay("2026-12-07T12:00")
            resize(390, 844)
            ui.onNodeWithContentDescription("NVDA,", substring = true).performClick()
            ui.onNodeWithText("1M").performClick()
            for ((width, height) in listOf(840 to 1100, 1100 to 840)) {
                resize(width, height)
                ui.waitUntil(5000) { visible("More") && detail("NVDA") }
                ui.onNodeWithContentDescription("Back to Stocks").assertDoesNotExist()
                ui.onNodeWithText("1M").assertIsSelected()
            }
            ui.onNodeWithText("KEY STATISTICS").assertIsDisplayed()
            ui.onNodeWithTag("statsRow-Open").assertIsDisplayed()
            ui.onNodeWithContentDescription("More").performClick()
            ui.onNodeWithText("Edit Watchlist").performClick()
            ui.onNodeWithTag("detailToolbar_NVDA").assertIsDisplayed()
            ui.onNodeWithText("Done").performClick()
            resize(390, 844)
            ui.waitUntil(5000) { visible("Back to Stocks") }
            ui.onNodeWithText("1M").assertIsSelected()
            assertEquals("NVDA", runBlocking { app.store.state.first().lastOpenedSymbol })
            ui.onNodeWithContentDescription("Back to Stocks").performClick()
            ui.onNodeWithContentDescription("More").assertIsDisplayed()
            device.swipe(120, device.displayHeight * 2 / 3, 120, device.displayHeight / 3, 30)
            ui.waitForIdle()
            val row = ui.onNodeWithContentDescription("GOOG,", substring = true)
            val originalY = row.fetchSemanticsNode().positionInRoot.y
            row.performClick()
            resize(840, 1100)
            ui.waitUntil(5000) { visible("More") && detail("GOOG") }
            resize(390, 844)
            ui.waitUntil(5000) { visible("Back to Stocks") }
            ui.onNodeWithContentDescription("Back to Stocks").performClick()
            ui.waitForIdle()
            assertEquals(originalY, row.fetchSemanticsNode().positionInRoot.y, 1f)
        } finally {
            device.executeShellCommand("wm size $saved")
            app.clock = clock
            app.replay = history
            runBlocking {
                val key = androidx.datastore.preferences.core.stringPreferencesKey("lastOpenedSymbol")
                app.marketPreferences.edit { updated ->
                    val previous = prefs[key]
                    if (previous == null) updated.remove(key) else updated[key] = previous
                }
            }
        }
    }
}
