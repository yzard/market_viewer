package info.zhuoyin.marketviewer

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.sin

@Composable
internal fun ChartSkeleton() {
    val p = LocalPalette.current
    val total = LocalChartHeight.current
    val base = Color(if (p.dark) 0x14ffffff else 0x12000000)
    val highlight = Color(if (p.dark) 0x24ffffff else 0x1f000000)
    val sweep = if (ValueAnimator.areAnimatorsEnabled()) {
        rememberInfiniteTransition(label = "Chart skeleton").animateFloat(0f, 1f,
            infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "Chart sweep")
    } else null
    Column {
        Row(Modifier.fillMaxWidth().height(22.dp), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Label("O —  H —  L —  C —", 11, p.secondary)
            Canvas(Modifier.size(64.dp, 9.dp)) { drawRoundRect(base, cornerRadius = CornerRadius(4.dp.toPx())) }
        }
        Canvas(Modifier.fillMaxWidth().height(total).testTag("chartSkeleton")) {
            val plot = size.width - 48.dp.toPx()
            val bottom = size.height - 20.dp.toPx()
            val candle = bottom - chartVolumeHeight(total, true).toPx()
            val sweepWidth = 120.dp.toPx()
            val x = (sweep?.value ?: 0f) * (size.width + sweepWidth) - sweepWidth
            val brush = if (sweep == null) SolidColor(base) else Brush.horizontalGradient(
                listOf(base, highlight, base), x, x + sweepWidth)
            val grid = Color(p.divider).let { it.copy(alpha = it.alpha * .7f) }
            fun pill(left: Float, top: Float, width: Float, height: Float, radius: Float, alpha: Float = 1f) {
                drawRoundRect(brush, Offset(left, top), Size(width, height), CornerRadius(radius), alpha)
            }
            for (i in 0..3) {
                val y = 8.dp.toPx() + (candle - 16.dp.toPx()) * i / 3
                drawLine(grid, Offset(0f, y), Offset(plot, y), .5.dp.toPx())
                pill(size.width - 34.dp.toPx(), y - 4.dp.toPx(), 34.dp.toPx(), 8.dp.toPx(), 4.dp.toPx())
            }
            drawLine(grid, Offset(0f, candle), Offset(plot, candle), .5.dp.toPx())
            val count = when { size.width < 360.dp.toPx() -> 14; size.width < 600.dp.toPx() -> 18; else -> 26 }
            for (i in 0 until count) {
                val center = plot * (i + .5f) / count
                val y = candle * (.5f + .17f * sin(i * .43f) + .08f * sin(i * .91f))
                val height = (22f + 8f * sin(i * 1.4f)).dp.toPx()
                pill(center - .6.dp.toPx(), y - height * .8f, 1.2.dp.toPx(), height * 1.6f, 1f, .55f)
                pill(center - 3.5.dp.toPx(), y - height / 2, 7.dp.toPx(), height, 1.5.dp.toPx())
                val vol = (13f + 7f * sin(i * .8f)).dp.toPx()
                pill(center - 3.5.dp.toPx(), bottom - vol, 7.dp.toPx(), vol, 1.dp.toPx(), .65f)
            }
            for (i in 0..4) pill((plot - 28.dp.toPx()) * i / 4, bottom + 6.dp.toPx(), 28.dp.toPx(), 8.dp.toPx(), 4.dp.toPx())
        }
        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            val radius = CornerRadius(4.dp.toPx())
            drawRoundRect(base, Offset(0f, 8.dp.toPx()), Size(118.dp.toPx(), 8.dp.toPx()), radius)
            drawRoundRect(base, Offset(size.width - 94.dp.toPx(), 8.dp.toPx()), Size(94.dp.toPx(), 8.dp.toPx()), radius)
        }
    }
}
