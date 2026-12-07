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
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(Color(p.grouped)).pointerInput(Unit) {}.verticalScroll(rememberScrollState())) {
        Row(Modifier.height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back, modifier = Modifier.semantics { contentDescription = ctx.getString(R.string.nav_back) }) { BackChevron() }
            Label(ctx.getString(R.string.menu_settings), 20, p.text, weight = FontWeight.Bold, lineHeight = 24.sp, letterSpacing = (-.2).sp)
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            SectionLabel(ctx.getString(R.string.settings_section_widget_refresh), 4.dp)
            var menu by remember { mutableStateOf(false) }
            val options = listOf(R.string.interval_1m,R.string.interval_5m,R.string.interval_15m,
                R.string.interval_30m,R.string.interval_1h,R.string.interval_manual)
            val chosen = ctx.getString(options[settings.interval.ordinal])
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).background(Color(p.surface),RoundedCornerShape(14.dp))
                    .clickable { menu = true }.semantics { stateDescription = chosen }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Label(ctx.getString(R.string.settings_widget_refresh_row),16,p.text,Modifier.weight(1f))
                    Label(chosen,15,p.secondary)
                    Canvas(Modifier.padding(start = 6.dp).size(12.dp,14.dp)) {
                        val ink = Color(p.secondary)
                        for ((y,tip) in listOf(.34f to .12f,.66f to .88f)) {
                            drawLine(ink,Offset(size.width*.2f,size.height*y),Offset(size.width*.5f,size.height*tip),1.6.dp.toPx(),StrokeCap.Round)
                            drawLine(ink,Offset(size.width*.5f,size.height*tip),Offset(size.width*.8f,size.height*y),1.6.dp.toPx(),StrokeCap.Round)
                        }
                    }
                }
                Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp)) {
                DropdownMenu(menu,{ menu = false },Modifier.width(248.dp),offset = DpOffset(0.dp,4.dp),
                    shape = RoundedCornerShape(14.dp),containerColor = Color(p.surface)) {
                    Interval.entries.forEachIndexed { index, value ->
                        val selected = value == settings.interval
                        DropdownMenuItem(modifier = Modifier.background(if (selected) Color(p.accent).copy(alpha = .1f) else Color.Transparent)
                            .semantics { this.selected = selected },text = { Column {
                            Label(ctx.getString(options[index]),15,p.text)
                            val hint = when (value) {
                                Interval.One,Interval.Five -> R.string.interval_hint_scheduled
                                Interval.Fifteen -> R.string.interval_hint_default
                                Interval.Manual -> R.string.interval_hint_manual
                                else -> null
                            }
                            hint?.let { Label(ctx.getString(it),12,p.secondary) }
                        } },trailingIcon = { if (value == settings.interval) Icon(Icons.Default.Check,null,tint = Color(p.accent)) },
                            onClick = { menu = false; save { it.copy(interval = value) } })
                        if (index < Interval.entries.lastIndex) Rule()
                    }
                }
            }
            }
            Label(ctx.getString(R.string.settings_widget_refresh_footer),12,p.secondary,
                Modifier.padding(start = 12.dp,end = 12.dp,top = 8.dp),lines = 8,lineHeight = 16.sp)
            SectionLabel(ctx.getString(R.string.settings_section_colors), 20.dp)
            Row(Modifier.fillMaxWidth().border(.5.dp, Color(if (p.dark) 0x0fffffff else 0x0a000000), RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(Color(p.surface)).clickable { save { it.copy(invert = !it.invert) } }
                .heightIn(min = 64.dp).padding(start = 16.dp, end = 14.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(ctx.getString(R.string.settings_invert_title), 16, p.text)
                    Label(ctx.getString(R.string.settings_invert_subtitle), 13, p.secondary, lines = 2)
                    Row(Modifier.padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(2.76, -1.49).forEach { value ->
                            Label(formatChange(value, true), 11, -1, Modifier.background(Color(p.market(value, settings.invert).fill), RoundedCornerShape(4.dp))
                                .height(18.dp).padding(horizontal = 6.dp, vertical = 2.dp), FontWeight.SemiBold)
                        }
                    }
                }
                Switch(settings.invert, null, colors = SwitchDefaults.colors(checkedTrackColor = Color(p.accent), uncheckedTrackColor = Color(if (p.dark) 0xff39393d else 0xffe5e5ea), uncheckedThumbColor = Color.White, uncheckedBorderColor = Color.Transparent))
            }
            SectionLabel(ctx.getString(R.string.settings_section_theme), 20.dp)
            Column(Modifier.border(.5.dp, Color(if (p.dark) 0x0fffffff else 0x0a000000), RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(Color(p.surface))) {
                Theme.entries.forEachIndexed { i, theme ->
                    Option(ctx.getString(listOf(R.string.theme_light,R.string.theme_dark,R.string.theme_system)[i]), settings.theme == theme, "") { save { it.copy(theme = theme) } }
                    if (i < Theme.entries.lastIndex) Rule()
                }
            }
            SectionLabel(ctx.getString(R.string.settings_section_language), 20.dp)
            Column(Modifier.border(.5.dp,Color(p.divider),RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).background(Color(p.surface))) {
                Language.entries.forEachIndexed { index, language ->
                    val title = listOf(R.string.lang_system, R.string.lang_en, R.string.lang_zh)[index]
                    Option(ctx.getString(title), settings.language == language, "") { save { it.copy(language = language) } }
                    if (index != Language.entries.lastIndex) Rule()
                }
            }
            Text(ctx.getString(R.string.settings_global_footer), Modifier.fillMaxWidth().padding(12.dp), fontSize = 12.sp, lineHeight = 16.sp, color = Color(p.secondary), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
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
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Label(title, 12, LocalPalette.current.secondary, Modifier.padding(start = if (title.startsWith(ctx.getString(R.string.search_section_suggested)) || title.startsWith("YAHOO")) 16.dp else 12.dp, top = top, bottom = 8.dp),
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

@Composable fun Rule() {
    HorizontalDivider(Modifier.padding(start = 16.dp), .5.dp, Color(LocalPalette.current.divider)) }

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
    val ctx = androidx.compose.ui.platform.LocalContext.current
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
            app.addOrRestore(ticker,Int.MAX_VALUE,null,false)
            snack.currentSnackbarData?.dismiss()
            if (snack.showSnackbar(ctx.getString(R.string.search_added_snack, ticker.symbol), ctx.getString(R.string.search_added_view), duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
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
                    .semantics { contentDescription = ctx.getString(R.string.search_placeholder) }, singleLine = true, textStyle = TextStyle(color = Color(p.text), fontSize = 16.sp),
                    cursorBrush = SolidColor(Color(p.accent)), decorationBox = { inner -> Box {
                        if (query.isEmpty()) Label(ctx.getString(R.string.search_placeholder), 16, p.secondary)
                        inner()
                    } })
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }, modifier = Modifier.width(40.dp).semantics { contentDescription = ctx.getString(R.string.search_clear) }) {
                    Box(Modifier.size(18.dp).background(Color(if (p.dark) 0xff636366 else 0xff8e8e93), CircleShape), contentAlignment = Alignment.Center) {
                        Label("×", 12, p.canvas, weight = FontWeight.Bold)
                    }
                }
            }
            TextButton(onClick = close, contentPadding = PaddingValues(0.dp)) { Label(ctx.getString(R.string.action_cancel), 16, p.accent, weight = FontWeight.Medium) }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = Color(p.accent), trackColor = Color.Transparent)
        LazyColumn {
            if (term.isNotEmpty()) item { SectionLabel(ctx.getString(R.string.search_section_yahoo), 14.dp) }
            if (failed) item { TextButton(onClick = { retry++ }) { Text(ctx.getString(R.string.search_unavailable_retry)) } }
            val custom = term.uppercase(Locale.ROOT).takeIf { !loading && rows.isEmpty() && it.matches(Regex("[A-Z0-9.^=-]{1,15}")) }
            items(rows, key = { "found-" + it.symbol }) { ticker -> SearchRow(ticker, watchlist, add, detail, false) }
            if (custom != null) item {
                SearchRow(Ticker(custom, custom), watchlist, add, detail, true)
            } else if (!loading && !failed && term.isNotEmpty() && rows.isEmpty()) item {
                Label(ctx.getString(R.string.search_no_matches), 14, p.secondary, Modifier.padding(16.dp))
            }
            item { SectionLabel(if (term.isEmpty()) ctx.getString(R.string.search_section_suggested_all) else ctx.getString(R.string.search_section_suggested), 14.dp) }
            items(suggestions.filter { choice -> rows.none { it.symbol == choice.symbol } }) { SearchRow(it, watchlist, add, detail, false) }
            item {
                Text(buildAnnotatedString {
                    withStyle(SpanStyle(color = Color(p.text), fontWeight = FontWeight.SemiBold)) { append(ctx.getString(R.string.search_unlisted_bold)) }
                    append(ctx.getString(R.string.search_unlisted_body,"SPCX"))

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
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val added = list.any { it.symbol == ticker.symbol }
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { detail(ticker) }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row {
                Label(if (manual) ctx.getString(R.string.search_add_anyway,ticker.symbol) else ticker.symbol, 17, p.text, Modifier.alignByBaseline(), FontWeight.Bold)
                Label(ticker.exchange.uppercase(Locale.ROOT), 11, p.secondary, Modifier.alignByBaseline().padding(start = 8.dp), FontWeight.SemiBold, letterSpacing = .2.sp)
            }
            Label(if (manual) ctx.getString(R.string.search_manual_desc) else ticker.name, 13, p.secondary, lines = 2)
        }
        if (added) Row(Modifier.height(26.dp).background(Color(p.surface), CircleShape).border(.5.dp, Color(p.divider), CircleShape)
            .padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val green = p.market(1.0, false).stroke
            Icon(Icons.Default.Check, null, Modifier.size(13.dp), tint = Color(green))
            Label(ctx.getString(R.string.search_added_badge), 12, green, weight = FontWeight.SemiBold)
        } else IconButton(onClick = { add(ticker) }, modifier = Modifier.semantics { contentDescription = ctx.getString(R.string.a11y_add_symbol, ticker.symbol) }) {
            Box(Modifier.size(30.dp).background(Color(p.accent), CircleShape), contentAlignment = Alignment.Center) { Label("+", 22, -1) }
        }
    }
    Rule()
}
