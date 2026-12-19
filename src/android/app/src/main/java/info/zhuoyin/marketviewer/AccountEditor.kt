package info.zhuoyin.marketviewer

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.launch

internal fun InvestmentAccount.title(context: Context) = name.ifBlank { context.getString(R.string.account_default) }
internal val AccountType.labelId get() = when (this) {
    AccountType.Taxable -> R.string.account_taxable
    AccountType.IRA -> R.string.account_ira
    AccountType.Traditional401k -> R.string.account_401k
    AccountType.Roth401k -> R.string.account_roth401k
    AccountType.Roth -> R.string.account_roth
}

internal val AccountType.noteId get() = when (this) {
    AccountType.Taxable -> R.string.tax_agi_note
    AccountType.IRA, AccountType.Traditional401k -> R.string.tax_ira_note
    AccountType.Roth401k -> R.string.roth_plan_note
    AccountType.Roth -> R.string.tax_roth_note
}

@Composable
internal fun AccountField(tag: String, title: Int, value: String, help: Int?, change: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = change, singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag(tag), label = { Text(LocalContext.current.getString(title)) },
        trailingIcon = if (help == null) null else { { HelpIcon(tag, title, help) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (tag == "accountName" || tag.endsWith("Birth")) KeyboardType.Text else KeyboardType.Decimal))
}

@Composable
internal fun ChoiceRow(labels: List<Int>, selected: Int, choose: (Int) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().background(Color(p.elevated), RoundedCornerShape(10.dp)).padding(3.dp)) {
        labels.forEachIndexed { index, id ->
            val active = index == selected
            Box(Modifier.weight(1f).heightIn(min = 44.dp)
                .background(if (active) Color(p.surface) else Color.Transparent, RoundedCornerShape(8.dp))
                .clickable { choose(index) }.padding(4.dp), contentAlignment = Alignment.Center) {
                Label(LocalContext.current.getString(id),13,if (active) p.accent else p.text,
                    weight = if (active) FontWeight.Bold else FontWeight.Normal, lines = 2)
            }
        }
    }
}

internal fun amount(input: String) = input.trim().toBigDecimalOrNull()?.takeIf {
    it.signum() >= 0 && it.scale() in 0..2 && it.toDouble() <= 999_999_999_999.99
}?.toDouble()

@Composable
internal fun AccountEditor(store: MarketStore, book: AccountBook, creating: Boolean, rowsByAccount: Map<String,List<Holding>>,
                           year: Int, close: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val old = remember { book.active.takeUnless { creating } }
    val id = old?.id ?: rememberSaveable { UUID.randomUUID().toString() }
    var name by rememberSaveable { mutableStateOf(old?.title(ctx).orEmpty()) }
    var type by rememberSaveable { mutableStateOf(old?.type ?: AccountType.Taxable) }
    val profile = book.profile(year)
    var taxpayer by rememberSaveable { mutableStateOf(old?.pension?.taxpayer ?: Taxpayer.Self) }
    val person = profile.person(taxpayer)
    val residence = if (taxpayer == Taxpayer.Separate) old?.residence ?: profile.residence else profile.location(taxpayer)
    var iraAge by rememberSaveable { mutableStateOf(old?.age?.let(::decimal).orEmpty()) }
    var planAge by rememberSaveable { mutableStateOf(old?.age?.let(::decimal) ?: if (person.age(year) == null) "59.5" else "") }
    val age = if (type.is401k) planAge else iraAge
    val ageAtWithdrawal = amount(age) ?: person.age(year) ?: if (type.is401k) 59.5 else null
    var basis by rememberSaveable { mutableStateOf(old?.pension?.njBasis?.takeIf { it > 0 }?.let(::decimal).orEmpty()) }
    var periodic by rememberSaveable { mutableStateOf(old?.pension?.periodic ?: false) }
    var caException by rememberSaveable { mutableStateOf(old?.pension?.caException ?: false) }
    var qualified by rememberSaveable { mutableStateOf(old?.fiveYearsMet ?: false) }
    var withdrawal by rememberSaveable { mutableStateOf(old?.withdrawal?.let(::decimal).orEmpty()) }
    var exception by rememberSaveable { mutableStateOf(old?.earlyException ?: false) }
    var dirty by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableIntStateOf(0) }
    val retirement = type.preTaxRetirement
    val ny = retirement && (residence == Residence.NewYork || residence == Residence.NewYorkCity)
    val nj = retirement && residence == Residence.NewJersey
    val caEarly = retirement && residence == Residence.California && (ageAtWithdrawal ?: 0.0) < 59.5
    val fields = (old ?: InvestmentAccount(id,name.trim(),type)).copy(name=name.trim(),type=type)
    val pension = fields.pension.copy(taxpayer=taxpayer,
        periodic=if (ny && type.is401k) periodic else fields.pension.periodic,
        njBasis=if (nj) amount(basis) ?: 0.0 else fields.pension.njBasis,
        caException=if (caEarly) caException else fields.pension.caException)
    val draft = fields.copy(pension=pension,
        age=if (retirement || type.is401k) amount(age) else fields.age,
        withdrawal=if (retirement) amount(withdrawal) else fields.withdrawal,
        earlyException=retirement && exception && (ageAtWithdrawal ?: 0.0) < 59.5,
        fiveYearsMet=qualified && type == AccountType.Roth401k)
    val effective = profile.applyTo(draft)
    val invalidLocal = nj && (basis.isNotBlank() && amount(basis) == null || pension.njBasis > (draft.withdrawal ?: 0.0))
    val invalid = invalidLocal || (retirement || type.is401k) && age.isNotBlank() &&
        (draft.age == null || draft.age > 120) || retirement && withdrawal.isNotBlank() && draft.withdrawal == null
    val preview = remember(rowsByAccount,book,draft,year) {
        if (creating) null else book.save(draft)?.portfolioTax(rowsByAccount,year)
    }
    fun dismiss() { if (!saving) { if (dirty) confirm = true else close() } }
    fun save() {
        if (saving) return
        error = when {
            draft.name.isBlank() || book.entries.any { it.id != id && it.title(ctx).equals(draft.name,true) } -> R.string.account_name_error
            invalid -> R.string.account_bad_input
            else -> 0
        }
        if (error != 0) return
        saving = true
        scope.launch {
            try {
                if (store.saveAccount(draft)) close() else error = R.string.account_name_error
            } catch (_: IOException) { error = R.string.account_error }
            finally { saving = false }
        }
    }
    val secure = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn)
    AlertDialog(onDismissRequest = ::dismiss, properties = secure, containerColor = Color(p.surface),
        title = { Text(ctx.getString(if (creating) R.string.account_new else R.string.account_settings)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AccountField("accountName",R.string.account_name,name,null) { name=it.take(32); dirty=true }
                if (creating) {
                    for (options in AccountType.entries.chunked(2)) {
                        ChoiceRow(options.map { it.labelId }, options.indexOf(type)) {
                            if (type != options[it]) exception = false
                            if (taxpayer == Taxpayer.Shared && options[it] != AccountType.Taxable) taxpayer = Taxpayer.Self
                            type = options[it]
                            dirty = true
                        }
                    }
                } else Label(ctx.getString(type.labelId),14,p.text,weight=FontWeight.Bold)
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Label(ctx.getString(R.string.tax_owner),13,p.text,Modifier.weight(1f))
                    HelpIcon("taxOwner",R.string.tax_owner,R.string.help_owner)
                }
                val owners = buildList {
                    add(Taxpayer.Self)
                    if (profile.joint || old?.pension?.taxpayer == Taxpayer.Spouse) add(Taxpayer.Spouse)
                    if (type == AccountType.Taxable && (profile.joint || old?.pension?.taxpayer == Taxpayer.Shared)) add(Taxpayer.Shared)
                    if (old?.pension?.taxpayer == Taxpayer.Separate) add(Taxpayer.Separate)
                }
                if (owners.size > 1) ChoiceRow(owners.map { it.labelId },owners.indexOf(taxpayer)) {
                    taxpayer=owners[it]
                    if (old == null && planAge == "59.5" && profile.person(taxpayer).age(year) != null) planAge=""
                    dirty=true
                } else Label(ctx.getString(R.string.tax_self),14,p.text)
                if (!type.taxFree) Label(ctx.getString(R.string.group_note,ctx.getString(residence.labelId)),12,p.secondary,lines=4)
                if (type.is401k || type == AccountType.IRA) {
                    AccountField("iraAge",R.string.tax_age,age,
                        if (type == AccountType.Roth401k) R.string.help_roth else R.string.help_age) {
                        if (type.is401k) planAge=it else iraAge=it
                        dirty=true
                    }
                    if (age.isBlank() && ageAtWithdrawal != null)
                        Label(ctx.getString(R.string.default_age,decimal(ageAtWithdrawal)),12,p.secondary)
                    if (type.is401k) Row {
                        TextButton(onClick={ planAge="59.5"; exception=false; dirty=true }, modifier=Modifier.testTag("planStandard")) {
                            Text(ctx.getString(R.string.age_standard))
                        }
                        if (type == AccountType.Traditional401k) TextButton(
                            onClick={ planAge="55"; exception=false; dirty=true }, modifier=Modifier.testTag("plan55")) {
                            Text(ctx.getString(R.string.age_55))
                        }
                    }
                }
                if (type.preTaxRetirement) {
                    AccountField("iraAmount",R.string.tax_amount,withdrawal,R.string.help_amount) { withdrawal=it; dirty=true }
                    if ((ageAtWithdrawal ?: 0.0) < 59.5) HelpCheck("exception", R.string.tax_exception,
                        if (type.is401k) R.string.help_exception else R.string.help_ira_exception, exception) {
                        exception=it; dirty=true
                    }
                } else if (type == AccountType.Roth401k) {
                    HelpCheck("fiveYears", R.string.roth_five, R.string.help_roth, qualified) { qualified=it; dirty=true }
                    Label(ctx.getString(if (effective.configured) R.string.tax_qualified else R.string.roth_unconfirmed),13,p.text,lines=4)
                } else if (type == AccountType.Roth) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Label(ctx.getString(R.string.tax_qualified),13,p.text,Modifier.weight(1f),lines=2)
                        HelpIcon("roth", R.string.account_roth, R.string.help_roth_ira)
                    }
                }
                if (!type.taxFree) {
                    if (ny && type.is401k) HelpCheck("periodic",R.string.ny_periodic,R.string.help_ny_periodic,periodic) {
                        periodic=it; dirty=true
                    }
                    if (nj) {
                        AccountField("njBasis",R.string.nj_basis,basis,R.string.help_nj_basis) { basis=it; dirty=true }
                    }
                    if (caEarly) HelpCheck("caException",R.string.ca_exception,R.string.help_ca_exception,caException) {
                        caException=it; dirty=true
                    }
                    if (invalidLocal) Text(ctx.getString(R.string.invalid_local),color=MaterialTheme.colorScheme.error)
                }
                Label(ctx.getString(type.noteId),12,p.secondary,lines=8)
                if (preview != null && !type.taxFree && !invalid) {
                    val ira = type.preTaxRetirement
                    TaxPair(if (ira) R.string.tax_income_due else R.string.tax_st,preview.ordinaryTax)
                    TaxPair(if (ira) R.string.tax_extra else R.string.tax_lt,if (ira) preview.additionalTax else preview.capitalTax)
                    ResidentBreakdown(effective, preview, year)
                    Rule()
                    TaxPair(R.string.tax_estimate,preview.total)
                    preview.combined?.let { CombinedBreakdown(it,year) }
                    if (ira && preview.withdrawal < requireNotNull(draft.withdrawal)) Label(ctx.getString(R.string.tax_cap),12,p.secondary,lines=3)
                }
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (error != 0) Text(ctx.getString(error),color=MaterialTheme.colorScheme.error)
                TextButton(onClick=::save,enabled=!saving,modifier=Modifier.testTag("saveAccount")) { Text(ctx.getString(R.string.account_save)) }
            }
        },
        dismissButton = { TextButton(onClick=::dismiss) { Text(ctx.getString(R.string.action_cancel)) } })
    if (confirm) AlertDialog(onDismissRequest={ confirm=false },properties=secure,
        title={ Text(ctx.getString(R.string.account_discard)) },
        confirmButton={ TextButton(onClick=close) { Text(ctx.getString(R.string.lot_discard_confirm)) } },
        dismissButton={ TextButton(onClick={ confirm=false }) { Text(ctx.getString(R.string.lot_discard_keep)) } })
}

@Composable
internal fun TaxPair(label: Int, amount: Double?) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Label(LocalContext.current.getString(label),13,p.secondary,Modifier.weight(1f),lines=2)
        Label(money(amount,"USD"),14,p.text,weight=FontWeight.SemiBold)
    }
}

internal val Residence.labelId get() = when (this) {
    Residence.FederalOnly -> R.string.state_none
    Residence.NewYork -> R.string.state_ny
    Residence.NewYorkCity -> R.string.state_nyc
    Residence.NewJersey -> R.string.state_nj
    Residence.California -> R.string.state_ca
    Residence.Florida -> R.string.state_fl
}

@Composable
internal fun HelpIcon(tag: String, title: Int, help: Int) {
    val ctx = LocalContext.current
    var visible by rememberSaveable(tag,help) { mutableStateOf(false) }
    IconButton(onClick={ visible=true }, modifier=Modifier.testTag("${tag}Info")) {
        Icon(Icons.Outlined.Info, ctx.getString(R.string.field_help, ctx.getString(title)),
            tint=Color(LocalPalette.current.accent), modifier=Modifier.size(20.dp))
    }
    if (visible) AlertDialog(onDismissRequest={ visible=false },
        properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn),
        title={ Text(ctx.getString(title)) },
        text={ Text(ctx.getString(help), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton={ TextButton(onClick={ visible=false }, modifier=Modifier.testTag("closeHelp")) {
            Text(ctx.getString(R.string.action_done))
        } })
}

@Composable
internal fun HelpCheck(tag: String, title: Int, help: Int, checked: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked,change,modifier=Modifier.testTag(tag))
        Label(LocalContext.current.getString(title),13,LocalPalette.current.text,Modifier.weight(1f),lines=4)
        HelpIcon(tag,title,help)
    }
}

@Composable
internal fun ResidencePicker(residence: Residence, tag: String, title: Int, change: (Residence) -> Unit) {
    val ctx = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    Row(verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick={ expanded=true }, shape=RoundedCornerShape(10.dp),
                modifier=Modifier.fillMaxWidth().testTag(tag)) {
                Column(Modifier.weight(1f)) {
                    Label(ctx.getString(title),12,LocalPalette.current.secondary)
                    Label(ctx.getString(residence.labelId),14,LocalPalette.current.text,lines=3)
                }
                Icon(Icons.Default.ArrowDropDown,null)
            }
            DropdownMenu(expanded=expanded,onDismissRequest={ expanded=false }) {
                Residence.entries.forEach { option ->
                    DropdownMenuItem(text={ Text(ctx.getString(option.labelId)) },
                        modifier=Modifier.testTag("${tag}_${option.name}"),
                        onClick={ expanded=false; change(option) })
                }
            }
        }
        HelpIcon(tag, title, R.string.help_residence)
    }
}

@Composable
internal fun ResidentBreakdown(account: InvestmentAccount, estimate: TaxEstimate, year: Int) {
    if (account.residence == Residence.FederalOnly) return
    if (account.type.preTaxRetirement && estimate.exclusionChange != 0.0)
        TaxPair(R.string.exclusion_change,estimate.exclusionChange)
    TaxPair(R.string.tax_state,estimate.stateTax)
    if (account.residence == Residence.NewYorkCity) TaxPair(R.string.tax_city,estimate.cityTax)
    if (year == 2027) Label(LocalContext.current.getString(R.string.state_projection),12,LocalPalette.current.secondary,lines=4)
}

@Composable
internal fun CombinedBreakdown(summary: CombinedTax, year: Int) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    Rule()
    Label(ctx.getString(R.string.combined_title,year,summary.accounts),14,p.text,
        Modifier.testTag("combinedTax"),weight=FontWeight.SemiBold,lines=2)
    TaxPair(R.string.combined_withdrawal,summary.withdrawal)
    TaxPair(R.string.net_short,summary.short)
    TaxPair(R.string.net_long,summary.long)
    TaxPair(R.string.household_federal,summary.federal)
    TaxPair(R.string.tax_state,summary.state)
    TaxPair(R.string.tax_city,summary.city)
    TaxPair(R.string.combined_tax,summary.total)
    summary.exclusions.forEach { (person,used) ->
        TaxPair(if (person == Taxpayer.Spouse) R.string.spouse_used else R.string.self_used,used)
        if (summary.exclusions.size > 1) TaxPair(if (person == Taxpayer.Spouse) R.string.spouse_remaining else R.string.self_remaining,
            (20000.0-used).coerceAtLeast(0.0))
    }
    summary.limit?.let { limit ->
        TaxPair(R.string.combined_limit,limit)
        TaxPair(R.string.combined_used,summary.used)
        TaxPair(R.string.combined_left,(limit-summary.used).coerceAtLeast(0.0))
    }
    if (summary.partial) Label(ctx.getString(R.string.combined_partial),12,p.secondary,lines=5)
}
