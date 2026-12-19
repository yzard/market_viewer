package info.zhuoyin.marketviewer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.ui.text.style.TextAlign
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun PortfolioScreen(app: MarketApplication, state: MarketState, pane: Boolean,
    attemptFinished: Boolean, refresh: () -> Unit, search: () -> Unit, detail: (Ticker) -> Unit,
    switcher: @Composable () -> Unit, editHoldings: () -> Unit, openTaxes: () -> Unit, closePortfolio: () -> Unit,
    modifier: Modifier, rows: List<Holding>, year: Int, estimate: TaxEstimate?,
    overview: AllAccounts?, choose: (String) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val hidden = LocalPositionsHidden.current
    val clock = displayClock()
    val account = state.accounts.profile(year).applyTo(state.accounts.active)
    var taxMode by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val all = overview != null
    val showTax = !hidden && (all || !account.type.taxFree) && (taxMode ?: (!all && account.configured))
    var expanded by rememberSaveable { mutableStateOf(listOf<String>()) }
    var inspect by rememberSaveable { mutableStateOf<Ticker?>(null) }
    val busy by app.busy.collectAsState()
    val awaiting = remember { mutableStateMapOf<String,Boolean>() }
    var retry by remember { mutableIntStateOf(0) }
    val requests = rows.filter { !it.openedThisYear }.map { Triple(it.ticker, it.lots, it.date) }
    LaunchedEffect(requests, retry) {
        awaiting.clear()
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
    var columnSheet by rememberSaveable { mutableStateOf(false) }
    var editor by rememberSaveable { mutableStateOf<Ticker?>(null) }
    var reorder by remember { mutableIntStateOf(0) }
    val explicitRefresh: () -> Unit = {
        reorder++
        refresh()
    }
    val prefs = when {
        !showTax -> state.pnlTable
        all -> state.allTaxTable
        else -> state.taxTable.forResidence(account.residence)
    }
    val updateColumns: UpdateTable = { transform ->
        app.scope.launch(Dispatchers.Main.immediate) { app.store.updateTable(prefs.table, transform) }
    }
    val tableRows = remember(showTax, rows, estimate) {
        if (showTax && !all) rows.map { it.copy(tax = estimate?.forLots(it.lots)) } else rows
    }
    val order = remember(prefs.table, prefs.orderKey(tableRows), reorder) {
        prefs.sorted(tableRows).map { it.ticker.symbol }
    }
    val sorted = tableRows.inOrder(order)
    val unheld = if (hidden || all || rows.isNotEmpty()) emptyList() else state.tickers.filterNot { it.symbol in state.positions }
    val total = totals(rows)
    BoxWithConstraints(modifier.fillMaxSize().background(Color(p.canvas)).pointerInput(Unit) {}) {
        val wideSummary = maxWidth >= 600.dp
        val inset = if (maxWidth < 360.dp) 14.dp else 16.dp
        val viewport = maxWidth
        val scroll = rememberScrollState()
        val taxScroll = rememberScrollState()
        val publicList = rememberLazyListState()
        val privateList = rememberLazyListState()
        val pnlList = if (hidden) publicList else privateList
        val activeScroll = if (showTax) taxScroll else scroll
        val layout = remember(prefs, viewport, activeScroll) { PnlLayout(prefs, activeScroll, viewport, inset) }
        val section = Modifier.padding(horizontal = inset)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (pane || all) {
                    Label(if (hidden) MASK else if (all) ctx.getString(R.string.overview_details) else account.title(ctx),23,p.text,
                        Modifier.weight(1f).padding(start=8.dp),FontWeight.Bold)
                } else {
                    Spacer(Modifier.width(8.dp))
                    PortfolioTitle(20,openTaxes)
                }
                PositionVisibilityButton(Modifier)
                if (!hidden && !all) IconButton(onClick = editHoldings, modifier = Modifier.testTag("editHoldings")) {
                    Icon(Icons.Default.Edit, ctx.getString(R.string.edit_holdings), tint = Color(p.accent))
                }
                if (!pane) PortfolioExit(closePortfolio)
            }
            Rule()
            switcher()
            LazyColumn(state = pnlList, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (state.quoteBanner(clock.millis(),attemptFinished) != null) item(key = "pnl:banner") {
                    Box(section) { QuoteStatusBanner(state,clock.millis(),explicitRefresh) }
                }
                if (!hidden && rows.isEmpty()) item(key = "pnl:empty") {
                    Column(Modifier.fillMaxWidth().then(section).padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Label(ctx.getString(R.string.pnl_empty_title), 20, p.text, weight = FontWeight.Bold)
                        Label(ctx.getString(if (all) R.string.all_empty else R.string.pnl_empty_body), 14, p.secondary, Modifier.padding(12.dp), lines = 4)
                        if (!all && unheld.isEmpty()) TextButton(onClick = search) { Text(ctx.getString(R.string.empty_search_cta)) }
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
                        if (overview != null) {
                            Label(ctx.getString(R.string.tax_total)+"  "+money(overview.tax?.total,"USD"),
                                16,p.text,Modifier.testTag("allTaxTotal"),FontWeight.SemiBold)
                            if (overview.partial) Label(ctx.getString(R.string.all_tax_partial),13,p.secondary,lines=3)
                        } else if (state.accounts.outsideFiling(year)) {
                            Label(ctx.getString(R.string.outside_filing),13,p.secondary,lines=5)
                        } else if (state.accounts.taxConflict(year)) {
                            Label(ctx.getString(R.string.shared_conflict),13,p.secondary,lines=5)
                        } else TaxSummary(account,estimate,year,total.open?.amount)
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
                    FlowRow(section.fillMaxWidth().testTag("holdingsHeader"),
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(Modifier.heightIn(min=48.dp), verticalAlignment = Alignment.CenterVertically) {
                            Label(ctx.getString(R.string.pnl_holdings), 12, p.secondary, weight=FontWeight.SemiBold)
                            if (!hidden) TextButton(
                                onClick = { columnSheet = true },
                                modifier = Modifier.testTag("pnlEditColumns")
                                    .semantics { contentDescription = ctx.getString(R.string.pnl_a11y_edit_columns) }
                            ) {
                                Icon(Icons.Default.Edit, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(ctx.getString(R.string.pnl_edit_columns_title))
                            }
                        }
                        if (all || !account.type.taxFree) TaxSwitcher(showTax) { taxMode=it }
                    }
                }
                val ira = account.type.preTaxRetirement
                if (rows.isNotEmpty()) stickyHeader(key = "pnl:tableHeader") {
                    PnlTableHeader(layout, updateColumns)
                }
                for (parent in sorted) {
                    val symbol = parent.ticker.symbol
                    val isOpen = symbol in expanded
                    val toggle = { expanded = if (isOpen) expanded - symbol else expanded + symbol }
                    val accounts = overview?.details?.get(symbol)
                    val count = if (isOpen) (accounts?.size ?: parent.lots.size) + 1 else 1
                    items(count, key = { index ->
                        when {
                            index == 0 -> symbol
                            accounts != null -> "account:$symbol:${accounts[index-1].account.id}"
                            else -> "lot:${parent.lots[index-1].id}"
                        }
                    }) { index ->
                        val childAccount = accounts?.getOrNull(index-1)
                        val row = if (index == 0) parent else childAccount?.row ?: run {
                            val quote = state.snapshot.quotes[symbol]
                            val market = marketSchedule(parent.ticker,quote?.venue ?: VenueInfo(),clock)
                            val lot = parent.lots[index - 1]
                            val child = holding(parent.ticker,listOf(lot),quote,market,parent.date,state.yearEnds[symbol])
                            if (showTax) child.copy(tax = estimate?.shares?.get(lot.id)) else child
                        }
                        val line = PortfolioLine(row,index,isOpen,childAccount?.account)
                        PnlHoldingRow(layout,line,state.settings.invert,busy,symbol in awaiting,toggle) {
                            when {
                                childAccount != null -> choose(childAccount.account.id)
                                all -> toggle()
                                else -> inspect=parent.ticker
                            }
                        }
                    }
                }
                if (showTax && overview?.tax != null) item(key="pnl:allTaxes") {
                    val tax = overview.tax
                    Column(section.padding(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                        TaxPair(R.string.tax_st,tax.short)
                        TaxPair(R.string.tax_lt,tax.long)
                        TaxPair(R.string.retirement_federal,tax.iraTax)
                        TaxPair(R.string.tax_state,tax.state)
                        TaxPair(R.string.tax_city,tax.city)
                        TaxPair(R.string.tax_total,tax.total)
                    }
                }
                if (showTax && estimate != null) item(key="pnl:taxFooter") {
                    Column(section.padding(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                        if (ira) {
                            TaxPair(R.string.tax_income_due,estimate.ordinaryTax)
                            TaxPair(R.string.tax_extra,estimate.additionalTax)
                        } else {
                            TaxPair(R.string.tax_st,estimate.ordinaryTax)
                            TaxPair(R.string.tax_lt,estimate.capitalTax)
                        }
                        ResidentBreakdown(account, estimate, year)
                        Label(ctx.getString(R.string.tax_total)+" "+money(estimate.total,"USD"),
                            15,p.text,weight=FontWeight.Bold)
                        estimate.combined?.let { CombinedBreakdown(it,year) }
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
    if (!hidden) {
        inspect?.let { ticker ->
            HoldingLots(app,state,ticker,rows.find { it.ticker.symbol==ticker.symbol },estimate,
                state.settings.invert,close={ inspect=null },edit={ inspect=null; editor=ticker },
                chart={ inspect=null; detail(ticker) })
        }
    }
    if (!hidden && columnSheet) {
        PnlColumnSheet(prefs,updateColumns) { columnSheet=false }
    }
    if (!hidden) editor?.let { ticker ->
        SymbolLotsSheet(app, state, ticker, allowImport=false) { editor = null }
    }
}

@Composable
internal fun HoldingsEditor(app: MarketApplication, state: MarketState, rowsByAccount: Map<String,List<Holding>>, year: Int, estimate: TaxEstimate?, close: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val hidden = LocalPositionsHidden.current
    var accountSheet by rememberSaveable { mutableStateOf(false) }
    var draftCount by remember { mutableIntStateOf(0) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var dismissDraftsSignal by remember { mutableIntStateOf(0) }
    val requestClose: () -> Unit = {
        if (draftCount > 0) showDiscardDialog = true else close()
    }
    var importedId by remember { mutableStateOf<String?>(null) }
    BackHandler(onBack = requestClose)
    Column(Modifier.fillMaxSize().testTag("holdingsEditor").background(Color(p.canvas)).pointerInput(Unit) {}) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(ctx.getString(R.string.edit_holdings),18,p.text,weight=FontWeight.Bold)
                Label(if (hidden) MASK else state.accounts.active.title(ctx),13,p.secondary)
            }
            PositionVisibilityButton(Modifier)
            LotImport(app,state,null) { importedId=it }
            TextButton(onClick=requestClose,modifier=Modifier.testTag("finishHoldings")) {
                Text(ctx.getString(R.string.action_done))
            }
        }
        if (!hidden) Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            TextButton(onClick={ accountSheet=true },modifier=Modifier.testTag("accountSettings")) {
                Text(ctx.getString(R.string.account_settings))
            }
        }
        Rule()
        LotTable(
            app = app,
            state = state,
            estimate = estimate,
            importedId = importedId,
            onDraftCountChange = { draftCount = it },
            dismissDraftsSignal = dismissDraftsSignal,
            modifier = Modifier.weight(1f),
        )
    }
    if (!hidden && accountSheet) {
        AccountEditor(app.store,state.accounts,false,rowsByAccount,year) { accountSheet=false }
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

internal data class PortfolioLine(val holding: Holding, val number: Int, val expanded: Boolean, val account: InvestmentAccount?) {
    val isDetail get() = number > 0
    fun value(column: PnlColumn): Double? =
        if (isDetail && account == null && column == PnlColumn.AVG_COST) holding.lots.single().unitCost else column.number(holding)
    val key get() = when {
        !isDetail -> holding.ticker.symbol
        account != null -> "account_${holding.ticker.symbol}_${account.id}"
        else -> "lot_${holding.lots.single().id}"
    }
}

@Composable
internal fun LotBadge(number: Int) {
    val p = LocalPalette.current
    Box(Modifier.background(Color(p.lotBadge), RoundedCornerShape(6.dp))
        .widthIn(min = 32.dp).heightIn(min = 20.dp).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center) {
        Label("#$number", 12, p.lotBadgeText, weight = FontWeight.SemiBold)
    }
}

@Composable
internal fun HoldingRule(isLot: Boolean) {
    if (isLot) {
        val p = LocalPalette.current
        HorizontalDivider(Modifier.background(Color(p.lotBackground)).padding(start = 20.dp),
            thickness = .5.dp, color = Color(p.lotDivider))
    } else Rule()
}

@Composable
internal fun ExpandableSymbol(symbol: String, expanded: Boolean, tag: String, toggle: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        FitText(listOf(symbol),15f,FontWeight.Bold,p.text,modifier=Modifier.weight(1f),align=TextAlign.Start)
        Box(Modifier.width(26.dp).height(40.dp).testTag(tag).semantics { selected=expanded }
            .clickable(onClick=toggle),contentAlignment=Alignment.Center) {
            Icon(if (expanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                ctx.getString(if(expanded) R.string.csv_collapse else R.string.csv_expand,symbol),
                Modifier.size(20.dp),tint=Color(p.accent))
        }
    }
}

@Composable
internal fun PortfolioSymbol(line: PortfolioLine, toggle: () -> Unit) {
    val p = LocalPalette.current
    val row = line.holding
    val symbol = row.ticker.symbol
    Column(Modifier.fillMaxWidth()) {
        if (line.account != null) {
            val ctx = LocalContext.current
            Column(Modifier.padding(start=4.dp)) {
                Label(line.account.title(ctx),13,p.lotBadgeText,weight=FontWeight.SemiBold,lines=2)
                Label(ctx.getString(line.account.type.labelId),11,p.lotCaption)
            }
        } else if (!line.isDetail) {
            ExpandableSymbol(symbol,line.expanded,"expandHolding_$symbol",toggle)
        } else {
            val lot = row.lots.single()
            Column(Modifier.padding(start = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LotBadge(line.number)
                FitText(listOf(lot.date), 11f, FontWeight.Medium, p.lotCaption, align = TextAlign.Start)
            }
        }
    }
}
