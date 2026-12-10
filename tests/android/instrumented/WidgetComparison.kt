package info.zhuoyin.marketviewer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.*
import android.widget.*
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Test

@CaptureOnly
class WidgetComparison {
    @Test fun renderSizes() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as FixtureApplication
        val suite = InstrumentationRegistry.getArguments().getString("widgetSuite") ?: "v019"
        val tall = suite == "widget-tall"
        val icons = suite == "widget-icons" || tall
        val followup = suite != "v019"
        val directory = File(app.filesDir, suite).apply { mkdirs() }
        val windows = mutableMapOf("reference" to listOf(168 to 162,336 to 162,336 to 346),
            "cover" to listOf(132 to 140,268 to 140,268 to 292), "inner" to listOf(196 to 156,396 to 156,396 to 320))
        if (icons) {
            windows["cover-4x5"] = listOf(152 to 180,312 to 180,312 to 368)
            windows["inner-portrait"] = listOf(168 to 200,344 to 200,344 to 408)
        }
        if (tall) {
            for ((w,h) in listOf(132 to 200,132 to 240,152 to 240,168 to 260,196 to 300,220 to 360))
                windows["${w}x${h}"] = listOf(w to h)
            windows["tall-wide"] = listOf(168 to 260,344 to 260,344 to 520)
        }
        val sessions = listOf(
            Triple("overnight", Session.OVERNIGHT, "2026-12-06T22:48"),
            Triple("pre", Session.PRE_MARKET, "2026-12-07T08:00"),
            Triple("post", Session.AFTER_HOURS, "2026-12-07T17:00"),
            Triple("regular", Session.REGULAR, "2026-12-07T12:00"))
        for ((period, session, at) in sessions) {
            if (!followup && session != Session.OVERNIGHT) continue
            if (!icons && session == Session.REGULAR) continue
            app.useReplay(at)
            val stamp = app.clock.instant()
            val original = previewMarketState()
            val preview = if (tall) original.copy(tickers = original.tickers + listOf("IBM","CAT","KO","GE").map { Ticker(it,it) },
                snapshot = original.snapshot.copy(quotes = original.snapshot.quotes + listOf("IBM","CAT","KO","GE").associateWith { original.snapshot.quotes.getValue("VOO") })) else original
            val quotes = preview.snapshot.quotes.mapValues { (symbol, q) ->
                q.copy(fetched = stamp.toEpochMilli(), venue = VenueInfo("NMS"), marketTime = app.replay!!.marketTime,
                    print = if (symbol == "IBKR" || session == Session.REGULAR) null else SessionPrint(session,q.price * .9986,stamp.epochSecond,"fixture"))
            }
            for ((window, dimensions) in windows) {
                if (!icons && session != Session.OVERNIGHT && window != "reference") continue
                val extraWindow = window == "cover-4x5" || window == "inner-portrait"
                if (extraWindow && session in listOf(Session.PRE_MARKET, Session.AFTER_HOURS)) continue
                for ((i, size) in WidgetSize.entries.withIndex()) {
                    if (i >= dimensions.size || tall && (window == "tall-wide") != (size != WidgetSize.Small)) continue
                    val (w,h) = dimensions[i]
                    val cell = Cell(w,h,size)
                    val grid = listOf("2x2","2x4","4x4")[i]
                    for (dark in listOf(true, false)) {
                        if (!followup && !dark) continue
                        if (!icons && (session == Session.PRE_MARKET && !dark || session == Session.AFTER_HOURS && dark)) continue
                        if (!tall && !dark && (extraWindow || session == Session.REGULAR)) continue
                        val language = if (dark) Language.English else Language.Chinese
                        val state = preview.copy(settings = preview.settings.copy(language = language), snapshot = Snapshot(quotes = quotes))
                        val theme = if (dark) "en-dark" else "zh-light"
                        val name = if (followup) "after-$grid-$window-$period-$theme" else "widget-$grid-$window"
                        instrumentation.runOnMainSync { capture(app, cell, state, dark, File(directory,"$name.png")) }
                    }
                }
            }
        }
    }

    private fun capture(app: FixtureApplication, cell: Cell, state: MarketState, dark: Boolean, file: File) {
        val card = StockWidget.frame(app,null,cell,state,dark).apply(app,FrameLayout(app))
        val rows = WidgetRowSet(app, cell, state, dark)
        card.findViewById<ListView>(R.id.ticker_list).adapter = object : BaseAdapter() {
            override fun getCount() = rows.count
            override fun getItem(position: Int) = state.tickers.getOrNull(position)
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, recycled: View?, parent: ViewGroup): View = rows.row(position).apply(app,parent)
        }
        val density = app.resources.displayMetrics.density
        fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp*density).roundToInt(),View.MeasureSpec.EXACTLY)
        card.measure(exact(cell.width),exact(cell.height))
        card.layout(0,0,card.measuredWidth,card.measuredHeight)
        val list = card.findViewById<ListView>(R.id.ticker_list)
        val first = list.getChildAt(0)
        fun textSize(id: Int) = first.findViewById<TextView>(id).textSize / density
        val chart = first.findViewById<View>(R.id.chart)
        val geometry = File(file.parentFile, "geometry.tsv")
        geometry.appendText("${file.name}\t${textSize(R.id.symbol)}\t${textSize(R.id.session_quote)}\t" +
            "${textSize(R.id.price)}\t${textSize(R.id.change)}\t${chart.width / density}\t${list.childCount}\n")
        assertEquals(list.height, list.getChildAt(list.childCount - 1).bottom)
        for (i in 0 until list.childCount) {
            val row = list.getChildAt(i)
            for (id in listOf(R.id.symbol, R.id.session_quote, R.id.price, R.id.change)) {
                val text = row.findViewById<TextView>(id)
                if (text.layout == null) continue
                assertEquals("${file.name} clipped ${text.text}", 0, text.layout.getEllipsisCount(0))
            }
        }
        val bitmap = Bitmap.createBitmap(card.width,card.height,Bitmap.Config.ARGB_8888)
        card.draw(Canvas(bitmap))
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        bitmap.recycle()
    }
}
