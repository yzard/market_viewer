package info.zhuoyin.marketviewer

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.rules.TestName

class NewsSheetDeviceTest {
    @get:Rule val ui = createEmptyComposeRule()
    @get:Rule val testName = TestName()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val device = UiDevice.getInstance(inst)
    private val saved = runBlocking { app.store.state.first() }
    private val originalClock = app.clock
    private val originalLaunchRefresh = app.lastLaunchRefresh

    private val stocks = listOf(
        Ticker("NVDA", "NVIDIA Corporation"),
        Ticker("AMD", "Advanced Micro Devices, Inc."),
        Ticker("VOO", "Vanguard S&P 500 ETF"),
        Ticker("QQQ", "Invesco QQQ Trust"),
        Ticker("MSFT", "Microsoft Corporation"),
    )

    private val symbolNewsCalls = CopyOnWriteArrayList<String>()
    private val newsCalls = AtomicInteger(0)
    private val vooCalls = AtomicInteger(0)
    private lateinit var msftGate: CompletableDeferred<Unit>
    private lateinit var marketArticles: List<Article>
    private lateinit var nvdaArticles: List<Article>
    private lateinit var amdArticles: List<Article>
    private lateinit var vooArticles: List<Article>
    private lateinit var msftArticles: List<Article>

    private fun resize(w: Int, h: Int) {
        val density = app.resources.displayMetrics.density
        device.executeShellCommand("wm size ${(w * density).roundToInt()}x${(h * density).roundToInt()}")
        SystemClock.sleep(350)
    }

    private fun buildArticles(nowSec: Long) {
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
    }

    @Before fun fixture() {
        app.clearSymbolHeadlines()
        symbolNewsCalls.clear()
        newsCalls.set(0)
        vooCalls.set(0)
        msftGate = CompletableDeferred()
        app.useReplay("2026-12-09T12:00")
        val nowMs = app.clock.millis()
        val nowSec = app.clock.instant().epochSecond
        buildArticles(nowSec)
        val mktTime = app.replay!!.marketTime
        val quotes = mapOf(
            "NVDA" to Quote(138.81, 134.97, listOf(135.2, 136.8, 137.9, 138.81), nowMs, venue = VenueInfo("NMS"), currency = "USD", marketTime = mktTime),
            "AMD" to Quote(142.88, 140.10, listOf(140.5, 141.2, 142.0, 142.88), nowMs, venue = VenueInfo("NMS"), currency = "USD", marketTime = mktTime),
            "VOO" to Quote(556.40, 553.20, listOf(553.8, 554.6, 555.9, 556.40), nowMs, venue = VenueInfo("PCX"), currency = "USD", marketTime = mktTime),
            "QQQ" to Quote(518.42, 514.90, listOf(515.4, 516.7, 517.8, 518.42), nowMs, venue = VenueInfo("NMS"), currency = "USD", marketTime = mktTime),
            "MSFT" to Quote(441.25, 437.80, listOf(438.4, 439.5, 440.6, 441.25), nowMs, venue = VenueInfo("NMS"), currency = "USD", marketTime = mktTime),
        )
        app.lastLaunchRefresh = nowMs
        app.testSource = object : MarketData {
            override suspend fun quote(ticker: Ticker) = quotes[ticker.symbol]
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) =
                quotes.filterKeys { k -> tickers.any { it.symbol == k } }
            override suspend fun history(symbol: String, range: ChartRange) = app.replay
            override suspend fun yearEnd(symbol: String, date: LocalDate, zone: ZoneId) =
                YearEndClose(date.year - 1, "2025-12-31", 100.0, date.toString())
            override suspend fun search(query: String) = emptyList<Ticker>()
            override suspend fun news(): List<Article> {
                newsCalls.incrementAndGet()
                return marketArticles
            }
            override suspend fun symbolNews(symbol: String): List<Article> {
                symbolNewsCalls.add(symbol)
                return when (symbol) {
                    "NVDA" -> nvdaArticles
                    "AMD" -> amdArticles
                    "QQQ" -> emptyList()
                    "VOO" -> if (vooCalls.incrementAndGet() == 1) throw IOException("Fixture VOO failure") else vooArticles
                    "MSFT" -> {
                        msftGate.await()
                        msftArticles
                    }
                    else -> emptyList()
                }
            }
        }
        runBlocking {
            app.store.editList { stocks }
            saved.positions.keys.forEach { symbol -> app.store.position(symbol) { null } }
            app.store.changeSettings { it.copy(theme = Theme.Dark, language = Language.English, interval = Interval.Manual) }
            app.store.saveSnapshot { Snapshot(quotes = quotes, news = marketArticles, newsFetched = nowMs, newsFailed = false, attempted = nowMs) }
            app.store.select("NVDA")
        }
    }

    @After fun restore() {
        Log.i("NewsSheetDeviceTest", "${testName.methodName}: symbolNewsCalls=${symbolNewsCalls.toList()} newsCalls=${newsCalls.get()}")
        if (::msftGate.isInitialized && !msftGate.isCompleted) msftGate.complete(Unit)
        app.clearSymbolHeadlines()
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

    private fun openNewsSheet() {
        ui.onNodeWithContentDescription("More").performClick()
        ui.onNodeWithText("Business News").performClick()
        ui.waitUntil(5_000) { ui.onAllNodesWithTag("newsChip-All").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tapChip(symbol: String) {
        ui.onNodeWithTag("newsChip-$symbol").performScrollTo().performClick()
    }

    private fun scrollSheetTo(index: Int) {
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(index)
        ui.waitForIdle()
    }

    private fun articleTitle(tag: String): String {
        val texts = ui.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.Text]
        assertTrue("Expected publisher and title in $tag, got $texts", texts.size >= 2)
        return texts[1].text
    }

    @Test fun allChipsShowWholeWatchlist() {
        resize(393, 852)
        ActivityScenario.launch(MainActivity::class.java).use {
            openNewsSheet()
            val expected = listOf("All", "NVDA", "AMD", "VOO", "QQQ", "MSFT")
            val lefts = expected.map { sym ->
                val node = ui.onNodeWithTag("newsChip-$sym")
                node.assertExists()
                node.fetchSemanticsNode().boundsInRoot.left
            }
            for (i in 0 until lefts.lastIndex) {
                assertTrue("Chip ${expected[i]} (${lefts[i]}) should be left of ${expected[i + 1]} (${lefts[i + 1]})", lefts[i] < lefts[i + 1])
            }
            assertTrue("Opening the sheet must not fetch per-symbol news", symbolNewsCalls.isEmpty())
        }
    }

    @Test fun stockChipFetchesThatStocksOwnNews() {
        resize(393, 852)
        ActivityScenario.launch(MainActivity::class.java).use {
            openNewsSheet()
            val marketCallsBefore = newsCalls.get()
            tapChip("NVDA")
            ui.waitUntil(5_000) {
                symbolNewsCalls.toList() == listOf("NVDA") &&
                    ui.onAllNodesWithText(nvdaArticles[1].title, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(listOf("NVDA"), symbolNewsCalls.toList())
            for (i in 0 until SymbolNewsShown) {
                scrollSheetTo(i)
                ui.onNodeWithTag("newsSheetItem-$i").assertExists()
                ui.onNodeWithTag("newsSheetItem-$i").assert(hasText(nvdaArticles[i].title, substring = true))
            }
            ui.onNodeWithTag("newsSheetItem-8").assertDoesNotExist()
            ui.onNodeWithText(marketArticles[0].title).assertDoesNotExist()
            ui.onNodeWithText(marketArticles[2].title).assertDoesNotExist()
            assertEquals(marketCallsBefore, newsCalls.get())
        }
    }

    @Test fun sheetMatchesDetailPageForSameStock() {
        resize(393, 852)
        ActivityScenario.launch(MainActivity::class.java).use {
            openNewsSheet()
            tapChip("NVDA")
            ui.waitUntil(5_000) {
                ui.onAllNodesWithText(nvdaArticles[1].title, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            val sheetTitles = (0 until SymbolNewsShown).map { i ->
                scrollSheetTo(i)
                articleTitle("newsSheetItem-$i")
            }
            ui.onNodeWithContentDescription("Close news").performClick()
            ui.waitForIdle()
            ui.onNodeWithContentDescription("NVDA,", substring = true).performClick()
            val toggle = ui.onNodeWithTag("detailNewsToggle")
            toggle.performScrollTo().performClick()
            ui.waitUntil(5_000) { ui.onAllNodesWithTag("detailNewsItem-0").fetchSemanticsNodes().isNotEmpty() }
            val detailTitles = (0 until SymbolNewsShown).map { i ->
                val item = ui.onNodeWithTag("detailNewsItem-$i")
                item.performScrollTo()
                articleTitle("detailNewsItem-$i")
            }
            assertEquals(sheetTitles, detailTitles)
            assertEquals(listOf("NVDA"), symbolNewsCalls.toList())
        }
    }

    @Test fun allIsUnchanged() {
        resize(393, 852)
        ActivityScenario.launch(MainActivity::class.java).use {
            openNewsSheet()
            for (i in marketArticles.indices) {
                scrollSheetTo(i)
                ui.onNodeWithTag("newsSheetItem-$i").assert(hasText(marketArticles[i].title, substring = true))
            }
            tapChip("NVDA")
            ui.waitUntil(5_000) { ui.onAllNodesWithText(nvdaArticles[1].title, substring = true).fetchSemanticsNodes().isNotEmpty() }
            tapChip("All")
            ui.waitUntil(5_000) { ui.onAllNodesWithText(marketArticles[0].title, substring = true).fetchSemanticsNodes().isNotEmpty() }
            for (i in marketArticles.indices) {
                scrollSheetTo(i)
                ui.onNodeWithTag("newsSheetItem-$i").assert(hasText(marketArticles[i].title, substring = true))
            }
            scrollSheetTo(1)
            ui.onNodeWithTag("newsSheetItem-1").assert(hasText("NVDA", substring = true))

            runBlocking { app.store.saveSnapshot { it.copy(newsFailed = true) } }
            ui.waitUntil(5_000) { ui.onAllNodesWithText("Showing saved news").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Showing saved news").assertIsDisplayed()
            val callsBefore = newsCalls.get()
            ui.onNodeWithText("Retry").performClick()
            ui.waitUntil(5_000) { newsCalls.get() == callsBefore + 1 }

            runBlocking { app.store.saveSnapshot { it.copy(newsFailed = true) } }
            ui.waitUntil(5_000) { ui.onAllNodesWithText("Showing saved news").fetchSemanticsNodes().isNotEmpty() }
            tapChip("NVDA")
            ui.waitUntil(5_000) { ui.onAllNodesWithText("Showing saved news").fetchSemanticsNodes().isEmpty() }
            ui.onNodeWithText("Showing saved news").assertDoesNotExist()
        }
    }

    @Test fun untaggedRssResultsStillDisplay() {
        resize(393, 852)
        ActivityScenario.launch(MainActivity::class.java).use {
            openNewsSheet()
            tapChip("AMD")
            ui.waitUntil(5_000) { ui.onAllNodesWithText(amdArticles[0].title, substring = true).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(listOf("AMD"), symbolNewsCalls.toList())
            for (i in amdArticles.indices) {
                scrollSheetTo(i)
                val node = ui.onNodeWithTag("newsSheetItem-$i")
                node.assert(hasText(amdArticles[i].title, substring = true))
                node.assert(hasText("Yahoo Finance RSS", substring = true))
                val texts = node.fetchSemanticsNode().config[SemanticsProperties.Text]
                assertEquals("Untagged RSS row should not render symbol chips: $texts", 2, texts.size)
            }
            ui.onNodeWithTag("newsSheetItem-3").assertDoesNotExist()
        }
    }

    @Test fun emptyStateEnAndZh() {
        resize(393, 852)
        ActivityScenario.launch(MainActivity::class.java).use {
            openNewsSheet()
            tapChip("QQQ")
            ui.waitUntil(5_000) { ui.onAllNodesWithTag("newsSheetEmpty").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithTag("newsSheetEmpty").assert(hasText("No recent news for QQQ"))
            runBlocking { app.store.changeSettings { it.copy(language = Language.Chinese) } }
            ui.waitUntil(5_000) {
                ui.onAllNodesWithText("暂无 QQQ 相关新闻").fetchSemanticsNodes().isNotEmpty()
            }
            ui.onNodeWithTag("newsSheetEmpty").assert(hasText("暂无 QQQ 相关新闻"))
        }
    }

    @Test fun failureThenRetry() {
        resize(393, 852)
        ActivityScenario.launch(MainActivity::class.java).use {
            openNewsSheet()
            tapChip("VOO")
            ui.waitUntil(5_000) { ui.onAllNodesWithTag("newsSheetFailed").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithTag("newsSheetFailed").assertIsDisplayed()
            ui.onNode(hasText("Unable to load Business News") and hasAnyAncestor(hasTestTag("newsSheetFailed"))).assertIsDisplayed()
            val retryButton = ui.onNode(hasText("Retry") and hasAnyAncestor(hasTestTag("newsSheetFailed")))
            retryButton.assertIsDisplayed()
            assertEquals(listOf("VOO"), symbolNewsCalls.toList())
            retryButton.performClick()
            ui.waitUntil(5_000) { ui.onAllNodesWithText(vooArticles[0].title, substring = true).fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithTag("newsSheetFailed").assertDoesNotExist()
            ui.onNodeWithTag("newsSheetItem-0").assert(hasText(vooArticles[0].title, substring = true))
            ui.onNodeWithTag("newsSheetItem-1").assert(hasText(vooArticles[1].title, substring = true))
            assertEquals(listOf("VOO", "VOO"), symbolNewsCalls.toList())
        }
    }

    @Test fun fastSwitchKeepsLatestOnly() {
        resize(393, 852)
        ActivityScenario.launch(MainActivity::class.java).use {
            openNewsSheet()
            tapChip("MSFT")
            ui.waitUntil(5_000) { symbolNewsCalls.toList() == listOf("MSFT") }
            ui.onNodeWithTag("newsSheetItem-0").assertDoesNotExist()
            ui.onNodeWithTag("newsSheetEmpty").assertDoesNotExist()
            ui.onNodeWithTag("newsSheetFailed").assertDoesNotExist()

            tapChip("NVDA")
            ui.waitUntil(5_000) {
                ui.onAllNodesWithText(nvdaArticles[1].title, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            for (i in 0 until SymbolNewsShown) {
                scrollSheetTo(i)
                ui.onNodeWithTag("newsSheetItem-$i").assert(hasText(nvdaArticles[i].title, substring = true))
            }

            msftGate.complete(Unit)
            ui.waitForIdle()
            scrollSheetTo(0)
            ui.onNodeWithTag("newsSheetItem-0").assert(hasText(nvdaArticles[0].title, substring = true))
            ui.onNodeWithText(msftArticles[0].title).assertDoesNotExist()

            tapChip("MSFT")
            ui.waitUntil(5_000) { ui.onAllNodesWithText(msftArticles[0].title, substring = true).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(listOf("MSFT", "NVDA", "MSFT"), symbolNewsCalls.toList())
            ui.onNodeWithTag("newsSheetItem-0").assert(hasText(msftArticles[0].title, substring = true))
            ui.onNodeWithTag("newsSheetItem-1").assert(hasText(msftArticles[1].title, substring = true))
        }
    }

    @Test fun sheetArticleOpensBrowser() {
        resize(393, 852)
        ActivityScenario.launch(MainActivity::class.java).use {
            openNewsSheet()
            tapChip("NVDA")
            ui.waitUntil(5_000) { ui.onAllNodesWithText(nvdaArticles[1].title, substring = true).fetchSemanticsNodes().isNotEmpty() }
            var dispatched: Intent? = null
            val monitor = object : Instrumentation.ActivityMonitor() {
                override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                    if (intent.action != Intent.ACTION_VIEW) return null
                    dispatched = intent
                    return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
                }
            }
            inst.addMonitor(monitor)
            try {
                scrollSheetTo(1)
                ui.onNodeWithTag("newsSheetItem-1").performClick()
                assertEquals(nvdaArticles[1].link, dispatched?.dataString)
                assertTrue(dispatched?.hasCategory(Intent.CATEGORY_BROWSABLE) == true)
            } finally {
                inst.removeMonitor(monitor)
            }
        }
    }
}
