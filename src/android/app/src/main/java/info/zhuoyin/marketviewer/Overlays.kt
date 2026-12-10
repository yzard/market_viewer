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
import androidx.compose.ui.platform.testTag
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.lifecycle.compose.LifecycleResumeEffect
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(settings: Settings, back: () -> Unit, save: ((Settings) -> Settings) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val host = androidx.activity.compose.LocalActivity.current ?: ctx
    var exact by remember { mutableStateOf(canUseExact(ctx)) }
    LifecycleResumeEffect(ctx) {
        val allowed = canUseExact(ctx)
        if (allowed != exact) {
            val app = ctx.applicationContext as MarketApplication
            app.scope.launch { WidgetRefresh.configure(app, app.store.state.first()) }
        }
        exact = allowed
        onPauseOrDispose {}
    }
    Column(Modifier.fillMaxSize().background(Color(p.grouped)).pointerInput(Unit) {}.verticalScroll(rememberScrollState())) {
        Row(Modifier.height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back, modifier = Modifier.semantics { contentDescription = ctx.getString(R.string.nav_back) }) { BackChevron() }
            Label(ctx.getString(R.string.menu_settings), 20, p.text, weight = FontWeight.Bold, lineHeight = 24.sp, letterSpacing = (-.2).sp)
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            SectionLabel(ctx.getString(R.string.settings_section_widget_refresh), 4.dp)
            val shape = RoundedCornerShape(14.dp)
            val card = Modifier.fillMaxWidth()
                .border(.5.dp, Color(if (p.dark) 0x0fffffff else 0x0a000000), shape)
                .clip(shape).background(Color(p.surface))
            Column(card) {
                SettingsDropdownRow(ctx.getString(R.string.settings_widget_refresh_row), Interval.entries,
                    settings.interval, 248.dp, { ctx.getString(it.labelResource) },
                    hint = { value ->
                        when (value) {
                            Interval.One, Interval.Five -> ctx.getString(R.string.interval_hint_scheduled)
                            Interval.Fifteen -> ctx.getString(R.string.interval_hint_default)
                            Interval.Manual -> ctx.getString(R.string.interval_hint_manual)
                            else -> null
                        }
                    }) { value -> save { it.copy(interval = value) } }
                if (Build.VERSION.SDK_INT >= 31 && settings.interval == Interval.One && !exact) {
                    Rule()
                    Row(Modifier.fillMaxWidth().testTag("exactAlarmHint").clickable { host.openExactAlarmSettings() }
                        .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Label(ctx.getString(R.string.settings_exact_alarm_title), 14, p.text, weight = FontWeight.SemiBold, lines = 2)
                            Label(ctx.getString(R.string.settings_exact_alarm_body), 12, p.secondary, lines = 3, lineHeight = 16.sp)
                        }
                        Label(ctx.getString(R.string.settings_exact_alarm_action), 13, p.accent, weight = FontWeight.SemiBold)
                    }
                }
            }
            Label(ctx.getString(R.string.settings_widget_refresh_footer),12,p.secondary,
                Modifier.padding(start = 12.dp,end = 12.dp,top = 8.dp),lines = 8,lineHeight = 16.sp)
            SectionLabel(ctx.getString(R.string.settings_section_colors), 20.dp)
            Row(card.clickable { save { it.copy(invert = !it.invert) } }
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
            SectionLabel(ctx.getString(R.string.settings_section_display), 20.dp)
            Column(card) {
                SettingsDropdownRow(ctx.getString(R.string.settings_theme_row), Theme.entries, settings.theme, 220.dp,
                    { ctx.getString(it.labelResource) }) { value -> save { it.copy(theme = value) } }
                Rule()
                SettingsDropdownRow(ctx.getString(R.string.settings_language_row), Language.entries, settings.language, 220.dp,
                    { ctx.getString(it.labelResource) }) { value -> save { it.copy(language = value) } }
            }
            Text(ctx.getString(R.string.settings_global_footer), Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 16.dp), fontSize = 12.sp, lineHeight = 16.sp, color = Color(p.secondary), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@androidx.annotation.RequiresApi(31)
private fun android.content.Context.openExactAlarmSettings() {
    val host = activity()
    for (uri in listOf(android.net.Uri.fromParts("package", packageName, null), null)) {
        val intent = Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, uri)
        if (host == null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            (host ?: this).startActivity(intent)
            return
        } catch (_: android.content.ActivityNotFoundException) {
        } catch (_: SecurityException) {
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

private val Interval.labelResource get() = when (this) {
    Interval.One -> R.string.interval_1m
    Interval.Five -> R.string.interval_5m
    Interval.Fifteen -> R.string.interval_15m
    Interval.Thirty -> R.string.interval_30m
    Interval.Hour -> R.string.interval_1h
    Interval.Manual -> R.string.interval_manual
}

private val Theme.labelResource get() = when (this) {
    Theme.Light -> R.string.theme_light
    Theme.Dark -> R.string.theme_dark
    Theme.System -> R.string.theme_system
}

private val Language.labelResource get() = when (this) {
    Language.System -> R.string.lang_system
    Language.English -> R.string.lang_en
    Language.Chinese -> R.string.lang_zh
}

@Composable private fun <T> SettingsDropdownRow(
    title: String, choices: List<T>, current: T, menuWidth: Dp, label: (T) -> String,
    hint: (T) -> String? = { null }, choose: (T) -> Unit
) {
    val p = LocalPalette.current
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = label(current)
    val valueColor = if (expanded) p.accent else p.secondary
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .background(if (expanded) Color(p.text).copy(alpha = .035f) else Color.Transparent)
            .clickable(role = Role.DropdownList) { expanded = true }
            .semantics { stateDescription = selectedLabel }.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Label(title, 16, p.text, Modifier.weight(1f).padding(end = 12.dp), lines = 2, lineHeight = 21.sp)
            Label(selectedLabel, 15, valueColor, weight = if (expanded) FontWeight.Medium else FontWeight.Normal, lineHeight = 20.sp)
            Canvas(Modifier.padding(start = 6.dp).size(12.dp, 14.dp)) {
                val ink = Color(valueColor)
                for ((y, tip) in listOf(.34f to .12f, .66f to .88f)) {
                    drawLine(ink, Offset(size.width*.2f,size.height*y), Offset(size.width*.5f,size.height*tip), 1.6.dp.toPx(), StrokeCap.Round)
                    drawLine(ink, Offset(size.width*.5f,size.height*tip), Offset(size.width*.8f,size.height*y), 1.6.dp.toPx(), StrokeCap.Round)
                }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp).width(menuWidth)) {
            DropdownMenu(expanded, { expanded = false }, Modifier.width(menuWidth), offset = DpOffset(0.dp, 4.dp),
                shape = RoundedCornerShape(14.dp), containerColor = Color(p.surface), shadowElevation = 12.dp,
                border = BorderStroke(.5.dp, Color(if (p.dark) 0x1fffffff else 0x17000000))) {
                choices.forEachIndexed { index, value ->
                    val chosen = value == current
                    DropdownMenuItem(
                        modifier = Modifier.heightIn(min = 46.dp)
                            .background(if (chosen) Color(p.accent).copy(alpha = if (p.dark) .1f else .08f) else Color.Transparent)
                            .semantics { selected = chosen },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        text = { Column {
                            Label(label(value), 15, if (chosen) p.accent else p.text,
                                weight = if (chosen) FontWeight.SemiBold else FontWeight.Normal, lineHeight = 19.sp)
                            hint(value)?.let { Label(it, 12, p.secondary, Modifier.padding(top = 1.dp)) }
                        } },
                        trailingIcon = { if (chosen) Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = Color(p.accent)) },
                        onClick = { expanded = false; choose(value) }
                    )
                    if (index < choices.lastIndex) HorizontalDivider(Modifier.padding(start = 14.dp), .5.dp, Color(p.divider))
                }
            }
        }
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
fun SearchScreen(
    app: MarketApplication,
    watchlist: List<Ticker>,
    close: () -> Unit,
    detail: (Ticker) -> Unit,
    view: (String) -> Unit,
    pick: ((Ticker) -> Unit)? = null,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val pickMode = pick != null
    val placeholder = ctx.getString(if (pickMode) R.string.lot_search_placeholder else R.string.search_placeholder)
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
    val onRowClick: (Ticker) -> Unit = if (pick != null) ({ ticker -> pick(ticker); close() }) else detail
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(Color(p.canvas)).pointerInput(Unit) {}) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(40.dp).background(Color(p.elevated), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, null, Modifier.size(18.dp), tint = Color(p.secondary))
                BasicTextField(query, { query = it }, modifier = Modifier.weight(1f).padding(start = 6.dp).focusRequester(focus)
                    .semantics { contentDescription = placeholder }, singleLine = true, textStyle = TextStyle(color = Color(p.text), fontSize = 16.sp),
                    cursorBrush = SolidColor(Color(p.accent)), decorationBox = { inner -> Box {
                        if (query.isEmpty()) Label(placeholder, 16, p.secondary)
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
            items(rows, key = { "found-" + it.symbol }) { ticker -> SearchRow(ticker, watchlist, add, onRowClick, false, pickMode) }
            if (custom != null) item {
                SearchRow(Ticker(custom, custom), watchlist, add, onRowClick, true, pickMode)
            } else if (!loading && !failed && term.isNotEmpty() && rows.isEmpty()) item {
                Label(ctx.getString(R.string.search_no_matches), 14, p.secondary, Modifier.padding(16.dp))
            }
            if (pickMode && term.isEmpty() && watchlist.isNotEmpty()) {
                item { SectionLabel(ctx.getString(R.string.search_section_watchlist), 14.dp) }
                items(watchlist, key = { "watch-" + it.symbol }) { ticker -> SearchRow(ticker, watchlist, add, onRowClick, false, true) }
            }
            item { SectionLabel(if (term.isEmpty()) ctx.getString(R.string.search_section_suggested_all) else ctx.getString(R.string.search_section_suggested), 14.dp) }
            val exclude = (rows + if (pickMode && term.isEmpty()) watchlist else emptyList()).map(Ticker::symbol).toSet()
            items(suggestions.filter { it.symbol !in exclude }) { SearchRow(it, watchlist, add, onRowClick, false, pickMode) }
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

@Composable private fun SearchRow(ticker: Ticker, list: List<Ticker>, add: (Ticker) -> Unit, detail: (Ticker) -> Unit, manual: Boolean, pickMode: Boolean) {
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
        if (!pickMode) {
            if (added) Row(Modifier.height(26.dp).background(Color(p.surface), CircleShape).border(.5.dp, Color(p.divider), CircleShape)
                .padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val green = p.market(1.0, false).stroke
                Icon(Icons.Default.Check, null, Modifier.size(13.dp), tint = Color(green))
                Label(ctx.getString(R.string.search_added_badge), 12, green, weight = FontWeight.SemiBold)
            } else IconButton(onClick = { add(ticker) }, modifier = Modifier.semantics { contentDescription = ctx.getString(R.string.a11y_add_symbol, ticker.symbol) }) {
                Box(Modifier.size(30.dp).background(Color(p.accent), CircleShape), contentAlignment = Alignment.Center) { Label("+", 22, -1) }
            }
        }
    }
    Rule()
}
