package info.zhuoyin.marketviewer

import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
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
        Row(Modifier.height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back, modifier = Modifier.semantics { contentDescription = "Back" }) { BackChevron() }
            Label("Settings", 20, p.text, weight = FontWeight.Bold, lineHeight = 24.sp, letterSpacing = (-.2).sp)
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            SectionLabel("REFRESH INTERVAL", 4.dp)
            Column(Modifier.border(.5.dp, Color(if (p.dark) 0x0fffffff else 0x0a000000), RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(Color(p.surface))) {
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
            Label("Android limits standard periodic background jobs to 15 minutes. Selecting 1 or 5 minutes refreshes live while the app is open and uses scheduled alarms for widgets, which increases battery usage and may be deferred by Doze mode.",
                12, p.secondary, Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp), lines = 8, lineHeight = 16.sp)
            SectionLabel("COLORS", 20.dp)
            Row(Modifier.fillMaxWidth().border(.5.dp, Color(if (p.dark) 0x0fffffff else 0x0a000000), RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(Color(p.surface)).clickable { save { it.copy(invert = !it.invert) } }
                .heightIn(min = 64.dp).padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label("Invert Gain / Loss Colors", 16, p.text)
                    Label("Show gains in red and losses in green", 13, p.secondary, lines = 2)
                    Row(Modifier.padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2.76, -1.49).forEach { value ->
                            Label(formatChange(value, true), 11, -1, Modifier.background(Color(p.market(value, settings.invert).fill), RoundedCornerShape(4.dp))
                                .height(18.dp).padding(horizontal = 6.dp, vertical = 2.dp), FontWeight.SemiBold)
                        }
                    }
                }
                Switch(settings.invert, null, colors = SwitchDefaults.colors(checkedTrackColor = Color(p.accent), uncheckedTrackColor = Color(if (p.dark) 0xff39393d else 0xffe5e5ea), uncheckedThumbColor = Color.White, uncheckedBorderColor = Color.Transparent))
            }
            SectionLabel("THEME", 20.dp)
            Column(Modifier.border(.5.dp, Color(if (p.dark) 0x0fffffff else 0x0a000000), RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(Color(p.surface))) {
                Theme.entries.forEachIndexed { i, theme ->
                    Option(theme.label, settings.theme == theme, "") { save { it.copy(theme = theme) } }
                    if (i < Theme.entries.lastIndex) Rule()
                }
            }
            Text("All settings apply immediately to both the app and your home-screen widgets.", Modifier.fillMaxWidth().padding(12.dp), fontSize = 12.sp, lineHeight = 16.sp, color = Color(p.secondary), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable fun BackChevron() {
    val color = Color(LocalPalette.current.accent)
    Canvas(Modifier.size(22.dp)) {
        val a = Offset(size.width * .63f, size.height * .14f)
        val b = Offset(size.width * .28f, size.height * .5f)
        val c = Offset(a.x, size.height * .86f)
        drawLine(color, a, b, 2.4.dp.toPx(), StrokeCap.Round)
        drawLine(color, b, c, 2.4.dp.toPx(), StrokeCap.Round)
    }
}

@Composable private fun SectionLabel(title: String, top: Dp) {
    Label(title, 12, LocalPalette.current.secondary, Modifier.padding(start = if (title.startsWith("SUGGESTED") || title.startsWith("YAHOO")) 16.dp else 12.dp, top = top, bottom = 8.dp),
        FontWeight.SemiBold, lineHeight = 16.sp, letterSpacing = .4.sp)
}

@Composable private fun Option(title: String, selected: Boolean, detail: String, choose: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable(onClick = choose).semantics { this.selected = selected }.heightIn(min = 56.dp)
        .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(title, 16, p.text, Modifier.weight(1f))
        Label(detail, 13, p.secondary, Modifier.padding(end = 8.dp))
        Box(Modifier.width(24.dp), contentAlignment = Alignment.CenterEnd) { if (selected) Icon(Icons.Default.Check, null, Modifier.size(20.dp), tint = Color(p.accent)) }
    }
}

@Composable fun Rule() { HorizontalDivider(Modifier.padding(start = 16.dp), .5.dp, Color(LocalPalette.current.divider)) }

private val suggestions = listOf(
    Ticker("MSFT", "Microsoft Corporation", "NASDAQ · EQUITY"),
    Ticker("SPY", "SPDR S&P 500 ETF Trust", "NYSE ARCA · ETF"),
    Ticker("AVGO", "Broadcom Inc.", "NASDAQ · EQUITY"),
    Ticker("BRK-B", "Berkshire Hathaway Inc.", "NYSE · EQUITY"),
    Ticker("NFLX", "Netflix, Inc.", "NASDAQ · EQUITY"),
    Ticker("BTC-USD", "Bitcoin USD", "CCC · CRYPTOCURRENCY")
)

@Composable
fun SearchScreen(app: MarketApplication, watchlist: List<Ticker>, close: () -> Unit, detail: (Ticker) -> Unit, view: (String) -> Unit) {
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
    val snack = remember { SnackbarHostState() }
    val add: (Ticker) -> Unit = { ticker ->
        scope.launch {
            app.store.editList { it + ticker }
            app.scope.launch { app.refresh(ticker.symbol) }
            snack.currentSnackbarData?.dismiss()
            if (snack.showSnackbar("Added ${ticker.symbol} to your watchlist", "View", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
                view(ticker.symbol)
        }
    }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(Color(p.canvas)).pointerInput(Unit) {}) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(40.dp).background(Color(p.elevated), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, null, Modifier.size(18.dp), tint = Color(p.secondary))
                BasicTextField(query, { query = it }, modifier = Modifier.weight(1f).padding(start = 6.dp).focusRequester(focus)
                    .semantics { contentDescription = "Search symbols or companies" }, singleLine = true, textStyle = TextStyle(color = Color(p.text), fontSize = 16.sp),
                    cursorBrush = SolidColor(Color(p.accent)), decorationBox = { inner -> Box {
                        if (query.isEmpty()) Label("Search symbols or companies", 16, p.secondary)
                        inner()
                    } })
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }, modifier = Modifier.width(40.dp).semantics { contentDescription = "Clear search" }) {
                    Box(Modifier.size(18.dp).background(Color(if (p.dark) 0xff636366 else 0xff8e8e93), CircleShape), contentAlignment = Alignment.Center) {
                        Label("×", 12, p.canvas, weight = FontWeight.Bold)
                    }
                }
            }
            TextButton(onClick = close, contentPadding = PaddingValues(0.dp)) { Label("Cancel", 16, p.accent, weight = FontWeight.Medium) }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = Color(p.accent), trackColor = Color.Transparent)
        LazyColumn {
            if (term.isNotEmpty()) item { SectionLabel("YAHOO FINANCE RESULTS", 14.dp) }
            if (failed) item { TextButton(onClick = { retry++ }) { Text("Search unavailable · Retry") } }
            val custom = term.uppercase(Locale.ROOT).takeIf { !loading && rows.isEmpty() && it.matches(Regex("[A-Z0-9.^=-]{1,15}")) }
            items(rows, key = { "found-" + it.symbol }) { ticker -> SearchRow(ticker, watchlist, add, detail, false) }
            if (custom != null) item {
                SearchRow(Ticker(custom, custom), watchlist, add, detail, true)
            } else if (!loading && !failed && term.isNotEmpty() && rows.isEmpty()) item {
                Label("No matching symbols", 14, p.secondary, Modifier.padding(16.dp))
            }
            item { SectionLabel(if (term.isEmpty()) "SUGGESTED TICKERS" else "SUGGESTED", 14.dp) }
            items(suggestions.filter { choice -> rows.none { it.symbol == choice.symbol } }) { SearchRow(it, watchlist, add, detail, false) }
            item {
                Text(buildAnnotatedString {
                    withStyle(SpanStyle(color = Color(p.text), fontWeight = FontWeight.SemiBold)) { append("Unlisted symbol?") }
                    append(" Type any ticker (e.g. ")
                    withStyle(SpanStyle(color = Color(p.text), fontWeight = FontWeight.SemiBold)) { append("SPCX") }
                    append(") to add it manually—symbols without Yahoo quotes display a clean placeholder state.")
                }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp)
                    .background(Color(p.surface), RoundedCornerShape(12.dp)).border(.5.dp, Color(p.divider), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp), color = Color(p.secondary), fontSize = 13.sp, lineHeight = 17.sp)
            }
        }
    }
    SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).imePadding().padding(16.dp)) { message ->
        Snackbar(message, modifier = Modifier.border(.5.dp, Color(if (p.dark) 0x1affffff else p.divider), RoundedCornerShape(12.dp)), shape = RoundedCornerShape(12.dp), containerColor = Color(if (p.dark) p.elevated else p.surface),
            contentColor = Color(p.text), actionColor = Color(p.accent))
    }
    }
}

@Composable private fun SearchRow(ticker: Ticker, list: List<Ticker>, add: (Ticker) -> Unit, detail: (Ticker) -> Unit, manual: Boolean) {
    val p = LocalPalette.current
    val added = list.any { it.symbol == ticker.symbol }
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { detail(ticker) }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row {
                Label(if (manual) "Add \"${ticker.symbol}\" anyway" else ticker.symbol, 17, p.text, Modifier.alignByBaseline(), FontWeight.Bold)
                Label(ticker.exchange.uppercase(Locale.ROOT), 11, p.secondary, Modifier.alignByBaseline().padding(start = 8.dp), FontWeight.SemiBold, letterSpacing = .2.sp)
            }
            Label(if (manual) "No Yahoo Finance quote found — will display placeholder state" else ticker.name, 13, p.secondary, lines = 2)
        }
        if (added) Row(Modifier.height(26.dp).background(Color(p.surface), CircleShape).border(.5.dp, Color(p.divider), CircleShape)
            .padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val green = p.market(1.0, false).stroke
            Icon(Icons.Default.Check, null, Modifier.size(13.dp), tint = Color(green))
            Label("Added", 12, green, weight = FontWeight.SemiBold)
        } else IconButton(onClick = { add(ticker) }, modifier = Modifier.semantics { contentDescription = "Add ${ticker.symbol} to watchlist" }) {
            Box(Modifier.size(30.dp).background(Color(p.accent), CircleShape), contentAlignment = Alignment.Center) { Label("+", 22, -1) }
        }
    }
    Rule()
}
