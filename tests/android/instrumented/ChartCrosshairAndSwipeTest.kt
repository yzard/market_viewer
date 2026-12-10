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
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class ChartCrosshairAndSwipeTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val device = UiDevice.getInstance(inst)
    private val originalClock = app.clock
    private val originalLaunchRefresh = app.lastLaunchRefresh
    private val saved = runBlocking { app.store.state.first() }
    private val density get() = app.resources.displayMetrics.density
    private val out = File(app.filesDir, "round8g")
    private val out8h = File(app.filesDir, "round8h")
    private val prefix get() = InstrumentationRegistry.getArguments().getString("chartPrefix") ?: "after"

    private fun shot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("releaseShots") == "yes") {
            captureReleaseFrame(inst, out.apply { mkdirs() }, "chart-r8g-$prefix-$name",
                maxWidth = if (device.displayWidth / density > 1000) 1280 else 720)
        }
    }

    private fun shot8h(name: String, zoomBounds: android.graphics.Rect) {
        if (InstrumentationRegistry.getArguments().getString("releaseShots") == "yes" ||
            InstrumentationRegistry.getArguments().getString("round8hShots") == "yes") {
            val dir = out8h.apply { mkdirs() }
            captureReleaseFrame(inst, dir, "chart-r8h-$prefix-$name",
                maxWidth = if (device.displayWidth / density > 1000) 1280 else 720)
            captureZoom(inst, dir, "chart-r8h-$prefix-$name-zoom", zoomBounds, factor = 3)
        }
    }

    @Before fun fixture() {
        app.useReplay("2026-12-07T16:30")
        val now = app.clock.instant()
        val nvda = defaults.first { it.symbol == "NVDA" }
        val quote = Quote(138.81, 134.97, listOf(134.97, 138.81), now.toEpochMilli(),
            venue = VenueInfo("NMS"), currency = "USD", marketTime = app.replay!!.marketTime)
        val monthBars = (0 until 20).map { i ->
            val dayStart = LocalDate.of(2026, 11, 10).plusDays(i.toLong()).atTime(16, 0).atZone(eastern).toEpochSecond()
            val c = 132.0 + (i % 5) * 1.5
            Candle(dayStart, c - 0.5, c + 1.0, c - 1.0, c, 10_000_000L)
        }
        app.testSource = object : MarketData {
            override suspend fun quote(ticker: Ticker): Quote? = null
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) =
                if (liveOnly) emptyMap() else mapOf("NVDA" to quote)
            override suspend fun history(symbol: String, range: ChartRange): ChartHistory? =
                if (range == ChartRange.Day) app.replay
                else app.replay?.copy(range = range, bars = monthBars, interval = "1d")
            override suspend fun priorDay(symbol: String, window: TradeWindow): ChartHistory {
                val base = app.replay!!
                val bars = base.bars.filter { it.time in base.regular!! }.map { it.copy(time = window.regular + it.time - base.regular!!.first) }
                val last = bars.last().copy(close = 132.82)
                return base.copy(
                    bars = bars.dropLast(1) + last.copy(high = maxOf(last.high, last.close), low = minOf(last.low, last.close)),
                    regular = window.regular until window.close,
                    marketTime = window.close,
                )
            }
            override suspend fun search(query: String) = emptyList<Ticker>()
            override suspend fun news() = emptyList<Article>()
        }
        runBlocking {
            app.store.editList { listOf(nvda) }
            app.store.saveSnapshot { Snapshot(quotes = mapOf("NVDA" to quote), attempted = now.toEpochMilli()) }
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
        runBlocking {
            app.store.editList { saved.tickers }
            app.store.saveSnapshot { saved.snapshot }
            app.store.changeSettings { saved.settings }
            saved.lastOpenedSymbol?.let { app.store.select(it) }
        }
    }

    private fun openDetail(width: Int, zh: Boolean, block: () -> Unit) {
        device.executeShellCommand("wm size ${(width * density).roundToInt()}x${(840 * density).roundToInt()}")
        SystemClock.sleep(350)
        runBlocking {
            app.store.changeSettings { it.copy(theme = Theme.Dark, interval = Interval.Manual,
                language = if (zh) Language.Chinese else Language.English) }
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            if (width < 600) ui.onNodeWithContentDescription("NVDA,", substring = true).performClick()
            ui.waitUntil(6000) {
                ui.onAllNodes(hasTestTag("dayChartCanvas") and visibleCanvas()).fetchSemanticsNodes().isNotEmpty()
            }
            block()
        }
    }

    private fun visibleCanvas() = SemanticsMatcher("visible canvas") {
        it.boundsInRoot.width > 0 && it.boundsInRoot.height > 0
    }

    private fun dayChart() = ui.onNode(hasTestTag("dayChartCanvas") and visibleCanvas())

    @Test fun crosshairHidesReferenceAndNowWhileScrubbing() {
        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) openDetail(width, zh) {
            val lang = if (zh) "zh" else "en"
            val vp = if (width == 345) "cover" else "inner"
            // Idle: REFERENCE tag present
            val idleTags = dayChart().fetchSemanticsNode().config[GutterTagsKey]
            assertTrue(idleTags.any { it.kind == GutterTag.Kind.REFERENCE })
            assertTrue(idleTags.none { it.kind == GutterTag.Kind.CROSSHAIR })

            // Hold crosshair on today's 1D chart
            dayChart().performTouchInput { down(percentOffset(.55f, .5f)) }
            ui.mainClock.advanceTimeBy(600)
            ui.waitForIdle()
            val scrubTags = dayChart().fetchSemanticsNode().config[GutterTagsKey]
            assertEquals(listOf(GutterTag.Kind.CROSSHAIR), scrubTags.map(GutterTag::kind))
            shot("crosshair-today-$vp-$lang")
            dayChart().performTouchInput { up() }
            ui.waitForIdle()
            val afterRelease = dayChart().fetchSemanticsNode().config[GutterTagsKey]
            assertTrue(afterRelease.any { it.kind == GutterTag.Kind.REFERENCE })

            // Historical page (navigate with ‹)
            if (zh) {
                ui.onNodeWithContentDescription("更早交易日").performClick()
                ui.waitUntil(6000) {
                    ui.onAllNodesWithText("132.82", substring = true).fetchSemanticsNodes().isNotEmpty()
                }
                val histIdle = dayChart().fetchSemanticsNode().config[GutterTagsKey]
                assertTrue(histIdle.any { it.kind == GutterTag.Kind.REFERENCE })
                val topBefore = dayChart().fetchSemanticsNode().boundsInRoot.top
                dayChart().performTouchInput { down(percentOffset(.55f, .5f)) }
                ui.mainClock.advanceTimeBy(600)
                ui.waitForIdle()
                val histScrub = dayChart().fetchSemanticsNode().config[GutterTagsKey]
                assertEquals(listOf(GutterTag.Kind.CROSSHAIR), histScrub.map(GutterTag::kind))
                assertEquals(topBefore, dayChart().fetchSemanticsNode().boundsInRoot.top, 1.5f)
                shot("crosshair-history-$vp-zh")
                if (width == 345) shot("scrub-history-cover")
                dayChart().performTouchInput { up() }
            }

            // CandleChart 1M
            if (width == 345 && !zh) {
                ui.onNodeWithText("1M").performClick()
                ui.waitUntil(6000) { ui.onAllNodesWithTag("candleChartCanvas").fetchSemanticsNodes().isNotEmpty() }
                val candle = ui.onNodeWithTag("candleChartCanvas")
                candle.performTouchInput { down(percentOffset(.5f, .5f)) }
                ui.waitForIdle()
                val cTags = candle.fetchSemanticsNode().config[GutterTagsKey]
                assertEquals(listOf(GutterTag.Kind.CROSSHAIR), cTags.map(GutterTag::kind))
                shot("crosshair-1m-cover-en")
                candle.performTouchInput { up() }
            }
        }
    }

    @Test fun crosshairNeverCoversAxisTick() {
        val positionsFile = File(out8h.apply { mkdirs() }, "positions.tsv")
        positionsFile.writeText("page\tvp\tlang\txFraction\tchip\thidden\tvisible\n")
        val marginPx = 2f * density

        fun sweepAndCapture(
            nodeProvider: () -> SemanticsNodeInteraction,
            page: String,
            vp: String,
            lang: String,
            gutterDp: Float,
            needsLongPress: Boolean,
        ) {
            val initialNode = nodeProvider().fetchSemanticsNode()
            val canvasWidth = initialNode.boundsInRoot.width
            val canvasHeight = initialNode.boundsInRoot.height
            val gutterPx = gutterDp * density
            val plotWidth = canvasWidth - gutterPx
            val yTouch = canvasHeight * 0.5f

            val steps = 40
            val xs = (0 until steps).map { i ->
                val frac = 0.02f + (0.96f * i) / (steps - 1)
                frac * plotWidth
            }

            nodeProvider().performTouchInput { down(Offset(xs.first(), yTouch)) }
            if (needsLongPress) ui.mainClock.advanceTimeBy(600)
            ui.waitForIdle()

            var crosshairSteps = 0
            var bestX: Float? = null
            var bestScore = Float.MAX_VALUE

            for (x in xs) {
                nodeProvider().performTouchInput { moveTo(Offset(x, yTouch)) }
                ui.waitForIdle()
                val sem = nodeProvider().fetchSemanticsNode()
                val tags = sem.config[GutterTagsKey]
                val ticks = sem.config[AxisTicksKey]
                assertEquals("$page/$vp/$lang expected 4 ticks", 4, ticks.size)
                val chip = tags.firstOrNull { it.kind == GutterTag.Kind.CROSSHAIR }
                if (chip != null) {
                    crosshairSteps++
                    assertEquals("$page/$vp/$lang", listOf(GutterTag.Kind.CROSSHAIR), tags.map(GutterTag::kind))
                    for (t in ticks) if (t.visible) {
                        assertFalse(
                            "$page/$vp/$lang x=$x: visible tick ${t.text} ${t.bounds} overlaps chip ${chip.bounds}",
                            t.bounds.inflate(marginPx).overlaps(chip.bounds),
                        )
                    }
                    assertTrue(
                        "$page/$vp/$lang x=$x: expected >= 3 visible ticks, got ${ticks.count { it.visible }}",
                        ticks.count { it.visible } >= 3,
                    )
                    for (t in ticks) if (!t.visible) {
                        val direct = t.bounds.overlaps(chip.bounds)
                        val protrude = maxOf(
                            (chip.bounds.top - t.bounds.top).coerceAtLeast(0f),
                            (t.bounds.bottom - chip.bounds.bottom).coerceAtLeast(0f),
                        )
                        val score = when {
                            direct && protrude >= 2f * density -> abs(protrude - 5f * density)
                            protrude > 0f -> 1000f + abs(chip.centerY - t.baseline)
                            else -> 2000f + abs(chip.centerY - t.baseline)
                        }
                        if (score < bestScore) {
                            bestScore = score
                            bestX = x
                        }
                    }
                } else {
                    for (t in ticks) if (t.visible) for (tag in tags) {
                        assertFalse(
                            "$page/$vp/$lang idle gap x=$x: visible tick ${t.text} overlaps tag $tag",
                            t.bounds.inflate(marginPx).overlaps(tag.bounds),
                        )
                    }
                }
            }

            assertTrue("$page/$vp/$lang expected >= 10 crosshair steps, got $crosshairSteps", crosshairSteps >= 10)
            val chosenX = requireNotNull(bestX) { "$page/$vp/$lang: sweep never hid any tick" }
            nodeProvider().performTouchInput { moveTo(Offset(chosenX, yTouch)) }
            ui.waitForIdle()

            val finalSem = nodeProvider().fetchSemanticsNode()
            val finalTags = finalSem.config[GutterTagsKey]
            val finalTicks = finalSem.config[AxisTicksKey]
            assertEquals("$page/$vp/$lang chosenX", listOf(GutterTag.Kind.CROSSHAIR), finalTags.map(GutterTag::kind))
            val finalChip = finalTags.single()
            for (t in finalTicks) if (t.visible) {
                assertFalse(
                    "$page/$vp/$lang chosenX: visible tick ${t.text} overlaps chip",
                    t.bounds.inflate(marginPx).overlaps(finalChip.bounds),
                )
            }
            val hiddenTexts = finalTicks.filterNot(AxisTick::visible).joinToString(",") { it.text }
            val visibleTexts = finalTicks.filter(AxisTick::visible).joinToString(",") { it.text }
            assertTrue("$page/$vp/$lang chosenX must hide a tick", hiddenTexts.isNotEmpty())
            val xFraction = chosenX / canvasWidth
            positionsFile.appendText("$page\t$vp\t$lang\t$xFraction\t${finalChip.text}\t$hiddenTexts\t$visibleTexts\n")

            val winBounds = finalSem.boundsInWindow
            val gutterLeft = winBounds.width - gutterPx
            val y0 = (finalChip.centerY - 40f * density).coerceIn(0f, winBounds.height)
            val y1 = (finalChip.centerY + 40f * density).coerceIn(0f, winBounds.height)
            val zoomRect = android.graphics.Rect(
                (winBounds.left + gutterLeft - 16f * density).roundToInt(),
                (winBounds.top + y0).roundToInt(),
                winBounds.right.roundToInt(),
                (winBounds.top + y1).roundToInt(),
            )
            shot8h("crosshair-$page-$vp-$lang", zoomRect)

            nodeProvider().performTouchInput { up() }
            ui.waitForIdle()

            val idleSem = nodeProvider().fetchSemanticsNode()
            val idleTags = idleSem.config[GutterTagsKey]
            val idleTicks = idleSem.config[AxisTicksKey]
            assertTrue("$page/$vp/$lang after up: CROSSHAIR must be gone", idleTags.none { it.kind == GutterTag.Kind.CROSSHAIR })
            for (t in idleTicks) if (t.visible) for (tag in idleTags) {
                assertFalse(
                    "$page/$vp/$lang after up: visible tick ${t.text} overlaps idle tag $tag",
                    t.bounds.inflate(marginPx).overlaps(tag.bounds),
                )
            }
        }

        for (width in listOf(345, 1100)) for (zh in listOf(true, false)) openDetail(width, zh) {
            val lang = if (zh) "zh" else "en"
            val vp = if (width == 345) "cover" else "inner"

            // 1D today
            sweepAndCapture(::dayChart, "today", vp, lang, gutterDp = 44f, needsLongPress = true)

            // 1D historical (one ‹ tap)
            ui.onNodeWithContentDescription(if (zh) "更早交易日" else "Earlier trading day").performClick()
            ui.waitUntil(6000) {
                ui.onAllNodesWithText("132.82", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            sweepAndCapture(::dayChart, "history", vp, lang, gutterDp = 44f, needsLongPress = true)

            // 1M CandleChart
            ui.onNodeWithText(if (zh) "1月" else "1M").performClick()
            ui.waitUntil(6000) {
                ui.onAllNodes(hasTestTag("candleChartCanvas") and visibleCanvas()).fetchSemanticsNodes().isNotEmpty()
            }
            sweepAndCapture(
                { ui.onNode(hasTestTag("candleChartCanvas") and visibleCanvas()) },
                "1m", vp, lang, gutterDp = 48f, needsLongPress = false,
            )
        }
    }

    @Test fun swipeSettlesExactlyAndPageHeightsEqual() {
        for (width in listOf(345, 1100)) openDetail(width, false) {
            val vp = if (width == 345) "cover" else "inner"
            val pagerNode = ui.onNodeWithTag("tradeDayPager")
            val initialPagerBounds = pagerNode.fetchSemanticsNode().boundsInRoot
            val initialCanvasTop = dayChart().fetchSemanticsNode().boundsInRoot.top

            fun assertSettledInvariants(expectedPage: Int) {
                val status = pagerNode.fetchSemanticsNode().config[PagerStatusKey]
                assertEquals(expectedPage, status.page)
                assertFalse(status.scrolling)
                assertEquals(0f, status.offsetFraction, 0.002f)
                val pBounds = pagerNode.fetchSemanticsNode().boundsInRoot
                val cBounds = dayChart().fetchSemanticsNode().boundsInRoot
                assertEquals(pBounds.left, cBounds.left, 1.5f)
                assertEquals(pBounds.width, cBounds.width, 1.5f)
                assertEquals(initialCanvasTop, cBounds.top, 1.5f)
                assertEquals(initialPagerBounds.height, pBounds.height, 1.5f)
            }

            assertSettledInvariants(0)

            // Capture mid-transition frame at ~50% offset
            val canvasBounds = dayChart().fetchSemanticsNode().boundsInRoot
            val dragX = canvasBounds.width * 0.5f
            pagerNode.performTouchInput {
                down(percentOffset(.2f, .5f))
                moveBy(Offset(dragX, 0f), 100)
            }
            ui.waitForIdle()
            shot("swipe-mid-$vp")
            pagerNode.performTouchInput { up() }
            ui.waitForIdle()
            assertSettledInvariants(1)
            shot("swipe-settled-$vp")

            // Swipe back to page 0
            dayChart().performTouchInput { swipe(percentOffset(.8f, .5f), percentOffset(.2f, .5f), 120L) }
            ui.waitForIdle()
            assertSettledInvariants(0)

            // Short drag below threshold snaps back to page 0
            dayChart().performTouchInput {
                down(percentOffset(.2f, .5f))
                moveBy(Offset(canvasBounds.width * 0.15f, 0f), 150)
                up()
            }
            ui.waitForIdle()
            assertSettledInvariants(0)

            // Check pages 0..3 heights via ‹ button
            for (p in 1..3) {
                ui.onNodeWithContentDescription("Earlier trading day").performClick()
                ui.waitForIdle()
                assertSettledInvariants(p)
            }
        }
    }

    @Test fun settleDurationBounded() = openDetail(345, false) {
        val pagerNode = ui.onNodeWithTag("tradeDayPager")
        ui.mainClock.autoAdvance = false
        try {
            dayChart().performTouchInput {
                swipe(percentOffset(.2f, .5f), percentOffset(.8f, .5f), 120L)
            }
            var elapsed = 0L
            while (elapsed < 600L) {
                ui.mainClock.advanceTimeByFrame()
                elapsed += 16L
                if (elapsed in 192L..208L) shot("swipe-tail-cover")
                val status = pagerNode.fetchSemanticsNode().config[PagerStatusKey]
                if (!status.scrolling && abs(status.offsetFraction) < 0.002f) break
            }
            assertTrue("Snap took too long: ${elapsed}ms", elapsed <= 360L)
            val finalStatus = pagerNode.fetchSemanticsNode().config[PagerStatusKey]
            assertFalse(finalStatus.scrolling)
            assertEquals(1, finalStatus.page)
        } finally {
            ui.mainClock.autoAdvance = true
        }
    }
}
