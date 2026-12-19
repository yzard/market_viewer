package info.zhuoyin.marketviewer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private val distributionColors = listOf(0xff287cf0,0xff8274ed,0xff15a69c,0xffe99525,0xffc4588c,0xff60a8cf).map { Color(it) }

@Composable
internal fun AccountOverview(overview: AllAccounts, accounts: List<InvestmentAccount>, invert: Boolean,
    year: Int, choose: (String) -> Unit, details: () -> Unit, close: () -> Unit) {
    val p = LocalPalette.current
    val hidden = LocalPositionsHidden.current
    var bySymbol by rememberSaveable { mutableStateOf(false) }
    val groups = remember(overview,accounts,bySymbol) { overview.distribution(accounts,bySymbol) }
    val summary = remember(overview) { totals(overview.rows) }
    val privateList = rememberLazyListState()
    val maskedList = rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(p.canvas)).pointerInput(Unit) {}.testTag("overview")) {
        val wide = maxWidth >= 600.dp
        Column(Modifier.fillMaxSize().padding(horizontal=if (wide) 24.dp else 14.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Label(stringResource(R.string.all_accounts),22,p.text,Modifier.weight(1f),FontWeight.Bold)
                PositionVisibilityButton(Modifier)
                IconButton(onClick=close,modifier=Modifier.testTag("overviewClose")) {
                    Icon(Icons.Default.Close,stringResource(R.string.overview_close),tint=Color(p.text),
                        modifier=Modifier.background(Color(p.lotBackground),CircleShape).padding(6.dp))
                }
            }
            Rule()
            LazyColumn(Modifier.weight(1f),state=if (hidden) maskedList else privateList) {
                item("summary") {
                    OverviewSummary(summary,overview,wide,invert,hidden)
                    OverviewPicker(bySymbol) { bySymbol=it }
                    if (!hidden) DistributionBar(groups)
                    DistributionHeader(wide,bySymbol)
                }
                if (hidden) {
                    items(MASKED_ROWS) {
                        DistributionValues(MASK,MASK,null,null,null,null,null,wide,invert,true,null,null)
                        Rule()
                    }
                } else {
                    itemsIndexed(groups,key={ _,group -> "$bySymbol:${group.key}" }) { index,group ->
                        DistributionGroup(group,distributionColors[index % distributionColors.size],summary.value,
                            wide,invert,choose)
                        Rule()
                    }
                }
            }
            if (!hidden) {
                Rule()
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Label(stringResource(R.string.overview_year,year),12,p.secondary,Modifier.weight(1f),lines=2)
                    TextButton(onClick=details,modifier=Modifier.testTag("overviewDetails")) {
                        Text(stringResource(R.string.overview_details))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null)
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewSummary(total: PortfolioTotals, overview: AllAccounts, wide: Boolean, invert: Boolean, hidden: Boolean) {
    val p = LocalPalette.current
    val empty = overview.rows.isEmpty()
    val gain = total.open?.amount ?: if (empty) 0.0 else null
    val gainColor = if (hidden || gain == null || gain == 0.0) p.text else p.market(gain,invert).stroke
    fun amount(value: Double?) = if (hidden) MASK else money(if (empty) 0.0 else value,"USD")
    Spacer(Modifier.height(18.dp))
    Label(stringResource(R.string.pnl_total_value)+" · USD",13,p.secondary)
    FitText(listOf(amount(total.value)),if (wide) 40f else 34f,FontWeight.Bold,p.text,
        modifier=Modifier.fillMaxWidth().padding(vertical=6.dp).testTag("overviewValue"),align=TextAlign.Start)
    Column(Modifier.fillMaxWidth().background(Color(p.lotBackground),RoundedCornerShape(15.dp)).padding(14.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            OverviewMetric(Modifier.weight(1f),R.string.overview_cost,amount(total.cost),p.text)
            Column(Modifier.weight(1f)) {
                OverviewMetric(Modifier.fillMaxWidth(),R.string.overview_gain,
                    if (hidden) MASK else money(gain,"USD",true),gainColor)
                Label(if (hidden) MASK else gainPercent(total.open?.percent),13,gainColor)
            }
            if (wide) OverviewMetric(Modifier.weight(1f).testTag("allTaxTotal"),
                R.string.overview_tax,amount(overview.tax?.total),p.text)
        }
        if (!wide) {
            Spacer(Modifier.height(10.dp))
            Rule()
            Row(Modifier.padding(top=10.dp).testTag("allTaxTotal"),verticalAlignment=Alignment.CenterVertically) {
                Label(stringResource(R.string.overview_tax),13,p.secondary,Modifier.weight(1f))
                FitText(listOf(amount(overview.tax?.total)),16f,FontWeight.SemiBold,p.text,modifier=Modifier.weight(1f))
            }
        }
    }
    if (hidden) return
    if (overview.partial) Label(stringResource(R.string.all_tax_partial),12,p.secondary,Modifier.padding(top=6.dp),lines=3)
    if (overview.rows.any { it.currency!="USD" || it.mark.value==null })
        Label(stringResource(R.string.overview_partial),12,p.secondary,Modifier.padding(top=6.dp),lines=3)
}

@Composable
private fun OverviewMetric(modifier: Modifier, title: Int, value: String, color: Int) {
    Column(modifier) {
        Label(stringResource(title),13,LocalPalette.current.secondary)
        FitText(listOf(value),19f,FontWeight.SemiBold,color,modifier=Modifier.fillMaxWidth().padding(top=4.dp),align=TextAlign.Start)
    }
}

@Composable
private fun OverviewPicker(bySymbol: Boolean, pick: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(top=16.dp,bottom=10.dp),verticalAlignment=Alignment.CenterVertically) {
        Label(stringResource(if (bySymbol) R.string.overview_symbols else R.string.overview_accounts),
            17,p.text,Modifier.weight(1f),FontWeight.SemiBold,lines=2)
        Row(Modifier.background(Color(p.lotBackground),RoundedCornerShape(12.dp)).padding(3.dp)) {
            for (symbol in listOf(false,true)) {
                val current = bySymbol == symbol
                Box(Modifier.testTag(if (symbol) "overviewBySymbol" else "overviewByAccount")
                    .semantics { selected=current }.clip(RoundedCornerShape(9.dp))
                    .background(if (current) Color(p.surface) else Color.Transparent)
                    .clickable { pick(symbol) }.heightIn(min=42.dp).padding(horizontal=12.dp),
                    contentAlignment=Alignment.Center) {
                    Label(stringResource(if (symbol) R.string.overview_by_symbol else R.string.overview_by_account),
                        13,if (current) p.accent else p.secondary,weight=FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun DistributionBar(groups: List<OverviewGroup>) {
    Canvas(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).testTag("allocation")) {
        val total = groups.sumOf { it.totals.value ?: 0.0 }
        if (total <= 0.0) return@Canvas
        var start = 0f
        groups.forEachIndexed { index,group ->
            val width = size.width * ((group.totals.value ?: 0.0)/total).toFloat()
            if (width > 0) drawRect(distributionColors[index % distributionColors.size],
                androidx.compose.ui.geometry.Offset(start,0f),androidx.compose.ui.geometry.Size(width,size.height))
            start += width
        }
    }
}

@Composable
private fun DistributionHeader(wide: Boolean, bySymbol: Boolean) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
        Label(stringResource(if (bySymbol) R.string.pnl_col_symbol else R.string.overview_account),12,p.secondary,Modifier.weight(1.16f))
        val labels = if (wide) listOf(R.string.overview_value,R.string.overview_basis,R.string.pnl_col_open_pnl,R.string.tax_tab)
            else listOf(R.string.overview_value,R.string.pnl_col_open_pnl)
        for (title in labels) FitText(listOf(stringResource(title)),12f,FontWeight.Medium,p.secondary,modifier=Modifier.weight(1f))
        Spacer(Modifier.width(16.dp))
    }
    Rule()
}

@Composable
private fun DistributionGroup(group: OverviewGroup, color: Color, total: Double?, wide: Boolean,
    invert: Boolean, choose: (String) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val account = group.account
    val name = account?.title(ctx) ?: requireNotNull(group.symbol)
    val subtitle = account?.let { stringResource(it.type.labelId) }
        ?: stringResource(R.string.overview_count,group.holdings.size)
    Column(Modifier.fillMaxWidth().testTag("overview_${group.key}").semantics { selected=expanded }
        .clickable { expanded = !expanded }) {
        DistributionValues(name,subtitle,group.totals.value,group.totals.cost,group.totals.open,
            group.tax,total,wide,invert,false,color,expanded)
    }
    if (!expanded) return
    Column(Modifier.fillMaxWidth().background(Color(p.lotBackground),RoundedCornerShape(12.dp)).padding(horizontal=8.dp)) {
        if (!wide) {
            TaxPair(R.string.overview_basis,group.totals.cost)
            TaxPair(R.string.tax_tab,group.tax)
        }
        for (holding in group.holdings) {
            val row = holding.row
            val title = if (account == null) holding.account.title(ctx) else row.ticker.symbol
            val caption = if (account == null) stringResource(holding.account.type.labelId) else decimal(row.position.shares)
            val usd = row.currency == "USD"
            Column(Modifier.fillMaxWidth().clickable { choose(holding.account.id) }) {
                DistributionValues(title,caption,row.mark.value.takeIf { usd },row.position.totalCost.takeIf { usd },
                    row.open.takeIf { usd },row.tax?.total,total,wide,invert,false,null,null)
            }
        }
        if (account != null) TextButton(onClick={ choose(account.id) },modifier=Modifier.testTag("open_${account.id}")) {
            Text(stringResource(R.string.overview_open,name))
        }
    }
}

@Composable
private fun DistributionValues(name: String, caption: String, value: Double?, cost: Double?, gain: Gain?,
    tax: Double?, total: Double?, wide: Boolean, invert: Boolean, hidden: Boolean, color: Color?, expanded: Boolean?) {
    val p = LocalPalette.current
    val tint = if (gain == null || gain.amount == 0.0) p.secondary else p.market(gain.amount,invert).stroke
    val weight = if (expanded == null) FontWeight.Medium else FontWeight.SemiBold
    Row(Modifier.fillMaxWidth().heightIn(min=60.dp).padding(vertical=9.dp),
        horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically) {
        Row(Modifier.weight(1.16f),verticalAlignment=Alignment.CenterVertically) {
            if (color != null) {
                Box(Modifier.size(8.dp).background(color,CircleShape))
                Spacer(Modifier.width(5.dp))
            }
            Column {
                Label(name,14,p.text,weight=weight,lines=2)
                Label(caption,11,p.secondary,lines=2)
            }
        }
        @Composable fun RowScope.number(amount: Double?, signed: Boolean, sub: String?) {
            val text = if (hidden) MASK else money(amount,"USD",signed)
            Column(Modifier.weight(1f),horizontalAlignment=Alignment.End) {
                FitText(listOf(text,if (hidden) MASK else money(amount,"USD",signed,0)),14f,weight,
                    if (signed) tint else p.text,modifier=Modifier.fillMaxWidth())
                if (sub != null) Label(if (hidden) MASK else sub,12,if (signed) tint else p.secondary)
            }
        }
        val share = if (value != null && total != null && total > 0) java.lang.String.format(java.util.Locale.ROOT,"%.2f%%",100*value/total) else "—"
        number(value,false,share)
        if (wide) number(cost,false,null)
        number(gain?.amount,true,gainPercent(gain?.percent))
        if (wide) number(tax,false,null)
        if (expanded == null) Spacer(Modifier.width(16.dp))
        else Icon(if (expanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            null,Modifier.size(16.dp),tint=Color(p.secondary))
    }
}
