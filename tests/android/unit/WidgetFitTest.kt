package info.zhuoyin.marketviewer

import java.time.Clock
import java.time.LocalDateTime
import kotlin.math.ceil
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Test

class WidgetFitTest {
    private val windows = listOf(
        168 to 162, 132 to 140, 152 to 180, 168 to 200, 196 to 156,
        132 to 200, 132 to 240, 152 to 240, 168 to 260, 196 to 300,
        220 to 360, 257 to 217, 272 to 234,
    )

    // Approximate Roboto advance widths in em units (matches Roboto hmtx closely for digits, symbols, punctuation).
    private fun robotoAdvance(weight: FitWeight, fontSize: Float, text: String, density: Float): Float {
        val boldFactor = when (weight) {
            FitWeight.MEDIUM -> 1.015f
            FitWeight.SEMIBOLD -> 1.035f
            FitWeight.BOLD -> 1.06f
        }
        var em = 0f
        for (ch in text) {
            em += when (ch) {
                ' ' -> 0.25f
                '.', ',', ':' -> 0.28f
                '-', '+' -> 0.56f
                '%' -> 0.78f
                '—' -> 0.90f
                in '0'..'9' -> 0.56f
                'I' -> 0.28f
                'W', 'M' -> 0.88f
                'A', 'B', 'C', 'D', 'G', 'H', 'K', 'N', 'O', 'Q', 'R', 'U', 'V' -> 0.68f
                else -> 0.62f
            }
        }
        return em * boldFactor * fontSize * density
    }

    private fun entries(fourDigit: Boolean, ibkrMissing: Boolean): List<WidgetEntry> {
        val instant = LocalDateTime.parse("2026-12-06T22:48").atZone(eastern).toInstant()
        val clock = Clock.fixed(instant, eastern)
        val prices = if (fourDigit) listOf(1234.56, 1188.42, 1072.15, 1138.81, 0.0, 1143.10, 1245.10, 1179.50, 1208.30, 1621.40, 1352.40)
        else listOf(669.37, 518.42, 172.15, 138.81, 0.0, 143.10, 245.10, 179.50, 208.30, 621.40, 352.40)
        return defaults.mapIndexed { i, ticker ->
            val p = prices[i]
            val quote = if (p == 0.0) null else Quote(
                price = p,
                previous = p * 1.015,
                closes = listOf(p * 1.015, p),
                fetched = instant.toEpochMilli(),
                venue = VenueInfo("NMS"),
                marketTime = instant.epochSecond - 3600,
                print = if (ibkrMissing && ticker.symbol == "IBKR") null
                else SessionPrint(Session.OVERNIGHT, p * 0.9986, instant.epochSecond, "fixture"),
            )
            val schedule = marketSchedule(ticker, VenueInfo("NMS"), clock)
            WidgetEntry(ticker, quote, schedule, if (quote == null) "—" else formatChange(quote.percent, true))
        }
    }

    // Frozen copy of the f497711 Small ladder for regression comparison (#5).
    private fun Cell.legacyFit(entries: List<WidgetEntry>, density: Float, measureText: (FitWeight, Float, String) -> Float): WidgetFit {
        fun px(v: Int) = (v * density).roundToInt()
        fun half(v: Float) = (2f * v).roundToInt() / 2f
        fun widest(w: FitWeight, fs: Float, text: (WidgetEntry) -> String?) =
            entries.maxOfOrNull { e -> text(e)?.let { ceil(measureText(w, fs, it)).toInt() } ?: 0 } ?: 0
        fun measure(style: RowStyle, stacked: Boolean): WidgetFit {
            val text = widest(FitWeight.MEDIUM, style.session) { sessionLine(it.quote, it.schedule, style.sessionLevel)?.text }
            val session = if (text == 0) 0 else text + (style.icon * density).roundToInt() + (style.iconGap * density).roundToInt()
            val cap = maxOf(px(style.cap), widest(FitWeight.SEMIBOLD, style.change) { it.change } + 2 * px(style.capPad))
            val price = maxOf(px(style.priceColumn), cap, widest(FitWeight.SEMIBOLD, style.price) { formatPrice(it.quote?.price) })
            val middle = if (stacked) px(style.sparkWidth) else session + (if (session > 0) px(style.symbolGap) else 0) + px(style.sparkWidth)
            val slot = px(width) - 2 * px(horizontal) - middle - px(style.chartGap) - px(style.priceGap) - price
            return WidgetFit(style, session, cap, price, slot, stacked)
        }
        val tallness = ((rowHeight(true) - 35f) / 21f).coerceIn(0f, 1f)
        val styles = if (tallness > 0) {
            val candidates = buildList {
                var percent = (16f * tallness).roundToInt()
                while (percent >= 4) {
                    val scale = 1f + percent / 100f
                    val cap = (smallBase.cap * scale).roundToInt()
                    val style = smallBase.copy(
                        symbol = half(smallBase.symbol * scale), session = half(smallBase.session * scale),
                        price = half(smallBase.price * scale), change = half(smallBase.change * scale),
                        icon = half(smallBase.icon * scale), cap = cap, priceColumn = cap,
                    )
                    add(style.copy(showSessionChange = true)); add(style); percent -= 4
                }
                addAll(smallStyles)
            }
            candidates.map { it.copy(capHeight = it.capHeight + half(3.5f * tallness),
                pricePad = when { tallness >= .5f -> 1.5f; tallness >= .15f -> 1f; else -> 0f }) }
        } else smallStyles
        for ((level, style) in styles.withIndex()) {
            val fit = measure(style, false)
            val need = minOf(widest(FitWeight.BOLD, style.symbol) { it.ticker.symbol }, ceil(3 * style.symbol * density).toInt())
            if (need <= fit.symbolPx) {
                val extra = ((fit.symbolPx - need) / density).toInt()
                val w = minOf(chartWidth + (12 * tallness).roundToInt(), style.sparkWidth + extra)
                val h = if (tallness == 0f) style.sparkHeight else maxOf(style.sparkHeight, minOf((15 + 6 * tallness).roundToInt(), (w * 15f / 28f).roundToInt()))
                return if (w == style.sparkWidth && h == style.sparkHeight) fit else measure(style.copy(sparkWidth = w, sparkHeight = h), false)
            }
            if (level == styles.lastIndex) return fit
        }
        error("empty")
    }

    @Test fun rowCountsUnchanged() {
        val expected = mapOf(
            (132 to 140) to 4, (196 to 156) to 4,
            (168 to 162) to 5, (152 to 180) to 5, (168 to 200) to 5,
            (132 to 200) to 5, (132 to 240) to 5, (152 to 240) to 5,
            (168 to 260) to 5, (196 to 300) to 5, (220 to 360) to 5,
            (257 to 217) to 5, (272 to 234) to 5,
        )
        for (r in listOf(24f, 28f)) for ((dim, count) in expected) {
            val cell = Cell(dim.first, dim.second, WidgetSize.Small, r)
            val expectedForR = if (r == 24f && dim == (196 to 156)) 5 else count
            assertEquals("$dim R=$r", expectedForR, cell.visibleRows(true))
            assertEquals("$dim R=$r regular", expectedForR, cell.visibleRows(false))
        }
    }

    @Test fun noOverflowOrClipAtAnyWindow() {
        for (density in listOf(2.625f, 3.0f)) for (fourDigit in listOf(false, true)) for (ibkr in listOf(true, false)) {
            val data = entries(fourDigit, ibkr)
            val m: (FitWeight, Float, String) -> Float = { w, fs, t -> robotoAdvance(w, fs, t, density) }
            for ((w, h) in windows) {
                val cell = Cell(w, h, WidgetSize.Small, 28f)
                val fit = cell.fitWith(data, density, m)
                val s = fit.style
                val widestSym = data.maxOf { ceil(m(FitWeight.BOLD, s.symbol, it.ticker.symbol)).toInt() }
                val need = minOf(widestSym, ceil(3 * s.symbol * density).toInt())
                assertTrue("$w x $h d=$density 4d=$fourDigit: symbolPx=${fit.symbolPx} < need=$need", fit.symbolPx >= need)
                val widestPrice = data.maxOf { ceil(m(FitWeight.SEMIBOLD, s.price, formatPrice(it.quote?.price))).toInt() }
                assertTrue("$w x $h price overflow", widestPrice <= fit.pricePx)
                val widestChange = data.maxOf { ceil(m(FitWeight.SEMIBOLD, s.change, it.change)).toInt() }
                assertTrue("$w x $h cap overflow", widestChange + 2 * (s.capPad * density).roundToInt() <= fit.capPx)
                val middle = if (fit.stacked) (s.sparkWidth * density).roundToInt()
                else fit.sessionPx + (if (fit.sessionPx > 0) (s.symbolGap * density).roundToInt() else 0) + (s.sparkWidth * density).roundToInt()
                val totalPx = 2 * (cell.horizontal * density).roundToInt() + fit.symbolPx + middle +
                    (s.chartGap * density).roundToInt() + (s.priceGap * density).roundToInt() + fit.pricePx
                assertTrue("$w x $h width overflow: $totalPx > ${(w * density).roundToInt()}", totalPx <= (w * density).roundToInt() + 1)
                if (fit.scale >= 1f) {
                    assertTrue("$w x $h contentHeight=${s.contentHeight()} > rh-4=${cell.rowHeight(true) - 4f}",
                        s.contentHeight() <= cell.rowHeight(true) - 4f + 0.01f)
                }
            }
        }
    }

    @Test fun gapIsAtMostSixDp() {
        for (density in listOf(2.625f, 3.0f)) for (fourDigit in listOf(false, true)) {
            val data = entries(fourDigit, true)
            val m: (FitWeight, Float, String) -> Float = { w, fs, t -> robotoAdvance(w, fs, t, density) }
            for ((w, h) in windows) {
                val cell = Cell(w, h, WidgetSize.Small, 28f)
                val fit = cell.fitWith(data, density, m)
                assertTrue("$w x $h d=$density 4d=$fourDigit gap=${fit.gapDp}", fit.gapDp <= 6.0f)
            }
        }
    }

    @Test fun foldCellsGrowFonts() {
        val density = 2.625f
        val data = entries(false, true)
        val m: (FitWeight, Float, String) -> Float = { w, fs, t -> robotoAdvance(w, fs, t, density) }
        val inner = Cell(257, 217, WidgetSize.Small, 28f).fitWith(data, density, m)
        assertTrue("inner sym=${inner.style.symbol}", inner.style.symbol in 15.0f..16.5f)
        assertTrue("inner change", inner.style.showSessionChange)
        val cover = Cell(272, 234, WidgetSize.Small, 28f).fitWith(data, density, m)
        assertTrue("cover sym=${cover.style.symbol}", cover.style.symbol in 16.0f..17.0f)
        assertTrue("cover change", cover.style.showSessionChange)
    }

    @Test fun neverSmallerThanF497711() {
        for (density in listOf(2.625f, 3.0f)) for (fourDigit in listOf(false, true)) {
            val data = entries(fourDigit, true)
            val m: (FitWeight, Float, String) -> Float = { w, fs, t -> robotoAdvance(w, fs, t, density) }
            for ((w, h) in windows) {
                val cell = Cell(w, h, WidgetSize.Small, 28f)
                val before = cell.legacyFit(data, density, m)
                val after = cell.fitWith(data, density, m)
                assertTrue("$w x $h sym regressed: ${after.style.symbol} < ${before.style.symbol}",
                    after.style.symbol >= before.style.symbol)
                assertTrue("$w x $h price regressed: ${after.style.price} < ${before.style.price}",
                    after.style.price >= before.style.price)
            }
        }
    }

    @Test fun monotonicInWidth() {
        val density = 2.625f
        val data = entries(false, true)
        val m: (FitWeight, Float, String) -> Float = { w, fs, t -> robotoAdvance(w, fs, t, density) }
        var prevSym = 0f
        var prevChange = false
        for (w in 132..300 step 4) {
            val fit = Cell(w, 240, WidgetSize.Small, 28f).fitWith(data, density, m)
            val sym = fit.style.symbol
            val chg = fit.style.showSessionChange
            if (chg == prevChange || !chg) {
                assertTrue("w=$w sym=$sym < prev=$prevSym (chg=$chg)", sym >= prevSym)
            } else {
                // Turning on session change % may trade at most PREFER_CHANGE (2.0sp) of symbol size.
                assertTrue("w=$w sym=$sym dropped > 2sp when enabling change (prev=$prevSym)", sym >= prevSym - 2.0f)
            }
            prevSym = sym
            prevChange = chg
        }
    }

    @Test fun verticallyFullCellsDoNotGrow() {
        val density = 2.625f
        val data = entries(false, true)
        val m: (FitWeight, Float, String) -> Float = { w, fs, t -> robotoAdvance(w, fs, t, density) }
        val cell = Cell(168, 162, WidgetSize.Small, 28f)
        val after = cell.fitWith(data, density, m)
        val before = cell.legacyFit(data, density, m)
        assertEquals(before.style.symbol, after.style.symbol, 0f)
    }

    @Test fun sparklineKeptAtEverySize() {
        val density = 2.625f
        for (fourDigit in listOf(false, true)) {
            val data = entries(fourDigit, true)
            val m: (FitWeight, Float, String) -> Float = { w, fs, t -> robotoAdvance(w, fs, t, density) }
            for ((w, h) in windows) {
                val fit = Cell(w, h, WidgetSize.Small, 28f).fitWith(data, density, m)
                val s = fit.style
                assertTrue("$w x $h sparkW=${s.sparkWidth}", s.sparkWidth in 16..40)
                val minH = if (fit.stacked) 11 else 13
                assertTrue("$w x $h sparkH=${s.sparkHeight}", s.sparkHeight in minH..21)
            }
        }
    }
}
