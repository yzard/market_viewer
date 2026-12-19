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
    private fun parseSchwab(csv: String) = readLotBatch(csv.byteInputStream(),DEFAULT_ACCOUNT,today,LotBroker.Schwab)

    @Test fun preservesRowsBasisAndSplitCutoff() {
        val batch = parseSchwab("\uFEFF"+sample.replace("\n","\r\n"))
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
        val expected = parseSchwab(sample).lots.map { it.asPosition() }
        for (csv in listOf(required,stale,invalid)) {
            val lots = parseSchwab(csv).lots
            assertEquals(expected,lots.map { it.asPosition() })
            val quote = Quote(10.0,9.0,emptyList(),1,currency="USD")
            val row = holding(Ticker("XYZ","XYZ"),lots,quote,null,today,null)
            assertEquals(10005.0,requireNotNull(row.mark.value),0.001)
            assertEquals(8769.44,requireNotNull(row.open).amount,0.001)
            val account = InvestmentAccount(DEFAULT_ACCOUNT,"Main",AccountType.Taxable,agi=128000.0)
            assertEquals(1315.42,requireNotNull(AccountBook(account.id,listOf(account)).portfolioTax(mapOf(account.id to listOf(row)),2026)).total,0.001)
        }
    }

    @Test fun importedMixedTermsUseExactBasisAndSumToTotalTax() {
        val batch = parseSchwab(sample.replace("02/29/2024,0.5","12/18/2025,0.5"))
        val row = holding(Ticker("XYZ","XYZ"), batch.lots, Quote(10.0,9.0,emptyList(),1,currency="USD"),null,today,null)
        val account = InvestmentAccount(DEFAULT_ACCOUNT,"Main",AccountType.Taxable,agi=128000.0)
        val estimate = requireNotNull(AccountBook(account.id,listOf(account)).portfolioTax(mapOf(account.id to listOf(row)),2026))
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
            assertThrows(InvalidLotFile::class.java) { parseSchwab(bad) }
        }
    }

    private fun parseFidelity(csv: String) = readLotBatch(csv.byteInputStream(),DEFAULT_ACCOUNT,today,LotBroker.Fidelity)

    private val fidelity = """
        XYZ (EXAMPLE COMPANY)
        Individual (XXXX)

        Acquired,Term,Current value,Quantity,Average cost basis,Cost basis total
        03/10/2025,Long,--,3,1.23,3.70
        03/10/2025,Long,--,3,1.23,3.70

        The data and information in this spreadsheet is provided for reference.
        Brokerage services are provided by Fidelity Brokerage Services.
        Date downloaded Dec-18-2026 8:50 a.m ET
    """.trimIndent()

    @Test fun fidelityPreservesIdenticalPurchasesAndFlagsOverlapAcrossReports() {
        val batch = parseFidelity(fidelity)
        assertEquals("XYZ", batch.symbol)
        assertEquals(today, batch.asOf)
        assertEquals(2, batch.lots.distinctBy(Lot::id).size)
        assertEquals("2025-03-10", batch.lots.first().date)
        assertEquals("2026-12-18", batch.lots.first().basisDate)
        assertEquals(7.4, batch.lots.mergedPosition().totalCost, 0.001)
        assertTrue(LotImportPlan(listOf(batch),parseFidelity(fidelity.replace("Dec-18", "Dec-17")).lots).overlaps.single())
        assertFalse(LotImportPlan(listOf(batch),parseSchwab(sample).lots).overlaps.single())
    }

    @Test fun wrongBrokerReportsTheDetectedFormatBeforeImport() {
        assertEquals(LotBroker.Fidelity,assertThrows(WrongLotBroker::class.java) { parseSchwab(fidelity) }.detected)
        assertEquals(LotBroker.Schwab,assertThrows(WrongLotBroker::class.java) { parseFidelity(sample) }.detected)
        assertThrows(InvalidLotFile::class.java) { parseFidelity("unrecognized") }
    }

    @Test fun rejectsIncompleteOrInvalidFidelityReports() {
        for (bad in listOf(fidelity.substringBefore("Date downloaded"), fidelity.replace("Dec-18","Dec-19"),
            fidelity.replace("03/10/2025","02/30/2025"), fidelity.replace("3.70","--"),
            fidelity.replace("Cost basis total","Current value"), fidelity.replace("XYZ (","=XYZ ("))) {
            assertThrows(InvalidLotFile::class.java) { parseFidelity(bad) }
        }
    }

    @Test fun multiFileReviewDetectsSymbolsAndChecksOverlapOnlyBetweenReports() {
        val reports = listOf(sample, fidelity.replace("XYZ (","ABC ("), fidelity, fidelity).map {
            readLotBatch(it.byteInputStream(),DEFAULT_ACCOUNT,today,null)
        }
        val plan = LotImportPlan(reports,emptyList())
        assertEquals(setOf("XYZ","ABC"),plan.symbols)
        assertEquals(listOf(false,false,false,true),plan.overlaps)
        assertEquals(8,plan.count)
        assertEquals(listOf(false,true,false,true),LotImportPlan(reports,reports[1].lots).overlaps)
    }

    @Test fun multiSymbolAppendIsAtomicIfAnyReviewedPositionChanges() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val data = PreferenceDataStoreFactory.create(scope=scope) { temp.root.resolve("multi.preferences_pb") }
            val store = MarketStore(data) { today }
            val batches = listOf(parseSchwab(sample),parseFidelity(fidelity.replace("XYZ (","ABC (")),parseFidelity(fidelity))
            val stale = LotImportPlan(batches,emptyList())
            val existing = Lot("first","ABC",5.0,2.0,"2025-03-12")
            store.addLot(existing)
            assertFalse(store.importLots(DEFAULT_ACCOUNT,stale))
            assertEquals(listOf(existing),store.state.first().lots)
            val plan = LotImportPlan(batches,listOf(existing))
            assertTrue(store.importLots(DEFAULT_ACCOUNT,plan))
            assertEquals(listOf(existing)+batches.flatMap { it.lots },store.state.first().lots)
            assertFalse(store.importLots(DEFAULT_ACCOUNT,plan))
            assertEquals(7,store.state.first().lots.size)
        } finally { scope.cancel() }
    }

    @Test fun atomicAppendRejectsStaleConfirmationAndPreservesOtherAccounts() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val data = PreferenceDataStoreFactory.create(scope=scope) { temp.root.resolve("lots.preferences_pb") }
            val store = MarketStore(data) { today }
            val batch = parseSchwab(sample)
            val other = Lot("first","ABC",5.0,2.0,"2025-03-12")
            store.addLot(other)
            assertTrue(store.importLots(DEFAULT_ACCOUNT,LotImportPlan(listOf(batch),emptyList())))
            assertFalse(store.importLots(DEFAULT_ACCOUNT,LotImportPlan(listOf(parseSchwab(sample)),emptyList())))
            store.saveAccount(InvestmentAccount("other","Other",AccountType.Roth))
            val same = other.copy(id="second",symbol="XYZ",accountId="other")
            store.addLot(same)
            assertFalse(store.importLots(DEFAULT_ACCOUNT,LotImportPlan(listOf(batch),batch.lots)))
            store.selectAccount(DEFAULT_ACCOUNT)
            assertFalse(store.importLots(DEFAULT_ACCOUNT,LotImportPlan(listOf(batch),batch.lots)))
            val new = parseFidelity(fidelity)
            assertTrue(store.importLots(DEFAULT_ACCOUNT,LotImportPlan(listOf(new),batch.lots)))
            assertFalse(store.importLots(DEFAULT_ACCOUNT,LotImportPlan(listOf(batch),batch.lots)))
            assertEquals(listOf(other)+batch.lots+same+new.lots,store.state.first().allLots)
            val merged = store.state.first().lots.filter { it.symbol == "XYZ" }.mergedPosition()
            assertEquals(1006.5, merged.shares, 0.001)
            assertEquals(1242.96, merged.totalCost, 0.001)
        } finally { scope.cancel() }
    }
}
