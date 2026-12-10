package info.zhuoyin.marketviewer

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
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

class PnlTableDeviceTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val device = UiDevice.getInstance(inst)
    private val originalClock = app.clock
    private val originalLaunchRefresh = app.lastLaunchRefresh
    private val saved = runBlocking { app.store.state.first() }
    private val density get() = app.resources.displayMetrics.density
    private val out = File(app.filesDir, "round8f")
    private val symbols = listOf("NVDA","VOO","QQQ","AAPL","TSLA","AMD")
    private val tickers = symbols.zip(listOf("NVIDIA","Vanguard S&P 500 ETF","Invesco QQQ Trust",
        "Apple","Tesla","Advanced Micro Devices"), ::Ticker)
    private val qty = listOf(100.0,25.0,12.0,40.0,15.0,30.0)
    private val costs = listOf(118.40,512.30,455.0,228.50,410.0,142.0)
    private val dates = listOf("2024-06-03","2025-03-14","2024-11-20","2026-02-10","2025-12-01","2026-12-09")
    private fun node(tag: String) = ui.onNodeWithTag(tag, useUnmergedTree = true)
    private fun bounds(tag: String) = node(tag).fetchSemanticsNode().boundsInRoot
    private fun prefs() = runBlocking { app.store.state.first().pnlTable }
    private fun until(test: (PnlTablePrefs) -> Boolean) = ui.waitUntil(6000) { test(prefs()) }
    private fun shot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("releaseShots") == "yes") {
            ui.waitForIdle()
            captureReleaseFrame(inst, out.apply { mkdirs() }, "pnl-r8f-$name",
                maxWidth = if (device.displayWidth / density > 1000) 1280 else 720)
        }
    }
    @Before fun fixture() {
        app.useReplay("2026-12-09T12:00")
        val prices = listOf(138.81,669.37,590.20,245.10,352.40,143.10)
        val prior = listOf(134.97,679.49,588.10,243.70,360.0,140.0)
        val year = listOf(134.25,612.80,520.40,0.0,445.0,0.0)
        val quotes = symbols.mapIndexed { i, symbol ->
            symbol to Quote(prices[i],prior[i],listOf(prior[i], prices[i]),app.clock.millis(),
                venue = VenueInfo("NMS"), currency = "USD", marketTime = app.clock.instant().epochSecond)
        }.toMap()
        app.testSource = object : MarketData {
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) = if (liveOnly) emptyMap() else quotes.filterKeys { key -> tickers.any { it.symbol == key } }
            override suspend fun quote(ticker: Ticker): Quote? = null
            override suspend fun history(symbol: String, range: ChartRange) = app.replay
            override suspend fun search(query: String) = emptyList<Ticker>()
            override suspend fun news() = emptyList<Article>()
            override suspend fun yearEnd(symbol: String, date: LocalDate, zone: ZoneId) =
                YearEndClose(2025, "2025-12-31", year[symbols.indexOf(symbol)], date.toString())
        }
        runBlocking {
            app.store.editList { tickers }
            saved.positions.keys.forEach { k -> app.store.position(k) { null } }
            symbols.forEachIndexed { i, k -> app.store.position(k) { Position(qty[i], costs[i], dates[i]) } }
            app.store.saveSnapshot { Snapshot(quotes = quotes, attempted = app.clock.millis()) }
            app.store.updatePnlTable { PnlTablePrefs() }
        }
    }
    @After fun restore() {
        device.executeShellCommand("wm size reset")
        app.lastLaunchRefresh = originalLaunchRefresh
        app.clock = originalClock
        app.replay = null
        app.testSource = null
        runBlocking {
            (symbols + saved.positions.keys).distinct().forEach { k -> app.store.position(k) { saved.positions[k] } }
            app.store.editList { saved.tickers }
            app.store.saveSnapshot { saved.snapshot }
            app.store.changeSettings { saved.settings }
            app.store.updatePnlTable { saved.pnlTable }
            saved.lastOpenedSymbol?.let { app.store.select(it) }
        }
    }

    private fun page(width: Int, zh: Boolean, block: (ActivityScenario<MainActivity>) -> Unit) {
        device.executeShellCommand("wm size ${(width*density).roundToInt()}x${(840*density).roundToInt()}")
        SystemClock.sleep(350)
        runBlocking { app.store.changeSettings { it.copy(theme = Theme.Dark, interval = Interval.Manual,
            language = if (zh) Language.Chinese else Language.English) } }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ui.onNodeWithContentDescription(if (zh) "更多" else "More").performClick()
            ui.onNodeWithText(if (zh) "盈亏" else "P&L").performClick()
            node("pnlEditColumns").assertIsDisplayed()
            block(scenario)
        }
    }

    @Test fun defaultsLabelsAndEditorAtFoldWidths() {
        for (width in listOf(345,1100)) for (zh in listOf(true,false)) page(width, zh) {
            val lang = if (zh) "zh" else "en"
            val viewport = if (width == 345) "cover" else "inner"
            val ctx = app.localized(if (zh) Language.Chinese else Language.English)
            ui.onNodeWithText(if (zh) "排序" else "Sort").assertDoesNotExist()
            for (col in PnlColumn.entries) node("pnlHeader_${col.id}").assertContentDescriptionContains(ctx.getString(col.label), substring = true)
            node("pnlHeader_market_value").assertContentDescriptionContains(
                ctx.getString(R.string.pnl_a11y_sorted_desc, ctx.getString(PnlColumn.MARKET_VALUE.label)))
            shot("default-$viewport-$lang")
            if (width == 345) {
                node("pnlEditColumns").performClick()
                node("pnlColCheck_symbol").assertIsOn().assertIsNotEnabled()
                node("pnlColUp_symbol").assertDoesNotExist()
                node("pnlColUp_shares").assertIsNotEnabled()
                shot("edit-sheet-$lang")
            }
        }
    }

    @Test fun editorHidesMovesRestoresAndResets() = page(345, false) { scenario ->
        node("pnlEditColumns").performClick()
        node("pnlColCheck_avg_cost").performClick()
        repeat(2) { node("pnlColUp_price").performClick() }
        until { it.order[1] == "price" && "avg_cost" in it.hidden }
        ui.onNodeWithText("Done").performClick()
        scenario.recreate()
        node("pnlHeader_avg_cost").assertDoesNotExist()
        assertTrue(bounds("pnlHeader_price").left < bounds("pnlHeader_shares").left)
        node("pnlEditColumns").performClick()
        node("pnlColReset").performClick()
        until { it == PnlTablePrefs() }
        ui.onNodeWithText("Done").performClick()
        node("pnlHeader_avg_cost").assertIsDisplayed()
    }

    @Test fun narrowMoneyCellsShrinkThenCompactAndKeepExactSpokenValues() {
        runBlocking {
            app.store.position("AAPL") { it!!.copy(shares = 100000.0, totalCost = 22850000.0) }
            app.store.updatePnlTable { it.move(PnlColumn.MARKET_VALUE, "shares").resize(PnlColumn.MARKET_VALUE, 72) }
        }
        for (zh in listOf(false, true)) page(345, zh) {
            fun layout(symbol: String): androidx.compose.ui.text.TextLayoutResult {
                val text = hasAnyAncestor(hasTestTag("pnlCell_${symbol}_market_value")) and
                    SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult)
                val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                ui.onNode(text, useUnmergedTree = true).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
                return layouts.single().also { assertFalse("$symbol: ${it.layoutInput.text}, ${it.layoutInput.style}, ${it.size}, width=${it.multiParagraph.width}, height=${it.multiParagraph.height}", it.hasVisualOverflow) }
            }
            val full = layout("VOO")
            assertEquals("$16,734.25", full.layoutInput.text.text)
            assertTrue(full.layoutInput.style.fontSize.value < 13.5f)
            val compact = layout("AAPL").layoutInput.text.text
            assertTrue(compact, compact.endsWith(if (zh) "万" else "M"))
            ui.onNode(hasAnyAncestor(hasTestTag("pnlCell_AAPL_market_value")) and
                hasContentDescription("$24,510,000.00", substring = true), useUnmergedTree = true).assertExists()
        }
    }

    private fun drag(tag: String, deltaDp: Float) = node(tag).performTouchInput {
        down(center)
        advanceEventTime(650)
        moveBy(Offset(deltaDp * density, 0f))
        up()
    }

    @Test fun headerDragReordersAndDividerDragResizes() = page(1100, true) { scenario ->
        val frozen = bounds("pnlHeader_symbol").left
        drag("pnlHeader_symbol", 120f)
        assertEquals(frozen, bounds("pnlHeader_symbol").left, .5f)
        drag("pnlHeader_market_value", -270f)
        until { it.order[1] == "market_value" }
        drag("pnlHeader_today_pct", -440f)
        until { it.order[1] == "today_pct" }
        scenario.recreate()
        assertTrue(bounds("pnlHeader_market_value").left < bounds("pnlHeader_shares").left)
        shot("reordered-zh")
        node("pnlDivider_market_value").performTouchInput {
            down(center)
            advanceEventTime(650)
            moveBy(Offset(250 * density, 0f))
        }
        node("pnlResizeGuide").assertIsDisplayed()
        assertNull(prefs().widthsDp["market_value"])
        node("pnlTableHeader").performTouchInput { up() }
        until { it.width(PnlColumn.MARKET_VALUE) == 180 }
        drag("pnlDivider_shares", -40f)
        until { it.width(PnlColumn.SHARES) == 52 }
        scenario.recreate()
        assertEquals(180*density, bounds("pnlHeader_market_value").width, 1.1f)
        assertEquals(52*density, bounds("pnlHeader_shares").width, 1.1f)
        shot("resized-zh")
    }

    @Test fun bodyScrollFreezesSymbolAndHeaderTapsSortRows() = page(345, true) { scenario ->
        val frozen = bounds("pnlHeader_symbol").left
        repeat(3) { node("pnlScrollRow_VOO").performTouchInput { swipeLeft() } }
        node("pnlHeader_open_pct").assertIsDisplayed()
        assertEquals(frozen, bounds("pnlHeader_symbol").left, .5f)
        assertEquals(frozen, bounds("pnlCell_VOO_symbol").left, .5f)
        assertEquals(bounds("pnlHeader_open_pct").left, bounds("pnlCell_VOO_open_pct").left, .5f)
        shot("scrolled-frozen-zh")
        node("pnlHeader_open_pct").performTouchInput { click() }
        until { it.sortColumn == "open_pct" && it.sortAscending }
        assertTrue(bounds("pnlScrollRow_TSLA").top < bounds("pnlScrollRow_NVDA").top)
        node("pnlHeader_open_pct").performTouchInput { click() }
        until { it.sortColumn == "open_pct" && !it.sortAscending }
        assertTrue(bounds("pnlScrollRow_NVDA").top < bounds("pnlScrollRow_TSLA").top)
        node("pnlHeader_open_pct").assertContentDescriptionContains("降序排列", substring = true)
        shot("sorted-indicator-zh")
        scenario.recreate()
        node("pnlHeader_open_pct").assertContentDescriptionContains("降序排列", substring = true)
    }
}
