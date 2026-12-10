package info.zhuoyin.marketviewer

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import android.view.View
import android.widget.ListView
import android.widget.TextView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

class WidgetPreviewTest {
    @get:Rule val ui = createAndroidComposeRule<WidgetPreviewActivity>()

    @Test fun unavailableFixtureUsesTheRightTreatmentAtEachWidgetWidth() {
        val ticker = Ticker(UNLISTED, "Unavailable test symbol")
        val data = MarketState(tickers = listOf(ticker))
        for (cell in listOf(Cell(132,140,WidgetSize.Small), Cell(172,224,WidgetSize.Small),
                Cell(360,224,WidgetSize.Medium), Cell(360,464,WidgetSize.Large))) {
            ui.runOnUiThread {
                val parent = android.widget.FrameLayout(ui.activity)
                val row = WidgetRowSet(ui.activity, cell, data, true).row(0).apply(ui.activity,parent)
                val subtitle = row.findViewById<TextView>(R.id.company)
                assertEquals(if (cell.header) View.VISIBLE else View.GONE, subtitle.visibility)
                assertEquals(if (cell.header) ticker.name else "", subtitle.text.toString())
                assertEquals("—", row.findViewById<TextView>(R.id.price).text)
                val badge = row.findViewById<TextView>(R.id.change)
                assertEquals(if (cell.compact) "—" else "N/A", badge.text)
                assertEquals(cell.tier != 0, badge.background != null)
                val card = StockWidget.frame(ui.activity,null,cell,data,true).apply(ui.activity,parent)
                assertEquals(View.GONE,card.findViewById<View>(R.id.short_indicator).visibility)
                assertEquals(View.GONE,card.findViewById<View>(R.id.tall_indicator).visibility)
            }
        }
    }

    @Test fun denseRowsFitReferenceAndCoverCellsAtMdpiAndXxhdpi() {
        val app = ui.activity.application as FixtureApplication
        val before = app.clock
        val preview = previewMarketState()
        val measures = mutableListOf<String>()
        try {
            for (extended in listOf(false, true)) {
                val hour = if (extended) "22:00" else "12:00"
                val instant = java.time.LocalDateTime.parse("2026-12-07T$hour").atZone(eastern).toInstant()
                app.clock = java.time.Clock.fixed(instant, eastern)
                val quotes = preview.snapshot.quotes.mapValues { (symbol, quote) ->
                    quote.copy(venue = VenueInfo("NMS"), print = if (symbol == "IBKR") null else SessionPrint(Session.OVERNIGHT,
                        if (symbol == "QQQ") 9.87 else quote.price * .995, instant.epochSecond, "fixture"))
                }
                val state = preview.copy(snapshot = Snapshot(quotes = quotes))
                for (dpi in listOf(160, 480)) ui.runOnUiThread {
                    val config = android.content.res.Configuration(app.resources.configuration).apply { densityDpi = dpi }
                    val context = app.createConfigurationContext(config)
                    val parent = android.widget.FrameLayout(context)
                    for (cell in listOf(Cell(168,162,WidgetSize.Small), Cell(336,162,WidgetSize.Medium),
                            Cell(336,346,WidgetSize.Large), Cell(132,140,WidgetSize.Small),
                            Cell(268,140,WidgetSize.Medium), Cell(268,292,WidgetSize.Large), Cell(196,156,WidgetSize.Small), Cell(396,320,WidgetSize.Large),
                            Cell(152,180,WidgetSize.Small), Cell(168,200,WidgetSize.Small), Cell(132,200,WidgetSize.Small),
                            Cell(132,240,WidgetSize.Small), Cell(152,240,WidgetSize.Small), Cell(168,260,WidgetSize.Small),
                            Cell(196,300,WidgetSize.Small), Cell(220,360,WidgetSize.Small),
                            Cell(257,217,WidgetSize.Small), Cell(272,234,WidgetSize.Small))) {
                        val card = StockWidget.frame(context, null, cell, state, true).apply(context, parent)
                        fun exact(px: Int) = View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY)
                        card.measure(exact(cell.width * dpi / 160), exact(cell.height * dpi / 160))
                        card.layout(0, 0, card.measuredWidth, card.measuredHeight)
                        val list = card.findViewById<ListView>(R.id.ticker_list)
                        var lastWholeBottom = 0
                        var used = 0
                        var count = 0
                        val heights = mutableSetOf<Int>()
                        val rows = WidgetRowSet(context, cell, state, true)
                        val chartEdges = mutableSetOf<Int>()
                        val sessionEdges = mutableSetOf<Int>()
                        for (index in state.tickers.indices) {
                            val row = rows.row(index).apply(context, list)
                            row.measure(exact(list.width), View.MeasureSpec.UNSPECIFIED)
                            row.layout(0, 0, list.width, row.measuredHeight)
                            used += row.height
                            if (used <= list.height) {
                                heights += row.height
                                lastWholeBottom = used
                                count++
                            }
                            val symbol = row.findViewById<TextView>(R.id.symbol)
                            if (cell.width == 220 && cell.height == 360) assertTrue(symbol.textSize * 160 / dpi >= 14f)
                            val session = row.findViewById<TextView>(R.id.session_quote)
                            val company = row.findViewById<TextView>(R.id.company)
                            assertEquals(if (cell.header) View.VISIBLE else View.GONE, company.visibility)
                            val chart = row.findViewById<View>(R.id.chart)
                            fun leftInRow(view: View): Int {
                                var x = view.left
                                var parentView = view.parent as View
                                while (parentView != row) {
                                    x += parentView.left
                                    parentView = parentView.parent as View
                                }
                                return x
                            }
                            val message = "$cell dpi=$dpi ticker=${symbol.text}"
                            assertEquals(message, View.VISIBLE, chart.visibility)
                            assertTrue(message, chart.width > 0 && chart.height > 0)
                            chartEdges += leftInRow(chart)
                            val column = row.findViewById<View>(R.id.session_col)
                            val icon = row.findViewById<View>(R.id.session_icon)
                            assertEquals(message, if (extended) View.VISIBLE else View.GONE, column.visibility)
                            if (extended) {
                                val right = leftInRow(column) + column.width
                                assertTrue(message, right <= leftInRow(chart))
                                assertTrue(message, column.width > 0 && column.left >= symbol.right)
                                sessionEdges += right
                                val print = quotes[state.tickers[index].symbol]?.print
                                assertEquals(message, if (print == null) View.GONE else View.VISIBLE, icon.visibility)
                                if (print == null) assertEquals("", session.text.toString())
                                else {
                                    assertEquals(right, leftInRow(session) + session.width)
                                    assertTrue(icon.width > 0 && icon.right <= session.left)
                                    assertTrue(message, session.text.contains(formatPrice(print.price)))
                                    assertEquals(message, (session.width - session.paddingLeft).toFloat(),
                                        session.layout.getLineRight(0), 1f)
                                }
                            }
                            for (id in listOf(R.id.symbol, R.id.session_quote, R.id.company, R.id.price, R.id.change)) {
                                val text = row.findViewById<TextView>(id)
                                if (text.layout == null) continue
                                assertTrue("Text clipped: ${text.text}", text.height >= text.layout.height)
                                if (id != R.id.company) assertEquals("$message clipped ${text.text}", 0, text.layout.getEllipsisCount(0))
                            }
                        }
                        assertEquals("Last whole row in $cell at $dpi dpi", list.height, lastWholeBottom)
                        if (cell.size == WidgetSize.Small && cell.height >= 200) {
                            assertEquals(5, count)
                            assertTrue(heights.max() - heights.min() <= 1)
                            assertTrue(card.findViewById<View>(R.id.content).let { it.paddingBottom + it.paddingTop } <= 23 * dpi / 160)
                        }
                        if (cell.size == WidgetSize.Small) {
                            assertEquals(View.GONE, card.findViewById<View>(R.id.caption_bar).visibility)
                            assertEquals(0, list.footerViewsCount)
                        }
                        if (extended && (cell.width == 257 && cell.height == 217 || cell.width == 272 && cell.height == 234)) {
                            var minGapDp = Float.MAX_VALUE
                            var symSp = 0f
                            for (idx in state.tickers.indices) {
                                if (quotes[state.tickers[idx].symbol]?.print == null) continue
                                val r = rows.row(idx).apply(context, list)
                                r.measure(exact(list.width), View.MeasureSpec.UNSPECIFIED)
                                r.layout(0, 0, list.width, r.measuredHeight)
                                val sym = r.findViewById<TextView>(R.id.symbol)
                                val iconR = r.findViewById<View>(R.id.session_icon)
                                fun leftR(v: View): Int {
                                    var x = v.left; var p = v.parent as View
                                    while (p != r) { x += p.left; p = p.parent as View }; return x
                                }
                                val g = (leftR(iconR) - (leftR(sym) + sym.paint.measureText(sym.text.toString()))) * 160f / dpi
                                minGapDp = minOf(minGapDp, g)
                                symSp = sym.textSize * 160f / dpi
                            }
                            assertTrue("$cell dpi=$dpi minGap=$minGapDp", minGapDp <= 6.5f)
                            assertTrue("$cell dpi=$dpi sym=$symSp", symSp >= 15f)
                        }
                        assertEquals(1, chartEdges.size)
                        assertEquals(if (extended) 1 else 0, sessionEdges.size)
                        measures += "$dpi $extended $cell $heights $count"
                        assertEquals(measures.last(), cell.copy(radius = if (android.os.Build.VERSION.SDK_INT >= 31) (context.resources.getDimension(android.R.dimen.system_app_widget_background_radius)/context.resources.displayMetrics.density).coerceIn(16f,32f) else 24f).visibleRows(extended), count)
                    }
                }
            }
            InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let {
                File(it, "dense-rows.txt").writeText(measures.joinToString("\n"))
            }
        } finally { app.clock = before }
    }

    @Test fun minimumLauncherWidthKeepsWideSessionPricesUnderTheSparkline() {
        val app = ui.activity.application as FixtureApplication
        val before = app.clock
        try {
            val instant = java.time.LocalDateTime.parse("2026-12-07T22:00").atZone(eastern).toInstant()
            app.clock = java.time.Clock.fixed(instant, eastern)
            val tickers = listOf(Ticker("AMZN", ""), Ticker("X", ""))
            val regular = Quote(12345.67, 12000.0, emptyList(), instant.toEpochMilli(), venue = VenueInfo("NMS"))
            val print = SessionPrint(Session.OVERNIGHT, 12345.89, instant.epochSecond, "fixture")
            val state = MarketState(tickers = tickers, snapshot = Snapshot(quotes = mapOf(
                "AMZN" to regular.copy(print = print), "X" to regular)))
            ui.runOnUiThread {
                val cell = Cell(110, 140, WidgetSize.Small)
                val rows = WidgetRowSet(app, cell, state, true)
                val parent = android.widget.FrameLayout(app)
                val card = StockWidget.frame(app, null, cell, state, true).apply(app, parent)
                val density = app.resources.displayMetrics.density
                fun exact(px: Int) = View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY)
                card.measure(exact(Math.round(110 * density)), exact(Math.round(140 * density)))
                card.layout(0, 0, card.measuredWidth, card.measuredHeight)
                val list = card.findViewById<ListView>(R.id.ticker_list)
                val chartLocations = mutableSetOf<Int>()
                for (i in tickers.indices) {
                    val row = rows.row(i).apply(app, list)
                    row.measure(exact(list.width), View.MeasureSpec.UNSPECIFIED)
                    row.layout(0, 0, list.width, row.measuredHeight)
                    val chart = row.findViewById<View>(R.id.chart)
                    val session = row.findViewById<TextView>(R.id.stacked_quote)
                    val stacked = row.findViewById<View>(R.id.stacked_row)
                    assertEquals(View.VISIBLE, stacked.visibility)
                    assertEquals(if (i == 0) View.VISIBLE else View.GONE, row.findViewById<View>(R.id.stacked_icon).visibility)
                    val topLine = chart.parent as View
                    assertTrue(chart.width > 0 && topLine.top + chart.bottom <= stacked.top)
                    chartLocations += (chart.parent as View).left + chart.left
                    assertEquals(if (i == 0) "12345.89" else "", session.text.toString())
                    assertTrue(session.layout.getLineWidth(0) <= session.width + 1)
                    assertEquals(0, row.findViewById<TextView>(R.id.price).layout.getEllipsisCount(0))
                    val symbol = row.findViewById<TextView>(R.id.symbol)
                    assertEquals("Stacked symbol ${symbol.text} at ${symbol.width}px", 0, symbol.layout.getEllipsisCount(0))
                }
                assertEquals(1, chartLocations.size)
            }
        } finally { app.clock = before }
    }

    @Test fun overnightFramesKeepTradeDateAndRegularCapsuleAcrossMidnight() {
        val app = ui.activity.application as FixtureApplication
        val before = app.clock
        fun time(at: String) = java.time.LocalDateTime.parse(at).atZone(eastern).toInstant()
        val tick = Ticker("NVDA","NVIDIA")
        val quote = Quote(138.81,150.57,emptyList(),time("2026-12-06T21:00").toEpochMilli(),
            venue = VenueInfo("NMS"),marketTime = time("2026-12-04T16:00").epochSecond,
            print = SessionPrint(Session.OVERNIGHT,138.07,time("2026-12-06T21:00").epochSecond,"Fixture"))
        val data = MarketState(tickers = listOf(tick),snapshot = Snapshot(quotes = mapOf("NVDA" to quote)))
        try {
            for (at in listOf("2026-12-06T21:00","2026-12-06T23:59","2026-12-07T00:00")) {
                app.clock = java.time.Clock.fixed(time(at),eastern)
                ui.runOnUiThread {
                    val parent = android.widget.FrameLayout(ui.activity)
                    for (size in WidgetSize.entries) {
                        val cell = Cell(if (size == WidgetSize.Small) 168 else 336,if (size == WidgetSize.Large) 346 else 162,size)
                        val card = StockWidget.frame(ui.activity,null,cell,data,true).apply(ui.activity,parent)
                        assertEquals("Dec 7",card.findViewById<TextView>(R.id.date).text.toString())
                        for (id in listOf(R.id.caption_bar, R.id.caption_rule, R.id.header)) {
                            assertEquals(if (cell.header) View.VISIBLE else View.GONE, card.findViewById<View>(id).visibility)
                        }
                        if (cell.header) {
                            assertEquals("Close · Fri Dec 4", card.findViewById<TextView>(R.id.caption_left).text.toString())
                            assertEquals("☾ Mon Dec 7 trading day", card.findViewById<TextView>(R.id.caption_right).text.toString())
                        }
                        val row = WidgetRowSet(ui.activity, cell, data, true).row(0).apply(ui.activity,parent)
                        assertEquals("-7.81%",row.findViewById<TextView>(R.id.change).text.toString())
                        assertEquals(if (size == WidgetSize.Small) "138.07" else "138.07 -0.53%",
                            row.findViewById<TextView>(R.id.session_quote).text.toString())
                    }
                }
            }
        } finally { app.clock = before }
    }

    @Test fun recycledRowsFollowTheCurrentSessionAndRestoreTheRegularLayout() {
        val app = ui.activity.application as FixtureApplication
        val originalClock = app.clock
        val ticker = Ticker("NVDA", "NVIDIA Corporation")
        try {
            val cells = listOf(Cell(168,162,WidgetSize.Small), Cell(132,140,WidgetSize.Small),
                Cell(336,162,WidgetSize.Medium), Cell(336,346,WidgetSize.Large))
            for (cell in cells) ui.runOnUiThread {
                var row: View? = null
                for ((at, session) in listOf("03:54" to Session.OVERNIGHT, "04:00:03" to Session.PRE_MARKET,
                        "04:00:36" to Session.PRE_MARKET, "12:00" to Session.REGULAR,
                        "17:30" to Session.AFTER_HOURS, "20:15" to Session.PAUSED)) {
                    val now = java.time.LocalDateTime.parse("2026-12-07T$at").atZone(eastern).toInstant()
                    app.clock = java.time.Clock.fixed(now, eastern)
                    val quote = Quote(100.0, 97.0, emptyList(), app.clock.millis(), venue = VenueInfo("NMS"),
                        print = if (at == "04:00:03") SessionPrint(Session.OVERNIGHT, 101.0, now.epochSecond - 363, "fixture")
                            else SessionPrint(session, 101.0, now.epochSecond, "fixture"))
                    val state = MarketState(tickers = listOf(ticker), settings = Settings(language = Language.Chinese),
                        snapshot = Snapshot(quotes = mapOf(ticker.symbol to quote)))
                    val views = WidgetRowSet(ui.activity, cell, state, true).row(0)
                    val view = row?.also { views.reapply(ui.activity, it) } ?: views.apply(ui.activity, null)
                    row = view
                    val subtitle = view.findViewById<TextView>(R.id.session_quote)
                    assertEquals(if (cell.header) ticker.name else "",view.findViewById<TextView>(R.id.company).text.toString())
                    val resource = when (session) {
                        Session.OVERNIGHT -> R.drawable.session_overnight
                        Session.PRE_MARKET -> if (at == "04:00:03") null else R.drawable.session_pre_market
                        Session.AFTER_HOURS -> R.drawable.session_after_hours
                        else -> null
                    }
                    val icon = view.findViewById<android.widget.ImageView>(R.id.session_icon)
                    val visibility = if (resource == null) View.GONE else View.VISIBLE
                    assertEquals(visibility, view.findViewById<View>(R.id.session_col).visibility)
                    assertEquals(visibility, icon.visibility)
                    if (resource == null) assertEquals("", subtitle.text.toString()) else {
                        val expected = if (cell.size == WidgetSize.Small) "101.00" else "101.00 +1.00%"
                        assertEquals(expected, subtitle.text.toString())
                        val actual = (icon.drawable as android.graphics.drawable.BitmapDrawable).bitmap
                        val bitmap = Bitmap.createBitmap(actual.width, actual.height, Bitmap.Config.ARGB_8888)
                        val drawable = requireNotNull(ui.activity.getDrawable(resource)).mutate()
                        drawable.setBounds(0, 0, bitmap.width, bitmap.height)
                        drawable.setTint(session.tint(Palette(true)))
                        drawable.draw(Canvas(bitmap))
                        assertTrue("$cell $session icon", bitmap.sameAs(actual))
                    }
                    assertEquals("100.00", view.findViewById<TextView>(R.id.price).text.toString())
                }
            }
        } finally { app.clock = originalClock }
    }

    @Test fun previewRendersAndScrollsEverySizeInBothThemes() {
        for (screen in listOf("Fold cover", "Fold inner")) {
            for (theme in listOf("Dark", "Light")) {
                for ((i, label) in listOf("2×2", "2×4", "4×4").withIndex()) {
                    ui.onNodeWithText(label).performClick()
                    ui.onNodeWithText(screen).assertIsDisplayed()
                    ui.onNodeWithText(theme).assertIsDisplayed()
                    val cell = if (screen == "Fold cover") listOf(Cell(132, 140, WidgetSize.Small),Cell(268, 140, WidgetSize.Medium),Cell(268, 292, WidgetSize.Large))[i]
                        else listOf(Cell(168, 200, WidgetSize.Small),Cell(344, 200, WidgetSize.Medium),Cell(344, 408, WidgetSize.Large))[i]
                    ui.runOnIdle {
                        val list = ui.activity.findViewById<ListView>(R.id.ticker_list)
                        val card = ui.activity.findViewById<View>(R.id.card)
                        val density = card.resources.displayMetrics.density
                        assertTrue(abs(card.width - cell.width * density) <= 1)
                        assertTrue(abs(card.height - cell.height * density) <= 1)
                        assertEquals(defaults.size, list.count)
                        val row = list.getChildAt(0)
                        assertEquals("VOO", row.findViewById<TextView>(R.id.symbol).text.toString())
                        assertEquals("-1.49%", row.findViewById<TextView>(R.id.change).text.toString())
                        val chart = row.findViewById<View>(R.id.chart)
                        assertEquals(View.VISIBLE, chart.visibility)
                        assertTrue(chart.width > 0)
                        assertTrue(row.findViewById<TextView>(R.id.change).layout.getEllipsisCount(0) == 0)
                        val output = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
                        if (output != null) {
                            val bitmap = Bitmap.createBitmap(card.width, card.height, Bitmap.Config.ARGB_8888)
                            card.draw(Canvas(bitmap))
                            val file = File(output, "${screen.replace(' ', '-')}-${label}-$theme.png")
                            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            bitmap.recycle()
                        }
                        list.setSelection(9)
                    }
                    ui.waitUntil(3000) { ui.activity.findViewById<ListView>(R.id.ticker_list).firstVisiblePosition > 0 }
                    ui.runOnIdle { ui.activity.findViewById<ListView>(R.id.ticker_list).setSelection(0) }
                }
                ui.onNodeWithText(theme).performClick()
            }
            ui.onNodeWithText(screen).performClick()
        }
    }
}
