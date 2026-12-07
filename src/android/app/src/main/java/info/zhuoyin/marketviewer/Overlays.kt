package info.zhuoyin.marketviewer

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(settings: Settings, back: () -> Unit, save: ((Settings) -> Settings) -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(Color(p.grouped)).pointerInput(Unit) {}.verticalScroll(rememberScrollState())) {
        Row(Modifier.height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = back, contentPadding = PaddingValues(horizontal = 14.dp), modifier = Modifier.width(48.dp).semantics { contentDescription = "Back" }) {
                Label("‹", 32, p.accent)
            }
            Label("Settings", 20, p.text, weight = FontWeight.Bold)
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            SectionLabel("REFRESH INTERVAL")
            Column(Modifier.clip(RoundedCornerShape(14.dp)).background(Color(p.surface))) {
                Interval.entries.forEachIndexed { i, value ->
                    val detail = when (value) {
                        Interval.One, Interval.Five -> "Live + scheduled"
                        Interval.Fifteen -> "Default"
                        Interval.Manual -> "Pull to refresh"
                        else -> ""
                    }
                    Option(value.label, settings.interval == value, detail) { save { it.copy(interval = value) } }
                    if (i < Interval.entries.lastIndex) Rule()
                }
            }
            Label("Android schedules periodic jobs every 15 minutes or longer. At 1 or 5 minutes, widgets use alarms. Doze can delay updates, and frequent refreshes use more battery.",
                12, p.secondary, Modifier.padding(8.dp), lines = 6)
            SectionLabel("COLORS")
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(p.surface)).clickable { save { it.copy(invert = !it.invert) } }
                .padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label("Invert Gain / Loss Colors", 16, p.text)
                    Label("Show gains in red and losses in green", 13, p.secondary, lines = 2)
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(2.76, -.94).forEach { value ->
                            Label(formatChange(value, true), 11, -1, Modifier.background(Color(p.market(value, settings.invert).fill), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp), FontWeight.SemiBold)
                        }
                    }
                }
                Switch(settings.invert, null)
            }
            SectionLabel("THEME")
            Column(Modifier.clip(RoundedCornerShape(14.dp)).background(Color(p.surface))) {
                Theme.entries.forEachIndexed { i, theme ->
                    Option(theme.label, settings.theme == theme, "") { save { it.copy(theme = theme) } }
                    if (i < Theme.entries.lastIndex) Rule()
                }
            }
            Label("All settings apply immediately to the app and home-screen widgets.", 12, p.secondary, Modifier.padding(12.dp), lines = 3)
        }
    }
}

@Composable private fun SectionLabel(title: String) {
    Label(title, 12, LocalPalette.current.secondary, Modifier.padding(start = 8.dp, top = 16.dp, bottom = 6.dp), FontWeight.Medium)
}

@Composable private fun Option(title: String, selected: Boolean, detail: String, choose: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable(onClick = choose).semantics { this.selected = selected }.heightIn(min = 56.dp)
        .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(title, 16, p.text, Modifier.weight(1f))
        Label(detail, 12, p.secondary)
        Box(Modifier.width(24.dp), contentAlignment = Alignment.CenterEnd) { if (selected) Label("✓", 18, p.accent) }
    }
}

@Composable fun Rule() { HorizontalDivider(Modifier.padding(start = 16.dp), .5.dp, Color(LocalPalette.current.divider)) }

private val suggestions = listOf(Ticker("SPY", "SPDR S&P 500 ETF Trust"), Ticker("MSFT", "Microsoft Corporation"),
    Ticker("BRK-B", "Berkshire Hathaway Inc."), Ticker("AVGO", "Broadcom Inc."), Ticker("NFLX", "Netflix, Inc."), Ticker("BTC-USD", "Bitcoin USD"))

@Composable
fun SearchScreen(app: MarketApplication, watchlist: List<Ticker>, close: () -> Unit) {
    val p = LocalPalette.current
    var query by rememberSaveable { mutableStateOf("") }
    var rows by remember { mutableStateOf(emptyList<Ticker>()) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val term = query.trim()
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(term, retry) {
        rows = emptyList(); failed = false; loading = term.isNotEmpty()
        if (term.isEmpty()) return@LaunchedEffect
        delay(300)
        try { rows = app.yahoo.search(term) } catch (_: IOException) { failed = true }
        loading = false
    }
    Column(Modifier.fillMaxSize().background(Color(p.canvas)).pointerInput(Unit) {}) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(40.dp).background(Color(p.elevated), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, null, Modifier.size(18.dp), tint = Color(p.secondary))
                BasicTextField(query, { query = it }, modifier = Modifier.weight(1f).padding(start = 6.dp).focusRequester(focus)
                    .semantics { contentDescription = "Search symbols or companies" }, singleLine = true, textStyle = TextStyle(color = Color(p.text), fontSize = 16.sp),
                    cursorBrush = SolidColor(Color(p.accent)), decorationBox = { inner -> Box {
                        if (query.isEmpty()) Label("Search symbols or companies", 15, p.secondary)
                        inner()
                    } })
                if (query.isNotEmpty()) Label("×", 18, p.secondary, Modifier.clickable { query = "" }.padding(4.dp))
            }
            TextButton(onClick = close) { Text("Cancel") }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
        LazyColumn {
            if (term.isNotEmpty()) item { SectionLabel("YAHOO FINANCE RESULTS") }
            if (failed) item { TextButton(onClick = { retry++ }) { Text("Search unavailable · Retry") } }
            val custom = term.uppercase(Locale.ROOT).takeIf { !loading && rows.isEmpty() && it.matches(Regex("[A-Z0-9.^=-]{1,15}")) }
            val add: (Ticker) -> Unit = { ticker ->
                scope.launch {
                    app.store.editList { it + ticker }
                    Toast.makeText(app, "Added ${ticker.symbol} to watchlist", Toast.LENGTH_SHORT).show()
                    app.scope.launch { app.refresh(ticker.symbol) }
                }
            }
            items(rows, key = { "found-" + it.symbol }) { ticker -> SearchRow(ticker, watchlist, add) }
            if (custom != null) item {
                SearchRow(Ticker(custom, "Add unlisted symbol · Quote may be unavailable"), watchlist, add)
            } else if (!loading && !failed && term.isNotEmpty() && rows.isEmpty()) item {
                Label("No matching symbols", 14, p.secondary, Modifier.padding(16.dp))
            }
            item { SectionLabel("SUGGESTED TICKERS") }
            items(suggestions.filter { choice -> rows.none { it.symbol == choice.symbol } }) { SearchRow(it, watchlist, add) }
        }
    }
}

@Composable private fun SearchRow(ticker: Ticker, list: List<Ticker>, add: (Ticker) -> Unit) {
    val p = LocalPalette.current
    val added = list.any { it.symbol == ticker.symbol }
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(enabled = !added) { add(ticker) }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(ticker.symbol, 17, p.text, weight = FontWeight.Bold)
                Label(ticker.exchange, 11, p.secondary, Modifier.padding(start = 6.dp))
            }
            Label(ticker.name, 13, p.secondary)
        }
        if (added) Label("✓ Added", 13, p.accent, Modifier.background(Color(p.elevated), CircleShape).padding(6.dp))
        else Box(Modifier.size(30.dp).background(Color(p.accent), CircleShape), contentAlignment = Alignment.Center) { Label("+", 22, -1) }
    }
    Rule()
}
