package info.zhuoyin.marketviewer

import android.os.SystemClock
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@CaptureOnly
class Round7Capture {
    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val device = UiDevice.getInstance(inst)
    private val out = File(app.filesDir, "v018").apply { mkdirs() }
    private val polls = AtomicInteger()
    private val tickers = listOf("NVDA", "VOO", "QQQ", "IBKR").map { name -> defaults.first { it.symbol == name } }
    private fun stamp(time: String) = LocalDateTime.parse("2026-12-07T$time").atZone(eastern).toEpochSecond()

    private fun fixture(time: String, language: Language, ticking: Boolean = false) {
        app.useReplay("2026-12-07T$time")
        val instant = app.clock.instant()
        if (ticking) app.clock = Clock.offset(Clock.systemUTC(), Duration.between(Instant.now(), instant))
        val base = previewMarketState().snapshot.quotes
        val quotes = tickers.associate { ticker ->
            val index = tickers.indexOf(ticker)
            val price = listOf(138.81, 669.37, 518.42, 184.65)[index]
            val overnight = when (ticker.symbol) {
                "IBKR" -> null
                "VOO" -> SessionPrint(Session.OVERNIGHT,668.42,stamp("03:55:00"),"Fixture")
                else -> SessionPrint(Session.OVERNIGHT,if (index == 0) 137.02 else 517.10,stamp("03:54:00"),"Fixture")
            }
            ticker.symbol to base.getValue(ticker.symbol).copy(price = price, previous = price * .99,
                venue = VenueInfo(if (ticker.symbol == "VOO") "PCX" else "NMS"), marketTime = app.replay!!.marketTime,
                print = overnight, fetched = instant.toEpochMilli())
        }
        app.testSource = object : MarketData {
            override suspend fun quote(ticker: Ticker) = quotes[ticker.symbol]
            override suspend fun sessionQuotes(tickers: List<Ticker>,clock: Clock,liveOnly: Boolean): Map<String,Quote> {
                polls.incrementAndGet()
                return tickers.associate { ticker ->
                    val quote = quotes.getValue(ticker.symbol)
                    val print = when {
                        time == "04:00:36" && ticker.symbol == "NVDA" -> SessionPrint(Session.PRE_MARKET,139.40,stamp(time),"Fixture")
                        ticker.symbol == "VOO" && time == "03:55:00" -> quote.print
                        else -> null
                    }
                    ticker.symbol to quote.copy(print = print, fetched = clock.millis())
                }
            }
            override suspend fun history(symbol: String, range: ChartRange) = app.replay
            override fun lastSales(ticker: Ticker,info: VenueInfo,schedule: MarketSchedule) = flowOf(
                if (ticker.symbol != "NVDA") emptyList() else (0..414).map { minute ->
                    LastSale(stamp("03:54:00") - (414-minute)*60L,137.02 + kotlin.math.sin((minute-414)*.09)*.23)
                })
            override suspend fun search(query: String) = emptyList<Ticker>()
            override suspend fun news() = emptyList<Article>()
        }
        runBlocking {
            app.store.changeSettings { it.copy(theme = Theme.Dark, language = language, interval = Interval.Manual) }
            app.store.editList { tickers }
            app.store.select("NVDA")
            app.store.position("NVDA") { null }
            app.store.saveSnapshot { Snapshot(quotes = quotes, attempted = instant.toEpochMilli()) }
        }
    }

    private fun resize(width: Int, height: Int) {
        val density = app.resources.displayMetrics.density
        device.executeShellCommand("wm size ${(width*density).roundToInt()}x${(height*density).roundToInt()}")
        SystemClock.sleep(500)
    }
    private fun shot(name: String) {
        ui.waitForIdle()
        captureReleaseFrame(inst,out,name)
    }
    private fun open(symbol: String) = ui.onNodeWithContentDescription("$symbol,", substring = true).performClick()

    @Test fun handoff() {
        resize(393,852)
        fixture("03:55:00", Language.English)
        ActivityScenario.launch(MainActivity::class.java).use {
            ui.waitUntil(8000) { polls.get() > 0 }
            ui.onNodeWithText("137.02", useUnmergedTree = true).assertIsDisplayed()
            shot("handoff-nasdaq-355-dark")
        }
        fixture("04:00:03", Language.Chinese)
        ActivityScenario.launch(MainActivity::class.java).use {
            ui.onNodeWithText("美东时间", substring = true).assertIsDisplayed()
            shot("header-zh-timezone-dark")
            open("NVDA")
            ui.onNodeWithText("等待报价").assertIsDisplayed()
            ui.onNodeWithText("暂无夜盘成交").assertDoesNotExist()
            shot("handoff-nasdaq-400-waiting-dark")
        }
        fixture("04:00:36", Language.English)
        ActivityScenario.launch(MainActivity::class.java).use {
            open("NVDA")
            ui.waitUntil(8000) { ui.onAllNodesWithText("139.40").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("139.40").assertIsDisplayed()
            shot("handoff-pre-print-dark")
        }
    }

    @Test fun editLive() {
        resize(960,640)
        fixture("10:15:00", Language.English, ticking = true)
        ActivityScenario.launch(MainActivity::class.java).use {
            ui.onNodeWithContentDescription("More").performClick()
            ui.onNodeWithText("Edit Watchlist").performClick()
            ui.onNodeWithText("Done").assertIsDisplayed()
            val before = polls.get()
            ui.waitUntil(22_000) { polls.get() > before }
            ui.onNodeWithTag("attribution").performScrollTo()
            ui.onNodeWithText("Live · Updated", substring = true).assertIsDisplayed()
            ui.onNodeWithText("Delayed · Retrying", substring = true).assertDoesNotExist()
            shot("edit-watchlist-live-dark")
        }
    }

    @Test fun keyboard() {
        fixture("04:00:36", Language.English)
        for (height in listOf(640,393)) {
            resize(900,height)
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                if (height < 480) open("NVDA")
                ui.onNodeWithText("Add position").performScrollTo().performClick()
                ui.waitUntil(6000) { ui.onAllNodesWithTag("positionShares").fetchSemanticsNodes().isNotEmpty() }
                fun enter(tag: String, value: String) {
                    val field = ui.onNodeWithTag(tag)
                    if (!field.isDisplayed()) field.performScrollTo()
                    field.performClick().performTextInput(value)
                }
                enter("positionShares", "10")
                enter("positionCost", "125")
                // Android can report the IME as shown while only its navigation strip is visible.
                var keyboardTop = 0
                ui.waitUntil(15_000) {
                    var expanded = false
                    scenario.onActivity { activity ->
                        val decor = activity.window.decorView
                        val insets = androidx.core.view.ViewCompat.getRootWindowInsets(decor)
                        val heightPx = insets?.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime())?.bottom ?: 0
                        expanded = heightPx > 100 * decor.resources.displayMetrics.density
                        keyboardTop = decor.height - heightPx
                    }
                    expanded
                }
                device.waitForIdle()
                val save = ui.onNodeWithText("Save Position")
                if (!save.isDisplayed()) save.performScrollTo()
                save.assertIsDisplayed().assertIsEnabled()
                if (height < 480) shot("position-form-landscape-ime-dark")
                // Tap through Android's input dispatcher, including the IME window.
                val button = device.findObject(androidx.test.uiautomator.By.text("Save Position"))
                assertNotNull(button)
                val buttonBottom = button.visibleBounds.bottom
                assertTrue("Save must be above the expanded keyboard", buttonBottom <= keyboardTop)
                File(out,"keyboard.tsv").appendText("$height\t$buttonBottom\t$keyboardTop\n")
                button.click()
                ui.waitUntil(5000) { runBlocking {
                    app.store.state.first().positions["NVDA"]?.let { it.shares == 10.0 && it.avgCost == 125.0 } == true
                } }
            }
            runBlocking { app.store.position("NVDA") { null } }
        }
    }
}
