package info.zhuoyin.marketviewer

import androidx.datastore.preferences.core.*
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AccountTest {
    @get:Rule val temp = TemporaryFolder()
    private val date = LocalDate.of(2026,12,15)
    private val taxable = InvestmentAccount(DEFAULT_ACCOUNT,"Main",AccountType.Taxable,agi=128000.0)
    private fun estimateTax(account: InvestmentAccount,rows: List<Holding>,year: Int) =
        AccountBook(account.id,listOf(account)).portfolioTax(mapOf(account.id to rows),year)

    private fun row(vararg lots: Lot): Holding {
        val symbol = lots.first().symbol
        return holding(Ticker(symbol,symbol),lots.toList(),Quote(100.0,90.0,emptyList(),1,currency="USD"),null,date,null)
    }

    @Test fun legacyLotsStayInDefaultAndEditsDoNotCrossAccounts() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val data = PreferenceDataStoreFactory.create(scope=scope) { temp.root.resolve("accounts.preferences_pb") }
            val key = stringPreferencesKey("positions.v2")
            val raw = """{"version":2,"lots":[{"id":"old","symbol":"X","date":"2023-11-12","shares":10.0,"unitCost":9.0,"totalCost":89.99}]}"""
            data.edit { it[key] = raw }
            val store = MarketStore(data) { date }
            store.migratePositions(date)
            val old = store.state.first().lots.single()
            assertEquals(DEFAULT_ACCOUNT,old.accountId)
            assertEquals(89.99,old.totalCost,0.0)
            assertTrue(store.saveAccount(taxable))
            assertTrue(store.saveAccount(InvestmentAccount("ira","Retirement",AccountType.IRA)))
            assertEquals(raw,data.data.first()[key])
            assertTrue(store.state.first().lots.isEmpty())
            val lot = Lot("new","X",1.0,50.0,"2026-09-08",accountId="ira")
            store.addLot(lot)
            store.addLot(lot.copy(id="another"))
            store.moveLot("another",0)
            assertEquals(listOf("another","new"),store.state.first().lots.map(Lot::id))
            store.saveSnapshot { Snapshot(mapOf("X" to Quote(50.0,42.0,emptyList(),1))) }
            val combined = store.state.first().lots + old
            val prior = YearEndClose(2025,"2025-12-31",42.0,date.toString())
            store.saveYearEnd("X",combined,prior)
            assertEquals(prior,store.state.first().yearEnds["X"])
            val deleted = requireNotNull(store.deleteLot("new"))
            store.saveYearEnd("X",combined,prior.copy(close=45.0))
            assertEquals(prior,store.state.first().yearEnds["X"])
            store.selectAccount(DEFAULT_ACCOUNT)
            store.restoreLot(deleted.first,deleted.second)
            assertEquals(listOf(old),store.state.first().lots)
            assertEquals(taxable,store.state.first().accounts.active)
            assertFalse(store.saveAccount(taxable.copy(id="dup")))
            assertFalse(store.saveAccount(taxable.copy(type=AccountType.Roth)))
            store.deleteLot("old")
            assertTrue(store.state.first().snapshot.quotes.containsKey("X"))
            store.selectAccount("ira")
            val current = MarketStore(data) { date }.state.first()
            assertEquals(2.0,current.positions.getValue("X").shares,0.0)
            assertEquals("ira",current.accounts.selected)
            assertEquals(AccountBook(),current.forScreenshot().accounts)
            assertTrue(current.forScreenshot().allLots.isEmpty())
        } finally { scope.cancel() }
    }

    @Test fun termUsesPurchaseAnniversaryAndLossesOffsetGains() {
        val first = Lot("st","X",100.0,70.0,"2025-12-15")
        val second = Lot("lt","X",100.0,80.0,"2025-12-14")
        val loss = Lot("loss","Y",100.0,110.0,"2026-04-01")
        assertEquals(false,first.longTerm(date))
        assertEquals(true,second.longTerm(date))
        val tax = requireNotNull(estimateTax(taxable,listOf(row(first,second),row(loss)),2026))
        assertEquals(480.0,tax.ordinaryTax,0.001)
        assertEquals(300.0,tax.capitalTax,0.001)
        assertEquals(780.0,tax.forLots(listOf(first,second))!!.total,0.001)
        assertEquals(0.0,tax.shares.getValue("loss").total,0.0)
        val offset = requireNotNull(estimateTax(taxable,listOf(row(second),row(loss)),2026))
        assertEquals(150.0,offset.total,0.001)
    }

    @Test fun deductionsStackingAndMissingInputs() {
        val first = Lot("st","X",100.0,90.0,"2026-11-01")
        val second = Lot("lt","X",100.0,80.0,"2024-01-01")
        val rows = listOf(row(first,second))
        assertNull(estimateTax(taxable.copy(agi=null),rows,2026))
        assertNull(estimateTax(taxable,rows,2028))
        assertEquals(50.0,estimateTax(taxable.copy(agi=15600.0),rows,2026)!!.total,0.001)
        assertEquals(345.0,estimateTax(taxable.copy(agi=64050.0),rows,2026)!!.total,0.001)
        assertEquals(0.0,estimateTax(taxable.copy(agi=32000.0,joint=true),rows,2027)!!.total,0.001)
        assertEquals(0.0,estimateTax(taxable.copy(type=AccountType.Roth),rows,2026)!!.total,0.001)
    }

    @Test fun renamingAnyAccountPreservesIdentifiersAndTaxInputs() {
        for (type in AccountType.entries) {
            val original = InvestmentAccount("plan","Plan",type)
            val book = requireNotNull(AccountBook().save(original))
            val renamed = requireNotNull(book.save(original.copy(name="New name")))
            assertEquals(original.copy(name="New name"),renamed.active)
            assertEquals(2,renamed.entries.size)
            assertNull(renamed.save(original.copy(name="  ")))
        }
    }

    @Test fun stateBracketsAndCityCreditsApplyOnlyToIncrementalGains() {
        fun local(place: Residence, income: Double, gain: Double, joint: Boolean) =
            residentTax(taxable.copy(agi=income,residence=place,joint=joint),gain,2026)
        assertEquals(ResidentTax(0.0,0.0),local(Residence.Florida,200000.0,10000.0,false))
        assertEquals(ResidentTax(590.0,0.0),local(Residence.NewYork,170000.0,10000.0,false))
        assertEquals(ResidentTax(590.0,364.8),local(Residence.NewYorkCity,170000.0,10000.0,false))
        assertEquals(ResidentTax(540.0,364.8),local(Residence.NewYorkCity,160000.0,10000.0,true))
        assertEquals(99.48,local(Residence.NewYorkCity,250000.0,1000.0,false).city,0.001)
        assertEquals(637.0,local(Residence.NewJersey,100000.0,10000.0,false).state,0.001)
        assertEquals(552.50,local(Residence.NewJersey,100000.0,10000.0,true).state,0.001)
        assertEquals(0.0,local(Residence.NewJersey,9000.0,1000.0,false).state,0.001)
        assertEquals(126.01,local(Residence.NewJersey,10000.0,1.0,false).state,0.001)
        assertEquals(930.0,local(Residence.California,120000.0,10000.0,false).state,0.001)
        assertEquals(1330.0,local(Residence.California,1100000.0,10000.0,false).state,0.001)
        assertEquals(0.0,local(Residence.California,0.0,12000.0,false).state,0.001)
        assertEquals(0.0,local(Residence.NewYorkCity,190000.0,-10000.0,false).city,0.001)
    }

    @Test fun recaptureStateOverrideAndTaxAllocationsReconcile() {
        val plan = taxable.copy(residence=Residence.NewYorkCity,agi=107650.0)
        val recapture = residentTax(plan,50000.0,2026)
        assertTrue(recapture.state > 3500 && recapture.state < 3520)
        val account = plan.copy(residentIncome=180000.0)
        val short = Lot("one","X",10.0,20.0,"2026-08-02")
        val long = Lot("two","X",10.0,25.0,"2022-06-07")
        val loss = Lot("loss","Y",10.0,155.0,"2025-01-01")
        val rows = listOf(row(short,long),row(loss))
        val estimate = requireNotNull(estimateTax(account,rows,2026))
        assertEquals(59.0,estimate.stateTax,0.001)
        assertEquals(36.48,estimate.cityTax,0.001)
        assertEquals(estimate.total,estimate.shares.values.sumOf { it.total },0.001)
        assertEquals(0.0,estimate.shares.getValue("loss").total,0.001)
        assertEquals(estimate.total - 95.48,estimateTax(taxable.copy(agi=plan.agi),rows,2026)!!.total,0.001)
        assertEquals(58.0,residentTax(account,1000.0,2027).state,0.001)
    }

    @Test fun rothPlanRequiresAgeAndFiveYearConfirmation() {
        val account = InvestmentAccount(DEFAULT_ACCOUNT,"Plan",AccountType.Roth401k,age=59.5)
        val rows = listOf(row(Lot("a","X",10.0,80.0,"2023-01-01")))
        assertNull(estimateTax(account,rows,2026))
        assertNull(estimateTax(account.copy(age=55.0,fiveYearsMet=true),rows,2026))
        assertEquals(0.0,estimateTax(account.copy(fiveYearsMet=true),rows,2026)!!.total,0.0)
    }

    @Test fun combinedWithdrawalUsesOneExclusionAndOneFederalBracketSchedule() {
        val plan = InvestmentAccount("plan","Plan",AccountType.Traditional401k,age=61.0,withdrawal=30000.0,
            taxableIncome=48000.0,residence=Residence.NewYorkCity,residentIncome=170000.0,
            pension=PensionSettings(periodic=true))
        val ira = plan.copy(id="ira",name="IRA",type=AccountType.IRA,withdrawal=15000.0)
        val plans = listOf(plan,ira)
        val rows = plans.associate { it.id to listOf(row(Lot(it.id,"X",500.0,10.0,"2024-01-01",accountId=it.id))) }
        val estimates = plans.map { requireNotNull(AccountBook(it.id,plans).portfolioTax(rows,2026)) }
        assertEquals(20000.0,estimates.sumOf { it.exclusionChange },0.001)
        assertEquals(9660.0,estimates.sumOf { it.ordinaryTax },0.001)
        assertEquals(1475.0,estimates.sumOf { it.stateTax },0.001)
        assertEquals(912.0,estimates.sumOf { it.cityTax },0.001)
        estimates.forEach { assertEquals(it.total,it.shares.values.sumOf { share -> share.total },0.001) }
    }

    @Test fun externalAllowanceIsUsedOnceAndOnlyForItsTaxYear() {
        val plan = InvestmentAccount("a","401k",AccountType.Traditional401k,age=60.0,withdrawal=30000.0,
            taxableIncome=48000.0,residence=Residence.NewYorkCity,residentIncome=170000.0,
            pension=PensionSettings(prior=5000.0,externalYear=2026))
        val ira = plan.copy(id="b",name="IRA",type=AccountType.IRA,withdrawal=15000.0)
        val book = AccountBook("a",listOf(plan,ira))
        val rows = book.entries.associate { it.id to listOf(row(Lot(it.id,"X",500.0,20.0,"2022-01-01",accountId=it.id))) }
        val legacy = book.copy(entries=book.entries.map { it.copy(pension=it.pension.copy(externalYear=null)) })
        assertTrue(legacy.taxConflict(2026))
        val first = book.portfolioTax(rows,2026)!!
        val second = book.copy(selected="b").portfolioTax(rows,2026)!!
        assertEquals(0.0,first.exclusionChange,0.0)
        assertEquals(15000.0,second.exclusionChange,0.0)
        assertEquals(0.0,second.stateTax,0.0)
        assertEquals(0.0,second.cityTax,0.0)
        assertEquals(20000.0,second.combined!!.used,0.0)
        assertEquals(first.total+second.total,first.combined!!.total,0.001)
        assertEquals(15000.0,book.portfolioTax(rows,2027)!!.combined!!.used,0.0)
        val periodic = plan.copy(pension=plan.pension.copy(periodic=true))
        val both = book.save(periodic)!!
        assertEquals(10000.0,both.portfolioTax(rows,2026)!!.exclusionChange,0.0)
        assertEquals(5000.0,both.copy(selected="b").portfolioTax(rows,2026)!!.exclusionChange,0.0)
        assertEquals(both.portfolioTax(rows,2026),both.copy(entries=both.entries.reversed()).portfolioTax(rows,2026))
        val unpriced = both.portfolioTax(rows - "b",2026)!!
        assertTrue(unpriced.combined!!.partial)
        assertEquals(30000.0,unpriced.combined!!.withdrawal,0.0)
    }

    @Test fun taxInputsSyncOnlyForLinkedAccountsAndConflictsRequireReview() {
        val plan = InvestmentAccount("a","Plan",AccountType.Traditional401k,age=55.0,withdrawal=3000.0,
            taxableIncome=48000.0,residence=Residence.California,earlyException=true)
        val ira = plan.copy(id="b",name="IRA",type=AccountType.IRA,age=61.0,withdrawal=2000.0,
            taxableIncome=60000.0,earlyException=false)
        val spouse = ira.copy(id="c",name="Spouse",pension=PensionSettings(taxpayer=Taxpayer.Spouse))
        val solo = ira.copy(id="d",name="Solo",pension=PensionSettings(taxpayer=Taxpayer.Separate))
        val book = AccountBook("a",listOf(plan,ira,spouse,solo,taxable))
        assertTrue(book.taxConflict(2026))
        val rows = book.entries.associate { it.id to listOf(row(Lot(it.id,"X",100.0,20.0,"2022-01-01",accountId=it.id))) }
        assertNull(book.portfolioTax(rows,2026))
        val synced = book.copy(household=AccountBook(plan.id,listOf(plan)).profile(2026))
        assertFalse(synced.taxConflict(2026))
        assertEquals(ira,synced.entries[1])
        assertEquals(48000.0,synced.profile(2026).applyTo(ira).taxableIncome!!,0.0)
        assertEquals(listOf(spouse,solo,taxable),synced.entries.drop(2))
        val first = synced.portfolioTax(rows,2026)!!
        assertEquals(3,first.combined!!.accounts)
        assertEquals(0.0,first.additionalTax,0.0)
        assertEquals(5000.0,first.combined!!.withdrawal,0.0)
        val second = synced.copy(selected="b").portfolioTax(rows,2026)!!
        val exempt = synced.save(plan.copy(pension=plan.pension.copy(caException=true)))!!
        assertEquals(75.0,first.stateTax-exempt.portfolioTax(rows,2026)!!.stateTax,0.001)
        assertEquals(second.stateTax,exempt.copy(selected="b").portfolioTax(rows,2026)!!.stateTax,0.001)
        assertNull(synced.copy(selected="c").portfolioTax(rows,2026))
        assertEquals(2000.0,synced.copy(selected="d").portfolioTax(rows,2026)!!.combined!!.withdrawal,0.0)
    }

    @Test fun njCombinedIncomeCrossesThresholdAndCapsBasisPerPlan() {
        val plan = InvestmentAccount("a","401k",AccountType.Traditional401k,age=62.0,withdrawal=20000.0,
            taxableIncome=70000.0,residence=Residence.NewJersey,residentIncome=90000.0)
        val ira = plan.copy(id="b",name="IRA",type=AccountType.IRA,pension=PensionSettings(njBasis=10000.0))
        val book = AccountBook("a",listOf(plan,ira))
        val rows = book.entries.associate { it.id to listOf(row(Lot(it.id,"X",200.0,20.0,"2022-01-01",accountId=it.id))) }
        val first = book.portfolioTax(rows,2026)!!
        val second = book.copy(selected="b").portfolioTax(rows,2026)!!
        assertEquals(11250.0,first.combined!!.used,0.001)
        assertEquals(7500.0,first.exclusionChange,0.001)
        assertEquals(3750.0,second.exclusionChange,0.001)
        assertEquals(first.stateTax,second.stateTax*2,0.011)
        assertEquals(first.combined!!.total,first.total+second.total,0.001)
    }

    @Test fun nyPensionExclusionIsSharedAnd401kRequiresPeriodicPayments() {
        val account = InvestmentAccount(DEFAULT_ACCOUNT,"Plan",AccountType.Traditional401k,age=60.0,
            withdrawal=30000.0,taxableIncome=150000.0,residence=Residence.NewYorkCity,residentIncome=170000.0)
        val rows = listOf(row(Lot("a","X",100.0,80.0,"2022-01-01"),Lot("b","X",200.0,90.0,"2022-01-01")))
        fun bill(plan: InvestmentAccount) = requireNotNull(estimateTax(plan,rows,2026))
        assertEquals(1770.0,bill(account).stateTax,0.001)
        val ira = account.copy(type=AccountType.IRA)
        assertEquals(590.0,bill(ira).stateTax,0.001)
        assertEquals(364.8,bill(ira).cityTax,0.001)
        assertEquals(0.0,bill(ira.copy(age=59.49)).exclusionChange,0.001)
        val plan = account.copy(age=59.5,pension=PensionSettings(periodic=true,prior=5000.0))
        val estimate = bill(plan)
        assertEquals(15000.0,estimate.exclusionChange,0.001)
        assertEquals(885.0,estimate.stateTax,0.001)
        assertEquals(547.2,estimate.cityTax,0.001)
        assertEquals(estimate.total,estimate.shares.values.sumOf { it.total },0.001)
        assertEquals(295.0,estimate.shares.getValue("a").state,0.001)
        assertEquals(0.0,bill(plan.copy(residence=Residence.Florida)).stateTax,0.001)
        assertEquals(0.0,bill(plan.copy(residence=Residence.NewYork)).cityTax,0.001)
    }

    @Test fun njExclusionRecalculatesEarlierIncomeWhenCrossingThresholds() {
        val account = InvestmentAccount(DEFAULT_ACCOUNT,"Plan",AccountType.IRA,age=62.0,
            taxableIncome=50000.0,residence=Residence.NewJersey,residentIncome=90000.0)
        fun local(plan: InvestmentAccount, amount: Double): ResidentTax {
            val net = (amount-plan.pension.njBasis).coerceAtLeast(0.0)
            return newJerseyBill(plan.residentIncome!!,0.0,net,net,plan.pension.prior+plan.pension.njOther,
                plan.joint,0,plan.age!!>=62)
        }
        assertEquals(10000.0,local(account,10000.0).exclusionChange,0.001)
        assertEquals(0.0,local(account.copy(age=61.0),10000.0).exclusionChange,0.001)
        assertEquals(13125.0,local(account,35000.0).exclusionChange,0.001)
        assertEquals(11250.0,local(account,60000.0).exclusionChange,0.001)
        assertEquals(15000.0,local(account.copy(joint=true),60000.0).exclusionChange,0.001)
        assertEquals(0.0,local(account,60001.0).exclusionChange,0.001)
        val prior = account.copy(pension=PensionSettings(prior=40000.0,njBasis=1000.0))
        assertEquals(0.0,local(prior,11000.0).state,0.001)
        assertEquals(-40000.0,local(prior,61001.0).exclusionChange,0.001)
        assertEquals(0.0,local(account.copy(pension=PensionSettings(njOther=90000.0)),10000.0).exclusionChange,0.001)
    }

    @Test fun californiaEarlyTaxHasAnIndependentException() {
        val plan = InvestmentAccount(DEFAULT_ACCOUNT,"Plan",AccountType.Traditional401k,age=55.0,
            taxableIncome=100000.0,residence=Residence.California,earlyException=true)
        val rows = listOf(row(Lot("a","X",100.0,80.0,"2022-01-01")))
        fun state(exempt: Boolean) = estimateTax(plan.copy(withdrawal=10000.0,
            pension=PensionSettings(caException=exempt)),rows,2026)!!.stateTax
        assertEquals(1180.0,state(false),0.001)
        assertEquals(930.0,state(true),0.001)
    }

    @Test fun iraTaxesDistributionsNotGainsAndHandlesExceptions() {
        val account = InvestmentAccount(DEFAULT_ACCOUNT,"IRA",AccountType.IRA,age=59.5,withdrawal=12000.0,taxableIncome=48000.0)
        val rows = listOf(row(Lot("a","X",100.0,100.0,"2025-01-01")),row(Lot("b","Y",100.0,120.0,"2024-06-01")))
        val bill = estimateTax(account,rows,2026)!!
        assertEquals(2400.0,bill.total,0.0)
        assertEquals(bill,estimateTax(account.copy(type=AccountType.Traditional401k),rows,2026))
        assertEquals(1200.0,bill.shares.getValue("a").iraTax,0.0)
        assertEquals(3600.0,estimateTax(account.copy(age=59.0),rows,2026)!!.total,0.0)
        assertEquals(2400.0,estimateTax(account.copy(age=59.0,earlyException=true),rows,2026)!!.total,0.0)
        assertEquals(20000.0,estimateTax(account.copy(withdrawal=30000.0),rows,2026)!!.withdrawal,0.0)
    }
}
