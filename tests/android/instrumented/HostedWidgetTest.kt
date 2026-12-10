package info.zhuoyin.marketviewer

import android.appwidget.*
import android.content.ComponentName
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.util.SizeF
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.TextView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.roundToInt

class HostedWidgetTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun frameworkHostBindsServiceAndReceivesWatchlistEdits() {
        val activity = ui.activity
        val app = activity.application as FixtureApplication
        val manager = AppWidgetManager.getInstance(app)
        val host = AppWidgetHost(activity, 641)
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun permission(command: String) {
            val pipe = automation.executeShellCommand("appwidget $command --package ${app.packageName}")
            ParcelFileDescriptor.AutoCloseInputStream(pipe).use { it.readBytes() }
        }
        val before = runBlocking { app.store.state.first() }
        val clockBefore = app.clock
        val id = host.allocateAppWidgetId()
        try {
            permission("grantbind")
            val size = SizeF(268f, 140f)
            val options = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 268)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140)
                putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(size))
            }
            assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, MediumWidget::class.java), options))
            lateinit var card: AppWidgetHostView
            ui.runOnUiThread {
                host.startListening()
                card = host.createView(activity, id, manager.getAppWidgetInfo(id))
                val density = app.resources.displayMetrics.density
                activity.addContentView(card, FrameLayout.LayoutParams((268 * density).roundToInt(), (140 * density).roundToInt()))
            }
            fun firstSymbol(): String? = ui.runOnUiThread {
                card.findViewById<ListView>(R.id.ticker_list)?.getChildAt(0)?.findViewById<TextView>(R.id.symbol)?.text?.toString()
            }
            ui.waitUntil(15000) { firstSymbol() == "VOO" }
            assertEquals(before.tickers.size, ui.runOnUiThread { card.findViewById<ListView>(R.id.ticker_list).count })
            runBlocking {
                app.store.changeSettings { it.copy(theme = Theme.Dark, interval = Interval.Manual, invert = true) }
                app.store.move("QQQ", "VOO")
            }
            ui.waitUntil(15000) {
                ui.runOnUiThread {
                    val list = card.findViewById<ListView>(R.id.ticker_list)
                    val symbol = list?.getChildAt(0)?.findViewById<TextView>(R.id.symbol)
                    symbol?.text?.toString() == "QQQ" && symbol.currentTextColor == Palette(true).text
                }
            }
            val ticker = Ticker("TESTADD","Widget test")
            val requests = java.util.concurrent.CopyOnWriteArrayList<String>()
            val quote = Quote(87.65,84.0,listOf(84.0,86.0,87.65),app.clock.millis())
            app.testSource = object : MarketData by app.yahoo {
                override suspend fun sessionQuotes(tickers: List<Ticker>,clock: java.time.Clock, liveOnly: Boolean): Map<String,Quote> {
                    requests.addAll(tickers.map { it.symbol })
                    return mapOf(ticker.symbol to quote)
                }
                override suspend fun quote(ticker: Ticker) = quote
            }
            repeat(2) {
                runBlocking {
                    app.store.editList { old -> old.filterNot { it.symbol == ticker.symbol } }
                    app.addOrRestore(ticker,0,if (it == 0) null else quote,false).join()
                }
                ui.waitUntil(15_000) {
                    ui.runOnUiThread {
                        val row = card.findViewById<ListView>(R.id.ticker_list)?.getChildAt(0)
                        row?.findViewById<TextView>(R.id.symbol)?.text?.toString() == ticker.symbol &&
                            row.findViewById<TextView>(R.id.price)?.text == "87.65"
                    }
                }
            }
            assertTrue(requests.count { it == ticker.symbol } >= 2)
            // The suite runs offline, so network-constrained work remains observable.
            app.clock = java.time.Clock.fixed(java.time.Instant.parse("2027-01-04T16:00:00Z"),eastern)
            val device = androidx.test.uiautomator.UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
            val work = androidx.work.WorkManager.getInstance(app)
            fun wake() {
                device.sleep()
                device.wakeUp()
                device.executeShellCommand("wm dismiss-keyguard")
            }
            wake()
            ui.waitUntil(10000) { work.getWorkInfosForUniqueWork("widget-screen-on").get().isNotEmpty() }
            val first = work.getWorkInfosForUniqueWork("widget-screen-on").get().single().id
            wake()
            device.waitForIdle()
            assertEquals(first,work.getWorkInfosForUniqueWork("widget-screen-on").get().single().id)
        } finally {
            app.clock = clockBefore
            app.testSource = null
            host.stopListening()
            host.deleteHost()
            permission("revokebind")
            runBlocking {
                app.store.changeSettings { before.settings }
                app.store.editList { before.tickers }
            }
        }
    }
}
