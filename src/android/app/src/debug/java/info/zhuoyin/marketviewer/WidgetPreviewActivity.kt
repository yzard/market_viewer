package info.zhuoyin.marketviewer

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.sin

class WidgetPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val sizes = listOf(listOf(Cell(132, 140, WidgetSize.Small), Cell(268, 140, WidgetSize.Medium), Cell(268, 292, WidgetSize.Large)),
            listOf(Cell(168, 200, WidgetSize.Small), Cell(344, 200, WidgetSize.Medium), Cell(344, 408, WidgetSize.Large)))
        val names = listOf("2×2", "2×4", "4×4")
        val demo = previewMarketState()
        setContent {
            var screen by rememberSaveable { mutableIntStateOf(intent.getIntExtra("screen", 0).coerceIn(0, 1)) }
            var size by rememberSaveable { mutableIntStateOf(intent.getIntExtra("size", 0).coerceIn(0, 2)) }
            var dark by rememberSaveable { mutableStateOf(intent.getBooleanExtra("dark", true)) }
            val cell = sizes[screen][size]
            MaterialTheme {
                Column(Modifier.fillMaxSize().background(Color(0xffdce1e7)).safeDrawingPadding().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Widget preview", style = MaterialTheme.typography.headlineSmall)
                    Row { names.forEachIndexed { index, name -> TextButton(onClick = { size = index }) { Text(name) } } }
                    Row {
                        TextButton(onClick = { screen = 1 - screen }) { Text(if (screen == 0) "Fold cover" else "Fold inner") }
                        TextButton(onClick = { dark = !dark }) { Text(if (dark) "Dark" else "Light") }
                    }
                    Text("${names[size]} · ${cell.width} × ${cell.height} dp · Sample prices")
                    Spacer(Modifier.height(12.dp))
                    key(screen, size, dark) {
                        Box(Modifier.horizontalScroll(rememberScrollState())) {
                            AndroidView(modifier = Modifier.requiredSize(cell.width.dp, cell.height.dp), factory = { context ->
                                val parent = FrameLayout(context)
                                val card = StockWidget.frame(context, null, cell, demo, dark).apply(context, parent)
                                val rows = WidgetRowSet(context, cell, demo, dark)
                                card.findViewById<ListView>(R.id.ticker_list).adapter = object : BaseAdapter() {
                                    override fun getCount() = demo.tickers.size + if (cell.header) 0 else 1
                                    override fun getItem(position: Int) = demo.tickers.getOrNull(position)
                                    override fun getItemId(position: Int) = position.toLong()
                                    override fun getView(position: Int, convertView: View?, parent: ViewGroup) =
                                        rows.row(position).apply(context, parent)
                                }
                                card
                            })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val manager = AppWidgetManager.getInstance(this@WidgetPreviewActivity)
                    Button(enabled = manager.isRequestPinAppWidgetSupported, onClick = {
                        manager.requestPinAppWidget(ComponentName(this@WidgetPreviewActivity, StockWidget.providers[size]), null, null)
                    }) { Text("Pin ${names[size]} widget") }
                }
            }
        }
    }
}

internal fun previewMarketState() = MarketState(snapshot = Snapshot(quotes = defaults.mapIndexedNotNull { i, ticker ->
    if (ticker.symbol == "SPCX") return@mapIndexedNotNull null
    val price = listOf(669.37,518.42,184.65,142.88,0.0,138.15,242.90,176.49,224.30,612.80,354.10)[i]
    val percent = listOf(-1.49,-1.82,1.24,2.76,0.0,-.94,.68,1.15,1.93,-.53,3.41)[i]
    val previous = price / (1 + percent / 100)
    val points = (0..48).map { j -> previous + (price - previous) * j/48 + sin(j*1.73+i)*price*.0008 }
    ticker.symbol to Quote(price, previous, points, System.currentTimeMillis())
}.toMap()))
