package info.zhuoyin.marketviewer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.*
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

internal fun money(value: Double?, currency: String, signed: Boolean = false, digits: Int = 2): String {
    if (value == null) return "—"
    val symbol = when (currency) { "", "USD" -> "$"; "CAD" -> "CA$"; "HKD" -> "HK$"; "GBP" -> "£"; "EUR" -> "€"; else -> "$currency " }
    val sign = if (value < 0) "-" else if (signed && value > 0) "+" else ""
    return sign + symbol + String.format(Locale.ROOT,"%,.${digits}f",abs(value))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun PositionCard(
    app: MarketApplication,
    state: MarketState,
    account: InvestmentAccount,
    ticker: Ticker,
    quote: Quote?,
    market: MarketSchedule?,
    currency: String,
    invert: Boolean,
    openPortfolio: (String) -> Unit,
) {
    val hidden = LocalPositionsHidden.current
    val ctx = LocalContext.current
    val locale = LocalAppLocale.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val lots = remember(state.allLots, ticker.symbol, account.id) { state.allLots.filter { it.symbol == ticker.symbol && it.accountId == account.id } }
    val pos = remember(lots) { if (lots.isEmpty()) null else lots.mergedPosition() }
    var editing by rememberSaveable(ticker.symbol) { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    if (!hidden && state.accounts.entries.size > 1) {
        Label(account.title(ctx)+" · "+ctx.getString(account.type.labelId),13,p.secondary,Modifier.padding(top=8.dp))
    }
    if (!hidden && pos == null) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).height(44.dp).border(.5.dp,Color(p.divider),shape)
            .clickable { editing = true }.padding(horizontal = 14.dp),verticalAlignment = Alignment.CenterVertically) {
            Label("⊕",18,p.accent)
            Label(ctx.getString(R.string.pos_add_cta),14,p.accent,Modifier.weight(1f).padding(start = 8.dp),FontWeight.SemiBold)
            Label("›",18,p.secondary)
        }
    } else {
        val result = if (hidden) null else returns(lots, quote, market)
        val format = locale.dateFormat("MMM d, yyyy")
        Column(Modifier.fillMaxWidth().padding(top = 12.dp).background(Color(p.surface),shape)
            .border(.5.dp,Color(p.divider),shape)
            .then(if (hidden) Modifier else Modifier.testTag("positionCard_${account.id}")
                .clickable(onClickLabel = ctx.getString(R.string.portfolio)) { openPortfolio(account.id) })
            .padding(14.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(ctx.getString(R.string.pos_section_title),11,p.secondary,Modifier.weight(1f),FontWeight.SemiBold)
                result?.basisSession?.let { Label(ctx.getString(R.string.pos_basis_extended,it.title(ctx)),10,it.tint(p)) }
                if (hidden) Spacer(Modifier.height(16.dp + with(androidx.compose.ui.platform.LocalDensity.current) { 15.6.sp.toDp() }))
                else Label(ctx.getString(R.string.portfolio)+" ›",13,p.accent,Modifier.padding(8.dp))
            }
            Label(ctx.getString(R.string.pos_metric_market_value),12,p.secondary)
            Label(if (hidden) MASK else money(result?.value,currency),22,p.text,weight = FontWeight.Bold)
            val summary = if (hidden || pos == null) {
                ctx.getString(R.string.pos_metric_shares_avg, MASK, MASK)
            } else {
                val avg = money(pos.avgCost, currency, digits = if (pos.avgCost < 1 || pos.history.isNotEmpty()) 4 else 2)
                if (lots.size > 1) ctx.getString(R.string.pos_metric_shares_avg_lots, decimal(pos.shares), avg, lots.size)
                else ctx.getString(R.string.pos_metric_shares_avg, decimal(pos.shares), avg)
            }
            Label(summary, 13, p.secondary)
            HorizontalDivider(thickness = .5.dp,color = Color(p.divider))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(Triple(R.string.pos_metric_day_pnl,result?.day,result?.dayPercent),
                    Triple(R.string.pos_metric_unrealized_pnl,result?.unrealized,result?.unrealizedPercent)).forEach { (label,value,percent) ->
                    Column(Modifier.weight(1f)) {
                        Label(ctx.getString(label),12,p.secondary)
                        val color = if (value == null || value == 0.0) p.secondary else p.market(value,invert).stroke
                        Label(if (hidden) MASK else money(value,currency,true),15,color,weight = FontWeight.Bold)
                        Label(if (hidden) MASK else percent?.let { "(${formatChange(it,true)})" } ?: "—",12,color)
                    }
                }
            }
            val sinceDate = if (hidden || pos == null) MASK else parseIsoDate(pos.entryDate)?.format(format) ?: pos.entryDate
            val cost = if (hidden) MASK else money(pos?.totalCost, currency)
            Label(ctx.getString(R.string.pos_metric_cost_since, cost, sinceDate),12,p.secondary,lines = 2)
            if (result?.sameDay == true) Label(ctx.getString(R.string.pos_basis_today_entry),12,p.secondary)
            val latest = pos?.history?.lastOrNull()
            if (latest != null && latest.event.id != pos.dismissed) {
                val event = latest.event
                val id = if (event.numerator > event.denominator) R.string.pos_split_forward else R.string.pos_split_reverse
                Column(Modifier.fillMaxWidth().background(Color(p.accent).copy(alpha = .1f),RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }.padding(10.dp)) {
                    Label(ctx.getString(id,decimal(event.numerator),decimal(event.denominator),LocalDate.parse(event.date).format(format)),12,p.text,lines = 3)
                    if (expanded) {
                        SplitHistory(pos,currency)
                        TextButton(onClick = { scope.launch { app.store.dismissSplit(account.id, ticker.symbol, event.id) } }) {
                            Text(ctx.getString(R.string.pos_split_dismiss))
                        }
                    }
                }
            }
        }
    }
    if (!hidden && editing) {
        SymbolLotsSheet(app, state, ticker, allowImport=false) { editing = false }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SymbolLotsSheet(app: MarketApplication, state: MarketState, ticker: Ticker, allowImport: Boolean, close: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    ModalBottomSheet(
        onDismissRequest = close,
        properties = ModalBottomSheetProperties(securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn),
        sheetMaxWidth = 720.dp,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        contentWindowInsets = { WindowInsets(0) },
        containerColor = Color(p.surface),
    ) {
        Column(Modifier.fillMaxWidth().heightIn(max = 540.dp).navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Label("${ctx.getString(R.string.positions_title)} · ${ticker.symbol}", 18, p.text, Modifier.weight(1f), FontWeight.Bold)
                if (allowImport) LotImport(app,state,ticker.symbol) {}
                TextButton(onClick = close,modifier=Modifier.testTag("finishSymbolLots")) { Text(ctx.getString(R.string.action_done)) }
            }
            Label(state.accounts.active.title(ctx),13,p.secondary,Modifier.padding(horizontal=16.dp))
            Rule()
            LotTable(app = app, state = state, estimate = null, importedId = null, fixedSymbol = ticker.symbol, modifier = Modifier.weight(1f, fill = false))
        }
    }
}

@Composable internal fun SplitHistory(position: Position, currency: String) {
    val ctx = LocalContext.current
    val format = LocalAppLocale.current.dateFormat("MMM d, yyyy")
    Label(ctx.getString(R.string.pos_split_history_title),13,LocalPalette.current.text)
    for (item in position.history.asReversed()) Label(ctx.getString(R.string.pos_split_history_item,
        LocalDate.parse(item.event.date).format(format),decimal(item.event.numerator)+":"+decimal(item.event.denominator),
        decimal(item.beforeShares),money(item.beforeCost,currency),decimal(item.afterShares),money(item.afterCost,currency)),
        12,LocalPalette.current.secondary,lines = 3)
}
