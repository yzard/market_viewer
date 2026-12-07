package info.zhuoyin.marketviewer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

val LocalPalette = staticCompositionLocalOf { Palette(false) }

@Composable
fun Label(value: String, size: Int, color: Int, modifier: Modifier = Modifier,
          weight: FontWeight = FontWeight.Normal, lines: Int = 1, lineHeight: TextUnit = (size * 1.2f).sp,
          letterSpacing: TextUnit = 0.sp) {
    Text(value, modifier, color = Color(color), fontSize = size.sp, fontWeight = weight,
        lineHeight = lineHeight, letterSpacing = letterSpacing, maxLines = lines, overflow = TextOverflow.Ellipsis,
        style = TextStyle(fontFeatureSettings = "tnum"))
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as MarketApplication
        setContent {
            val state by remember { app.store.state }.collectAsStateWithLifecycle(initialValue = null)
            val model = state ?: return@setContent
            val dark = model.settings.theme.dark(isSystemInDarkTheme())
            val p = remember(dark) { Palette(dark) }
            SideEffect {
                val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
            }
            CompositionLocalProvider(LocalPalette provides p, LocalMarketClock provides app.clock) {
                MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(p.accent), surface = Color(p.surface))
                    else lightColorScheme(primary = Color(p.accent), surface = Color(p.surface))) {
                    MarketScreen(app, model)
                }
            }
        }
    }
}

@Composable
private fun MarketScreen(app: MarketApplication, state: MarketState) {
    val p = LocalPalette.current
    var page by rememberSaveable { mutableStateOf("Stocks") }
    var edit by rememberSaveable { mutableStateOf(false) }
    var restore by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    val busy by app.busy.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val interval = state.settings.interval
    LaunchedEffect(lifecycle, interval, state.tickers) {
        if (interval != Interval.Manual) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val due = refreshDue(app.store.state.first(),app.clock,false)
                delay((due - app.clock.millis()).coerceAtLeast(0L))
                app.refresh(trigger = RefreshTrigger.Foreground)
            }
        }
    }
    val refresh: () -> Unit = { if (!app.busy.value) scope.launch { app.refresh() }; Unit }
    var detail by rememberSaveable { mutableStateOf<Ticker?>(null) }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val openDetail: (Ticker) -> Unit = { focus.clearFocus(); detail = it }
    BackHandler(detail == null && (page != "Stocks" || edit)) { if (page != "Stocks") page = "Stocks" else edit = false }
    Box(Modifier.fillMaxSize().background(Color(if (page == "Settings") p.grouped else p.canvas))
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            Box(if (page == "Stocks" && detail == null) Modifier else Modifier.clearAndSetSemantics {}) {
                StockList(state, list, openDetail, busy, edit, snack, refresh, { page = it }, { edit = !edit }, { restore = true },
                    { ticker, target -> scope.launch { app.store.move(ticker.symbol, target.symbol) } }) { ticker ->
                    val index = state.tickers.indexOf(ticker)
                    scope.launch {
                        app.store.editList { list -> list.filterNot { it.symbol == ticker.symbol } }
                        snack.currentSnackbarData?.dismiss()
                        if (snack.showSnackbar("Removed ${ticker.symbol}", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
                            app.store.restore(ticker, index)
                    }
                }
            }
            val overlay = page == "Settings" || page == "Search" || detail != null
            Box((if (overlay) Modifier.fillMaxSize().background(Color(if (page == "Settings") p.grouped else p.canvas)) else Modifier)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
                when (page) {
                    "Settings" -> SettingsScreen(state.settings, { page = "Stocks" }) { transform ->
                        scope.launch { app.store.changeSettings(transform) }
                    }
                    "Search" -> Box(if (detail == null) Modifier else Modifier.clearAndSetSemantics {}) {
                        SearchScreen(app, state.tickers, { page = "Stocks" }, openDetail) { symbol ->
                            page = "Stocks"
                            scope.launch {
                                val latest = app.store.state.first()
                                val index = latest.tickers.indexOfFirst { it.symbol == symbol }
                                if (index >= 0) list.scrollToItem(index + 1 + (if (latest.snapshot.failed.isEmpty()) 0 else 1) + (if (edit) 1 else 0))
                            }
                        }
                    }
                    "News" -> NewsScreen(state, busy, refresh) { page = "Stocks" }
                }
                detail?.let { ticker -> key(ticker.symbol) {
                    BackHandler { detail = null }
                    StockDetail(app, state, ticker, page) { detail = null }
                } }
            }
        }
    }
    if (restore) AlertDialog(onDismissRequest = { restore = false }, title = { Text("Restore default 11 tickers?") },
        text = { Text("Your current list order will be replaced.") }, confirmButton = {
            TextButton(onClick = { restore = false; scope.launch { app.store.editList { defaults } } }) { Text("Restore") }
        }, dismissButton = { TextButton(onClick = { restore = false }) { Text("Cancel") } })
}
