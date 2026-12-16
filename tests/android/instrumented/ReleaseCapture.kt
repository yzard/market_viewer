package info.zhuoyin.marketviewer

import android.appwidget.*
import android.content.ComponentName
import android.graphics.*
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.File
import java.time.*
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@CaptureOnly
class ReleaseCapture {
    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val device = UiDevice.getInstance(inst)
    private val out = File(app.filesDir,"v017").apply { mkdirs() }
    private val nvda = defaults.first { it.symbol == "NVDA" }
    private fun settings(theme: Theme, language: Language) = runBlocking {
        app.store.changeSettings { it.copy(theme = theme,language = language) }
    }
    private fun fixture() {
        app.useReplay("2026-12-06T22:48")
        val now = app.clock.instant()
        val names = listOf(nvda) + defaults.filter { it.symbol != "NVDA" }
        val fake = names.filter { it.symbol != "SPCX" }.mapIndexed { i,t ->
            val price = if (i == 0) 138.81 else listOf(669.37,518.42,184.65,142.88,138.15,242.90,176.49,224.30,612.80,354.10)[i-1]
            t.symbol to Quote(price,price * 0.987,(1..40).map { price + kotlin.math.sin(it*.7)*2 },now.toEpochMilli(),
                venue = VenueInfo(if (t.symbol == "VOO") "PCX" else "NMS"),marketTime = app.replay!!.marketTime,
                print = SessionPrint(Session.OVERNIGHT,price*.9947,now.epochSecond,"Nasdaq last sale"),
                regularOpen = price*.998, regularHigh = price*1.02, regularLow = price*.992,regularVolume = 68040000,yearHigh = price*1.09,yearLow = price*.64)
        }.toMap()
        app.testSource = object : MarketData {
            override suspend fun history(symbol: String,range: ChartRange) = app.replay
            override suspend fun sessionQuotes(tickers: List<Ticker>,clock: Clock, liveOnly: Boolean) = fake.filterKeys { key -> tickers.any { it.symbol == key } }
            override suspend fun quote(ticker: Ticker) = fake[ticker.symbol]
            override suspend fun search(query: String) = listOf(nvda)
            override suspend fun news() = emptyList<Article>()
            override fun lastSales(ticker: Ticker,info: VenueInfo,schedule: MarketSchedule) = kotlinx.coroutines.flow.flowOf(
                (0..100).map { LastSale(schedule.window.start+it*60,138.0+kotlin.math.sin(it*.3)) })
            override suspend fun splits(symbol: String,from: LocalDate,zone: ZoneId,clock: Clock) = listOf(SplitEvent(symbol,"2024-06-10",10.0,1.0))
        }
        settings(Theme.Dark,Language.English)
        runBlocking {
            app.store.editList { names }
            app.store.select("NVDA")
            app.store.position("NVDA") { null }
            app.store.saveSnapshot { Snapshot(quotes=fake,attempted=now.toEpochMilli()) }
        }
    }
    private fun shot(name: String,bounds: Rect? = null) {
        ui.waitForIdle()
        captureReleaseFrame(inst,out,name,bounds)
    }
    private fun awaitText(text: String): SemanticsNodeInteraction {
        ui.waitUntil(8_000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().size == 1 }
        return ui.onNodeWithText(text)
    }
    private fun click(text: String) = awaitText(text).performScrollTo().performClick()
    private fun resize(w: Int,h: Int) {
        val d = app.resources.displayMetrics.density
        device.executeShellCommand("wm size ${(w*d).roundToInt()}x${(h*d).roundToInt()}")
        SystemClock.sleep(500)
    }
    @Test fun screens() {
        fixture()
        resize(393,852)
        try { ActivityScenario.launch(MainActivity::class.java).use {
            ui.onNodeWithContentDescription("More").performClick()
            ui.onNodeWithText("Settings").performClick()
            shot("settings-en-dark")
            click("Widget refresh interval")
            shot("settings-widget-interval-menu-en-dark")
            ui.onNodeWithText("1 hour").performClick()
            click("Language")
            ui.onNodeWithText("简体中文").performClick()
            awaitText("语言").performScrollTo()
            shot("settings-language-menu-zh-dark")
            ui.onNodeWithText("小组件刷新").performScrollTo()
            shot("settings-zh-dark")
            device.pressBack()
            ui.onNodeWithText("股市").assertIsDisplayed()
            shot("list-zh-dark")
            ui.onNodeWithContentDescription("NVDA,",substring=true).performClick()
            ui.onNodeWithTag("detailToolbar_NVDA").assertIsDisplayed()
            ui.onNodeWithText("自选股").assertDoesNotExist()
            shot("detail-zh-dark")
            settings(Theme.Dark,Language.English)
            click("Add position")
            ui.onNodeWithTag("positionShares").performTextInput("100")
            ui.onNodeWithTag("positionCost").performTextInput("118.4")
            device.pressBack()
            if (ui.onAllNodesWithTag("positionShares").fetchSemanticsNodes().isEmpty()) click("Add position")
            ui.onNodeWithTag("positionShares").performTextReplacement("100")
            ui.onNodeWithTag("positionCost").performTextReplacement("118.4")
            ui.onNodeWithText("Save Position").assertIsDisplayed()
            shot("position-entry-dark")
            ui.onNodeWithText("Save Position").performClick()
            fun card(name: String, label: String) { awaitText(label).performScrollTo(); shot(name) }
            card("detail-position-dark","Day P&L vs. cost (opened today)")
            settings(Theme.Light,Language.English)
            card("detail-position-light","Day P&L vs. cost (opened today)")
            settings(Theme.Dark,Language.Chinese)
            card("detail-position-zh-dark","当日购入，按成本计算当日盈亏")
            settings(Theme.Dark,Language.English)
            runBlocking { app.store.position("NVDA") { Position(10.0,1184.0,"2024-06-03") }; app.checkSplits() }
            card("split-adjusted-dark","Adjusted for 10-for-1 split on Jun 10, 2024")
            resize(1100,740)
            // Return to the top before taking the landscape acceptance image.
            ui.onNodeWithTag("detailHeader").performScrollTo()
            ui.onNodeWithTag("statsHeader").assertIsDisplayed()
            shot("two-pane-landscape-position-dark")
            ui.onNodeWithTag("attribution").performScrollTo()
            shot("landscape-footer-dark")
            resize(840,890)
            val x = (100*app.resources.displayMetrics.density).roundToInt()
            device.swipe(x,device.displayHeight*2/3,x,device.displayHeight/4,32)
            shot("two-pane-header-solid-dark")
            resize(393,852)
            if (ui.onAllNodesWithContentDescription("Back to Stocks").fetchSemanticsNodes().isNotEmpty()) device.pressBack()
            ui.onNodeWithContentDescription("More").performClick()
            ui.onNodeWithText("Edit Watchlist").performClick()
            val remove = ui.onAllNodes(hasContentDescription("Remove ",substring=true)).onFirst()
            remove.performClick()
            ui.onNodeWithText("Undo").assertExists()
            shot("snackbar-undo-dark")
            ui.onNodeWithText("Undo").performClick()
        } } finally { device.executeShellCommand("wm size reset") }
    }

    @Test fun dropdowns() {
        fixture()
        settings(Theme.Dark, Language.System)
        runBlocking { app.store.changeSettings { it.copy(interval = Interval.Fifteen) } }
        resize(393, 852)
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNodeWithContentDescription("More").performClick()
                ui.onNodeWithText("Settings").performClick()
                ui.onNodeWithText("Language").assertIsDisplayed()
                shot("settings-dropdowns-dark")
                ui.onNodeWithText("Theme").performClick()
                ui.onNode(hasAnyAncestor(isPopup()) and hasText("Dark")).assertIsSelected()
                shot("settings-theme-menu-dark")
                ui.onNode(hasAnyAncestor(isPopup()) and hasText("Light")).performClick()
                ui.onNodeWithText("Light").assertIsDisplayed()
                shot("settings-dropdowns-light")
            }
        } finally { device.executeShellCommand("wm size reset") }
    }

    @Test fun overnightWidgets() = sessionWidgets(Session.OVERNIGHT, "2026-12-06T22:48")
    @Test fun regularWidgets() = sessionWidgets(Session.REGULAR, "2026-12-07T12:00")
    @Test fun preWidget() = sessionWidgets(Session.PRE_MARKET, "2026-12-07T08:15")
    @Test fun postWidget() = sessionWidgets(Session.AFTER_HOURS, "2026-12-07T17:15")

    private fun sessionWidgets(session: Session, at: String) {
        app.useReplay(at)
        val now = app.clock.instant()
        val prints = when (session) {
            Session.OVERNIGHT -> listOf(668.42, 517.10, null, 138.07)
            Session.PRE_MARKET -> listOf(670.15, 519.20, 185.10, 139.40)
            Session.AFTER_HOURS -> listOf(670.58, 517.85, 185.22, 138.45)
            else -> emptyList()
        }
        val quotes = previewMarketState().snapshot.quotes.toMutableMap()
        val nvdaQuote = quotes.getValue("NVDA")
        quotes["NVDA"] = nvdaQuote.copy(price = 138.81, previous = 150.57,
            closes = nvdaQuote.closes.map { it?.minus(4.07) })
        for ((index, ticker) in defaults.withIndex()) {
            val quote = quotes[ticker.symbol] ?: continue
            quotes[ticker.symbol] = quote.copy(fetched = now.toEpochMilli(), marketTime = app.replay!!.marketTime,
                venue = VenueInfo(if (ticker.symbol == "VOO") "PCX" else "NMS"),
                print = prints.getOrNull(index)?.let { SessionPrint(session, it, now.epochSecond, "fixture") })
        }
        app.testSource = object : MarketData by app.yahoo {
            override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) =
                quotes.filterKeys { symbol -> tickers.any { it.symbol == symbol } }
            override suspend fun quote(ticker: Ticker) = quotes[ticker.symbol]
        }
        runBlocking {
            app.store.editList { defaults }
            app.store.saveSnapshot { Snapshot(quotes = quotes, attempted = now.toEpochMilli()) }
        }
        val sizes = when (session) {
            Session.PRE_MARKET -> listOf(WidgetSize.Small)
            Session.AFTER_HOURS -> listOf(WidgetSize.Medium)
            else -> listOf(WidgetSize.Small, WidgetSize.Medium)
        }
        val themes = if (session == Session.OVERNIGHT) listOf(Theme.Dark, Theme.Light) else listOf(Theme.Dark)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            device.executeShellCommand("appwidget grantbind --package ${app.packageName}")
            val manager = AppWidgetManager.getInstance(app)
            val host = AppWidgetHost(app,816)
            try {
                for (size in sizes) for (theme in themes) {
                    settings(theme, Language.English)
                    val w = if (size == WidgetSize.Small) 168 else 336
                    val h = if (size == WidgetSize.Large) 346 else 162
                    val id = host.allocateAppWidgetId()
                    val opts = Bundle().apply {
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,w); putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,h)
                        putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES,arrayListOf(SizeF(w.toFloat(),h.toFloat())))
                    }
                    assertTrue(manager.bindAppWidgetIdIfAllowed(id,ComponentName(app,StockWidget.providers[size.ordinal]),opts))
                    lateinit var card: AppWidgetHostView
                    scenario.onActivity { activity ->
                        host.startListening()
                        card = host.createView(activity,id,manager.getAppWidgetInfo(id))
                        val d = activity.resources.displayMetrics.density
                        val backdrop = FrameLayout(activity).apply { setBackgroundColor(android.graphics.Color.rgb(49,54,63)) }
                        activity.addContentView(backdrop,FrameLayout.LayoutParams(-1,-1))
                        val insets = AppWidgetHostView.getDefaultPaddingForWidget(activity,ComponentName(app,StockWidget.providers[size.ordinal]),null)
                        backdrop.addView(card,FrameLayout.LayoutParams((w*d).roundToInt()+insets.left+insets.right,
                            (h*d).roundToInt()+insets.top+insets.bottom,Gravity.CENTER))
                    }
                    runBlocking { StockWidget.updateAll(app,app.store.state.first()) }
                    var stableSince = 0L
                    ui.waitUntil(20_000) {
                        ui.runOnUiThread {
                            val frame = card.findViewById<View>(R.id.card) ?: return@runOnUiThread false
                            val list = frame.findViewById<ListView>(R.id.ticker_list)
                            val d = frame.resources.displayMetrics.density
                            val dx = (w*d).roundToInt() - frame.width
                            val dy = (h*d).roundToInt() - frame.height
                            if (frame.width > 0 && (dx != 0 || dy != 0)) {
                                card.layoutParams = card.layoutParams.apply { width += dx; height += dy }
                            }
                            val ready = dx == 0 && dy == 0 && list.childCount == Cell(w,h,size).visibleRows(session != Session.REGULAR) &&
                                list.getChildAt(0)?.findViewById<TextView>(R.id.symbol)?.text?.toString() == "VOO" &&
                                list.getChildAt(2)?.findViewById<TextView>(R.id.symbol)?.text?.toString() == "IBKR" &&
                                list.getChildAt(list.childCount - 1).bottom == list.height
                            if (!ready) stableSince = 0L
                            else if (stableSince == 0L) stableSince = SystemClock.elapsedRealtime()
                            ready && SystemClock.elapsedRealtime() - stableSince >= 800
                        }
                    }
                    val bounds = ui.runOnUiThread {
                        val frame = card.findViewById<View>(R.id.card)
                        val list = frame.findViewById<ListView>(R.id.ticker_list)
                        val at = IntArray(2)
                        frame.getLocationOnScreen(at)
                        val density = frame.resources.displayMetrics.density
                        val radius = frame.resources.getDimension(android.R.dimen.system_app_widget_background_radius) / density
                        for (i in 0 until list.childCount) {
                            val row = list.getChildAt(i)
                            val subtitle = row.findViewById<TextView>(R.id.session_quote)
                            val expected = prints.getOrNull(i)
                            if (expected == null) assertEquals("", subtitle.text.toString()) else {
                                assertEquals(View.VISIBLE, subtitle.visibility)
                                assertTrue(subtitle.text.contains(formatPrice(expected)))
                            }
                            for (id in listOf(R.id.symbol, R.id.company, R.id.price, R.id.change)) {
                                val view = row.findViewById<TextView>(id)
                                if (view.visibility == View.VISIBLE) {
                                    assertEquals(view.text.toString(), 0, view.layout.getEllipsisCount(0))
                                    assertTrue(view.text.toString(), view.height >= view.layout.height)
                                }
                            }
                        }
                        File(out,"widgets.tsv").appendText("$size\t$session\t$theme\t$density\t$radius\t${list.height}\t" +
                            (0 until list.childCount).joinToString(",") { index ->
                                val row = list.getChildAt(index)
                                "${row.top}..${row.bottom}:${row.findViewById<View>(R.id.columns).height}"
                            } + "\n")
                        Rect(at[0],at[1],at[0]+frame.width,at[1]+frame.height)
                    }
                    val label = if (size == WidgetSize.Small) "2x2" else "2x4"
                    val period = when (session) {
                        Session.PRE_MARKET -> "pre"
                        Session.AFTER_HOURS -> "post"
                        else -> session.name.lowercase()
                    }
                    shot("widget-$label-$period-${theme.name.lowercase()}", bounds)
                    if (session == Session.OVERNIGHT && size == WidgetSize.Small && theme == Theme.Dark) {
                        ui.runOnUiThread {
                            val frame = card.findViewById<View>(R.id.card)
                            frame.outlineProvider = object : android.view.ViewOutlineProvider() {
                                override fun getOutline(view: View, outline: Outline) {
                                    outline.setRoundRect(0, 0, view.width, view.height, 28 * view.resources.displayMetrics.density)
                                }
                            }
                            frame.clipToOutline = true
                            frame.invalidateOutline()
                            frame.findViewById<ListView>(R.id.ticker_list).setSelection(1)
                        }
                        ui.waitUntil(5_000) { ui.runOnUiThread {
                            card.findViewById<ListView>(R.id.ticker_list).getChildAt(3)
                                ?.findViewById<TextView>(R.id.symbol)?.text?.toString() == "SPCX"
                        } }
                        shot("widget-2x2-corners-dark", bounds)
                    }
                    scenario.onActivity { val backdrop = card.parent as FrameLayout; (backdrop.parent as android.view.ViewGroup).removeView(backdrop) }
                    host.deleteAppWidgetId(id)
                }
            } finally { host.stopListening(); host.deleteHost();device.executeShellCommand("appwidget revokebind --package ${app.packageName}") }
        }
    }

}

internal fun captureReleaseFrame(inst: android.app.Instrumentation,out: File,name: String,bounds: Rect? = null, maxWidth: Int = if (bounds == null) 720 else 760) {
        SystemClock.sleep(300)
        val screen = inst.uiAutomation.takeScreenshot()
        val image = bounds?.let { Bitmap.createBitmap(screen,it.left,it.top,it.width(),it.height()) } ?: screen
        val width = minOf(image.width,maxWidth)
        val small = Bitmap.createScaledBitmap(image,width,(width.toDouble()*image.height/image.width).roundToInt(),true)
        File(out,"$name.png").outputStream().use { small.compress(Bitmap.CompressFormat.PNG,100,it) }
        File(out,"times.tsv").appendText("$name\t${Instant.now().atZone(eastern)}\n")
        listOf(screen,image,small).distinct().forEach { it.recycle() }
    }

internal fun captureZoom(inst: android.app.Instrumentation, out: File, name: String, bounds: Rect, factor: Int = 3) {
        SystemClock.sleep(300)
        val screen = inst.uiAutomation.takeScreenshot()
        val left = bounds.left.coerceIn(0, screen.width - 1)
        val top = bounds.top.coerceIn(0, screen.height - 1)
        val right = bounds.right.coerceIn(left + 1, screen.width)
        val bottom = bounds.bottom.coerceIn(top + 1, screen.height)
        val crop = Bitmap.createBitmap(screen, left, top, right - left, bottom - top)
        val zoomed = Bitmap.createScaledBitmap(crop, crop.width * factor, crop.height * factor, false)
        File(out, "$name.png").outputStream().use { zoomed.compress(Bitmap.CompressFormat.PNG, 100, it) }
        File(out, "times.tsv").appendText("$name\t${Instant.now().atZone(eastern)}\n")
        listOf(screen, crop, zoomed).distinct().forEach { it.recycle() }
    }

@CaptureOnly
class LiveObservationCapture {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val out = File(app.filesDir,"v017").apply { mkdirs() }
    @Test fun liveObservation() {
        val symbols = defaults.filter { it.symbol in setOf("NVDA","QQQ","VOO") }
        runBlocking { app.store.changeSettings { it.copy(theme = Theme.Dark,language = Language.English) } }
        app.clock = Clock.systemUTC()
        app.testSource = Yahoo()
        runBlocking {
            app.store.editList { symbols }; app.store.saveSnapshot { Snapshot() }
            symbols.forEach { t -> app.store.position(t.symbol) { null } }
        }
        val rows = File(out,"live.tsv")
        rows.writeText("Observed ET\tSymbol\tRegular\tSession\tLast price\tProvider time ET\n")
        ActivityScenario.launch(MainActivity::class.java).use {
            var first: Map<String,Pair<Long?,Double>>? = null
            var second = false
            for (sample in 0 until 30) {
                if (sample >= 15 && second) break
                SystemClock.sleep(12_000)
                val state = runBlocking { app.screenState.first() }
                val current = mutableMapOf<String,Pair<Long?,Double>>()
                val now = Instant.now().atZone(eastern)
                for (ticker in symbols) {
                    val quote = state.snapshot.quotes[ticker.symbol] ?: continue
                    val print = quote.activePrint(marketSchedule(ticker,quote.venue,app.clock))
                    val sign = (print?.time ?: quote.marketTime) to (print?.price ?: quote.price)
                    current[ticker.symbol] = sign
                    rows.appendText("$now\t${ticker.symbol}\t${quote.price}\t${print?.session ?: "regular"}\t${sign.second}\t${sign.first?.let { stamp -> Instant.ofEpochSecond(stamp).atZone(eastern) }}\n")
                }
                if (first == null && current.size >= 2) { captureReleaseFrame(inst,out,"realtime-1-dark"); first = current }
                else if (!second && first != null && current.any { (symbol,q) -> first!![symbol]?.let { it != q } == true }) {
                    captureReleaseFrame(inst,out,"realtime-2-dark"); second = true
                }
            }
        }
    }
}
