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
private fun AccountField(tag: String, title: Int, value: String, help: Int?, change: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = change, singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag(tag), label = { Text(LocalContext.current.getString(title)) },
        trailingIcon = if (help == null) null else { { HelpIcon(tag, title, help) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (tag == "accountName") KeyboardType.Text else KeyboardType.Decimal))
}

@Composable
private fun ChoiceRow(labels: List<Int>, selected: Int, choose: (Int) -> Unit) {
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

private fun amount(input: String) = input.trim().toBigDecimalOrNull()?.takeIf {
    it.signum() >= 0 && it.scale() in 0..2 && it.toDouble() <= 999_999_999_999.99
}?.toDouble()

@Composable
internal fun AccountEditor(store: MarketStore, book: AccountBook, creating: Boolean, rowsByAccount: Map<String,List<Holding>>,
                           year: Int, close: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val old = remember { book.active.takeUnless { creating }?.forYear(year) }
    val id = old?.id ?: rememberSaveable { UUID.randomUUID().toString() }
    var name by rememberSaveable { mutableStateOf(old?.title(ctx).orEmpty()) }
    var type by rememberSaveable { mutableStateOf(old?.type ?: AccountType.Taxable) }
    var joint by rememberSaveable { mutableStateOf(old?.joint ?: false) }
    var agi by rememberSaveable { mutableStateOf(old?.agi?.let(::decimal).orEmpty()) }
    var iraAge by rememberSaveable { mutableStateOf(old?.age?.let(::decimal).orEmpty()) }
    var planAge by rememberSaveable { mutableStateOf(old?.age?.let(::decimal) ?: "59.5") }
    val age = if (type.is401k) planAge else iraAge
    var residence by rememberSaveable { mutableStateOf(old?.residence ?: Residence.FederalOnly) }
    var residentIncome by rememberSaveable { mutableStateOf(old?.residentIncome?.let(::decimal).orEmpty()) }
    var prior by rememberSaveable { mutableStateOf(old?.pension?.prior?.takeIf { it > 0 }?.let(::decimal).orEmpty()) }
    var basis by rememberSaveable { mutableStateOf(old?.pension?.njBasis?.takeIf { it > 0 }?.let(::decimal).orEmpty()) }
    var other by rememberSaveable { mutableStateOf(old?.pension?.njOther?.takeIf { it > 0 }?.let(::decimal).orEmpty()) }
    var periodic by rememberSaveable { mutableStateOf(old?.pension?.periodic ?: false) }
    var njEligible by rememberSaveable { mutableStateOf(old?.pension?.njEligible ?: false) }
    var caException by rememberSaveable { mutableStateOf(old?.pension?.caException ?: false) }
    var qualified by rememberSaveable { mutableStateOf(old?.fiveYearsMet ?: false) }
    var income by rememberSaveable { mutableStateOf(old?.taxableIncome?.let(::decimal).orEmpty()) }
    var withdrawal by rememberSaveable { mutableStateOf(old?.withdrawal?.let(::decimal).orEmpty()) }
    var exception by rememberSaveable { mutableStateOf(old?.earlyException ?: false) }
    var dirty by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableIntStateOf(0) }
    var taxpayer by rememberSaveable { mutableStateOf(old?.pension?.taxpayer ?: Taxpayer.Self) }
    var confirmShared by rememberSaveable { mutableStateOf(false) }
    fun selectTaxpayer(owner: Taxpayer) {
        if (taxpayer != owner) {
            prior = ""
            other = ""
            njEligible = false
        }
        taxpayer = owner
        val peers = book.entries.filter { it.type.preTaxRetirement && it.id != id &&
            owner != Taxpayer.Separate && it.pension.taxpayer == owner }
        val source = (peers.firstOrNull { it.configured } ?: peers.firstOrNull())?.forYear(year) ?: return
        joint = source.joint
        income = source.taxableIncome?.let(::decimal).orEmpty()
        residence = source.residence
        residentIncome = source.residentIncome?.let(::decimal).orEmpty()
        prior = source.pension.prior.takeIf { it > 0 }?.let(::decimal).orEmpty()
        other = source.pension.njOther.takeIf { it > 0 }?.let(::decimal).orEmpty()
        njEligible = source.pension.njEligible
        if (old?.residence != source.residence) {
            periodic = false
            basis = ""
            caException = false
        }
    }
    val retirement = type.preTaxRetirement
    val ny = retirement && (residence == Residence.NewYork || residence == Residence.NewYorkCity)
    val nj = retirement && residence == Residence.NewJersey
    val caEarly = retirement && residence == Residence.California && (amount(age) ?: 0.0) < 59.5
    val fields = InvestmentAccount(id,name.trim(),type,
        residence=if (type.taxFree) Residence.FederalOnly else residence,
        residentIncome=amount(residentIncome).takeIf { !type.taxFree && residence.hasIncomeTax })
    val pension = PensionSettings(
        taxpayer=taxpayer, externalYear=year,
        prior=if (ny || nj) amount(prior) ?: 0.0 else 0.0,
        periodic=ny && type.is401k && periodic,
        njBasis=if (nj) amount(basis) ?: 0.0 else 0.0,
        njEligible=nj && njEligible,
        njOther=if (nj) amount(other) ?: 0.0 else 0.0,
        caException=caEarly && caException
    )
    val draft = when (type) {
        AccountType.Taxable -> fields.copy(joint=joint,agi=amount(agi))
        AccountType.IRA, AccountType.Traditional401k -> fields.copy(joint=joint,pension=pension,age=amount(age)?.takeIf { it <= 120 },
            withdrawal=amount(withdrawal),taxableIncome=amount(income),earlyException=exception && (amount(age) ?: 0.0) < 59.5)
        AccountType.Roth401k -> fields.copy(age=amount(planAge)?.takeIf { it <= 120 },fiveYearsMet=qualified)
        AccountType.Roth -> fields
    }
    val invalidLocal = !type.taxFree && residence.hasIncomeTax && residentIncome.isNotBlank() && draft.residentIncome == null ||
        (ny || nj) && prior.isNotBlank() && amount(prior) == null ||
        ny && pension.prior > 20000 ||
        nj && (basis.isNotBlank() && amount(basis) == null || other.isNotBlank() && amount(other) == null ||
            pension.njBasis > (draft.withdrawal ?: 0.0) ||
            pension.prior + pension.njOther > (draft.residentIncome ?: Double.MAX_VALUE))
    val invalid = invalidLocal || when (type) {
        AccountType.Taxable -> agi.isNotBlank() && draft.agi == null
        AccountType.IRA, AccountType.Traditional401k -> (type.is401k || age.isNotBlank()) && draft.age == null || income.isNotBlank() && draft.taxableIncome == null ||
            withdrawal.isNotBlank() && draft.withdrawal == null
        AccountType.Roth401k -> draft.age == null
        AccountType.Roth -> false
    }
    val linked = book.entries.filter { it.id != id && it.sameTaxpayer(draft) }
    val sharedChanges = linked.any { !it.forYear(year).sameTaxInputs(draft) }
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
        if (sharedChanges && !confirmShared) {
            confirmShared = true
            return
        }
        confirmShared = false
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
                            if (!type.preTaxRetirement && options[it].preTaxRetirement) selectTaxpayer(taxpayer)
                            type = options[it]
                            dirty = true
                        }
                    }
                } else Label(ctx.getString(type.labelId),14,p.text,weight=FontWeight.Bold)
                if (retirement) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Label(ctx.getString(R.string.tax_owner),13,p.text,Modifier.weight(1f))
                        HelpIcon("taxOwner",R.string.tax_owner,R.string.help_owner)
                    }
                    ChoiceRow(listOf(R.string.tax_self,R.string.tax_spouse,R.string.tax_separate),taxpayer.ordinal) {
                        if (taxpayer.ordinal != it) {
                            selectTaxpayer(Taxpayer.entries[it])
                            dirty=true
                        }
                    }
                    if (linked.isNotEmpty()) Label(ctx.getString(R.string.shared_accounts,linked.joinToString { it.title(ctx) }),
                        12,p.secondary,lines=5)
                }
                if (!type.taxFree) {
                    Label(ctx.getString(R.string.tax_filing,year),12,p.secondary)
                    ChoiceRow(listOf(R.string.tax_single,R.string.tax_joint),if (joint) 1 else 0) { joint=it==1; dirty=true }
                }
                if (type == AccountType.Taxable) {
                    AccountField("accountAGI",R.string.tax_agi,agi,R.string.help_agi) { agi=it; dirty=true }
                }
                if (type.is401k || type == AccountType.IRA) {
                    AccountField("iraAge",R.string.tax_age,age,
                        if (type == AccountType.Roth401k) R.string.help_roth else R.string.help_age) {
                        if (type.is401k) planAge=it else iraAge=it
                        dirty=true
                    }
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
                    AccountField("iraIncome",R.string.tax_income,income,R.string.help_income) { income=it; dirty=true }
                    if ((draft.age ?: 0.0) < 59.5) HelpCheck("exception", R.string.tax_exception,
                        if (type.is401k) R.string.help_exception else R.string.help_ira_exception, exception) {
                        exception=it; dirty=true
                    }
                } else if (type == AccountType.Roth401k) {
                    HelpCheck("fiveYears", R.string.roth_five, R.string.help_roth, qualified) { qualified=it; dirty=true }
                    Label(ctx.getString(if (draft.configured) R.string.tax_qualified else R.string.roth_unconfirmed),13,p.text,lines=4)
                } else if (type == AccountType.Roth) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Label(ctx.getString(R.string.tax_qualified),13,p.text,Modifier.weight(1f),lines=2)
                        HelpIcon("roth", R.string.account_roth, R.string.help_roth_ira)
                    }
                }
                if (!type.taxFree) {
                    ResidencePicker(residence) {
                        if (residence != it) {
                            residentIncome=""; prior=""; basis=""; other=""
                            periodic=false; njEligible=false; caException=false
                        }
                        residence=it
                        dirty=true
                    }
                    if (residence.hasIncomeTax) {
                        AccountField("residentIncome",if (retirement) R.string.pension_income else R.string.state_income,
                            residentIncome,if (retirement) R.string.help_pension_income else R.string.help_state_income) {
                            residentIncome=it; dirty=true
                        }
                    }
                    if (ny && type.is401k) HelpCheck("periodic",R.string.ny_periodic,R.string.help_ny_periodic,periodic) {
                        periodic=it; dirty=true
                    }
                    if (ny || nj) {
                        AccountField("priorPension",if (ny) R.string.ny_prior else R.string.nj_prior,prior,
                            if (ny) R.string.help_ny_prior else R.string.help_nj_prior) { prior=it; dirty=true }
                    }
                    if (nj) {
                        if ((draft.age ?: 0.0) < 62) HelpCheck("njEligible",R.string.nj_eligible,R.string.help_nj_eligible,njEligible) {
                            njEligible=it; dirty=true
                        }
                        AccountField("njBasis",R.string.nj_basis,basis,R.string.help_nj_basis) { basis=it; dirty=true }
                        AccountField("njOther",R.string.nj_other,other,R.string.help_nj_other) { other=it; dirty=true }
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
                    ResidentBreakdown(draft, preview, year)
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
    if (confirmShared) AlertDialog(onDismissRequest={ confirmShared=false },properties=secure,
        title={ Text(ctx.getString(R.string.shared_confirm)) },
        text={ Text(ctx.getString(R.string.shared_warning,linked.joinToString { it.title(ctx) }),
            Modifier.verticalScroll(rememberScrollState())) },
        confirmButton={ TextButton(onClick=::save,modifier=Modifier.testTag("saveShared")) { Text(ctx.getString(R.string.account_save)) } },
        dismissButton={ TextButton(onClick={ confirmShared=false }) { Text(ctx.getString(R.string.action_cancel)) } })
    if (confirm) AlertDialog(onDismissRequest={ confirm=false },properties=secure,
        title={ Text(ctx.getString(R.string.account_discard)) },
        confirmButton={ TextButton(onClick=close) { Text(ctx.getString(R.string.lot_discard_confirm)) } },
        dismissButton={ TextButton(onClick={ confirm=false }) { Text(ctx.getString(R.string.lot_discard_keep)) } })
}

@Composable
internal fun TaxPair(label: Int, amount: Double) {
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
private fun HelpIcon(tag: String, title: Int, help: Int) {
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
private fun HelpCheck(tag: String, title: Int, help: Int, checked: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked,change,modifier=Modifier.testTag(tag))
        Label(LocalContext.current.getString(title),13,LocalPalette.current.text,Modifier.weight(1f),lines=4)
        HelpIcon(tag,title,help)
    }
}

@Composable
private fun ResidencePicker(residence: Residence, change: (Residence) -> Unit) {
    val ctx = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    Row(verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick={ expanded=true }, shape=RoundedCornerShape(10.dp),
                modifier=Modifier.fillMaxWidth().testTag("residence")) {
                Column(Modifier.weight(1f)) {
                    Label(ctx.getString(R.string.tax_residence),12,LocalPalette.current.secondary)
                    Label(ctx.getString(residence.labelId),14,LocalPalette.current.text,lines=3)
                }
                Icon(Icons.Default.ArrowDropDown,null)
            }
            DropdownMenu(expanded=expanded,onDismissRequest={ expanded=false }) {
                Residence.entries.forEach { option ->
                    DropdownMenuItem(text={ Text(ctx.getString(option.labelId)) },
                        modifier=Modifier.testTag("residence_${option.name}"),
                        onClick={ expanded=false; change(option) })
                }
            }
        }
        HelpIcon("residence", R.string.tax_residence, R.string.help_residence)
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
    TaxPair(R.string.combined_tax,summary.total)
    summary.limit?.let { limit ->
        TaxPair(R.string.combined_limit,limit)
        TaxPair(R.string.combined_used,summary.used)
        TaxPair(R.string.combined_left,(limit-summary.used).coerceAtLeast(0.0))
    }
    if (summary.partial) Label(ctx.getString(R.string.combined_partial),12,p.secondary,lines=5)
}
