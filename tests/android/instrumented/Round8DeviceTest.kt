package info.zhuoyin.marketviewer

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.os.SystemClock
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.TextView
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.File
import java.time.*
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class Round8DeviceTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val device = UiDevice.getInstance(inst)
    private val saved = runBlocking { app.store.state.first() }
    private val originalClock = app.clock
    private val out = File(app.filesDir,"v019").apply { mkdirs() }
    private val stocks = listOf("NVDA","VOO","QQQ","AMD").map { s -> defaults.first { it.symbol == s } }
    private var fullCalls = 0
    private var newsCalls = 0
    private val capturing = InstrumentationRegistry.getArguments().getString("releaseShots") == "yes"
    private fun shot(name: String) {
        if (capturing) { ui.waitForIdle(); captureReleaseFrame(inst,out,name) }
    }
    private fun resize(w: Int,h: Int) {
        val density = app.resources.displayMetrics.density
        device.executeShellCommand("wm size ${(w*density).roundToInt()}x${(h*density).roundToInt()}")
        SystemClock.sleep(350)
    }

    @Before fun fixture() {
        app.useReplay("2026-12-06T22:48")
        val now = app.clock.instant()
        val data = previewMarketState().snapshot.quotes.filterKeys { symbol -> stocks.any { it.symbol == symbol } }.mapValues { (sym,q) ->
            q.copy(price = if (sym == "NVDA") 138.81 else q.price,venue = VenueInfo("NMS"),currency="USD",
                fetched = now.toEpochMilli(),marketTime = app.replay!!.marketTime,
                print = SessionPrint(Session.OVERNIGHT, if (sym == "NVDA") 140.04 else q.price*.9986,now.epochSecond,"Fixture"))
        }
        app.testSource = object : MarketData {
            override suspend fun quote(ticker: Ticker) = data[ticker.symbol]
            override suspend fun sessionQuotes(tickers: List<Ticker>,clock: Clock,liveOnly: Boolean): Map<String,Quote> {
                if (!liveOnly) fullCalls++
                return data.filterKeys { symbol -> tickers.any { it.symbol == symbol } }
            }
            override suspend fun history(symbol: String,range: ChartRange) = app.replay
            override suspend fun priorDay(symbol: String,window: TradeWindow): ChartHistory {
                val base = app.replay!!
                val bars = base.bars.filter { it.time in base.regular!! }.map { it.copy(time = window.regular + it.time - base.regular!!.first) }
                val last = bars.last().copy(close=138.81)
                return base.copy(bars = bars.dropLast(1) + last.copy(high=maxOf(last.high,last.close),low=minOf(last.low,last.close)),
                    regular=window.regular until window.close,marketTime=window.close)
            }
            override suspend fun yearEnd(symbol: String,date: LocalDate,zone: ZoneId) =
                YearEndClose(date.year-1,"2025-12-31",if (symbol == "NVDA") 134.25 else 612.80,date.toString())
            override suspend fun news(): List<Article> { newsCalls++; return emptyList() }
            override suspend fun search(query: String) = emptyList<Ticker>()
        }
        app.lastLaunchRefresh = Long.MIN_VALUE
        runBlocking {
            app.store.editList { stocks }
            saved.positions.keys.forEach { symbol -> app.store.position(symbol) { null } }
            app.store.changeSettings { it.copy(theme=Theme.Dark,language=Language.English,interval=Interval.Manual) }
            app.store.saveSnapshot { Snapshot(quotes=data,failed=setOf("NVDA"),attempted=now.toEpochMilli()) }
            app.store.select("NVDA")
        }
    }

    @After fun restore() {
        device.executeShellCommand("wm size reset")
        device.executeShellCommand("settings put system font_scale 1.0")
        app.clock = originalClock
        app.replay = null
        app.testSource = null
        app.lastLaunchRefresh = Long.MIN_VALUE
        runBlocking {
            (app.store.state.first().positions.keys + saved.positions.keys).forEach { symbol -> app.store.position(symbol) { saved.positions[symbol] } }
            app.store.editList { saved.tickers }
            app.store.changeSettings { saved.settings }
            app.store.saveSnapshot { saved.snapshot }
            saved.lastOpenedSymbol?.let { app.store.select(it) }
        }
    }
    private fun language(language: Language) = runBlocking { app.store.changeSettings { it.copy(language=language) } }
    private fun menu() = ui.onNodeWithContentDescription("More").performClick()
    private fun openEditor() {
        menu()
        ui.onNodeWithText("Edit Positions").performClick()
        ui.onNodeWithText("NVDA").performClick()
    }
    @Test fun smallWidgetRowOpensTheAppAndRefreshesTheWatchlist() {
        val host = AppWidgetHost(app, 819)
        val manager = AppWidgetManager.getInstance(app)
        val id = host.allocateAppWidgetId()
        device.executeShellCommand("appwidget grantbind --package ${app.packageName}")
        try {
            ActivityScenario.launch(WidgetPreviewActivity::class.java).use { scenario ->
                val options = Bundle().apply {
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 168)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 162)
                }
                assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, SmallWidget::class.java), options))
                lateinit var card: AppWidgetHostView
                scenario.onActivity { activity ->
                    host.startListening()
                    card = host.createView(activity, id, manager.getAppWidgetInfo(id))
                    val density = activity.resources.displayMetrics.density
                    activity.addContentView(card, FrameLayout.LayoutParams((168*density).roundToInt(), (162*density).roundToInt()))
                }
                ui.waitUntil(15_000) {
                    ui.runOnUiThread {
                        val list = card.findViewById<ListView>(R.id.ticker_list)
                        list?.count == stocks.size && list.getChildAt(0)?.findViewById<TextView>(R.id.symbol)?.text?.toString() == "NVDA"
                    }
                }
                assertEquals(0, fullCalls)
                ui.runOnUiThread {
                    val list = card.findViewById<ListView>(R.id.ticker_list)
                    assertTrue(list.performItemClick(list.getChildAt(0), 0, list.getItemIdAtPosition(0)))
                }
                ui.waitUntil(10_000) { fullCalls == 1 && !app.busy.value }
                ui.onNodeWithContentDescription("More").assertIsDisplayed()
                device.pressBack()
            }
        } finally {
            host.stopListening()
            host.deleteHost()
            device.executeShellCommand("appwidget revokebind --package ${app.packageName}")
        }
    }

    @Test fun portfolioAndHistoricalChart() {
        resize(393,852)
        ActivityScenario.launch(MainActivity::class.java).use {
            ui.waitUntil(8000) { fullCalls == 1 && !app.busy.value }
            ui.onNodeWithText("Business News").assertDoesNotExist()
            ui.onNodeWithText("Quotes may be out of date",substring=true).assertDoesNotExist()
            assertEquals(0,newsCalls)
            shot("list-after-open")
            menu()
            ui.onNodeWithText("Refresh Now").assertDoesNotExist()
            shot("overflow")
            ui.onNodeWithText("P&L").performClick()
            ui.onNodeWithText("No positions yet").assertIsDisplayed()
            shot("pnl-empty")
            runBlocking {
                app.store.position("NVDA") { Position(100.0,118.40,"2024-06-03") }
                app.store.position("VOO") { Position(25.0,512.30,"2025-03-14") }
                app.store.position("AMD") { Position(30.0,142.0,"2026-02-10") }
                app.store.editList { list -> list.filterNot { it.symbol == "VOO" } }
                assertNotNull(app.store.state.first().snapshot.quotes["VOO"])
            }
            ui.onNodeWithText("Total Value").assertIsDisplayed()
            ui.waitUntil(8000) { runBlocking { app.store.state.first().yearEnds.containsKey("VOO") } }
            shot("pnl-en")
            ui.onNodeWithText("VOO").performClick()
            ui.onNodeWithContentDescription("Back to P&L").performClick()
            ui.onNodeWithText("Total Value").assertIsDisplayed()
            resize(1100,760)
            ui.onNodeWithContentDescription("Close P&L").assertExists()
            shot("pnl-two-pane")
            resize(393,852)
            language(Language.Chinese)
            ui.onNodeWithText("总市值").assertIsDisplayed()
            shot("pnl-zh")
            language(Language.English)
            device.pressBack()
            menu()
            ui.onNodeWithText("Edit Positions").performClick()
            ui.onNodeWithText("Not in watchlist").assertIsDisplayed()
            shot("edit-all-positions")
            ui.onNodeWithText("+ Watch").performClick()
            ui.waitUntil(5000) { runBlocking { app.store.state.first().tickers.last().symbol == "VOO" } }
            val restored = runBlocking { app.store.state.first() }
            assertEquals(25.0,restored.positions.getValue("VOO").shares,0.0)
            assertNotNull(returns(restored.positions.getValue("VOO"),restored.snapshot.quotes["VOO"],null).unrealized)
            device.pressBack()
            ui.onNodeWithContentDescription("NVDA,",substring=true).performClick()
            ui.onNodeWithTag("tradeDayPager").performTouchInput { swipeRight() }
            ui.waitUntil(8000) { ui.onAllNodesWithText("+1.23 (+0.89%)").fetchSemanticsNodes().isNotEmpty() }
            assertTrue(ui.onAllNodesWithText("+1.23 (+0.89%)").fetchSemanticsNodes().indices.any {
                ui.onAllNodesWithText("+1.23 (+0.89%)")[it].isDisplayed()
            })
            shot("prior-day-chart")
        }
    }
    @Test fun narrowHeaderKeepsZone() {
        resize(680,890)
        for (scale in listOf(1f,1.3f)) {
            device.executeShellCommand("settings put system font_scale $scale")
            ActivityScenario.launch(MainActivity::class.java).use {
                for (lang in listOf(Language.English,Language.Chinese)) {
                    language(lang)
                    val text = if (lang == Language.English) "Sun 10:48 PM EST" else "周日 22:48 美东时间"
                    val node = ui.onAllNodesWithText(text).onFirst()
                    node.assertIsDisplayed()
                    val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                    node.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    assertFalse("$lang $scale $text: ${layouts.single().size}, lineRight=${layouts.single().getLineRight(0)}",layouts.single().hasVisualOverflow)
                    if (scale == 1f) shot("two-pane-header-" + if (lang == Language.English) "en" else "zh")
                }
            }
        }
    }

    @Test fun pinnedActionsClearTheLandscapeKeyboard() {
        device.executeShellCommand("settings put secure show_ime_with_hard_keyboard 1")
        for ((width,height) in listOf(915 to 412,904 to 374,882 to 690)) for (edit in listOf(false,true)) {
            resize(width,height)
            runBlocking { app.store.position("NVDA") { if (edit) Position(10.0,125.0,"2026-12-07") else null } }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                openEditor()
                for (tag in listOf("positionShares","positionCost")) {
                    val field = ui.onNodeWithTag(tag)
                    field.performScrollTo().performClick()
                    if (!edit) field.performTextReplacement(if (tag == "positionCost") "125" else "10")
                    var imeTop = 0
                    ui.waitUntil(8000) {
                        var visible = false
                        scenario.onActivity { activity ->
                            val decor = activity.window.decorView
                            val bottom = ViewCompat.getRootWindowInsets(decor)?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
                            visible = bottom > decor.resources.displayMetrics.density * 100
                            val location = IntArray(2)
                            decor.getLocationOnScreen(location)
                            imeTop = location[1] + decor.height - bottom
                        }
                        visible
                    }
                    device.waitForIdle()
                    for (button in if (edit) listOf("positionSave","positionRemove") else listOf("positionSave")) {
                        val node = ui.onNodeWithTag(button)
                        node.assertIsDisplayed()
                        val layout = node.fetchSemanticsNode().layoutInfo
                        val bounds = ui.runOnUiThread {
                            val y = layout.coordinates.positionOnScreen().y
                            y to y + layout.coordinates.size.height
                        }
                        val density = app.resources.displayMetrics.density
                        assertTrue("$width x $height $button $tag bounds=$bounds keyboard=$imeTop",bounds.second <= imeTop - (8*density).roundToInt() + 1)
                        assertTrue(bounds.first >= 0 && bounds.second-bounds.first >= (44*density).roundToInt()-1)
                    }
                }
                if (height == 412) shot("landscape-" + (if (edit) "edit" else "add") + "-ime")
                if (edit) {
                    ui.onNodeWithTag("positionRemove").performClick()
                    ui.onNodeWithText("Cancel").assertIsDisplayed()
                } else {
                    ui.onNodeWithTag("positionSave").performClick()
                    ui.waitUntil(5000) { runBlocking { app.store.state.first().positions["NVDA"]?.shares == 10.0 } }
                }
            }
        }
    }
}
