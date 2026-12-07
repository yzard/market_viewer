package info.zhuoyin.marketviewer

import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import org.junit.Assert.assertEquals
import org.junit.Test

class WatchlistLayoutTest {
    @Test fun chartPanesUseHeightInsideSystemBars() {
        // Window width, height, system bars, chart, volume, candles (dp).
        val windows = listOf(
            listOf(393, 852, 60, 238, 36, 182), listOf(852, 393, 44, 160, 28, 112),
            listOf(840, 1100, 52, 296, 44, 232), listOf(1100, 840, 52, 236, 35, 181),
            listOf(933, 704, 56, 194, 29, 145), listOf(852, 643, 56, 176, 28, 128),
            listOf(345, 844, 60, 235, 35, 180)
        )
        for (window in windows) {
            val total = chartTotalHeight((window[1] - window[2]).dp)
            assertEquals(window.toString(), window[3].dp, total)
            assertEquals(window[4].dp, chartVolumeHeight(total, true))
            assertEquals(window[5].dp, total - chartVolumeHeight(total, true) - 20.dp)
            assertEquals(0.dp, chartVolumeHeight(total, false))
        }
    }

    @Test fun windowBoundsAndFoldPostureSelectSidebarWidth() {
        for (fold in listOf(null, FoldingFeature.State.FLAT, FoldingFeature.State.HALF_OPENED)) {
            assertEquals(0, sidebarWidth(345, 844, fold))
            assertEquals(0, sidebarWidth(844, 345, fold))
            assertEquals(0, sidebarWidth(599, 900, fold))
            assertEquals(0, sidebarWidth(1024, 479, fold))
            assertEquals(264, sidebarWidth(600, 480, fold))
            assertEquals(304, sidebarWidth(700, 900, fold))
            assertEquals(324, sidebarWidth(840, 1100, fold))
            assertEquals(360, sidebarWidth(1100, 840, fold))
        }
    }
}
