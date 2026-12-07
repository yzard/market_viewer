package info.zhuoyin.marketviewer

import androidx.window.layout.FoldingFeature
import org.junit.Assert.assertEquals
import org.junit.Test

class WatchlistLayoutTest {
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
