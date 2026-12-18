package info.zhuoyin.marketviewer

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.File
import java.time.*
import kotlin.math.abs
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
    private val out = File(app.filesDir, "round8g")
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
            captureReleaseFrame(inst, out.apply { mkdirs() }, "pnl-r8g-$name",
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
            app.store.updateTable(PortfolioTable.RETURNS) { PnlTablePrefs() }
        }
    }

    @After fun restore() {
        device.executeShellCommand("wm size reset")
        SystemClock.sleep(250)
        app.lastLaunchRefresh = originalLaunchRefresh
        app.clock = originalClock
        app.replay = null
        app.testSource = null
        runBlocking {
            (symbols + saved.positions.keys).distinct().forEach { k -> app.store.position(k) { saved.positions[k] } }
            app.store.editList { saved.tickers }
            app.store.saveSnapshot { saved.snapshot }
            app.store.changeSettings { saved.settings }
            app.store.updateTable(PortfolioTable.RETURNS) { saved.pnlTable }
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
            ui.onNodeWithText(if (zh) "持仓" else "Portfolio").performClick()
            node("holdingsHeader").assertIsDisplayed()
            block(scenario)
        }
    }

    private fun openColumns() {
        node("pnlEditColumns").assert(hasAnyAncestor(hasTestTag("holdingsHeader"))).performClick()
    }

    private fun finishColumns() {
        node("finishColumns").performClick()
    }

    @Test fun defaultsLabelsAndEditorAtFoldWidths() {
        for (width in listOf(345,1100)) for (zh in listOf(true,false)) page(width, zh) {
            val lang = if (zh) "zh" else "en"
            val viewport = if (width == 345) "cover" else "inner"
            val ctx = app.localized(if (zh) Language.Chinese else Language.English)
            ui.onNodeWithText(if (zh) "排序" else "Sort").assertDoesNotExist()
            for (col in PnlColumn.returnsColumns) node("pnlHeader_${col.id}").assertContentDescriptionContains(ctx.getString(col.label), substring = true)
            node("pnlHeader_market_value").assertContentDescriptionContains(
                ctx.getString(R.string.pnl_a11y_sorted_desc, ctx.getString(PnlColumn.MARKET_VALUE.label)))
            ui.onNodeWithTag("pnlEditColumns").assertIsDisplayed().assertTextEquals(if (zh) "编辑列" else "Edit Columns")
            shot("default-$viewport-$lang")
            openColumns()
            node("pnlColCheck_symbol").assertIsOn().assertIsNotEnabled()
            node("pnlColUp_symbol").assertDoesNotExist()
            node("pnlColUp_shares").assertIsNotEnabled()
            node("pnlColCheck_open_date").assertIsOn().assertIsEnabled()
            shot("edit-sheet-$viewport-$lang")
        }
    }

    @Test fun rowsAreSingleLineAndCompact() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) page(width, zh) {
            val symbolTexts = ui.onAllNodes(
                hasAnyAncestor(hasTestTag("pnlCell_AAPL_symbol")) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text),
                useUnmergedTree = true,
            )
            symbolTexts.assertCountEquals(1)
            symbolTexts[0].assertTextEquals("AAPL")
            for (retired in listOf("2/10 开仓", "今日开仓", "Opened Feb 10", "Opened today")) {
                ui.onNodeWithText(retired).assertDoesNotExist()
            }
            assertEquals(48f * density, bounds("pnlCell_VOO_symbol").height, 1.5f)
            assertEquals(44f * density, bounds("pnlHeader_symbol").height, 1.5f)
            assertEquals(48.5f * density, bounds("pnlScrollRow_NVDA").top - bounds("pnlScrollRow_VOO").top, 2f)
        }
    }

    @Test fun openDateColumnDefaultPositionAndFormat() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) page(width, zh) {
            assertTrue(bounds("pnlHeader_avg_cost").right <= bounds("pnlHeader_open_date").left + 1.5f)
            assertTrue(bounds("pnlHeader_open_date").right <= bounds("pnlHeader_price").left + 1.5f)
            assertEquals(96f * density, bounds("pnlHeader_open_date").width, 1.5f)
            node("pnlHeader_open_date").assertContentDescriptionContains(if (zh) "开仓日期" else "Opened", substring = true)
            if (width == 345) node("pnlHeader_open_date").assertIsDisplayed()

            fun cellText(sym: String): String {
                val matcher = hasAnyAncestor(hasTestTag("pnlCell_${sym}_open_date")) and
                    SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
                val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                ui.onNode(matcher, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                val res = layouts.single()
                assertFalse("$sym overflow", res.hasVisualOverflow)
                return res.layoutInput.text.text
            }
            assertEquals(if (zh) "2026/02/10" else "Feb 10, 2026", cellText("AAPL"))
            assertEquals(if (zh) "今日" else "Today", cellText("AMD"))
            assertEquals(if (zh) "2024/06/03" else "Jun 3, 2024", cellText("NVDA"))
            ui.onNode(
                hasAnyAncestor(hasTestTag("pnlCell_AAPL_open_date")) and
                    hasContentDescription(if (zh) "开仓日期, 2026年2月10日" else "Opened, February 10, 2026"),
                useUnmergedTree = true,
            ).assertExists()
        }
    }

    @Test fun editSheetShowsTogglesAndReordersOpenDate() = page(345, true) { scenario ->
        openColumns()
        node("pnlColCheck_open_date").assertIsOn().assertIsEnabled()
        node("pnlColCheck_open_date").performClick()
        until { "open_date" in it.hidden }
        finishColumns()
        node("pnlHeader_open_date").assertDoesNotExist()
        openColumns()
        node("pnlColCheck_open_date").performClick()
        until { "open_date" !in it.hidden }
        finishColumns()
        node("pnlHeader_open_date").assertIsDisplayed()
        openColumns()
        node("pnlColUp_open_date").performClick()
        until { it.order[2] == "open_date" }
        finishColumns()
        assertTrue(bounds("pnlHeader_open_date").left < bounds("pnlHeader_avg_cost").left)
        openColumns()
        repeat(2) { node("pnlColDown_open_date").performClick() }
        until { it.order[4] == "open_date" }
        finishColumns()
        scenario.recreate()
        assertEquals("open_date", prefs().order[4])
        openColumns()
        node("pnlColReset").performClick()
        until { it == PnlTablePrefs() }
    }

    @Test fun openDateHeaderSortsChronologically() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) {
            runBlocking { app.store.updateTable(PortfolioTable.RETURNS) { PnlTablePrefs() } }
            page(width, zh) { scenario ->
                val lang = if (zh) "zh" else "en"
                val viewport = if (width == 345) "cover" else "inner"
                node("pnlHeader_open_date").performTouchInput { click() }
                until { it.sortColumn == "open_date" && it.sortAscending }
                val ascOrder = listOf("NVDA", "QQQ", "VOO", "TSLA", "AAPL", "AMD")
                for (i in 0 until ascOrder.lastIndex) {
                    assertTrue(bounds("pnlScrollRow_${ascOrder[i]}").top < bounds("pnlScrollRow_${ascOrder[i + 1]}").top)
                }
                node("pnlHeader_open_date").assertContentDescriptionContains(if (zh) "升序排列" else "sorted ascending", substring = true)
                shot("sorted-open-date-$viewport-$lang")
                node("pnlHeader_open_date").performTouchInput { click() }
                until { it.sortColumn == "open_date" && !it.sortAscending }
                val descOrder = ascOrder.reversed()
                for (i in 0 until descOrder.lastIndex) {
                    assertTrue(bounds("pnlScrollRow_${descOrder[i]}").top < bounds("pnlScrollRow_${descOrder[i + 1]}").top)
                }
                scenario.recreate()
                assertEquals("open_date", prefs().sortColumn)
                assertFalse(prefs().sortAscending)
            }
        }
    }

    @Test fun scrolledTableKeepsSymbolFrozenWithOpenDate() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) page(width, zh) {
            val lang = if (zh) "zh" else "en"
            val viewport = if (width == 345) "cover" else "inner"
            val frozen = bounds("pnlHeader_symbol").left
            repeat(4) { node("pnlScrollRow_VOO").performTouchInput { swipeLeft() } }
            node("pnlHeader_open_pct").assertIsDisplayed()
            assertEquals(frozen, bounds("pnlHeader_symbol").left, 0.5f)
            assertEquals(frozen, bounds("pnlCell_VOO_symbol").left, 0.5f)
            assertEquals(bounds("pnlHeader_open_pct").left, bounds("pnlCell_VOO_open_pct").left, 0.5f)
            if (width == 345) {
                node("pnlHeader_open_date").assertIsNotDisplayed()
            }
            shot("scrolled-frozen-$viewport-$lang")
            repeat(4) {
                node("pnlScrollRow_VOO").performTouchInput {
                    swipe(percentOffset(0.35f, 0.5f), percentOffset(0.95f, 0.5f))
                }
            }
            node("pnlHeader_open_date").assertIsDisplayed()
            assertEquals(bounds("pnlHeader_open_date").left, bounds("pnlCell_VOO_open_date").left, 0.5f)
        }
    }

    @Test fun headerThirdTapRestoresDefault() {
        for ((width, zh) in listOf(345 to true, 1100 to false)) {
            runBlocking { app.store.updateTable(PortfolioTable.RETURNS) { PnlTablePrefs() } }
            page(width, zh) { scenario ->
                val lang = if (zh) "zh" else "en"
                val viewport = if (width == 345) "cover" else "inner"
                if (width == 345) {
                    node("pnlScrollRow_VOO").performTouchInput {
                        swipe(percentOffset(0.90f, 0.5f), percentOffset(0.50f, 0.5f))
                    }
                }
                node("pnlHeader_price").performTouchInput { click() }
                until { it.sortColumn == "price" && it.sortAscending }
                node("pnlHeader_price").performTouchInput { click() }
                until { it.sortColumn == "price" && !it.sortAscending }
                val onClickLabel = node("pnlHeader_price").fetchSemanticsNode().config[SemanticsActions.OnClick].label
                assertTrue("Expected reset label, got '$onClickLabel'",
                    onClickLabel?.contains(if (zh) "恢复默认排序" else "Restore default sort") == true)
                node("pnlHeader_price").performTouchInput { click() }
                until { it.sortColumn == "market_value" && !it.sortAscending }
                assertTrue(bounds("pnlScrollRow_VOO").top < bounds("pnlScrollRow_NVDA").top)
                shot("sort-reset-$viewport-$lang")
                scenario.recreate()
                assertEquals("market_value", prefs().sortColumn)
                assertFalse(prefs().sortAscending)
            }
        }
    }

    @Test fun marketValueHeaderTogglesOnly() = page(1100, false) {
        node("pnlHeader_market_value").performTouchInput { click() }
        until { it.sortColumn == "market_value" && it.sortAscending }
        node("pnlHeader_market_value").performTouchInput { click() }
        until { it.sortColumn == "market_value" && !it.sortAscending }
        node("pnlHeader_market_value").performTouchInput { click() }
        until { it.sortColumn == "market_value" && it.sortAscending }
    }

    @Test fun editorHidesMovesRestoresAndResets() = page(345, false) { scenario ->
        openColumns()
        node("pnlColCheck_avg_cost").performClick()
        repeat(3) { node("pnlColUp_price").performClick() }
        until { it.order[1] == "price" && "avg_cost" in it.hidden }
        finishColumns()
        scenario.recreate()
        node("pnlHeader_avg_cost").assertDoesNotExist()
        assertTrue(bounds("pnlHeader_price").left < bounds("pnlHeader_shares").left)
        openColumns()
        node("pnlColReset").performClick()
        until { it == PnlTablePrefs() }
        finishColumns()
        node("pnlHeader_avg_cost").assertIsDisplayed()
    }

    @Test fun narrowMoneyCellsShrinkThenCompactAndKeepExactSpokenValues() {
        runBlocking {
            app.store.position("AAPL") { it!!.copy(shares = 100000.0, totalCost = 22850000.0) }
            app.store.updateTable(PortfolioTable.RETURNS) { it.move(PnlColumn.MARKET_VALUE, "shares").resize(PnlColumn.MARKET_VALUE, 72) }
        }
        for (zh in listOf(false, true)) page(345, zh) {
            fun layout(symbol: String): androidx.compose.ui.text.TextLayoutResult {
                val text = hasAnyAncestor(hasTestTag("pnlCell_${symbol}_market_value")) and
                    SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
                val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                ui.onNode(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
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
        drag("pnlHeader_market_value", -366f)
        until { it.order[1] == "market_value" }
        drag("pnlHeader_today_pct", -536f)
        until { it.order[1] == "today_pct" }
        scenario.recreate()
        assertTrue(bounds("pnlHeader_market_value").left < bounds("pnlHeader_shares").left)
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
    }

    @Test fun bodyScrollFreezesSymbolAndHeaderTapsSortRows() = page(345, true) { scenario ->
        val frozen = bounds("pnlHeader_symbol").left
        repeat(4) { node("pnlScrollRow_VOO").performTouchInput { swipeLeft() } }
        node("pnlHeader_open_pct").assertIsDisplayed()
        assertEquals(frozen, bounds("pnlHeader_symbol").left, .5f)
        assertEquals(frozen, bounds("pnlCell_VOO_symbol").left, .5f)
        assertEquals(bounds("pnlHeader_open_pct").left, bounds("pnlCell_VOO_open_pct").left, .5f)
        node("pnlHeader_open_pct").performTouchInput { click() }
        until { it.sortColumn == "open_pct" && it.sortAscending }
        assertTrue(bounds("pnlScrollRow_TSLA").top < bounds("pnlScrollRow_NVDA").top)
        node("pnlHeader_open_pct").performTouchInput { click() }
        until { it.sortColumn == "open_pct" && !it.sortAscending }
        assertTrue(bounds("pnlScrollRow_NVDA").top < bounds("pnlScrollRow_TSLA").top)
        node("pnlHeader_open_pct").assertContentDescriptionContains("降序排列", substring = true)
        scenario.recreate()
        node("pnlHeader_open_pct").assertContentDescriptionContains("降序排列", substring = true)
    }
}
