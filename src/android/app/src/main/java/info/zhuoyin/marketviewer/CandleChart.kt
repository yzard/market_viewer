package info.zhuoyin.marketviewer

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.abs

internal fun ohlcText(open: Double?, high: Double?, low: Double?, close: Double?) =
    "O ${formatPrice(open)}  H ${formatPrice(high)}  L ${formatPrice(low)}  C ${formatPrice(close)}"

internal fun readoutText(regular: RegularSession?, candle: Candle?, sale: LastSale?) = when {
    candle != null -> ohlcText(candle.open,candle.high,candle.low,candle.close)
    sale != null -> "Last ${formatPrice(sale.price)}"
    else -> ohlcText(regular?.open,regular?.high,regular?.low,regular?.close)
}

@Composable
internal fun ChartReadout(regular: RegularSession?, candle: Candle?, sale: LastSale?, history: ChartHistory, historical: Boolean = false) {
    val locale = LocalAppLocale.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val ohlc = if (sale != null && candle == null) ctx.getString(R.string.chart_last_sale,formatPrice(sale.price))
        else ctx.getString(R.string.chart_ohlc_fmt,formatPrice(candle?.open ?: regular?.open),formatPrice(candle?.high ?: regular?.high),
            formatPrice(candle?.low ?: regular?.low),formatPrice(candle?.close ?: regular?.close))
    val readoutLabel = when {
        candle != null -> ctx.getString(R.string.chart_readout_candle,history.timeLabel(candle.time,if (history.range == ChartRange.Day && !historical) "h:mm a" else "MMM d h:mm a",locale))
        sale != null -> ctx.getString(R.string.chart_readout_sale,history.timeLabel(sale.time,"h:mm a",locale))
        else -> regular?.label ?: ctx.getString(R.string.stats_unavailable)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 350.dp || LocalDensity.current.fontScale >= 1.2f) Column {
            Label(ohlc,11,p.secondary)
            Label(readoutLabel,11,p.secondary)
        } else Row(Modifier.fillMaxWidth().height(22.dp),horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Label(ohlc,11,p.secondary)
            Label(readoutLabel,11,p.secondary)
        }
    }
}

@Composable
internal fun CandleChart(symbol: String, history: ChartHistory, regular: RegularSession?, invert: Boolean) {
    val locale = LocalAppLocale.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val density = LocalDensity.current
    val bars = history.bars
    var selected by remember(history) { mutableStateOf<Int?>(null) }
    val total = LocalChartHeight.current
    val volume = remember(bars) { bars.maxOf(Candle::volume) }
    val axis = remember(volume) { VolumeAxis(volume) }
    val readout = volumeReadout(bars[selected ?: bars.lastIndex], invert)
    val low = remember(bars) { bars.minOf(Candle::low) }
    val high = remember(bars) { bars.maxOf(Candle::high) }
    val span = (high - low).coerceAtLeast(high * .0001)
    val mid = (high + low) / 2
    val base = history.previous?.takeIf { history.range == ChartRange.Day && it in low..high }
    val scrubPrice = selected?.let { bars[it].close }
    Column {
        ChartReadout(regular,selected?.let { bars[it] },null,history)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val right = with(density) { maxWidth.toPx() }
            val tickPaint = remember(density) { Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = with(density) { 11.sp.toPx() } } }
            val nowPaint = remember(density) { Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = with(density) { 10.sp.toPx() } } }
            val tags = remember(base, scrubPrice, mid, span, total, volume, density, right) {
                with(density) {
                    val bottom = total.toPx() - 20.dp.toPx()
                    val pane = bottom - chartVolumeHeight(total, volume > 0).toPx()
                    val pad = 16.dp.toPx()
                    val half = 8.dp.toPx()
                    withBounds(
                        gutterTags(
                            reference = base,
                            liveMark = null,
                            scrubPrice = scrubPrice,
                            y = { value -> pane / 2 - ((value - mid) / span).toFloat() * (pane - pad) },
                            pane = pane,
                            half = half,
                        ),
                        gutterLeft = right - 48.dp.toPx(),
                        right = right,
                        half = half,
                        nowOffset = 2.dp.toPx(),
                        now = LabelMetrics.of(nowPaint),
                    )
                }
            }
            val ticks = remember(mid, span, total, volume, density, right, tags) {
                with(density) {
                    val bottom = total.toPx() - 20.dp.toPx()
                    val pane = bottom - chartVolumeHeight(total, volume > 0).toPx()
                    val pad = 16.dp.toPx()
                    axisTicks(
                        values = (0..3).map { mid + span * (.5 - it / 3.0) },
                        y = { value -> pane / 2 - ((value - mid) / span).toFloat() * (pane - pad) },
                        baselineShift = tickPaint.textSize / 3f,
                        right = right,
                        m = LabelMetrics.of(tickPaint),
                        tags = tags,
                        margin = 2.dp.toPx(),
                    )
                }
            }
            Canvas(Modifier.fillMaxWidth().height(total).testTag("candleChartCanvas").pointerInput(bars) {
                val width = size.width - 48.dp.toPx()
                fun select(x: Float) { selected = if (x in 0f..width) (x / width * bars.size).toInt().coerceIn(bars.indices) else null }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    select(down.position.x)
                    do {
                        val touch = awaitPointerEvent().changes.first()
                        if (touch.pressed) select(touch.position.x)
                    } while (touch.pressed && !touch.isConsumed)
                    selected = null
                }
            }.semantics {
                this[GutterTagsKey] = tags
                this[AxisTicksKey] = ticks
                contentDescription = if (locale.language == "zh") "$symbol ${history.range.title(ctx)}K线图，${bars.size} 根K线" else "Candlestick chart for $symbol, ${history.range.label} range, ${bars.size} candles"
                if (volume > 0) stateDescription = "${readout.title} ${readout.value}"
            }) {
                val width = size.width - 48.dp.toPx()
                val bottom = size.height - 20.dp.toPx()
                val pane = bottom - chartVolumeHeight(total, volume > 0).toPx()
                val plot = volumePlot(axis, pane, bottom)
                val slot = width / bars.size
                val body = (slot * .64f).coerceIn(2.dp.toPx(), 10.dp.toPx()).coerceAtMost((slot - 1.dp.toPx()).coerceAtLeast(1f))
                fun y(value: Double) = pane / 2 - ((value - mid) / span).toFloat() * (pane - 16.dp.toPx())
                val grid = Color(if (p.dark) 0xff1f1f22 else 0xffebebf0)
                val dashed = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()))
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.secondary; textSize = 11.sp.toPx() }
                val semibold = if (android.os.Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, 600, false) else Typeface.DEFAULT_BOLD
                fun label(text: String, x: Float, baseline: Float, align: Paint.Align) {
                    paint.textAlign = align
                    drawContext.canvas.nativeCanvas.drawText(text, x, baseline, paint)
                }
                val session = history.regular
                if (history.range == ChartRange.Day && session != null) {
                    val shade = Color(if (p.dark) 0x14a277ff else 0x0f6001d2)
                    listOf(0 to bars.takeWhile { it.time < session.first }.size,
                        bars.indexOfFirst { it.time > session.last }.let { if (it < 0) bars.size else it } to bars.size).forEach { (a,b) ->
                        if (a < b) {
                            drawRect(shade, Offset(a*slot, 0f), Size((b-a)*slot, bottom))
                            val edge = if (a == 0) b*slot else a*slot
                            drawLine(Color(p.yahoo).copy(alpha = .25f), Offset(edge,0f), Offset(edge,bottom), .5.dp.toPx(), pathEffect = dashed)
                        }
                    }
                }
                for (i in 0..3) {
                    val value = mid + span * (.5 - i / 3.0)
                    val level = y(value)
                    drawLine(grid, Offset(0f, level), Offset(width, level), .5.dp.toPx())
                    val index = bars.lastIndex * i / 3
                    val x = (index + .5f) * slot
                    drawLine(grid, Offset(x, 0f), Offset(x, bottom), .5.dp.toPx(), pathEffect = dashed)
                    label(history.axisLabel(symbol,bars[index].time,locale), x, size.height - 3.dp.toPx(),
                        when (i) { 0 -> Paint.Align.LEFT; 3 -> Paint.Align.RIGHT; else -> Paint.Align.CENTER })
                }
                if (base != null) {
                    val pos = y(base)
                    drawLine(Color(p.baseline), Offset(0f,pos), Offset(width,pos), 1.dp.toPx(), pathEffect = dashed)
                }
                if (volume > 0) {
                    drawLine(grid, Offset(0f,pane), Offset(width,pane), .5.dp.toPx())
                    drawVolumeGrid(plot, width, p)
                }
                bars.forEachIndexed { index, bar ->
                    val x = (index + .5f) * slot
                    val change = if (bar.open != bar.close) bar.close - bar.open
                        else if (bar.close >= (bars.getOrNull(index-1)?.close ?: history.previous ?: bar.close)) 1.0 else 0.0
                    val color = Color(p.market(change, invert).stroke)
                    val wick = if (body < 3.dp.toPx()) 1.dp else 1.2.dp
                    drawLine(color, Offset(x,y(bar.high)), Offset(x,y(bar.low)), wick.toPx(), StrokeCap.Round)
                    val h = abs(y(bar.open)-y(bar.close)).coerceAtLeast(1.5.dp.toPx())
                    drawRoundRect(color, Offset(x-body/2,(y(bar.open)+y(bar.close)-h)/2), Size(body,h),
                        CornerRadius((if (body < 4.dp.toPx()) .5.dp else 1.dp).toPx()))
                    if (bar.volume > 0) {
                        val barHeight = plot.height(bar.volume).coerceAtLeast(1f)
                        drawRect(color.copy(alpha = if (p.dark) .42f else .36f),
                            Offset(x-body/2,plot.base-barHeight), Size(body,barHeight))
                    }
                }
                selected?.let { i ->
                    val x = (i+.5f)*slot
                    val cy = y(bars[i].close)
                    drawVerticalCursor(x, pane, bottom, plot, p, dashed)
                    if (volume > 0) drawSelectedVolume(plot, bars[i], x, body, readout)
                    drawLine(Color(p.secondary),Offset(0f,cy),Offset(width,cy),.75.dp.toPx(),pathEffect = dashed)
                }
                for (t in ticks) if (t.visible) label(t.text, size.width, t.baseline, Paint.Align.RIGHT)
                for (tag in tags) {
                    when (tag.kind) {
                        GutterTag.Kind.REFERENCE -> {
                            drawRoundRect(Color(p.elevated), Offset(width, tag.centerY - 8.dp.toPx()),
                                Size(size.width - width, 16.dp.toPx()), CornerRadius(4.dp.toPx()))
                            label(tag.text, size.width - 2.dp.toPx(), tag.centerY + paint.textSize / 3, Paint.Align.RIGHT)
                        }
                        GutterTag.Kind.CROSSHAIR -> {
                            drawRoundRect(Color(p.text), Offset(width, tag.centerY - 8.dp.toPx()),
                                Size(size.width - width, 16.dp.toPx()), CornerRadius(4.dp.toPx()))
                            paint.color = p.canvas
                            paint.textSize = 10.sp.toPx()
                            paint.typeface = semibold
                            label(tag.text, size.width - 2.dp.toPx(), tag.centerY + 3.dp.toPx(), Paint.Align.RIGHT)
                            paint.color = p.secondary
                            paint.textSize = 11.sp.toPx()
                            paint.typeface = Typeface.DEFAULT
                        }
                        GutterTag.Kind.NOW -> Unit
                    }
                }
                if (volume > 0) drawVolumeReadout(readout, pane, p)
            }
        }
    }
}
