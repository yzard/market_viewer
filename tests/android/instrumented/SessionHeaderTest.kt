package info.zhuoyin.marketviewer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class SessionHeaderTest {
    @get:Rule val ui = createEmptyComposeRule()

    private fun detail(at: String, vararg labels: String, language: Language = Language.English, inspect: () -> Unit = {}) {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FixtureApplication
        val before = runBlocking { app.store.state.first() }
        try {
            app.useReplay(at)
            runBlocking {
                app.store.changeSettings { it.copy(interval = Interval.Manual, language = language) }
                app.store.editList { listOf(Ticker("NVDA","NVIDIA Corporation")) }
                app.store.saveSnapshot { Snapshot() }
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNodeWithText("NVDA",useUnmergedTree = true).performClick()
                for (label in labels) ui.onNode(hasText(label) and hasAnyAncestor(hasTestTag("detailHeader")),useUnmergedTree = true).assertIsDisplayed()
                inspect()
            }
        } finally {
            app.replay = null
            app.clock = Clock.systemUTC()
            runBlocking {
                app.store.editList { before.tickers }
                app.store.saveSnapshot { before.snapshot }
                app.store.changeSettings { before.settings }
            }
        }
    }

    @Test fun pausedReplayRestoresOfficialReadoutAfterCandleSelection() {
        detail("2026-12-07T20:30","Mon 8:30 PM EST") {
            val expected = "O 140.05  H 141.18  L 136.51  C 138.81"
            val plot = ui.onNode(hasContentDescription("Candlestick chart for NVDA, 1D",substring = true))
            ui.onNodeWithText(expected).assertIsDisplayed()
            val density = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
            plot.performTouchInput {
                down(androidx.compose.ui.geometry.Offset(width-44*density-0.1f,centerY))
            }
            ui.mainClock.advanceTimeBy(260)
            ui.waitUntil(3000) { ui.onAllNodesWithText("Candle · 7:59 PM").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("O 133.63  H 133.63  L 133.63  C 133.63").assertIsDisplayed()
            ui.onNodeWithText("Candle · 7:59 PM").assertIsDisplayed()
            plot.performTouchInput { up() }
            ui.onNodeWithText(expected).assertIsDisplayed()
        }
    }

    @Test fun chineseSessionHeaderChangesFromMissingOvernightToWaitingPre() {
        detail("2026-12-07T03:56", "夜盘", "暂无夜盘成交", language = Language.Chinese)
        detail("2026-12-07T04:00:03", "盘前", "等待报价", language = Language.Chinese) {
            ui.onNodeWithText("暂无夜盘成交").assertDoesNotExist()
        }
    }
    @Test fun sundayNightBeginsMonday() = detail("2026-12-06T21:10","Overnight","Mon Dec 7 trading day · Sun 9:10 PM EST","Schedule: US 23/5 · Nasdaq","At close · Fri Dec 4")
    @Test fun mondayPauseShowsResume() = detail("2026-12-07T20:30","Market closed","Mon 8:30 PM EST","Paused · Tue Dec 8 trading day starts 9:00 PM tonight")
    @Test fun mlkHolidayShowsResume() = detail("2027-01-18T14:00","Market closed","MLK Day · Mon 2:00 PM EST","Holiday · Tue Jan 19 trading day starts 9:00 PM tonight")
    @Test fun weekendShowsSundayResume() = detail("2026-12-12T12:00","Market closed","Mon Dec 14 trading day starts Sun 9:00 PM")
    @Test fun preMarketShowsEarlyClose() = detail("2026-12-24T08:00","Pre-Market","Early close 1:00 PM")
    @Test fun shortenedPostMarketUsesEarlyBoundary() = detail("2026-12-24T14:00","After Hours","Thu Dec 24 trading day · Thu 2:00 PM EST · Ends 5:00 PM")
}
