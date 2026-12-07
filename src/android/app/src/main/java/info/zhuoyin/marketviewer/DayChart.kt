package info.zhuoyin.marketviewer

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.abs

private data class Band(val session: Session, val start: Long, val end: Long, val name: String)

@Composable
internal fun DayChart(symbol: String, history: ChartHistory, market: MarketSchedule, print: SessionPrint?,
    official: Double?, invert: Boolean) {
    val p = LocalPalette.current
    val day = market.window
    val us = market.venue.kind == CalendarKind.US
    val now = market.now.toEpochSecond()
    val bars = history.barsIn(market)
    val points = history.sales.filter { market.accepts(it.time,Session.OVERNIGHT) }
    val last = bars.lastOrNull()
    val reference = if (history.marketTime != null && history.marketTime < day.regular) official else history.previous
    val volume = bars.maxOfOrNull { it.volume } ?: 0
    val date = day.date.format(tradeDayFormat)
    val description = if (!market.session.active && market.session != Session.PAUSED) "Last session · $date" else "$date · 1D"
    val bands = listOf(Band(Session.OVERNIGHT,day.start,day.overnightEnd,"OVERNIGHT"),
        Band(Session.PRE_MARKET,day.pre,day.regular,"PRE"),Band(Session.REGULAR,day.regular,day.close,"REGULAR"),
        Band(Session.AFTER_HOURS,day.close,day.end,"POST")).filter { it.end > it.start }
    Column {
        Row(Modifier.fillMaxWidth().height(24.dp),verticalAlignment = Alignment.CenterVertically) {
            Label("O ${formatPrice(last?.open)}  H ${formatPrice(last?.high)}  L ${formatPrice(last?.low)}  C ${formatPrice(last?.close)}",
                11,p.secondary,Modifier.weight(1f),FontWeight.Medium)
            Label(description,11,p.secondary)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < 345.dp
            Canvas(Modifier.fillMaxWidth().height(244.dp).semantics {
                contentDescription = "Candlestick chart for $symbol, 1D range, $description, ${bars.size} candles, ${points.size} Nasdaq last sale points" +
                    (points.firstOrNull()?.let { ", first ${market.timeLabel(it.time,"EEE h:mm a z")} at ${formatPrice(it.price)}" } ?: "")
            }) {
                val width = size.width - 44.dp.toPx()
                val bottom = 224.dp.toPx()
                val pane = if (volume > 0) bottom - 34.dp.toPx() else bottom
                fun x(t: Long) = width * ((t-day.start).toDouble()/(day.axisEnd-day.start)).toFloat()
                val prices = bars.flatMap { listOf(it.low,it.high) } + points.map { it.price } + listOfNotNull(reference)
                val low = prices.minOrNull() ?: return@Canvas
                val high = prices.maxOrNull() ?: low
                val span = (high-low).coerceAtLeast(high*.002)
                val mid = (high+low)/2
                fun y(price: Double) = pane/2 - ((price-mid)/span).toFloat()*(pane-48.dp.toPx())
                val grid = Color(p.divider)
                val dashed = PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(),2.5.dp.toPx()))
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                fun label(s: String, left: Float, baseline: Float, color: Int, sp: Int, align: Paint.Align = Paint.Align.LEFT) {
                    paint.color = color
                    paint.textSize = sp.sp.toPx()
                    paint.textAlign = align
                    drawContext.canvas.nativeCanvas.drawText(s,left,baseline,paint)
                }
                for (band in bands) {
                    val left = x(band.start)
                    val right = x(band.end)
                    val colors = band.session.colors(p)
                    if (band.session != Session.REGULAR) {
                        val fill = Color(colors.chart)
                        drawRect(fill.copy(alpha = fill.alpha * if (band.start > now) .65f else 1f),Offset(left,0f),Size(right-left,bottom))
                    }
                    drawLine(Color(colors.divider),Offset(left,0f),Offset(left,bottom),.75.dp.toPx(),pathEffect = dashed)
                    label(band.name,left+3.dp.toPx(),11.sp.toPx(),band.session.tint(p),8)
                }
                for (i in 0..3) {
                    val value = mid + span*(.5-i/3.0)
                    val level = y(value)
                    drawLine(grid,Offset(0f,level),Offset(width,level),.5.dp.toPx())
                    if (reference == null || abs(y(reference)-level) > 12.dp.toPx()) label(formatPrice(value),size.width,level,p.secondary,10,Paint.Align.RIGHT)
                }
                if (reference != null) {
                    val level = y(reference)
                    drawLine(Color(p.baseline),Offset(0f,level),Offset(width,level),.8.dp.toPx(),pathEffect = dashed)
                    drawRect(Color(p.elevated),Offset(width,level-8.dp.toPx()),Size(size.width-width,16.dp.toPx()))
                    label(formatPrice(reference),size.width-1.dp.toPx(),level+3.dp.toPx(),p.text,10,Paint.Align.RIGHT)
                }
                clipRect(right = width,bottom = bottom) {
                    val body = (x(day.start + if (history.interval == "15m") 900 else 300)*.7f).coerceIn(1f,8.dp.toPx())
                    for (bar in bars) {
                        val left = x(bar.time)
                        val color = Color(p.market(bar.close-bar.open,invert).stroke).copy(alpha = if (bar.time in day.regular until day.close) 1f else .88f)
                        drawLine(color,Offset(left,y(bar.high)),Offset(left,y(bar.low)),1.dp.toPx())
                        drawRect(color,Offset(left-body/2,minOf(y(bar.open),y(bar.close))),Size(body,abs(y(bar.open)-y(bar.close)).coerceAtLeast(1.dp.toPx())))
                        if (bar.volume > 0) {
                            val h = (26.dp.toPx()*bar.volume.toDouble()/volume).toFloat()
                            drawRect(color.copy(alpha = .28f),Offset(left-body/2,bottom-h),Size(body,h))
                        }
                    }
                    val tint = Color(Session.OVERNIGHT.tint(p))
                    for ((a,b) in points.zipWithNext()) {
                        if (b.time-a.time <= 300) drawLine(tint,Offset(x(a.time),y(a.price)),Offset(x(b.time),y(b.price)),1.25.dp.toPx())
                    }
                    for (point in points) drawCircle(tint,1.25.dp.toPx(),Offset(x(point.time),y(point.price)))
                    if (us && market.session != Session.OVERNIGHT && points.isEmpty() &&
                        bars.none { it.time in day.start until day.overnightEnd }) {
                        val centerX = x(day.overnightEnd)/2
                        label("No overnight",centerX,pane*.48f,p.secondary,10,Paint.Align.CENTER)
                        label("chart data",centerX,pane*.48f+12.sp.toPx(),p.secondary,10,Paint.Align.CENTER)
                    }
                    if (market.session == Session.OVERNIGHT) {
                        val edge = x(now)
                        drawRect(tint.copy(alpha = .06f),size = Size(edge,bottom))
                        drawLine(tint,Offset(edge,0f),Offset(edge,bottom),1.dp.toPx())
                        drawCircle(tint,2.dp.toPx(),Offset(edge,2.dp.toPx()))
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
                val ticks = (listOf(day.start,day.pre,day.regular,day.close,day.end,day.axisEnd)).distinct()
                ticks.forEachIndexed { i,t ->
                    val full = market.timeLabel(t,if (market.timeLabel(t,"mm") == "00") "h a" else "h:mm")
                    val time = if (compact) full.replace(" AM","a").replace(" PM","p") else full
                    label(time,x(t),size.height-3.dp.toPx(),p.secondary,10,
                        when(i) { 0 -> Paint.Align.LEFT; ticks.lastIndex -> Paint.Align.RIGHT; else -> Paint.Align.CENTER })
                }
                label(if (us) "ET" else market.timeLabel(now,"z"),size.width,size.height-3.dp.toPx(),p.secondary,10,Paint.Align.RIGHT)
            }
            if (bars.isEmpty()) Column(Modifier.align(Alignment.Center).padding(end = 32.dp)
                .background(Color(p.elevated).copy(alpha = .94f),RoundedCornerShape(8.dp)).padding(horizontal = 12.dp,vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Label(when { points.isNotEmpty() -> "Nasdaq last sale"
                    market.session == Session.OVERNIGHT -> "No overnight chart data yet"
                    else -> "No candles for $date" },13,p.text,weight = FontWeight.SemiBold)
                val detail = if (points.isEmpty()) listOfNotNull(print?.let { "Live quote ${formatPrice(it.price)}" },
                    if (market.session == Session.OVERNIGHT) "Regular opens 9:30 AM ET" else null).joinToString(" · ")
                    else "${points.size} points · through ${market.timeLabel(points.last().time)}"
                if (detail.isNotBlank()) Label(detail,11,p.secondary)
            }
        }
        Row(Modifier.fillMaxWidth().height(20.dp),verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (band in bands.filter { it.session != Session.REGULAR }) {
                Spacer(Modifier.size(8.dp).background(Color(band.session.tint(p)).copy(alpha = .55f),RoundedCornerShape(2.dp)))
                Label(band.name.lowercase().replaceFirstChar { it.uppercase() },10,p.secondary)
            }
            Spacer(Modifier.weight(1f))
            Label(when {
                points.isNotEmpty() -> "Nasdaq last sale"
                market.session == Session.PAUSED -> "Session pause"
                market.holiday != null -> market.holiday
                else -> market.timeLabel(day.start,"EEE h a")+" – "+market.timeLabel(day.end,"EEE h a")
            },10,p.secondary)
        }
    }
}
