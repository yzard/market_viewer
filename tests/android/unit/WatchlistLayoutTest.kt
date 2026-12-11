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
            assertEquals(248, sidebarWidth(600, 480, fold))
            assertEquals(248, sidebarWidth(700, 900, fold))
            assertEquals(248, sidebarWidth(704, 932, fold))
            assertEquals(248, sidebarWidth(642, 851, fold))
            assertEquals(252, sidebarWidth(840, 1100, fold))
            assertEquals(256, sidebarWidth(851, 642, fold))
            assertEquals(280, sidebarWidth(932, 704, fold))
            assertEquals(300, sidebarWidth(1100, 840, fold))
            assertEquals(300, sidebarWidth(1280, 800, fold))
        }
    }

    @Test fun sidebarRowGrowsOnlyForMeasuredContent() {
        assertEquals(SidebarRow(252, 60, 72), sidebarRow(252, 840, SidebarNeeds(50f, 58f, 47f, 190f)))
        val enFixture = SidebarNeeds(111.1f, 60f, 47.5f, 259.6f)
        assertEquals(SidebarRow(264, 32, 72), sidebarRow(252, 840, enFixture))
        assertEquals(SidebarRow(300, 60, 72), sidebarRow(300, 1100, enFixture))
        assertEquals(SidebarRow(316, 40, 88), sidebarRow(248, 704, SidebarNeeds(139.9f, 78f, 71.3f, 325.4f)))
        assertEquals(SidebarRow(352, 60, 72), sidebarRow(252, 840, enFixture, forced = 352))
        assertEquals(SidebarRow(0, 0, 0), sidebarRow(0, 345, enFixture))
        // main = 32 + 120 + 8 + 72 = 232; width = 264 -> free = 264 - 232 - 8 = 24 < 28 -> sparkline 0.
        assertEquals(SidebarRow(264, 0, 72), sidebarRow(252, 840, SidebarNeeds(120f, 60f, 47.5f, 259.6f)))
    }
}
