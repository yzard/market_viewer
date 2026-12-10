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

private const val GROW_MAX = 1.36f
private const val GROW_STEP = .02f
private const val VMIN = 2f
private const val PREFER_CHANGE = .16f
private const val SPARK_MAX_W = 40
private const val SPARK_MAX_H = 21
private const val LINE = 1.172f

private fun half(value: Float) = (2f * value).roundToInt() / 2f

internal val smallBase = RowStyle(12.5f, 9.5f, 8.5f, 1.5f, 11.5f, 9f, 43, 13.5f, 3, 43, 28, 15, 4, 5, 5)
internal val smallStyles = listOf(
    smallBase.copy(showSessionChange = true), smallBase,
    RowStyle(11.5f, 9f, 8f, 1.5f, 11f, 8.5f, 39, 13.5f, 3, 39, 28, 15, 3, 4, 4),
    RowStyle(11f, 8.5f, 7.5f, 1f, 10.5f, 8f, 36, 13.5f, 3, 36, 28, 15, 2, 3, 3),
    RowStyle(10f, 8f, 7.5f, 1f, 10f, 8f, 33, 13f, 2, 33, 24, 14, 2, 2, 2),
    RowStyle(8.5f, 7.5f, 7f, 1f, 8.5f, 7f, 28, 13f, 2, 28, 16, 13, 1, 2, 2)
)

private fun grown(scale: Float, tallness: Float, change: Boolean) = smallBase.copy(
    symbol = half(12.5f * scale), session = half(9.5f * scale), icon = half(8.5f * scale),
    price = half(11.5f * scale), change = half(9f * scale),
    cap = (43 * scale).roundToInt(), priceColumn = (43 * scale).roundToInt(),
    capHeight = half(13.5f * scale) + half(3.5f * tallness),
    pricePad = when { tallness >= .5f -> 1.5f; tallness >= .15f -> 1f; else -> 0f },
    showSessionChange = change)

internal fun RowStyle.contentHeight() = maxOf(LINE * symbol, LINE * price + pricePad + capHeight, sparkHeight.toFloat())
internal fun RowStyle.fitsRow(rowHeight: Float) = contentHeight() <= rowHeight - 2 * VMIN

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

internal enum class FitWeight { MEDIUM, SEMIBOLD, BOLD }
internal data class WidgetEntry(val ticker: Ticker, val quote: Quote?, val schedule: MarketSchedule?, val change: String)
internal data class WidgetFit(val style: RowStyle, val sessionPx: Int, val capPx: Int,
    val pricePx: Int, val symbolPx: Int, val stacked: Boolean, val scale: Float = style.symbol / 12.5f, val gapDp: Float = style.symbolGap.toFloat())

internal fun Cell.fit(entries: List<WidgetEntry>, density: Float): WidgetFit {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    val semibold = if (android.os.Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, 600, false) else medium
    return fitWith(entries, density) { weight, fontSize, text ->
        paint.typeface = when (weight) {
            FitWeight.MEDIUM -> medium
            FitWeight.SEMIBOLD -> semibold
            FitWeight.BOLD -> Typeface.DEFAULT_BOLD
        }
        paint.textSize = fontSize * density
        paint.measureText(text)
    }
}

internal fun Cell.fitWith(entries: List<WidgetEntry>, density: Float, measureText: (FitWeight, Float, String) -> Float): WidgetFit {
    fun px(value: Int) = (value * density).roundToInt()
    fun widest(weight: FitWeight, fontSize: Float, text: (WidgetEntry) -> String?): Int =
        entries.maxOfOrNull { entry -> text(entry)?.let { ceil(measureText(weight, fontSize, it)).toInt() } ?: 0 } ?: 0
    fun measure(style: RowStyle, stacked: Boolean, scale: Float = style.symbol / 12.5f): WidgetFit {
        val text = widest(FitWeight.MEDIUM, style.session) { sessionLine(it.quote, it.schedule, style.sessionLevel)?.text }
        val session = if (text == 0) 0 else text + (style.icon * density).roundToInt() + (style.iconGap * density).roundToInt()
        val cap = maxOf(px(style.cap), widest(FitWeight.SEMIBOLD, style.change) { it.change } + 2 * px(style.capPad))
        val price = maxOf(px(style.priceColumn), cap, widest(FitWeight.SEMIBOLD, style.price) { formatPrice(it.quote?.price) })
        val middle = if (stacked) px(style.sparkWidth) else
            session + (if (session > 0) px(style.symbolGap) else 0) + px(style.sparkWidth)
        val slot = px(width) - 2 * px(horizontal) - middle - px(style.chartGap) - px(style.priceGap) - price
        val widestSym = widest(FitWeight.BOLD, style.symbol) { it.ticker.symbol }
        val gapDp = if (stacked) 0f else ((slot - widestSym).coerceAtLeast(0) / density) + style.symbolGap
        return WidgetFit(style, session, cap, price, slot, stacked, scale, gapDp)
    }
    fun grownSpark(style: RowStyle, fit: WidgetFit, need: Int, rh: Float, scale: Float): WidgetFit {
        val extra = ((fit.symbolPx - need) / density).toInt()
        val w = minOf(SPARK_MAX_W, style.sparkWidth + extra)
        val h = minOf(SPARK_MAX_H, maxOf(style.sparkHeight, (w * 15f / 28f).roundToInt()), (rh - 2 * VMIN).toInt().coerceAtLeast(style.sparkHeight))
        return if (w == style.sparkWidth && h == style.sparkHeight) fit
            else measure(style.copy(sparkWidth = w, sparkHeight = h), false, scale)
    }
    if (size == WidgetSize.Small) {
        val rh = rowHeight(true)
        val t = ((rh - 35f) / 21f).coerceIn(0f, 1f)
        val scales = generateSequence(GROW_MAX) { it - GROW_STEP }.takeWhile { it >= 1f - 1e-4f }.toList()
        fun firstFit(candidates: List<Pair<Float, RowStyle>>): WidgetFit? = candidates.firstNotNullOfOrNull { (s, style) ->
            val fit = measure(style, false, s)
            val need = minOf(widest(FitWeight.BOLD, style.symbol) { it.ticker.symbol }, ceil(3 * style.symbol * density).toInt())
            if (need > fit.symbolPx) null else grownSpark(style, fit, need, rh, s)
        }
        val withChange = firstFit(scales.map { it to grown(it, t, true) }.filter { it.second.fitsRow(rh) })
        val without = firstFit(scales.map { it to grown(it, t, false) }.filter { it.second.fitsRow(rh) })
        if (withChange != null && (without == null ||
                withChange.style.symbol >= without.style.symbol - half(12.5f * PREFER_CHANGE))) return withChange
        if (without != null) return without
        // Nothing at scale >= 1 fits: fall through to the f497711 shrink tail with 8d tall adjustments.
        val tail = smallStyles.drop(2).map {
            if (t > 0f) it.copy(capHeight = it.capHeight + half(3.5f * t),
                pricePad = when { t >= .5f -> 1.5f; t >= .15f -> 1f; else -> 0f })
            else it
        }
        for ((level, style) in tail.withIndex()) {
            val fit = measure(style, false)
            val widestSymbol = widest(FitWeight.BOLD, style.symbol) { it.ticker.symbol }
            val need = minOf(widestSymbol, ceil(3 * style.symbol * density).toInt())
            if (need <= fit.symbolPx) return grownSpark(style, fit, need, rh, style.symbol / 12.5f)
            if (level == tail.lastIndex) {
                if (width < 240 && fit.sessionPx > 0 && fit.symbolPx < need * .85f) {
                    val stacked = style.copy(symbol = 10.5f, session = 8.5f, sparkWidth = 28, sparkHeight = 11)
                    val result = measure(stacked, true)
                    if (widest(FitWeight.BOLD, stacked.symbol) { it.ticker.symbol } <= result.symbolPx) return result
                    val shortfall = (need - result.symbolPx).coerceAtLeast(0)
                    val chart = (stacked.sparkWidth - ceil(shortfall / density).toInt()).coerceAtLeast(style.sparkWidth)
                    return measure(stacked.copy(symbol = style.symbol, sparkWidth = chart), true)
                }
                return fit
            }
        }
    }
    // Medium & Large (and resized down to < 240dp) — unchanged.
    val styles = if (width < 240) styles() + smallStyles.drop(2) else styles()
    for ((level, style) in styles.withIndex()) {
        val fit = measure(style, false)
        val widestSymbol = widest(FitWeight.BOLD, style.symbol) { it.ticker.symbol }
        val need = minOf(widestSymbol, ceil(3 * style.symbol * density).toInt())
        if (need <= fit.symbolPx) {
            val extra = ((fit.symbolPx - need) / density).toInt()
            val w = minOf(chartWidth, style.sparkWidth + extra)
            return if (w == style.sparkWidth) fit else measure(style.copy(sparkWidth = w), false)
        }
        if (level == styles.lastIndex) {
            if (width < 240 && fit.sessionPx > 0 && fit.symbolPx < need * .85f) {
                val stacked = style.copy(symbol = 10.5f, session = 8.5f, sparkWidth = 28, sparkHeight = 11)
                val result = measure(stacked, true)
                if (widest(FitWeight.BOLD, stacked.symbol) { it.ticker.symbol } <= result.symbolPx) return result
                val shortfall = (need - result.symbolPx).coerceAtLeast(0)
                val chart = (stacked.sparkWidth - ceil(shortfall / density).toInt()).coerceAtLeast(style.sparkWidth)
                return measure(stacked.copy(symbol = style.symbol, sparkWidth = chart), true)
            }
            return fit
        }
    }
    error("Missing widget row styles")
}
