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
        return TaxEstimate(lots.associate { it.id to TaxShare(0.0,0.0,0.0,0.0,0.0,0.0) },0.0,0.0,0.0,0.0,0.0,0.0,0.0)
    }
    val schedule = schedules[year to account.joint] ?: return null
    if (account.type.preTaxRetirement) {
        val values = eligible.flatMap { row ->
            row.lots.map { it.id to it.shares * requireNotNull(row.mark.mark) }
        }.toMap()
        val amount = min(requireNotNull(account.withdrawal), values.values.sum().cents())
        val base = requireNotNull(account.taxableIncome)
        val incomeTax = (schedule.ordinary(base + amount) - schedule.ordinary(base)).cents()
        val extra = if (requireNotNull(account.age) < 59.5 && !account.earlyException) (amount * .10).cents() else 0.0
        val local = pensionTax(account, amount, year, schedule.deduction)
        val state = allocate(local.state, values)
        val city = allocate(local.city, values)
        val withdrawn = allocate(amount, values)
        val taxes = allocate(incomeTax + extra, values)
        return TaxEstimate(values.keys.associateWith {
            TaxShare(0.0,0.0,withdrawn[it] ?: 0.0,taxes[it] ?: 0.0,
                state[it] ?: 0.0, city[it] ?: 0.0)
        }, incomeTax, 0.0, extra, amount, local.state, local.city, local.exclusionChange)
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
    return TaxEstimate(shares, incomeTax, capitalTax, 0.0, 0.0, local.state, local.city, 0.0)
}
