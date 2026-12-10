package info.zhuoyin.marketviewer

import android.animation.ValueAnimator
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import java.io.File
import java.time.Clock
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

// Run in a separate instrumentation process with the real Compose frame clock.
@CaptureOnly
class IdleRedrawTest {
    @Test fun idleFrames() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(inst)
        val app = inst.targetContext.applicationContext as FixtureApplication
        val ticker = Ticker("NVDA", "NVIDIA Corporation")
        app.useReplay("2026-12-07T03:56:10")
        val now = app.clock.instant()
        val quote = Quote(138.81, 140.0, listOf(139.0,138.81), now.toEpochMilli(),
            venue = VenueInfo("NMS"), marketTime = app.replay!!.marketTime,
            print = SessionPrint(Session.OVERNIGHT, 137.02, now.epochSecond - 130, "fixture"))
        app.testSource = object : MarketData by app.yahoo {
            override suspend fun symbolNews(symbol: String) = listOf(Article("Market update", "https://example.com/story", "Fixture", 0, null))
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) =
                mapOf(ticker.symbol to quote)
        }
        runBlocking {
            app.store.editList { listOf(ticker) }
            app.store.changeSettings { it.copy(theme = Theme.Dark, language = Language.English) }
            app.store.saveSnapshot { Snapshot(quotes = mapOf(ticker.symbol to quote), attempted = now.toEpochMilli()) }
        }
        assertTrue("Animator scale must be on for this regression test", ValueAnimator.areAnimatorsEnabled())
        ActivityScenario.launch(MainActivity::class.java).use {
            val deadline = SystemClock.elapsedRealtime() + 10_000
            while (app.pollStatus.value.success != now.toEpochMilli() && SystemClock.elapsedRealtime() < deadline)
                SystemClock.sleep(100)
            assertEquals(now.toEpochMilli(), app.pollStatus.value.success)
            val output = File(app.filesDir, "v019").apply { mkdirs() }
            val samples = File(output, "idle.tsv")
            samples.writeText("screen\tframes\telapsed_ms\n")
            fun measure(screen: String) {
                SystemClock.sleep(2000)
                val gfx = "dumpsys gfxinfo ${app.packageName}"
                device.executeShellCommand("$gfx reset")
                val start = SystemClock.elapsedRealtime()
                SystemClock.sleep(8000)
                val elapsed = SystemClock.elapsedRealtime() - start
                val info = device.executeShellCommand(gfx)
                val frames = Regex("""Total frames rendered:\s*(\d+)""").find(info)!!.groupValues[1].toInt()
                samples.appendText("$screen\t$frames\t$elapsed\n")
                assertTrue("Idle $screen rendered $frames frames in $elapsed ms", frames == 0)
            }
            measure("list")
            device.findObject(By.descStartsWith("NVDA,")).click()
            assertTrue(device.wait(androidx.test.uiautomator.Until.hasObject(By.desc("Back to Stocks")), 8000))
            measure("detail")
            val chart = requireNotNull(device.wait(androidx.test.uiautomator.Until.findObject(By.descStartsWith("Candlestick chart for NVDA")), 8000)) {
                "Missing DayChart canvas for post-scrub idle check"
            }
            val scrubX = chart.visibleBounds.left + chart.visibleBounds.width() / 2
            val scrubY = chart.visibleBounds.centerY()
            device.swipe(scrubX, scrubY, scrubX, scrubY, 130)
            measure("detail-after-scrub")
            fun reveal(text: String): androidx.test.uiautomator.UiObject2 {
                val selector = By.textContains(text)
                repeat(6) {
                    device.waitForIdle()
                    device.findObject(selector)?.let { return it }
                    device.swipe(device.displayWidth/2, device.displayHeight*3/4, device.displayWidth/2, device.displayHeight/3, 24)
                }
                val hierarchy = java.io.ByteArrayOutputStream().also { device.dumpWindowHierarchy(it) }.toString()
                throw AssertionError("Could not reveal $text. Visible labels: " +
                    Regex("text=\"([^\"]+)\"").findAll(hierarchy).map { it.groupValues[1] }.joinToString())
            }
            reveal("News")
            // Compose exposes virtual descendants. Traverse them to activate the disclosure
            // even when its text first enters the viewport during a fling.
            fun newsButton(node: android.view.accessibility.AccessibilityNodeInfo): android.view.accessibility.AccessibilityNodeInfo? {
                if (node.isClickable && node.stateDescription == "Collapsed") return node
                for (index in 0 until node.childCount) {
                    val child = node.getChild(index) ?: continue
                    newsButton(child)?.let { return it }
                }
                return null
            }
            val button = requireNotNull(newsButton(inst.uiAutomation.rootInActiveWindow)) { "Missing collapsed News action" }
            assertTrue("Expand the News disclosure", button.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
            reveal("Market update")
            measure("detail-expanded")
            device.pressBack()
            runBlocking { app.store.position(ticker.symbol) { Position(10.0,120.0,"2026-12-07") } }
            device.wait(androidx.test.uiautomator.Until.findObject(By.desc("More")),8000).click()
            device.wait(androidx.test.uiautomator.Until.findObject(By.text("P&L")),8000).click()
            assertTrue(device.wait(androidx.test.uiautomator.Until.hasObject(By.text("Total Value")),8000))
            device.wait(androidx.test.uiautomator.Until.findObject(By.descStartsWith("Symbol, not sorted")),8000).click()
            val header = device.wait(androidx.test.uiautomator.Until.findObject(By.descStartsWith("Symbol, sorted ascending")),8000)
            val y = header.visibleCenter.y
            repeat(4) { device.swipe(device.displayWidth * 9/10, y, device.displayWidth / 4, y, 16) }
            assertTrue(device.wait(androidx.test.uiautomator.Until.hasObject(By.descStartsWith("Since open %,")),8000))
            measure("pnl")
            device.pressBack()
            device.wait(androidx.test.uiautomator.Until.findObject(By.desc("More")), 8000).click()
            device.wait(androidx.test.uiautomator.Until.findObject(By.text("Edit Positions")), 8000).click()
            assertTrue(device.wait(androidx.test.uiautomator.Until.hasObject(By.text("Acquired")), 8000))
            measure("positions")
        }
    }
}
