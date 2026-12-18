package info.zhuoyin.marketviewer

import kotlinx.serialization.Serializable

const val DEFAULT_ACCOUNT = "default"

enum class AccountType { Taxable, IRA, Roth, Traditional401k;

    val preTaxRetirement get() = this == IRA || this == Traditional401k
}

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
) {
    val configured get() = when (type) {
        AccountType.Taxable -> agi != null
        AccountType.IRA, AccountType.Traditional401k -> age != null && withdrawal != null && taxableIncome != null
        AccountType.Roth -> true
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
        return AccountBook(account.id, next)
    }
}
