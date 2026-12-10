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
                val row = StockWidget.row(ui.activity,cell,data,true,0).apply(ui.activity,parent)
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
                val quotes = preview.snapshot.quotes.mapValues { (_, quote) ->
                    quote.copy(venue = VenueInfo("NMS"), print = SessionPrint(Session.OVERNIGHT,
                        quote.price * .995, instant.epochSecond, "fixture"))
                }
                val state = preview.copy(snapshot = Snapshot(quotes = quotes))
                for (dpi in listOf(160, 480)) ui.runOnUiThread {
                    val config = android.content.res.Configuration(app.resources.configuration).apply { densityDpi = dpi }
                    val context = app.createConfigurationContext(config)
                    val parent = android.widget.FrameLayout(context)
                    for (cell in listOf(Cell(168,162,WidgetSize.Small), Cell(336,162,WidgetSize.Medium),
                            Cell(336,346,WidgetSize.Large), Cell(132,140,WidgetSize.Small),
                            Cell(268,140,WidgetSize.Medium), Cell(268,292,WidgetSize.Large), Cell(196,156,WidgetSize.Small), Cell(396,320,WidgetSize.Large))) {
                        val card = StockWidget.frame(context, null, cell, state, true).apply(context, parent)
                        fun exact(px: Int) = View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY)
                        card.measure(exact(cell.width * dpi / 160), exact(cell.height * dpi / 160))
                        card.layout(0, 0, card.measuredWidth, card.measuredHeight)
                        val list = card.findViewById<ListView>(R.id.ticker_list)
                        var used = 0
                        var count = 0
                        val heights = mutableSetOf<Int>()
                        for (index in state.tickers.indices) {
                            val row = StockWidget.row(context, cell, state, true, index).apply(context, list)
                            row.measure(exact(list.width), View.MeasureSpec.UNSPECIFIED)
                            row.layout(0, 0, list.width, row.measuredHeight)
                            if (used + row.height > list.height) break
                            used += row.height
                            heights += row.height
                            count++
                            val symbol = row.findViewById<TextView>(R.id.symbol)
                            val session = row.findViewById<TextView>(R.id.session_quote)
                            val company = row.findViewById<TextView>(R.id.company)
                            assertEquals(if (cell.header) View.VISIBLE else View.GONE, company.visibility)
                            if (extended && state.snapshot.availableQuote(state.tickers[index].symbol) != null) {
                                assertEquals(View.VISIBLE,session.visibility)
                                assertTrue(session.left >= symbol.right)
                                assertEquals(symbol.parent,session.parent)
                            }
                            for (id in listOf(R.id.symbol, R.id.session_quote, R.id.company, R.id.price, R.id.change)) {
                                val text = row.findViewById<TextView>(id)
                                if (text.visibility == View.GONE) continue
                                assertTrue("Text clipped: ${text.text}", text.height >= text.layout.height)
                                if (id == R.id.session_quote || id == R.id.price || id == R.id.change || (id == R.id.company && !cell.header)) assertEquals(0, text.layout.getEllipsisCount(0))
                            }
                        }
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
                    for ((size,left,right) in listOf(
                        Triple(WidgetSize.Small,"☾ Overnight","Close · Fri Dec 4"),
                        Triple(WidgetSize.Medium,"☾ Mon Dec 7 trading day · Close · Fri Dec 4","Sun 9:00 PM ↻"),
                        Triple(WidgetSize.Large,"Close · Fri Dec 4","☾ Mon Dec 7 trading day"))) {
                        val cell = Cell(if (size == WidgetSize.Small) 168 else 336,if (size == WidgetSize.Large) 346 else 162,size)
                        val card = StockWidget.frame(ui.activity,null,cell,data,true).apply(ui.activity,parent)
                        assertEquals("Dec 7",card.findViewById<TextView>(R.id.date).text.toString())
                        assertEquals(left,card.findViewById<TextView>(R.id.caption_left).text.toString())
                        assertEquals(right,card.findViewById<TextView>(R.id.caption_right).text.toString())
                        val row = StockWidget.row(ui.activity,cell,data,true,0).apply(ui.activity,parent)
                        assertEquals("-7.81%",row.findViewById<TextView>(R.id.change).text.toString())
                        assertEquals(if (size == WidgetSize.Small) "☾ 138.07" else "☾ 138.07 -0.53%",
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
            for (size in WidgetSize.entries) ui.runOnUiThread {
                val cell = Cell(if (size == WidgetSize.Small) 168 else 336, if (size == WidgetSize.Large) 346 else 162, size)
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
                    val views = StockWidget.row(ui.activity, cell, state, true, 0)
                    val view = row?.also { views.reapply(ui.activity, it) } ?: views.apply(ui.activity, null)
                    row = view
                    val subtitle = view.findViewById<TextView>(R.id.session_quote)
                    assertEquals(if (cell.header) ticker.name else "",view.findViewById<TextView>(R.id.company).text.toString())
                    val expected = when (session) {
                        Session.OVERNIGHT -> if (size == WidgetSize.Small) "☾ 101.00" else "☾ 101.00 +1.00%"
                        Session.PRE_MARKET -> when {
                            at == "04:00:03" -> if (size == WidgetSize.Small) "" else "☀ 等待报价"
                            size == WidgetSize.Small -> "☀ 101.00"
                            else -> "☀ 101.00 +1.00%"
                        }
                        Session.AFTER_HOURS -> if (size == WidgetSize.Small) "◐ 101.00" else "◐ 101.00 +1.00%"
                        else -> ""
                    }
                    assertEquals(expected, subtitle.text.toString().replace("\uFE0E", ""))
                    assertEquals(if (expected.isEmpty()) View.GONE else View.VISIBLE, subtitle.visibility)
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
                        val row = list.getChildAt(0)
                        assertEquals("VOO", row.findViewById<TextView>(R.id.symbol).text.toString())
                        assertEquals("-1.49%", row.findViewById<TextView>(R.id.change).text.toString())
                        assertEquals(!cell.compact || cell.tier == 1, row.findViewById<View>(R.id.chart).visibility == View.VISIBLE)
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
