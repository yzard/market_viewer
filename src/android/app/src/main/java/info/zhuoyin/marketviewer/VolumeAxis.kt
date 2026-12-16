package info.zhuoyin.marketviewer

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

internal fun volumeLabel(value: Double): String {
    val suffix = " KMBTPE"
    val group = if (value < 1000) 0 else (floor(log10(value) / 3).toInt()).coerceAtMost(suffix.lastIndex)
    val number = BigDecimal.valueOf(value).movePointLeft(group * 3).stripTrailingZeros().toPlainString()
    return if (group == 0) number else number + suffix[group]
}

internal class VolumeAxis(peak: Long) {
    // Use whole shares and round the midpoint up to a readable tick.
    private val half = peak.coerceAtLeast(1) / 2.0
    private val unit = 10.0.pow(floor(log10(half))).coerceAtLeast(1.0)
    private val step = when {
        half <= 2 * unit -> unit / 10
        half <= 5 * unit -> unit / 5
        else -> unit / 2
    }.coerceAtLeast(1.0)
    private val middle = ceil(half / step) * step
    val ceiling = middle * 2
    val labels = listOf(volumeLabel(ceiling), volumeLabel(middle), "0")
}

internal class VolumePlot(val axis: VolumeAxis, val top: Float, val base: Float) {
    fun height(value: Long) = ((base - top) * (value / axis.ceiling)).toFloat()
}

internal fun DrawScope.volumePlot(axis: VolumeAxis, pane: Float, bottom: Float) =
    VolumePlot(axis, pane + 21.dp.toPx(), bottom - 5.dp.toPx())

internal data class VolumeReadout(val title: String, val value: String, val color: Int)

@Composable
internal fun volumeReadout(bar: Candle?, invert: Boolean): VolumeReadout {
    val p = LocalPalette.current
    val title = LocalContext.current.getString(R.string.chart_vol)
    val value = remember(bar?.volume) {
        bar?.let { NumberFormat.getIntegerInstance(Locale.US).format(it.volume) } ?: "—"
    }
    return VolumeReadout(title, value, if (bar == null) p.secondary else p.market(bar.close - bar.open, invert).stroke)
}

internal fun DrawScope.drawVolumeGrid(plot: VolumePlot, width: Float, p: Palette) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = minOf(10.sp.toPx(), 13.dp.toPx())
        textAlign = Paint.Align.RIGHT
        color = p.secondary
    }
    val center = (paint.ascent() + paint.descent()) / 2
    plot.axis.labels.forEachIndexed { i, text ->
        val y = plot.top + (plot.base - plot.top) * i / 2
        drawLine(Color(p.divider), Offset(0f, y), Offset(width, y), .5.dp.toPx())
        paint.textScaleX = minOf(1f, (size.width - width - 3.dp.toPx()) / paint.measureText(text))
        drawContext.canvas.nativeCanvas.drawText(text, size.width, y - center, paint)
        paint.textScaleX = 1f
    }
}

internal fun DrawScope.drawVolumeReadout(readout: VolumeReadout, pane: Float, p: Palette) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = minOf(11.sp.toPx(), 14.dp.toPx())
        color = p.secondary
    }
    val y = pane + 10.dp.toPx() - (paint.ascent() + paint.descent()) / 2
    val x = 2.dp.toPx()
    val canvas = drawContext.canvas.nativeCanvas
    canvas.drawText(readout.title, x, y, paint)
    val start = x + paint.measureText(readout.title) + 6.dp.toPx()
    paint.color = readout.color
    paint.typeface = Typeface.DEFAULT_BOLD
    canvas.drawText(readout.value, start, y, paint)
}

internal fun DrawScope.drawSelectedVolume(plot: VolumePlot, bar: Candle, x: Float, body: Float, readout: VolumeReadout) {
    if (bar.volume <= 0) return
    val tip = Offset(x, plot.base - plot.height(bar.volume))
    drawLine(Color(readout.color), Offset(x, plot.base), tip, body.coerceAtLeast(2.dp.toPx()))
    drawCircle(Color(readout.color), 2.5.dp.toPx(), tip)
}

// Leave the readout strip clear when the cursor is near the left edge.
internal fun DrawScope.drawVerticalCursor(x: Float, pane: Float, bottom: Float, plot: VolumePlot, p: Palette, dashed: PathEffect) {
    val color = Color(p.secondary)
    val stroke = .75.dp.toPx()
    drawLine(color, Offset(x, 0f), Offset(x, pane), stroke, pathEffect = dashed)
    if (pane < bottom) drawLine(color, Offset(x, plot.top), Offset(x, bottom), stroke, pathEffect = dashed)
}
