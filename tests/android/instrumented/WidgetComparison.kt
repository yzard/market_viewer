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
        val prefix = InstrumentationRegistry.getArguments().getString("widgetPrefix") ?: "after"
        val r8g = suite == "widget-r8g"
        val tall = suite == "widget-tall"
        val icons = suite == "widget-icons" || tall || r8g
        val followup = suite != "v019"
        val directory = File(app.filesDir, suite).apply { mkdirs() }
        if (r8g) {
            renderRound8g(app, instrumentation, directory, prefix)
            return
        }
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
        var minGapDp = Float.MAX_VALUE
        for (idx in 0 until list.childCount) {
            val r = list.getChildAt(idx)
            val iconR = r.findViewById<View>(R.id.session_icon)
            if (iconR.visibility != View.VISIBLE) continue
            val sym = r.findViewById<TextView>(R.id.symbol)
            fun leftIn(v: View): Int {
                var x = v.left; var p = v.parent as View
                while (p != r) { x += p.left; p = p.parent as View }; return x
            }
            minGapDp = minOf(minGapDp, (leftIn(iconR) - (leftIn(sym) + sym.paint.measureText(sym.text.toString()))) / density)
        }
        val gapStr = if (minGapDp == Float.MAX_VALUE) "-" else String.format(java.util.Locale.US, "%.1f", minGapDp)
        val geometry = File(file.parentFile, "geometry.tsv")
        geometry.appendText("${file.name}\t${textSize(R.id.symbol)}\t${textSize(R.id.session_quote)}\t" +
            "${textSize(R.id.price)}\t${textSize(R.id.change)}\t${chart.width / density}x${chart.height / density}\t${list.childCount}\t$gapStr\n")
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

    private fun renderRound8g(app: FixtureApplication, instrumentation: android.app.Instrumentation, directory: File, prefix: String) {
        val windows = listOf(
            "reference" to (168 to 162),
            "cover" to (132 to 140),
            "cover-4x5" to (152 to 180),
            "inner-portrait" to (168 to 200),
            "inner-landscape" to (196 to 156),
            "132x200" to (132 to 200),
            "132x240" to (132 to 240),
            "152x240" to (152 to 240),
            "168x260" to (168 to 260),
            "196x300" to (196 to 300),
            "220x360" to (220 to 360),
            "fold-inner-257x217" to (257 to 217),
            "fold-cover-272x234" to (272 to 234),
        )
        val sessions = listOf(
            Triple("overnight", Session.OVERNIGHT, "2026-12-06T22:48"),
            Triple("regular", Session.REGULAR, "2026-12-07T12:00"),
        )
        val preview = previewMarketState()
        for ((period, session, at) in sessions) {
            app.useReplay(at)
            val stamp = app.clock.instant()
            val quotes = preview.snapshot.quotes.mapValues { (symbol, q) ->
                q.copy(
                    fetched = stamp.toEpochMilli(),
                    venue = VenueInfo("NMS"),
                    marketTime = app.replay!!.marketTime,
                    print = if (symbol == "IBKR" || session == Session.REGULAR) null
                    else SessionPrint(session, q.price * .9986, stamp.epochSecond, "fixture"),
                )
            }
            for ((label, dim) in windows) {
                val isFold = label.startsWith("fold-")
                if (session == Session.REGULAR && !isFold) continue
                val cell = Cell(dim.first, dim.second, WidgetSize.Small)
                for (dark in listOf(true, false)) {
                    val language = if (dark) Language.English else Language.Chinese
                    val state = preview.copy(settings = preview.settings.copy(language = language), snapshot = Snapshot(quotes = quotes))
                    val theme = if (dark) "en-dark" else "zh-light"
                    val name = "$prefix-2x2-$label-$period-$theme"
                    instrumentation.runOnMainSync { capture(app, cell, state, dark, File(directory, "$name.png")) }
                }
            }
        }
        // 4-digit stress fixture on real Fold sizes (after build)
        if (prefix == "after") {
            app.useReplay("2026-12-06T22:48")
            val stamp = app.clock.instant()
            val stressQuotes = preview.snapshot.quotes.mapValues { (symbol, q) ->
                val p = 1000.0 + (q.price % 900.0)
                q.copy(
                    price = p,
                    previous = p * 1.016,
                    fetched = stamp.toEpochMilli(),
                    venue = VenueInfo("NMS"),
                    marketTime = app.replay!!.marketTime,
                    print = if (symbol == "IBKR") null else SessionPrint(Session.OVERNIGHT, p * .9986, stamp.epochSecond, "fixture"),
                )
            }
            val stressState = preview.copy(settings = preview.settings.copy(language = Language.English), snapshot = Snapshot(quotes = stressQuotes))
            for ((label, dim) in listOf("inner" to (257 to 217), "cover" to (272 to 234))) {
                val cell = Cell(dim.first, dim.second, WidgetSize.Small)
                instrumentation.runOnMainSync {
                    capture(app, cell, stressState, true, File(directory, "after-2x2-fold-$label-stress4digit-en-dark.png"))
                }
            }
        }
    }
}
