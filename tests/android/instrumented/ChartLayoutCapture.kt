package info.zhuoyin.marketviewer

import android.graphics.Bitmap
import android.util.Log
import android.view.WindowInsets
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@CaptureOnly
class ChartLayoutCapture {
    @get:Rule val ui = createEmptyComposeRule()

    @Test fun capture() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val app = inst.targetContext.applicationContext as FixtureApplication
        val name = requireNotNull(InstrumentationRegistry.getArguments().getString("shot"))
        val hold = name.contains("skeleton")
        app.useReplay("2026-12-04T17:45")
        val h = requireNotNull(app.replay)
        val pending = CompletableDeferred<ChartHistory?>()
        app.testSource = object : MarketData by app.yahoo {
            override suspend fun history(symbol: String, range: ChartRange) = if (hold) pending.await() else h
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) = emptyMap<String, Quote>()
        }
        val quote = Quote(h.price, h.previous, h.bars.takeLast(36).map { it.close }, app.clock.millis(),
            venue = h.venue, marketTime = h.marketTime, regularOpen = h.open, regularHigh = h.high, regularLow = h.low,
            regularVolume = h.volume, yearHigh = h.yearHigh, yearLow = h.yearLow,
            print = SessionPrint(Session.AFTER_HOURS, h.price + .18, app.clock.instant().epochSecond - 60, "Replay"))
        runBlocking {
            app.store.changeSettings { it.copy(interval = Interval.Manual, theme = if (name.endsWith("light")) Theme.Light else Theme.Dark) }
            app.store.editList { tickers -> tickers.sortedBy { it.symbol != "NVDA" } }
            app.store.select("NVDA")
            app.store.saveSnapshot { it.copy(quotes = it.quotes + ("NVDA" to quote), attempted = app.clock.millis()) }
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                if (ui.onAllNodesWithContentDescription("Remove NVDA from watchlist").fetchSemanticsNodes().isEmpty()) {
                    ui.onNodeWithContentDescription("NVDA,", substring = true).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                }
                val plot = if (hold) ui.onNodeWithTag("chartSkeleton") else ui.onNodeWithContentDescription("Candlestick chart for NVDA", substring = true)
                ui.waitUntil(5000) { runCatching { plot.isDisplayed() }.getOrDefault(false) }
                plot.assertIsDisplayed()
                val plotBounds = plot.getUnclippedBoundsInRoot()
                val height = (plotBounds.bottom - plotBounds.top).value
                val header = ui.onNodeWithTag("statsHeader")
                val row = ui.onNodeWithTag("statsRow-Open")
                val headBounds = header.getUnclippedBoundsInRoot()
                val firstBounds = row.getUnclippedBoundsInRoot()
                if (!hold) {
                    header.assertIsDisplayed()
                    row.assertIsDisplayed()
                }
                val rows = ui.onAllNodes(SemanticsMatcher("statistics rows") { node ->
                    node.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.TestTag) { "" }.startsWith("statsRow-")
                }).fetchSemanticsNodes()
                scenario.onActivity { activity ->
                    val view = activity.window.decorView
                    val insets = view.rootWindowInsets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                    val density = activity.resources.displayMetrics.density
                    val bottom = (view.height - insets.bottom) / density
                    val pane = bottom - insets.top / density
                    val visible = rows.count { it.positionInRoot.y + it.size.height <= bottom * density + 1 }
                    Log.i("ChartLayout", "$name pane=$pane plot=$height header=$headBounds first=$firstBounds bottom=$bottom rows=$visible/${rows.size}")
                    assertEquals(chartTotalHeight(androidx.compose.ui.unit.Dp(pane)).value, height, .6f)
                    if (!hold) assertTrue(firstBounds.bottom.value <= bottom + 1)
                }
                androidx.test.uiautomator.UiDevice.getInstance(inst).waitForIdle()
                // Semantics can settle before the system removes the launch window.
                fun captureContent(): Bitmap {
                    val deadline = android.os.SystemClock.elapsedRealtime() + 5000
                    do {
                        val shot = inst.uiAutomation.takeScreenshot()
                        val colors = mutableSetOf<Int>()
                        for (y in shot.height / 10 until shot.height * 9 / 10 step 12) {
                            for (x in shot.width / 2 until shot.width * 9 / 10 step 12) colors += shot.getPixel(x, y)
                        }
                        if (colors.size > 24) return shot
                        shot.recycle()
                        Thread.sleep(80)
                    } while (android.os.SystemClock.elapsedRealtime() < deadline)
                    error("The display did not present the detail content")
                }
                val image = captureContent()
                File(app.filesDir, "$name.png").outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                image.recycle()
            }
        } finally {
            pending.cancel()
            app.testSource = null
            app.replay = null
        }
    }
}
