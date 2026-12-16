package info.zhuoyin.marketviewer

import org.junit.Assert.*
import org.junit.Test

class VolumeAxisTest {
    @Test fun ticksMatchBarGeometry() {
        val axis = VolumeAxis(2_345_678)
        assertEquals(listOf("2.4M", "1.2M", "0"), axis.labels)
        val plot = VolumePlot(axis, 23f, 63f)
        assertEquals(0f, plot.height(0))
        assertEquals(20f, plot.height(1_200_000))
        assertEquals(40f, plot.height(2_400_000))
    }

    @Test fun handlesSmallAndLargeVolumes() {
        for (peak in listOf(0L, 1L, 3L, 999L, 999_999L, 8_123_456_789L, Long.MAX_VALUE)) {
            val axis = VolumeAxis(peak)
            assertTrue(axis.ceiling >= peak)
            assertEquals(3, axis.labels.distinct().size)
            assertTrue(axis.labels.all { it.length <= 5 })
        }
        assertEquals("750K", volumeLabel(750_000.0))
        assertEquals("1B", volumeLabel(1e9))
    }
}
