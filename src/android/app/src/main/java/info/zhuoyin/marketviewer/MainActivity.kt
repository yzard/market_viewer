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
          weight: FontWeight = FontWeight.Normal, lines: Int = 1) {
    Text(value, modifier, color = Color(color), fontSize = size.sp, fontWeight = weight,
        lineHeight = (size * 1.2f).sp, maxLines = lines, overflow = TextOverflow.Ellipsis,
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
            CompositionLocalProvider(LocalPalette provides p) {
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
    LaunchedEffect(lifecycle, interval) {
        if (interval != Interval.Manual) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val due = app.store.state.first().snapshot.attempted + interval.minutes * 60_000L
                delay((due - System.currentTimeMillis()).coerceIn(0, interval.minutes * 60_000L))
                app.refresh(minAge = interval.minutes * 60_000L)
            }
        }
    }
    val refresh: () -> Unit = { if (!app.busy.value) scope.launch { app.refresh() }; Unit }
    BackHandler(page != "Stocks" || edit) { if (page != "Stocks") page = "Stocks" else edit = false }
    Box(Modifier.fillMaxSize().background(Color(if (page == "Settings") p.grouped else p.canvas))
        .windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            Box(if (page == "Stocks") Modifier else Modifier.clearAndSetSemantics {}) {
                StockList(state, busy, edit, snack, refresh, { page = it }, { edit = !edit }, { restore = true }) { ticker ->
                    val index = state.tickers.indexOf(ticker)
                    scope.launch {
                        app.store.editList { list -> list.filterNot { it.symbol == ticker.symbol } }
                        snack.currentSnackbarData?.dismiss()
                        if (snack.showSnackbar("Removed ${ticker.symbol}", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
                            app.store.editList { list -> list.toMutableList().apply { add(index.coerceIn(0, size), ticker) } }
                    }
                }
            }
            when (page) {
                "Settings" -> SettingsScreen(state.settings, { page = "Stocks" }) { transform ->
                    scope.launch { app.store.changeSettings(transform) }
                }
                "Search" -> SearchScreen(app, state.tickers, { page = "Stocks" })
                "News" -> NewsScreen(state, busy, refresh) { page = "Stocks" }
            }
        }
    }
    if (restore) AlertDialog(onDismissRequest = { restore = false }, title = { Text("Restore default 11 tickers?") },
        text = { Text("Your current list order will be replaced.") }, confirmButton = {
            TextButton(onClick = { restore = false; scope.launch { app.store.editList { defaults } } }) { Text("Restore") }
        }, dismissButton = { TextButton(onClick = { restore = false }) { Text("Cancel") } })
}
