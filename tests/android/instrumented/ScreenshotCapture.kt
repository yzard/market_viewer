package info.zhuoyin.marketviewer

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import androidx.browser.customtabs.CustomTabsIntent
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import java.io.File
import java.util.regex.Pattern
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class CaptureOnly

@CaptureOnly
class ScreenshotCapture {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as MarketApplication
    private val device = UiDevice.getInstance(instrumentation)
    private val pkg = app.packageName
    private val timeout = 12_000L

    @Before fun requireDisposableCaptureEmulator() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("marketScreenshots") == "disposable-api35")
        assertEquals("1", device.executeShellCommand("getprop ro.kernel.qemu").trim())
        assertEquals(35, android.os.Build.VERSION.SDK_INT)
    }

    private fun node(selector: BySelector): UiObject2 = device.wait(Until.findObject(selector), timeout)
        ?: run {
            screenshot("app-capture-failure")
            throw AssertionError("Missing $selector in ${device.currentPackageName}")
        }

    private fun settle() {
        device.waitForIdle()
        SystemClock.sleep(400)
    }

    private fun screenshot(name: String) {
        settle()
        val image = instrumentation.uiAutomation.takeScreenshot()
        File(app.filesDir, "$name.png").outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        image.recycle()
        File(app.filesDir,"capture-times.tsv").appendText("$name\t${java.time.Instant.now().atZone(eastern)}\n")
    }

    private fun theme(value: Theme) = runBlocking {
        app.store.changeSettings { it.copy(theme = value) }
    }

    @Test fun loadMarket() = runBlocking {
        val cache = File(app.filesDir, "capture-market.json")
        val cached = if (cache.isFile) Json.decodeFromString<Snapshot>(cache.readText()) else null
        if (cached != null && System.currentTimeMillis() - cached.attempted in 0 until 900_000) {
            app.store.saveSnapshot { cached }
            Log.i("CaptureMarket","Using local snapshot from previous live emulator refresh")
        } else {
            app.refresh()
        }
        val state = app.store.state.first()
        for ((symbol, quote) in state.snapshot.quotes) {
            Log.i("CaptureMarket","$symbol ${quote.source} price=${quote.price} previous=${quote.previous} bars=${quote.closes.size}")
        }
        Log.i("CaptureMarket","news=${state.snapshot.news.size} failed=${state.snapshot.failed}")
        if (state.snapshot.quotes.isEmpty() || state.snapshot.news.isEmpty()) {
            error("Live watchlist or news unavailable. Inspect the sanitized source log.")
        }
        cache.writeText(Json.encodeToString(state.snapshot))
        app.store.changeSettings { it.copy(theme = Theme.Dark, interval = Interval.Fifteen) }
    }

    private fun state() = runBlocking { app.store.state.first() }

    private fun startApp() {
        app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        node(By.desc("More"))
    }

    private fun settings() {
        node(By.desc("More")).click()
        node(By.text("Settings")).click()
        node(By.text("REFRESH INTERVAL"))
    }

    private fun option(label: String) {
        val trigger = when (label) {
            in Interval.entries.map { it.label } -> "Widget refresh interval"
            in Theme.entries.map { it.label } -> "Theme"
            else -> null
        }
        if (trigger != null) node(By.text(trigger)).click()
        if (!device.hasObject(By.text(label))) device.swipe(450, 1850, 450, 800, 24)
        node(By.text(label)).click()
        settle()
    }

    private fun waitFor(message: String, predicate: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 90_000L
        while (!predicate()) {
            if (SystemClock.uptimeMillis() >= deadline) throw AssertionError(message)
            SystemClock.sleep(150)
        }
    }

    private fun hasColor(color: Int, area: Rect, required: Int = 3): Boolean {
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        try {
            var matches = 0
            for (x in area.left until area.right step 4) for (y in area.top until area.bottom step 4) {
                if (bitmap.getPixel(x,y) == color && ++matches >= required) return true
            }
            return false
        } finally { bitmap.recycle() }
    }

    @Test fun freshDefaults() {
        assertEquals(Settings(Interval.Fifteen, false, Theme.System), state().settings)
        startApp()
        settings()
        node(By.text("Widget refresh interval"))
        node(By.text("15 minutes"))
        node(By.text("Theme"))
        node(By.text("Language"))
        assertEquals(2, device.findObjects(By.text("Follow System")).size)
    }

    @Test fun appScreens() {
        startApp()
        screenshot("app-list-dark")
        val before = state().snapshot.attempted
        device.swipe(410,500,410,1550,46)
        waitFor("Pull to refresh did not complete") { state().snapshot.attempted > before }
        device.swipe(440,1800,440,650,24)
        node(By.text("TSLA"))
        device.swipe(440,600,440,1930,20)
        node(By.text("VOO"))
        settings()
        for (interval in Interval.entries) {
            option(interval.label)
            assertEquals(interval, state().settings.interval)
        }
        option("15 minutes")
        screenshot("app-settings-dark")
        option("Invert Gain / Loss Colors")
        assertTrue(state().settings.invert)
        node(By.desc("Back")).click()
        val voo = node(By.descStartsWith("VOO,"))
        val percent = state().snapshot.availableQuote("VOO")!!.percent!!
        assertTrue(hasColor(Palette(true).market(percent,true).fill, voo.visibleBounds))
        settings()
        option("Invert Gain / Loss Colors")
        option("Light")
        assertTrue(hasColor(Palette(false).grouped, Rect(10,140,1060,2100)))
        device.swipe(450,700,450,1900,20)
        screenshot("app-settings-light")
        node(By.desc("Back")).click()
        screenshot("app-list-light")
        settings()
        option("Follow System")
        assertEquals(Theme.System,state().settings.theme)
        assertTrue(hasColor(Palette(true).canvas,Rect(10,140,1060,2100)))
        device.executeShellCommand("cmd uimode night no")
        settle()
        assertTrue(hasColor(Palette(false).grouped,Rect(10,140,1060,2100)))
        device.executeShellCommand("cmd uimode night yes")
        settle()
        option("Dark")
        node(By.desc("Back")).click()
        node(By.text("Business News")).click()
        val headline = state().snapshot.news.first().title
        node(By.text(headline))
        node(By.text("Tap any headline to read in Chrome Custom Tabs"))
        screenshot("app-news-dark")
        for (dark in listOf(false,true)) {
            val palette = Palette(dark)
            val intent = articleTab(palette).intent
            val scheme = if (dark) CustomTabsIntent.COLOR_SCHEME_DARK else CustomTabsIntent.COLOR_SCHEME_LIGHT
            val colors = CustomTabsIntent.getColorSchemeParams(intent, scheme)
            assertEquals(scheme, intent.getIntExtra(CustomTabsIntent.EXTRA_COLOR_SCHEME, -1))
            assertEquals(palette.surface, colors.toolbarColor)
            assertEquals(palette.surface, colors.secondaryToolbarColor)
            assertEquals(palette.canvas, colors.navigationBarColor)
            assertEquals(palette.divider, colors.navigationBarDividerColor)
            assertTrue(intent.hasExtra(CustomTabsIntent.EXTRA_SESSION))
        }
        node(By.text(headline)).click()
        settle()
        val chrome = device.executeShellCommand("pm list packages com.android.chrome").contains("package:com.android.chrome")
        if (chrome) {
            node(By.pkg("com.android.chrome").depth(0))
            device.wait(Until.findObject(By.text("Use without an account")), 4000)?.click()
            device.wait(Until.findObject(By.text("No thanks")), 1500)?.click()
            waitFor("Chrome did not open a custom tab") {
                device.executeShellCommand("dumpsys activity activities").lineSequence().any {
                    "CustomTabActivity" in it && ("mResumedActivity" in it || "topResumedActivity" in it || "ResumedActivity:" in it)
                }
            }
        }
        Log.i("CaptureMarket", "Article tap: chromeInstalled=$chrome foreground=${device.currentPackageName}, both CCT color schemes verified")
        if (chrome) device.executeShellCommand("am force-stop com.android.chrome")
        device.pressHome()
    }

    private fun plot(range: String) = node(By.descStartsWith("Candlestick chart for NVDA, $range range"))

    @Test fun searchAndDetail() {
        theme(Theme.Dark)
        startApp()
        node(By.desc("Search")).click()
        node(By.text("SUGGESTED TICKERS"))
        node(By.textStartsWith("Unlisted symbol?"))
        for (symbol in listOf("MSFT","SPY","AVGO","BRK-B","NFLX","BTC-USD")) node(By.text(symbol))
        val input = By.clazz("android.widget.EditText")
        node(input).click()
        node(input).text = "NVDA"
        node(By.text("YAHOO FINANCE RESULTS"))
        node(By.text("NVIDIA Corporation"))
        node(By.text("SUGGESTED"))
        screenshot("app-search-dark")
        node(By.text("NVIDIA Corporation")).click()
        plot("1D")
        node(By.desc("Back to Search")).click()
        assertEquals("NVDA",node(input).text)
        node(By.text("NVIDIA Corporation"))
        node(By.text("Cancel")).click()
        node(By.descStartsWith("NVDA,")).click()
        plot("1D")
        screenshot("app-detail-1d-dark")
        node(By.text("1M")).click()
        val plotBounds = plot("1M").visibleBounds
        val normal = instrumentation.uiAutomation.takeScreenshot()
        try {
            runBlocking { app.store.changeSettings { it.copy(invert = true) } }
            settle()
            val inverted = instrumentation.uiAutomation.takeScreenshot()
            try {
                val green = Palette(true).market(1.0,false).stroke
                val red = Palette(true).market(-1.0,false).stroke
                var greenToRed = 0
                var redToGreen = 0
                for (x in plotBounds.left until plotBounds.right step 2) for (y in plotBounds.top until plotBounds.bottom step 2) {
                    val before = normal.getPixel(x,y)
                    val after = inverted.getPixel(x,y)
                    if (before == green && after == red) greenToRed++
                    if (before == red && after == green) redToGreen++
                }
                assertTrue("Bullish and bearish candles must swap colors", greenToRed > 5 && redToGreen > 5)
            } finally { inverted.recycle() }
        } finally {
            normal.recycle()
            runBlocking { app.store.changeSettings { it.copy(invert = false) } }
        }
        for (chip in listOf("1W","1M","3M","1Y","5Y")) {
            node(By.text(chip)).click()
            plot(chip)
        }
        node(By.text("1Y")).click()
        plot("1Y")
        screenshot("app-detail-1y-dark")
        theme(Theme.Light)
        screenshot("app-detail-1y-light")
        node(By.text("1D")).click()
        plot("1D")
        screenshot("app-detail-1d-light")
        theme(Theme.Dark)
        node(By.desc("Back to Stocks")).click()
        node(By.desc("Search")).click()
        node(By.text("MSFT")).click()
        node(By.desc("Add MSFT to watchlist")).click()
        node(By.desc("Remove MSFT from watchlist")).click()
        node(By.text("Removed MSFT from watchlist"))
        assertFalse(state().tickers.any { it.symbol == "MSFT" })
        node(By.desc("Back to Search")).click()
        node(input).click()
        node(input).text = UNLISTED
        node(By.text("Add \"$UNLISTED\" anyway"))
        node(By.desc("Add $UNLISTED to watchlist")).click()
        node(By.text("Added $UNLISTED to your watchlist"))
        node(By.text("View")).click()
        val row = node(By.descStartsWith("$UNLISTED,"))
        screenshot("app-unavailable-list-dark")
        val y = row.visibleBounds.centerY()
        row.click()
        node(By.text("Chart Data Unavailable"))
        node(By.text("Retry")).click()
        node(By.text("Quote unavailable"))
        screenshot("app-detail-unavailable-dark")
        node(By.desc("Back to Stocks")).click()
        assertEquals(y,node(By.descStartsWith("$UNLISTED,")).visibleBounds.centerY())
        node(By.desc("More")).click()
        node(By.text("Edit Watchlist")).click()
        node(By.desc("Remove $UNLISTED")).click()
        waitFor("Edit did not remove fixture") { state().tickers.none { it.symbol == UNLISTED } }
        node(By.text("Done")).click()
    }

    @Test fun overnightDetails() {
        runBlocking {
            app.store.changeSettings { it.copy(theme = Theme.Dark,interval = Interval.Manual) }
            app.refresh()
        }
        val data = state()
        File(app.filesDir,"round3-quotes.json").writeText(Json.encodeToString(data.snapshot.quotes))
        for (ticker in defaults) assertNotNull("Missing live quote for ${ticker.symbol}",data.snapshot.availableQuote(ticker.symbol))
        startApp()
        node(By.text("Overnight"))
        screenshot("list-overnight-dark")
        for (symbol in listOf("NVDA","AAPL")) {
            node(By.descStartsWith("$symbol,")).click()
            val plot = node(By.descStartsWith("Candlestick chart for $symbol, 1D"))
            val schedule = requireNotNull(marketSchedule(Ticker(symbol,""),data.snapshot.quotes.getValue(symbol).venue,app.clock))
            assertEquals(Session.OVERNIGHT,schedule.session)
            node(By.textStartsWith("${schedule.tradeDate.format(schedule.dayFormat)} trading day · "))
            assertNotNull(data.snapshot.quotes[symbol].activePrint(marketSchedule(Ticker(symbol,""),data.snapshot.quotes.getValue(symbol).venue,app.clock)))
            for (mode in listOf(Theme.Dark,Theme.Light)) {
                theme(mode)
                val caption = node(By.text(Pattern.compile("Nasdaq last sale · through .*|No overnight chart data yet")))
                File(app.filesDir,"capture-charts.tsv").appendText("$symbol\t${mode.name}\t${plot.contentDescription}\t${caption.text}\n")
                screenshot("detail-1d-overnight-${symbol.lowercase()}-${mode.name.lowercase()}")
            }
            theme(Theme.Dark)
            node(By.desc("Back to Stocks")).click()
        }
    }

    @Test fun injectedDetails() {
        val fixture = app as FixtureApplication
        runBlocking { app.store.changeSettings { it.copy(interval = Interval.Manual) } }
        for ((at,mode,name) in listOf(Triple("2026-12-07T20:30",Theme.Dark,"paused-dark"),
            Triple("2027-01-18T14:00",Theme.Light,"holiday-light"))) {
            fixture.useReplay(at)
            runBlocking { app.store.saveSnapshot { it.copy(quotes = emptyMap()) } }
            theme(mode)
            startApp()
            node(By.descStartsWith("NVDA,")).click()
            node(By.text(if (mode == Theme.Dark) "Mon 8:30 PM EST" else "MLK Day · Mon 2:00 PM EST"))
            node(By.descStartsWith("Candlestick chart for NVDA, 1D"))
            screenshot("detail-$name")
        }
    }

    @Test fun launcherWidgets() {
        val manager = AppWidgetManager.getInstance(app)
        val launcher = "com.google.android.apps.nexuslauncher"
        device.pressHome()
        node(By.pkg(launcher).depth(0))
        Log.i("CaptureMarket","Launcher $launcher; display ${device.displayWidth} x ${device.displayHeight}")
        for ((index, size) in listOf("2x2","2x4","4x4").withIndex()) {
            val overnight = InstrumentationRegistry.getArguments().getString("round3") == "yes"
            // Each size gets an empty workspace on this disposable AVD.
            assertTrue(device.executeShellCommand("pm clear $launcher").contains("Success"))
            device.pressHome()
            node(By.pkg(launcher).depth(0))
            theme(Theme.Dark)
            val intent = Intent(app, WidgetPreviewActivity::class.java).putExtra("size", index)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            app.startActivity(intent)
            node(By.text("Pin ${size.replace('x','×')} widget")).click()
            node(By.text(Pattern.compile("(?i)add( automatically| to home screen)?"))).click()
            settle()
            val listSelector = By.res(pkg, "ticker_list")
            fun showPinnedWidget() {
                device.pressHome()
                node(By.pkg(launcher).depth(0))
                for (page in 0 until 3) {
                    if (device.wait(Until.hasObject(listSelector), 1500)) break
                    device.swipe(device.displayWidth * 9 / 10, device.displayHeight / 2,
                        device.displayWidth / 10, device.displayHeight / 2, 20)
                    settle()
                }
                node(listSelector)
            }
            fun selectWidgetTheme(value: Theme) {
                if (index != 0) { theme(value); return }
                startApp()
                settings()
                option(value.label)
                assertEquals(value, state().settings.theme)
                showPinnedWidget()
            }
            showPinnedWidget()
            node(By.text("VOO"))
            settle()
            val ids = manager.getAppWidgetIds(ComponentName(app, StockWidget.providers[index]))
            assertTrue(ids.isNotEmpty())
            Log.i("CaptureMarket","$size host=$launcher options=" + manager.getAppWidgetOptions(ids.last()).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) +
                "dp width, list bounds=" + node(listSelector).visibleBounds)
            val round4 = InstrumentationRegistry.getArguments().getString("round4")
            if (overnight || round4 == "regular") {
                val session = if (overnight) "overnight" else "regular"
                if (overnight) node(By.res(pkg, "caption_left")) else assertFalse(device.hasObject(By.res(pkg, "caption_left")))
                screenshot("widget-$size-$session-dark")
                if (round4 == "yes" || round4 == "regular") {
                    val list = node(listSelector)
                    val heights = list.findObjects(By.res(pkg, "item")).map { it.visibleBounds.height() }
                    File(app.filesDir, "widget-measures.tsv").appendText("$size\t${list.visibleBounds}\t$heights\n")
                    theme(Theme.Light)
                    waitFor("Light widget") { hasColor(Palette(false).surface, list.visibleBounds) }
                    screenshot("widget-$size-$session-light")
                }
                continue
            }
            for (value in listOf(Theme.Dark, Theme.Light)) {
                selectWidgetTheme(value)
                settle()
                val name = "widget-$size-${value.name.lowercase()}"
                val bounds = node(listSelector).visibleBounds
                fun swipe(up: Boolean) {
                    val y1 = bounds.top + bounds.height() / 6
                    val y2 = bounds.bottom - bounds.height() / 6
                    device.swipe(bounds.centerX(), if (up) y2 else y1, bounds.centerX(), if (up) y1 else y2, 22)
                    settle()
                }
                fun symbols() = node(listSelector).findObjects(By.res(pkg, "symbol"))
                    .filter { !it.visibleBounds.isEmpty }.map { it.text }
                if (symbols().firstOrNull() != "VOO") repeat(4) { swipe(false) }
                assertEquals("VOO", symbols().firstOrNull())
                assertTrue("Expected visible dense rows: ${symbols()}", symbols().size >= if (index == 2) 7 else 4)
                assertTrue("Widget theme $value", hasColor(Palette(value == Theme.Dark).surface,bounds,bounds.width()*bounds.height()/40))
                screenshot(name)
                if ((size == "2x2" && value == Theme.Light) || (size == "4x4" && value == Theme.Dark) || (size == "2x4" && value == Theme.Light)) {
                    val before = symbols()
                    swipe(true)
                    // Finish at the end of the native list so the captured rows are fully visible.
                    repeat(3) { if (!symbols().contains("TSLA")) swipe(true) }
                    swipe(true)
                    val after = symbols()
                    Log.i("CaptureMarket", "$name swipe $before -> $after")
                    assertNotEquals("Widget did not scroll", before, after)
                    if (size != "2x2") screenshot("$name-scrolled")
                    val attempted = state().snapshot.attempted
                    node(By.res(pkg, if (index == 2) "refresh" else "footer")).click()
                    waitFor("Widget $size did not refresh") { state().snapshot.attempted > attempted }
                    node(By.pkg(launcher).depth(0))
                    assertEquals(launcher, device.currentPackageName)

                }
            }
            selectWidgetTheme(Theme.System)
            for ((mode, dark) in listOf("no" to false, "yes" to true)) {
                device.executeShellCommand("cmd uimode night $mode")
                waitFor("$size did not follow system $mode") { val area = node(listSelector).visibleBounds; hasColor(Palette(dark).surface, area, area.width()*area.height()/40) }
            }
        }
    }
}
