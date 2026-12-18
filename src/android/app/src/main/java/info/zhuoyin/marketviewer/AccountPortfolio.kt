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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun AccountPortfolio(app: MarketApplication, state: MarketState, edit: Boolean, pane: Boolean,
    attemptFinished: Boolean, refresh: () -> Unit, close: () -> Unit, search: () -> Unit, detail: (Ticker) -> Unit) {
    val hidden = LocalPositionsHidden.current
    val saved = rememberSaveableStateHolder()
    var visibleId by rememberSaveable { mutableStateOf(state.accounts.selected) }
    if (!hidden && visibleId != state.accounts.selected) visibleId = state.accounts.selected
    val tabs = state.accounts
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var editor by rememberSaveable { mutableStateOf<String?>(null) }
    var drafts by remember { mutableIntStateOf(0) }
    val rail = pane && !edit
    val choose: (String) -> Unit = { id -> scope.launch { app.store.selectAccount(id) } }
    val add: () -> Unit = { editor = "new" }
    Row(Modifier.fillMaxSize()) {
        if (rail) {
            Column(Modifier.testTag("accountRail").fillMaxWidth(.28f).fillMaxHeight().background(Color(p.grouped)).padding(horizontal=10.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Label(ctx.getString(R.string.pnl_title),23,p.text,Modifier.weight(1f).padding(start=8.dp),FontWeight.Bold)
                    if (!hidden) IconButton(onClick=add,modifier=Modifier.testTag("newAccount")) {
                        Icon(Icons.Default.Add,ctx.getString(R.string.account_new),tint=Color(p.accent))
                    }
                }
                if (!hidden) AccountRail(state,choose)
            }
        }
        Box(Modifier.weight(1f).testTag("accountContent")) {
            saved.SaveableStateProvider(visibleId) {
                PortfolioScreen(app,state,edit,pane,attemptFinished,refresh,close,search,detail,
                    switcher = {
                        if (!hidden && !rail) AccountTabs(tabs,choose,drafts == 0,add)
                    },
                    settings = {
                        if (!hidden) IconButton(onClick={ editor="edit" }, modifier=Modifier.testTag("accountSettings")) {
                            Icon(Icons.Default.Settings,ctx.getString(R.string.account_settings),tint=Color(p.accent))
                        }
                    },
                    onDraftChange={ drafts=it },
                    openSettings={ editor="edit" },
                    accountEditor={ rows,year ->
                        if (!hidden && editor != null) AccountEditor(app.store,tabs,editor=="new",rows,year) { editor=null }
                    })
            }
        }
    }
}

@Composable
private fun AccountTabs(book: AccountBook, choose: (String) -> Unit, enabled: Boolean, add: () -> Unit) {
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
                    .clickable(enabled=enabled) { choose(account.id) }.padding(horizontal=13.dp,vertical=6.dp),
                    contentAlignment=Alignment.Center) {
                    Label(account.title(ctx),14,if(current) p.accent else p.secondary,weight=FontWeight.SemiBold)
                }
            }
        }
        IconButton(onClick=add,enabled=enabled,modifier=Modifier.testTag("newAccount")) {
            Icon(Icons.Default.Add,ctx.getString(R.string.account_new),tint=Color(if(enabled) p.accent else p.secondary))
        }
    }
    if (!enabled) Label(ctx.getString(R.string.account_draft),12,p.secondary,Modifier.padding(horizontal=16.dp),lines=2)
}

@Composable
private fun AccountRail(state: MarketState, choose: (String) -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val clock = displayClock()
    val groups = remember(state.allLots) { state.allLots.groupBy { it.accountId } }
    val scroll = rememberLazyListState()
    LaunchedEffect(state.accounts.selected) {
        val index = state.accounts.entries.indexOfFirst { it.id == state.accounts.selected }
        if (scroll.layoutInfo.visibleItemsInfo.none { it.index == index }) scroll.scrollToItem(index)
    }
    LazyColumn(state=scroll,verticalArrangement=Arrangement.spacedBy(5.dp)) {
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
    }
}
