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

internal fun basicDeduction(year: Int, joint: Boolean) = schedules[year to joint]?.deduction ?: 0

internal data class CombinedTax(
    val accounts: Int, val withdrawal: Double, val total: Double,
    val limit: Double?, val used: Double, val partial: Boolean,
    val federal: Double, val state: Double, val city: Double,
    val exclusions: Map<Taxpayer, Double>, val short: Double, val long: Double,
)

private data class TaxPosition(
    val account: InvestmentAccount, val values: Map<String,Double>, val withdrawal: Double,
    val short: Map<String,Double>, val long: Map<String,Double>,
) {
    val id get() = account.id
    val owner get() = account.pension.taxpayer
    val age get() = account.age ?: 0.0
    val nyQualifies get() = age >= 59.5 && (account.type == AccountType.IRA || account.pension.periodic)
    val federalExtra get() = if (age < 59.5 && !account.earlyException) (withdrawal * .10).cents() else 0.0
    val stateExtra get() = if (account.residence == Residence.California && age < 59.5 && !account.pension.caException)
        (withdrawal * .025).cents() else 0.0
    val njPension get() = withdrawal - minOf(withdrawal,account.pension.njBasis)
}

private fun position(account: InvestmentAccount, eligible: List<Holding>): TaxPosition? {
    val values = mutableMapOf<String,Double>()
    val short = mutableMapOf<String,Double>()
    val long = mutableMapOf<String,Double>()
    for (row in eligible) for (lot in row.lots) {
        if (lot.accountId != account.id || lot.id in values) return null
        val value = requireNotNull(row.mark.mark) * lot.shares
        values[lot.id] = value
        if (account.type == AccountType.Taxable) {
            val bucket = if (lot.longTerm(row.date) ?: return null) long else short
            bucket[lot.id] = value - lot.totalCost
        }
    }
    val withdrawal = if (account.type.preTaxRetirement) min(requireNotNull(account.withdrawal),values.values.sum().cents()) else 0.0
    return TaxPosition(account,values,withdrawal,short,long)
}

private data class NetGains(val short: Double, val long: Double) {
    val total get() = short + long
}

private fun netGains(positions: List<TaxPosition>, fractions: Map<String,Double>): NetGains {
    val st = positions.sumOf { it.short.values.sum() * fractions.getValue(it.id) }
    val lt = positions.sumOf { it.long.values.sum() * fractions.getValue(it.id) }
    return NetGains((st + min(0.0,lt)).coerceAtLeast(0.0),(lt + min(0.0,st)).coerceAtLeast(0.0))
}

private fun gainWeights(positions: List<TaxPosition>, amount: Double, fractions: Map<String,Double>,
                        lots: (TaxPosition) -> Map<String,Double>): Map<String,Double> {
    val weights = positions.associate { entry ->
        entry.id to lots(entry).values.sumOf { it.coerceAtLeast(0.0) } * fractions.getValue(entry.id)
    }
    val sum = weights.values.sum()
    return weights.mapValues { if (sum == 0.0) 0.0 else amount * it.value / sum }
}

private class Bill(val entry: TaxPosition) {
    var short = 0.0
    var long = 0.0
    var pension = 0.0
    var state = entry.stateExtra
    var city = 0.0
    var excluded = 0.0
    val federal get() = short + long + pension + entry.federalExtra

    fun estimate(combined: CombinedTax): TaxEstimate {
        val st = allocate(short,entry.short.filterValues { it > 0 })
        val lt = allocate(long,entry.long.filterValues { it > 0 })
        val distribution = allocate(entry.withdrawal,entry.values)
        val taxes = allocate(pension + entry.federalExtra,entry.values)
        val weights = if (entry.account.type.preTaxRetirement) entry.values
            else (entry.short + entry.long).filterValues { it > 0 }
        val states = allocate(state.cents(),weights)
        val cities = allocate(city.cents(),weights)
        return TaxEstimate(entry.values.keys.associateWith { id ->
            TaxShare(st[id] ?: 0.0,lt[id] ?: 0.0,distribution[id] ?: 0.0,taxes[id] ?: 0.0,
                states[id] ?: 0.0,cities[id] ?: 0.0)
        }, short + pension,long,entry.federalExtra,entry.withdrawal,state.cents(),city.cents(),excluded,combined)
    }
}

private fun federalTax(profile: Household, schedule: TaxSchedule, entries: List<TaxPosition>,
                       bills: Map<String,Bill>): NetGains {
    val fractions = entries.associate { it.id to 1.0 }
    val gains = netGains(entries,fractions)
    val base = requireNotNull(profile.agi) - schedule.deduction
    val taxable = base + entries.sumOf { it.withdrawal } + gains.short
    val ordinary = (schedule.ordinary(taxable.coerceAtLeast(0.0)) - schedule.ordinary(base.coerceAtLeast(0.0))).cents()
    val capital = (schedule.capital(taxable + gains.long) - schedule.capital(taxable)).cents()
    val shorts = gainWeights(entries,gains.short,fractions) { it.short }
    val longs = gainWeights(entries,gains.long,fractions) { it.long }
    allocate(ordinary,entries.associate { it.id to it.withdrawal + shorts.getValue(it.id) }).forEach { (id,tax) ->
        val bill = bills.getValue(id)
        if (bill.entry.account.type.preTaxRetirement) bill.pension = tax else bill.short = tax
    }
    allocate(capital,longs).forEach { (id,tax) -> bills.getValue(id).long = tax }
    return gains
}

private class LocalTotals {
    var limit: Double? = null
    var used = 0.0
    val nyUsed = mutableMapOf<Taxpayer,Double>()
}

// Each owner has an independent NY exclusion. NJ instead tests the household's combined gross income.
private fun localTax(profile: Household, people: List<Taxpayer>, entries: List<TaxPosition>,
                     bills: Map<String,Bill>, totals: LocalTotals) {
    val place = profile.location(people.first())
    if (!place.hasIncomeTax) return
    val joint = people.size == 2
    val fractions = entries.associate { it.id to if (profile.split && it.owner == Taxpayer.Shared) .5 else 1.0 }
    val gains = netGains(entries,fractions)
    val before = if (profile.split && people.first() == Taxpayer.Spouse) profile.spouseIncome else profile.stateIncome
    val federal = requireNotNull(profile.agi)
    val base = before ?: federal
    val withdrawals = entries.sumOf { it.withdrawal }.cents()
    val local = if (place == Residence.NewJersey) {
        fun age(owner: Taxpayer) = maxOf(profile.person(owner).age(profile.year) ?: 0.0,
            entries.filter { it.owner == owner && it.account.type.preTaxRetirement }.maxOfOrNull { it.age } ?: 0.0)
        val eligible = people.filter { age(it) >= 62 || profile.person(it).njEligible }
        val prior = eligible.sumOf { profile.person(it).let { person -> person.external + person.njOther } }
        val pensions = entries.associate { it.id to it.njPension }
        val qualifying = entries.filter { it.owner in eligible }.associate { it.id to it.njPension }
        val result = newJerseyBill(base,gains.total,pensions.values.sum(),qualifying.values.sum(),prior,
            joint,people.count { age(it) >= 65 },eligible.isNotEmpty())
        allocate(result.exclusionChange,qualifying).forEach { (id,value) -> bills.getValue(id).excluded = value }
        totals.limit = (totals.limit ?: 0.0) + requireNotNull(result.limit)
        totals.used += result.used
        result
    } else {
        if (place == Residence.NewYork || place == Residence.NewYorkCity) {
            for (owner in people) {
                val prior = profile.person(owner).external
                val eligible = entries.filter { it.owner == owner && it.nyQualifies }.associate { it.id to it.withdrawal }
                val excluded = minOf(eligible.values.sum(),(20000.0-prior).coerceAtLeast(0.0)).cents()
                allocate(excluded,eligible).forEach { (id,value) -> bills.getValue(id).excluded = value }
                totals.nyUsed[owner] = prior + excluded
                totals.limit = (totals.limit ?: 0.0) + 20000.0
                totals.used += prior + excluded
            }
        }
        val excluded = entries.sumOf { bills.getValue(it.id).excluded }
        val model = entries.first().account.copy(residence=place,joint=joint,residentIncome=base)
        incrementalTax(model,if (profile.split) base else federal,withdrawals + gains.total,profile.year,excluded)
    }
    val weights = gainWeights(entries,gains.total,fractions) { it.short + it.long }
    val gross = entries.associate { it.id to it.withdrawal + weights.getValue(it.id) }
    val net = entries.associate {
        val pension = if (place == Residence.NewJersey) it.njPension else it.withdrawal - bills.getValue(it.id).excluded
        it.id to (pension.coerceAtLeast(0.0) + weights.getValue(it.id))
    }
    val taxable = if (net.values.sum() > 0.0) net else gross
    allocate(local.state,taxable).forEach { (id,tax) -> bills.getValue(id).state += tax }
    allocate(local.city,taxable).forEach { (id,tax) -> bills.getValue(id).city += tax }
}

internal fun AccountBook.portfolioTax(rows: Map<String,List<Holding>>, year: Int): TaxEstimate? =
    filingEstimates(rows,year,false)?.get(selected)

internal fun AccountBook.allEstimates(rows: Map<String,List<Holding>>, year: Int): Map<String,TaxEstimate> {
    // Each filing group runs once. Legacy separate plans and tax-free accounts stand alone.
    val joint = profile(year).joint
    val groups = entries.filter { !rows[it.id].isNullOrEmpty() }.distinctBy {
        when {
            it.type.taxFree || it.pension.taxpayer == Taxpayer.Separate -> "account:${it.id}"
            !joint -> "owner:${it.pension.taxpayer}"
            else -> "joint"
        }
    }
    return buildMap {
        for (account in groups) {
            copy(selected=account.id).filingEstimates(rows,year,true)?.let { putAll(it) }
        }
    }
}

private fun AccountBook.filingEstimates(rows: Map<String,List<Holding>>, year: Int, all: Boolean): Map<String,TaxEstimate>? {
    if (active.type.taxFree) {
        if (!active.configured) return null
        val lots = rows[selected].orEmpty().filter { it.currency == "USD" && it.mark.mark != null }.flatMap { it.lots }
        if (lots.isEmpty() || lots.any { it.accountId != selected }) return null
        return mapOf(selected to TaxEstimate(lots.associate { it.id to TaxShare(0.0,0.0,0.0,0.0,0.0,0.0) },0.0,0.0,0.0,0.0,0.0,0.0,0.0,null))
    }
    if (taxConflict(year) || outsideFiling(year)) return null
    val separate = active.pension.taxpayer == Taxpayer.Separate
    val base = profile(year)
    val loneSpouse = household == null && !base.joint && active.pension.taxpayer == Taxpayer.Spouse
    val people = when {
        separate -> listOf(Taxpayer.Separate)
        loneSpouse -> listOf(Taxpayer.Spouse)
        base.joint -> listOf(Taxpayer.Self,Taxpayer.Spouse)
        else -> listOf(Taxpayer.Self)
    }
    val inputs = if (separate || loneSpouse) AccountBook(selected,listOf(active.copy(
        pension=active.pension.copy(taxpayer=Taxpayer.Self)))).profile(year).let {
            if (loneSpouse) it.copy(spouse=it.self) else it
        } else base
    val schedule = schedules[year to inputs.joint] ?: return null
    if (inputs.agi == null) return null
    var partial = !inputs.joint && !separate && entries.any {
        it.pension.taxpayer in setOf(Taxpayer.Spouse,Taxpayer.Shared) && !it.type.taxFree && !rows[it.id].isNullOrEmpty()
    }
    val positions = entries.sortedBy { it.id }.mapNotNull { raw ->
        if (raw.type.taxFree || (if (separate) raw.id != selected else raw.pension.taxpayer !in people &&
                !(inputs.joint && raw.pension.taxpayer == Taxpayer.Shared))) return@mapNotNull null
        val account = inputs.applyTo(raw)
        val holdings = rows[raw.id].orEmpty()
        val eligible = holdings.filter { it.currency == "USD" && it.mark.mark != null }
        if (eligible.size != holdings.size || !account.configured && holdings.isNotEmpty() ||
            holdings.isEmpty() && (account.withdrawal ?: 0.0) > 0.0) partial = true
        if (eligible.isEmpty() || !account.configured) return@mapNotNull null
        position(account,eligible) ?: return null
    }
    val bills = positions.associate { it.id to Bill(it) }
    if (bills.isEmpty() || !all && selected !in bills) return null
    val gains = federalTax(inputs,schedule,positions,bills)
    val local = LocalTotals()
    if (inputs.split) {
        for (person in people) {
            val group = positions.filter { it.owner == person || it.owner == Taxpayer.Shared }
            if (group.isNotEmpty()) localTax(inputs,listOf(person),group,bills,local)
        }
    } else localTax(inputs,people,positions,bills,local)
    val federal = bills.values.sumOf { it.federal }.cents()
    val state = bills.values.sumOf { it.state }.cents()
    val city = bills.values.sumOf { it.city }.cents()
    val combined = CombinedTax(positions.size,positions.sumOf { it.withdrawal }.cents(),(federal+state+city).cents(),
        local.limit,local.used,partial,federal,state,city,local.nyUsed,gains.short,gains.long)
    return bills.filterKeys { all || it == selected }.mapValues { it.value.estimate(combined) }
}
