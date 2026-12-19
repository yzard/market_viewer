package info.zhuoyin.marketviewer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun AccountPortfolio(app: MarketApplication, state: MarketState, pane: Boolean,
    attemptFinished: Boolean, refresh: () -> Unit, close: () -> Unit, search: () -> Unit, detail: (Ticker) -> Unit) {
    val hidden = LocalPositionsHidden.current
    val saved = rememberSaveableStateHolder()
    var visibleId by rememberSaveable { mutableStateOf(state.accounts.selected) }
    if (!hidden && visibleId != state.accounts.selected) visibleId = state.accounts.selected
    val tabs = state.accounts
    val clock = displayClock()
    val rowsByAccount = remember(state.allLots,state.tickers,state.snapshot,state.yearEnds,tabs,clock.millis()/60000) {
        val included = tabs.entries.filter { !it.type.taxFree || it.id == tabs.selected }.map { it.id }.toSet()
        val tickers = state.portfolioTickers()
        state.allLots.filter { it.accountId in included }.groupBy(Lot::accountId).mapValues { (_,lots) ->
            val groups = lots.groupBy(Lot::symbol)
            tickers.mapNotNull { ticker ->
                val group = groups[ticker.symbol] ?: return@mapNotNull null
                val quote = state.snapshot.quotes[ticker.symbol]
                val info = quote?.venue ?: VenueInfo()
                val market = marketSchedule(ticker, info, clock)
                val date = market?.tradeDate ?: resolveVenue(ticker, info).tradeDate(clock.instant())
                holding(ticker, group, quote, market, date, state.yearEnds[ticker.symbol])
            }
        }
    }
    val rows = rowsByAccount[tabs.selected].orEmpty()
    val year = tabs.taxYear(java.time.LocalDate.now(clock.withZone(eastern)).year)
    val estimate = remember(tabs,rowsByAccount,year) { tabs.portfolioTax(rowsByAccount,year) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var taxSettings by rememberSaveable { mutableStateOf(false) }
    val openTaxes: () -> Unit = { taxSettings=true }
    var creating by rememberSaveable { mutableStateOf(false) }
    var collapsed by rememberSaveable { mutableStateOf(false) }
    var editingLots by rememberSaveable { mutableStateOf(false) }
    val choose: (String) -> Unit = { id ->
        if (id != tabs.selected) scope.launch { app.store.selectAccount(id) }
    }
    val add: () -> Unit = { creating = true }
    Row(Modifier.fillMaxSize().then(if (editingLots) Modifier.clearAndSetSemantics {} else Modifier)) {
        if (pane) {
            val width = if (collapsed) Modifier.width(48.dp) else Modifier.widthIn(min=216.dp).fillMaxWidth(.28f)
            Column(width.testTag("accountRail").fillMaxHeight().background(Color(p.grouped))) {
                if (collapsed) {
                    PortfolioExit(close)
                    if (!hidden) TaxSettingsButton(openTaxes)
                    Spacer(Modifier.weight(1f))
                } else {
                    Row(Modifier.fillMaxWidth().padding(start=10.dp,end=4.dp),verticalAlignment=Alignment.CenterVertically) {
                        PortfolioTitle(23,openTaxes)
                        PortfolioExit(close)
                    }
                    Box(Modifier.weight(1f).padding(horizontal=10.dp)) {
                        if (!hidden) AccountRail(state,choose,add)
                    }
                }
                Rule()
                IconButton(onClick={ collapsed = !collapsed },modifier=Modifier.align(Alignment.Start).testTag("toggleRail")) {
                    Icon(if (collapsed) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        ctx.getString(if (collapsed) R.string.show_accounts else R.string.hide_accounts),tint=Color(p.accent))
                }
            }
        }
        Column(Modifier.weight(1f).fillMaxHeight().testTag("accountContent")) {
            saved.SaveableStateProvider(visibleId) {
                PortfolioScreen(app,state,pane,attemptFinished,refresh,search,detail,
                    switcher = {
                        if (!hidden && !pane) AccountTabs(tabs,choose,add)
                    },
                    editHoldings={ editingLots=true },openTaxes=openTaxes,closePortfolio=close,
                    modifier=Modifier.weight(1f),
                    rows=rows,year=year,estimate=estimate)
            }
        }
    }
    if (!hidden && taxSettings) HouseholdEditor(app.store,tabs,year,rowsByAccount) { taxSettings=false }
    // Creating an account changes the active ID. Keep this draft out of per-account saved state.
    if (!hidden && creating) {
        AccountEditor(app.store,tabs,true,rowsByAccount,year) { creating=false }
    }
    if (editingLots) HoldingsEditor(app,state,rowsByAccount,year,estimate) { editingLots=false }
}

@Composable
internal fun RowScope.PortfolioTitle(size: Int, openTaxes: () -> Unit) {
    Row(Modifier.weight(1f),verticalAlignment=Alignment.CenterVertically) {
        Label(LocalContext.current.getString(R.string.portfolio),size,LocalPalette.current.text,
            Modifier.weight(1f,fill=false).testTag("portfolioTitle"),FontWeight.Bold)
        if (!LocalPositionsHidden.current) TaxSettingsButton(openTaxes)
    }
}

@Composable
private fun TaxSettingsButton(openTaxes: () -> Unit) {
    IconButton(onClick=openTaxes,modifier=Modifier.testTag("taxSettings")) {
        Icon(Icons.Default.Settings,LocalContext.current.getString(R.string.household_settings),tint=Color(LocalPalette.current.accent))
    }
}

@Composable
internal fun PortfolioExit(close: () -> Unit) {
    IconButton(onClick=close,modifier=Modifier.testTag("portfolioExit")) {
        Icon(Icons.Default.Close,LocalContext.current.getString(R.string.pnl_close),tint=Color(LocalPalette.current.accent))
    }
}

@Composable
private fun AccountTabs(book: AccountBook, choose: (String) -> Unit, add: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scroll = rememberLazyListState()
    LaunchedEffect(book.selected) {
        val index = book.entries.indexOfFirst { it.id == book.selected }
        if (scroll.layoutInfo.visibleItemsInfo.none { it.index == index && it.offset + it.size <= scroll.layoutInfo.viewportEndOffset })
            scroll.scrollToItem(index)
    }
    Row(Modifier.fillMaxWidth().padding(start=12.dp), verticalAlignment=Alignment.CenterVertically) {
        LazyRow(Modifier.weight(1f).background(Color(p.surface),RoundedCornerShape(11.dp)).padding(3.dp),
            state=scroll,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            items(book.entries,key={it.id}) { account ->
                val current = account.id == book.selected
                Box(Modifier.heightIn(min=42.dp).widthIn(max=200.dp).testTag("account_${account.id}")
                    .semantics { selected=current }
                    .background(if (current) Color(p.elevated) else Color.Transparent,RoundedCornerShape(9.dp))
                    .clickable { choose(account.id) }.padding(horizontal=13.dp,vertical=6.dp),
                    contentAlignment=Alignment.Center) {
                    Column {
                        Label(account.title(ctx),14,if(current) p.accent else p.text,weight=FontWeight.SemiBold)
                        Label(ctx.getString(account.type.labelId),11,p.secondary)
                    }
                }
            }
        }
        IconButton(onClick=add,modifier=Modifier.testTag("newAccount")) {
            Icon(Icons.Default.Add,ctx.getString(R.string.account_new),tint=Color(p.accent))
        }
    }
}

@Composable
private fun AccountRail(state: MarketState, choose: (String) -> Unit, add: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val clock = displayClock()
    val groups = remember(state.allLots) { state.allLots.groupBy { it.accountId } }
    val scroll = rememberLazyListState()
    LaunchedEffect(state.accounts.selected) {
        val index = state.accounts.entries.indexOfFirst { it.id == state.accounts.selected }
        if (scroll.layoutInfo.visibleItemsInfo.none { it.index == index }) scroll.scrollToItem(index)
    }
    LazyColumn(Modifier.testTag("accountList"),state=scroll,verticalArrangement=Arrangement.spacedBy(5.dp),
        contentPadding=PaddingValues(bottom=8.dp)) {
        items(state.accounts.entries,key={it.id}) { account ->
            val current = account.id == state.accounts.selected
            val lots = groups[account.id].orEmpty()
            val values = lots.groupBy(Lot::symbol).mapNotNull { (symbol,group) ->
                val quote = state.snapshot.quotes[symbol] ?: return@mapNotNull null
                val ticker = state.tickers.find { it.symbol == symbol } ?: Ticker(symbol,"")
                val market = marketSchedule(ticker,quote.venue,clock)
                if (quote.currency != "USD" && !(quote.currency.isBlank() && market?.venue?.kind == CalendarKind.US)) return@mapNotNull null
                returns(group,quote,market).value
            }
            Column(Modifier.fillMaxWidth().testTag("account_${account.id}").semantics { selected=current }
                .background(if(current) Color(p.accent).copy(alpha=.17f) else Color.Transparent,RoundedCornerShape(12.dp))
                .clickable { choose(account.id) }.padding(12.dp), verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Label(account.title(ctx),16,if(current) p.accent else p.text,weight=FontWeight.Bold)
                Label(ctx.getString(account.type.labelId),12,p.secondary)
                Label(money(if(lots.isEmpty()) 0.0 else values.reduceOrNull(Double::plus),"USD"),15,p.text,weight=FontWeight.Medium)
            }
        }
        item {
            Box(Modifier.fillMaxWidth().height(48.dp).testTag("newAccount")
                .clip(RoundedCornerShape(12.dp)).background(Color(p.accent).copy(alpha=.08f))
                .clickable(role=Role.Button,onClick=add),
                contentAlignment=Alignment.Center) {
                Icon(Icons.Default.Add,ctx.getString(R.string.account_new),tint=Color(p.accent))
            }
        }
    }
}
