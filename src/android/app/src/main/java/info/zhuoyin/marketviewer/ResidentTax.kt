package info.zhuoyin.marketviewer

import kotlin.math.ceil
import kotlin.math.round

internal data class ResidentTax(val state: Double, val city: Double, val exclusionChange: Double = 0.0,
    val limit: Double? = null, val used: Double = 0.0)

// Full-year resident estimates. Use the same filing status and pre-sale income on both sides.
internal fun residentTax(account: InvestmentAccount, gain: Double, year: Int): ResidentTax {
    return incrementalTax(account, requireNotNull(account.agi), gain.coerceAtLeast(0.0), year, 0.0)
}

// Compare annual tax before and after a withdrawal. The federal amount can differ from local income.
internal fun pensionTax(account: InvestmentAccount, amount: Double, year: Int, deduction: Int,
                        nyEligible: Double, njBasis: Double): ResidentTax {
    val taxable = requireNotNull(account.taxableIncome)
    val federal = if (taxable == 0.0) 0.0 else taxable + deduction
    val age = requireNotNull(account.age)
    val settings = account.pension
    val joint = account.joint
    val before = account.residentIncome ?: federal
    if (account.residence == Residence.NewJersey) {
        val basis = njBasis
        val after = before + amount - basis
        val prior = minOf(before, settings.prior)
        val senior = age >= 65
        fun limit(total: Double): Double {
            if (age < 62 && !settings.njEligible) return 0.0
            return when {
                total <= 100000 -> if (joint) 100000.0 else 75000.0
                total <= 125000 -> total * if (joint) .50 else .375
                total <= 150000 -> total * if (joint) .25 else .1875
                else -> 0.0
            }
        }
        fun exclusion(total: Double, pension: Double): Double {
            val eligible = minOf(total, pension + settings.njOther)
            val cap = limit(total)
            return if (total <= 100000) minOf(eligible, cap) else eligible * (cap / total)
        }
        val old = exclusion(before, prior)
        val updated = exclusion(after, prior + amount - basis)
        val delta = newJersey(after, joint, updated, senior) - newJersey(before, joint, old, senior)
        return ResidentTax(delta.coerceAtLeast(0.0).cents(), 0.0, (updated - old).cents(),
            limit(after).cents(), updated.cents())
    }
    val ny = account.residence == Residence.NewYork || account.residence == Residence.NewYorkCity
    val excluded = if (ny) minOf(nyEligible, (20000.0 - settings.prior).coerceAtLeast(0.0)).cents() else 0.0
    val result = incrementalTax(account, federal, amount, year, excluded)
    return if (ny) result.copy(limit=20000.0, used=settings.prior + excluded) else result
}

private fun incrementalTax(account: InvestmentAccount, federal: Double, amount: Double, year: Int, excluded: Double): ResidentTax {
    val before = account.residentIncome ?: federal
    val after = before + amount - excluded
    val joint = account.joint
    fun increase(tax: (Double, Double) -> Double) =
        (tax(after, federal + amount) - tax(before, federal)).coerceAtLeast(0.0).cents()
    val state = when (account.residence) {
        Residence.FederalOnly, Residence.Florida -> 0.0
        Residence.NewYork, Residence.NewYorkCity -> increase { income, _ -> newYork(income, joint, year) }
        Residence.NewJersey -> increase { income, _ -> newJersey(income, joint, 0.0, false) }
        Residence.California -> increase { income, agi -> california(income, agi, joint) }
    }
    val city = if (account.residence == Residence.NewYorkCity) increase { income, agi -> newYorkCity(income, agi, joint) } else 0.0
    return ResidentTax(state, city, excluded)
}

private fun progressive(income: Double, ends: IntArray, rates: DoubleArray): Double {
    var tax = 0.0
    var start = 0.0
    for (i in ends.indices) {
        val end = ends[i].toDouble()
        tax += (minOf(income, end) - start) * rates[i]
        if (income <= end) return tax
        start = end
    }
    return tax + (income - start) * rates.last()
}

private fun nyIncome(agi: Double, joint: Boolean) =
    (agi - if (joint) 16_050 else 8_000).coerceAtLeast(0.0)

// NY IT-2105-I worksheets 1–11. Recapture depends on AGI as well as taxable income.
private fun newYork(agi: Double, joint: Boolean, year: Int): Double {
    val income = nyIncome(agi, joint)
    if (agi > 25_000_000) return income * .109
    val ends = if (joint) intArrayOf(17150,23600,27900,161550,323200,2155350,5000000)
        else intArrayOf(8500,11700,13900,80650,215400,1077550,5000000)
    val rates = doubleArrayOf(.039,.044,.0515,.054,.059,.0685,.0965,.103)
    if (year == 2027) for (i in 0..4) rates[i] -= .001
    val scheduled = progressive(income, ends, rates)
    if (agi <= 107650) return scheduled
    val bracket = ends.count { income > it }
    val first = if (joint) 3 else 4
    val threshold = if (bracket <= first) 107650 else ends[bracket - 1]
    val fraction = round((agi - threshold).coerceIn(0.0, 50000.0) / 5.0) / 10000.0
    val full = income * rates[bracket]
    // The prior rate's benefit is already fully recaptured on entering the next bracket.
    val increment = if (bracket <= first) full - scheduled
        else threshold * (rates[bracket] - rates[bracket - 1])
    return full - increment * (1.0 - fraction)
}

private fun newYorkCity(agi: Double, federal: Double, joint: Boolean): Double {
    val taxable = nyIncome(agi, joint)
    val ends = if (joint) intArrayOf(21600,45000,90000) else intArrayOf(12000,25000,50000)
    val gross = progressive(taxable, ends, doubleArrayOf(.03078,.03762,.03819,.03876))
    // IT-201 lines 69 and 69a use different income tests.
    val fixed = if (federal > 250000) 0.0 else if (joint) 125.0 else 63.0
    val reduction = when {
        taxable > 500000 -> 0.0
        taxable <= ends[0] -> taxable * .00171
        else -> (if (joint) 37 else 21) + (taxable - ends[0]) * .00228
    }
    return gross - fixed - reduction
}

private fun newJersey(gross: Double, joint: Boolean, exclusion: Double, senior: Boolean): Double {
    if (gross <= (if (joint) 20000 else 10000)) return 0.0
    val exemptions = (if (joint) 2000 else 1000) + (if (senior) 1000 else 0)
    val taxable = (gross - exclusion - exemptions).coerceAtLeast(0.0)
    return if (joint) progressive(taxable, intArrayOf(20000,50000,70000,80000,150000,500000,1000000),
        doubleArrayOf(.014,.0175,.0245,.035,.05525,.0637,.0897,.1075))
    else progressive(taxable, intArrayOf(20000,35000,40000,75000,500000,1000000),
        doubleArrayOf(.014,.0175,.035,.05525,.0637,.0897,.1075))
}

private fun california(agi: Double, federal: Double, joint: Boolean): Double {
    val people = if (joint) 2 else 1
    val income = (agi - people * 5900).coerceAtLeast(0.0)
    val ends = intArrayOf(11456,27157,42861,59498,75197,384109,460927,768213)
    if (joint) for (i in ends.indices) ends[i] *= 2
    val tax = progressive(income, ends, doubleArrayOf(.01,.02,.04,.06,.08,.093,.103,.113,.123))
    val excess = (federal - if (joint) 521561 else 260778).coerceAtLeast(0.0)
    val credit = people * (158 - 6 * ceil(excess / 2500)).coerceAtLeast(0.0)
    return (tax - credit).coerceAtLeast(0.0) + (income - 1_000_000).coerceAtLeast(0.0) * .01
}
