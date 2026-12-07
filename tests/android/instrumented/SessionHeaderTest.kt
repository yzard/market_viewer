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

    private fun detail(at: String, vararg labels: String) {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FixtureApplication
        val before = runBlocking { app.store.state.first() }
        try {
            app.useReplay(at)
            runBlocking {
                app.store.changeSettings { it.copy(interval = Interval.Manual) }
                app.store.editList { listOf(Ticker("NVDA","NVIDIA Corporation")) }
                app.store.saveSnapshot { Snapshot() }
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNodeWithText("NVDA",useUnmergedTree = true).performClick()
                for (label in labels) ui.onNode(hasText(label) and hasAnyAncestor(hasTestTag("detailHeader")),useUnmergedTree = true).assertIsDisplayed()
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

    @Test fun sundayNightBeginsMonday() = detail("2026-12-06T21:10","Overnight","Mon Dec 7 trading day","Schedule: US 23/5 · Nasdaq")
    @Test fun mondayPauseShowsResume() = detail("2026-12-07T20:30","Market closed","Paused · resumes 9:00 PM")
    @Test fun mlkHolidayShowsResume() = detail("2027-01-18T14:00","Market closed","Holiday · resumes 9:00 PM")
    @Test fun weekendShowsSundayResume() = detail("2026-12-12T12:00","Market closed","Resumes Sun 9:00 PM")
    @Test fun preMarketShowsEarlyClose() = detail("2026-12-24T08:00","Pre-Market","Early close 1:00 PM")
    @Test fun shortenedPostMarketUsesEarlyBoundary() = detail("2026-12-24T14:00","After Hours","Thu Dec 24 trading day")
}
