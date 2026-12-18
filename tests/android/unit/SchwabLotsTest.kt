package info.zhuoyin.marketviewer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SchwabLotsTest {
    @get:Rule val temp = TemporaryFolder()
    private val today = LocalDate.of(2026,12,18)
    private val sample = """
        "XYZ Lot Details for  ...000 as of 12:34 PM EST, 12/15/2026",,,,
        ,,,,
        "Open Date","Quantity","Price","Cost/Share","Cost Basis"
        02/29/2024,"1,000",99,1.23,"$1,234.56"
        02/29/2024,0.5,99,2,1
        Total,"1,000.5",--,--,"1,235.56"
    """.trimIndent()
    private fun parse(csv: String) = readSchwabLots(csv.byteInputStream(),DEFAULT_ACCOUNT,today)

    @Test fun preservesRowsBasisAndSplitCutoff() {
        val batch = parse("\uFEFF"+sample.replace("\n","\r\n"))
        assertEquals("XYZ",batch.symbol)
        assertEquals(2,batch.lots.size)
        assertEquals(2,batch.lots.distinctBy(Lot::id).size)
        assertEquals("2024-02-29",batch.lots.first().date)
        assertEquals("2026-12-15",batch.lots.first().basisDate)
        assertEquals(1235.56,batch.lots.mergedPosition().totalCost,0.001)
        assertEquals(1000.5,batch.lots.mergedPosition().shares,0.001)
    }

    @Test fun ignoresSnapshotPriceAndMarketValueEvenWhenMissingOrInvalid() {
        val required = sample.replace(",\"Price\",",",").replace(",99,",",").replace(",--,--,",",--,")
        val stale = sample.replace(",\"Price\",",",Price,Market Value,")
            .replace(",99,",",9999,9999999,").replace(",--,--,",",--,--,--,")
        val invalid = stale.replace(",9999,9999999,",",unavailable,--,")
        val expected = parse(sample).lots.map { it.asPosition() }
        for (csv in listOf(required,stale,invalid)) {
            val lots = parse(csv).lots
            assertEquals(expected,lots.map { it.asPosition() })
            val quote = Quote(10.0,9.0,emptyList(),1,currency="USD")
            val row = holding(Ticker("XYZ","XYZ"),lots,quote,null,today,null)
            assertEquals(10005.0,requireNotNull(row.mark.value),0.001)
            assertEquals(8769.44,requireNotNull(row.open).amount,0.001)
            val account = InvestmentAccount(DEFAULT_ACCOUNT,"Main",AccountType.Taxable,agi=128000.0)
            assertEquals(1315.42,requireNotNull(estimateTax(account,listOf(row),2026)).total,0.001)
        }
    }

    @Test fun importedMixedTermsUseExactBasisAndSumToTotalTax() {
        val batch = parse(sample.replace("02/29/2024,0.5","12/18/2025,0.5"))
        val row = holding(Ticker("XYZ","XYZ"), batch.lots, Quote(10.0,9.0,emptyList(),1,currency="USD"),null,today,null)
        val account = InvestmentAccount(DEFAULT_ACCOUNT,"Main",AccountType.Taxable,agi=128000.0)
        val estimate = requireNotNull(estimateTax(account,listOf(row),2026))
        val share = requireNotNull(estimate.forLots(batch.lots))
        assertEquals(0.96,share.short,0.001)
        assertEquals(1314.82,share.long,0.001)
        assertEquals(1315.78,share.total,0.001)
        assertEquals(share.total,estimate.total,0.001)
        assertEquals(0.0,estimate.shares.getValue(batch.lots.first().id).short,0.0)
        assertEquals(0.0,estimate.shares.getValue(batch.lots.last().id).long,0.0)
    }

    @Test fun rejectsPartialInvalidOrCombinedFiles() {
        for (bad in listOf("",sample+ "\n"+sample,sample.substringBefore("Total"),sample.replace("XYZ","=BAD"),
            sample.replace("02/29/2024","02/29/2025"),sample.replace("Cost Basis","Value"),
            sample.replace("0.5,99","-1,99"),sample.replace("1,235.56","1,235.00"),
            sample.replace("1,000.5","1,000.6"),sample.replace("1,000","1,00"),sample.replace("12/15/2026","12/25/2026"))) {
            assertThrows(InvalidLotFile::class.java) { parse(bad) }
        }
    }

    @Test fun atomicReplaceRejectsStaleConfirmationAndPreservesOtherAccounts() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val data = PreferenceDataStoreFactory.create(scope=scope) { temp.root.resolve("lots.preferences_pb") }
            val store = MarketStore(data) { today }
            val batch = parse(sample)
            val other = Lot("first","ABC",5.0,2.0,"2025-03-12")
            store.addLot(other)
            assertTrue(store.importLots(DEFAULT_ACCOUNT,batch,emptyList()))
            assertFalse(store.importLots(DEFAULT_ACCOUNT,parse(sample),emptyList()))
            store.saveAccount(InvestmentAccount("other","Other",AccountType.Roth))
            val same = other.copy(id="second",symbol="XYZ",accountId="other")
            store.addLot(same)
            assertFalse(store.importLots(DEFAULT_ACCOUNT,batch,batch.lots))
            store.selectAccount(DEFAULT_ACCOUNT)
            val new = parse(sample)
            assertTrue(store.importLots(DEFAULT_ACCOUNT,new,batch.lots))
            assertFalse(store.importLots(DEFAULT_ACCOUNT,batch,batch.lots))
            assertEquals(listOf(other)+new.lots+same,store.state.first().allLots)
        } finally { scope.cancel() }
    }
}
