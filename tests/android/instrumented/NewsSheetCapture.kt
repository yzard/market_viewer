package info.zhuoyin.marketviewer

import android.os.SystemClock
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*

/**
 * Screenshot capture for Round 8l (Business News sheet per-stock news).
 *
 * Intentionally references only APIs present at base commit a9cb935 (no new test tags, no
 * clearSymbolHeadlines, no new signatures) so the exact same file compiles and runs in a
 * throw-away worktree at a9cb935 with `-e newsPhase before`.
 *
 * Each @Test method runs in its own `am instrument` invocation so the in-memory per-symbol cache
 * starts empty on every method.
 */
@CaptureOnly
class NewsSheetCapture {
    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val device = UiDevice.getInstance(inst)
    private val saved = runBlocking { app.store.state.first() }
    private val originalClock = app.clock
    private val originalLaunchRefresh = app.lastLaunchRefresh
    private val args = InstrumentationRegistry.getArguments()
    private val phase = args.getString("newsPhase") ?: "after"
    private val isBefore = phase == "before"
    private val capturing = args.getString("releaseShots") == "yes"
    private val out = File(app.filesDir, "news-sheet").apply { mkdirs() }

    private val stocks = listOf(
        Ticker("NVDA", "NVIDIA Corporation"),
        Ticker("AMD", "Advanced Micro Devices, Inc."),
        Ticker("VOO", "Vanguard S&P 500 ETF"),
        Ticker("QQQ", "Invesco QQQ Trust"),
        Ticker("MSFT", "Microsoft Corporation"),
    )

    private lateinit var msftGate: CompletableDeferred<Unit>
    private val msftRequested = AtomicBoolean(false)
    private lateinit var marketArticles: List<Article>
    private lateinit var nvdaArticles: List<Article>
    private lateinit var amdArticles: List<Article>
    private lateinit var vooArticles: List<Article>
    private lateinit var msftArticles: List<Article>

    private fun setViewport(w: Int, h: Int) {
        val density = app.resources.displayMetrics.density
        device.executeShellCommand("wm size ${(w * density).roundToInt()}x${(h * density).roundToInt()}")
        SystemClock.sleep(350)
    }

    private fun setupFixture(zh: Boolean, vooAlwaysFail: Boolean = false) {
        msftGate = CompletableDeferred()
        msftRequested.set(false)
        app.useReplay("2026-12-09T12:00")
        val nowMs = app.clock.millis()
        val nowSec = app.clock.instant().epochSecond
        marketArticles = listOf(
            Article("Stocks drift ahead of Fed decision", "https://example.com/market/m1", "Reuters", nowSec - 1800, null, emptyList()),
            Article("Chipmakers lift Nasdaq", "https://example.com/market/m2", "Bloomberg", nowSec - 3600, null, listOf("NVDA")),
            Article("Treasury yields edge lower", "https://example.com/market/m3", "WSJ", nowSec - 5400, null, emptyList()),
            Article("Index funds draw record inflows", "https://example.com/market/m4", "Financial Times", nowSec - 7200, null, listOf("VOO")),
        )
        nvdaArticles = listOf(
            Article("Chipmakers lift Nasdaq", "https://example.com/market/m2", "Bloomberg", nowSec - 3600, null, listOf("NVDA")),
            Article("NVIDIA expands Blackwell rack shipments to cloud partners", "https://example.com/nvda/n2", "CNBC", nowSec - 4200, null, listOf("NVDA")),
            Article("Data center demand keeps NVIDIA margins near record highs", "https://example.com/nvda/n3", "Reuters", nowSec - 4800, null, listOf("NVDA")),
            Article("NVIDIA unveils updated CUDA toolkit for inference clusters", "https://example.com/nvda/n4", "TechCrunch", nowSec - 5400, null, listOf("NVDA")),
            Article("Analysts lift NVIDIA targets ahead of supply chain check", "https://example.com/nvda/n5", "Barron's", nowSec - 6000, null, listOf("NVDA")),
            Article("NVIDIA partners with automakers on next-gen cockpit silicon", "https://example.com/nvda/n6", "Bloomberg", nowSec - 6600, null, listOf("NVDA")),
            Article("Hyperscalers reiterate AI capex plans, boosting NVIDIA outlook", "https://example.com/nvda/n7", "WSJ", nowSec - 7200, null, listOf("NVDA")),
            Article("NVIDIA networking revenue climbs on Spectrum-X adoption", "https://example.com/nvda/n8", "MarketWatch", nowSec - 7800, null, listOf("NVDA")),
            Article("NVIDIA developer conference adds enterprise robotics track", "https://example.com/nvda/n9", "VentureBeat", nowSec - 8400, null, listOf("NVDA")),
            Article("Foundry capacity allocation favors NVIDIA flagship accelerators", "https://example.com/nvda/n10", "Nikkei Asia", nowSec - 9000, null, listOf("NVDA")),
        )
        amdArticles = listOf(
            Article("AMD ramps Instinct MI350 production for enterprise clusters", "https://example.com/amd/a1", "Yahoo Finance RSS", nowSec - 2400, null, emptyList()),
            Article("EPYC server chips gain share across European cloud providers", "https://example.com/amd/a2", "Yahoo Finance RSS", nowSec - 5100, null, emptyList()),
            Article("AMD outlines Ryzen AI roadmap for commercial laptops", "https://example.com/amd/a3", "Yahoo Finance RSS", nowSec - 7500, null, emptyList()),
        )
        vooArticles = listOf(
            Article("VOO tracks S&P 500 steady gain as financials lead", "https://example.com/voo/v1", "Morningstar", nowSec - 2700, null, listOf("VOO")),
            Article("Low-cost S&P 500 ETFs see strong retail inflows", "https://example.com/voo/v2", "ETF.com", nowSec - 6300, null, listOf("VOO")),
        )
        msftArticles = listOf(
            Article("Microsoft Azure AI workloads accelerate quarterly growth", "https://example.com/msft/ms1", "Reuters", nowSec - 2100, null, listOf("MSFT")),
            Article("Microsoft expands Copilot seat adoption among Fortune 500 firms", "https://example.com/msft/ms2", "Bloomberg", nowSec - 5700, null, listOf("MSFT")),
        )
        val mktTime = app.replay!!.marketTime
        val quotes = mapOf(
            "NVDA" to Quote(138.81, 134.97, listOf(135.2, 136.8, 137.9, 138.81), nowMs, venue = VenueInfo("NMS"), currency = "USD", marketTime = mktTime),
            "AMD" to Quote(142.88, 140.10, listOf(140.5, 141.2, 142.0, 142.88), nowMs, venue = VenueInfo("NMS"), currency = "USD", marketTime = mktTime),
            "VOO" to Quote(556.40, 553.20, listOf(553.8, 554.6, 555.9, 556.40), nowMs, venue = VenueInfo("PCX"), currency = "USD", marketTime = mktTime),
            "QQQ" to Quote(518.42, 514.90, listOf(515.4, 516.7, 517.8, 518.42), nowMs, venue = VenueInfo("NMS"), currency = "USD", marketTime = mktTime),
            "MSFT" to Quote(441.25, 437.80, listOf(438.4, 439.5, 440.6, 441.25), nowMs, venue = VenueInfo("NMS"), currency = "USD", marketTime = mktTime),
        )
        app.lastLaunchRefresh = nowMs
        var vooFailedOnce = false
        app.testSource = object : MarketData {
            override suspend fun quote(ticker: Ticker) = quotes[ticker.symbol]
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) =
                quotes.filterKeys { k -> tickers.any { it.symbol == k } }
            override suspend fun history(symbol: String, range: ChartRange) = app.replay
            override suspend fun yearEnd(symbol: String, date: LocalDate, zone: ZoneId) =
                YearEndClose(date.year - 1, "2025-12-31", 100.0, date.toString())
            override suspend fun search(query: String) = emptyList<Ticker>()
            override suspend fun news(): List<Article> = marketArticles
            override suspend fun symbolNews(symbol: String): List<Article> = when (symbol) {
                "NVDA" -> nvdaArticles
                "AMD" -> amdArticles
                "QQQ" -> emptyList()
                "VOO" -> {
                    if (vooAlwaysFail || !vooFailedOnce) {
                        vooFailedOnce = true
                        throw IOException("Fixture VOO failure")
                    } else vooArticles
                }
                "MSFT" -> {
                    msftRequested.set(true)
                    msftGate.await()
                    msftArticles
                }
                else -> emptyList()
            }
        }
        runBlocking {
            app.store.editList { stocks }
            saved.positions.keys.forEach { symbol -> app.store.position(symbol) { null } }
            app.store.changeSettings {
                it.copy(
                    theme = Theme.Dark,
                    language = if (zh) Language.Chinese else Language.English,
                    interval = Interval.Manual,
                    invert = false,
                )
            }
            app.store.saveSnapshot { Snapshot(quotes = quotes, news = marketArticles, newsFetched = nowMs, newsFailed = false, attempted = nowMs) }
            app.store.select("NVDA")
        }
    }

    private fun openSheet(zh: Boolean) {
        val ctx = app.localized(if (zh) Language.Chinese else Language.English)
        val moreDesc = ctx.getString(R.string.action_more)
        val newsTitle = ctx.getString(R.string.news_title)
        val allLabel = ctx.getString(R.string.news_filter_all)
        ui.waitUntil(5_000) { ui.onAllNodesWithContentDescription(moreDesc).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithContentDescription(moreDesc).performClick()
        ui.onNodeWithText(newsTitle).performClick()
        ui.waitUntil(5_000) { ui.onAllNodesWithText(allLabel).fetchSemanticsNodes().isNotEmpty() }
        ui.waitUntil(5_000) { ui.onAllNodesWithText(marketArticles[0].title).fetchSemanticsNodes().isNotEmpty() }
        ui.waitForIdle()
    }

    private fun switchSheetLanguage(zh: Boolean) {
        runBlocking {
            app.store.changeSettings { it.copy(language = if (zh) Language.Chinese else Language.English) }
        }
        val ctx = app.localized(if (zh) Language.Chinese else Language.English)
        val expected = ctx.getString(R.string.news_title)
        ui.waitUntil(5_000) { ui.onAllNodesWithText(expected).fetchSemanticsNodes().isNotEmpty() }
        ui.waitForIdle()
    }

    private fun tapChip(symbol: String, zh: Boolean) {
        val allLabel = app.localized(if (zh) Language.Chinese else Language.English).getString(R.string.news_filter_all)
        if (symbol == "All") {
            ui.onNodeWithText(allLabel).performScrollTo().performClick()
            return
        }
        val allTop = ui.onNodeWithText(allLabel).fetchSemanticsNode().boundsInRoot.top
        val chip = ui.onNode(
            hasText(symbol) and SemanticsMatcher("chip aligned with $allLabel") { node ->
                abs(node.boundsInRoot.top - allTop) <= 4f
            },
        )
        chip.performScrollTo()
        chip.performClick()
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

    private fun captureAllAndNvda(vpName: String, vpW: Int, vpH: Int) {
        setViewport(vpW, vpH)
        setupFixture(zh = true)
        ActivityScenario.launch(MainActivity::class.java).use {
            openSheet(zh = true)
            shoot("news-sheet-$phase-$vpName-all-zh", vpW)

            tapChip("NVDA", zh = true)
            if (isBefore) {
                ui.waitUntil(5_000) { ui.onAllNodesWithText(marketArticles[0].title).fetchSemanticsNodes().isEmpty() }
                ui.waitUntil(5_000) { ui.onAllNodesWithText(marketArticles[1].title).fetchSemanticsNodes().isNotEmpty() }
            } else {
                ui.waitUntil(5_000) { ui.onAllNodesWithText(nvdaArticles[1].title).fetchSemanticsNodes().isNotEmpty() }
            }
            shoot("news-sheet-$phase-$vpName-nvda-zh", vpW)

            switchSheetLanguage(zh = false)
            shoot("news-sheet-$phase-$vpName-nvda-en", vpW)

            tapChip("All", zh = false)
            ui.waitUntil(5_000) { ui.onAllNodesWithText(marketArticles[0].title).fetchSemanticsNodes().isNotEmpty() }
            shoot("news-sheet-$phase-$vpName-all-en", vpW)
        }
    }

    @After fun restore() {
        if (::msftGate.isInitialized && !msftGate.isCompleted) msftGate.complete(Unit)
        device.executeShellCommand("wm size reset")
        SystemClock.sleep(250)
        app.clock = originalClock
        app.replay = null
        app.testSource = null
        app.lastLaunchRefresh = originalLaunchRefresh
        runBlocking {
            (app.store.state.first().positions.keys + saved.positions.keys).forEach { symbol -> app.store.position(symbol) { saved.positions[symbol] } }
            app.store.editList { saved.tickers }
            app.store.changeSettings { saved.settings }
            app.store.saveSnapshot { saved.snapshot }
            saved.lastOpenedSymbol?.let { app.store.select(it) }
        }
    }

    @Test fun coverAllAndNvda() = captureAllAndNvda("cover", 345, 840)

    @Test fun innerPortraitAllAndNvda() = captureAllAndNvda("inner-portrait", 840, 1100)

    @Test fun innerLandscapeAllAndNvda() = captureAllAndNvda("inner-landscape", 1100, 840)

    @Test fun beforeCoverChips() {
        if (!isBefore) return
        setViewport(345, 840)
        setupFixture(zh = true)
        ActivityScenario.launch(MainActivity::class.java).use {
            openSheet(zh = true)
            shoot("news-sheet-before-cover-chips-zh", 345)
            switchSheetLanguage(zh = false)
            shoot("news-sheet-before-cover-chips-en", 345)
        }
    }

    @Test fun afterCoverAmdRss() {
        if (isBefore) return
        setViewport(345, 840)
        setupFixture(zh = true)
        ActivityScenario.launch(MainActivity::class.java).use {
            openSheet(zh = true)
            tapChip("AMD", zh = true)
            ui.waitUntil(5_000) { ui.onAllNodesWithText(amdArticles[0].title).fetchSemanticsNodes().isNotEmpty() }
            shoot("news-sheet-after-cover-amd-rss-zh", 345)
            switchSheetLanguage(zh = false)
            shoot("news-sheet-after-cover-amd-rss-en", 345)
        }
    }

    @Test fun afterInnerPortraitAmdRss() {
        if (isBefore) return
        setViewport(840, 1100)
        setupFixture(zh = true)
        ActivityScenario.launch(MainActivity::class.java).use {
            openSheet(zh = true)
            tapChip("AMD", zh = true)
            ui.waitUntil(5_000) { ui.onAllNodesWithText(amdArticles[0].title).fetchSemanticsNodes().isNotEmpty() }
            shoot("news-sheet-after-inner-portrait-amd-rss-zh", 840)
            switchSheetLanguage(zh = false)
            shoot("news-sheet-after-inner-portrait-amd-rss-en", 840)
        }
    }

    @Test fun afterCoverLoading() {
        if (isBefore) return
        setViewport(345, 840)
        setupFixture(zh = true)
        ActivityScenario.launch(MainActivity::class.java).use {
            openSheet(zh = true)
            tapChip("MSFT", zh = true)
            ui.waitUntil(5_000) {
                msftRequested.get() && ui.onAllNodesWithText(marketArticles[0].title).fetchSemanticsNodes().isEmpty()
            }
            shoot("news-sheet-after-cover-loading-zh", 345)
            switchSheetLanguage(zh = false)
            shoot("news-sheet-after-cover-loading-en", 345)
        }
    }

    @Test fun afterCoverEmpty() {
        if (isBefore) return
        setViewport(345, 840)
        setupFixture(zh = true)
        ActivityScenario.launch(MainActivity::class.java).use {
            openSheet(zh = true)
            tapChip("QQQ", zh = true)
            ui.waitUntil(5_000) { ui.onAllNodesWithText("暂无 QQQ 相关新闻").fetchSemanticsNodes().isNotEmpty() }
            shoot("news-sheet-after-cover-empty-zh", 345)
            switchSheetLanguage(zh = false)
            ui.waitUntil(5_000) { ui.onAllNodesWithText("No recent news for QQQ").fetchSemanticsNodes().isNotEmpty() }
            shoot("news-sheet-after-cover-empty-en", 345)
        }
    }

    @Test fun afterCoverFailed() {
        if (isBefore) return
        setViewport(345, 840)
        setupFixture(zh = true, vooAlwaysFail = true)
        ActivityScenario.launch(MainActivity::class.java).use {
            openSheet(zh = true)
            tapChip("VOO", zh = true)
            ui.waitUntil(5_000) { ui.onAllNodesWithText("无法加载财经新闻").fetchSemanticsNodes().isNotEmpty() }
            shoot("news-sheet-after-cover-failed-zh", 345)
            switchSheetLanguage(zh = false)
            ui.waitUntil(5_000) { ui.onAllNodesWithText("Unable to load Business News").fetchSemanticsNodes().isNotEmpty() }
            shoot("news-sheet-after-cover-failed-en", 345)
        }
    }
}
