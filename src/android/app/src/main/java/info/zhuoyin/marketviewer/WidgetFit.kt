package info.zhuoyin.marketviewer

import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import kotlin.math.ceil
import kotlin.math.roundToInt

// Font and geometry choices are shared by all rows in one widget.
internal data class RowStyle(
    val symbol: Float, val session: Float, val icon: Float, val iconGap: Float, val price: Float, val change: Float,
    val cap: Int, val capHeight: Float, val capPad: Int, val priceColumn: Int,
    val sparkWidth: Int, val sparkHeight: Int, val symbolGap: Int, val chartGap: Int, val priceGap: Int,
    val showSessionChange: Boolean = false, val pricePad: Float = 0f
) {
    val sessionLevel get() = if (showSessionChange) 0 else 1
}

private val smallBase = RowStyle(12.5f, 9.5f, 8.5f, 1.5f, 11.5f, 9f, 43, 13.5f, 3, 43, 28, 15, 4, 5, 5)
private val smallStyles = listOf(
    smallBase.copy(showSessionChange = true), smallBase,
    RowStyle(11.5f, 9f, 8f, 1.5f, 11f, 8.5f, 39, 13.5f, 3, 39, 28, 15, 3, 4, 4),
    RowStyle(11f, 8.5f, 7.5f, 1f, 10.5f, 8f, 36, 13.5f, 3, 36, 28, 15, 2, 3, 3),
    RowStyle(10f, 8f, 7.5f, 1f, 10f, 8f, 33, 13f, 2, 33, 24, 14, 2, 2, 2),
    RowStyle(8.5f, 7.5f, 7f, 1f, 8.5f, 7f, 28, 13f, 2, 28, 16, 13, 1, 2, 2)
)

private fun tallStyles(tallness: Float): List<RowStyle> {
    fun half(value: Float) = (2f * value).roundToInt() / 2f
    val candidates = buildList {
        var percent = (16f * tallness).roundToInt()
        while (percent >= 4) {
            val scale = 1f + percent / 100f
            val cap = (smallBase.cap * scale).roundToInt()
            val style = smallBase.copy(symbol = half(smallBase.symbol * scale), session = half(smallBase.session * scale),
                price = half(smallBase.price * scale), change = half(smallBase.change * scale), icon = half(smallBase.icon * scale),
                cap = cap, priceColumn = cap)
            add(style.copy(showSessionChange = true))
            add(style)
            percent -= 4
        }
        addAll(smallStyles)
    }
    return candidates.map { it.copy(capHeight = it.capHeight + half(3.5f * tallness),
        pricePad = when { tallness >= .5f -> 1.5f; tallness >= .15f -> 1f; else -> 0f }) }
}

private fun Cell.styles(): List<RowStyle> {
    if (size == WidgetSize.Small) return smallStyles
    val cap = (if (header) 58 else 56) - (if (width < 290) 4 else 0)
    val col = if (header && width >= 290) 62 else cap + 2
    val price = if (header) 12.5f else 12f
    val change = if (header) 10f else 9.5f
    val base = RowStyle(13.5f, 10.5f, 9.5f, 2f, price, change, cap, if (header) 15f else 13.5f,
        4, col, chartWidth, chartHeight, 6, 8, 8, pricePad = if (header) 1f else 0f)
    return listOf(base.copy(showSessionChange = true), base,
        base.copy(symbol = 12.5f, session = 10f, icon = 9f, iconGap = 1.5f, price = price - .5f,
            change = change - .5f, cap = cap - 4, priceColumn = col - 4, symbolGap = 5, chartGap = 6, priceGap = 6),
        base.copy(symbol = 12f, session = 9.5f, icon = 8.5f, iconGap = 1.5f, price = price - 1,
            change = change - 1, cap = cap - 8, priceColumn = col - 8, sparkWidth = 44,
            sparkHeight = if (header) 17 else 16, symbolGap = 4, chartGap = 5, priceGap = 5),
        base.copy(symbol = 11.5f, session = 9f, icon = 8.5f, iconGap = 1.5f, price = price - 1,
            change = change - 1, cap = cap - 10, priceColumn = col - 10, sparkWidth = 40,
            sparkHeight = if (header) 16 else 15, symbolGap = 4, chartGap = 4, priceGap = 4))
}

internal data class WidgetEntry(val ticker: Ticker, val quote: Quote?, val schedule: MarketSchedule?, val change: String)
internal data class WidgetFit(val style: RowStyle, val sessionPx: Int, val capPx: Int,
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
    fun measure(style: RowStyle, stacked: Boolean): WidgetFit {
        val text = widest(medium, style.session) { sessionLine(it.quote, it.schedule, style.sessionLevel)?.text }
        val session = if (text == 0) 0 else text + (style.icon * density).roundToInt() + (style.iconGap * density).roundToInt()
        val cap = maxOf(px(style.cap), widest(semibold, style.change) { it.change } + 2 * px(style.capPad))
        val price = maxOf(px(style.priceColumn), cap, widest(semibold, style.price) { formatPrice(it.quote?.price) })
        val middle = if (stacked) px(style.sparkWidth) else
            session + (if (session > 0) px(style.symbolGap) else 0) + px(style.sparkWidth)
        val slot = px(width) - 2 * px(horizontal) - middle - px(style.chartGap) - px(style.priceGap) - price
        return WidgetFit(style, session, cap, price, slot, stacked)
    }
    // A launcher can resize the wider providers down to a two-column footprint.
    val tallness = if (size == WidgetSize.Small) ((rowHeight(true) - 35f) / 21f).coerceIn(0f, 1f) else 0f
    val styles = if (tallness > 0) tallStyles(tallness) else if (size != WidgetSize.Small && width < 240) styles() + smallStyles.drop(2) else styles()
    for ((level, style) in styles.withIndex()) {
        val fit = measure(style, false)
        val widestSymbol = widest(Typeface.DEFAULT_BOLD, style.symbol) { it.ticker.symbol }
        val need = minOf(widestSymbol, ceil(3 * style.symbol * density).toInt())
        if (need <= fit.symbolPx) {
            // Keep the widest sparkline possible with the selected type and gaps.
            val extra = ((fit.symbolPx - need) / density).toInt()
            val width = minOf(chartWidth + (12 * tallness).roundToInt(), style.sparkWidth + extra)
            val height = if (tallness == 0f) style.sparkHeight else
                maxOf(style.sparkHeight, minOf((15 + 6 * tallness).roundToInt(), (width * 15f / 28f).roundToInt()))
            return if (width == style.sparkWidth && height == style.sparkHeight) fit
                else measure(style.copy(sparkWidth = width, sparkHeight = height), false)
        }
        if (level == styles.lastIndex) {
            if (width < 240 && fit.sessionPx > 0 && fit.symbolPx < need * .85f) {
                val stacked = style.copy(symbol = 10.5f, session = 8.5f, sparkWidth = 28, sparkHeight = 11)
                val result = measure(stacked, true)
                if (widest(Typeface.DEFAULT_BOLD, stacked.symbol) { it.ticker.symbol } <= result.symbolPx) return result
                // The session price can extend below the symbol on the second line.
                // Give the symbol any pixels it still needs from the chart above.
                val shortfall = (need - result.symbolPx).coerceAtLeast(0)
                val chart = (stacked.sparkWidth - ceil(shortfall / density).toInt()).coerceAtLeast(style.sparkWidth)
                return measure(stacked.copy(symbol = style.symbol, sparkWidth = chart), true)
            }
            return fit
        }
    }
    error("Missing widget row styles")
}
