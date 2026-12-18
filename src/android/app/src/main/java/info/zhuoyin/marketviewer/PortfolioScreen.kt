package info.zhuoyin.marketviewer

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.input.pointer.pointerInput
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
    attemptFinished: Boolean, refresh: () -> Unit, close: () -> Unit, search: () -> Unit, detail: (Ticker) -> Unit,
    switcher: @Composable () -> Unit, settings: @Composable () -> Unit, onDraftChange: (Int) -> Unit,
    openSettings: () -> Unit, accountEditor: @Composable (List<Holding>, Int) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val hidden = LocalPositionsHidden.current
    val clock = displayClock()
    val lotsBySymbol = remember(state.lots, edit) {
        if (edit) emptyMap() else state.lots.groupBy(Lot::symbol)
    }
    val rows = if (lotsBySymbol.isEmpty()) emptyList() else state.portfolioTickers().mapNotNull { ticker ->
        val group = lotsBySymbol[ticker.symbol]?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val quote = state.snapshot.quotes[ticker.symbol]
        val info = quote?.venue ?: VenueInfo()
        val market = marketSchedule(ticker, info, clock)
        val date = market?.tradeDate ?: resolveVenue(ticker, info).tradeDate(clock.instant())
        holding(ticker, group, quote, market, date, state.yearEnds[ticker.symbol])
    }
    val account = state.accounts.active
    val year = rows.firstOrNull { it.currency == "USD" }?.date?.year ?: java.time.LocalDate.now(clock.withZone(eastern)).year
    val estimate = remember(account,rows,year) { estimateTax(account,rows,year) }
    var taxMode by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val showTax = !hidden && account.type != AccountType.Roth && (taxMode ?: account.configured)
    var inspect by rememberSaveable { mutableStateOf<Ticker?>(null) }
    val busy by app.busy.collectAsState()
    val awaiting = remember { mutableStateMapOf<String,Boolean>() }
    var retry by remember { mutableIntStateOf(0) }
    val requests = rows.filter { !it.openedThisYear }.map { Triple(it.ticker, it.lots, it.date) }
    LaunchedEffect(edit, requests, retry) {
        awaiting.clear()
        if (edit) return@LaunchedEffect
        requests.forEach { (ticker, lots, date) ->
            if (state.yearEnds[ticker.symbol]?.usable(lots, date) != true) awaiting[ticker.symbol] = true
        }
        for ((ticker, lots, date) in requests) {
            val cached = state.yearEnds[ticker.symbol]
            if (cached?.usable(lots, date) == true && cached.fetchedOn == date.toString()) continue
            val zone = resolveVenue(ticker, state.snapshot.quotes[ticker.symbol]?.venue ?: VenueInfo()).zone
            val value = try { app.yahoo.yearEnd(ticker.symbol, date, zone) } catch (_: IOException) { null }
            if (value != null) app.store.saveYearEnd(ticker.symbol, lots, value)
            awaiting.remove(ticker.symbol)
        }
    }
    var editor by rememberSaveable { mutableStateOf<Ticker?>(null) }
    var columnSheet by rememberSaveable { mutableStateOf(false) }
    var draftCount by remember { mutableIntStateOf(0) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var dismissDraftsSignal by remember { mutableIntStateOf(0) }
    val requestClose: () -> Unit = {
        if (edit && draftCount > 0) showDiscardDialog = true else close()
    }
    if (edit) {
        BackHandler(enabled = draftCount > 0) { showDiscardDialog = true }
    }
    val updateTable: UpdateTable = { transform ->
        app.scope.launch(Dispatchers.Main.immediate) { app.store.updatePnlTable(transform) }
    }
    var reorder by remember { mutableIntStateOf(0) }
    val explicitRefresh: () -> Unit = {
        reorder++
        refresh()
    }
    val order = remember(edit, state.pnlTable.orderKey(rows), reorder) {
        state.pnlTable.sorted(rows).map { it.ticker.symbol }
    }
    val sorted = if (edit) rows else rows.inOrder(order)
    val unheld = if (edit || hidden || rows.isNotEmpty()) emptyList() else state.tickers.filterNot { it.symbol in state.positions }
    val total = totals(rows)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(p.canvas)).pointerInput(Unit) {}) {
        val wideSummary = maxWidth >= 600.dp
        val inset = if (maxWidth < 360.dp) 14.dp else 16.dp
        val viewport = maxWidth
        val scroll = rememberScrollState()
        val taxScroll = rememberScrollState()
        val publicList = rememberLazyListState()
        val privateList = rememberLazyListState()
        val pnlList = if (hidden) publicList else privateList
        val layout = remember(state.pnlTable, viewport, scroll) { PnlLayout(state.pnlTable, scroll, viewport, inset) }
        val section = Modifier.padding(horizontal = inset)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!pane) TextButton(onClick = requestClose) { Text("‹ " + ctx.getString(R.string.stocks)) }
                Label(if (pane && !edit && !hidden) account.title(ctx) else ctx.getString(if (edit) R.string.positions_title else R.string.pnl_title), if (pane) 23 else 20,
                    p.text, Modifier.weight(1f).padding(start = 8.dp), FontWeight.Bold)
                PositionVisibilityButton(Modifier)
                settings()
                if (pane) TextButton(onClick = requestClose) { Text("×", Modifier.semantics { contentDescription = ctx.getString(R.string.pnl_close) }) }
            }
            Rule()
            switcher()
            if (edit) {
                LotTable(
                    app = app,
                    state = state,
                    onDraftCountChange = { draftCount = it; onDraftChange(it) },
                    dismissDraftsSignal = dismissDraftsSignal,
                    modifier = Modifier.weight(1f),
                )
            } else {
                LazyColumn(state = pnlList, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    if (state.quoteBanner(clock.millis(),attemptFinished) != null) item(key = "pnl:banner") {
                        Box(section) { QuoteStatusBanner(state,clock.millis(),explicitRefresh) }
                    }
                    if (!hidden && rows.isEmpty()) item(key = "pnl:empty") {
                        Column(Modifier.fillMaxWidth().then(section).padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Label(ctx.getString(R.string.pnl_empty_title), 20, p.text, weight = FontWeight.Bold)
                            Label(ctx.getString(R.string.pnl_empty_body), 14, p.secondary, Modifier.padding(12.dp), lines = 4)
                            if (unheld.isEmpty()) TextButton(onClick = search) { Text(ctx.getString(R.string.empty_search_cta)) }
                        }
                    } else item(key = "pnl:summary") {
                        Column(Modifier.fillMaxWidth().then(section).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Label(if (hidden) ctx.getString(R.string.pnl_holdings) else ctx.getString(if (rows.size == 1) R.string.pnl_one_holding else R.string.pnl_eyebrow, rows.size), 11, p.secondary, Modifier.weight(1f))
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
                                    Label(ctx.getString(R.string.pnl_total_cost, if (hidden) MASK else money(total.cost, "USD")), 13, p.secondary)
                                }
                            }
                            if (wideSummary) Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(.8f)) { valueBlock() }
                                Box(Modifier.weight(1.4f)) { GainTiles(total.today,total.ytd,total.open,"USD",state.settings.invert,busy && total.value == null,awaiting.isNotEmpty()) }
                            } else {
                                valueBlock()
                                GainTiles(total.today,total.ytd,total.open,"USD",state.settings.invert,busy && total.value == null,awaiting.isNotEmpty())
                            }
                            if (hidden) return@item
                            TaxSummary(account,estimate,year,total.open?.amount,openSettings)
                            val date = rows.first().date
                            val locale = LocalAppLocale.current
                            val yearEnd = generateSequence(date.withDayOfYear(1).minusDays(1)) { it.minusDays(1) }
                                .first { businessDay(CalendarKind.US, it) }
                            Label(ctx.getString(R.string.pnl_basis_caption, date.format(locale.dateFormat("EEE MMM d")),
                                yearEnd.format(locale.dateFormat("MMM d, yyyy"))), 11, p.secondary, lines = 2)
                        }
                    }
                    if (hidden) {
                        item { MaskedPnlTable(layout) }
                    }
                    if (rows.isNotEmpty()) item(key = "pnl:holdingsHeader") {
                        Row(section.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Label(ctx.getString(R.string.pnl_holdings),
                                12, p.secondary, Modifier.weight(1f), FontWeight.SemiBold)
                            if (account.type != AccountType.Roth) TaxSwitcher(showTax) { taxMode=it }
                            if (!showTax) TextButton(onClick = { columnSheet = true }, modifier = Modifier.testTag("pnlEditColumns")
                                .semantics { contentDescription = ctx.getString(R.string.pnl_a11y_edit_columns) }) {
                                Icon(Icons.AutoMirrored.Filled.List, null, Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(ctx.getString(R.string.pnl_edit_columns))
                            }
                        }
                    }
                    val ira = account.type == AccountType.IRA
                    if (rows.isNotEmpty()) stickyHeader(key = "pnl:tableHeader") {
                        if (showTax) TaxRow(ira,null,estimate,taxScroll,state.settings.invert) {}
                        else PnlTableHeader(layout, updateTable)
                    }
                    items(sorted, key = { it.ticker.symbol }) { h ->
                        if (showTax) TaxRow(ira,h,estimate,taxScroll,state.settings.invert) { inspect=h.ticker }
                        else PnlHoldingRow(layout,h,state.settings.invert,busy,h.ticker.symbol in awaiting) { inspect=h.ticker }
                    }
                    if (showTax && estimate != null) item(key="pnl:taxFooter") {
                        Column(section.padding(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            val amounts = if (ira) ctx.getString(R.string.tax_ira)+" "+money(estimate.total,"USD")
                                else ctx.getString(R.string.tax_st)+" "+money(estimate.ordinaryTax,"USD")+"    "+
                                    ctx.getString(R.string.tax_lt)+" "+money(estimate.capitalTax,"USD")
                            Label(amounts,14,p.text,weight=FontWeight.SemiBold,lines=2)
                            Label(ctx.getString(if(ira) R.string.tax_ira_note else R.string.tax_note),12,p.secondary,lines=5)
                            if (rows.any { it.currency!="USD" || it.mark.value==null }) Label(ctx.getString(R.string.tax_partial),12,p.secondary)
                        }
                    }
                    if (rows.isNotEmpty()) item(key = "pnl:footer") {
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
                    if (!hidden && unheld.isNotEmpty() && rows.isEmpty()) {
                        item(key = "pnl:addFrom") { Label(ctx.getString(R.string.pnl_empty_add_from),12,p.secondary,section) }
                        items(unheld.take(6), key = Ticker::symbol) { ticker ->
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
    }
    if (!hidden) {
        accountEditor(rows,year)
        inspect?.let { ticker ->
            HoldingLots(app.store,account,ticker,rows.find { it.ticker.symbol==ticker.symbol },estimate,
                state.settings.invert,close={ inspect=null },edit={ inspect=null; editor=ticker },
                chart={ inspect=null; detail(ticker) })
        }
    }
    if (columnSheet && !edit) PnlColumnSheet(state.pnlTable, updateTable) { columnSheet = false }
    if (!hidden) editor?.let { ticker ->
        SymbolLotsSheet(app, state, ticker) { editor = null }
    }
    if (showDiscardDialog) {
        AlertDialog(
            properties = androidx.compose.ui.window.DialogProperties(securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn),
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(ctx.getString(R.string.lot_discard_title)) },
            text = { Text(ctx.resources.getQuantityString(R.plurals.lot_discard_body, draftCount, draftCount)) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    dismissDraftsSignal++
                    close()
                }) {
                    Text(ctx.getString(R.string.lot_discard_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(ctx.getString(R.string.lot_discard_keep))
                }
            },
        )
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
    if (LocalPositionsHidden.current) {
        Label(MASK, 14, p.secondary, weight = FontWeight.SemiBold)
        Label(MASK, 12, p.secondary)
        return
    }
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
    if (LocalPositionsHidden.current) {
        Label(MASK, size, color, weight = FontWeight.SemiBold)
        return
    }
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

@Composable
internal fun MaskedLots() {
    val p = LocalPalette.current
    val labels = listOf(R.string.lot_col_symbol, R.string.lot_col_cost, R.string.lot_col_shares, R.string.lot_col_date)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        repeat(MASKED_ROWS + 1) { row ->
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                labels.forEachIndexed { i, label ->
                    Box(Modifier.weight(1f), contentAlignment = if (i == 0) Alignment.CenterStart else Alignment.CenterEnd) {
                        if (row == 0) Label(LocalContext.current.getString(label), 11, p.secondary, weight = FontWeight.SemiBold)
                        else Label(MASK, 14, p.secondary)
                    }
                }
            }
            Rule()
        }
    }
}
