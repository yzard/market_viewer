package info.zhuoyin.marketviewer

import android.graphics.*
import kotlin.math.roundToInt

private fun rgb(value: Int) = value or (0xff shl 24)

class Palette(val dark: Boolean) {
    private fun tone(night: Int, day: Int) = rgb(if (dark) night else day)
    val canvas = tone(0, 0xffffff)
    val text = tone(0xffffff, 0)
    val secondary = tone(0x8e8e93, 0x6c6c70)
    val surface = tone(0x1c1c1e, 0xffffff)
    val elevated = tone(0x2c2c2e, 0xe5e5ea)
    val grouped = tone(0, 0xf2f2f7)
    val divider = tone(0x262628, 0xe5e5ea)
    val lotBackground = tone(0x1c1c1e, 0xf2f2f7)
    val lotValue = tone(0xd1d1d6, 0x3a3a3c)
    val lotCaption = tone(0xaeaeb2, 0x5c5c62)
    val lotBadge = tone(0x30304a, 0xe1e1fa)
    val lotBadgeText = tone(0xc1c1ff, 0x4545ae)
    val lotDivider = tone(0x363638, 0xd8d8df)
    val accent = tone(0x0a84ff, 0x007aff)
    val yahoo = tone(0xa277ff, 0x6001d2)
    val sheet = if (dark) 0xc71c1c1e.toInt() else 0xd6f9f9fb.toInt()
    val sheetFallback = if (dark) 0xf21e1e20.toInt() else 0xf5f8f8fa.toInt()
    val border = if (dark) 0x14ffffff else 0x0f000000
    val baseline = if (dark) 0x59ffffff else 0x40000000
    fun market(change: Double?, invert: Boolean): MarketColor {
        if (change == null || change == 0.0) return MarketColor(tone(0x636366, 0xaeaeb2), tone(0x3a3a3c, 0xe5e5ea), tone(0xaeaeb2, 0x6c6c70), "neutral")
        val green = (change > 0) != invert
        return if (green) MarketColor(tone(0x30d158, 0x248a3d), tone(0x249a42, 0x22943f), -1, "green")
        else MarketColor(tone(0xff453a, 0xd70015), tone(0xe53830, 0xdc312a), -1, "red")
    }
}
data class MarketColor(val stroke: Int, val fill: Int, val text: Int, val family: String)

// Prices and their fill share the regular-session axis. A cached quote stops at its
// last observation even when the user opens the app much later.
internal fun Quote.sparkPositions(schedule: MarketSchedule?): FloatArray {
    val size = closes.size
    val times = sparkTimes.takeIf { it.size == size }
    val window = schedule?.window
    val duration = if (window == null) 0 else window.close - window.regular
    val last = marketTime ?: times?.lastOrNull() ?: fetched / 1000
    if (window == null || duration <= 0 || last < window.regular) {
        // Pre-market rows can still show the preceding completed session.
        return FloatArray(size) { it.toFloat() / (size - 1).coerceAtLeast(1) }
    }
    val end = minOf(last,schedule.now.toEpochSecond(),window.close)
    val elapsed = (end - window.regular).coerceAtLeast(0)
    return FloatArray(size) { index ->
        val offset = when {
            times != null -> (times[index] - window.regular).coerceIn(0L,elapsed)
            size <= 1 -> 0L
            else -> elapsed * index / (size - 1)
        }
        offset.toFloat() / duration
    }
}

object Sparkline {
    fun draw(canvas: Canvas, width: Float, height: Float, density: Float, quote: Quote?, schedule: MarketSchedule?, palette: Palette,
             invert: Boolean, widget: Boolean, baseline: Boolean) {
        if (width <= 0 || height <= 0) return
        val series = quote?.closes.orEmpty()
        val values = series.filterNotNull()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        fun dashed(y: Float, color: Int, dash: Float, gap: Float) {
            paint.color = color
            paint.strokeWidth = density
            paint.pathEffect = DashPathEffect(floatArrayOf(dash * density, gap * density), 0f)
            canvas.drawLine(2 * density, y, width - 2 * density, y, paint)
            paint.pathEffect = null
        }
        val color = palette.market(quote?.percent, invert)
        if (values.isEmpty()) {
            dashed(height / 2, palette.market(null, invert).stroke, 3f, 3f)
            return
        }
        val low = values.min()
        val high = values.max()
        val small = widget && !baseline
        val pad = (if (small) 2 else 3) * density
        fun y(value: Double) = if (high == low) height / 2 else pad + ((high - value) / (high - low)).toFloat() * (height - 2 * pad)
        if (baseline) quote?.previous?.takeIf { it in low..high }?.let { dashed(y(it), palette.baseline, 1.5f, 2.5f) }
        val positions = requireNotNull(quote).sparkPositions(schedule)
        val line = Path()
        var firstX = 0f
        var lastX = 0f
        var started = false
        series.forEachIndexed { index, value ->
            if (value != null) {
                val x = density + positions[index] * (width - 2 * density)
                if (started) line.lineTo(x, y(value)) else {
                    line.moveTo(x, y(value))
                    firstX = x
                    started = true
                }
                lastX = x
            }
        }
        val area = Path(line).apply { lineTo(lastX, height); lineTo(firstX, height); close() }
        paint.style = Paint.Style.FILL
        val top = (color.stroke and 0xffffff) or ((if (palette.dark) 66 else if (color.family == "red") 46 else 51) shl 24)
        paint.shader = LinearGradient(0f, 0f, 0f, height, top, color.stroke and 0xffffff, Shader.TileMode.CLAMP)
        canvas.drawPath(area, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.color = color.stroke
        paint.strokeWidth = (if (small) 1.2f else if (widget) 1.3f else 1.5f) * density
        if (values.size == 1) canvas.drawPoint(firstX, y(values.first()), paint) else canvas.drawPath(line, paint)
    }

    fun bitmap(width: Int, height: Int, density: Float, quote: Quote?, schedule: MarketSchedule?, colors: Palette, invert: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap((width * density).roundToInt(), (height * density).roundToInt(), Bitmap.Config.ARGB_8888)
        bitmap.density = (160 * density).roundToInt()
        draw(Canvas(bitmap), bitmap.width.toFloat(), bitmap.height.toFloat(), density, quote, schedule, colors, invert, true, width > 34)
        return bitmap
    }
}
