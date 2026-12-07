package info.zhuoyin.marketviewer

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt
import androidx.window.layout.FoldingFeature

internal fun sidebarWidth(width: Int, height: Int, posture: FoldingFeature.State?): Int {
    if (height < 480 || width < 600) return 0
    if (width < 840 && posture != null && posture != FoldingFeature.State.FLAT && posture != FoldingFeature.State.HALF_OPENED) return 0
    return when {
        width >= 1024 -> 360
        width >= 840 -> 324
        width >= 700 -> 304
        else -> 264
    }
}

internal fun chartTotalHeight(paneHeight: Dp) = (paneHeight.value * .30f).roundToInt().dp.coerceIn(160.dp, 296.dp)
internal fun chartVolumeHeight(total: Dp, hasVolume: Boolean) =
    if (hasVolume) (total.value * .15f).roundToInt().dp.coerceIn(28.dp, 44.dp) else 0.dp

internal val LocalChartHeight = staticCompositionLocalOf<Dp> { error("Detail pane height is required") }
