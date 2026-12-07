package info.zhuoyin.marketviewer

import android.appwidget.*
import android.content.ComponentName
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.util.SizeF
import android.widget.FrameLayout
import android.widget.ListView
import android.widget.TextView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import kotlin.math.roundToInt

class HostedWidgetTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun frameworkHostBindsServiceAndReceivesWatchlistEdits() {
        val activity = ui.activity
        val app = activity.application as MarketApplication
        val manager = AppWidgetManager.getInstance(app)
        val host = AppWidgetHost(activity, 641)
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun permission(command: String) {
            val pipe = automation.executeShellCommand("appwidget $command --package ${app.packageName}")
            ParcelFileDescriptor.AutoCloseInputStream(pipe).use { it.readBytes() }
        }
        val before = runBlocking { app.store.state.first() }
        val id = host.allocateAppWidgetId()
        try {
            permission("grantbind")
            val size = SizeF(268f, 140f)
            val options = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 268)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140)
                putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(size))
            }
            assertTrue(manager.bindAppWidgetIdIfAllowed(id, ComponentName(app, MediumWidget::class.java), options))
            lateinit var card: AppWidgetHostView
            ui.runOnUiThread {
                host.startListening()
                card = host.createView(activity, id, manager.getAppWidgetInfo(id))
                val density = app.resources.displayMetrics.density
                activity.addContentView(card, FrameLayout.LayoutParams((268 * density).roundToInt(), (140 * density).roundToInt()))
            }
            fun firstSymbol(): String? = ui.runOnUiThread {
                card.findViewById<ListView>(R.id.ticker_list)?.getChildAt(0)?.findViewById<TextView>(R.id.symbol)?.text?.toString()
            }
            ui.waitUntil(15000) { firstSymbol() == "VOO" }
            runBlocking {
                app.store.changeSettings { it.copy(theme = Theme.Dark, interval = Interval.Manual, invert = true) }
                app.store.editList { it.filterNot { ticker -> ticker.symbol == "VOO" } }
            }
            ui.waitUntil(15000) {
                ui.runOnUiThread {
                    val list = card.findViewById<ListView>(R.id.ticker_list)
                    val symbol = list?.getChildAt(0)?.findViewById<TextView>(R.id.symbol)
                    symbol?.text == "QQQ" && symbol.currentTextColor == Palette(true).text
                }
            }
        } finally {
            host.stopListening()
            host.deleteHost()
            permission("revokebind")
            runBlocking {
                app.store.changeSettings { before.settings }
                app.store.editList { before.tickers }
            }
        }
    }
}
