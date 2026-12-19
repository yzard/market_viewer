package info.zhuoyin.marketviewer

import kotlinx.serialization.Serializable

const val DEFAULT_ACCOUNT = "default"

enum class Residence { FederalOnly, NewYork, NewYorkCity, NewJersey, Florida, California;
    val hasIncomeTax get() = this != FederalOnly && this != Florida
}

enum class AccountType { Taxable, IRA, Roth, Traditional401k, Roth401k;

    val taxFree get() = this == Roth || this == Roth401k
    val is401k get() = this == Traditional401k || this == Roth401k

    val preTaxRetirement get() = this == IRA || this == Traditional401k
}

enum class Taxpayer { Self, Spouse, Separate }

@Serializable
data class PensionSettings(
    val taxpayer: Taxpayer = Taxpayer.Self,
    val externalYear: Int? = null,
    val prior: Double = 0.0,
    val periodic: Boolean = false,
    val njBasis: Double = 0.0,
    val njEligible: Boolean = false,
    val njOther: Double = 0.0,
    val caException: Boolean = false,
)

@Serializable
data class InvestmentAccount(
    val id: String,
    val name: String,
    val type: AccountType,
    val joint: Boolean = false,
    val agi: Double? = null,
    val age: Double? = null,
    val withdrawal: Double? = null,
    val taxableIncome: Double? = null,
    val earlyException: Boolean = false,
    val residence: Residence = Residence.FederalOnly,
    val residentIncome: Double? = null,
    val fiveYearsMet: Boolean = false,
    val pension: PensionSettings = PensionSettings(),
) {
    internal fun sameTaxpayer(other: InvestmentAccount) =
        type.preTaxRetirement && other.type.preTaxRetirement &&
            (id == other.id || pension.taxpayer != Taxpayer.Separate && pension.taxpayer == other.pension.taxpayer)

    internal fun withTaxInputs(source: InvestmentAccount) = copy(
        joint=source.joint, taxableIncome=source.taxableIncome, residence=source.residence,
        residentIncome=source.residentIncome, pension=pension.copy(
            prior=source.pension.prior, externalYear=source.pension.externalYear,
            njEligible=source.pension.njEligible, njOther=source.pension.njOther))

    internal fun sameTaxInputs(source: InvestmentAccount): Boolean =
        copy(pension=pension.copy(externalYear=source.pension.externalYear)) == withTaxInputs(source)

    internal fun forYear(year: Int): InvestmentAccount {
        if (pension.externalYear == null || pension.externalYear == year) return this
        return copy(pension=pension.copy(prior=0.0, njOther=0.0, externalYear=year))
    }

    val configured get() = when (type) {
        AccountType.Taxable -> agi != null
        AccountType.IRA, AccountType.Traditional401k -> age != null && withdrawal != null && taxableIncome != null
        AccountType.Roth -> true
        AccountType.Roth401k -> fiveYearsMet && (age ?: 0.0) >= 59.5
    }
}

// The unnamed default is localized at display time. Old lots already belong to it.
@Serializable
data class AccountBook(
    val selected: String = DEFAULT_ACCOUNT,
    val entries: List<InvestmentAccount> = listOf(InvestmentAccount(DEFAULT_ACCOUNT, "", AccountType.Taxable)),
) {
    val active get() = entries.first { it.id == selected }
    fun save(account: InvestmentAccount): AccountBook? {
        if (account.name.isBlank() || account.id.isBlank()) return null
        if (entries.any { it.id != account.id && it.name.equals(account.name, ignoreCase = true) }) return null
        val index = entries.indexOfFirst { it.id == account.id }
        if (index >= 0 && entries[index].type != account.type) return null
        val next = if (index < 0) entries + account else entries.toMutableList().apply { set(index, account) }
        return AccountBook(account.id, next.map {
            if (account.sameTaxpayer(it)) it.withTaxInputs(account) else it
        })
    }
}
