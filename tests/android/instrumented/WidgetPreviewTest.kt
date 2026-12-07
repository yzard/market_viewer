package info.zhuoyin.marketviewer

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import android.view.View
import android.widget.ListView
import android.widget.TextView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.abs

class WidgetPreviewTest {
    @get:Rule val ui = createAndroidComposeRule<WidgetPreviewActivity>()

    @Test fun unavailableFixtureUsesTheRightTreatmentAtEachWidgetWidth() {
        val ticker = Ticker(UNLISTED, "Unavailable test symbol")
        val data = MarketState(tickers = listOf(ticker))
        for (cell in listOf(Cell(132,140,WidgetSize.Small), Cell(172,224,WidgetSize.Small),
                Cell(360,224,WidgetSize.Medium), Cell(360,464,WidgetSize.Large))) {
            ui.runOnUiThread {
                val parent = android.widget.FrameLayout(ui.activity)
                val row = StockWidget.row(ui.activity,cell,data,true,0).apply(ui.activity,parent)
                assertEquals("—", row.findViewById<TextView>(R.id.price).text)
                val badge = row.findViewById<TextView>(R.id.change)
                assertEquals(if (cell.compact) "—" else "N/A", badge.text)
                assertEquals(cell.tier != 0, badge.background != null)
                val card = StockWidget.frame(ui.activity,null,cell,data,true).apply(ui.activity,parent)
                assertEquals(View.GONE,card.findViewById<View>(R.id.short_indicator).visibility)
                assertEquals(View.GONE,card.findViewById<View>(R.id.tall_indicator).visibility)
            }
        }
    }

    @Test fun previewRendersAndScrollsEverySizeInBothThemes() {
        for (screen in listOf("Fold cover", "Fold inner")) {
            for (theme in listOf("Dark", "Light")) {
                for ((i, label) in listOf("2×2", "2×4", "4×4").withIndex()) {
                    ui.onNodeWithText(label).performClick()
                    ui.onNodeWithText(screen).assertIsDisplayed()
                    ui.onNodeWithText(theme).assertIsDisplayed()
                    val cell = if (screen == "Fold cover") listOf(Cell(132, 140, WidgetSize.Small),Cell(268, 140, WidgetSize.Medium),Cell(268, 292, WidgetSize.Large))[i]
                        else listOf(Cell(168, 200, WidgetSize.Small),Cell(344, 200, WidgetSize.Medium),Cell(344, 408, WidgetSize.Large))[i]
                    ui.runOnIdle {
                        val list = ui.activity.findViewById<ListView>(R.id.ticker_list)
                        val card = ui.activity.findViewById<View>(R.id.card)
                        val density = card.resources.displayMetrics.density
                        assertTrue(abs(card.width - cell.width * density) <= 1)
                        assertTrue(abs(card.height - cell.height * density) <= 1)
                        val row = list.getChildAt(0)
                        assertEquals("VOO", row.findViewById<TextView>(R.id.symbol).text.toString())
                        assertEquals("-1.49%", row.findViewById<TextView>(R.id.change).text.toString())
                        assertEquals(!cell.compact || cell.tier == 1, row.findViewById<View>(R.id.chart).visibility == View.VISIBLE)
                        assertTrue(row.findViewById<TextView>(R.id.change).layout.getEllipsisCount(0) == 0)
                        val output = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
                        if (output != null) {
                            val bitmap = Bitmap.createBitmap(card.width, card.height, Bitmap.Config.ARGB_8888)
                            card.draw(Canvas(bitmap))
                            val file = File(output, "${screen.replace(' ', '-')}-${label}-$theme.png")
                            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            bitmap.recycle()
                        }
                        list.setSelection(9)
                    }
                    ui.waitUntil(3000) { ui.activity.findViewById<ListView>(R.id.ticker_list).firstVisiblePosition > 0 }
                    ui.runOnIdle { ui.activity.findViewById<ListView>(R.id.ticker_list).setSelection(0) }
                }
                ui.onNodeWithText(theme).performClick()
            }
            ui.onNodeWithText(screen).performClick()
        }
    }
}
