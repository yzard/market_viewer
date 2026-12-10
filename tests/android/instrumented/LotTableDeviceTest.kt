package info.zhuoyin.marketviewer

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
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

class LotTableDeviceTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val device = UiDevice.getInstance(inst)
    private val originalClock = app.clock
    private val originalLaunchRefresh = app.lastLaunchRefresh
    private val saved = runBlocking { app.store.state.first() }
    private val density get() = app.resources.displayMetrics.density
    private val out = File(app.filesDir, "round8g")
    private val today = LocalDate.of(2026, 12, 9)

    private val symbols = listOf("NVDA", "AAPL", "VOO", "AMD")
    private val tickers = listOf(
        Ticker("NVDA", "NVIDIA Corporation", "NASDAQ · EQUITY"),
        Ticker("AAPL", "Apple Inc.", "NASDAQ · EQUITY"),
        Ticker("VOO", "Vanguard S&P 500 ETF", "NYSE ARCA · ETF"),
        Ticker("AMD", "Advanced Micro Devices, Inc.", "NASDAQ · EQUITY"),
    )

    private fun fixtureLots(): List<Lot> {
        val split = SplitEvent("NVDA", "2024-06-10", 10.0, 1.0)
        val l1 = Lot("nvda-1", "NVDA", 10.0, 1150.0, "2024-06-03").adjust(listOf(split), today)
        val l2 = Lot("nvda-2", "NVDA", 40.0, 118.0, "2025-03-14")
        val l3 = Lot("nvda-3", "NVDA", 20.0, 180.0, "2026-02-10")
        val aapl = Lot("aapl-1", "AAPL", 15.0, 210.40, "2026-02-10")
        val voo = Lot("voo-1", "VOO", 25.0, 512.30, "2025-03-14")
        return listOf(l1, l2, l3, aapl, voo)
    }

    private fun node(tag: String) = ui.onNodeWithTag(tag, useUnmergedTree = true)
    private fun bounds(tag: String) = node(tag).fetchSemanticsNode().boundsInRoot
    private fun lotsNow() = runBlocking { app.store.state.first().lots }
    private fun untilLots(test: (List<Lot>) -> Boolean) = ui.waitUntil(6000) { test(lotsNow()) }
    private fun shot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("releaseShots") == "yes") {
            ui.waitForIdle()
            captureReleaseFrame(inst, out.apply { mkdirs() }, "lots-r8g-$name",
                maxWidth = if (device.displayWidth / density > 1000) 1280 else 720)
        }
    }

    private fun resetLots(lots: List<Lot>) = runBlocking {
        val cur = app.store.state.first().lots.map(Lot::symbol).distinct()
        cur.forEach { sym -> app.store.position(sym) { null } }
        lots.forEach { app.store.addLot(it) }
    }

    @Before fun fixture() {
        app.useReplay("2026-12-09T12:00")
        val quotes = mapOf(
            "NVDA" to Quote(140.00, 138.15, listOf(138.15, 140.00), app.clock.millis(), venue = VenueInfo("NMS"), currency = "USD", marketTime = app.clock.instant().epochSecond),
            "AAPL" to Quote(245.10, 243.70, listOf(243.70, 245.10), app.clock.millis(), venue = VenueInfo("NMS"), currency = "USD", marketTime = app.clock.instant().epochSecond),
            "VOO" to Quote(669.37, 679.49, listOf(679.49, 669.37), app.clock.millis(), venue = VenueInfo("NMS"), currency = "USD", marketTime = app.clock.instant().epochSecond),
            "AMD" to Quote(143.10, 140.00, listOf(140.00, 143.10), app.clock.millis(), venue = VenueInfo("NMS"), currency = "USD", marketTime = app.clock.instant().epochSecond),
        )
        val yearEnds = mapOf("NVDA" to 137.50, "VOO" to 612.80)
        app.testSource = object : MarketData {
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) =
                if (liveOnly) emptyMap() else quotes.filterKeys { key -> tickers.any { it.symbol == key } }
            override suspend fun quote(ticker: Ticker): Quote? = null
            override suspend fun history(symbol: String, range: ChartRange) = app.replay
            override suspend fun search(query: String): List<Ticker> = when {
                query.equals("NV", ignoreCase = true) -> listOf(
                    Ticker("NVDA", "NVIDIA Corporation", "NASDAQ · EQUITY"),
                    Ticker("NVDL", "GraniteShares 2x Long NVDA Daily ETF", "NASDAQ · ETF"),
                )
                query.equals("AMD", ignoreCase = true) -> listOf(
                    Ticker("AMD", "Advanced Micro Devices, Inc.", "NASDAQ · EQUITY"),
                )
                else -> tickers.filter { it.symbol.contains(query, ignoreCase = true) }
            }
            override suspend fun news() = emptyList<Article>()
            override suspend fun yearEnd(symbol: String, date: LocalDate, zone: ZoneId) =
                yearEnds[symbol]?.let { YearEndClose(2025, "2025-12-31", it, date.toString()) }
        }
        runBlocking {
            app.store.editList { tickers }
            resetLots(fixtureLots())
            app.store.saveSnapshot { Snapshot(quotes = quotes, attempted = app.clock.millis()) }
            app.store.updatePnlTable { PnlTablePrefs() }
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
            val allSyms = (symbols + saved.lots.map(Lot::symbol) + app.store.state.first().lots.map(Lot::symbol)).distinct()
            allSyms.forEach { k -> app.store.position(k) { null } }
            saved.lots.forEach { app.store.addLot(it) }
            app.store.editList { saved.tickers }
            app.store.saveSnapshot { saved.snapshot }
            app.store.changeSettings { saved.settings }
            app.store.updatePnlTable { saved.pnlTable }
            saved.lastOpenedSymbol?.let { app.store.select(it) }
        }
    }

    private fun openEdit(width: Int, zh: Boolean, height: Int = 840, block: (ActivityScenario<MainActivity>) -> Unit) {
        device.executeShellCommand("wm size ${(width * density).roundToInt()}x${(height * density).roundToInt()}")
        SystemClock.sleep(350)
        runBlocking {
            app.store.changeSettings { it.copy(theme = Theme.Dark, interval = Interval.Manual,
                language = if (zh) Language.Chinese else Language.English) }
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ui.onNodeWithContentDescription(if (zh) "更多" else "More").performClick()
            ui.onNodeWithText(if (zh) "编辑持仓" else "Edit Positions").performClick()
            node("lotHeader_symbol").assertIsDisplayed()
            block(scenario)
        }
    }

    private fun openPnl(width: Int, zh: Boolean, block: (ActivityScenario<MainActivity>) -> Unit) {
        device.executeShellCommand("wm size ${(width * density).roundToInt()}x${(840 * density).roundToInt()}")
        SystemClock.sleep(350)
        runBlocking {
            app.store.changeSettings { it.copy(theme = Theme.Dark, interval = Interval.Manual,
                language = if (zh) Language.Chinese else Language.English) }
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ui.onNodeWithContentDescription(if (zh) "更多" else "More").performClick()
            ui.onNodeWithText(if (zh) "盈亏" else "P&L").performClick()
            node("pnlEditColumns").assertIsDisplayed()
            block(scenario)
        }
    }

    @Test fun editTableRendersFourColumnsAndEmptyEntryRow() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) openEdit(width, zh) {
            val lang = if (zh) "zh" else "en"
            val vp = if (width == 345) "cover" else "inner"
            assertTrue(bounds("lotHeader_symbol").right <= bounds("lotHeader_cost").left + 1f)
            assertTrue(bounds("lotHeader_cost").right <= bounds("lotHeader_shares").left + 1f)
            assertTrue(bounds("lotHeader_shares").right <= bounds("lotHeader_date").left + 1f)
            for (lot in fixtureLots()) {
                node("lotRow_${lot.id}").assertIsDisplayed()
                node("lotHandle_${lot.id}").assertIsDisplayed()
                node("lotDelete_${lot.id}").assertIsDisplayed()
                assertTrue(bounds("lotHandle_${lot.id}").right <= bounds("lotDelete_${lot.id}").left + 1f)
                val expectedW = (if (width < 480) 40f else 48f) * density
                assertEquals(expectedW, bounds("lotHandle_${lot.id}").width, 1.5f)
                assertEquals(expectedW, bounds("lotDelete_${lot.id}").width, 1.5f)
            }
            node("lotEntryRow").assertIsDisplayed()
            node("lotEntrySearch").assertIsDisplayed()
            assertTrue(bounds("lotEntryRow").top >= bounds("lotRow_voo-1").bottom - 2f)
            ui.onAllNodes(hasAnyAncestor(hasTestTag("lotEntryRow")) and SemanticsMatcher("no handle/delete") {
                val tag = it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }
                tag?.startsWith("lotHandle_") == true || tag?.startsWith("lotDelete_") == true
            }, useUnmergedTree = true).assertCountEquals(0)
            shot("edit-table-$vp-$lang")
            shot("row-buttons-$vp-$lang")
        }
    }

    @Test fun magnifierSearchAndEntryConversion() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) {
            resetLots(fixtureLots())
            openEdit(width, zh) {
                val lang = if (zh) "zh" else "en"
                val vp = if (width == 345) "cover" else "inner"
                node("lotEntrySearch").performClick()
                node("lotPickOverlay").assertIsDisplayed()
                val searchDesc = if (zh) "搜索代码以添加持仓" else "Search a symbol to add a lot"
                ui.onNodeWithContentDescription(searchDesc).performTextInput("NV")
                ui.waitUntil(6000) { ui.onAllNodesWithText("NVDL").fetchSemanticsNodes().isNotEmpty() }
                shot("magnifier-search-$vp-$lang")
                ui.onNodeWithContentDescription(if (zh) "清除搜索" else "Clear search").performClick()
                ui.onNodeWithContentDescription(searchDesc).performTextInput("AMD")
                val amdResult = hasAnyAncestor(hasTestTag("lotPickOverlay")) and hasText("AMD") and !hasSetTextAction()
                ui.waitUntil(6000) { ui.onAllNodes(amdResult).fetchSemanticsNodes().isNotEmpty() }
                ui.onAllNodes(amdResult).onFirst().performClick()
                node("lotPickOverlay").assertDoesNotExist()
                // Draft row created with AMD; new empty entry row below it
                val draftMatcher = SemanticsMatcher("draft row") {
                    it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("lotDraft_") == true
                }
                val draftNodes = ui.onAllNodes(draftMatcher, useUnmergedTree = true)
                draftNodes.assertCountEquals(1)
                val draftBounds = draftNodes[0].fetchSemanticsNode().boundsInRoot
                assertTrue(bounds("lotEntryRow").top >= draftBounds.bottom - 2f)
                node("lotEntrySearch").assertIsDisplayed()
                // Focus moved to draft cost field
                val draftCostMatcher = SemanticsMatcher("draft cost") {
                    it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("lotDraftCost_") == true
                }
                ui.onNode(draftCostMatcher, useUnmergedTree = true).assertIsFocused()
                assertTrue("Draft must not be persisted yet", lotsNow().none { it.symbol == "AMD" })
                shot("entry-after-pick-$vp-$lang")
            }
        }
    }

    @Test fun typingCostAndSharesCommitsLotAndValidates() = openEdit(345, false) {
        node("lotEntrySearch").performClick()
        ui.onNodeWithContentDescription("Search a symbol to add a lot").performTextInput("AMD")
        val amdResult = hasText("AMD") and !hasSetTextAction()
        ui.waitUntil(6000) { ui.onAllNodes(amdResult).fetchSemanticsNodes().isNotEmpty() }
        ui.onAllNodes(amdResult).onFirst().performClick()
        val draftCost = ui.onNode(SemanticsMatcher("draft cost") {
            it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("lotDraftCost_") == true
        }, useUnmergedTree = true)
        val draftShares = ui.onNode(SemanticsMatcher("draft shares") {
            it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("lotDraftShares_") == true
        }, useUnmergedTree = true)
        draftCost.performTextInput("142.5")
        assertTrue(lotsNow().none { it.symbol == "AMD" })
        draftShares.performClick()
        draftShares.performTextInput("10")
        draftShares.performImeAction()
        untilLots { list -> list.any { it.symbol == "AMD" && it.unitCost == 142.5 && it.shares == 10.0 && it.date == "2026-12-09" } }
        val amdId = lotsNow().single { it.symbol == "AMD" }.id
        node("lotShares_$amdId").performTextReplacement("12,5")
        node("lotShares_$amdId").performImeAction()
        untilLots { list -> list.any { it.id == amdId && it.shares == 12.5 } }
        node("lotShares_$amdId").performTextReplacement("0")
        ui.onNodeWithText("Enter a quantity greater than 0").assertIsDisplayed()
        assertEquals(12.5, lotsNow().single { it.id == amdId }.shares, 0.0)
    }

    @Test fun datePickerOpensAndSetsDate() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) {
            resetLots(fixtureLots())
            openEdit(width, zh) {
                val lang = if (zh) "zh" else "en"
                val vp = if (width == 345) "cover" else "inner"
                node("lotDate_nvda-3").performClick()
                node("lotDateConfirm").assertIsDisplayed()
                shot("date-picker-$vp-$lang")
                node("lotDateConfirm").performClick()
                node("lotDateConfirm").assertDoesNotExist()
            }
        }
    }

    @Test fun multiLotTickerShowsNRowsInEditAndOneMergedRowOnPnl() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) {
            val lang = if (zh) "zh" else "en"
            val vp = if (width == 345) "cover" else "inner"
            openEdit(width, zh) {
                node("lotRow_nvda-1").assertIsDisplayed()
                node("lotRow_nvda-2").assertIsDisplayed()
                node("lotRow_nvda-3").assertIsDisplayed()
                shot("edit-multilot-$vp-$lang")
            }
            openPnl(width, zh) {
                ui.onAllNodesWithTag("pnlScrollRow_NVDA", useUnmergedTree = true).assertCountEquals(1)
                fun cellText(col: String): String {
                    val m = hasAnyAncestor(hasTestTag("pnlCell_NVDA_$col")) and
                        SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
                    val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                    ui.onNode(m, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    return layouts.single().layoutInput.text.text
                }
                assertEquals("160", cellText("shares"))
                assertEquals("$123.88", cellText("avg_cost"))
                assertEquals(if (zh) "2024/06/03" else "Jun 3, 2024", cellText("open_date"))
                shot("pnl-merged-$vp-$lang")
            }
        }
    }

    @Test fun dragHandleReordersAndPersists() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) {
            resetLots(fixtureLots())
            openEdit(width, zh) { scenario ->
                val lang = if (zh) "zh" else "en"
                val vp = if (width == 345) "cover" else "inner"
                val rowH = bounds("lotRow_nvda-2").top - bounds("lotRow_nvda-1").top
                val handle = bounds("lotHandle_voo-1")
                if (width == 345 && zh && InstrumentationRegistry.getArguments().getString("releaseShots") == "yes") {
                    ui.mainClock.autoAdvance = false
                    try {
                        ui.onRoot().performTouchInput {
                            down(handle.center)
                            repeat(10) { moveBy(Offset(0f, -2.5f * rowH / 10f), 16) }
                        }
                        repeat(3) { ui.mainClock.advanceTimeByFrame() }
                        captureReleaseFrame(inst, out.apply { mkdirs() }, "lots-r8g-reorder-lifted-cover-zh", maxWidth = 720)
                        ui.onRoot().performTouchInput { cancel() }
                    } finally {
                        ui.mainClock.autoAdvance = true
                    }
                    ui.waitForIdle()
                }
                ui.onRoot().performTouchInput {
                    down(handle.center)
                    repeat(10) { moveBy(Offset(0f, -2.5f * rowH / 10f), 20) }
                    up()
                }
                untilLots { list -> list.indexOfFirst { it.id == "voo-1" } < 4 }
                val reorderedIds = lotsNow().map(Lot::id)
                scenario.recreate()
                assertEquals(reorderedIds, lotsNow().map(Lot::id))
                shot("reordered-$vp-$lang")
            }
        }
    }

    @Test fun longPressOnCellDoesNotDrag() = openEdit(345, false) {
        val before = lotsNow().map(Lot::id)
        node("lotCost_voo-1").performTouchInput {
            down(center)
            advanceEventTime(800)
            moveBy(Offset(0f, -100f * density))
            up()
        }
        assertEquals(before, lotsNow().map(Lot::id))
    }

    @Test fun deleteWithUndoMatrix() {
        for (zh in listOf(true, false)) {
            resetLots(fixtureLots())
            openEdit(345, zh) {
                val lang = if (zh) "zh" else "en"
                // (a) Delete NVDA L2
                node("lotDelete_nvda-2").performClick()
                untilLots { list -> list.none { it.id == "nvda-2" } }
                val snackText = if (zh) "已删除 NVDA 的一笔持仓" else "Deleted a NVDA lot"
                ui.onNodeWithText(snackText).assertIsDisplayed()
                shot("delete-undo-cover-$lang")
                // (b) Undo
                ui.onNodeWithText(if (zh) "撤销" else "Undo").performClick()
                untilLots { list -> list.size == 5 && list[1].id == "nvda-2" }
                // (c) Delete AAPL (last lot)
                node("lotDelete_aapl-1").performClick()
                untilLots { list -> list.none { it.symbol == "AAPL" } }
                ui.onNodeWithText(if (zh) "撤销" else "Undo").performClick()
                untilLots { list -> list.any { it.id == "aapl-1" } }
            }
        }
    }

    @Test fun invalidTextIsNeverPersistedAndRevertsOnExit() = openEdit(345, false) {
        node("lotCost_aapl-1").performTextReplacement("abc")
        ui.onNodeWithText("Enter a valid cost of 0 or more").assertIsDisplayed()
        assertEquals(210.40, lotsNow().single { it.id == "aapl-1" }.unitCost, 0.0)
        ui.onNodeWithText("‹ Stocks").performClick()
        ui.onNodeWithContentDescription("More").performClick()
        ui.onNodeWithText("Edit Positions").performClick()
        node("lotCost_aapl-1").assertTextContains("210.40")
    }

    @Test fun leavingWithDraftAsksToDiscard() = openEdit(345, false) {
        node("lotEntrySearch").performClick()
        ui.onNodeWithContentDescription("Search a symbol to add a lot").performTextInput("AMD")
        val amdResult = hasAnyAncestor(hasTestTag("lotPickOverlay")) and hasText("AMD") and !hasSetTextAction()
        ui.waitUntil(6000) { ui.onAllNodes(amdResult).fetchSemanticsNodes().isNotEmpty() }
        ui.onAllNodes(amdResult).onFirst().performClick()
        ui.onNodeWithText("‹ Stocks").performClick()
        ui.onNodeWithText("Discard incomplete lot?").assertIsDisplayed()
        ui.onNodeWithText("Keep editing").performClick()
        node("lotHeader_symbol").assertIsDisplayed()
        device.pressBack()
        ui.waitForIdle()
        if (ui.onAllNodesWithText("Discard incomplete lot?").fetchSemanticsNodes().isEmpty()) {
            device.pressBack()
        }
        ui.onNodeWithText("Discard incomplete lot?").assertIsDisplayed()
        ui.onNodeWithText("Discard").performClick()
        node("lotHeader_symbol").assertDoesNotExist()
        assertTrue(lotsNow().none { it.symbol == "AMD" })
    }

    @Test fun positionCardEditOpensFilteredTable() {
        device.executeShellCommand("wm size ${(345 * density).roundToInt()}x${(840 * density).roundToInt()}")
        SystemClock.sleep(350)
        runBlocking { app.store.changeSettings { it.copy(theme = Theme.Dark, interval = Interval.Manual, language = Language.Chinese) } }
        ActivityScenario.launch(MainActivity::class.java).use {
            ui.onNodeWithContentDescription("NVDA,", substring = true).performClick()
            ui.onNodeWithText("编辑").performScrollTo().performClick()
            node("lotRow_nvda-1").assertIsDisplayed()
            node("lotRow_nvda-2").assertIsDisplayed()
            node("lotRow_nvda-3").assertIsDisplayed()
            node("lotHandle_nvda-1").assertDoesNotExist()
            node("lotEntrySearch").assertDoesNotExist()
            node("lotEntryRow").assertIsDisplayed()
        }
    }
}
