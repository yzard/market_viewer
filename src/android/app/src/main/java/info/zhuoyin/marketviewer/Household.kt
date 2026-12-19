package info.zhuoyin.marketviewer

import kotlinx.serialization.Serializable

@Serializable
data class PersonTax(
    val birthDate: String? = null,
    val withdrawalAge: Double? = null,
    val external: Double = 0.0,
    val njEligible: Boolean = false,
    val njOther: Double = 0.0,
) {
    fun age(year: Int): Double? = withdrawalAge ?: birthDate?.let(::parseIsoDate)?.let { (year-it.year).toDouble() }
}

@Serializable
data class Household(
    val year: Int,
    val joint: Boolean,
    val agi: Double?,
    val residence: Residence,
    val stateIncome: Double?,
    val self: PersonTax,
    val spouse: PersonTax,
    val spouseResidence: Residence? = null,
    val spouseIncome: Double? = null,
    val fixedYear: Boolean = false,
) {
    val split get() = joint && spouseResidence != null && spouseResidence != residence
    fun person(owner: Taxpayer) = if (owner == Taxpayer.Spouse) spouse else self
    fun location(owner: Taxpayer) = if (split && owner == Taxpayer.Spouse) requireNotNull(spouseResidence) else residence

    fun inYear(target: Int): Household {
        if (year == target) return this
        fun reset(person: PersonTax) = person.copy(external=0.0,njOther=0.0)
        return copy(year=target,self=reset(self),spouse=reset(spouse))
    }

    fun applyTo(account: InvestmentAccount): InvestmentAccount {
        val owner = account.pension.taxpayer
        if (owner == Taxpayer.Separate) return account.forYear(year)
        val person = person(owner)
        val shared = owner == Taxpayer.Shared && split
        val local = if (shared) listOf(residence,requireNotNull(spouseResidence))
            .firstOrNull { it == Residence.NewYorkCity } ?: if (residence.hasIncomeTax) residence else requireNotNull(spouseResidence)
            else location(owner)
        val taxable = agi?.let { (it - basicDeduction(year,joint)).coerceAtLeast(0.0) }
        return account.copy(joint=joint,agi=agi,taxableIncome=taxable,residence=local,
            residentIncome=if (split && owner == Taxpayer.Spouse) spouseIncome else stateIncome,
            age=account.age ?: person.age(year) ?: if (account.type.is401k) 59.5 else null,
            pension=account.pension.copy(prior=person.external,externalYear=year,
                njEligible=person.njEligible,njOther=person.njOther))
    }
}

internal fun AccountBook.taxYear(currentYear: Int) = household?.takeIf { it.fixedYear }?.year ?: currentYear

// Never rewrite the stored account on read. Build 13's taxable income is already after deductions.
internal fun AccountBook.profile(year: Int): Household {
    household?.let { return it.inYear(year) }
    val inputs = entries.filter { !it.type.taxFree && it.pension.taxpayer != Taxpayer.Separate }
    val sale = inputs.firstOrNull { it.type == AccountType.Taxable && it.agi != null }
    val plan = inputs.firstOrNull { it.type.preTaxRetirement && it.taxableIncome != null }
    val source = sale ?: plan ?: inputs.firstOrNull { it.residence != Residence.FederalOnly } ?: active
    val gross = sale?.agi ?: plan?.taxableIncome?.let { if (it == 0.0) 0.0 else it + basicDeduction(year,source.joint) }
    fun person(owner: Taxpayer): PersonTax {
        val plans = inputs.filter { it.type.preTaxRetirement && it.pension.taxpayer == owner }
        val settings = plans.map { it.forYear(year).pension }.maxByOrNull { it.prior + it.njOther }
        return PersonTax(withdrawalAge=plans.mapNotNull { it.age }.distinct().singleOrNull(),
            external=settings?.prior ?: 0.0, njEligible=plans.any { it.pension.njEligible },njOther=settings?.njOther ?: 0.0)
    }
    return Household(year,source.joint,gross,source.residence,source.residentIncome,
        person(Taxpayer.Self),person(Taxpayer.Spouse))
}

internal fun AccountBook.outsideFiling(year: Int) = household != null && !profile(year).joint &&
    active.pension.taxpayer in setOf(Taxpayer.Spouse,Taxpayer.Shared) && !active.type.taxFree

internal fun AccountBook.taxConflict(year: Int): Boolean {
    if (household != null || active.type.taxFree || active.pension.taxpayer == Taxpayer.Separate) return false
    val inputs = entries.filter { !it.type.taxFree && it.pension.taxpayer != Taxpayer.Separate &&
        (it.agi != null || it.taxableIncome != null || it.residence != Residence.FederalOnly || it.pension.prior > 0) }
    val profile = profile(year)
    return inputs.any { account ->
        val mapped = profile.applyTo(account)
        val original = account.forYear(year)
        account.joint != profile.joint || account.residence != profile.residence ||
            account.residentIncome != profile.stateIncome ||
            (account.type == AccountType.Taxable && account.agi != null && account.agi != mapped.agi) ||
            (account.type.preTaxRetirement && (account.taxableIncome != null && account.taxableIncome != mapped.taxableIncome ||
                original.pension.prior != mapped.pension.prior || original.pension.njOther != mapped.pension.njOther ||
                inputs.size > 1 && original.pension.externalYear == null && (original.pension.prior > 0 || original.pension.njOther > 0)))
    }
}
