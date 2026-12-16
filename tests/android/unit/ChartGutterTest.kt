package info.zhuoyin.marketviewer

import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class ChartGutterTest {
    private val pane = 200f
    private val half = 8f
    private fun y(price: Double) = pane / 2f - ((price - 135.0) / 10.0).toFloat() * (pane - 48f)

    @Test fun nearestSamplePreservesEarlierTieAndHandlesSparseSeries() {
        assertNull(emptyList<Long>().nearestTime(42L))
        val times = listOf(100L, 120L, 420L, 1000L)
        for (stamp in 0L..1100L) {
            assertEquals(times.minByOrNull { abs(it - stamp) }, times.nearestTime(stamp))
        }
    }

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

    private data class ChartGeom(
        val name: String,
        val pane: Float,
        val pad: Float,
        val right: Float,
        val gutter: Float,
        val shift: Float,
        val metrics: LabelMetrics,
    ) {
        val mid = 135.0
        val span = 12.0
        val half = 8f
        val margin = 2f
        val nowOffset = 2f
        val nowMetrics = LabelMetrics(ascent = -9.28f, descent = 2.44f) { it.length * 5.6f }
        val tickValues = (0..3).map { mid + span * (0.5 - it / 3.0) }
        fun y(price: Double) = pane / 2f - ((price - mid) / span).toFloat() * (pane - pad)
        fun deltaForPx(px: Float) = px.toDouble() * span / (pane - pad)
        fun tags(ref: Double?, live: Double?, scrub: Double?): List<GutterTag> =
            withBounds(
                gutterTags(ref, live, scrub, ::y, pane, half),
                gutterLeft = right - gutter,
                right = right,
                half = half,
                nowOffset = nowOffset,
                now = nowMetrics,
            )
        fun ticks(tags: List<GutterTag>): List<AxisTick> =
            axisTicks(tickValues, ::y, shift, right, metrics, tags, margin)
    }

    private val dayGeom = ChartGeom(
        name = "day",
        pane = 300f,
        pad = 48f,
        right = 345f,
        gutter = 44f,
        shift = 0f,
        metrics = LabelMetrics(ascent = -9.28f, descent = 2.44f) { it.length * 5.6f },
    )

    private val candleGeom = ChartGeom(
        name = "candle",
        pane = 300f,
        pad = 16f,
        right = 345f,
        gutter = 48f,
        shift = 11f / 3f,
        metrics = LabelMetrics(ascent = -10.2f, descent = 2.69f) { it.length * 6.2f },
    )

    private fun sweepCrosshair(g: ChartGeom) {
        val step = g.span / 3.0
        val pxOffsets = listOf(1f, 9f, 12f, 13f, 19f, 20f)
        val probes = buildList {
            for (v in g.tickValues) {
                add(v)
                add(v + 0.25 * step); add(v - 0.25 * step)
                add(v + 0.5 * step); add(v - 0.5 * step)
                for (px in pxOffsets) {
                    val d = g.deltaForPx(px)
                    add(v + d); add(v - d)
                }
            }
            add(g.mid + g.span * 2.0)
            add(g.mid - g.span * 2.0)
        }
        for (price in probes) {
            val tags = g.tags(ref = 135.0, live = 138.0, scrub = price)
            assertEquals("${g.name}@$price", listOf(GutterTag.Kind.CROSSHAIR), tags.map(GutterTag::kind))
            val chip = tags.single()
            val ticks = g.ticks(tags)
            for (t in ticks) if (t.visible) {
                assertFalse(
                    "${g.name}@$price: visible tick ${t.text} ${t.bounds} overlaps chip ${chip.bounds}",
                    t.bounds.inflate(g.margin).overlaps(chip.bounds),
                )
            }
        }
    }

    @Test fun crosshairNeverOverlapsVisibleTick_day() = sweepCrosshair(dayGeom)

    @Test fun crosshairNeverOverlapsVisibleTick_candle() = sweepCrosshair(candleGeom)

    @Test fun hidesOnlyCollidingTicks() {
        for (g in listOf(dayGeom, candleGeom)) {
            val tags = g.tags(ref = 135.0, live = null, scrub = g.tickValues[1])
            val ticks = g.ticks(tags)
            assertEquals(g.name, listOf(true, false, true, true), ticks.map(AxisTick::visible))
        }
    }

    @Test fun topAndBottomClamp() {
        for (g in listOf(dayGeom, candleGeom)) {
            val aboveTags = g.tags(ref = 135.0, live = null, scrub = g.mid + g.span * 3.0)
            val aboveTicks = g.ticks(aboveTags)
            assertEquals("${g.name} above", listOf(false, true, true, true), aboveTicks.map(AxisTick::visible))
            for (t in aboveTicks) if (t.visible) {
                assertFalse(t.bounds.inflate(g.margin).overlaps(aboveTags.single().bounds))
            }

            val belowTags = g.tags(ref = 135.0, live = null, scrub = g.mid - g.span * 3.0)
            val belowTicks = g.ticks(belowTags)
            // DayChart bottom tick baseline is pane - 24dp with text above the baseline, so its
            // inflated box [pane-35.28, pane-19.56] sits clear above the clamped chip [pane-16, pane].
            val expectedBelow = if (g === dayGeom) listOf(true, true, true, true) else listOf(true, true, true, false)
            assertEquals("${g.name} below", expectedBelow, belowTicks.map(AxisTick::visible))
            for (t in belowTicks) if (t.visible) {
                assertFalse(t.bounds.inflate(g.margin).overlaps(belowTags.single().bounds))
            }

            // Scrubbing right at the bottom tick hides tick 3 in both charts.
            val atBottomTags = g.tags(ref = 135.0, live = null, scrub = g.tickValues[3])
            assertEquals("${g.name} at bottom tick", listOf(true, true, true, false), g.ticks(atBottomTags).map(AxisTick::visible))
        }
    }

    @Test fun idleReferenceHidesOnlyCollidingTick() {
        val g = dayGeom
        val onTickTags = g.tags(ref = g.tickValues[2], live = null, scrub = null)
        assertEquals(listOf(true, true, false, true), g.ticks(onTickTags).map(AxisTick::visible))

        val midBetween = (g.tickValues[1] + g.tickValues[2]) / 2.0
        val midTags = g.tags(ref = midBetween, live = null, scrub = null)
        assertEquals(listOf(true, true, true, true), g.ticks(midTags).map(AxisTick::visible))
    }

    @Test fun idleNowDoesNotOverlapTick() {
        val g = dayGeom
        val tags = g.tags(ref = g.tickValues[3], live = g.tickValues[1], scrub = null)
        assertTrue("Expected NOW tag", tags.any { it.kind == GutterTag.Kind.NOW })
        val nowTag = tags.single { it.kind == GutterTag.Kind.NOW }
        val ticks = g.ticks(tags)
        assertFalse("Tick under NOW must be hidden", ticks[1].visible)
        for (t in ticks) if (t.visible) {
            assertFalse(
                "Visible tick ${t.text} overlaps NOW ${nowTag.bounds}",
                t.bounds.inflate(g.margin).overlaps(nowTag.bounds),
            )
        }
    }

    @Test fun randomSweepNoGutterOverlap() {
        val rng = Random(42)
        for (g in listOf(dayGeom, candleGeom)) {
            repeat(500) {
                val ref = if (rng.nextBoolean()) g.mid + (rng.nextDouble() - 0.5) * g.span * 1.4 else null
                val live = if (rng.nextBoolean()) g.mid + (rng.nextDouble() - 0.5) * g.span * 1.4 else null
                val scrub = if (rng.nextBoolean()) g.mid + (rng.nextDouble() - 0.5) * g.span * 1.4 else null
                val tags = g.tags(ref, live, scrub)
                for (i in tags.indices) for (j in i + 1 until tags.size) {
                    assertTrue(
                        "${g.name}: tags overlapped ${tags[i]} vs ${tags[j]}",
                        abs(tags[i].centerY - tags[j].centerY) >= 2 * g.half - 0.001f,
                    )
                }
                val ticks = g.ticks(tags)
                for (t in ticks) if (t.visible) for (tag in tags) {
                    assertFalse(
                        "${g.name}: visible tick ${t.text} overlaps tag $tag",
                        t.bounds.inflate(g.margin).overlaps(tag.bounds),
                    )
                }
            }
        }
    }
}
