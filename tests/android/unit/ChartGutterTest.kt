package info.zhuoyin.marketviewer

import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class ChartGutterTest {
    private val pane = 200f
    private val half = 8f
    private fun y(price: Double) = pane / 2f - ((price - 135.0) / 10.0).toFloat() * (pane - 48f)

    @Test fun idleShowsReferenceTag() {
        val today = gutterTags(132.82, null, null, ::y, pane, half)
        assertEquals(1, today.size)
        assertEquals(GutterTag.Kind.REFERENCE, today[0].kind)
        assertEquals("132.82", today[0].text)

        val history = gutterTags(132.82, 138.00, null, ::y, pane, half)
        assertEquals(listOf(GutterTag.Kind.REFERENCE, GutterTag.Kind.NOW), history.map(GutterTag::kind))
    }

    @Test fun scrubHidesReferenceAndNow() {
        val tags = gutterTags(132.82, 138.00, 132.80, ::y, pane, half)
        assertEquals(1, tags.size)
        assertEquals(GutterTag.Kind.CROSSHAIR, tags[0].kind)
        assertEquals("132.80", tags[0].text)
    }

    @Test fun chipClampedToPane() {
        val above = gutterTags(135.0, null, 200.0, ::y, pane, half)
        assertEquals(half, above.single().centerY, 0.001f)
        val below = gutterTags(135.0, null, 50.0, ::y, pane, half)
        assertEquals(pane - half, below.single().centerY, 0.001f)
    }

    @Test fun noTwoTagsOverlap() {
        val rng = Random(42)
        repeat(200) {
            val ref = if (rng.nextBoolean()) 130.0 + rng.nextDouble() * 10.0 else null
            val live = if (rng.nextBoolean()) 130.0 + rng.nextDouble() * 10.0 else null
            val scrub = if (rng.nextBoolean()) 130.0 + rng.nextDouble() * 10.0 else null
            val tags = gutterTags(ref, live, scrub, ::y, pane, half)
            if (scrub != null) {
                assertTrue("Expected <= 1 tag while scrubbing", tags.size <= 1)
            } else {
                for (i in tags.indices) for (j in i + 1 until tags.size) {
                    assertTrue("Tags overlapped: ${tags[i]} vs ${tags[j]}",
                        abs(tags[i].centerY - tags[j].centerY) >= 2 * half - 0.001f)
                }
            }
        }
    }
}
