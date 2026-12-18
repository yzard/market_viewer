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
            val deleted = requireNotNull(store.deleteLot("new"))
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
