package info.zhuoyin.marketviewer

import android.os.SystemClock
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.File
import java.time.*
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class PnlResortDeviceTest {
    private class TickingClock(
        private val baseInstant: Instant,
        private val zone: ZoneId,
        private val startElapsedMs: Long = SystemClock.elapsedRealtime(),
    ) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = TickingClock(baseInstant, zone, startElapsedMs)
        override fun instant(): Instant =
            baseInstant.plusMillis((SystemClock.elapsedRealtime() - startElapsedMs).coerceAtLeast(0L))
    }

    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val device = UiDevice.getInstance(inst)
    private val originalClock = app.clock
    private val originalLaunchRefresh = app.lastLaunchRefresh
    private val saved = runBlocking { app.store.state.first() }
    private val density get() = app.resources.displayMetrics.density
    private val out = File(app.filesDir, "round8j-resort")

    private val symbols = listOf("NVDA", "VOO", "QQQ", "AAPL")
    private val tickers = symbols.zip(
        listOf("NVIDIA", "Vanguard S&P 500 ETF", "Invesco QQQ Trust", "Apple"),
        ::Ticker,
    )
    private val prior = mapOf("NVDA" to 134.97, "VOO" to 679.49, "QQQ" to 588.10, "AAPL" to 243.70)
    private val yearEnds = mapOf("NVDA" to 134.25, "VOO" to 612.80, "QQQ" to 520.40, "AAPL" to 220.0)
    private val phasePrices = mapOf(
        "A" to mapOf("NVDA" to 138.81, "VOO" to 669.37, "QQQ" to 590.20, "AAPL" to 245.10),
        "B" to mapOf("NVDA" to 700.0, "VOO" to 100.0, "QQQ" to 300.0, "AAPL" to 50.0),
        "C" to mapOf("NVDA" to 60.0, "VOO" to 500.0, "QQQ" to 900.0, "AAPL" to 200.0),
        "D" to mapOf("NVDA" to 20.0, "VOO" to 300.0, "QQQ" to 100.0, "AAPL" to 400.0),
        "E" to mapOf("NVDA" to 200.0, "VOO" to 40.0, "QQQ" to 1500.0, "AAPL" to 80.0),
        "F" to mapOf("NVDA" to 50.0, "VOO" to 800.0, "QQQ" to 100.0, "AAPL" to 300.0),
    )
    private val phase = AtomicReference("A")

    private fun fixtureLots(): List<Lot> = listOf(
        Lot("nvda-1", "NVDA", 100.0, 118.40, "2024-06-03", basisDate = "2026-12-09"),
        Lot("voo-1", "VOO", 25.0, 512.30, "2025-03-14", basisDate = "2026-12-09"),
        Lot("qqq-1", "QQQ", 12.0, 455.00, "2024-11-20", basisDate = "2026-12-09"),
        Lot("aapl-1", "AAPL", 40.0, 228.50, "2026-02-10", basisDate = "2026-12-09"),
    )

    private fun quotesFor(phaseKey: String, clock: Clock): Map<String, Quote> {
        val nowMs = clock.millis()
        val nowSec = clock.instant().epochSecond
        val prices = phasePrices.getValue(phaseKey)
        return symbols.associateWith { sym ->
            val price = prices.getValue(sym)
            val prev = prior.getValue(sym)
            Quote(
                price = price,
                previous = prev,
                closes = listOf(prev, price),
                fetched = nowMs,
                venue = VenueInfo("NMS"),
                currency = "USD",
                marketTime = nowSec,
            )
        }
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
    private fun prefs() = runBlocking { app.store.state.first().pnlTable }
    private fun until(test: (PnlTablePrefs) -> Boolean) = ui.waitUntil(6_000) { test(prefs()) }

    private fun cellText(sym: String, col: String): String {
        val matcher = hasAnyAncestor(hasTestTag("pnlCell_${sym}_$col")) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        ui.onNode(matcher, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.text.text
    }

    private fun visibleOrder(): List<String> {
        val pnlList = ui.onNode(hasScrollAction() and hasAnyDescendant(hasTestTag("holdingsHeader")))
        for (sym in symbols) {
            if (ui.onAllNodesWithTag("pnlScrollRow_$sym", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) {
                pnlList.performScrollToNode(hasTestTag("pnlScrollRow_$sym"))
                ui.waitForIdle()
            }
        }
        return symbols.sortedBy { bounds("pnlScrollRow_$it").top }
    }

    private fun assertVisibleOrder(step: String, expected: List<String>, staleNote: String) {
        try {
            ui.waitUntil(6_000) { visibleOrder() == expected }
        } catch (e: Throwable) {
            throw AssertionError(
                "$step: expected visible order $expected, got ${visibleOrder()} (stale candidates: $staleNote)",
                e,
            )
        }
    }

    private fun shot(name: String, zh: Boolean) {
        if (zh && InstrumentationRegistry.getArguments().getString("releaseShots") == "yes") {
            ui.waitForIdle()
            captureReleaseFrame(
                inst,
                out.apply { mkdirs() },
                "pnl-resort-r8j-$name",
                maxWidth = if (device.displayWidth / density > 1000) 1280 else 720,
            )
        }
    }

    private fun prepareViewport(width: Int, zh: Boolean) {
        device.executeShellCommand("wm size ${(width * density).roundToInt()}x${(840 * density).roundToInt()}")
        SystemClock.sleep(350)
        phase.set("A")
        clearAppLive()
        val baseInstant = LocalDateTime.parse("2026-12-09T12:00").atZone(eastern).toInstant()
        app.clock = TickingClock(baseInstant, eastern)
        app.lastLaunchRefresh = app.clock.millis()
        val initial = quotesFor("A", app.clock)
        runBlocking {
            app.store.editList { tickers }
            resetLots()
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

    private fun ensureColumnsVisible(width: Int) {
        if (width != 345) return
        val screenRight = device.displayWidth.toFloat()
        val minPriceW = (PnlColumn.PRICE.defaultWidth - 2) * density
        val minMvW = (PnlColumn.MARKET_VALUE.defaultWidth - 2) * density
        var attempts = 0
        while (attempts < 10) {
            val symbolRight = bounds("pnlHeader_symbol").right
            val priceBounds = bounds("pnlHeader_price")
            val mvBounds = bounds("pnlHeader_market_value")
            val priceFull = priceBounds.width >= minPriceW && priceBounds.left >= symbolRight - 1f
            val mvFull = mvBounds.width >= minMvW && mvBounds.right <= screenRight + 1f
            if (priceFull && mvFull) {
                return
            }
            if (!priceFull && mvFull) {
                node("pnlScrollRow_VOO").performTouchInput {
                    swipe(percentOffset(0.55f, 0.5f), percentOffset(0.75f, 0.5f))
                }
            } else {
                node("pnlScrollRow_VOO").performTouchInput {
                    swipe(percentOffset(0.75f, 0.5f), percentOffset(0.55f, 0.5f))
                }
            }
            ui.waitForIdle()
            attempts++
        }
        val symbolRight = bounds("pnlHeader_symbol").right
        val priceBounds = bounds("pnlHeader_price")
        val mvBounds = bounds("pnlHeader_market_value")
        assertTrue(
            "Expected price & market_value fully visible on cover (symbolRight=$symbolRight, price=$priceBounds, mv=$mvBounds, screenRight=$screenRight)",
            priceBounds.width >= minPriceW && priceBounds.left >= symbolRight - 1f &&
                mvBounds.width >= minMvW && mvBounds.right <= screenRight + 1f,
        )
    }

    private fun advance(to: String, label: String) {
        phase.set(to)
        SystemClock.sleep(10)
        runBlocking { app.refresh() }
        val expectedPrice = money(phasePrices.getValue(to).getValue("NVDA"), "USD")
        try {
            ui.waitUntil(6_000) { cellText("NVDA", "price") == expectedPrice }
        } catch (e: Throwable) {
            throw AssertionError(
                "$label: expected NVDA price $expectedPrice after phase $to refresh, got '${cellText("NVDA", "price")}'",
                e,
            )
        }
        val pollBefore = app.pollStatus.value.success
        ui.waitUntil(25_000) { app.pollStatus.value.success > pollBefore }
        ui.waitForIdle()
        assertEquals(
            "$label: expected NVDA price to remain $expectedPrice after poll in phase $to",
            expectedPrice,
            cellText("NVDA", "price"),
        )
    }

    private fun tapHeaderAndAssert(
        ctx: android.content.Context,
        tapColumn: PnlColumn,
        expectedSortColumn: PnlColumn,
        expectedAscending: Boolean,
        expectedOrder: List<String>,
        stepLabel: String,
        staleNote: String,
    ) {
        val headerTag = "pnlHeader_${tapColumn.id}"
        node(headerTag).assertIsDisplayed()
        node(headerTag).performTouchInput { click() }
        until { it.sortColumn == expectedSortColumn.id && it.sortAscending == expectedAscending }
        assertVisibleOrder(stepLabel, expectedOrder, staleNote)
        val expectedDesc = ctx.getString(
            if (expectedAscending) R.string.pnl_a11y_sorted_asc else R.string.pnl_a11y_sorted_desc,
            ctx.getString(expectedSortColumn.label),
        )
        node("pnlHeader_${expectedSortColumn.id}").assertContentDescriptionContains(expectedDesc, substring = true)
        ui.waitForIdle()
    }

    @Before fun fixture() {
        app.useReplay("2026-12-09T12:00")
        val baseInstant = LocalDateTime.parse("2026-12-09T12:00").atZone(eastern).toInstant()
        app.clock = TickingClock(baseInstant, eastern)
        app.lastLaunchRefresh = app.clock.millis()
        phase.set("A")
        clearAppLive()
        // Keep MarketData.splits default (emptyList) so checkSplits never mutates lots.
        app.testSource = object : MarketData {
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean): Map<String, Quote> =
                quotesFor(phase.get(), clock).filterKeys { k -> tickers.any { it.symbol == k } }
            override suspend fun quote(ticker: Ticker): Quote? = null
            override suspend fun history(symbol: String, range: ChartRange) = app.replay
            override suspend fun search(query: String) = emptyList<Ticker>()
            override suspend fun news() = emptyList<Article>()
            override suspend fun yearEnd(symbol: String, date: LocalDate, zone: ZoneId) =
                YearEndClose(2025, "2025-12-31", yearEnds[symbol] ?: 100.0, date.toString())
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

    private fun runResortScript(zh: Boolean) {
        val lang = if (zh) "zh" else "en"
        if (zh && InstrumentationRegistry.getArguments().getString("releaseShots") == "yes") {
            out.listFiles()?.forEach(File::delete)
        }
        for (width in listOf(345, 1100)) {
            prepareViewport(width, zh)
            val viewport = if (width == 345) "cover" else "inner"
            val prefix = "$viewport/$lang"
            val ctx = app.localized(if (zh) Language.Chinese else Language.English)

            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNodeWithContentDescription(ctx.getString(R.string.action_more)).performClick()
                ui.onNodeWithText(ctx.getString(R.string.portfolio)).performClick()
                node("holdingsHeader").assertIsDisplayed()
                ui.waitForIdle()

                ensureColumnsVisible(width)

                // Step 0: Open P&L (phase A, default MV desc)
                val openOrder = listOf("VOO", "NVDA", "AAPL", "QQQ")
                assertVisibleOrder("$prefix step 0 open", openOrder, "baseline")
                node("pnlHeader_market_value").assertContentDescriptionContains(
                    ctx.getString(R.string.pnl_a11y_sorted_desc, ctx.getString(PnlColumn.MARKET_VALUE.label)),
                    substring = true,
                )
                shot("01-open-$viewport-$lang", zh)

                // Step 1: advance("B") -> frozen order holds across refresh + poll
                advance("B", "$prefix step 1")
                assertVisibleOrder(
                    "$prefix step 1 frozen B",
                    openOrder,
                    "live MV desc would be [NVDA, QQQ, VOO, AAPL]",
                )
                shot("02-refreshed-frozen-$viewport-$lang", zh)

                // Step 2: Tap Price (1st, asc) -> sorted by B prices
                val step2Order = listOf("AAPL", "VOO", "QQQ", "NVDA")
                tapHeaderAndAssert(
                    ctx = ctx,
                    tapColumn = PnlColumn.PRICE,
                    expectedSortColumn = PnlColumn.PRICE,
                    expectedAscending = true,
                    expectedOrder = step2Order,
                    stepLabel = "$prefix step 2 price asc (B)",
                    staleNote = "phase A price asc=[NVDA, AAPL, QQQ, VOO], frozen=$openOrder",
                )
                shot("03-price-asc-$viewport-$lang", zh)

                // Step 3: advance("C") -> frozen order holds
                advance("C", "$prefix step 3")
                assertVisibleOrder(
                    "$prefix step 3 frozen C",
                    step2Order,
                    "live price asc C would be [NVDA, AAPL, VOO, QQQ]",
                )
                shot("04-refreshed-frozen-asc-$viewport-$lang", zh)

                // Step 4: Tap Price (2nd, desc) -> sorted by C prices
                val step4Order = listOf("QQQ", "VOO", "AAPL", "NVDA")
                tapHeaderAndAssert(
                    ctx = ctx,
                    tapColumn = PnlColumn.PRICE,
                    expectedSortColumn = PnlColumn.PRICE,
                    expectedAscending = false,
                    expectedOrder = step4Order,
                    stepLabel = "$prefix step 4 price desc (C)",
                    staleNote = "phase A desc=[VOO, QQQ, AAPL, NVDA], phase B desc=[NVDA, QQQ, VOO, AAPL], frozen=$step2Order",
                )
                shot("05-price-desc-$viewport-$lang", zh)

                // Step 5: advance("D") -> frozen order holds
                advance("D", "$prefix step 5")
                assertVisibleOrder(
                    "$prefix step 5 frozen D",
                    step4Order,
                    "live price desc D would be [AAPL, VOO, QQQ, NVDA]",
                )
                shot("06-refreshed-frozen-desc-$viewport-$lang", zh)

                // Step 6: Tap Price (3rd, restore default MV desc) -> sorted by D market values
                val step6Order = listOf("AAPL", "VOO", "NVDA", "QQQ")
                tapHeaderAndAssert(
                    ctx = ctx,
                    tapColumn = PnlColumn.PRICE,
                    expectedSortColumn = PnlColumn.MARKET_VALUE,
                    expectedAscending = false,
                    expectedOrder = step6Order,
                    stepLabel = "$prefix step 6 default MV desc (D)",
                    staleNote = "phase A MV desc=$openOrder, phase C MV desc=[VOO, QQQ, AAPL, NVDA], frozen=$step4Order",
                )
                shot("07-default-mv-desc-$viewport-$lang", zh)

                // Step 7: advance("E") -> frozen order holds
                advance("E", "$prefix step 7")
                assertVisibleOrder(
                    "$prefix step 7 frozen E",
                    step6Order,
                    "live MV desc E would be [NVDA, QQQ, AAPL, VOO]",
                )

                // Step 8: Tap Market Value (asc) -> sorted by E market values
                val step8Order = listOf("VOO", "AAPL", "QQQ", "NVDA")
                tapHeaderAndAssert(
                    ctx = ctx,
                    tapColumn = PnlColumn.MARKET_VALUE,
                    expectedSortColumn = PnlColumn.MARKET_VALUE,
                    expectedAscending = true,
                    expectedOrder = step8Order,
                    stepLabel = "$prefix step 8 MV asc (E)",
                    staleNote = "phase A MV asc=[QQQ, AAPL, NVDA, VOO], phase D MV asc=[QQQ, NVDA, VOO, AAPL], frozen=$step6Order",
                )
                shot("08-mv-asc-$viewport-$lang", zh)

                // Step 9: advance("F") -> frozen order holds
                advance("F", "$prefix step 9")
                assertVisibleOrder(
                    "$prefix step 9 frozen F",
                    step8Order,
                    "live MV asc F would be [QQQ, NVDA, AAPL, VOO]",
                )

                // Step 10: Tap Market Value (desc) -> sorted by F market values
                val step10Order = listOf("VOO", "AAPL", "NVDA", "QQQ")
                tapHeaderAndAssert(
                    ctx = ctx,
                    tapColumn = PnlColumn.MARKET_VALUE,
                    expectedSortColumn = PnlColumn.MARKET_VALUE,
                    expectedAscending = false,
                    expectedOrder = step10Order,
                    stepLabel = "$prefix step 10 MV desc (F)",
                    staleNote = "phase A MV desc=$openOrder, phase E MV desc=[NVDA, QQQ, AAPL, VOO], frozen=$step8Order",
                )
                shot("09-mv-desc-$viewport-$lang", zh)
            }
        }
    }

    @Test fun headerSortCycleUsesLatestAfterRefreshZh() = runResortScript(zh = true)

    @Test fun headerSortCycleUsesLatestAfterRefreshEn() = runResortScript(zh = false)
}
