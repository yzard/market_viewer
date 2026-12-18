package info.zhuoyin.marketviewer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.launch

@Composable
internal fun TaxSummary(account: InvestmentAccount, estimate: TaxEstimate?, year: Int, gain: Double?) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val kind = account.type
    val title = when (kind) {
        AccountType.Taxable -> R.string.tax_sale
        AccountType.IRA, AccountType.Traditional401k -> R.string.tax_distribution
        AccountType.Roth -> R.string.tax_qualified
    }
    val subtitle = when {
        !account.configured -> ctx.getString(R.string.tax_need)
        kind == AccountType.Roth -> ctx.getString(kind.labelId)
        year !in 2026..2027 -> ctx.getString(R.string.tax_year_missing,year)
        estimate == null -> ctx.getString(R.string.tax_unavailable)
        kind == AccountType.Taxable -> "AGI " + money(account.agi,"USD",digits=0) + " · " +
            ctx.getString(if(account.joint) R.string.tax_joint else R.string.tax_single)
        else -> ctx.getString(R.string.tax_age_value,decimal(requireNotNull(account.age))) + " · " + money(estimate.withdrawal,"USD")
    }
    Row(Modifier.fillMaxWidth().testTag("taxSummary").background(Color(p.surface),RoundedCornerShape(12.dp))
        .padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Label(ctx.getString(title),14,p.text,weight=FontWeight.SemiBold,lines=2)
            Label(subtitle,12,p.secondary,lines=2)
        }
        Spacer(Modifier.width(6.dp))
        Column(horizontalAlignment=Alignment.End) {
            if (account.configured) Label(money(estimate?.total,"USD"),17,p.text,weight=FontWeight.Bold)
            if (estimate != null && kind != AccountType.Roth) {
                val ira = kind.preTaxRetirement
                val after = if (ira) estimate.withdrawal - estimate.total else gain?.minus(estimate.total)
                Label(ctx.getString(if (ira) R.string.tax_net else R.string.tax_after)+" "+money(after,"USD",!ira),12,p.secondary)
            }
        }
    }
    if (estimate != null && estimate.withdrawal < (account.withdrawal ?: 0.0)) {
        Label(ctx.getString(R.string.tax_cap),12,p.secondary,lines=2)
    }
}

@Composable
internal fun TaxSwitcher(show: Boolean, change: (Boolean) -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    Row(Modifier.background(Color(p.surface),RoundedCornerShape(9.dp)).padding(3.dp)) {
        for (tax in listOf(false,true)) {
            Box(Modifier.testTag(if(tax) "taxTab" else "returnsTab").heightIn(min=38.dp)
                .background(if(tax==show) Color(p.elevated) else Color.Transparent,RoundedCornerShape(7.dp))
                .clickable { change(tax) }.padding(horizontal=10.dp),contentAlignment=Alignment.Center) {
                Label(ctx.getString(if(tax) R.string.tax_tab else R.string.pnl_title),13,
                    if(tax==show) p.text else p.secondary,weight=FontWeight.SemiBold)
            }
        }
    }
}

@Composable
internal fun TaxRow(ira: Boolean, line: PortfolioLine?, estimate: TaxEstimate?, scroll: ScrollState, invert: Boolean,
                    toggle: () -> Unit, open: () -> Unit) {
    val isLot = line?.isLot == true
    val row = line?.holding
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val allocation = row?.let { estimate?.forLots(it.lots) }
    val labels = if (ira) listOf(R.string.pnl_col_market_value,R.string.tax_withdraw,R.string.tax_ira)
        else listOf(R.string.pnl_col_open_pnl,R.string.tax_st,R.string.tax_lt,R.string.tax_total)
    val values = if (ira) listOf(row?.mark?.value,allocation?.withdrawal,allocation?.iraTax)
        else listOf(row?.open?.amount,allocation?.short,allocation?.long,allocation?.total)
    val press = if (line == null) Modifier else Modifier.testTag("taxRow_${line.key}").clickable(onClick=open)
    BoxWithConstraints(Modifier.fillMaxWidth().background(Color(if (isLot) p.lotBackground else p.canvas)).then(press).padding(horizontal=14.dp)) {
        val textScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
        val first = (maxWidth * .23f).coerceIn(76.dp,120.dp)
        val width = ((maxWidth - first)/labels.size).coerceAtLeast(68.dp * textScale)
        Row(Modifier.heightIn(min=if(row==null) 40.dp else 58.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.width(first)) {
                if (line == null) Label(ctx.getString(R.string.pnl_col_symbol),12,p.secondary)
                else PortfolioSymbol(line,true,toggle)
            }
            Row(Modifier.weight(1f).horizontalScroll(scroll),verticalAlignment=Alignment.CenterVertically) {
                labels.forEachIndexed { index,label ->
                    val value = values[index]
                    val signed = index==0 && !ira
                    val color = when {
                        signed && value != null -> p.market(value,invert).stroke
                        isLot -> p.lotValue
                        else -> p.text
                    }
                    Column(Modifier.width(width).padding(start=3.dp),horizontalAlignment=Alignment.End) {
                        if (row == null) Label(ctx.getString(label),if(width < 76.dp) 11 else 12,p.secondary,lines=2)
                        else {
                            val formatted = money(value,if(index==0) row.currency else "USD",signed)
                            Label(formatted,if(width < 80.dp && formatted.length > 8) 11 else 13,color,
                                weight = when {
                                    isLot -> FontWeight.Medium
                                    label == R.string.tax_total -> FontWeight.Bold
                                    else -> FontWeight.SemiBold
                                }, lines=2)
                            if(signed) Label(gainPercent(row.open?.percent),11,if (isLot) p.lotCaption else p.secondary)
                        }
                    }
                }
            }
        }
    }
    HoldingRule(isLot)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HoldingLots(app: MarketApplication, state: MarketState, ticker: Ticker, row: Holding?,
                         tax: TaxEstimate?, invert: Boolean, close: () -> Unit, edit: () -> Unit, chart: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val account = state.accounts.active
    val store = app.store
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var deleted by remember { mutableStateOf<Pair<Int,Lot>?>(null) }
    val lots = row?.lots.orEmpty()
    ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),
        properties=ModalBottomSheetProperties(securePolicy=SecureFlagPolicy.SecureOn),containerColor=Color(p.surface)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal=16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Label(ticker.symbol+" · "+ctx.getString(R.string.tax_details),19,p.text,Modifier.weight(1f),FontWeight.Bold)
                TextButton(onClick=close) { Text(ctx.getString(R.string.action_done)) }
            }
            Label(account.title(ctx)+" · "+ctx.getString(R.string.pnl_col_avg_cost)+" "+
                money(row?.position?.avgCost,row?.currency ?: "USD"),13,p.secondary)
            Row {
                TextButton(onClick=edit) { Text(ctx.getString(R.string.account_edit_lots)) }
                TextButton(onClick=chart) { Text(ctx.getString(R.string.tax_quote)) }
            }
            Rule()
            if (row == null) Label(ctx.getString(R.string.tax_none),14,p.secondary,Modifier.padding(vertical=16.dp))
            else LazyColumn(Modifier.weight(1f,fill=false)) {
                items(lots,key=Lot::id) { lot ->
                    val profit = row.mark.mark?.let { it*lot.shares-lot.totalCost }
                    Row(Modifier.fillMaxWidth().padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Label(lot.date,15,p.text,weight=FontWeight.SemiBold)
                            Label(ctx.getString(R.string.tax_basis,decimal(lot.shares),money(lot.unitCost,row.currency)),12,p.secondary,lines=2)
                            if(account.type==AccountType.Taxable) {
                                val term = when(lot.longTerm(row.date)) {
                                    true -> R.string.tax_long
                                    false -> R.string.tax_short
                                    null -> R.string.tax_unknown_date
                                }
                                Label(ctx.getString(term),12,p.accent)
                            }
                        }
                        Column(Modifier.weight(1f),horizontalAlignment=Alignment.End) {
                            Label(money(profit,row.currency,true),15,p.market(profit,invert).stroke,weight=FontWeight.SemiBold,lines=2)
                            if(account.type!=AccountType.Roth) Label(ctx.getString(R.string.tax_estimated)+" "+
                                money(tax?.shares?.get(lot.id)?.total,"USD"),12,p.secondary,lines=2)
                        }
                        IconButton(onClick={ pending=lot.id },modifier=Modifier.testTag("removeLot_${lot.id}")) {
                            Icon(Icons.Default.Delete,ctx.getString(R.string.tax_remove_lot),tint=MaterialTheme.colorScheme.error)
                        }
                    }
                    Rule()
                }
            }
            deleted?.let { removed ->
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Label(ctx.getString(R.string.lot_deleted_snack,ticker.symbol),13,p.secondary,Modifier.weight(1f))
                    TextButton(onClick={ scope.launch { store.restoreLot(removed.first,removed.second);deleted=null } }) {
                        Text(ctx.getString(R.string.action_undo))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
    lots.find { it.id == pending }?.let { lot ->
        AlertDialog(onDismissRequest={ pending=null },properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn),
            title={ Text(ctx.getString(R.string.tax_remove_lot)) },
            text={ Text(ctx.getString(R.string.tax_remove,decimal(lot.shares),lot.date)) },
            confirmButton={ TextButton(onClick={ pending=null;scope.launch { deleted=store.deleteLot(lot.id) } }) {
                Text(ctx.getString(R.string.action_delete),color=MaterialTheme.colorScheme.error)
            } },
            dismissButton={ TextButton(onClick={ pending=null }) { Text(ctx.getString(R.string.action_cancel)) } })
    }
}
