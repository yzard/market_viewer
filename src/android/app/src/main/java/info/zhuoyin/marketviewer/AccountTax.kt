package info.zhuoyin.marketviewer

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import kotlin.math.min

// Federal ordinary income brackets and long-term capital gain thresholds.
// IRS Rev. Proc. 2025-32 and 2026-35. Do not silently reuse expired brackets.
private class TaxSchedule(val deduction: Int, val zeroLimit: Int, val middleLimit: Int, vararg val limits: Int) {
    private val rates = intArrayOf(10, 12, 22, 24, 32, 35, 37)
    fun ordinary(income: Double): Double {
        var start = 0.0
        var tax = 0.0
        for (i in rates.indices) {
            val end = limits.getOrNull(i)?.toDouble() ?: income
            tax += (min(income, end) - start) * rates[i] / 100
            if (end >= income) break
            start = end
        }
        return tax
    }

    fun capital(income: Double) = (income - zeroLimit).coerceAtLeast(0.0) * .15 +
        (income - middleLimit).coerceAtLeast(0.0) * .05
}

private val schedules = mapOf(
    (2026 to false) to TaxSchedule(16100,49450,545500,12400,50400,105700,201775,256225,640600),
    (2026 to true) to TaxSchedule(32200,98900,613700,24800,100800,211400,403550,512450,768700),
    (2027 to false) to TaxSchedule(16600,51050,563200,12800,52025,109125,208325,264550,661375),
    (2027 to true) to TaxSchedule(33200,102100,633600,25600,104050,218250,416650,529100,793650),
)

internal fun Lot.longTerm(on: LocalDate): Boolean? {
    val purchase = parseIsoDate(date)?.takeUnless { it > on } ?: return null
    return on > purchase.plusYears(1)
}

internal data class TaxShare(val short: Double, val long: Double, val withdrawal: Double, val iraTax: Double,
                             val state: Double, val city: Double) {
    val total get() = short + long + iraTax + state + city
    operator fun plus(other: TaxShare) = TaxShare(short + other.short, long + other.long,
        withdrawal + other.withdrawal, iraTax + other.iraTax, state + other.state, city + other.city)
}

internal data class TaxEstimate(
    val shares: Map<String, TaxShare>,
    val ordinaryTax: Double,
    val capitalTax: Double,
    val additionalTax: Double,
    val withdrawal: Double,
    val stateTax: Double,
    val cityTax: Double,
    val exclusionChange: Double,
    val combined: CombinedTax?,
) {
    val total get() = ordinaryTax + capitalTax + additionalTax + stateTax + cityTax
    fun forLots(lots: List<Lot>): TaxShare? {
        var result = TaxShare(0.0,0.0,0.0,0.0,0.0,0.0)
        for (lot in lots) result += shares[lot.id] ?: return null
        return result
    }
}

internal fun Double.cents() = BigDecimal.valueOf(this).setScale(2, RoundingMode.HALF_UP).toDouble()

// Round cumulative shares to keep allocations and the displayed account total in sync.
private fun allocate(amount: Double, weights: Map<String, Double>): Map<String, Double> {
    val sum = weights.values.sum()
    if (sum <= 0 || amount == 0.0) return emptyMap()
    var running = 0.0
    var prior = 0.0
    return weights.mapValues { (_, weight) ->
        running += weight
        val next = (amount * (running / sum)).cents()
        (next - prior).cents().also { prior = next }
    }
}

internal fun estimateTax(account: InvestmentAccount, rows: List<Holding>, year: Int): TaxEstimate? {
    if (!account.configured) return null
    val eligible = rows.filter { it.currency == "USD" && it.mark.mark != null }
    if (eligible.isEmpty()) return null
    val lots = eligible.flatMap { it.lots }
    if (lots.any { it.accountId != account.id }) return null
    if (account.type.taxFree) {
        return TaxEstimate(lots.associate { it.id to TaxShare(0.0,0.0,0.0,0.0,0.0,0.0) },0.0,0.0,0.0,0.0,0.0,0.0,0.0,null)
    }
    val schedule = schedules[year to account.joint] ?: return null
    if (account.type.preTaxRetirement) {
        return retirementTax(account, listOf(account), mapOf(account.id to rows), year)
    }
    val short = mutableMapOf<String, Double>()
    val long = mutableMapOf<String, Double>()
    for (row in eligible) {
        for (lot in row.lots) {
            val bucket = if (lot.longTerm(row.date) ?: return null) long else short
            bucket[lot.id] = requireNotNull(row.mark.mark) * lot.shares - lot.totalCost
        }
    }
    val st = short.values.sum()
    val lt = long.values.sum()
    val netShort = (st + min(0.0,lt)).coerceAtLeast(0.0)
    val netLong = (lt + min(0.0,st)).coerceAtLeast(0.0)
    // Unused standard deduction shelters gains before the tax brackets apply.
    val base = requireNotNull(account.agi) - schedule.deduction
    val ordinary = (base + netShort).coerceAtLeast(0.0)
    val incomeTax = (schedule.ordinary(ordinary) - schedule.ordinary(base.coerceAtLeast(0.0))).cents()
    val capitalTax = (schedule.capital(base + netShort + netLong) - schedule.capital(ordinary)).cents()
    val stTax = allocate(incomeTax, short.filterValues { it > 0 })
    val ltTax = allocate(capitalTax, long.filterValues { it > 0 })
    val local = residentTax(account, netShort + netLong, year)
    val gains = (short + long).filterValues { it > 0 }
    val state = allocate(local.state, gains)
    val city = allocate(local.city, gains)
    val shares = lots.associate { lot ->
        val id = lot.id
        id to TaxShare(stTax[id] ?: 0.0, ltTax[id] ?: 0.0, 0.0, 0.0, state[id] ?: 0.0, city[id] ?: 0.0)
    }
    return TaxEstimate(shares, incomeTax, capitalTax, 0.0, 0.0, local.state, local.city, 0.0, null)
}

internal data class CombinedTax(
    val accounts: Int, val withdrawal: Double, val total: Double,
    val limit: Double?, val used: Double, val partial: Boolean,
)

internal fun AccountBook.taxConflict(year: Int): Boolean {
    val plan = active.forYear(year)
    return entries.any { entry ->
        if (!plan.sameTaxpayer(entry) || entry.id == plan.id || !entry.configured) return@any false
        // Build 12 stored prior withdrawals without distinguishing linked and external plans.
        fun legacyAmount(settings: PensionSettings) = settings.externalYear == null &&
            (settings.prior > 0.0 || settings.njOther > 0.0)
        legacyAmount(plan.pension) || legacyAmount(entry.pension) || !entry.forYear(year).sameTaxInputs(plan)
    }
}

internal fun AccountBook.portfolioTax(rows: Map<String,List<Holding>>, year: Int): TaxEstimate? {
    if (!active.type.preTaxRetirement) return estimateTax(active,rows[selected].orEmpty(),year)
    if (!active.configured || taxConflict(year)) return null
    return retirementTax(active.forYear(year), entries.filter(active::sameTaxpayer), rows, year)
}

private data class Distribution(val account: InvestmentAccount, val values: Map<String,Double>, val amount: Double) {
    val nyQualifies get() = requireNotNull(account.age) >= 59.5 &&
        (account.type == AccountType.IRA || account.pension.periodic)
    val early get() = requireNotNull(account.age) < 59.5
    val federalExtra get() = if (early && !account.earlyException) (amount * .10).cents() else 0.0
    val stateExtra get() = if (account.residence == Residence.California && early && !account.pension.caException)
        (amount * .025).cents() else 0.0
    val basis get() = minOf(amount, account.pension.njBasis)
}

private fun retirementTax(active: InvestmentAccount, plans: List<InvestmentAccount>,
                          rows: Map<String,List<Holding>>, year: Int): TaxEstimate? {
    val schedule = schedules[year to active.joint] ?: return null
    var partial = false
    val payouts = plans.sortedBy { it.id }.mapNotNull { plan ->
        val holdings = rows[plan.id].orEmpty()
        val eligible = holdings.filter { it.currency == "USD" && it.mark.mark != null }
        if (eligible.size != holdings.size || !plan.configured && holdings.isNotEmpty() ||
            holdings.isEmpty() && (plan.withdrawal ?: 0.0) > 0.0) partial = true
        if (!plan.configured || eligible.isEmpty()) return@mapNotNull null
        val values = buildMap {
            for (row in eligible) for (lot in row.lots) {
                if (lot.accountId != plan.id) return null
                put(lot.id, lot.shares * requireNotNull(row.mark.mark))
            }
        }
        Distribution(plan,values,min(requireNotNull(plan.withdrawal),values.values.sum().cents()))
    }.associateBy { it.account.id }
    val id = active.id
    val payout = payouts[id] ?: return null
    val amounts = payouts.mapValues { it.value.amount }
    val amount = amounts.values.sum().cents()
    val base = requireNotNull(active.taxableIncome)
    val ordinary = (schedule.ordinary(base + amount) - schedule.ordinary(base)).cents()
    val nyAmounts = payouts.filterValues { it.nyQualifies }.mapValues { it.value.amount }
    val njAmounts = payouts.mapValues { it.value.amount - it.value.basis }
    val latestAge = payouts.values.maxOf { requireNotNull(it.account.age) }
    val local = pensionTax(active.copy(age=latestAge), amount, year, schedule.deduction,
        nyAmounts.values.sum().cents(), payouts.values.sumOf { it.basis }.cents())
    val ny = active.residence == Residence.NewYork || active.residence == Residence.NewYorkCity
    val exclusion = allocate(local.exclusionChange, if (ny) nyAmounts else njAmounts)
    val weights = when {
        ny -> amounts.mapValues { (key, gross) -> (gross - (exclusion[key] ?: 0.0)).coerceAtLeast(0.0) }
        active.residence == Residence.NewJersey -> njAmounts
        else -> amounts
    }
    val federal = allocate(ordinary, amounts)[id] ?: 0.0
    val state = (allocate(local.state, weights)[id] ?: 0.0) + payout.stateExtra
    // NYC credits can change even if all local income is excluded.
    val city = allocate(local.city, if (weights.values.sum() > 0.0) weights else amounts)[id] ?: 0.0
    val total = ordinary + local.state + local.city + payouts.values.sumOf { it.federalExtra + it.stateExtra }
    val combined = CombinedTax(payouts.size, amount, total.cents(), local.limit, local.used, partial)
    val withdrawn = allocate(payout.amount, payout.values)
    val taxes = allocate(federal + payout.federalExtra, payout.values)
    val states = allocate(state, payout.values)
    val cities = allocate(city, payout.values)
    return TaxEstimate(payout.values.keys.associateWith {
        TaxShare(0.0,0.0,withdrawn[it] ?: 0.0,taxes[it] ?: 0.0,states[it] ?: 0.0,cities[it] ?: 0.0)
    }, federal, 0.0, payout.federalExtra, payout.amount, state, city, exclusion[id] ?: 0.0, combined)
}
