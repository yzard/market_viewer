package info.zhuoyin.marketviewer

import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import kotlin.math.ceil
import kotlin.math.roundToInt

// Font and geometry choices are shared by all rows in one widget.
internal data class RowStyle(
    val symbol: Float, val session: Float, val price: Float, val change: Float,
    val cap: Int, val capHeight: Float, val capPad: Int, val priceColumn: Int,
    val sparkWidth: Int, val sparkHeight: Int, val symbolGap: Int, val chartGap: Int, val priceGap: Int
)

private val smallBase = RowStyle(14f, 10.5f, 13f, 10f, 48, 15.5f, 4, 48, 28, 16, 4, 6, 6)
private val smallStyles = listOf(
    smallBase, smallBase, smallBase,
    RowStyle(13f, 10f, 12.5f, 9.5f, 44, 15f, 4, 44, 28, 16, 3, 4, 4),
    RowStyle(12f, 9.5f, 12f, 9f, 40, 15f, 4, 40, 28, 16, 2, 3, 3),
    RowStyle(11f, 9f, 11f, 8.5f, 35, 14f, 3, 35, 24, 15, 2, 2, 3),
    RowStyle(9f, 8f, 9.5f, 7.5f, 31, 14f, 2, 31, 16, 14, 2, 2, 2)
)

private fun Cell.styles(): List<RowStyle> {
    if (size == WidgetSize.Small) return smallStyles
    val cap = (if (header) 64 else 62) - (if (width < 290) 4 else 0)
    val col = if (header && width >= 290) 68 else cap + 2
    val price = if (header) 14f else 13.5f
    val base = RowStyle(15f, 11.5f, price, if (header) 11f else 10.5f,
        cap, if (header) 17f else 15.5f, 5, col, chartWidth, chartHeight, 6, 8, 8)
    return listOf(base, base, base,
        base.copy(symbol = 14f, session = 11f, price = price - .5f, cap = cap-4, priceColumn = col-4, chartGap = 6, priceGap = 6),
        base.copy(symbol = 13f, session = 10.5f, price = price-1, cap = cap-8, priceColumn = col-8,
            sparkWidth = 44, sparkHeight = 17, symbolGap = 4, chartGap = 6, priceGap = 6),
        base.copy(symbol = 13f, session = 10f, price = price-1, cap = cap-10, priceColumn = col-10,
            sparkWidth = 40, sparkHeight = 16, symbolGap = 4, chartGap = 4, priceGap = 4))
}

internal data class WidgetEntry(val ticker: Ticker, val quote: Quote?, val schedule: MarketSchedule?, val change: String)
internal data class WidgetFit(val style: RowStyle, val level: Int, val sessionPx: Int, val capPx: Int,
    val pricePx: Int, val symbolPx: Int, val stacked: Boolean)

internal fun Cell.fit(entries: List<WidgetEntry>, density: Float): WidgetFit {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    val semibold = if (android.os.Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, 600, false) else medium
    fun px(value: Int) = (value * density).roundToInt()
    fun widest(font: Typeface, fontSize: Float, text: (WidgetEntry) -> String?): Int {
        paint.typeface = font
        paint.textSize = fontSize * density
        return entries.maxOfOrNull { entry -> text(entry)?.let { ceil(paint.measureText(it)).toInt() } ?: 0 } ?: 0
    }
    fun measure(style: RowStyle, level: Int, stacked: Boolean): WidgetFit {
        val session = widest(medium, style.session) { sessionLine(it.quote, it.schedule, level)?.displayText }
        val cap = maxOf(px(style.cap), widest(semibold, style.change) { it.change } + 2 * px(style.capPad))
        val price = maxOf(px(style.priceColumn), cap, widest(semibold, style.price) { formatPrice(it.quote?.price) })
        val middle = if (stacked) maxOf(session, px(style.sparkWidth)) else
            session + (if (session > 0) px(style.symbolGap) else 0) + px(style.sparkWidth)
        val slot = px(width) - 2 * px(horizontal) - middle - px(style.chartGap) - px(style.priceGap) - price
        return WidgetFit(style, level, session, cap, price, slot, stacked)
    }
    // A launcher can resize the wider providers down to a two-column footprint.
    val styles = if (size != WidgetSize.Small && width < 240) styles() + smallStyles.drop(3) else styles()
    for ((level, style) in styles.withIndex()) {
        val fit = measure(style, level, false)
        val widestSymbol = widest(Typeface.DEFAULT_BOLD, style.symbol) { it.ticker.symbol }
        val need = minOf(widestSymbol, ceil(3 * style.symbol * density).toInt())
        if (need <= fit.symbolPx) {
            // Keep the widest sparkline possible with the selected type and gaps.
            val extra = ((fit.symbolPx - need) / density).toInt()
            val width = minOf(chartWidth, style.sparkWidth + extra)
            return if (width == style.sparkWidth) fit else measure(style.copy(sparkWidth = width), level, false)
        }
        if (level == styles.lastIndex) {
            if (width < 240 && fit.sessionPx > 0 && fit.symbolPx < need * .85f) {
                val stacked = style.copy(symbol = 11.5f, session = 9.5f, sparkWidth = 28, sparkHeight = 12)
                val result = measure(stacked, level, true)
                return if (widest(Typeface.DEFAULT_BOLD, stacked.symbol) { it.ticker.symbol } * .85f <= result.symbolPx) result
                    else measure(style.copy(sparkHeight = 12), level, true)
            }
            return fit
        }
    }
    error("Missing widget row styles")
}
