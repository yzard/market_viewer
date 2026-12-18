package info.zhuoyin.marketviewer

import android.os.SystemClock
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.File
import java.time.*
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

/**
 * Connected verification + before/after screenshot capture for Round 8k (narrower inner watchlist pane).
 *
 * Intentionally references only APIs present at base commit 1467bcd + plain string test tags, so the
 * exact same test file compiles and runs in a throw-away worktree at 1467bcd with `-e r8kPhase before`.
 */
class PaneWidthDeviceTest {
    private data class Viewport(
        val name: String,
        val width: Int,
        val height: Int,
        val expectedZhDp: Int,
        val expectedEnDp: Int,
        val sparkZh: Int,
        val sparkEn: Int,
    )

    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val device = UiDevice.getInstance(inst)
    private val originalClock = app.clock
    private val originalLaunchRefresh = app.lastLaunchRefresh
    private val saved = runBlocking { app.store.state.first() }
    private val density get() = app.resources.displayMetrics.density
    private val out = File(app.filesDir, "round8k-pane")
    private val args = InstrumentationRegistry.getArguments()
    private val phase = args.getString("r8kPhase") ?: "after"
    private val isBefore = phase == "before"
    private val capturing = args.getString("releaseShots") == "yes"

    private val innerViewports = listOf(
        Viewport("portrait", 840, 1100, 256, 264, 28, 33),
        Viewport("landscape", 1100, 840, 300, 300, 60, 60),
        Viewport("fold-portrait", 704, 932, 256, 264, 28, 33),
        Viewport("fold-landscape", 932, 704, 280, 280, 52, 49),
    )

    private val tickers = listOf(
        Ticker("GOOGL", "Alphabet Inc. Class A Common Stock"),
        Ticker("BKNG", "Booking Holdings Inc."),
        Ticker("NVDA", "NVIDIA Corporation"),
        Ticker("BRK-B", "Berkshire Hathaway Inc. New Class B"),
    )
    private val symbols = tickers.map(Ticker::symbol)

    private fun fixtureLots(): List<Lot> = listOf(
        Lot("r8k-googl", "GOOGL", 18360.0, 245.20, "2024-06-03", basisDate = "2026-12-09"),
        Lot("r8k-nvda", "NVDA", 100.0, 118.40, "2024-06-03", basisDate = "2026-12-09"),
    )

    private val yearEnds = mapOf("GOOGL" to 260.00, "BKNG" to 4950.00, "NVDA" to 134.25, "BRK-B" to 430.00)

    private fun spark(start: Double, end: Double): List<Double> {
        val n = 16
        return List(n) { i ->
            val t = i.toDouble() / (n - 1)
            val wobble = kotlin.math.sin(i * 0.9) * (end - start) * 0.15
            start + (end - start) * t + wobble
        }
    }

    private fun fixtureQuotes(afterHours: Boolean, clock: Clock): Map<String, Quote> {
        val nowMs = clock.millis()
        val nowSec = clock.instant().epochSecond
        val regularSec = LocalDateTime.parse("2026-12-09T12:00").atZone(eastern).toEpochSecond()
        val mktSec = if (afterHours) LocalDateTime.parse("2026-12-09T16:00").atZone(eastern).toEpochSecond() else regularSec
        return mapOf(
            "GOOGL" to Quote(
                price = 312.45, previous = 305.20, closes = spark(305.20, 312.45), fetched = nowMs,
                venue = VenueInfo("NMS"), currency = "USD", marketTime = mktSec,
                regularOpen = 306.80, regularHigh = 314.10, regularLow = 305.50, regularVolume = 24_500_000L,
                yearHigh = 328.90, yearLow = 168.40,
                print = if (afterHours) SessionPrint(Session.AFTER_HOURS, 316.30, nowSec, "Yahoo Finance") else null,
            ),
            "BKNG" to Quote(
                price = 5234.56, previous = 5972.00, closes = spark(5972.00, 5234.56), fetched = nowMs,
                venue = VenueInfo("NMS"), currency = "USD", marketTime = mktSec,
                regularOpen = 5890.00, regularHigh = 5910.00, regularLow = 5201.00, regularVolume = 412_000L,
                yearHigh = 6100.00, yearLow = 3850.00,
                print = null,
            ),
            "NVDA" to Quote(
                price = 138.81, previous = 134.97, closes = spark(134.97, 138.81), fetched = nowMs,
                venue = VenueInfo("NMS"), currency = "USD", marketTime = mktSec,
                regularOpen = 135.40, regularHigh = 139.60, regularLow = 134.80, regularVolume = 48_200_000L,
                yearHigh = 152.89, yearLow = 75.61,
                print = if (afterHours) SessionPrint(Session.AFTER_HOURS, 140.10, nowSec, "Yahoo Finance") else null,
            ),
            "BRK-B" to Quote(
                price = 458.20, previous = 454.10, closes = spark(454.10, 458.20), fetched = nowMs,
                venue = VenueInfo("NYQ"), currency = "USD", marketTime = mktSec,
                regularOpen = 455.00, regularHigh = 459.40, regularLow = 453.80, regularVolume = 3_900_000L,
                yearHigh = 484.82, yearLow = 356.10,
                print = if (afterHours) SessionPrint(Session.AFTER_HOURS, 459.05, nowSec, "Yahoo Finance") else null,
            ),
        )
    }

    private fun clearAppLive() {
        val field = MarketApplication::class.java.getDeclaredField("live")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        (field.get(app) as MutableStateFlow<Map<String, Quote>>).value = emptyMap()
        app.pollStatus.value = PollStatus()
    }

    private fun node(tag: String) = ui.onNodeWithTag(tag, useUnmergedTree = true)
    private fun bounds(tag: String) = node(tag).fetchSemanticsNode().boundsInRoot
    private fun exists(tag: String) = ui.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun textLayout(tag: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        node(tag).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals("Expected single text layout for $tag", 1, layouts.size)
        return layouts.single()
    }

    private fun assertFullText(context: String, tag: String, expected: String) {
        node(tag).assertIsDisplayed()
        val layout = textLayout(tag)
        val actual = layout.layoutInput.text.text
        assertEquals("$context [$tag] text", expected, actual)
        assertEquals("$context [$tag] lineCount", 1, layout.lineCount)
        assertFalse("$context [$tag] didOverflowHeight (h=${layout.size.height}, mpH=${layout.multiParagraph.height})", layout.didOverflowHeight)
        assertFalse("$context [$tag] isLineEllipsized", layout.isLineEllipsized(0))
        assertEquals(
            "$context [$tag] visible chars on line 0",
            expected.length,
            layout.getLineEnd(0, visibleEnd = true),
        )
        assertTrue(
            "$context [$tag] lineRight ${layout.getLineRight(0)} <= boxWidth ${layout.size.width}",
            layout.getLineRight(0) <= layout.size.width + 0.5f,
        )
        assertTrue(
            "$context [$tag] width ${layout.size.width} <= maxWidth ${layout.layoutInput.constraints.maxWidth}",
            layout.size.width <= layout.layoutInput.constraints.maxWidth,
        )
    }

    private fun assertInside(context: String, childTag: String, parent: Rect, parentName: String) {
        val c = bounds(childTag)
        val tol = 0.5f
        assertTrue(
            "$context: $childTag ($c) outside $parentName ($parent)",
            c.left >= parent.left - tol && c.right <= parent.right + tol &&
                c.top >= parent.top - tol && c.bottom <= parent.bottom + tol,
        )
    }

    private fun overlaps(a: Rect, b: Rect, tol: Float = 0.5f): Boolean =
        a.left < b.right - tol && a.right > b.left + tol && a.top < b.bottom - tol && a.bottom > b.top + tol

    private fun assertNoPairwiseOverlap(context: String, tags: List<String>) {
        val boxes = tags.map { it to bounds(it) }
        for (i in boxes.indices) {
            for (j in i + 1 until boxes.size) {
                val (ta, ra) = boxes[i]
                val (tb, rb) = boxes[j]
                assertFalse("$context: $ta ($ra) overlaps $tb ($rb)", overlaps(ra, rb))
            }
        }
    }

    private fun setViewport(width: Int, height: Int, fontScale: Float = 1.0f) {
        device.executeShellCommand("wm size ${(width * density).roundToInt()}x${(height * density).roundToInt()}")
        device.executeShellCommand("settings put system font_scale $fontScale")
        SystemClock.sleep(if (fontScale != 1.0f) 500 else 350)
    }

    private fun setupState(afterHours: Boolean, zh: Boolean) {
        val ts = if (afterHours) "2026-12-09T17:30" else "2026-12-09T12:00"
        app.useReplay(ts)
        app.lastLaunchRefresh = app.clock.millis()
        clearAppLive()
        val quotes = fixtureQuotes(afterHours, app.clock)
        app.testSource = object : MarketData {
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean): Map<String, Quote> =
                quotes.filterKeys { k -> tickers.any { it.symbol == k } }
            override suspend fun quote(ticker: Ticker): Quote? = quotes[ticker.symbol]
            override suspend fun history(symbol: String, range: ChartRange): ChartHistory? {
                val base = app.replay ?: return null
                val q = quotes[symbol] ?: return base
                val factor = q.price / base.price
                return base.copy(
                    bars = base.bars.map { b ->
                        b.copy(open = b.open * factor, high = b.high * factor, low = b.low * factor, close = b.close * factor)
                    },
                    price = q.price,
                    previous = q.previous,
                    open = q.regularOpen,
                    high = q.regularHigh,
                    low = q.regularLow,
                    yearHigh = q.yearHigh,
                    yearLow = q.yearLow,
                    volume = q.regularVolume,
                )
            }
            override suspend fun search(query: String) = emptyList<Ticker>()
            override suspend fun news() = emptyList<Article>()
            override suspend fun yearEnd(symbol: String, date: LocalDate, zone: ZoneId) =
                YearEndClose(2025, "2025-12-31", yearEnds[symbol] ?: 100.0, date.toString())
        }
        runBlocking {
            val allSyms = (symbols + saved.lots.map(Lot::symbol) + app.store.state.first().lots.map(Lot::symbol)).distinct()
            allSyms.forEach { k -> app.store.position(k) { null } }
            fixtureLots().forEach { app.store.addLot(it) }
            app.store.editList { tickers }
            app.store.saveSnapshot { Snapshot(quotes = quotes, attempted = app.clock.millis()) }
            app.store.updatePnlTable { PnlTablePrefs() }
            app.store.select("GOOGL")
            app.store.changeSettings {
                it.copy(
                    theme = Theme.Dark,
                    interval = Interval.Manual,
                    invert = false,
                    language = if (zh) Language.Chinese else Language.English,
                )
            }
        }
    }

    private fun switchLang(zh: Boolean) {
        runBlocking {
            app.store.changeSettings { it.copy(language = if (zh) Language.Chinese else Language.English) }
        }
        val expected = app.localized(if (zh) Language.Chinese else Language.English).getString(R.string.stocks)
        ui.waitUntil(5_000) { ui.onAllNodesWithText(expected).fetchSemanticsNodes().isNotEmpty() }
        ui.waitForIdle()
    }

    private fun recordWidth(shotName: String, vpName: String, vpW: Int, vpH: Int, fs: Float, lang: String) {
        val paneWidthPx = if (!isBefore && exists("accountRail")) {
            bounds("accountRail").width
        } else if (!isBefore && exists("watchlistPane")) {
            bounds("watchlistPane").width
        } else {
            ui.onNodeWithContentDescription("GOOGL, Alphabet", substring = true).fetchSemanticsNode().boundsInRoot.width
        }
        val screenPx = device.displayWidth
        val paneDp = paneWidthPx / density
        val screenDp = screenPx / density
        val pct = paneWidthPx / screenPx.toFloat() * 100f
        val sparkDp = if (!isBefore && exists("rowSpark_GOOGL")) bounds("rowSpark_GOOGL").width / density else -1f
        out.mkdirs()
        File(out, "widths-$phase.tsv").appendText(
            "$shotName\t$phase\t$vpName\t${vpW}x${vpH}\t$fs\t$lang\t${"%.1f".format(paneWidthPx)}\t$screenPx\t${"%.2f".format(paneDp)}\t${"%.1f".format(screenDp)}\t${"%.2f".format(pct)}\t${"%.2f".format(sparkDp)}\n",
        )
    }

    private fun shoot(name: String, vpW: Int) {
        if (!capturing) return
        ui.waitForIdle()
        val maxW = when {
            vpW >= 900 -> 1280
            vpW >= 600 -> 960
            else -> 720
        }
        captureReleaseFrame(inst, out.apply { mkdirs() }, name, maxWidth = maxW)
    }

    @After fun restore() {
        device.executeShellCommand("wm size reset")
        device.executeShellCommand("settings put system font_scale 1.0")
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
            app.store.updatePnlTable { saved.pnlTable }
            saved.lastOpenedSymbol?.let { app.store.select(it) }
        }
    }

    @Test fun leftPaneWidthMatchesDesign() {
        if (isBefore) return
        for (vp in innerViewports) {
            setViewport(vp.width, vp.height, 1.0f)
            setupState(afterHours = false, zh = true)
            ActivityScenario.launch(MainActivity::class.java).use {
                for (zh in listOf(true, false)) {
                    switchLang(zh)
                    val tag = "${vp.name}/fs1.0/${if (zh) "zh" else "en"}"
                    val left = bounds("watchlistPane")
                    val right = bounds("rightPane")
                    val measuredDp = left.width / density
                    val expectedDp = if (zh) vp.expectedZhDp else vp.expectedEnDp
                    assertEquals("$tag watchlistPane width (dp)", expectedDp.toFloat(), measuredDp, 0.5f)
                    assertEquals("$tag rightPane.left == watchlistPane.right + 1dp", left.right + density, right.left, 1.5f)
                }
            }
        }
        // Font scale 1.3 at 840x1100 and 1100x840 -> device-measured 320 (zh) / 328 (en) dp
        for (vp in innerViewports.take(2)) {
            setViewport(vp.width, vp.height, 1.3f)
            setupState(afterHours = false, zh = true)
            ActivityScenario.launch(MainActivity::class.java).use {
                for (zh in listOf(true, false)) {
                    switchLang(zh)
                    val tag = "${vp.name}/fs1.3/${if (zh) "zh" else "en"}"
                    val left = bounds("watchlistPane")
                    val right = bounds("rightPane")
                    val measuredDp = left.width / density
                    val expectedDp = if (zh) 320f else 328f
                    assertEquals("$tag watchlistPane width (dp)", expectedDp, measuredDp, 0.5f)
                    assertEquals("$tag rightPane.left == watchlistPane.right + 1dp", left.right + density, right.left, 1.5f)
                }
            }
        }
        // Cover regression: full width, sparkline 60 dp
        setViewport(345, 840, 1.0f)
        setupState(afterHours = false, zh = true)
        ActivityScenario.launch(MainActivity::class.java).use {
            ui.waitForIdle()
            val left = bounds("watchlistPane")
            assertEquals("cover watchlistPane full width", device.displayWidth.toFloat(), left.width, 2.0f)
            val sparkDp = bounds("rowSpark_GOOGL").width / density
            assertEquals("cover rowSpark_GOOGL width (dp)", 60f, sparkDp, 0.5f)
        }
    }

    @Test fun rowsShowEverythingButTheName() {
        if (isBefore) return
        fun verifySession(vp: Viewport, afterHours: Boolean, fs: Float, expectedSparkZh: Int, expectedSparkEn: Int) {
            setViewport(vp.width, vp.height, fs)
            setupState(afterHours = afterHours, zh = true)
            ActivityScenario.launch(MainActivity::class.java).use {
                for (zh in listOf(true, false)) {
                    switchLang(zh)
                    val lang = if (zh) "zh" else "en"
                    val ctx = app.localized(if (zh) Language.Chinese else Language.English)
                    val label = "${vp.name}/${if (afterHours) "ah" else "reg"}/fs$fs/$lang"
                    val pane = bounds("watchlistPane")
                    val rowBox = bounds("stockRow_GOOGL")

                    // Header date vs actions pill
                    assertFalse(
                        "$label: listDate (${bounds("listDate")}) overlaps listActions (${bounds("listActions")})",
                        overlaps(bounds("listDate"), bounds("listActions")),
                    )

                    // Core text completeness on GOOGL, BKNG, BRK-B
                    assertFullText(label, "rowSymbol_GOOGL", "GOOGL")
                    assertFullText(label, "rowPrice_GOOGL", "312.45")
                    assertFullText(label, "rowChangeText_GOOGL", "+2.38%")
                    assertFullText(label, "rowSymbol_BKNG", "BKNG")
                    assertFullText(label, "rowPrice_BKNG", "5234.56")
                    assertFullText(label, "rowChangeText_BKNG", "-12.35%")
                    assertFullText(label, "rowSymbol_BRK-B", "BRK-B")

                    // Verify points mode ($ change) never overflows on wide negative change (-737.44)
                    if (!afterHours) {
                        node("rowChange_GOOGL").performClick()
                        ui.waitForIdle()
                        assertFullText("$label/pts", "rowChangeText_GOOGL", "+7.25")
                        assertFullText("$label/pts", "rowChangeText_BKNG", "-737.44")
                        node("rowChange_GOOGL").performClick()
                        ui.waitForIdle()
                    }

                    val sharesText = if (zh) "18360股" else "18360 sh"
                    val mainTags = mutableListOf("rowSymbol_GOOGL", "rowName_GOOGL", "rowPrice_GOOGL", "rowChange_GOOGL")
                    if (afterHours) {
                        assertFullText(label, "rowShares_GOOGL", sharesText)
                        mainTags.add("rowShares_GOOGL")
                        assertFullText(label, "rowSessionTitle_GOOGL", ctx.getString(R.string.session_after_hours))
                        assertFullText(label, "rowSessionPrice_GOOGL", "316.30")
                        assertFullText(label, "rowSessionPct_GOOGL", "+1.23%")
                        assertFullText(label, "rowSessionAwaiting_BKNG", ctx.getString(R.string.session_awaiting_quote))
                        assertNoPairwiseOverlap("$label session", listOf("rowSessionTitle_GOOGL", "rowSessionPrice_GOOGL", "rowSessionPct_GOOGL"))
                        for (t in listOf("rowSessionTitle_GOOGL", "rowSessionPrice_GOOGL", "rowSessionPct_GOOGL")) {
                            assertInside(label, t, rowBox, "stockRow_GOOGL")
                            assertInside(label, t, pane, "watchlistPane")
                        }
                    } else {
                        assertFullText(label, "rowPosShares_GOOGL", sharesText)
                        assertFullText(label, "rowPosValue_GOOGL", " · \$5,736,582")
                        assertFullText(label, "rowPosGain_GOOGL", "+\$1,234,710 (+27.43%)")
                        assertNoPairwiseOverlap("$label pos", listOf("rowPosShares_GOOGL", "rowPosValue_GOOGL", "rowPosGain_GOOGL"))
                        for (t in listOf("rowPosShares_GOOGL", "rowPosValue_GOOGL", "rowPosGain_GOOGL")) {
                            assertInside(label, t, rowBox, "stockRow_GOOGL")
                            assertInside(label, t, pane, "watchlistPane")
                        }
                    }

                    val expectedSpark = if (zh) expectedSparkZh else expectedSparkEn
                    if (expectedSpark > 0) {
                        node("rowSpark_GOOGL").assertIsDisplayed()
                        val sparkDp = bounds("rowSpark_GOOGL").width / density
                        assertEquals("$label rowSpark_GOOGL width (dp)", expectedSpark.toFloat(), sparkDp, 1.0f)
                        mainTags.add("rowSpark_GOOGL")
                    } else {
                        assertFalse("$label rowSpark_GOOGL should not exist", exists("rowSpark_GOOGL"))
                    }

                    for (t in mainTags) {
                        assertInside(label, t, rowBox, "stockRow_GOOGL")
                        assertInside(label, t, pane, "watchlistPane")
                    }
                    assertNoPairwiseOverlap("$label main", mainTags)

                    // Name absorbs the squeeze at portrait widths (256 zh / 264 en)
                    if (fs == 1.0f && vp.expectedEnDp == 264) {
                        val nameLayout = textLayout("rowName_GOOGL")
                        assertTrue("$label rowName_GOOGL expected ellipsized at portrait width", nameLayout.isLineEllipsized(0))
                    }
                }
            }
        }

        for (vp in innerViewports) {
            verifySession(vp, afterHours = false, fs = 1.0f, expectedSparkZh = vp.sparkZh, expectedSparkEn = vp.sparkEn)
            verifySession(vp, afterHours = true, fs = 1.0f, expectedSparkZh = vp.sparkZh, expectedSparkEn = vp.sparkEn)
        }
        // Font scale 1.3 (after-hours exercises share badge + session line + price/change)
        for (vp in innerViewports.take(2)) {
            verifySession(vp, afterHours = true, fs = 1.3f, expectedSparkZh = 57, expectedSparkEn = 60)
        }
    }

    @Test fun rightPaneShowsDetailPnlAndPositions() {
        if (capturing) {
            out.mkdirs()
            File(out, "widths-$phase.tsv").delete()
        }
        for (vp in innerViewports) {
            // Regular session: detail, P&L, positions
            setViewport(vp.width, vp.height, 1.0f)
            setupState(afterHours = false, zh = true)
            ActivityScenario.launch(MainActivity::class.java).use {
                for (zh in listOf(true, false)) {
                    switchLang(zh)
                    val lang = if (zh) "zh" else "en"
                    val ctx = app.localized(if (zh) Language.Chinese else Language.English)
                    val tag = "${vp.name}/$lang"

                    ui.onNodeWithContentDescription("GOOGL, Alphabet", substring = true).performClick()
                    ui.waitForIdle()
                    if (!isBefore) {
                        ui.onNode(hasTestTag("detailHeader") and hasAnyAncestor(hasTestTag("rightPane")), useUnmergedTree = true).assertExists()
                    }
                    val detailLeftPx = if (!isBefore) bounds("watchlistPane").width else 0f
                    val shotDetail = "pane-width-r8k-$phase-${vp.name}-detail-regular-$lang"
                    recordWidth(shotDetail, vp.name, vp.width, vp.height, 1.0f, lang)
                    shoot(shotDetail, vp.width)

                    // Open P&L
                    ui.onNodeWithContentDescription(ctx.getString(R.string.action_more)).performClick()
                    ui.onNodeWithText(ctx.getString(R.string.menu_pnl)).performClick()
                    ui.waitUntil(5_000) { exists("pnlEditColumns") }
                    ui.waitForIdle()
                    if (!isBefore) {
                        val rail = bounds("accountRail")
                        val content = bounds("accountContent")
                        assertEquals("$tag P&L account rail width", bounds("rightPane").width * .28f, rail.width, 1f)
                        assertEquals("$tag P&L panes meet", rail.right, content.left, 1f)
                    }
                    val shotPnl = "pane-width-r8k-$phase-${vp.name}-pnl-$lang"
                    recordWidth(shotPnl, vp.name, vp.width, vp.height, 1.0f, lang)
                    shoot(shotPnl, vp.width)

                    // The account rail replaces the watchlist while viewing P&L.
                    if (!isBefore) ui.onNodeWithContentDescription(ctx.getString(R.string.pnl_close)).performClick()
                    // Open Edit Positions
                    ui.onNodeWithContentDescription(ctx.getString(R.string.action_more)).performClick()
                    ui.onNodeWithText(ctx.getString(R.string.menu_edit_positions)).performClick()
                    ui.waitUntil(5_000) {
                        ui.onAllNodesWithText(ctx.getString(R.string.positions_title)).fetchSemanticsNodes().isNotEmpty()
                    }
                    ui.waitForIdle()
                    if (!isBefore) {
                        val lp = bounds("watchlistPane")
                        val rp = bounds("rightPane")
                        assertEquals("$tag Positions watchlistPane width unchanged", detailLeftPx, lp.width, 0.5f)
                        assertEquals("$tag Positions rightPane.left == sidebar + 1dp", lp.right + density, rp.left, 1.5f)
                    }
                    val shotPos = "pane-width-r8k-$phase-${vp.name}-positions-$lang"
                    recordWidth(shotPos, vp.name, vp.width, vp.height, 1.0f, lang)
                    shoot(shotPos, vp.width)

                    // Return to detail before language switch
                    ui.onNodeWithContentDescription("GOOGL, Alphabet", substring = true).performClick()
                    ui.waitForIdle()
                }
            }

            // After-hours session: detail
            setViewport(vp.width, vp.height, 1.0f)
            setupState(afterHours = true, zh = true)
            ActivityScenario.launch(MainActivity::class.java).use {
                for (zh in listOf(true, false)) {
                    switchLang(zh)
                    val lang = if (zh) "zh" else "en"
                    ui.onNodeWithContentDescription("GOOGL, Alphabet", substring = true).performClick()
                    ui.waitForIdle()
                    val shotAh = "pane-width-r8k-$phase-${vp.name}-detail-ah-$lang"
                    recordWidth(shotAh, vp.name, vp.width, vp.height, 1.0f, lang)
                    shoot(shotAh, vp.width)
                }
            }
        }

        // After-only extras when capturing
        if (!isBefore && capturing) {
            for (vp in innerViewports.take(2)) {
                setViewport(vp.width, vp.height, 1.3f)
                setupState(afterHours = true, zh = true)
                ActivityScenario.launch(MainActivity::class.java).use {
                    for (zh in listOf(true, false)) {
                        switchLang(zh)
                        val lang = if (zh) "zh" else "en"
                        ui.onNodeWithContentDescription("GOOGL, Alphabet", substring = true).performClick()
                        ui.waitForIdle()
                        val name = "pane-width-r8k-after-${vp.name}-detail-ah-fs130-$lang"
                        recordWidth(name, vp.name, vp.width, vp.height, 1.3f, lang)
                        shoot(name, vp.width)
                    }
                }
            }
            setViewport(345, 840, 1.0f)
            setupState(afterHours = false, zh = true)
            ActivityScenario.launch(MainActivity::class.java).use {
                for (zh in listOf(true, false)) {
                    switchLang(zh)
                    val lang = if (zh) "zh" else "en"
                    ui.waitForIdle()
                    val name = "pane-width-r8k-after-cover-list-$lang"
                    recordWidth(name, "cover", 345, 840, 1.0f, lang)
                    shoot(name, 345)
                }
            }
        }
    }
}
