package info.zhuoyin.marketviewer

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
    AccountType.Roth -> R.string.account_roth
}

internal val AccountType.noteId get() = when (this) {
    AccountType.Taxable -> R.string.tax_agi_note
    AccountType.IRA, AccountType.Traditional401k -> R.string.tax_ira_note
    AccountType.Roth -> R.string.tax_roth_note
}

@Composable
private fun AccountField(tag: String, title: Int, value: String, change: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = change, singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag(tag), label = { Text(LocalContext.current.getString(title)) },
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
internal fun AccountEditor(store: MarketStore, book: AccountBook, creating: Boolean, rows: List<Holding>,
                           year: Int, close: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val old = remember { book.active.takeUnless { creating } }
    val id = old?.id ?: rememberSaveable { UUID.randomUUID().toString() }
    var name by rememberSaveable { mutableStateOf(old?.title(ctx).orEmpty()) }
    var type by rememberSaveable { mutableStateOf(old?.type ?: AccountType.Taxable) }
    var joint by rememberSaveable { mutableStateOf(old?.joint ?: false) }
    var agi by rememberSaveable { mutableStateOf(old?.agi?.let(::decimal).orEmpty()) }
    var age by rememberSaveable { mutableStateOf(old?.age?.let(::decimal).orEmpty()) }
    var income by rememberSaveable { mutableStateOf(old?.taxableIncome?.let(::decimal).orEmpty()) }
    var withdrawal by rememberSaveable { mutableStateOf(old?.withdrawal?.let(::decimal).orEmpty()) }
    var exception by rememberSaveable { mutableStateOf(old?.earlyException ?: false) }
    var dirty by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableIntStateOf(0) }
    val fields = InvestmentAccount(id,name.trim(),type)
    val draft = when (type) {
        AccountType.Taxable -> fields.copy(joint=joint,agi=amount(agi))
        AccountType.IRA, AccountType.Traditional401k -> fields.copy(joint=joint,age=amount(age)?.takeIf { it <= 120 },
            withdrawal=amount(withdrawal),taxableIncome=amount(income),earlyException=exception)
        AccountType.Roth -> fields
    }
    val invalid = when (type) {
        AccountType.Taxable -> agi.isNotBlank() && draft.agi == null
        AccountType.IRA, AccountType.Traditional401k -> age.isNotBlank() && draft.age == null || income.isNotBlank() && draft.taxableIncome == null ||
            withdrawal.isNotBlank() && draft.withdrawal == null
        AccountType.Roth -> false
    }
    val preview = remember(rows,draft,year) { if (creating) null else estimateTax(draft,rows,year) }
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
                AccountField("accountName",R.string.account_name,name) { name=it.take(32); dirty=true }
                if (creating) {
                    for (options in AccountType.entries.chunked(2)) {
                        ChoiceRow(options.map { it.labelId }, options.indexOf(type)) {
                            type = options[it]
                            dirty = true
                        }
                    }
                } else Label(ctx.getString(type.labelId),14,p.text,weight=FontWeight.Bold)
                if (type != AccountType.Roth) {
                    Label(ctx.getString(R.string.tax_filing,year),12,p.secondary)
                    ChoiceRow(listOf(R.string.tax_single,R.string.tax_joint),if (joint) 1 else 0) { joint=it==1; dirty=true }
                }
                if (type == AccountType.Taxable) {
                    AccountField("accountAGI",R.string.tax_agi,agi) { agi=it; dirty=true }
                } else if (type.preTaxRetirement) {
                    AccountField("iraAge",R.string.tax_age,age) { age=it; dirty=true }
                    AccountField("iraAmount",R.string.tax_amount,withdrawal) { withdrawal=it; dirty=true }
                    AccountField("iraIncome",R.string.tax_income,income) { income=it; dirty=true }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(exception,{ exception=it; dirty=true })
                        Label(ctx.getString(R.string.tax_exception),13,p.text,lines=3)
                    }
                }
                Label(ctx.getString(type.noteId),12,p.secondary,lines=8)
                if (preview != null && type != AccountType.Roth) {
                    val ira = type.preTaxRetirement
                    TaxPair(if (ira) R.string.tax_income_due else R.string.tax_st,preview.ordinaryTax)
                    TaxPair(if (ira) R.string.tax_extra else R.string.tax_lt,if (ira) preview.additionalTax else preview.capitalTax)
                    Rule()
                    TaxPair(R.string.tax_estimate,preview.total)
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
private fun TaxPair(label: Int, amount: Double) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Label(LocalContext.current.getString(label),13,p.secondary,Modifier.weight(1f),lines=2)
        Label(money(amount,"USD"),14,p.text,weight=FontWeight.SemiBold)
    }
}
