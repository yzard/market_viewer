package info.zhuoyin.marketviewer

import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.File
import java.time.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

private class TickingClock(
    private val baseInstant: Instant,
    private val zone: ZoneId,
    private val startElapsedMs: Long = SystemClock.elapsedRealtime(),
) : Clock() {
    override fun getZone(): ZoneId = zone
    override fun withZone(zone: ZoneId): Clock = TickingClock(baseInstant, zone, startElapsedMs)
    override fun instant(): Instant = baseInstant.plusMillis((SystemClock.elapsedRealtime() - startElapsedMs).coerceAtLeast(0L))
}

class RefreshNavigationDeviceTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val device = UiDevice.getInstance(inst)
    private val originalClock = app.clock
    private val originalLaunchRefresh = app.lastLaunchRefresh
    private val saved = runBlocking { app.store.state.first() }
    private val density get() = app.resources.displayMetrics.density
    private val out = File(app.filesDir, "round8i-nav")

    private val symbols = listOf("NVDA", "VOO", "QQQ", "AAPL", "TSLA", "AMD")
    private val tickers = symbols.zip(
        listOf("NVIDIA", "Vanguard S&P 500 ETF", "Invesco QQQ Trust", "Apple", "Tesla", "Advanced Micro Devices"),
        ::Ticker,
    )
    private val basePrices = listOf(138.81, 669.37, 590.20, 245.10, 352.40, 143.10)
    private val prior = listOf(134.97, 679.49, 588.10, 243.70, 360.0, 140.0)
    private val year = listOf(134.25, 612.80, 520.40, 0.0, 445.0, 0.0)
    private val tick = AtomicInteger(0)
    private val allowSwap = AtomicBoolean(false)

    private fun fixtureLots(): List<Lot> = listOf(
        Lot("nvda-1", "NVDA", 100.0, 118.40, "2024-06-03", basisDate = "2026-12-09"),
        Lot("voo-1", "VOO", 25.0, 512.30, "2025-03-14", basisDate = "2026-12-09"),
        Lot("qqq-1", "QQQ", 12.0, 455.00, "2024-11-20", basisDate = "2026-12-09"),
        Lot("aapl-1", "AAPL", 40.0, 228.50, "2026-02-10", basisDate = "2026-12-09"),
        Lot("tsla-1", "TSLA", 15.0, 410.00, "2025-12-01", basisDate = "2026-12-09"),
        Lot("amd-1", "AMD", 30.0, 142.00, "2026-12-09", basisDate = "2026-12-09"),
    )

    private fun quotesFor(step: Int, clock: Clock, swappedAllowed: Boolean): Map<String, Quote> {
        val nowMs = clock.millis()
        val nowSec = clock.instant().epochSecond
        val odd = swappedAllowed && step % 2 == 1
        val drift = if (swappedAllowed) (step % 7) * 0.23 else 0.0
        return symbols.mapIndexed { i, sym ->
            val price = when {
                sym == "NVDA" && odd -> 195.00 + drift // 100 * ~195 = ~19,500 > VOO
                sym == "NVDA" -> 138.81 + drift        // 100 * 138.81 = 13,881 < VOO
                sym == "VOO" && odd -> 610.00 + drift  // 25 * ~610 = ~15,250 < NVDA
                sym == "VOO" -> 669.37 + drift         // 25 * 669.37 = 16,734 > NVDA
                else -> basePrices[i] + drift
            }
            sym to Quote(
                price = price,
                previous = prior[i],
                closes = listOf(prior[i], price),
                fetched = nowMs,
                venue = VenueInfo("NMS"),
                currency = "USD",
                marketTime = nowSec,
            )
        }.toMap()
    }

    private fun clearAppLive() {
        val field = MarketApplication::class.java.getDeclaredField("live")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        (field.get(app) as MutableStateFlow<Map<String, Quote>>).value = emptyMap()
        app.pollStatus.value = PollStatus()
    }

    private fun resetLots() = runBlocking {
        val existing = (symbols + saved.lots.map(Lot::symbol) + app.store.state.first().lots.map(Lot::symbol)).distinct()
        existing.forEach { k -> app.store.position(k) { null } }
        fixtureLots().forEach { app.store.addLot(it) }
    }

    private fun node(tag: String) = ui.onNodeWithTag(tag, useUnmergedTree = true)
    private fun bounds(tag: String) = node(tag).fetchSemanticsNode().boundsInRoot
    private fun cellText(sym: String, col: String): String {
        val matcher = hasAnyAncestor(hasTestTag("pnlCell_${sym}_$col")) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        ui.onNode(matcher, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.text.text
    }

    private fun shot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("releaseShots") == "yes") {
            ui.waitForIdle()
            captureReleaseFrame(
                inst,
                out.apply { mkdirs() },
                "nav-r8i-$name",
                maxWidth = if (device.displayWidth / density > 1000) 1280 else 720,
            )
        }
    }

    private fun prepareViewport(width: Int, zh: Boolean) {
        device.executeShellCommand("wm size ${(width * density).roundToInt()}x${(840 * density).roundToInt()}")
        SystemClock.sleep(350)
        allowSwap.set(false)
        tick.set(0)
        clearAppLive()
        val baseInstant = LocalDateTime.parse("2026-12-09T12:00").atZone(eastern).toInstant()
        app.clock = TickingClock(baseInstant, eastern)
        app.lastLaunchRefresh = app.clock.millis()
        val initial = quotesFor(0, app.clock, swappedAllowed = false)
        runBlocking {
            app.store.editList { tickers }
            app.store.saveSnapshot { Snapshot(quotes = initial, attempted = app.clock.millis()) }
            app.store.updateTable(PortfolioTable.RETURNS) { PnlTablePrefs() }
            app.store.select("NVDA")
            app.store.changeSettings {
                it.copy(
                    theme = Theme.Dark,
                    interval = Interval.Manual,
                    language = if (zh) Language.Chinese else Language.English,
                )
            }
        }
    }

    private fun refreshes(count: Int, waitForPolls: Boolean, ensureSwappedEnd: Boolean = false) {
        allowSwap.set(true)
        val s0 = app.pollStatus.value.success
        val publishes = AtomicInteger(0)
        val trackerScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
        var lastSeen = s0
        if (waitForPolls) {
            trackerScope.launch {
                app.pollStatus.collect { status ->
                    if (status.success > lastSeen) {
                        lastSeen = status.success
                        publishes.incrementAndGet()
                    }
                }
            }
        }
        try {
            repeat(count) {
                runBlocking { app.refresh() }
                ui.waitForIdle()
            }
            if (waitForPolls) {
                ui.waitUntil(40_000) {
                    app.pollStatus.value.success > s0 && publishes.get() >= 2
                }
            }
            if (ensureSwappedEnd && tick.get() % 2 == 0) {
                runBlocking { app.refresh() }
            }
            ui.waitForIdle()
        } finally {
            trackerScope.cancel()
        }
    }

    @Before fun fixture() {
        app.useReplay("2026-12-09T12:00")
        val baseInstant = LocalDateTime.parse("2026-12-09T12:00").atZone(eastern).toInstant()
        app.clock = TickingClock(baseInstant, eastern)
        app.lastLaunchRefresh = app.clock.millis()
        allowSwap.set(false)
        tick.set(0)
        clearAppLive()
        // Keep MarketData.splits default (emptyList) so checkSplits never mutates lots.
        app.testSource = object : MarketData {
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean): Map<String, Quote> {
                val allowed = allowSwap.get()
                val step = if (allowed) tick.incrementAndGet() else 0
                return quotesFor(step, clock, swappedAllowed = allowed)
                    .filterKeys { key -> tickers.any { it.symbol == key } }
            }
            override suspend fun quote(ticker: Ticker): Quote? = null
            override suspend fun history(symbol: String, range: ChartRange) = app.replay
            override suspend fun search(query: String) = tickers.filter {
                it.symbol.contains(query, ignoreCase = true) || it.name.contains(query, ignoreCase = true)
            }
            override suspend fun news() = emptyList<Article>()
            override suspend fun yearEnd(symbol: String, date: LocalDate, zone: ZoneId) =
                YearEndClose(2025, "2025-12-31", year[symbols.indexOf(symbol)], date.toString())
        }
        runBlocking {
            app.store.editList { tickers }
            resetLots()
            val initial = quotesFor(0, app.clock, swappedAllowed = false)
            app.store.saveSnapshot { Snapshot(quotes = initial, attempted = app.clock.millis()) }
            app.store.updateTable(PortfolioTable.RETURNS) { PnlTablePrefs() }
            app.store.select("NVDA")
        }
    }

    @After fun restore() {
        device.executeShellCommand("wm size reset")
        SystemClock.sleep(250)
        app.lastLaunchRefresh = originalLaunchRefresh
        app.clock = originalClock
        app.replay = null
        app.testSource = null
        clearAppLive()
        runBlocking {
            val allSyms = (symbols + saved.lots.map(Lot::symbol) + app.store.state.first().lots.map(Lot::symbol)).distinct()
            allSyms.forEach { k -> app.store.position(k) { null } }
            saved.lots.forEach { app.store.addLot(it) }
            app.store.editList { saved.tickers }
            app.store.saveSnapshot { saved.snapshot }
            app.store.changeSettings { saved.settings }
            app.store.updateTable(PortfolioTable.RETURNS) { saved.pnlTable }
            saved.lastOpenedSymbol?.let { app.store.select(it) }
        }
    }

    // N1: P&L stays open, keeps scroll and row order across 3x app.refresh() + >=2 real poll cycles
    @Test fun pnlStaysAndKeepsScrollAcrossRefreshes() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) {
            prepareViewport(width, zh)
            val lang = if (zh) "zh" else "en"
            val viewport = if (width == 345) "cover" else "inner"
            val ctx = app.localized(if (zh) Language.Chinese else Language.English)
            val pnlTitle = ctx.getString(R.string.portfolio)
            val stocksHeader = ctx.getString(R.string.stocks)
            val footnote = ctx.getString(R.string.pnl_footnote)

            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNodeWithContentDescription(ctx.getString(R.string.action_more)).performClick()
                ui.onNodeWithText(ctx.getString(R.string.portfolio)).performClick()
                node("holdingsHeader").assertIsDisplayed()

                val pnlList = ui.onNode(hasScrollAction() and hasAnyDescendant(hasTestTag("holdingsHeader")))
                pnlList.performScrollToNode(hasText(footnote))
                ui.waitForIdle()

                val topsBefore = symbols.associateWith { bounds("pnlScrollRow_$it").top }
                assertTrue("Expected VOO above NVDA initially", topsBefore.getValue("VOO") < topsBefore.getValue("NVDA"))
                val nvdaValueBefore = cellText("NVDA", "market_value")
                shot("pnl-before-refresh-$viewport-$lang")

                refreshes(count = 3, waitForPolls = true, ensureSwappedEnd = true)

                ui.onNodeWithText(pnlTitle).assertIsDisplayed()
                ui.onNodeWithText(footnote).assertIsDisplayed()
                if (width == 345) {
                    ui.onNodeWithText(stocksHeader).assertDoesNotExist()
                }
                for (sym in symbols) {
                    assertEquals(
                        "$viewport/$lang row $sym top moved",
                        topsBefore.getValue(sym),
                        bounds("pnlScrollRow_$sym").top,
                        1f,
                    )
                }
                val nvdaValueAfter = cellText("NVDA", "market_value")
                assertNotEquals("Expected NVDA market value to update in background", nvdaValueBefore, nvdaValueAfter)
                shot("pnl-after-refresh-$viewport-$lang")
            }
        }
    }

    // N2: P&L ignores taps on title, summary eyebrow, and empty space below footnote (cover & inner)
    @Test fun pnlIgnoresTapsOnStaticAreas() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) {
            prepareViewport(width, zh)
            val lang = if (zh) "zh" else "en"
            val viewport = if (width == 345) "cover" else "inner"
            val ctx = app.localized(if (zh) Language.Chinese else Language.English)
            val pnlTitle = ctx.getString(R.string.portfolio)
            val eyebrow = ctx.getString(R.string.pnl_eyebrow, symbols.size)
            val footnote = ctx.getString(R.string.pnl_footnote)
            val posTitle = ctx.getString(R.string.edit_holdings)

            ActivityScenario.launch(MainActivity::class.java).use {
                ui.waitForIdle()
                val tickersBefore = runBlocking { app.store.state.first().tickers }
                var detailEditCenter: Offset? = null
                if (width == 1100) {
                    ui.onNode(hasText(ChartRange.Day.title(ctx)) and isSelected()).assertExists()
                    detailEditCenter = ui.onAllNodesWithTag("positionCard_default")
                        .fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.center
                }

                ui.onNodeWithContentDescription(ctx.getString(R.string.action_more)).performClick()
                ui.onNodeWithText(ctx.getString(R.string.portfolio)).performClick()
                node("holdingsHeader").assertIsDisplayed()

                // 1. Tap title text
                ui.onNodeWithText(pnlTitle).performTouchInput { click() }
                ui.waitForIdle()
                ui.onNodeWithText(pnlTitle).assertIsDisplayed()
                node("holdingsHeader").assertIsDisplayed()

                // 2. Tap summary eyebrow
                ui.onNodeWithText(eyebrow).performTouchInput { click() }
                ui.waitForIdle()
                ui.onNodeWithText(pnlTitle).assertIsDisplayed()

                // 3. Tap empty area at bottom of P&L card (and on inner, over the hidden detail's Edit button)
                val footBounds = ui.onAllNodesWithText(footnote).fetchSemanticsNodes().firstOrNull()?.boundsInRoot
                ui.onRoot().performTouchInput {
                    val x = if (width == 1100 && footBounds != null) footBounds.center.x else centerX
                    click(Offset(x, bottom - 24.dp.toPx()))
                }
                ui.waitForIdle()
                ui.onNodeWithText(pnlTitle).assertIsDisplayed()
                node("holdingsHeader").assertIsDisplayed()

                if (width == 1100 && detailEditCenter != null) {
                    val target = detailEditCenter
                    ui.onRoot().performTouchInput { click(target) }
                    ui.waitForIdle()
                    ui.onNodeWithText(pnlTitle).assertIsDisplayed()
                    node("holdingsHeader").assertIsDisplayed()
                }

                shot("pnl-after-tap-empty-$viewport-$lang")

                if (width == 1100) {
                    assertEquals(tickersBefore, runBlocking { app.store.state.first().tickers })
                    ui.onNodeWithText("$posTitle · ", substring = true).assertDoesNotExist()
                    // Close P&L via explicit close button and confirm detail's 1D range stayed selected
                    ui.onNodeWithContentDescription(ctx.getString(R.string.pnl_close)).performClick()
                    ui.waitForIdle()
                    ui.onNode(hasText(ChartRange.Day.title(ctx)) and isSelected()).assertExists()
                }
            }
        }
    }

    // N3: Edit Positions keeps uncommitted input ("123.4"), focus, draft row, scroll, and draft guard
    @Test fun editPositionsKeepsInputAcrossRefreshesAndTaps() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) {
            resetLots()
            prepareViewport(width, zh)
            val lang = if (zh) "zh" else "en"
            val viewport = if (width == 345) "cover" else "inner"
            val ctx = app.localized(if (zh) Language.Chinese else Language.English)
            val posTitle = ctx.getString(R.string.edit_holdings)
            val stocksHeader = ctx.getString(R.string.stocks)
            val discardTitle = ctx.getString(R.string.lot_discard_title)
            val discardKeep = ctx.getString(R.string.lot_discard_keep)

            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNodeWithContentDescription(ctx.getString(R.string.action_more)).performClick()
                ui.onNodeWithText(ctx.getString(R.string.portfolio)).performClick()
                node("editHoldings").performClick()
                node("lotViewMode").performClick()
                node("lotHeader_symbol").assertIsDisplayed()

                // Add a draft row through lotEntrySearch -> pick AMD
                node("lotEntrySearch").performClick()
                node("lotPickOverlay").assertIsDisplayed()
                val searchDesc = ctx.getString(R.string.lot_search_placeholder)
                ui.onNodeWithContentDescription(searchDesc).performTextInput("AMD")
                val amdResult = hasAnyAncestor(hasTestTag("lotPickOverlay")) and hasText("AMD") and !hasSetTextAction()
                ui.waitUntil(6000) { ui.onAllNodes(amdResult).fetchSemanticsNodes().isNotEmpty() }
                ui.onAllNodes(amdResult).onFirst().performClick()
                node("lotPickOverlay").assertDoesNotExist()

                val draftMatcher = SemanticsMatcher("lotDraft") {
                    it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("lotDraft_") == true
                }
                assertTrue(ui.onAllNodes(draftMatcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())

                // Click lotCost_nvda-1 and replace text with 123.4 without committing
                node("lotCost_nvda-1").performClick()
                node("lotCost_nvda-1").performTextReplacement("123.4")
                ui.waitForIdle()
                node("lotCost_nvda-1").assertIsFocused()

                val firstRowTopBefore = bounds("lotRow_nvda-1").top
                val nvdaPriceBefore = runBlocking { app.store.state.first().snapshot.quotes["NVDA"]?.price }

                // On Positions, foreground polling is intentionally off; app.refresh() exercises store snapshot updates
                refreshes(count = 3, waitForPolls = false, ensureSwappedEnd = true)

                val nvdaPriceAfter = runBlocking { app.store.state.first().snapshot.quotes["NVDA"]?.price }
                assertNotEquals("Expected snapshot quote to update in background", nvdaPriceBefore, nvdaPriceAfter)

                // Tap static title text "持仓" / "Positions"
                ui.onNodeWithText(posTitle).performTouchInput { click() }
                ui.waitForIdle()

                node("lotHeader_symbol").assertIsDisplayed()
                ui.onNodeWithText(posTitle).assertIsDisplayed()
                if (width == 345) {
                    ui.onNodeWithText(stocksHeader).assertDoesNotExist()
                }
                val costText = node("lotCost_nvda-1").fetchSemanticsNode().config
                    .getOrElseNullable(SemanticsProperties.EditableText) { null }?.text
                assertEquals("123.4", costText)
                node("lotCost_nvda-1").assertIsFocused()
                assertTrue(ui.onAllNodes(draftMatcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
                assertEquals(firstRowTopBefore, bounds("lotRow_nvda-1").top, 1f)
                shot("edit-after-refresh-$viewport-$lang")

                // Press back -> discard dialog appears (proves draft guard was not bypassed), choose keep
                device.pressBack()
                ui.waitForIdle()
                if (ui.onAllNodesWithText(discardTitle).fetchSemanticsNodes().isEmpty()) {
                    device.pressBack()
                    ui.waitForIdle()
                }
                ui.onNodeWithText(discardTitle).assertIsDisplayed()
                ui.onNodeWithText(discardKeep).performClick()
                ui.waitForIdle()
                node("lotHeader_symbol").assertIsDisplayed()
            }
        }
    }

    // N4: Detail SymbolLotsSheet survives refreshes + live polls (cover only)
    @Test fun detailLotsSheetSurvivesRefreshes() {
        for (zh in listOf(true, false)) {
            prepareViewport(345, zh)
            val lang = if (zh) "zh" else "en"
            val ctx = app.localized(if (zh) Language.Chinese else Language.English)
            val sheetTitle = "${ctx.getString(R.string.positions_title)} · NVDA"

            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onAllNodesWithText("NVDA").onFirst().performClick()
                ui.waitForIdle()
                ui.onNodeWithTag("positionCard_default").performScrollTo().performClick()
                node("pnlScrollRow_NVDA").performScrollTo().performClick()
                ui.onNodeWithText(ctx.getString(R.string.account_edit_lots)).performClick()
                ui.waitForIdle()
                ui.onNodeWithText(sheetTitle).assertIsDisplayed()

                refreshes(count = 3, waitForPolls = true, ensureSwappedEnd = true)

                ui.onNodeWithText(sheetTitle).assertIsDisplayed()
                shot("detail-sheet-after-refresh-cover-$lang")
            }
        }
    }

    // N5: Inner Settings and Search dialogs still close on outside scrim tap (regression guard for F1)
    @Test fun searchAndSettingsStillCloseOnOutsideTap() {
        for (zh in listOf(true, false)) {
            prepareViewport(1100, zh)
            val ctx = app.localized(if (zh) Language.Chinese else Language.English)

            ActivityScenario.launch(MainActivity::class.java).use {
                // Settings dialog
                ui.onNodeWithContentDescription(ctx.getString(R.string.action_more)).performClick()
                ui.onNodeWithText(ctx.getString(R.string.menu_settings)).performClick()
                val settingsMarker = ctx.getString(R.string.settings_section_widget_refresh)
                ui.onNodeWithText(settingsMarker).assertIsDisplayed()
                ui.onRoot().performTouchInput { click(Offset(12.dp.toPx(), centerY)) }
                ui.waitForIdle()
                ui.onNodeWithText(settingsMarker).assertDoesNotExist()

                // Search dialog
                ui.onNodeWithContentDescription(ctx.getString(R.string.action_search)).performClick()
                ui.onNode(hasSetTextAction()).assertIsDisplayed()
                ui.onRoot().performTouchInput { click(Offset(12.dp.toPx(), centerY)) }
                ui.waitForIdle()
                ui.onNode(hasSetTextAction()).assertDoesNotExist()
            }
        }
    }
}
