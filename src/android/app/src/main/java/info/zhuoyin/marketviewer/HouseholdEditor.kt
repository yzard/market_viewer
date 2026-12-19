package info.zhuoyin.marketviewer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal val Taxpayer.labelId get() = when (this) {
    Taxpayer.Self -> R.string.tax_self
    Taxpayer.Spouse -> R.string.tax_spouse
    Taxpayer.Shared -> R.string.shared_owner
    Taxpayer.Separate -> R.string.tax_separate
}

private fun Double?.field() = this?.let(::decimal).orEmpty()

@Serializable
private data class PersonDraft(val birth: String, val age: String, val prior: String, val eligible: Boolean, val other: String) {
    constructor(person: PersonTax): this(person.birthDate.orEmpty(),person.withdrawalAge.field(),
        person.external.takeIf { it > 0 }.field(),person.njEligible,person.njOther.takeIf { it > 0 }.field())

    fun clearLocal() = copy(prior="",eligible=false,other="")
    fun parse(year: Int, place: Residence): PersonTax? {
        val date = birth.takeIf { it.isNotBlank() }?.let { parseIsoDate(it) ?: return null }
        if (date != null && (date.year !in year-120..year || date > LocalDate.now(eastern))) return null
        val planned = age.takeIf { it.isNotBlank() }?.let { amount(it)?.takeIf { value -> value <= 120 } ?: return null }
        val external = amount(prior.ifBlank { "0" }) ?: return null
        val njOther = amount(other.ifBlank { "0" }) ?: return null
        if (place != Residence.NewJersey && external > 20000) return null
        return PersonTax(date?.toString(),planned,external,eligible,njOther)
    }
}

@Serializable
private data class TaxDraft(
    val year: Int, val fixed: Boolean, val joint: Boolean, val agi: String, val residence: Residence,
    val income: String, val self: PersonDraft, val spouse: PersonDraft,
    val spousePlace: Residence?, val spouseIncome: String,
) {
    constructor(h: Household): this(h.year,h.fixedYear,h.joint,h.agi.field(),h.residence,h.stateIncome.field(),
        PersonDraft(h.self),PersonDraft(h.spouse),h.spouseResidence,h.spouseIncome.field())

    fun parse(): Household? {
        val gross = amount(agi) ?: return null
        val local = income.takeIf { it.isNotBlank() }?.let { amount(it) ?: return null }
        val second = spouseIncome.takeIf { it.isNotBlank() }?.let { amount(it) ?: return null }
        val firstPerson = self.parse(year,residence) ?: return null
        val secondPerson = spouse.parse(year,spousePlace ?: residence) ?: return null
        val result = Household(year,joint,gross,residence,local,firstPerson,secondPerson,spousePlace,second,fixed)
        if (result.split && (residence.hasIncomeTax && local == null || spousePlace?.hasIncomeTax == true && second == null)) return null
        val nj = listOf(Taxpayer.Self,Taxpayer.Spouse).filter { (it == Taxpayer.Self || joint) && result.location(it) == Residence.NewJersey }
        val baseline = if (result.split && Taxpayer.Spouse in nj) second else local
        if (nj.sumOf { result.person(it).let { person -> person.external + person.njOther } } > (baseline ?: gross)) return null
        return result
    }
}

private val draftSaver = Saver<TaxDraft,String>(
    save={ Json.encodeToString(TaxDraft.serializer(),it) },
    restore={ Json.decodeFromString(TaxDraft.serializer(),it) })

@Composable
private fun PersonFields(owner: Taxpayer, place: Residence, person: PersonDraft, update: (PersonDraft) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val tag = owner.name
    Rule()
    Label(ctx.getString(owner.labelId),16,p.text,weight=FontWeight.SemiBold)
    AccountField(tag+"Birth",R.string.birth_date,person.birth,R.string.birth_help) { update(person.copy(birth=it)) }
    AccountField(tag+"Age",R.string.person_age,person.age,R.string.person_age_help) { update(person.copy(age=it)) }
    val ny = place == Residence.NewYork || place == Residence.NewYorkCity
    if (ny || place == Residence.NewJersey) {
        AccountField(tag+"External",if (ny) R.string.ny_prior else R.string.nj_prior,person.prior,
            if (ny) R.string.help_ny_prior else R.string.help_nj_prior) { update(person.copy(prior=it)) }
    }
    if (place == Residence.NewJersey) {
        HelpCheck(tag+"Eligible",R.string.nj_eligible,R.string.help_nj_eligible,person.eligible) { update(person.copy(eligible=it)) }
        AccountField(tag+"Other",R.string.nj_other,person.other,R.string.help_nj_other) { update(person.copy(other=it)) }
    }
}

@Composable
private fun HouseholdFields(d: TaxDraft, current: Int, change: (TaxDraft) -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    Label(ctx.getString(R.string.tax_filing,d.year),14,p.text,weight=FontWeight.SemiBold)
    ChoiceRow(listOf(R.string.year_auto,R.string.year_26,R.string.year_27),if (d.fixed) d.year-2025 else 0) {
        val year = if (it == 0) current else 2025 + it
        val input = if (d.year == year) d else d.copy(self=d.self.clearLocal(),spouse=d.spouse.clearLocal())
        change(input.copy(year=year,fixed=it!=0))
    }
    ChoiceRow(listOf(R.string.tax_single,R.string.tax_joint),if (d.joint) 1 else 0) { change(d.copy(joint=it==1)) }
    AccountField("accountAGI",R.string.tax_agi,d.agi,R.string.help_agi) { change(d.copy(agi=it)) }
    ResidencePicker(d.residence,"residence",R.string.tax_residence) {
        if (it != d.residence) change(d.copy(residence=it,income="",self=d.self.clearLocal(),
            spouse=if (d.spousePlace == null) d.spouse.clearLocal() else d.spouse))
    }
    if (d.joint) HelpCheck("splitResidence",R.string.split_residence,R.string.help_split,d.spousePlace != null) {
        change(d.copy(spousePlace=if (it) d.residence else null,spouseIncome="",spouse=d.spouse.clearLocal()))
    }
    val split = d.joint && d.spousePlace != null
    if (split) {
        Label(ctx.getString(R.string.help_split),12,p.secondary,lines=8)
        ResidencePicker(requireNotNull(d.spousePlace),"spouseResidence",R.string.spouse_residence) {
            if (it != d.spousePlace) change(d.copy(spousePlace=it,spouseIncome="",spouse=d.spouse.clearLocal()))
        }
    }
    if (d.residence.hasIncomeTax) AccountField("residentIncome",if (split) R.string.self_income else R.string.state_income,
        d.income,R.string.help_state_income) { change(d.copy(income=it)) }
    if (split && d.spousePlace?.hasIncomeTax == true) AccountField("spouseIncome",R.string.spouse_income,
        d.spouseIncome,R.string.help_state_income) { change(d.copy(spouseIncome=it)) }
    PersonFields(Taxpayer.Self,d.residence,d.self) { change(d.copy(self=it)) }
    if (d.joint) PersonFields(Taxpayer.Spouse,d.spousePlace ?: d.residence,d.spouse) { change(d.copy(spouse=it)) }
}

@Composable
internal fun HouseholdEditor(store: MarketStore, book: AccountBook, year: Int, rows: Map<String,List<Holding>>, close: () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val current = LocalDate.now(displayClock().withZone(eastern)).year
    val initial = remember { TaxDraft(book.profile(year)) }
    var draft by rememberSaveable(stateSaver=draftSaver) { mutableStateOf(initial) }
    var discard by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableIntStateOf(0) }
    val estimate = remember(draft,rows,book) {
        val profile = draft.parse() ?: return@remember null
        val included = book.entries.firstOrNull { account ->
            !account.type.taxFree && account.pension.taxpayer != Taxpayer.Separate &&
                (profile.joint || account.pension.taxpayer == Taxpayer.Self) &&
                profile.applyTo(account).configured && rows[account.id].orEmpty().any { it.currency == "USD" && it.mark.mark != null }
        } ?: return@remember null
        book.copy(household=profile,selected=included.id).portfolioTax(rows,profile.year)?.combined
    }
    val secure = DialogProperties(securePolicy=SecureFlagPolicy.SecureOn)
    fun dismiss() { if (!saving) { if (draft == initial) close() else discard=true } }
    fun save() {
        val profile = draft.parse()
        if (profile == null) { error=R.string.household_invalid; return }
        saving=true
        scope.launch {
            try { store.saveHousehold(profile); close() }
            catch (_: IOException) { error=R.string.account_error }
            finally { saving=false }
        }
    }
    AlertDialog(onDismissRequest=::dismiss,properties=secure,containerColor=Color(p.surface),
        title={ Text(ctx.getString(R.string.household_settings)) },
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Label(ctx.getString(R.string.family_note),13,p.secondary,lines=6)
                if (book.household == null && book.entries.any { it.agi != null || it.taxableIncome != null }) {
                    Label(ctx.getString(R.string.migration_note),13,p.accent,lines=8)
                    for (a in book.entries.filter { it.agi != null || it.taxableIncome != null }) {
                        Label(a.title(ctx)+" · "+ctx.getString(if (a.joint) R.string.tax_joint else R.string.tax_single)+
                            " · "+ctx.getString(a.residence.labelId),13,p.text,lines=4)
                        TaxPair(if (a.agi != null) R.string.tax_agi else R.string.tax_income, a.agi ?: requireNotNull(a.taxableIncome))
                        a.residentIncome?.let { TaxPair(R.string.state_income,it) }
                        if (a.pension.prior > 0) TaxPair(if (a.residence==Residence.NewJersey) R.string.nj_prior else R.string.ny_prior,a.pension.prior)
                    }
                }
                HouseholdFields(draft,current) { draft=it; error=0 }
                if (!draft.joint && book.entries.any { !it.type.taxFree && it.pension.taxpayer in setOf(Taxpayer.Spouse,Taxpayer.Shared) })
                    Label(ctx.getString(R.string.outside_filing),13,p.accent,lines=5)
                if (estimate != null) CombinedBreakdown(estimate,draft.year)
            }
        },
        confirmButton={ Column {
            if (error != 0) Text(ctx.getString(error),color=MaterialTheme.colorScheme.error)
            TextButton(onClick=::save,enabled=!saving,modifier=Modifier.testTag("saveHousehold")) { Text(ctx.getString(R.string.account_save)) }
        } },
        dismissButton={ TextButton(onClick=::dismiss) { Text(ctx.getString(R.string.action_cancel)) } })
    if (discard) AlertDialog(onDismissRequest={ discard=false },properties=secure,
        title={ Text(ctx.getString(R.string.tax_discard)) },
        confirmButton={ TextButton(onClick=close) { Text(ctx.getString(R.string.lot_discard_confirm)) } },
        dismissButton={ TextButton(onClick={ discard=false }) { Text(ctx.getString(R.string.lot_discard_keep)) } })
}
