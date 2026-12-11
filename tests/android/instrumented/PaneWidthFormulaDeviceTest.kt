package info.zhuoyin.marketviewer

import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.io.File
import java.time.Clock
import java.time.LocalDateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Verifies that device-measured `sidebarNeeds` + `sidebarRow` matches the design formula
 * and records exact device `SidebarNeeds` values for evidence. Also verifies the header date
 * fallback ("September 30" -> "Sep 30") at 248 dp prevents overlap with `listActions`.
 */
class PaneWidthFormulaDeviceTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private val device = UiDevice.getInstance(inst)
    private val out = File(app.filesDir, "round8k-pane")

    private fun fixtureState(zh: Boolean): MarketState {
        val now = LocalDateTime.parse("2026-12-09T12:00").atZone(eastern).toInstant()
        val quotes = mapOf(
            "GOOGL" to Quote(312.45, 305.20, listOf(305.20, 312.45), now.toEpochMilli(), venue = VenueInfo("NMS"), currency = "USD", marketTime = now.epochSecond),
            "BKNG" to Quote(5234.56, 5972.00, listOf(5972.00, 5234.56), now.toEpochMilli(), venue = VenueInfo("NMS"), currency = "USD", marketTime = now.epochSecond),
            "NVDA" to Quote(138.81, 134.97, listOf(134.97, 138.81), now.toEpochMilli(), venue = VenueInfo("NMS"), currency = "USD", marketTime = now.epochSecond),
            "BRK-B" to Quote(458.20, 454.10, listOf(454.10, 458.20), now.toEpochMilli(), venue = VenueInfo("NYQ"), currency = "USD", marketTime = now.epochSecond),
        )
        val lots = listOf(
            Lot("f-googl", "GOOGL", 18360.0, 245.20, "2024-06-03", basisDate = "2026-12-09"),
            Lot("f-nvda", "NVDA", 100.0, 118.40, "2024-06-03", basisDate = "2026-12-09"),
        )
        return MarketState(
            tickers = listOf(
                Ticker("GOOGL", "Alphabet Inc. Class A Common Stock"),
                Ticker("BKNG", "Booking Holdings Inc."),
                Ticker("NVDA", "NVIDIA Corporation"),
                Ticker("BRK-B", "Berkshire Hathaway Inc. New Class B"),
            ),
            settings = Settings(theme = Theme.Dark, interval = Interval.Manual, language = if (zh) Language.Chinese else Language.English),
            snapshot = Snapshot(quotes = quotes, attempted = now.toEpochMilli()),
            positions = lots.merged(),
            lots = lots,
        )
    }

    @After fun cleanup() {
        device.executeShellCommand("wm size reset")
        device.executeShellCommand("settings put system font_scale 1.0")
        SystemClock.sleep(200)
    }

    @Test fun sidebarNeedsMatchesFormulaAndSeptDateDoesNotOverlap() {
        val p = Palette(true)
        val zhState = fixtureState(true)
        val enState = fixtureState(false)
        val septClock = Clock.fixed(LocalDateTime.parse("2026-09-30T12:00").atZone(eastern).toInstant(), eastern)

        out.mkdirs()
        val tsv = File(out, "needs-after.tsv")
        tsv.writeText("fs\tlang\tsymbolLine\tprice\tchange\tline\tw840\tspark840\tw1100\tspark1100\tw704\tspark704\tw932\tspark932\n")

        for (fs in listOf(1.0f, 1.3f)) {
            device.executeShellCommand("settings put system font_scale $fs")
            SystemClock.sleep(if (fs != 1.0f) 500 else 200)
            val measured = mutableMapOf<String, SidebarNeeds>()
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        val baseCtx = LocalContext.current
                        for ((key, st) in listOf("zh" to zhState, "en" to enState)) {
                            val locCtx = baseCtx.localized(st.settings.language)
                            CompositionLocalProvider(
                                LocalContext provides locCtx,
                                LocalConfiguration provides locCtx.resources.configuration,
                                LocalAppLocale provides locCtx.resources.configuration.locales[0],
                                LocalPalette provides p,
                                LocalMarketClock provides septClock,
                            ) {
                                MaterialTheme(colorScheme = darkColorScheme(primary = Color(p.accent), surface = Color(p.surface))) {
                                    measured[key] = sidebarNeeds(st)
                                }
                            }
                        }
                        if (fs == 1.0f) {
                            val enCtx = baseCtx.localized(Language.English)
                            CompositionLocalProvider(
                                LocalContext provides enCtx,
                                LocalConfiguration provides enCtx.resources.configuration,
                                LocalAppLocale provides enCtx.resources.configuration.locales[0],
                                LocalPalette provides p,
                                LocalMarketClock provides septClock,
                            ) {
                                MaterialTheme(colorScheme = darkColorScheme(primary = Color(p.accent), surface = Color(p.surface))) {
                                    Box(Modifier.width(248.dp).height(600.dp)) {
                                        StockList(
                                            state = enState.copy(positions = emptyMap(), lots = emptyList()),
                                            list = rememberLazyListState(),
                                            openDetail = {}, busy = false, edit = false,
                                            snack = remember { SnackbarHostState() },
                                            refresh = {}, open = {}, toggleEdit = {}, restore = {}, move = { _, _ -> },
                                            sidebar = 248, selected = "GOOGL", attemptFinished = true, remove = {},
                                            geometry = SidebarRow(248, 60, 72),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                ui.waitForIdle()
                if (fs == 1.0f) {
                    val dateRect = ui.onNodeWithTag("listDate", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                    val actionsRect = ui.onNodeWithTag("listActions", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
                    assertTrue(
                        "Expected listDate ($dateRect) strictly left of listActions ($actionsRect) at 248 dp",
                        dateRect.right <= actionsRect.left + 0.5f,
                    )
                }
            }
            for ((lang, n) in measured) {
                val r840 = sidebarRow(sidebarWidth(840, 1100, null), 840, n)
                val r1100 = sidebarRow(sidebarWidth(1100, 840, null), 1100, n)
                val r704 = sidebarRow(sidebarWidth(704, 932, null), 704, n)
                val r932 = sidebarRow(sidebarWidth(932, 704, null), 932, n)
                tsv.appendText(
                    "$fs\t$lang\t${"%.2f".format(n.symbolLine)}\t${"%.2f".format(n.price)}\t${"%.2f".format(n.change)}\t${"%.2f".format(n.line)}\t" +
                        "${r840.width}\t${r840.sparkline}\t${r1100.width}\t${r1100.sparkline}\t${r704.width}\t${r704.sparkline}\t${r932.width}\t${r932.sparkline}\n",
                )
                if (fs == 1.0f) {
                    assertTrue("$lang 840 width (${r840.width}) in 252..264", r840.width in 252..264)
                    assertEquals("$lang 1100 width (needs=$n)", 300, r1100.width)
                    assertTrue("$lang 704 width (${r704.width}) in 248..264", r704.width in 248..264)
                    assertEquals("$lang 932 width (needs=$n)", 280, r932.width)
                }
            }
        }
    }
}
