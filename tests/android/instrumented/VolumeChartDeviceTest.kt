package info.zhuoyin.marketviewer

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class VolumeChartDeviceTest {
    @get:Rule val ui = createEmptyComposeRule()

    @Test fun volumeFollowsCrosshairAndResetsOnRelease() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FixtureApplication
        val clock = app.clock
        val replay = app.replay
        try {
            app.useReplay("2026-12-07T16:30")
            val history = requireNotNull(app.replay)
            val market = requireNotNull(marketSchedule(Ticker("NVDA", ""), history.venue, app.clock))
            val bars = history.barsIn(market).mapIndexed { i, b -> b.copy(volume = 100_000L + i * 9237) }
            val day = history.copy(bars = bars)
            val month = day.copy(range = ChartRange.Month, bars = bars.takeLast(20), interval = "1d")
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                for (daily in listOf(true, false)) {
                    val data = if (daily) day else month
                    val width = if (daily) 313 else 540
                    scenario.onActivity { activity ->
                        val palette = Palette(daily)
                        activity.setContent {
                            CompositionLocalProvider(LocalChartHeight provides chartTotalHeight(650.dp),
                                LocalContext provides activity.localized(Language.Chinese),
                                LocalAppLocale provides Locale.CHINA, LocalPalette provides palette) {
                                Box(Modifier.fillMaxSize().background(Color(palette.canvas)).padding(16.dp, 52.dp)) {
                                    Box(Modifier.width(width.dp)) {
                                        if (daily) DayChart("NVDA", data, market, null, null, false, false, true,
                                            false, null, null) {}
                                        else CandleChart("NVDA", data, null, false)
                                    }
                                }
                            }
                        }
                    }
                    val chart = ui.onNodeWithTag(if (daily) "dayChartCanvas" else "candleChartCanvas")
                    fun value() = chart.fetchSemanticsNode().config[SemanticsProperties.StateDescription]
                    fun label(bar: Candle) = String.format(Locale.US, "成交量 %,d", bar.volume)
                    assertEquals(label(data.bars.last()), value())
                    val target = data.bars[data.bars.size / 2]
                    val fraction = if (daily) with(market.window) { (target.time - start).toFloat() / (end - start) } else .525f
                    chart.performTouchInput {
                        down(Offset((center.x * 2 - (if (daily) 44 else 48).dp.toPx()) * fraction, center.y))
                    }
                    ui.mainClock.advanceTimeBy(650)
                    ui.waitForIdle()
                    assertEquals(label(target), value())
                    val next = data.bars[data.bars.size * 3 / 4]
                    val moved = if (daily) with(market.window) { (next.time - start).toFloat() / (end - start) } else .775f
                    chart.performTouchInput {
                        moveTo(Offset((center.x * 2 - (if (daily) 44 else 48).dp.toPx()) * moved, center.y))
                    }
                    ui.waitForIdle()
                    assertEquals(label(next), value())
                    chart.performTouchInput { up() }
                    assertEquals(label(data.bars.last()), value())
                }
            }
        } finally {
            app.clock = clock
            app.replay = replay
        }
    }
}
