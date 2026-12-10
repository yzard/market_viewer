package info.zhuoyin.marketviewer

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.*
import org.junit.Test

// A real scheduled worker with a local quote source so HTTP variance does not affect the measurement.
@CaptureOnly
class AlarmTimingCapture {
    @Test fun scheduledTick() = runBlocking {
        val inst = InstrumentationRegistry.getInstrumentation()
        val app = inst.targetContext.applicationContext as FixtureApplication
        val device = UiDevice.getInstance(inst)
        val host = AppWidgetHost(app, 643)
        val original = app.store.state.first()
        val oldClock = app.clock
        val ticker = Ticker("NVDA","NVIDIA")
        val quote = Quote(100.0,99.0,listOf(99.0,100.0),0,venue = VenueInfo("NMS"))
        val expectedExact = InstrumentationRegistry.getArguments().getString("alarmAccess") == "allow"
        assertEquals(expectedExact,canUseExact(app))
        val out = File(app.filesDir,"round8-timing.tsv")
        val manager = AppWidgetManager.getInstance(app)
        try {
            app.clock = Clock.offset(Clock.systemUTC(), Duration.between(Instant.now(),Instant.parse("2026-12-07T17:00:00Z")))
            app.testSource = object : MarketData by app.yahoo {
                override suspend fun sessionQuotes(tickers: List<Ticker>,clock: Clock,liveOnly: Boolean) =
                    mapOf(ticker.symbol to quote.copy(fetched = clock.millis()))
            }
            app.store.changeSettings { it.copy(interval = Interval.Manual) }
            app.store.editList { listOf(ticker) }
            device.executeShellCommand("appwidget grantbind --package ${app.packageName}")
            assertTrue(manager.bindAppWidgetIdIfAllowed(host.allocateAppWidgetId(), ComponentName(app,SmallWidget::class.java),Bundle()))
            for (interval in listOf(Interval.One, Interval.Five)) {
                app.store.changeSettings { it.copy(interval = Interval.Manual) }
                val period = interval.minutes * 60_000L
                val attempted = app.clock.millis() - if (interval == Interval.Five) 280_000 else 0
                app.store.saveSnapshot { Snapshot(quotes = mapOf(ticker.symbol to quote.copy(fetched = attempted)), attempted = attempted) }
                app.store.changeSettings { it.copy(interval = interval) }
                val state = app.store.state.first()
                WidgetRefresh.configure(app,state)
                val dump = device.executeShellCommand("dumpsys alarm")
                val detail = dump.lineSequence().dropWhile { "tag=*walarm*:${WidgetRefresh.ALARM}" !in it }
                    .take(6).joinToString("\n")
                assertTrue(detail, "type=ELAPSED_WAKEUP" in detail)
                File(app.filesDir,"alarm-${expectedExact}-${interval.minutes}.txt").writeText(detail)
                val requested = attempted + period
                val refreshed = withTimeoutOrNull(150_000L) { app.store.state.first { it.snapshot.attempted > attempted } }
                val lag = refreshed?.let { (it.snapshot.attempted - requested).toString() }
                    ?: "greater than ${app.clock.millis() - requested}"
                out.appendText("${if (expectedExact) "exact" else "fallback"}\t${interval.minutes}\t$requested\t$lag\n")
            }
        } finally {
            host.deleteHost()
            device.executeShellCommand("appwidget revokebind --package ${app.packageName}")
            app.testSource = null
            app.clock = oldClock
            app.store.changeSettings { original.settings }
            app.store.editList { original.tickers }
            app.store.saveSnapshot { original.snapshot }
        }
        Unit
    }
}
