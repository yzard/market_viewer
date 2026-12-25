package info.zhuoyin.marketviewer

import android.app.LocaleManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.LocaleList
import androidx.compose.ui.test.*
import androidx.core.content.edit
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeout
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class Round3cDeviceTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as FixtureApplication
    private val ticker = Ticker("NVDA", "NVIDIA")
    private val sunday = Clock.fixed(LocalDateTime.parse("2026-12-06T22:48").atZone(eastern).toInstant(), eastern)
    private val quote = Quote(138.81, 150.57, emptyList(), sunday.millis(), venue = VenueInfo("NMS"),
        marketTime = LocalDateTime.parse("2026-12-04T16:00").atZone(eastern).toEpochSecond(),
        regularOpen = 140.05, yearHigh = 153.13, yearLow = 75.61)

    private fun withSnapshot(test: () -> Unit) {
        val previous = runBlocking { app.store.state.first() }
        val clock = app.clock
        try {
            app.clock = sunday
            // All scenarios share one process. Keep live prices out of the fixed-date cache.
            app.testSource = object : MarketData by app.yahoo {
                override suspend fun sessionQuotes(tickers: List<Ticker>,clock: Clock,liveOnly: Boolean) =
                    mapOf(ticker.symbol to quote)
                override suspend fun quote(ticker: Ticker): Quote? = null
                override suspend fun history(symbol: String,range: ChartRange): ChartHistory? = null
                override fun lastSales(ticker: Ticker,info: VenueInfo,schedule: MarketSchedule) =
                    kotlinx.coroutines.flow.flowOf(emptyList<LastSale>())
            }
            runBlocking {
                app.store.changeSettings { it.copy(interval = Interval.Manual) }
                app.store.editList { listOf(ticker) }
                app.store.saveSnapshot { Snapshot(quotes = mapOf(ticker.symbol to quote), attempted = sunday.millis()) }
            }
            test()
        } finally {
            app.testSource = null
            app.clock = clock
            runBlocking {
                app.store.editList { previous.tickers }
                app.store.saveSnapshot { previous.snapshot }
                app.store.changeSettings { previous.settings }
            }
        }
    }

    @Test fun chineseAppLocaleShowsEnglishListDateAndSession() = withSnapshot {
        val manager = app.getSystemService(LocaleManager::class.java)
        val previous = manager.applicationLocales
        try {
            manager.applicationLocales = LocaleList.forLanguageTags("zh-CN")
            runBlocking { app.store.changeSettings { it.copy(language = Language.English) } }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { assertEquals("zh", it.resources.configuration.locales[0].language) }
                ui.onNodeWithText("December 6").assertIsDisplayed()
                ui.onNodeWithText("Mon Dec 7 trading day · Sun 10:48 PM EST").assertIsDisplayed()
                ui.onNodeWithText("十二月", substring = true).assertDoesNotExist()
                ui.onNodeWithText("周一", substring = true).assertDoesNotExist()
            }
        } finally {
            manager.applicationLocales = previous
        }
    }

    @Test fun englishDeviceCanShowChineseAppAndWidget() = withSnapshot {
        runBlocking { app.store.changeSettings { it.copy(language = Language.Chinese) } }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { assertEquals("en", it.resources.configuration.locales[0].language) }
            ui.onNodeWithText("股市").assertIsDisplayed()
            ui.onNodeWithText("12月6日").assertIsDisplayed()
            val state = runBlocking { app.store.state.first() }
            scenario.onActivity { activity ->
                val root = StockWidget.frame(activity,null,Cell(336,346,WidgetSize.Large),state,true).apply(activity,null)
                assertEquals("股市",root.findViewById<android.widget.TextView>(R.id.widget_title).text)
            }
        }
    }

    @Test fun firstDetailShowsAnnualValuesWhileChartRequestIsPending() = withSnapshot {
        val pending = CompletableDeferred<ChartHistory?>()
        val started = CompletableDeferred<Unit>()
        app.testSource = object : MarketData by app.yahoo {
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) = emptyMap<String,Quote>()
            override suspend fun history(symbol: String, range: ChartRange): ChartHistory? {
                started.complete(Unit)
                return pending.await()
            }
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNodeWithText(ticker.symbol, useUnmergedTree = true).performClick()
                ui.waitUntil { started.isCompleted }
                ui.onNodeWithText("153.13").performScrollTo().assertIsDisplayed()
                ui.onNodeWithText("75.61").assertIsDisplayed()
                assertFalse(pending.isCompleted)
            }
        } finally {
            pending.cancel()
        }
    }

    @Test fun retryDeadlineSurvivesRecreatingTheClient() {
        val preferences = app.getSharedPreferences("test-quote-deadlines",0)
        val url = "https://query1.finance.yahoo.com/".toHttpUrl()
        var now = 10_000L
        try {
            val first = RequestLimits { now }
            first.restore(preferences)
            assertThrows(HttpFailure::class.java) {
                runBlocking { first.request(url) { throw HttpFailure(429,95_000) } }
            }
            val second = RequestLimits { now }
            second.restore(preferences)
            now += 94_999
            assertThrows(java.io.IOException::class.java) {
                runBlocking { second.request(url) { error("Yahoo retried early") } }
            }
            now++
            assertEquals("ok",runBlocking { second.request(url) { "ok" } })
        } finally {
            preferences.edit { clear() }
        }
    }

    @Test fun cachedPriceUpdatesBeforeAChartCompletesAndLaunchSkipsChartRequests() = withSnapshot {
        val waiting = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var charts = 0
        var batches = 0
        val symbol = "AMD"
        app.testSource = object : MarketData by app.yahoo {
            override suspend fun sessionQuotes(tickers: List<Ticker>,clock: Clock,liveOnly: Boolean): Map<String,Quote> {
                batches++
                return mapOf(symbol to quote.copy(price=140.0+batches,fetched=clock.millis()))
            }
            override suspend fun quote(ticker: Ticker): Quote {
                charts++
                waiting.complete(Unit)
                release.await()
                return quote.copy(closes=listOf(138.81))
            }
        }
        runBlocking {
            app.store.editList { listOf(Ticker(symbol,"AMD")) }
            app.store.saveSnapshot { Snapshot(quotes=mapOf(symbol to quote.copy(fetched=sunday.millis()-60_000))) }
            app.refresh(trigger=RefreshTrigger.Launch)
            assertEquals(0,charts)
            assertEquals(141.0,app.screenState.first().snapshot.quotes.getValue(symbol).price,0.0)
            app.clock = Clock.offset(sunday,Duration.ofSeconds(10))
            val job = async { app.refresh() }
            withTimeout(5000) { waiting.await() }
            assertFalse(job.isCompleted)
            assertEquals(142.0,app.store.state.first().snapshot.quotes.getValue(symbol).price,0.0)
            release.complete(Unit)
            job.await()
            val updated = app.store.state.first().snapshot.quotes.getValue(symbol)
            assertEquals(142.0,updated.price,0.0)
            assertEquals(listOf(138.81),updated.closes)

            app.testSource = object : MarketData by app.yahoo {
                override suspend fun sessionQuotes(tickers: List<Ticker>,clock: Clock,liveOnly: Boolean) = emptyMap<String,Quote>()
                override suspend fun quote(ticker: Ticker): Quote? = null
            }
            app.clock = Clock.offset(sunday,Duration.ofMinutes(2))
            app.refresh()
            val offline = app.store.state.first().snapshot
            assertTrue(symbol in offline.failed)
            assertEquals(updated,offline.quotes[symbol])
        }
    }

    @Test fun morningSparklineLeavesFuturePixelsClearInAppAndWidget() {
        val now = Clock.fixed(java.time.Instant.parse("2026-12-24T16:15:00Z"),eastern)
        val market = marketSchedule(ticker,quote.venue,now)!!
        val row = quote.copy(closes=listOf(138.0,139.0,138.81),marketTime=now.instant().epochSecond)
        val widget = Sparkline.bitmap(28,16,3f,row,market,Palette(true),false)
        val appLine = android.graphics.Bitmap.createBitmap(228,102,android.graphics.Bitmap.Config.ARGB_8888)
        Sparkline.draw(android.graphics.Canvas(appLine),228f,102f,3f,row,market,Palette(true),false,false,true)
        for (bitmap in listOf(appLine,widget)) {
            val last = (0 until bitmap.width).last { x ->
                (0 until bitmap.height).any { y -> bitmap.getPixel(x,y) != 0 }
            }
            assertTrue("Last painted pixel $last / ${bitmap.width}",last in bitmap.width/2..bitmap.width/2+3)
        }
    }

    @Test fun closedWidgetReplacesSparseSpyLineEvenWithFreshPrice() = withSnapshot {
        val spy = Ticker("SPY","SPDR S&P 500 ETF")
        val now = Clock.fixed(java.time.Instant.parse("2026-12-25T01:42:00Z"),eastern)
        app.clock = now
        // Dec 24, 2026 Yahoo v8 5m bars, rounded to cents. Retain the two missing intervals.
        val points = listOf(
            737.38,738.27,738.62,738.43,738.84,738.78,739.29,739.4,739.86,739.56,
            739.49,739.77,740.04,739.79,740.04,739.94,739.98,739.9,739.67,739.57,
            740.08,740.0,740.27,740.25,740.23,739.51,739.34,739.38,739.74,739.84,
            740.29,740.26,739.73,740.02,740.17,740.23,739.78,739.52,739.11,739.3,
            null,null,739.8)
        val price = Quote(740.23,734.44,emptyList(),now.millis(),venue=VenueInfo("PCX","ETF"),marketTime=1798135200L)
        val sparse = price.copy(closes=listOf(738.62,738.43,738.84))
        var charts = 0
        app.testSource = object : MarketData by app.yahoo {
            override suspend fun sessionQuotes(tickers: List<Ticker>,clock: Clock,liveOnly: Boolean) = mapOf("SPY" to price)
            override suspend fun quote(ticker: Ticker): Quote {
                charts++
                return price.copy(closes=points)
            }
        }
        val host = AppWidgetHost(app,643)
        val device = UiDevice.getInstance(instrumentation)
        try {
            device.executeShellCommand("appwidget grantbind --package ${app.packageName}")
            assertTrue(AppWidgetManager.getInstance(app).bindAppWidgetIdIfAllowed(
                host.allocateAppWidgetId(),ComponentName(app,SmallWidget::class.java)))
            runBlocking {
                app.store.editList { listOf(spy) }
                app.store.changeSettings { it.copy(interval=Interval.Fifteen) }
                app.store.saveSnapshot { Snapshot(quotes=mapOf("SPY" to sparse)) }
                app.refreshWidget(15)
                val updated = app.store.state.first().snapshot.quotes.getValue("SPY")
                assertEquals(points,updated.closes)
                assertEquals(price.price,updated.price,0.0)
                val schedule = marketSchedule(spy,price.venue,now)
                val before = Sparkline.bitmap(28,16,3f,sparse,schedule,Palette(true),false)
                val after = Sparkline.bitmap(28,16,3f,updated,schedule,Palette(true),false)
                assertFalse(before.sameAs(after))
                app.clock = Clock.offset(now,Duration.ofMinutes(15))
                app.refreshWidget(15)
                assertEquals(1,charts)
            }
        } finally {
            host.deleteHost()
            device.executeShellCommand("appwidget revokebind --package ${app.packageName}")
        }
    }

    @Test fun periodicFetchAtFourteenMinutesFiftyNineSecondsReusesOvernightChart() = withSnapshot {
        var batches = 0
        var charts = 0
        app.testSource = object : MarketData by app.yahoo {
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean): Map<String,Quote> {
                batches++
                return mapOf(ticker.symbol to quote.copy(fetched = clock.millis()))
            }
            override suspend fun quote(ticker: Ticker): Quote {
                charts++
                return quote.copy(closes = listOf(138.81))
            }
            override suspend fun news() = emptyList<Article>()
        }
        val device = UiDevice.getInstance(instrumentation)
        val host = AppWidgetHost(app, 642)
        try {
            device.executeShellCommand("appwidget grantbind --package ${app.packageName}")
            val manager = AppWidgetManager.getInstance(app)
            assertTrue(manager.bindAppWidgetIdIfAllowed(host.allocateAppWidgetId(), ComponentName(app, SmallWidget::class.java)))
            runBlocking {
                app.store.changeSettings { it.copy(interval = Interval.Fifteen) }
                app.refresh()
                assertEquals(1, batches)
                assertEquals(1, charts)
                app.clock = Clock.offset(sunday, Duration.ofSeconds(899))
                app.refreshWidget(15)
                assertEquals(2, batches)
                assertEquals(1, charts)
                val snapshot = app.store.state.first().snapshot
                assertEquals(app.clock.millis(), snapshot.attempted)
                assertEquals(listOf(138.81), snapshot.quotes.getValue(ticker.symbol).closes)
            }
        } finally {
            host.deleteHost()
            device.executeShellCommand("appwidget revokebind --package ${app.packageName}")
        }
    }
}

@CaptureOnly
class SystemLanguageTest {
    @get:Rule val ui = createEmptyComposeRule()
    @Test fun chineseSystemWithEnglishApp() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FixtureApplication
        assertEquals("zh",app.getSystemService(LocaleManager::class.java).systemLocales[0].language)
        runBlocking { app.store.changeSettings { it.copy(language = Language.English) } }
        ActivityScenario.launch(MainActivity::class.java).use {
            ui.onNodeWithText("Stocks").assertIsDisplayed()
            ui.onNodeWithContentDescription("More").performClick()
            ui.onNodeWithText("Settings").performClick()
            ui.onNodeWithText("Widget refresh interval").assertIsDisplayed()
        }
    }
}
