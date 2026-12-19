package info.zhuoyin.marketviewer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HouseholdTest {
    @get:Rule val temp = TemporaryFolder()
    private val profile = Household(2026,true,128000.0,Residence.NewYorkCity,200000.0,
        PersonTax(birthDate="1960-01-01"),PersonTax(withdrawalAge=62.0))
    private val ira = InvestmentAccount("ira","IRA",AccountType.IRA,withdrawal=30000.0)
    private val plan = InvestmentAccount("plan","Plan",AccountType.Traditional401k,withdrawal=15000.0,
        pension=PensionSettings(taxpayer=Taxpayer.Spouse,periodic=true))
    private val sale = InvestmentAccount("sale","Sale",AccountType.Taxable)
    private val joint = InvestmentAccount("joint","Joint",AccountType.Taxable,pension=PensionSettings(taxpayer=Taxpayer.Shared))
    private val book = AccountBook("ira",listOf(ira,plan,sale,joint),profile)
    private fun lot(id: String,account: String,cost: Double,date: String) = Lot(id,"X",100.0,cost,date,accountId=account)
    private fun rows(vararg lots: Lot) = listOf(holding(Ticker("X","X"),lots.toList(),
        Quote(500.0,490.0,emptyList(),1,currency="USD"),null,LocalDate.of(2026,12,15),null))
    private val positions = mapOf(
        "ira" to rows(lot("a","ira",400.0,"2023-01-01"),lot("b","ira",250.0,"2024-03-01")),
        "plan" to rows(lot("c","plan",400.0,"2022-03-01")),
        "sale" to rows(lot("d","sale",450.0,"2026-01-01"),lot("e","sale",470.0,"2020-02-02")),
        "joint" to rows(lot("f","joint",530.0,"2026-03-01"))
    )

    @Test fun overviewMergesLotsAndCountsEachTaxAllocationOnce() {
        val roth = InvestmentAccount("roth","Roth",AccountType.Roth)
        val accounts = book.copy(selected=roth.id,entries=book.entries+roth)
        val holdings = positions + (roth.id to rows(Lot("g","X",50.0,300.0,"2024-01-01",accountId=roth.id)))
        val all = accounts.overview(holdings,2026) { _,lots -> rows(*lots.toTypedArray()).single() }
        val row = all.rows.single()
        assertEquals(650.0,row.position.shares,0.0)
        assertEquals(265000.0 / 650,row.position.avgCost,0.001)
        assertEquals(60000.0,row.open!!.amount,0.001)
        assertEquals(11908.79,row.tax!!.total,0.001)
        assertEquals(row.tax,all.tax)
        assertFalse(all.partial)
        val children = all.details.getValue("X")
        assertEquals(accounts.entries,children.map { it.account })
        val distribution = all.distribution(accounts.entries,false)
        assertEquals(325000.0,distribution.sumOf { it.totals.value!! },0.001)
        assertEquals(265000.0,distribution.sumOf { it.totals.cost!! },0.001)
        assertEquals(11908.79,distribution.sumOf { it.tax!! },0.001)
        val symbol = all.distribution(accounts.entries,true).single()
        assertEquals(60000.0,symbol.totals.open!!.amount,0.001)
        assertEquals(children,symbol.holdings)
        assertEquals(11908.79,symbol.tax!!,0.001)
        for ((account,child) in children) {
            val estimate = accounts.copy(selected=account.id).portfolioTax(holdings,2026)!!
            assertEquals(estimate.total,child.tax!!.total,0.001)
        }
    }

    @Test fun overviewRetainsExcludedHoldingsWithoutInventingTax() {
        val single = book.copy(selected=plan.id,household=profile.copy(joint=false))
        val all = single.overview(positions,2026) { _,lots -> rows(*lots.toTypedArray()).single() }
        assertTrue(all.partial)
        assertEquals(600.0,all.rows.single().position.shares,0.0)
        assertNull(all.details.getValue("X").single { it.account == plan }.row.tax)
        assertEquals(single.copy(selected=ira.id).portfolioTax(positions,2026)!!.combined!!.total,all.tax!!.total,0.001)
        val unavailable = single.overview(mapOf(plan.id to positions.getValue(plan.id)),2026) { _,_ -> error("one row") }
        assertNull(unavailable.tax)
        val groups = unavailable.distribution(single.entries,false)
        assertNull(groups.single { it.account == plan }.tax)
        assertEquals(0.0,groups.single { it.account == ira }.totals.value!!,0.0)
        assertTrue(unavailable.partial)
    }

    @Test fun jointBracketsIncludeBothPensionsAndCrossAccountNetGains() {
        val results = book.entries.map { book.copy(selected=it.id).portfolioTax(positions,2026)!! }
        val totals = results.first().combined!!
        assertTrue(results.all { it.combined == totals })
        assertEquals(45000.0,totals.withdrawal,0.0)
        assertEquals(2000.0,totals.short,0.0)
        assertEquals(3000.0,totals.long,0.0)
        // Income starts at 95,800. The next 5,000 is taxed at 12%, then 42,000 at 22%, then 3,000 at 15%.
        assertEquals(10290.0,totals.federal,0.001)
        assertEquals(20000.0,results[0].exclusionChange,0.0)
        assertEquals(15000.0,results[1].exclusionChange,0.0)
        // NY joint recapture finishes at 211,550. The last 23.1% of the 807.75 benefit is recaptured.
        assertEquals(1071.59,totals.state,0.001)
        assertEquals(547.20,totals.city,0.001)
        assertEquals(0.0,results.last().total,0.0)
        assertEquals(11908.79,totals.total,0.001)
        assertEquals(totals.total,results.sumOf { it.total },0.001)
        for (result in results) assertEquals(result.total,result.shares.values.sumOf { it.total },0.001)
        assertEquals(results.first(),book.copy(entries=book.entries.reversed()).portfolioTax(positions,2026))
    }

    @Test fun externalAmountsArePersonalAndNonTransferable() {
        val adjusted = book.copy(household=profile.copy(self=profile.self.copy(external=7500.0)))
        val combined = adjusted.portfolioTax(positions,2026)!!.combined!!
        assertEquals(20000.0,combined.exclusions[Taxpayer.Self]!!,0.0)
        assertEquals(15000.0,combined.exclusions[Taxpayer.Spouse]!!,0.0)
        assertEquals(12500.0,adjusted.portfolioTax(positions,2026)!!.exclusionChange,0.0)
        assertEquals(20000.0,adjusted.portfolioTax(positions,2027)!!.exclusionChange,0.0)
        val split = book.copy(household=profile.copy(spouseResidence=Residence.Florida))
        val spouse = split.copy(selected="plan").portfolioTax(positions,2026)!!
        assertEquals(0.0,spouse.stateTax+spouse.cityTax,0.0)
        assertEquals(combined.federal,spouse.combined!!.federal,0.001)
    }

    @Test fun njGainsCountTowardThresholdButDoNotQualifyAsPensions() {
        val nj = profile.copy(residence=Residence.NewJersey,stateIncome=78000.0,spouse=PersonTax(withdrawalAge=60.0))
        val result = book.copy(household=nj).portfolioTax(positions,2026)!!
        // Total 128,000, only the owner's 30,000 pension qualifies at 25%.
        assertEquals(7500.0,result.combined!!.used,0.0)
        assertEquals(7500.0,result.exclusionChange,0.0)
        val other = book.copy(selected="plan",household=nj).portfolioTax(positions,2026)!!
        assertEquals(0.0,other.exclusionChange,0.0)
    }

    @Test fun build13MigrationPreservesOriginalValuesAndLotBytes() = runBlocking {
        val scope = CoroutineScope(SupervisorJob()+Dispatchers.IO)
        try {
            val data = PreferenceDataStoreFactory.create(scope=scope) { temp.root.resolve("old.preferences_pb") }
            val accounts = stringPreferencesKey("investmentAccounts.v1")
            val lots = stringPreferencesKey("positions.v2")
            val raw = """{"version":2,"lots":[{"id":"old","symbol":"X","accountId":"plan","date":"2023-01-01","shares":3.0,"unitCost":90.0}]}"""
            val original = """{"selected":"plan","entries":[{"id":"sale","name":"Broker","type":"Taxable","agi":123456.0},{"id":"plan","name":"Work","type":"Traditional401k","joint":true,"age":62.5,"taxableIncome":50000.0,"withdrawal":3000.0,"residence":"NewYorkCity","residentIncome":90000.0,"pension":{"taxpayer":"Spouse","periodic":true,"externalYear":2026,"prior":2000.0}}]}"""
            data.edit { it[accounts]=original; it[lots]=raw }
            val store = MarketStore(data) { LocalDate.of(2026,12,15) }
            val before = store.state.first()
            assertTrue(before.accounts.taxConflict(2026))
            assertEquals(original,data.data.first()[accounts])
            assertEquals(2000.0,before.accounts.profile(2026).spouse.external,0.0)
            store.saveHousehold(profile)
            val after = MarketStore(data) { LocalDate.of(2026,12,15) }.state.first()
            assertEquals(raw,data.data.first()[lots])
            assertEquals("old",after.lots.single().id)
            assertEquals(before.accounts.copy(household=profile),after.accounts)
            assertEquals(62.5,after.accounts.active.age!!,0.0)
            assertFalse(after.accounts.taxConflict(2026))
            assertEquals(AccountBook(),after.forScreenshot().accounts)
            assertTrue(store.saveAccount(after.accounts.active.copy(name="Renamed")))
            assertEquals(profile,store.state.first().accounts.household)
        } finally { scope.cancel() }
    }
}
