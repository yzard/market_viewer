package info.zhuoyin.marketviewer

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import kotlin.math.ceil
import kotlin.math.roundToInt
import androidx.window.layout.FoldingFeature

internal fun sidebarWidth(width: Int, height: Int, posture: FoldingFeature.State?): Int {
    if (height < 480 || width < 600) return 0
    if (width < 840 && posture != null && posture != FoldingFeature.State.FLAT && posture != FoldingFeature.State.HALF_OPENED) return 0
    return ((width * .30f / 4f).roundToInt() * 4).coerceIn(248, 300)
}

/** Widest content of any watchlist row, in dp, already including the 16 dp side paddings where noted. */
internal data class SidebarNeeds(val symbolLine: Float, val price: Float, val change: Float, val line: Float)
internal data class SidebarRow(val width: Int, val sparkline: Int, val right: Int)

internal fun sidebarRow(base: Int, window: Int, needs: SidebarNeeds, forced: Int? = null): SidebarRow {
    if (base == 0) return SidebarRow(0, 0, 0)
    val right = maxOf(72, ceil(needs.price).toInt(), ceil(needs.change).toInt() + 16)
    val main = 32 + ceil(needs.symbolLine).toInt() + 8 + right
    val required = (maxOf(main, ceil(needs.line).toInt()) + 7) / 8 * 8
    val width = forced ?: maxOf(base, required).coerceAtMost(maxOf(base, (window * .45f).toInt()))
    val free = width - main - 8
    return SidebarRow(width, if (free >= 28) minOf(free, 60) else 0, right)
}

private val volumeAxisSpace = 32.dp
internal fun chartTotalHeight(paneHeight: Dp) = volumeAxisSpace + (paneHeight.value * .30f).roundToInt().dp.coerceIn(160.dp, 296.dp)
internal fun chartVolumeHeight(total: Dp, hasVolume: Boolean) =
    if (hasVolume) volumeAxisSpace + ((total - volumeAxisSpace).value * .15f).roundToInt().dp.coerceIn(28.dp, 44.dp) else 0.dp

internal val LocalChartHeight = staticCompositionLocalOf<Dp> { error("Detail pane height is required") }
