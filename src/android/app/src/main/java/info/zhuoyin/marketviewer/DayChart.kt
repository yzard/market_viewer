package info.zhuoyin.marketviewer

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.*
import kotlin.math.abs

internal data class GutterTag(val kind: Kind, val text: String, val centerY: Float, val bounds: Rect = Rect.Zero) {
    enum class Kind { REFERENCE, NOW, CROSSHAIR }
}

internal val GutterTagsKey = SemanticsPropertyKey<List<GutterTag>>("GutterTags")

/** Font metrics + width measurement for one label style. ascent < 0. */
internal class LabelMetrics(val ascent: Float, val descent: Float, val measure: (String) -> Float) {
    companion object {
        fun of(paint: Paint) = paint.fontMetrics.let { m -> LabelMetrics(m.ascent, m.descent) { paint.measureText(it) } }
    }
}

internal data class AxisTick(val value: Double, val text: String, val baseline: Float, val bounds: Rect, val visible: Boolean)
internal val AxisTicksKey = SemanticsPropertyKey<List<AxisTick>>("AxisTicks")

internal fun labelBox(text: String, baseline: Float, right: Float, m: LabelMetrics) =
    Rect(right - m.measure(text), baseline + m.ascent, right, baseline + m.descent)

/** Adds `bounds` to every tag (geometry in round8h §1.3). */
internal fun withBounds(
    tags: List<GutterTag>,
    gutterLeft: Float,
    right: Float,
    half: Float,
    nowOffset: Float,
    now: LabelMetrics,
): List<GutterTag> = tags.map { t ->
    t.copy(bounds = when (t.kind) {
        GutterTag.Kind.NOW -> labelBox(t.text, t.centerY - nowOffset, right, now)
        else -> Rect(gutterLeft, t.centerY - half, right, t.centerY + half)
    })
}

internal fun axisTicks(
    values: List<Double>,
    y: (Double) -> Float,
    baselineShift: Float,
    right: Float,
    m: LabelMetrics,
    tags: List<GutterTag>,
    margin: Float,
): List<AxisTick> = values.map { v ->
    val text = formatPrice(v)
    val baseline = y(v) + baselineShift
    val box = labelBox(text, baseline, right, m)
    AxisTick(v, text, baseline, box, tags.none { box.inflate(margin).overlaps(it.bounds) })
}

internal fun gutterTags(
    reference: Double?,
    liveMark: Double?,
    scrubPrice: Double?,
    y: (Double) -> Float,
    pane: Float,
    half: Float,
    nowLabel: String = "Now",
): List<GutterTag> {
    fun clamp(v: Float) = v.coerceIn(half, (pane - half).coerceAtLeast(half))
    if (scrubPrice != null) {
        return listOf(GutterTag(GutterTag.Kind.CROSSHAIR, formatPrice(scrubPrice), clamp(y(scrubPrice))))
    }
    return buildList {
        if (reference != null) add(GutterTag(GutterTag.Kind.REFERENCE, formatPrice(reference), clamp(y(reference))))
        if (liveMark != null) {
            val ny = clamp(y(liveMark))
            if (none { abs(it.centerY - ny) < 2 * half }) {
                add(GutterTag(GutterTag.Kind.NOW, nowLabel, ny))
            }
        }
    }
}

private data class Band(val session: Session, val start: Long, val end: Long, val name: String)

// Timestamps are sorted once per series update. Ties select the earlier sample.
internal fun List<Long>.nearestTime(stamp: Long): Long? {
    val index = binarySearch(stamp)
    if (index >= 0) return this[index]
    val insertion = -index - 1
    val before = getOrNull(insertion - 1) ?: return firstOrNull()
    val after = getOrNull(insertion) ?: return before
    return if (stamp - before <= after - stamp) before else after
}

@Composable
internal fun DayChart(symbol: String, history: ChartHistory, market: MarketSchedule, print: SessionPrint?,
    regular: RegularSession?, invert: Boolean, salesPending: Boolean, pageable: Boolean, historical: Boolean, dayClose: Double?, liveMark: Double?, onScrubChange: (Boolean) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val density = LocalDensity.current
    val day = market.window
    val us = market.venue.kind == CalendarKind.US
    val now = market.now.toEpochSecond()
    val bars = remember(history.bars, day, now) { history.barsIn(market) }
    val points = remember(history.sales, day, now) { history.sales.filter { market.accepts(it.time, Session.OVERNIGHT) } }
    var selection by remember(symbol,day.date) { mutableStateOf<Long?>(null) }
    val candlesByTime = remember(bars) { bars.asReversed().associateBy(Candle::time) }
    val salesByTime = remember(points) { points.asReversed().associateBy(LastSale::time) }
    val candle = selection?.let(candlesByTime::get)
    val sale = selection?.let(salesByTime::get)
    val scrubPrice = candle?.close ?: sale?.price
    val stale = market.session == Session.OVERNIGHT && staleSales(points.lastOrNull()?.time,print?.time)
    val reference = if (historical) dayClose else if (history.marketTime != null && history.marketTime < day.regular) regular?.close else regular?.previous
    val volume = remember(bars) { bars.maxOfOrNull { it.volume } ?: 0 }
    val axis = remember(volume) { VolumeAxis(volume) }
    val readout = volumeReadout(if (selection == null) bars.lastOrNull() else candle, invert)
    val prices = remember(bars, points, reference, liveMark) {
        val low = listOfNotNull(bars.minOfOrNull(Candle::low), points.minOfOrNull(LastSale::price), reference, liveMark).minOrNull()
        val high = listOfNotNull(bars.maxOfOrNull(Candle::high), points.maxOfOrNull(LastSale::price), reference, liveMark).maxOrNull()
        if (low == null || high == null) null else low..high
    }
    val scale = remember(day, history.interval, reference) { PriceScale() }.bounds(prices)
    val span = scale.endInclusive-scale.start
    val mid = (scale.start+scale.endInclusive)/2
    val completedBars = remember(bars) { bars.dropLast(1) }
    val completedSales = remember(points) { points.dropLast(1) }
    val backdrop = remember(completedBars,completedSales,points.isEmpty(),scale,volume,day,market.locale,density,
        market.session,reference,invert,p,salesPending) { ChartLayer() }
    val date = day.date.format(market.dayFormat)
    val description = if (!market.session.active && market.session != Session.PAUSED) "Last session · $date" else "$date · 1D"
    val bands = listOf(Band(Session.OVERNIGHT,day.start,day.overnightEnd,ctx.getString(R.string.chart_zone_overnight)),
        Band(Session.PRE_MARKET,day.pre,day.regular,ctx.getString(R.string.chart_zone_pre)),Band(Session.REGULAR,day.regular,day.close,ctx.getString(R.string.chart_zone_regular)),
        Band(Session.AFTER_HOURS,day.close,day.end,ctx.getString(R.string.chart_zone_post))).filter { it.end > it.start }
    val total = LocalChartHeight.current
    val nowLabel = ctx.getString(R.string.chart_now)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val twoLine = maxWidth < 350.dp || density.fontScale >= 1.2f
        val readoutHeight = remember(twoLine, density, measurer) {
            if (!twoLine) 22.dp
            else with(density) {
                measurer.measure("开 Ag", TextStyle(fontSize = 11.sp)).size.height.toDp() * 2 + 2.dp
            }
        }
        Column {
            Box(Modifier.fillMaxWidth().height(readoutHeight), contentAlignment = Alignment.CenterStart) {
                if (historical && candle == null) {
                    val delta = historicalGain(liveMark, dayClose)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Label(ctx.getString(R.string.chart_vs_close, date, formatPrice(dayClose)), 12, p.secondary)
                        Label(delta?.let { "${formatChange(it.amount, false)} (${formatChange(it.percent, true)})" } ?: "—",
                            12, if (delta == null) p.secondary else p.market(delta.amount, invert).stroke)
                    }
                } else ChartReadout(regular, candle, sale, history, historical)
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val compact = maxWidth < 345.dp
                val right = with(density) { maxWidth.toPx() }
                val tickPaint = remember(density) { Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = with(density) { 10.sp.toPx() } } }
                val tags = remember(reference, liveMark, historical, scrubPrice, mid, span, total, volume, density, nowLabel, right) {
                    with(density) {
                        val bottom = total.toPx() - 20.dp.toPx()
                        val pane = bottom - chartVolumeHeight(total, volume > 0).toPx()
                        val pad = 48.dp.toPx()
                        val half = 8.dp.toPx()
                        withBounds(
                            gutterTags(
                                reference = reference,
                                liveMark = if (historical) liveMark else null,
                                scrubPrice = scrubPrice,
                                y = { price -> pane / 2 - ((price - mid) / span).toFloat() * (pane - pad) },
                                pane = pane,
                                half = half,
                                nowLabel = nowLabel,
                            ),
                            gutterLeft = right - 44.dp.toPx(),
                            right = right,
                            half = half,
                            nowOffset = 2.dp.toPx(),
                            now = LabelMetrics.of(tickPaint),
                        )
                    }
                }
                val ticks = remember(prices != null, mid, span, total, volume, density, right, tags) {
                    if (prices == null) emptyList()
                    else with(density) {
                        val bottom = total.toPx() - 20.dp.toPx()
                        val pane = bottom - chartVolumeHeight(total, volume > 0).toPx()
                        val pad = 48.dp.toPx()
                        axisTicks(
                            values = (0..3).map { mid + span * (.5 - it / 3.0) },
                            y = { price -> pane / 2 - ((price - mid) / span).toFloat() * (pane - pad) },
                            baselineShift = 0f,
                            right = right,
                            m = LabelMetrics.of(tickPaint),
                            tags = tags,
                            margin = 2.dp.toPx(),
                        )
                    }
                }
                val stamps by rememberUpdatedState(remember(candlesByTime, salesByTime) { (candlesByTime.keys + salesByTime.keys).sorted() })
                val canPage by rememberUpdatedState(pageable)
                val scrub by rememberUpdatedState(onScrubChange)
                val haptic = LocalHapticFeedback.current
                Canvas(Modifier.fillMaxWidth().height(total).testTag("dayChartCanvas").pointerInput(symbol, day) {
                    fun select(x: Float) {
                        val width = size.width - 44.dp.toPx()
                        if (width <= 0f) return
                        val stamp = day.start + (x / width * (day.end - day.start)).toLong()
                        selection = stamps.nearestTime(stamp)?.takeIf {
                            abs(it-stamp) <= (day.end-day.start)*12.dp.toPx()/width
                        }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var position = down.position
                        if (canPage) {
                            val aborted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis.coerceIn(300L, 500L)) {
                                do {
                                    val move = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                    position = move.position
                                    if (!move.pressed || move.isConsumed || (position - down.position).getDistance() >= viewConfiguration.touchSlop) break
                                } while (awaitPointerEvent(PointerEventPass.Final).changes.none { it.isConsumed })
                                true
                            }
                            if (aborted == true) return@awaitEachGesture
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        try {
                            scrub(true)
                            select(position.x)
                            while (true) {
                                val touch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!touch.pressed) break
                                select(touch.position.x)
                                touch.consume()
                            }
                        } finally {
                            selection = null
                            scrub(false)
                        }
                    }
                }.semantics {
                    this[GutterTagsKey] = tags
                    this[AxisTicksKey] = ticks
                    contentDescription = if (market.chinese) "$symbol 1日K线图，$date，${bars.size} 根K线，${points.size} 笔纳斯达克成交" else "Candlestick chart for $symbol, 1D range, $description, ${bars.size} candles, ${points.size} Nasdaq last sale points" +
                        (points.lastOrNull()?.let { ", last ${market.timeLabel(it.time,"h:mm a")}, header ${print?.let { q -> market.timeLabel(q.time,"h:mm:ss a") }}, stale $stale" } ?: "") +
                        (points.firstOrNull()?.let { ", first ${market.timeLabel(it.time,"EEE h:mm a z")} at ${formatPrice(it.price)}" } ?: "")
                    if (volume > 0) stateDescription = "${readout.title} ${readout.value}"
                }) {
                    val width = size.width - 44.dp.toPx()
                    val bottom = size.height - 20.dp.toPx()
                    val pane = bottom - chartVolumeHeight(total, volume > 0).toPx()
                    val plot = volumePlot(axis, pane, bottom)
                    fun x(t: Long) = width * ((t-day.start).toDouble()/(day.end-day.start)).toFloat()
                    fun y(price: Double) = pane/2 - ((price-mid)/span).toFloat()*(pane-48.dp.toPx())
                    val grid = Color(p.divider)
                    val dashed = PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(),2.5.dp.toPx()))
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                    val semibold = if (android.os.Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, 600, false) else Typeface.DEFAULT_BOLD
                    fun label(s: String, left: Float, baseline: Float, color: Int, sp: Int, align: Paint.Align = Paint.Align.LEFT, bold: Boolean = false) {
                        paint.color = color
                        paint.textSize = sp.sp.toPx()
                        paint.textAlign = align
                        paint.typeface = if (bold) semibold else Typeface.DEFAULT
                        drawContext.canvas.nativeCanvas.drawText(s,left,baseline,paint)
                        if (bold) paint.typeface = Typeface.DEFAULT
                    }
                    fun bandLabel(band: Band, marker: Float? = null) {
                        val left = x(band.start)
                        val right = x(band.end)
                        val name = if (market.chinese) band.session.title(ctx)
                            else if (band.session == Session.OVERNIGHT && right-left < 58.dp.toPx()) "NIGHT" else band.name
                        paint.textSize = 9.sp.toPx()
                        val labelWidth = paint.measureText(name)
                        val labelX = if (marker != null && marker < left+labelWidth+5.dp.toPx() && marker+labelWidth+5.dp.toPx() < right)
                            marker+4.dp.toPx() else left+3.dp.toPx()
                        label(name,labelX,11.sp.toPx(),band.session.tint(p),9)
                    }
                    val body = (x(day.start + if (history.interval == "15m") 900 else 300)*.7f).coerceIn(1f,8.dp.toPx())
                    fun android.graphics.Canvas.candle(bar: Candle, brush: Paint) {
                        val left = x(bar.time)
                        val color = p.market(bar.close-bar.open,invert).stroke
                        brush.color = color
                        brush.alpha = if (bar.time in day.regular until day.close) 255 else 224
                        brush.strokeWidth = 1.dp.toPx()
                        drawLine(left,y(bar.high),left,y(bar.low),brush)
                        val top = minOf(y(bar.open),y(bar.close))
                        drawRect(left-body/2,top,left+body/2,top+abs(y(bar.open)-y(bar.close)).coerceAtLeast(1.dp.toPx()),brush)
                        if (bar.volume > 0 && volume > 0) {
                            val h = plot.height(bar.volume).coerceAtLeast(1f)
                            brush.alpha = 105
                            drawRect(left-body/2,plot.base-h,left+body/2,plot.base,brush)
                        }
                    }
                    val original = drawContext.canvas
                    backdrop.draw(original.nativeCanvas,size.width.toInt(),size.height.toInt()) { target ->
                        drawContext.canvas = androidx.compose.ui.graphics.Canvas(target)
                        try {
                            for (band in bands) {
                                val left = x(band.start)
                                val right = x(band.end)
                                val colors = band.session.colors(p)
                                if (band.session != Session.REGULAR) {
                                    val fill = Color(colors.chart)
                                    drawRect(fill.copy(alpha = fill.alpha * if (band.start > now) .65f else 1f),Offset(left,0f),Size(right-left,bottom))
                                }
                                drawLine(Color(colors.divider),Offset(left,0f),Offset(left,bottom),.75.dp.toPx(),pathEffect = dashed)
                                if (band.session != Session.OVERNIGHT || market.session != Session.OVERNIGHT) bandLabel(band)
                            }
                            if (prices != null) for (i in 0..3) {
                                val value = mid + span*(.5-i/3.0)
                                val level = y(value)
                                drawLine(grid,Offset(0f,level),Offset(width,level),.5.dp.toPx())
                            }
                            if (volume > 0) {
                                drawLine(grid, Offset(0f,pane), Offset(width,pane), .5.dp.toPx())
                                drawVolumeGrid(plot, width, p)
                            }
                            if (reference != null) {
                                val level = y(reference)
                                drawLine(Color(p.baseline),Offset(0f,level),Offset(width,level),.8.dp.toPx(),pathEffect = dashed)
                            }
                            clipRect(right = width,bottom = bottom) {
                                completedBars.forEach { drawContext.canvas.nativeCanvas.candle(it,paint) }
                                val tint = Color(Session.OVERNIGHT.tint(p))
                                for (i in 1 until completedSales.size) {
                                    val a = points[i-1]
                                    val b = points[i]
                                    if (b.time-a.time <= 300) drawLine(tint,Offset(x(a.time),y(a.price)),Offset(x(b.time),y(b.price)),1.5.dp.toPx())
                                }
                                completedSales.forEachIndexed { i,point ->
                                    if ((i == 0 || point.time-points[i-1].time > 300) &&
                                        (i < completedSales.lastIndex && points[i+1].time-point.time > 300))
                                        drawCircle(tint,2.5.dp.toPx(),Offset(x(point.time),y(point.price)))
                                }
                                if (!salesPending && us && points.isEmpty() && bars.none { it.time in day.start until day.overnightEnd }) {
                                    label(if (historical) ctx.getString(R.string.chart_no_overnight) else if (market.session == Session.OVERNIGHT) ctx.getString(R.string.chart_hint_no_prints_active) else ctx.getString(R.string.chart_hint_no_prints_done),
                                        3.dp.toPx(),pane - 8.dp.toPx(),p.secondary,9)
                                }
                                if (market.session == Session.PAUSED && us) {
                                    val edge = x(day.end)
                                    clipRect(left = edge-8.dp.toPx(),right = edge) {
                                        drawRect(Color(if (p.dark) 0x0dffffff else 0x08000000))
                                        var level = 0f
                                        while (level < bottom+8.dp.toPx()) {
                                            drawLine(Color(if (p.dark) 0x24ffffff else 0x1f000000),Offset(edge-8.dp.toPx(),level),Offset(edge,level-8.dp.toPx()),1.dp.toPx())
                                            level += 6.dp.toPx()
                                        }
                                    }
                                }
                            }
                            val ticks = (listOf(day.start,day.pre,day.regular,day.close,day.end)).distinct()
                            ticks.forEachIndexed { i,t ->
                                val full = market.timeLabel(t,if (market.timeLabel(t,"mm") == "00") "h a" else "h:mm")
                                val time = if (market.chinese && compact) full.removeSuffix(":00").removePrefix("0") else if (compact) full.replace(" AM","a").replace(" PM","p") else full
                                label(time,x(t),size.height-3.dp.toPx(),p.secondary,10,
                                    when(i) { 0 -> Paint.Align.LEFT; ticks.lastIndex -> Paint.Align.RIGHT; else -> Paint.Align.CENTER })
                            }
                            label(market.zoneLabel(now, true),size.width,size.height-3.dp.toPx(),p.secondary,10,Paint.Align.RIGHT)
                        } finally { drawContext.canvas = original }
                    }
                    if (historical && liveMark != null) {
                        drawLine(Color(p.accent), Offset(0f,y(liveMark)),Offset(width,y(liveMark)),1.dp.toPx(),pathEffect = dashed)
                    }
                    clipRect(right = width,bottom = bottom) {
                        val nightTint = Color(Session.OVERNIGHT.tint(p))
                        points.lastOrNull()?.let { last ->
                            val tail = Offset(x(last.time), y(last.price))
                            completedSales.lastOrNull()?.let { previous ->
                                val before = Offset(x(previous.time), y(previous.price))
                                if (last.time-previous.time <= 300) drawLine(nightTint, before, tail, 1.5.dp.toPx())
                                else if (completedSales.size == 1 || previous.time-completedSales[completedSales.lastIndex-1].time > 300)
                                    drawCircle(nightTint, 2.5.dp.toPx(), before)
                            }
                            drawCircle(nightTint, 2.5.dp.toPx(), tail)
                        }
                        if (market.session == Session.OVERNIGHT) {
                            val edge = x(print?.time ?: now)
                            drawRect(nightTint.copy(alpha = .06f),size = Size(edge,bottom))
                            drawLine(nightTint,Offset(edge,0f),Offset(edge,bottom),1.25.dp.toPx())
                            drawCircle(nightTint,2.dp.toPx(),Offset(edge,2.dp.toPx()))
                            bands.firstOrNull { it.session == Session.OVERNIGHT }?.let { bandLabel(it, edge) }
                        }
                        bars.lastOrNull()?.let { drawContext.canvas.nativeCanvas.candle(it,paint) }
                        selection?.let {
                            drawVerticalCursor(x(it), pane, bottom, plot, p, dashed)
                            if (volume > 0 && candle != null) drawSelectedVolume(plot, candle, x(it), body, readout)
                            scrubPrice?.let { price ->
                                val cy = y(price)
                                drawLine(Color(p.secondary),Offset(0f,cy),Offset(width,cy),.75.dp.toPx(),pathEffect = dashed)
                            }
                        }
                    }
                    if (volume > 0) drawVolumeReadout(readout, pane, p)
                    // Right-axis tick labels and gutter tags drawn live outside clipRect;
                    // colliding ticks are hidden and reference/Now are hidden while scrubbing.
                    for (t in ticks) if (t.visible) label(t.text, size.width, t.baseline, p.secondary, 10, Paint.Align.RIGHT)
                    for (tag in tags) {
                        when (tag.kind) {
                            GutterTag.Kind.REFERENCE -> {
                                drawRect(Color(p.elevated), Offset(width, tag.centerY - 8.dp.toPx()), Size(size.width - width, 16.dp.toPx()))
                                label(tag.text, size.width - 1.dp.toPx(), tag.centerY + 3.dp.toPx(), p.text, 10, Paint.Align.RIGHT)
                            }
                            GutterTag.Kind.NOW -> {
                                label(tag.text, size.width, tag.centerY - 2.dp.toPx(), p.accent, 10, Paint.Align.RIGHT)
                            }
                            GutterTag.Kind.CROSSHAIR -> {
                                drawRoundRect(Color(p.text), Offset(width, tag.centerY - 8.dp.toPx()),
                                    Size(size.width - width, 16.dp.toPx()), CornerRadius(4.dp.toPx()))
                                label(tag.text, size.width - 2.dp.toPx(), tag.centerY + 3.dp.toPx(), p.canvas, 10, Paint.Align.RIGHT, bold = true)
                            }
                        }
                    }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                val compact = maxWidth < 360.dp
                val caption = when {
                    salesPending && points.isEmpty() -> ctx.getString(R.string.chart_cap_loading_overnight)
                    market.session == Session.OVERNIGHT && points.isNotEmpty() -> ctx.getString(R.string.chart_cap_nasdaq_through,market.timeLabel(points.last().time,"h:mm a"))
                    market.session == Session.OVERNIGHT && bars.isEmpty() -> ctx.getString(R.string.chart_cap_no_overnight)
                    market.session == Session.PAUSED && us -> ctx.getString(R.string.chart_cap_pause)
                    market.session == Session.CLOSED_HOLIDAY && us -> ctx.getString(R.string.chart_cap_holiday,market.reason(ctx))
                    market.session == Session.CLOSED_WEEKEND && us -> ctx.getString(R.string.chart_cap_weekend)
                    points.isNotEmpty() -> ctx.getString(R.string.chart_cap_nasdaq_yahoo)
                    us && bars.isEmpty() -> ctx.getString(R.string.chart_cap_no_overnight)
                    us -> ctx.getString(R.string.chart_cap_yahoo_no_nasdaq)
                    else -> ctx.getString(R.string.chart_cap_yahoo_intraday)
                }
                val source: @Composable () -> Unit = {
                    Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (stale) Spacer(Modifier.size(5.dp).background(Color(if (p.dark) 0xffffb340 else 0xff8a5a00),CircleShape))
                        if (market.session == Session.PAUSED && us) Canvas(Modifier.size(8.dp)) {
                            clipRect { for (i in -2..2) drawLine(Color(p.secondary),Offset(size.width*i/2,size.height),
                                Offset(size.width*(i/2f+1),0f),1.dp.toPx()) }
                        }
                        Label(caption,11,if (stale) Session.PAUSED.tint(p) else p.secondary,
                            weight = if (stale) FontWeight.SemiBold else FontWeight.Medium)
                    }
                }
                val legend: @Composable () -> Unit = {
                    Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (band in bands.filter { it.session != Session.REGULAR }) {
                            Spacer(Modifier.size(8.dp).background(Color(band.session.colors(p).background),RoundedCornerShape(2.dp))
                                .border(.5.dp,Color(band.session.colors(p).border),RoundedCornerShape(2.dp)))
                            Label(if (market.chinese) band.session.title(ctx) else if (compact && band.session == Session.OVERNIGHT) "Night" else band.name.lowercase().replaceFirstChar { it.uppercase() },10,p.secondary)
                        }
                    }
                }
                if (maxWidth < 345.dp || LocalDensity.current.fontScale >= 1.2f) Column { source(); legend() }
                else Row(Modifier.fillMaxWidth().heightIn(min = 18.dp),verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) { source(); legend() }
            }
        }
    }
}


private class ChartLayer {
    private val picture = android.graphics.Picture()
    fun draw(canvas: android.graphics.Canvas, width: Int, height: Int, record: (android.graphics.Canvas) -> Unit) {
        if (picture.width != width || picture.height != height) {
            val target = picture.beginRecording(width,height)
            try { record(target) } finally { picture.endRecording() }
        }
        canvas.drawPicture(picture)
    }
}
