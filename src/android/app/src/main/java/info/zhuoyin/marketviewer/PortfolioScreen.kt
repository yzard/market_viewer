package info.zhuoyin.marketviewer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.io.IOException
import java.time.LocalDate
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
    var sortMenu by remember { mutableStateOf(false) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var ascending by rememberSaveable { mutableStateOf(false) }
    val sortKeys = listOf(R.string.pnl_sort_value, R.string.pnl_sort_today, R.string.pnl_sort_ytd, R.string.pnl_sort_open, R.string.pnl_sort_symbol)
    fun choose(i: Int, toggle: Boolean) {
        ascending = if (toggle && i == sort) !ascending else i == 4
        sort = i
    }
    val sorted = when {
        edit -> rows
        sort == 4 -> rows.sortedBy { it.ticker.symbol }.let { if (ascending) it else it.reversed() }
        else -> {
            fun value(h: Holding) = when (sort) { 1 -> h.today?.amount; 2 -> h.ytd?.amount; 3 -> h.open?.amount; else -> h.mark.value }
            rows.sortedWith(compareBy<Holding> { value(it) == null }.thenBy { (value(it) ?: 0.0) * if (ascending) 1 else -1 })
        }
    }
    val unheld = state.tickers.filterNot { it.symbol in state.positions }
    val total = totals(rows)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(p.canvas))) {
        val table = maxWidth >= 600.dp && !edit
        val inset = if (maxWidth < 360.dp) 14.dp else 16.dp
        Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!pane) TextButton(onClick = close) { Text("‹ " + ctx.getString(R.string.stocks)) }
                Label(ctx.getString(if (edit) R.string.positions_title else R.string.pnl_title), if (pane) 26 else 20,
                    p.text, Modifier.weight(1f).padding(start = 8.dp), FontWeight.Bold)
                if (!edit && rows.isNotEmpty()) Box {
                    TextButton(onClick = { sortMenu = true }) { Text(ctx.getString(R.string.pnl_sort)) }
                    DropdownMenu(sortMenu, { sortMenu = false }) {
                        sortKeys.forEachIndexed { index, key ->
                            DropdownMenuItem(text = { Text(ctx.getString(key) + if (index == sort) " ✓" else "") },
                                onClick = { choose(index, false); sortMenu = false })
                        }
                    }
                }
                if (pane) TextButton(onClick = close) { Text("×", Modifier.semantics { contentDescription = ctx.getString(R.string.pnl_close) }) }
            }
            Rule()
            LazyColumn(contentPadding = PaddingValues(start = inset, end = inset, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!edit && state.quoteBanner(clock.millis(),attemptFinished) != null) item {
                    QuoteStatusBanner(state,clock.millis(),refresh)
                }
                if (rows.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Label(ctx.getString(R.string.pnl_empty_title), 20, p.text, weight = FontWeight.Bold)
                        Label(ctx.getString(R.string.pnl_empty_body), 14, p.secondary, Modifier.padding(12.dp), lines = 4)
                        if (unheld.isEmpty()) TextButton(onClick = search) { Text(ctx.getString(R.string.empty_search_cta)) }
                    }
                } else if (!edit) item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        if (table) Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(.8f)) { valueBlock() }
                            Box(Modifier.weight(1.4f)) { GainTiles(total.today,total.ytd,total.open,"USD",state.settings.invert,true,busy && total.value == null,awaiting.isNotEmpty()) }
                        } else {
                            valueBlock()
                            GainTiles(total.today,total.ytd,total.open,"USD",state.settings.invert,true,busy && total.value == null,awaiting.isNotEmpty())
                        }
                        val date = rows.first().date
                        val locale = LocalAppLocale.current
                        val yearEnd = generateSequence(date.withDayOfYear(1).minusDays(1)) { it.minusDays(1) }
                            .first { businessDay(CalendarKind.US, it) }
                        Label(ctx.getString(R.string.pnl_basis_caption, date.format(locale.dateFormat("EEE MMM d")),
                            yearEnd.format(locale.dateFormat("MMM d, yyyy"))), 11, p.secondary, lines = 2)
                    }
                }
                if (rows.isNotEmpty()) item { Label(ctx.getString(if (edit) R.string.positions_section_held else R.string.pnl_holdings, rows.size), 12, p.secondary) }
                if (table && rows.isNotEmpty()) stickyHeader {
                    Row(Modifier.fillMaxWidth().background(Color(p.canvas)).padding(vertical = 4.dp)) {
                        listOf(4, -1, 0, 1, 2, 3).forEach { key ->
                            val text = ctx.getString(if (key == -1) R.string.pnl_price else sortKeys[key])
                            Label(text + if (sort == key) if (ascending) " ▴" else " ▾" else "",11,p.secondary,
                                Modifier.weight(if (key == 4) 1.4f else 1f).clickable(enabled = key >= 0) { choose(key,true) }, lines = 2)
                        }
                    }
                }
                items(sorted, key = { it.ticker.symbol }) { h ->
                    Column(Modifier.fillMaxWidth().clickable { if (edit) editor = h.ticker else detail(h.ticker) }.padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(if (table) 1.4f else 1f)) {
                                Label(h.ticker.symbol, 17, p.text, weight = FontWeight.Bold)
                                Label(ctx.getString(R.string.positions_row_summary, decimal(h.position.shares), money(h.position.avgCost,h.currency)),12,p.secondary,lines = 2)
                                if (edit && h.ticker !in state.tickers) Label(ctx.getString(R.string.positions_not_in_watchlist),11,p.secondary)
                                if (!edit && h.openedThisYear) Label(if (h.mark.sameDay) ctx.getString(R.string.pnl_tag_opened_today)
                                    else ctx.getString(R.string.pnl_tag_opened_on,LocalDate.parse(h.position.entryDate).format(LocalAppLocale.current.dateFormat("MMM d, yyyy"))),11,p.secondary)
                            }
                            if (table) {
                                Label(money(h.mark.mark,h.currency),13,p.secondary,Modifier.weight(1f))
                                Label(money(h.mark.value,h.currency),13,p.text,Modifier.weight(1f))
                                listOf(h.today,h.ytd,h.open).forEachIndexed { index, gain ->
                                    Box(Modifier.weight(1f)) {
                                        GainValue(gain,h.currency,state.settings.invert,busy && h.mark.mark == null || index == 1 && h.ticker.symbol in awaiting)
                                    }
                                }
                            } else Column(horizontalAlignment = Alignment.End) {
                                Label(if (edit) ctx.getString(R.string.positions_row_cost,money(h.position.totalCost,h.currency)) else money(h.mark.value,h.currency),15,p.text)
                                if (!edit) Label(money(h.mark.mark,h.currency),12,p.secondary)
                                if (edit && h.ticker !in state.tickers) TextButton(onClick = {
                                    app.addOrRestore(h.ticker,Int.MAX_VALUE,state.snapshot.quotes[h.ticker.symbol],false)
                                }) { Text(ctx.getString(R.string.positions_watch)) }
                            }
                        }
                        if (!edit && !table) GainTiles(h.today,h.ytd,h.open,h.currency,state.settings.invert,false,busy && h.mark.mark == null,h.ticker.symbol in awaiting)
                    }
                    Rule()
                }
                if (!edit && rows.isNotEmpty()) item {
                    val missing = rows.filter { it.mark.mark == null }
                    val noYear = rows.filter { it.mark.mark != null && it.ytd == null && it.ticker.symbol !in awaiting }
                    if (missing.isNotEmpty()) Label(ctx.getString(R.string.pnl_excludes_no_quote, missing.joinToString { it.ticker.symbol }),12,p.secondary,lines = 4)
                    if (noYear.isNotEmpty()) TextButton(onClick = { retry++ }) { Text(ctx.getString(R.string.pnl_ytd_excludes,noYear.joinToString { it.ticker.symbol }) + " · " + ctx.getString(R.string.action_retry)) }
                    rows.filter { it.currency != "USD" && it.mark.mark != null }.groupBy(Holding::currency).forEach { (currency, list) ->
                        Label(ctx.getString(R.string.pnl_usd_only,list.size,currency),12,p.secondary,lines = 3)
                    }
                    Label(ctx.getString(R.string.pnl_footnote),11,p.secondary,lines = 6)
                }
                if (unheld.isNotEmpty() && (edit || rows.isEmpty())) {
                    item { Label(ctx.getString(if (edit) R.string.positions_section_unheld else R.string.pnl_empty_add_from),12,p.secondary) }
                    items(if (edit) unheld else unheld.take(6), key = Ticker::symbol) { ticker ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { editor = ticker }, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Label(ticker.symbol,16,p.text,weight = FontWeight.Bold); Label(ticker.name,12,p.secondary) }
                            Label(ctx.getString(R.string.positions_add),14,p.accent)
                        }
                        Rule()
                    }
                }
            }
        }
    }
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

@Composable private fun GainTiles(today: Gain?, ytd: Gain?, open: Gain?, currency: String, invert: Boolean, summary: Boolean, loading: Boolean, yearLoading: Boolean) {
    val p = LocalPalette.current
    val background = if (summary) Modifier.background(Color(p.elevated), RoundedCornerShape(12.dp)).padding(10.dp) else Modifier.padding(vertical = 6.dp)
    Row(Modifier.fillMaxWidth().then(background)) {
        listOf(R.string.pnl_today to today,R.string.pnl_ytd to ytd,R.string.pnl_since_open to open).forEach { (title, gain) ->
            Column(Modifier.weight(1f)) {
                Label(LocalContext.current.getString(title),11,p.secondary)
                GainValue(gain,currency,invert,loading || title == R.string.pnl_ytd && yearLoading)
            }
        }
    }
}

@Composable private fun GainValue(gain: Gain?, currency: String, invert: Boolean, loading: Boolean) {
    val p = LocalPalette.current
    val color = if (gain == null || gain.amount == 0.0) p.secondary else p.market(gain.amount,invert).stroke
    val ctx = LocalContext.current
    val percent = gain?.percent?.let {
        if (kotlin.math.abs(it) >= 1000) String.format(java.util.Locale.US,"%+,.0f%%",it) else formatChange(it,true)
    } ?: "—"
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
