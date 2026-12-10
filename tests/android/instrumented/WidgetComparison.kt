package info.zhuoyin.marketviewer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.*
import android.widget.*
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.math.roundToInt
import org.junit.Test

@CaptureOnly
class WidgetComparison {
    @Test fun renderSizes() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val app = instrumentation.targetContext.applicationContext as FixtureApplication
        app.useReplay("2026-12-06T22:48")
        val stamp = app.clock.instant()
        val preview = previewMarketState()
        val quotes = preview.snapshot.quotes.mapValues { (symbol, q) ->
            q.copy(fetched = stamp.toEpochMilli(), venue = VenueInfo("NMS"), marketTime = app.replay!!.marketTime,
                print = if (symbol == "IBKR") null else SessionPrint(Session.OVERNIGHT,q.price * .9986,stamp.epochSecond,"fixture"))
        }
        val state = preview.copy(snapshot = Snapshot(quotes = quotes))
        val directory = File(app.filesDir,"v019").apply { mkdirs() }
        instrumentation.runOnMainSync {
            for ((name, dimensions) in mapOf("reference" to listOf(168 to 162,336 to 162,336 to 346),
                "cover" to listOf(132 to 140,268 to 140,268 to 292), "inner" to listOf(196 to 156,396 to 156,396 to 320))) {
                for ((i, size) in WidgetSize.entries.withIndex()) {
                    val (w,h) = dimensions[i]
                    val cell = Cell(w,h,size)
                    val card = StockWidget.frame(app,null,cell,state,true).apply(app,FrameLayout(app))
                    val list = card.findViewById<ListView>(R.id.ticker_list)
                    list.adapter = object : BaseAdapter() {
                        override fun getCount() = state.tickers.size
                        override fun getItem(position: Int) = state.tickers[position]
                        override fun getItemId(position: Int) = position.toLong()
                        override fun getView(position: Int, recycled: View?, parent: ViewGroup): View =
                            StockWidget.row(app,cell,state,true,position).apply(app,parent)
                    }
                    val density = app.resources.displayMetrics.density
                    fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp*density).roundToInt(),View.MeasureSpec.EXACTLY)
                    card.measure(exact(w),exact(h))
                    card.layout(0,0,card.measuredWidth,card.measuredHeight)
                    val bitmap = Bitmap.createBitmap(card.width,card.height,Bitmap.Config.ARGB_8888)
                    card.draw(Canvas(bitmap))
                    val grid = listOf("2x2","2x4","4x4")[i]
                    File(directory,"widget-$grid-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                    bitmap.recycle()
                }
            }
        }
    }
}
