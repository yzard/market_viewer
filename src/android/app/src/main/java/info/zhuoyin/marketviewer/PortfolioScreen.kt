package info.zhuoyin.marketviewer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PortfolioScreen(app: MarketApplication, state: MarketState, edit: Boolean, pane: Boolean,
    attemptFinished: Boolean, refresh: () -> Unit, close: () -> Unit, search: () -> Unit, detail: (Ticker) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val clock = displayClock()
    val tickers = state.portfolioTickers()
    val rows = tickers.mapNotNull { ticker ->
        val pos = state.positions[ticker.symbol] ?: return@mapNotNull null
        val quote = state.snapshot.quotes[ticker.symbol]
        val venue = resolveVenue(ticker, quote?.venue ?: VenueInfo())
        val date = venue.tradeDate(clock.instant())
        val market = marketSchedule(ticker, quote?.venue ?: VenueInfo(), clock)
        holding(ticker, pos, quote, market, market?.tradeDate ?: date, state.yearEnds[ticker.symbol])
    }
    val busy by app.busy.collectAsState()
    val awaiting = remember { mutableStateMapOf<String,Boolean>() }
    var retry by remember { mutableIntStateOf(0) }
    val requests = rows.filter { !it.openedThisYear }.map { Triple(it.ticker, it.position, it.date) }
    LaunchedEffect(edit, requests, retry) {
        awaiting.clear()
        if (edit) return@LaunchedEffect
        requests.forEach { (ticker,position,date) ->
            if (state.yearEnds[ticker.symbol]?.usable(position,date) != true) awaiting[ticker.symbol] = true
        }
        for ((ticker, position, date) in requests) {
            val cached = state.yearEnds[ticker.symbol]
            if (cached?.usable(position, date) == true && cached.fetchedOn == date.toString()) continue
            val zone = resolveVenue(ticker, state.snapshot.quotes[ticker.symbol]?.venue ?: VenueInfo()).zone
            val value = try { app.yahoo.yearEnd(ticker.symbol, date, zone) } catch (_: IOException) { null }
            if (value != null) app.store.saveYearEnd(ticker.symbol, position, value)
            awaiting.remove(ticker.symbol)
        }
    }
    var editor by rememberSaveable { mutableStateOf<Ticker?>(null) }
    var columnSheet by rememberSaveable { mutableStateOf(false) }
    val updateTable: UpdateTable = { transform ->
        app.scope.launch(Dispatchers.Main.immediate) { app.store.updatePnlTable(transform) }
    }
    val sorted = if (edit) rows else state.pnlTable.sorted(rows)
    val unheld = state.tickers.filterNot { it.symbol in state.positions }
    val total = totals(rows)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(p.canvas))) {
        val wideSummary = maxWidth >= 600.dp
        val inset = if (maxWidth < 360.dp) 14.dp else 16.dp
        val viewport = maxWidth
        val scroll = rememberScrollState()
        val layout = remember(state.pnlTable, viewport, scroll) { PnlLayout(state.pnlTable, scroll, viewport, inset) }
        val section = Modifier.padding(horizontal = if (edit) 0.dp else inset)
        Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!pane) TextButton(onClick = close) { Text("‹ " + ctx.getString(R.string.stocks)) }
                Label(ctx.getString(if (edit) R.string.positions_title else R.string.pnl_title), if (pane) 26 else 20,
                    p.text, Modifier.weight(1f).padding(start = 8.dp), FontWeight.Bold)
                if (pane) TextButton(onClick = close) { Text("×", Modifier.semantics { contentDescription = ctx.getString(R.string.pnl_close) }) }
            }
            Rule()
            LazyColumn(contentPadding = PaddingValues(start = if (edit) inset else 0.dp, end = if (edit) inset else 0.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(if (edit) 8.dp else 0.dp)) {
                if (!edit && state.quoteBanner(clock.millis(),attemptFinished) != null) item {
                    Box(section) { QuoteStatusBanner(state,clock.millis(),refresh) }
                }
                if (rows.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().then(section).padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Label(ctx.getString(R.string.pnl_empty_title), 20, p.text, weight = FontWeight.Bold)
                        Label(ctx.getString(R.string.pnl_empty_body), 14, p.secondary, Modifier.padding(12.dp), lines = 4)
                        if (unheld.isEmpty()) TextButton(onClick = search) { Text(ctx.getString(R.string.empty_search_cta)) }
                    }
                } else if (!edit) item {
                    Column(Modifier.fillMaxWidth().then(section).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Label(ctx.getString(if (rows.size == 1) R.string.pnl_one_holding else R.string.pnl_eyebrow, rows.size), 11, p.secondary, Modifier.weight(1f))
                            val market = state.headerSchedule(clock)
                            val lastGood = state.tickers.mapNotNull { state.snapshot.quotes[it.symbol]?.fetched }.maxOrNull()
                            if (state.quoteBanner(clock.millis(),attemptFinished) == QuoteBanner.Stale && lastGood != null && market != null)
                                Label(ctx.getString(R.string.live_as_of,market.timeLabel(lastGood/1000)),11,p.secondary)
                            else if (market != null) LiveStatus(market.copy(locale=LocalAppLocale.current),true,null)
                        }
                        Row {
                            rows.firstNotNullOfOrNull { it.mark.basisSession }?.let {
                                Label(ctx.getString(R.string.pos_basis_extended, it.title(ctx)),11,it.tint(p))
                            }
                        }
                        val valueBlock: @Composable () -> Unit = {
                            Column {
                                Label(ctx.getString(R.string.pnl_total_value), 13, p.secondary)
                                AmountLabel(total.value, "USD", false, 30, p.text, busy && total.value == null)
                                Label(ctx.getString(R.string.pnl_total_cost, money(total.cost, "USD")), 13, p.secondary)
                            }
                        }
                        if (wideSummary) Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(.8f)) { valueBlock() }
                            Box(Modifier.weight(1.4f)) { GainTiles(total.today,total.ytd,total.open,"USD",state.settings.invert,busy && total.value == null,awaiting.isNotEmpty()) }
                        } else {
                            valueBlock()
                            GainTiles(total.today,total.ytd,total.open,"USD",state.settings.invert,busy && total.value == null,awaiting.isNotEmpty())
                        }
                        val date = rows.first().date
                        val locale = LocalAppLocale.current
                        val yearEnd = generateSequence(date.withDayOfYear(1).minusDays(1)) { it.minusDays(1) }
                            .first { businessDay(CalendarKind.US, it) }
                        Label(ctx.getString(R.string.pnl_basis_caption, date.format(locale.dateFormat("EEE MMM d")),
                            yearEnd.format(locale.dateFormat("MMM d, yyyy"))), 11, p.secondary, lines = 2)
                    }
                }
                if (rows.isNotEmpty()) item {
                    Row(section.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Label(ctx.getString(if (edit) R.string.positions_section_held else R.string.pnl_holdings, rows.size),
                            12, p.secondary, Modifier.weight(1f), if (edit) FontWeight.Normal else FontWeight.SemiBold)
                        if (!edit) TextButton(onClick = { columnSheet = true }, modifier = Modifier.testTag("pnlEditColumns")
                            .semantics { contentDescription = ctx.getString(R.string.pnl_a11y_edit_columns) }) {
                            Icon(Icons.AutoMirrored.Filled.List, null, Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(ctx.getString(R.string.pnl_edit_columns))
                        }
                    }
                }
                if (!edit && rows.isNotEmpty()) stickyHeader { PnlTableHeader(layout, updateTable) }
                items(sorted, key = { it.ticker.symbol }) { h ->
                    if (!edit) PnlHoldingRow(layout, h, state.settings.invert, busy, h.ticker.symbol in awaiting) { detail(h.ticker) }
                    else {
                        Row(Modifier.fillMaxWidth().clickable { editor = h.ticker }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Label(h.ticker.symbol, 17, p.text, weight = FontWeight.Bold)
                                Label(ctx.getString(R.string.positions_row_summary, decimal(h.position.shares), money(h.position.avgCost,h.currency)),12,p.secondary,lines = 2)
                                if (h.ticker !in state.tickers) Label(ctx.getString(R.string.positions_not_in_watchlist),11,p.secondary)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Label(ctx.getString(R.string.positions_row_cost,money(h.position.totalCost,h.currency)),15,p.text)
                                if (h.ticker !in state.tickers) TextButton(onClick = {
                                    app.addOrRestore(h.ticker,Int.MAX_VALUE,state.snapshot.quotes[h.ticker.symbol],false)
                                }) { Text(ctx.getString(R.string.positions_watch)) }
                            }
                        }
                        Rule()
                    }
                }
                if (!edit && rows.isNotEmpty()) item {
                    Column(section.padding(vertical = 8.dp)) {
                        val missing = rows.filter { it.mark.mark == null }
                        val noYear = rows.filter { it.mark.mark != null && it.ytd == null && it.ticker.symbol !in awaiting }
                        if (missing.isNotEmpty()) Label(ctx.getString(R.string.pnl_excludes_no_quote, missing.joinToString { it.ticker.symbol }),12,p.secondary,lines = 4)
                        if (noYear.isNotEmpty()) TextButton(onClick = { retry++ }) { Text(ctx.getString(R.string.pnl_ytd_excludes,noYear.joinToString { it.ticker.symbol }) + " · " + ctx.getString(R.string.action_retry)) }
                        rows.filter { it.currency != "USD" && it.mark.mark != null }.groupBy(Holding::currency).forEach { (currency, list) ->
                            Label(ctx.getString(R.string.pnl_usd_only,list.size,currency),12,p.secondary,lines = 3)
                        }
                        Label(ctx.getString(R.string.pnl_footnote),11,p.secondary,lines = 6)
                    }
                }
                if (unheld.isNotEmpty() && (edit || rows.isEmpty())) {
                    item { Label(ctx.getString(if (edit) R.string.positions_section_unheld else R.string.pnl_empty_add_from),12,p.secondary,section) }
                    items(if (edit) unheld else unheld.take(6), key = Ticker::symbol) { ticker ->
                        Row(Modifier.fillMaxWidth().then(section).heightIn(min = 52.dp).clickable { editor = ticker }, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Label(ticker.symbol,16,p.text,weight = FontWeight.Bold); Label(ticker.name,12,p.secondary) }
                            Label(ctx.getString(R.string.positions_add),14,p.accent)
                        }
                        Rule()
                    }
                }
            }
        }
    }
    if (columnSheet && !edit) PnlColumnSheet(state.pnlTable, updateTable) { columnSheet = false }
    editor?.let { ticker ->
        val pos = state.positions[ticker.symbol]
        val q = state.snapshot.quotes[ticker.symbol]
        val venue = resolveVenue(ticker, q?.venue ?: VenueInfo())
        val market = marketSchedule(ticker,q?.venue ?: VenueInfo(),clock)
        PositionEditor(ticker,pos,market?.tradeDate ?: venue.tradeDate(clock.instant()),q?.currency.orEmpty(),q.activePrint(market)?.price ?: q?.price,{ editor = null }) { next ->
            scope.launch {
                app.store.position(ticker.symbol) { if (it == pos) next else it }
                editor = null
                if (next != null) app.scope.launch { app.checkSplits() }
            }
        }
    }
}

@Composable private fun GainTiles(today: Gain?, ytd: Gain?, open: Gain?, currency: String, invert: Boolean, loading: Boolean, yearLoading: Boolean) {
    val p = LocalPalette.current
    val background = Modifier.background(Color(p.elevated), RoundedCornerShape(12.dp)).padding(10.dp)
    Row(Modifier.fillMaxWidth().then(background)) {
        listOf(R.string.pnl_col_today_pnl to today,R.string.pnl_col_ytd_pnl to ytd,R.string.pnl_col_open_pnl to open).forEach { (title, gain) ->
            Column(Modifier.weight(1f)) {
                Label(LocalContext.current.getString(title),11,p.secondary)
                GainValue(gain,currency,invert,loading || title == R.string.pnl_col_ytd_pnl && yearLoading)
            }
        }
    }
}

@Composable private fun GainValue(gain: Gain?, currency: String, invert: Boolean, loading: Boolean) {
    val p = LocalPalette.current
    val color = if (gain == null || gain.amount == 0.0) p.secondary else p.market(gain.amount,invert).stroke
    val ctx = LocalContext.current
    val percent = gainPercent(gain?.percent)
    val spoken = if (gain == null) ctx.getString(R.string.pnl_unavailable_a11y) else {
        val direction = when { gain.amount > 0 -> ctx.getString(R.string.pnl_up); gain.amount < 0 -> ctx.getString(R.string.pnl_down); else -> "" }
        "$direction ${money(kotlin.math.abs(gain.amount),currency)}, $percent"
    }
    Column(Modifier.semantics { contentDescription = spoken }) {
        AmountLabel(gain?.amount,currency,true,14,color,loading)
        if (loading && gain == null) LoadingBar(Modifier.size(34.dp,12.dp)) else Label(percent,12,color)
    }
}

@Composable private fun AmountLabel(value: Double?, currency: String, signed: Boolean, size: Int, color: Int, loading: Boolean) {
    if (loading && value == null) {
        LoadingBar(Modifier.size(56.dp,size.dp))
        return
    }
    val full = money(value,currency,signed)
    BoxWithConstraints {
        val locale = LocalAppLocale.current
        val style = androidx.compose.ui.text.TextStyle(fontSize=size.sp,fontWeight=FontWeight.SemiBold,fontFeatureSettings="tnum")
        val width = androidx.compose.ui.text.rememberTextMeasurer().measure(full,style).size.width
        val compact = value != null && kotlin.math.abs(value) >= 100_000 && width > constraints.maxWidth
        val text = if (!compact) full else {
            val chinese = locale.language == "zh"
            val large = kotlin.math.abs(requireNotNull(value)) >= if (chinese) 100_000_000 else 1_000_000
            val (scale,suffix) = when {
                chinese && large -> 100_000_000 to "亿"
                chinese -> 10_000 to "万"
                large -> 1_000_000 to "M"
                else -> 1_000 to "K"
            }
            money(value/scale,currency,signed,if (chinese || large) 2 else 1) + suffix
        }
        Label(text,size,color,weight=FontWeight.SemiBold)
    }
}
