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

    @Test fun exactSizesRejectShorterGuessesAtTheSameWidth() {
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,132)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,200)
            putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES,
                arrayListOf(SizeF(132f,240f),SizeF(152f,140f),SizeF(0f,0f)))
        }
        val landscape = Cell(152,140,WidgetSize.Small)
        val keys = listOf(SizeF(132f,240f), SizeF(152f,140f))
        assertEquals(keys, options.sizeKeys(Cell(132,200,WidgetSize.Small),landscape))
        assertEquals(keys + SizeF(132f,260f), options.sizeKeys(Cell(132,260,WidgetSize.Small),landscape))
    }

    @Test fun smallPortraitHostsUseMaxHeightAndKeepOversizedViewportsBounded() {
        val activity = ui.activity
        val app = activity.application
        val manager = AppWidgetManager.getInstance(app)
        val host = AppWidgetHost(activity, 642)
        val device = androidx.test.uiautomator.UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.executeShellCommand("appwidget grantbind --package ${app.packageName}")
        host.startListening()
        try {
            for ((w,h,actual) in listOf(Triple(132,240,240),Triple(168,260,260),Triple(168,260,360))) {
                val id = host.allocateAppWidgetId()
                val options = Bundle().apply {
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,w)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,w + 28)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,140)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,h)
                }
                assertTrue(manager.bindAppWidgetIdIfAllowed(id,ComponentName(app,SmallWidget::class.java),options))
                val density = app.resources.displayMetrics.density
                val card = ui.runOnUiThread {
                    host.createView(activity,id,manager.getAppWidgetInfo(id)).also {
                        it.setPadding(0,0,0,0)
                        activity.addContentView(it,FrameLayout.LayoutParams((w*density).roundToInt(),(actual*density).roundToInt()))
                    }
                }
                ui.waitUntil(15_000) {
                    ui.runOnUiThread {
                        val list = card.findViewById<ListView>(R.id.ticker_list)
                        list?.childCount == 5 && list.getChildAt(4).bottom == list.height &&
                            list.getChildAt(0).findViewById<TextView>(R.id.symbol)?.text?.toString() == "VOO"
                    }
                }
                ui.runOnUiThread {
                    assertEquals((h*density).roundToInt(),card.findViewById<android.view.View>(R.id.card).height)
                    (card.parent as android.view.ViewGroup).removeView(card)
                }
                host.deleteAppWidgetId(id)
            }
        } finally {
            host.stopListening()
            host.deleteHost()
            device.executeShellCommand("appwidget revokebind --package ${app.packageName}")
        }
    }

    @Test fun smallWidgetScrollFitsPageOneExactly() {
        val activity = ui.activity
        val app = activity.application as FixtureApplication
        val before = runBlocking { app.store.state.first() }
        val manager = AppWidgetManager.getInstance(app)
        val host = AppWidgetHost(activity, 643)
        val device = androidx.test.uiautomator.UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        device.executeShellCommand("appwidget grantbind --package ${app.packageName}")
        host.startListening()
        try {
            runBlocking { app.store.editList { defaults } }
            for ((w, h) in listOf(168 to 162, 257 to 217, 272 to 234)) {
                val id = host.allocateAppWidgetId()
                val options = Bundle().apply {
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
                    putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(SizeF(w.toFloat(), h.toFloat())))
                }
                assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, SmallWidget::class.java), options))
                val density = app.resources.displayMetrics.density
                val card = ui.runOnUiThread {
                    host.createView(activity, id, manager.getAppWidgetInfo(id)).also {
                        it.setPadding(0, 0, 0, 0)
                        activity.addContentView(it, FrameLayout.LayoutParams((w * density).roundToInt(), (h * density).roundToInt()))
                    }
                }
                ui.waitUntil(15_000) {
                    ui.runOnUiThread {
                        val list = card.findViewById<ListView>(R.id.ticker_list)
                        list != null && list.count == defaults.size && list.childCount >= 5
                    }
                }
                ui.runOnUiThread {
                    val list = card.findViewById<ListView>(R.id.ticker_list)
                    list.setSelection(0)
                    assertTrue("$w x $h bottom", kotlin.math.abs((list.height - list.paddingBottom) - list.getChildAt(4).bottom) <= 1)
                    assertTrue("$w x $h should scroll with 11 tickers", list.canScrollVertically(1))
                    (card.parent as android.view.ViewGroup).removeView(card)
                }
                host.deleteAppWidgetId(id)
            }
            // With 5 tickers, page 1 fits with no scrolling needed.
            runBlocking { app.store.editList { defaults.take(5) } }
            val id5 = host.allocateAppWidgetId()
            val opt5 = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 257)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 257)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 217)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 217)
                putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(SizeF(257f, 217f)))
            }
            assertTrue(manager.bindAppWidgetIdIfAllowed(id5, ComponentName(app, SmallWidget::class.java), opt5))
            val density = app.resources.displayMetrics.density
            val card5 = ui.runOnUiThread {
                host.createView(activity, id5, manager.getAppWidgetInfo(id5)).also {
                    it.setPadding(0, 0, 0, 0)
                    activity.addContentView(it, FrameLayout.LayoutParams((257 * density).roundToInt(), (217 * density).roundToInt()))
                }
            }
            ui.waitUntil(15_000) {
                ui.runOnUiThread {
                    val list = card5.findViewById<ListView>(R.id.ticker_list)
                    list != null && list.count == 5 && list.childCount == 5
                }
            }
            ui.runOnUiThread {
                val list = card5.findViewById<ListView>(R.id.ticker_list)
                assertFalse(list.canScrollVertically(1))
                assertFalse(list.canScrollVertically(-1))
                (card5.parent as android.view.ViewGroup).removeView(card5)
            }
            host.deleteAppWidgetId(id5)
        } finally {
            host.stopListening()
            host.deleteHost()
            device.executeShellCommand("appwidget revokebind --package ${app.packageName}")
            runBlocking { app.store.editList { before.tickers } }
        }
    }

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
