package info.zhuoyin.marketviewer

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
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
        ?: throw AssertionError("Missing $selector in ${device.currentPackageName}")

    private fun settle() {
        device.waitForIdle()
        SystemClock.sleep(400)
    }

    private fun screenshot(name: String) {
        settle()
        val image = instrumentation.uiAutomation.takeScreenshot()
        File(app.filesDir, "$name.png").outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        image.recycle()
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

    @Test fun appScreens() {
        app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        node(By.desc("More"))
        screenshot("app-list-dark")
        node(By.desc("Search")).click()
        node(By.text("SUGGESTED TICKERS"))
        val input = node(By.clazz("android.widget.EditText"))
        input.click()
        input.text = "NVDA"
        node(By.text("YAHOO FINANCE RESULTS"))
        node(By.text("NVIDIA Corporation"))
        screenshot("app-search-dark")
        node(By.text("Cancel")).click()
        node(By.text("Business News")).click()
        node(By.text(runBlocking { app.store.state.first().snapshot.news.first().title }))
        screenshot("app-news-dark")
        device.pressBack()
        node(By.desc("More")).click()
        node(By.text("Settings")).click()
        node(By.text("REFRESH INTERVAL"))
        screenshot("app-settings-dark")
        // Select the actual Settings option. Scroll only when the display is too short.
        if (!device.hasObject(By.text("Light"))) device.swipe(450, 1800, 450, 850, 20)
        node(By.text("Light")).click()
        device.swipe(450, 750, 450, 1800, 20)
        screenshot("app-settings-light")
        node(By.desc("Back")).click()
        node(By.desc("More"))
        screenshot("app-list-light")
    }

    @Test fun launcherWidgets() {
        val manager = AppWidgetManager.getInstance(app)
        val launcher = "com.google.android.apps.nexuslauncher"
        device.pressHome()
        node(By.pkg(launcher).depth(0))
        Log.i("CaptureMarket","Launcher $launcher; display ${device.displayWidth} x ${device.displayHeight}")
        for ((index, size) in listOf("2x2","2x4","4x4").withIndex()) {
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
            device.pressHome()
            node(By.pkg(launcher).depth(0))
            val listSelector = By.res(pkg, "ticker_list")
            for (page in 0 until 3) {
                if (device.wait(Until.hasObject(listSelector), 1500)) break
                device.swipe(device.displayWidth * 9 / 10, device.displayHeight / 2,
                    device.displayWidth / 10, device.displayHeight / 2, 20)
                settle()
            }
            node(listSelector)
            node(By.text("VOO"))
            settle()
            val ids = manager.getAppWidgetIds(ComponentName(app, StockWidget.providers[index]))
            assertTrue(ids.isNotEmpty())
            Log.i("CaptureMarket","$size host=$launcher options=" + manager.getAppWidgetOptions(ids.last()).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) +
                "dp width, list bounds=" + node(listSelector).visibleBounds)
            for (value in listOf(Theme.Dark, Theme.Light)) {
                theme(value)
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
                screenshot(name)
                if ((size == "4x4" && value == Theme.Dark) || (size == "2x4" && value == Theme.Light)) {
                    val before = symbols()
                    swipe(true)
                    // Finish at the end of the native list so the captured rows are fully visible.
                    repeat(3) { if (!symbols().contains("TSLA")) swipe(true) }
                    swipe(true)
                    val after = symbols()
                    Log.i("CaptureMarket", "$name swipe $before -> $after")
                    assertNotEquals("Widget did not scroll", before, after)
                    screenshot("$name-scrolled")
                }
            }
        }
    }
}
