package info.zhuoyin.marketviewer

import androidx.datastore.preferences.core.*
import java.io.File
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LotsTest {
    @get:Rule val temp = TemporaryFolder()
    private val today = LocalDate.of(2026, 12, 9)
    private val clock = Clock.fixed(today.atTime(12, 0).atZone(eastern).toInstant(), eastern)
    private val nvda = Ticker("NVDA", "NVIDIA Corporation")
    private val market = requireNotNull(marketSchedule(nvda, VenueInfo("NMS"), clock))

    private fun fixtureLots(): List<Lot> {
        val split = SplitEvent("NVDA", "2024-06-10", 10.0, 1.0)
        val l1 = Lot("nvda-1", "NVDA", 10.0, 1150.0, "2024-06-03").adjust(listOf(split), today)
        val l2 = Lot("nvda-2", "NVDA", 40.0, 118.0, "2025-03-14")
        val l3 = Lot("nvda-3", "NVDA", 20.0, 180.0, "2026-02-10")
        return listOf(l1, l2, l3)
    }

    @Test fun mergeSumsSharesAndCostAndKeepsFirstAppearanceOrder() {
        val lots = listOf(
            Lot("a1", "AAPL", 10.0, 200.0, "2025-01-02"),
            Lot("n1", "NVDA", 100.0, 115.0, "2024-06-03"),
            Lot("a2", "AAPL", 5.0, 230.0, "2026-02-10"),
            Lot("n2", "NVDA", 40.0, 118.0, "2025-03-14"),
        )
        val merged = lots.merged()
        assertEquals(listOf("AAPL", "NVDA"), merged.keys.toList())
        assertEquals(140.0, merged.getValue("NVDA").shares, 0.0)
        assertEquals(11500.0 + 4720.0, merged.getValue("NVDA").totalCost, 1e-9)
        assertEquals(15.0, merged.getValue("AAPL").shares, 0.0)
        assertEquals(3150.0, merged.getValue("AAPL").totalCost, 1e-9)
    }

    @Test fun weightedAverageUsesTotalCostNotUnitCost() {
        val merged = fixtureLots().mergedPosition()
        assertEquals(160.0, merged.shares, 0.0)
        assertEquals(19820.0, merged.totalCost, 1e-9)
        assertEquals(123.875, merged.avgCost, 1e-9)
        val rounded = listOf(Lot("r1", "XYZ", 3.0, 33.333333, "2025-01-02", totalCost = 100.0)).mergedPosition()
        assertEquals(100.0 / 3.0, rounded.avgCost, 1e-12)
    }

    @Test fun earliestLotDateIsEntryDateAndOpenDate() {
        val lots = listOf(
            Lot("1", "NVDA", 10.0, 100.0, "2025-03-14"),
            Lot("2", "NVDA", 10.0, 100.0, "2024-06-03"),
            Lot("3", "NVDA", 10.0, 100.0, "2026-02-10"),
        )
        assertEquals("2024-06-03", lots.mergedPosition().entryDate)
        val h = holding(nvda, lots, Quote(140.0, 138.0, emptyList(), 0), market, today, null)
        assertEquals(LocalDate.of(2024, 6, 3), h.openDate)
    }

    @Test fun splitAdjustsOnlyLotsOlderThanTheSplit() {
        val split = listOf(SplitEvent("NVDA", "2024-06-10", 10.0, 1.0))
        val l1 = Lot("1", "NVDA", 10.0, 1150.0, "2024-06-03")
        val l2 = Lot("2", "NVDA", 40.0, 118.0, "2024-06-10")
        val l3 = Lot("3", "NVDA", 40.0, 118.0, "2025-03-14")
        val a1 = l1.adjust(split, today)
        assertEquals(100.0, a1.shares, 0.0)
        assertEquals(115.0, a1.unitCost, 0.0)
        assertEquals(11500.0, a1.totalCost, 0.0)
        assertEquals(1, a1.history.size)
        assertEquals(a1, a1.adjust(split, today))
        assertEquals(l2, l2.adjust(split, today))
        assertEquals(l3, l3.adjust(split, today))
    }

    @Test fun checkSplitsStampsPerLotCheckedDate() = runBlocking {
        val file = File(temp.root, "splits.preferences_pb")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope) { file }
            val store = MarketStore(data) { today }
            val l1 = Lot("l1", "NVDA", 10.0, 1150.0, "2024-06-03")
            val l2 = Lot("l2", "NVDA", 40.0, 118.0, "2025-03-14")
            val l3 = Lot("l3", "NVDA", 5.0, 140.0, today.toString())
            store.addLot(l1); store.addLot(l2); store.addLot(l3)
            var calls = 0
            var fromSeen: LocalDate? = null
            val fakeYahoo = object : MarketData {
                override suspend fun quote(ticker: Ticker) = null
                override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) = emptyMap<String, Quote>()
                override suspend fun history(symbol: String, range: ChartRange) = null
                override suspend fun search(query: String) = emptyList<Ticker>()
                override suspend fun news() = emptyList<Article>()
                override suspend fun splits(symbol: String, from: LocalDate, zone: ZoneId, clock: Clock): List<SplitEvent> {
                    calls++; fromSeen = from
                    return listOf(SplitEvent("NVDA", "2024-06-10", 10.0, 1.0))
                }
            }
            val attempts = mutableMapOf<String, Pair<String, List<Lot>>>()
            checkSplits(store, fakeYahoo, clock, attempts)
            assertEquals(1, calls)
            assertEquals(LocalDate.of(2024, 6, 3), fromSeen)
            val after = store.state.first().lots.associateBy(Lot::id)
            assertEquals(today.toString(), after.getValue("l1").checkedDate)
            assertEquals(100.0, after.getValue("l1").shares, 0.0)
            assertEquals(today.toString(), after.getValue("l2").checkedDate)
            assertEquals(40.0, after.getValue("l2").shares, 0.0)
            assertNull(after.getValue("l3").checkedDate)
            // Re-running is a no-op
            checkSplits(store, fakeYahoo, clock, attempts)
            assertEquals(1, calls)
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun ytdUsesPerLotBasisAcrossJanFirst() {
        val lots = fixtureLots()
        val prior = YearEndClose(2025, "2025-12-31", 137.50, today.toString())
        val h = holding(nvda, lots, Quote(140.0, 138.15, emptyList(), 0), market, today, prior)
        assertEquals(22400.0, h.mark.value!!, 1e-9)
        assertEquals(-450.0, h.ytd!!.amount, 1e-9)
        assertEquals(22850.0, h.ytd.basis, 1e-9)
        assertFalse(h.openedThisYear)
        assertEquals(2580.0, h.open!!.amount, 1e-9)
        assertEquals(296.0, h.today!!.amount, 1e-9)
    }

    @Test fun ytdIsNullWhenPreYearLotsLackUsableClose() {
        val lots = fixtureLots()
        val q = Quote(140.0, 138.15, emptyList(), 0)
        assertNull(holding(nvda, lots, q, market, today, null).ytd)
        assertNull(holding(nvda, lots, q, market, today, YearEndClose(2024, "2024-12-31", 137.50, today.toString())).ytd)
        val splitAfterFetch = lots.map {
            if (it.id == "nvda-1") it.adjust(listOf(SplitEvent("NVDA", "2026-07-06", 2.0, 1.0)), today) else it
        }
        assertNull(holding(nvda, splitAfterFetch, q, market, today, YearEndClose(2025, "2025-12-31", 137.50, "2026-06-01")).ytd)
    }

    @Test fun ytdEqualsOpenWhenAllLotsThisYear() {
        val lots = listOf(
            Lot("1", "NVDA", 10.0, 130.0, "2026-01-15"),
            Lot("2", "NVDA", 20.0, 150.0, "2026-06-10"),
        )
        val h = holding(nvda, lots, Quote(160.0, 155.0, emptyList(), 0), market, today, null)
        assertTrue(h.openedThisYear)
        assertEquals(h.open, h.ytd)
    }

    @Test fun todayPnlSumsSameDayAndCarriedLots() {
        val lots = listOf(
            Lot("a", "NVDA", 10.0, 150.0, today.toString()),
            Lot("b", "NVDA", 20.0, 118.0, "2025-03-14"),
        )
        val q = Quote(147.0, 145.0, emptyList(), 0)
        val h = holding(nvda, lots, q, market, today, null)
        assertEquals(10.0, h.today!!.amount, 1e-9)
        assertEquals(4400.0, h.today.basis, 1e-9)
        assertEquals(10.0 / 4400.0 * 100.0, h.today.percent!!, 1e-6)
        assertTrue(h.mark.sameDay)
    }

    @Test fun sinceOpenIsAdditiveAndMatchesWatchlistRow() {
        val lots = fixtureLots()
        val q = Quote(140.0, 138.15, emptyList(), 0)
        val h = holding(nvda, lots, q, market, today, null)
        val expected = lots.sumOf { 140.0 * it.shares - it.totalCost }
        assertEquals(expected, h.open!!.amount, 1e-9)
        assertEquals(expected, returns(lots.mergedPosition(), q, market).unrealized!!, 1e-9)
    }

    @Test fun nullMarkNullsEverything() {
        val h = holding(nvda, fixtureLots(), null, market, today, null)
        assertNull(h.mark.value)
        assertNull(h.today)
        assertNull(h.ytd)
        assertNull(h.open)
        assertEquals("USD", h.currency)
    }

    @Test fun migratesEachPositionToOneLotPreservingEverything() {
        val split = AppliedSplit(SplitEvent("NVDA", "2024-06-10", 10.0, 1.0), 10.0, 1184.0, 100.0, 118.4)
        val pos = Position(100.0, 118.4, "2024-06-03", 11840.0, listOf(split), "NVDA:2024-06-10:10:1", "2026-12-08")
        val book = migrateLots(PositionBook(1, mapOf("NVDA" to pos)), listOf("NVDA"), today)
        assertEquals(1, book.lots.size)
        val lot = book.lots.single()
        assertEquals("v1-NVDA", lot.id)
        assertEquals("NVDA", lot.symbol)
        assertEquals(100.0, lot.shares, 0.0)
        assertEquals(118.4, lot.unitCost, 0.0)
        assertEquals("2024-06-03", lot.date)
        assertEquals(11840.0, lot.totalCost, 0.0)
        assertEquals(listOf(split), lot.history)
        assertEquals("NVDA:2024-06-10:10:1", lot.dismissed)
        assertEquals("2026-12-08", lot.checkedDate)
        assertNull(lot.basisDate)
    }

    @Test fun migrationFillsMissingOrInvalidDateWithToday() {
        for (bad in listOf("", "garbage", "2026-02-30", "2026-2-10")) {
            val pos = Position(10.0, 50.0, bad)
            val lot = migrateLots(PositionBook(1, mapOf("AMD" to pos)), listOf("AMD"), today).lots.single()
            assertEquals("Failed for '$bad'", today.toString(), lot.date)
            assertEquals(10.0, lot.shares, 0.0)
            assertEquals(50.0, lot.unitCost, 0.0)
        }
    }

    @Test fun migrationOrderFollowsWatchlistThenAlphabetical() {
        val v1 = PositionBook(1, mapOf(
            "TSLA" to Position(1.0, 1.0, "2025-01-02"),
            "NVDA" to Position(1.0, 1.0, "2025-01-02"),
            "AAPL" to Position(1.0, 1.0, "2025-01-02"),
            "VOO" to Position(1.0, 1.0, "2025-01-02"),
        ))
        val watchlist = listOf("VOO", "QQQ", "NVDA")
        val book = migrateLots(v1, watchlist, today)
        assertEquals(listOf("VOO", "NVDA", "AAPL", "TSLA"), book.lots.map(Lot::symbol))
    }

    @Test fun migrationIsIdempotentAndStoreWritesOnce() = runBlocking {
        val file = File(temp.root, "migrate_once.preferences_pb")
        val v1 = PositionBook(1, mapOf("NVDA" to Position(10.0, 100.0, "2025-01-02")))
        val v1Raw = Json.encodeToString(PositionBook.serializer(), v1)
        val v1Key = stringPreferencesKey("positions.v1")
        val v2Key = stringPreferencesKey("positions.v2")
        suspend fun open(block: suspend (androidx.datastore.core.DataStore<Preferences>, MarketStore) -> Unit) {
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            try {
                val data = PreferenceDataStoreFactory.create(scope = scope) { file }
                block(data, MarketStore(data) { today })
            } finally { scope.coroutineContext.job.cancelAndJoin() }
        }
        var derivedBefore: List<Lot>? = null
        var rawAfter1: String? = null
        open { data, store ->
            data.edit { it[v1Key] = v1Raw }
            derivedBefore = store.state.first().lots
            store.migratePositions(today)
            rawAfter1 = data.data.first()[v2Key]
            assertNotNull(rawAfter1)
            store.migratePositions(today)
            assertEquals(rawAfter1, data.data.first()[v2Key])
            store.migratePositions(today)
            assertEquals(rawAfter1, data.data.first()[v2Key])
            assertEquals(v1Raw, data.data.first()[v1Key])
            assertEquals(derivedBefore, store.state.first().lots)
        }
        open { _, store ->
            assertEquals(derivedBefore, store.state.first().lots)
        }
    }

    @Test fun corruptV2FallsBackWithoutCrashAndIsBackedUp() = runBlocking {
        val v1 = PositionBook(1, mapOf("NVDA" to Position(10.0, 100.0, "2025-01-02")))
        val v1Raw = Json.encodeToString(PositionBook.serializer(), v1)
        val v1Key = stringPreferencesKey("positions.v1")
        val v2Key = stringPreferencesKey("positions.v2")
        val corruptKey = stringPreferencesKey("positions.v2.corrupt")
        for ((idx, corrupt) in listOf("{broken", "[]", "42", """{"lots":5}""").withIndex()) {
            val file = File(temp.root, "corrupt_$idx.preferences_pb")
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            try {
                val data = PreferenceDataStoreFactory.create(scope = scope) { file }
                val store = MarketStore(data) { today }
                data.edit { it[v1Key] = v1Raw; it[v2Key] = corrupt }
                assertEquals(listOf("v1-NVDA"), store.state.first().lots.map(Lot::id))
                val added = Lot("new-1", "AMD", 5.0, 140.0, today.toString())
                store.addLot(added)
                assertEquals(corrupt, data.data.first()[corruptKey])
                assertEquals(listOf("v1-NVDA", "new-1"), store.state.first().lots.map(Lot::id))
            } finally { scope.coroutineContext.job.cancelAndJoin() }
        }
    }

    @Test fun futureVersionIsReadAndRewrittenAsV2() = runBlocking {
        val file = File(temp.root, "future_v3.preferences_pb")
        val v2Key = stringPreferencesKey("positions.v2")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope) { file }
            val store = MarketStore(data) { today }
            val rawV3 = """{"version":3,"lots":[{"id":"l1","symbol":"NVDA","shares":10.0,"unitCost":100.0,"date":"2025-01-02","totalCost":1000.0}],"futureKey":1}"""
            data.edit { it[v2Key] = rawV3 }
            assertEquals(1, store.state.first().lots.size)
            store.updateLot("l1") { it.copy(shares = 12.0, totalCost = 1200.0) }
            val rewritten = data.data.first()[v2Key]!!
            assertTrue(rewritten.contains("\"version\":2"))
            assertFalse(rewritten.contains("futureKey"))
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun compatPositionShimReplacesAllLotsOfSymbol() = runBlocking {
        val file = File(temp.root, "shim.preferences_pb")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope) { file }
            val store = MarketStore(data) { today }
            val lots = fixtureLots()
            store.addLot(Lot("a1", "AAPL", 10.0, 200.0, "2025-01-02"))
            lots.forEach { store.addLot(it) }
            store.saveYearEnd("NVDA", lots, YearEndClose(2025, "2025-12-31", 137.50, today.toString()))
            store.position("NVDA") { Position(5.0, 10.0, "2026-01-02") }
            val afterReplace = store.state.first().lots
            assertEquals(2, afterReplace.size)
            assertEquals("nvda-1", afterReplace[1].id)
            assertEquals(5.0, afterReplace[1].shares, 0.0)
            store.position("NVDA") { null }
            assertEquals(1, store.state.first().lots.size)
            assertFalse("NVDA" in store.state.first().yearEnds)
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun parseDecimalInputAcceptsLocaleSeparators() {
        assertEquals(12.5, parseDecimalInput("12.5")!!, 0.0)
        assertEquals(12.5, parseDecimalInput("12,5")!!, 0.0)
        assertNull(parseDecimalInput("１２"))
        assertEquals(12.5, parseDecimalInput("12，5")!!, 0.0)
        assertEquals(0.5, parseDecimalInput(".5")!!, 0.0)
        assertNull(parseDecimalInput("1,234.5"))
        assertNull(parseDecimalInput("-1"))
        assertNull(parseDecimalInput("1e3"))
        assertNull(parseDecimalInput(""))
    }

    @Test fun lotValidationBounds() {
        assertFalse(validShares("0"))
        assertTrue(validShares("0.000001"))
        assertFalse(validShares("0.0000001"))
        assertTrue(validShares("1000000000"))
        assertFalse(validShares("1000000001"))
        assertTrue(validCost("0"))
        assertTrue(validCost("10000000"))
        assertFalse(validCost("10000000.01"))
        assertTrue(validCost("1.123456"))
        assertFalse(validCost("1.1234567"))
        assertTrue(validDate(today, today))
        assertFalse(validDate(today.plusDays(1), today))
        assertFalse(validDate(LocalDate.of(1969, 12, 31), today))
    }

    @Test fun saveYearEndGuardsOnLots() = runBlocking {
        val file = File(temp.root, "ye_guard.preferences_pb")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope) { file }
            val store = MarketStore(data) { today }
            val l1 = Lot("l1", "NVDA", 10.0, 100.0, "2025-01-02")
            store.addLot(l1)
            val close = YearEndClose(2025, "2025-12-31", 137.50, today.toString())
            store.updateLot("l1") { it.copy(shares = 15.0, totalCost = 1500.0) }
            store.saveYearEnd("NVDA", listOf(l1), close)
            assertNull(store.state.first().yearEnds["NVDA"])
            val current = store.state.first().lots.filter { it.symbol == "NVDA" }
            store.saveYearEnd("NVDA", current, close)
            assertEquals(close, store.state.first().yearEnds["NVDA"])
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    // O1-O4 & D1-D5 (Addendum 2 §5.2)
    @Test fun moveLotPersistsAcrossReopen() = runBlocking {
        val file = File(temp.root, "order.preferences_pb")
        val a = Lot("a", "AAPL", 1.0, 1.0, "2025-01-02")
        val b = Lot("b", "MSFT", 1.0, 1.0, "2025-01-02")
        val c = Lot("c", "NVDA", 1.0, 1.0, "2025-01-02")
        val d = Lot("d", "VOO", 1.0, 1.0, "2025-01-02")
        suspend fun open(block: suspend (androidx.datastore.core.DataStore<Preferences>, MarketStore) -> Unit) {
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            try {
                val data = PreferenceDataStoreFactory.create(scope = scope) { file }
                block(data, MarketStore(data) { today })
            } finally { scope.coroutineContext.job.cancelAndJoin() }
        }
        open { _, store ->
            listOf(a, b, c, d).forEach { store.addLot(it) }
            store.moveLot("d", 0)
            assertEquals(listOf("d", "a", "b", "c"), store.state.first().lots.map(Lot::id))
        }
        open { data, store ->
            assertEquals(listOf("d", "a", "b", "c"), store.state.first().lots.map(Lot::id))
            store.moveLot("a", 99)
            assertEquals(listOf("d", "b", "c", "a"), store.state.first().lots.map(Lot::id))
            val rawBefore = data.data.first()[stringPreferencesKey("positions.v2")]
            store.moveLot("unknown", 0)
            assertEquals(rawBefore, data.data.first()[stringPreferencesKey("positions.v2")])
        }
    }

    @Test fun moveAcrossTickersIsGlobal() = runBlocking {
        val file = File(temp.root, "global_order.preferences_pb")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope) { file }
            val store = MarketStore(data) { today }
            val n1 = Lot("n1", "NVDA", 10.0, 100.0, "2024-06-03")
            val a1 = Lot("a1", "AAPL", 5.0, 200.0, "2025-01-02")
            val n2 = Lot("n2", "NVDA", 20.0, 120.0, "2025-03-14")
            listOf(n1, a1, n2).forEach { store.addLot(it) }
            val beforeMerged = store.state.first().positions.getValue("NVDA")
            store.moveLot("n2", 1)
            val after = store.state.first()
            assertEquals(listOf("n1", "n2", "a1"), after.lots.map(Lot::id))
            assertEquals(listOf("NVDA", "AAPL"), after.positions.keys.toList())
            assertEquals(beforeMerged, after.positions.getValue("NVDA"))
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun appendAddsAtEnd() = runBlocking {
        val file = File(temp.root, "append.preferences_pb")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope) { file }
            val store = MarketStore(data) { today }
            store.addLot(Lot("1", "NVDA", 10.0, 100.0, "2025-01-02"))
            store.addLot(Lot("2", "AMD", 5.0, 140.0, today.toString()))
            assertEquals("2", store.state.first().lots.last().id)
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun deleteOneOfSeveralLotsKeepsSymbolHeld() = runBlocking {
        val file = File(temp.root, "del_one.preferences_pb")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope) { file }
            val store = MarketStore(data) { today }
            val lots = fixtureLots()
            lots.forEach { store.addLot(it) }
            store.saveSnapshot { Snapshot(quotes = mapOf("NVDA" to Quote(140.0, 138.0, emptyList(), 1))) }
            store.saveYearEnd("NVDA", lots, YearEndClose(2025, "2025-12-31", 137.50, today.toString()))
            val removed = store.deleteLot("nvda-2")
            assertEquals(1 to lots[1], removed)
            val s = store.state.first()
            assertEquals(2, s.lots.size)
            assertTrue("NVDA" in s.yearEnds)
            assertNotNull(s.snapshot.quotes["NVDA"])
            assertEquals(120.0, s.positions.getValue("NVDA").shares, 0.0)
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun deleteLastLotOfSymbolCleansSideData() = runBlocking {
        val file = File(temp.root, "del_last.preferences_pb")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope) { file }
            val store = MarketStore(data) { today }
            store.editList { listOf(nvda) }
            val amdLot = Lot("amd-1", "AMD", 10.0, 140.0, "2025-01-02")
            store.addLot(amdLot)
            store.saveSnapshot { Snapshot(quotes = mapOf("AMD" to Quote(143.0, 140.0, emptyList(), 1))) }
            store.saveYearEnd("AMD", listOf(amdLot), YearEndClose(2025, "2025-12-31", 120.0, today.toString()))
            store.deleteLot("amd-1")
            val s = store.state.first()
            assertTrue(s.lots.isEmpty())
            assertFalse("AMD" in s.positions)
            assertFalse("AMD" in s.yearEnds)
            assertFalse("AMD" in s.snapshot.quotes)
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun undoRestoresSameIndexIdAndFields() = runBlocking {
        val file = File(temp.root, "undo.preferences_pb")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope) { file }
            val store = MarketStore(data) { today }
            val lots = fixtureLots().mapIndexed { i, l -> if (i == 1) l.copy(checkedDate = "2026-12-08") else l }
            lots.forEach { store.addLot(it) }
            val (idx, lot) = store.deleteLot("nvda-2")!!
            store.restoreLot(idx, lot)
            assertEquals(lots, store.state.first().lots)
            // D5: double undo is no-op
            store.restoreLot(idx, lot)
            assertEquals(lots, store.state.first().lots)
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun undoAfterOtherChangesClampsIndex() = runBlocking {
        val file = File(temp.root, "undo_clamp.preferences_pb")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope) { file }
            val store = MarketStore(data) { today }
            val lots = fixtureLots()
            lots.forEach { store.addLot(it) }
            val (idx2, lot2) = store.deleteLot("nvda-3")!!
            assertEquals(2, idx2)
            store.deleteLot("nvda-1")
            store.restoreLot(idx2, lot2)
            assertEquals(listOf("nvda-2", "nvda-3"), store.state.first().lots.map(Lot::id))
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    // Round 8i: T1-T15 (T8 = splitAdjustsOnlyLotsOlderThanTheSplit, T14 = migratesEachPositionToOneLotPreservingEverything)

    @Test fun cutoffIsMaxOfDateAndBasis() {
        assertEquals("2024-06-03", Lot("1", "NVDA", 10.0, 100.0, "2024-06-03", basisDate = null).splitCutoff)
        assertEquals("2026-12-09", Lot("2", "NVDA", 10.0, 100.0, "2024-06-03", basisDate = "2026-12-09").splitCutoff)
        assertEquals("2026-06-01", Lot("3", "NVDA", 10.0, 100.0, "2026-06-01", basisDate = "2026-03-01").splitCutoff)
        assertEquals("2024-06-03", Lot("4", "NVDA", 10.0, 100.0, "2024-06-03", basisDate = "garbage").splitCutoff)
    }

    @Test fun typedLotWithEarlierSplitStaysAsTyped() {
        val split = SplitEvent("NVDA", "2024-06-10", 10.0, 1.0)
        val lot = Lot("n", "NVDA", 10.0, 1184.0, "2024-06-03", basisDate = "2026-12-09")
        val adjusted = lot.adjust(listOf(split), today)
        assertEquals(lot, adjusted)
        assertEquals(10.0, adjusted.shares, 0.0)
        assertEquals(1184.0, adjusted.unitCost, 0.0)
        assertTrue(adjusted.history.isEmpty())
    }

    @Test fun laterSplitAfterBasisAdjustsAndKeepsTotal() {
        val split = SplitEvent("NVDA", "2024-06-10", 10.0, 1.0)
        val lot = Lot("n", "NVDA", 10.0, 1150.0, "2024-06-03", basisDate = "2024-06-05")
        val adjusted = lot.adjust(listOf(split), today)
        assertEquals(100.0, adjusted.shares, 0.0)
        assertEquals(115.0, adjusted.unitCost, 0.0)
        assertEquals(11500.0, adjusted.totalCost, 0.0)
        assertEquals(1, adjusted.history.size)
        assertEquals("2024-06-05", adjusted.basisDate)
    }

    @Test fun splitOnBasisDayIsNotApplied() {
        val split = SplitEvent("NVDA", "2024-06-10", 10.0, 1.0)
        val lot = Lot("n", "NVDA", 100.0, 118.0, "2024-06-03", basisDate = "2024-06-10")
        assertEquals(lot, lot.adjust(listOf(split), today))
    }

    @Test fun reverseSplitAfterBasis() {
        val rev = SplitEvent("XYZ", "2026-12-08", 1.0, 4.0)
        val lot = Lot("x1", "XYZ", 400.0, 2.50, "2026-01-05", basisDate = "2026-12-07")
        val adjusted = lot.adjust(listOf(rev), today)
        assertEquals(100.0, adjusted.shares, 0.0)
        assertEquals(10.0, adjusted.unitCost, 0.0)
        assertEquals(1000.0, adjusted.totalCost, 0.0)
        assertEquals(1, adjusted.history.size)
        assertEquals("2026-12-07", adjusted.basisDate)
        val sameDay = lot.copy(basisDate = "2026-12-08")
        assertEquals(sameDay, sameDay.adjust(listOf(rev), today))
    }

    @Test fun idempotentViaHistory() {
        val split = listOf(SplitEvent("NVDA", "2024-06-10", 10.0, 1.0))
        val lot = Lot("n", "NVDA", 10.0, 1150.0, "2024-06-03", basisDate = "2024-06-05")
        val a = lot.adjust(split, today)
        assertEquals(a, a.adjust(split, today))
    }

    @Test fun perLotIndependence() {
        val split = listOf(SplitEvent("NVDA", "2024-06-10", 10.0, 1.0))
        val older = Lot("n1", "NVDA", 10.0, 1150.0, "2024-06-03", basisDate = "2024-06-05")
        val newer = Lot("n2", "NVDA", 10.0, 1184.0, "2024-06-03", basisDate = "2026-12-09")
        val a1 = older.adjust(split, today)
        val a2 = newer.adjust(split, today)
        assertEquals(100.0, a1.shares, 0.0)
        assertEquals(115.0, a1.unitCost, 0.0)
        assertEquals(1, a1.history.size)
        assertEquals(newer, a2)
    }

    @Test fun enteredStampsBasisAndStoresVerbatim() {
        val prev = AppliedSplit(SplitEvent("NVDA", "2024-06-10", 10.0, 1.0), 10.0, 1150.0, 100.0, 115.0)
        val lot = Lot("n", "NVDA", 100.0, 115.0, "2024-06-03", 11500.0, listOf(prev), checkedDate = "2026-12-08")
        val edited = lot.entered(12.0, 1184.0, LocalDate.of(2026, 12, 9))
        assertEquals(12.0, edited.shares, 0.0)
        assertEquals(1184.0, edited.unitCost, 0.0)
        assertEquals(14208.0, edited.totalCost, 0.0)
        assertEquals("2026-12-09", edited.basisDate)
        assertNull(edited.checkedDate)
        assertEquals(listOf(prev), edited.history)
    }

    @Test fun redatedKeepsExistingBasis() {
        val split = SplitEvent("NVDA", "2024-06-10", 10.0, 1.0)
        val prev = AppliedSplit(SplitEvent("NVDA", "2021-07-20", 4.0, 1.0), 5.0, 600.0, 20.0, 150.0)
        val withBasis = Lot("n1", "NVDA", 20.0, 180.0, "2026-03-01", 3600.0, listOf(prev), checkedDate = "2026-12-08", basisDate = "2026-03-01")
        val redatedWithBasis = withBasis.redated("2024-06-03", today)
        assertEquals("2024-06-03", redatedWithBasis.date)
        assertEquals("2026-03-01", redatedWithBasis.basisDate)
        assertNull(redatedWithBasis.checkedDate)
        assertEquals(20.0, redatedWithBasis.shares, 0.0)
        assertEquals(180.0, redatedWithBasis.unitCost, 0.0)
        assertEquals(3600.0, redatedWithBasis.totalCost, 0.0)
        assertEquals(listOf(prev), redatedWithBasis.history)

        val legacy = Lot("n2", "NVDA", 20.0, 180.0, "2026-02-10", 3600.0, checkedDate = "2026-12-08", basisDate = null)
        val redatedLegacy = legacy.redated("2024-06-03", today)
        assertEquals("2024-06-03", redatedLegacy.date)
        assertEquals("2026-12-09", redatedLegacy.basisDate)
        assertNull(redatedLegacy.checkedDate)
        assertEquals(20.0, redatedLegacy.shares, 0.0)
        assertEquals(180.0, redatedLegacy.unitCost, 0.0)
        assertEquals(3600.0, redatedLegacy.totalCost, 0.0)
        assertEquals(redatedLegacy, redatedLegacy.adjust(listOf(split), today))
    }

    @Test fun jsonRoundTripAndOldJson() {
        val oldJson = """{"version":2,"lots":[{"id":"l1","symbol":"NVDA","shares":10.0,"unitCost":1150.0,"date":"2024-06-03","totalCost":11500.0,"history":[],"dismissed":null,"checkedDate":"2026-12-08"}]}"""
        val decodedOld = requireNotNull(decodeLots(oldJson))
        assertEquals(1, decodedOld.lots.size)
        val oldLot = decodedOld.lots.single()
        assertNull(oldLot.basisDate)
        assertEquals("l1", oldLot.id)
        assertEquals(10.0, oldLot.shares, 0.0)
        assertEquals(1150.0, oldLot.unitCost, 0.0)
        assertEquals("2024-06-03", oldLot.date)
        assertEquals("2026-12-08", oldLot.checkedDate)

        val withBasis = Lot("l2", "NVDA", 10.0, 1184.0, "2024-06-03", basisDate = "2026-12-09")
        val encoded = encodeLots(LotBook(lots = listOf(withBasis)))
        assertTrue(encoded.contains("\"basisDate\""))
        assertEquals(LotBook(lots = listOf(withBasis)), decodeLots(encoded))
    }

    @Test fun checkSplitsSkipsLotsSavedToday() = runBlocking {
        val file1 = File(temp.root, "skip_today.preferences_pb")
        val scope1 = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope1) { file1 }
            val store = MarketStore(data) { today }
            val lot = Lot("n1", "NVDA", 10.0, 1184.0, "2024-06-03", basisDate = today.toString())
            store.addLot(lot)
            var calls = 0
            val fakeYahoo = object : MarketData {
                override suspend fun quote(ticker: Ticker) = null
                override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) = emptyMap<String, Quote>()
                override suspend fun history(symbol: String, range: ChartRange) = null
                override suspend fun search(query: String) = emptyList<Ticker>()
                override suspend fun news() = emptyList<Article>()
                override suspend fun splits(symbol: String, from: LocalDate, zone: ZoneId, clock: Clock): List<SplitEvent> {
                    calls++
                    return listOf(SplitEvent("NVDA", "2024-06-10", 10.0, 1.0))
                }
            }
            checkSplits(store, fakeYahoo, clock, mutableMapOf())
            assertEquals(0, calls)
            assertEquals(lot, store.state.first().lots.single())
        } finally { scope1.coroutineContext.job.cancelAndJoin() }

        val file2 = File(temp.root, "due_basis.preferences_pb")
        val scope2 = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope2) { file2 }
            val store = MarketStore(data) { today }
            val lot = Lot("n2", "NVDA", 10.0, 1150.0, "2024-06-03", basisDate = "2024-06-05")
            store.addLot(lot)
            var calls = 0
            var fromSeen: LocalDate? = null
            val fakeYahoo = object : MarketData {
                override suspend fun quote(ticker: Ticker) = null
                override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) = emptyMap<String, Quote>()
                override suspend fun history(symbol: String, range: ChartRange) = null
                override suspend fun search(query: String) = emptyList<Ticker>()
                override suspend fun news() = emptyList<Article>()
                override suspend fun splits(symbol: String, from: LocalDate, zone: ZoneId, clock: Clock): List<SplitEvent> {
                    calls++; fromSeen = from
                    return listOf(SplitEvent("NVDA", "2024-06-10", 10.0, 1.0))
                }
            }
            checkSplits(store, fakeYahoo, clock, mutableMapOf())
            assertEquals(1, calls)
            assertEquals(LocalDate.of(2024, 6, 5), fromSeen)
            val saved = store.state.first().lots.single()
            assertEquals(100.0, saved.shares, 0.0)
            assertEquals(115.0, saved.unitCost, 0.0)
            assertEquals(11500.0, saved.totalCost, 0.0)
            assertEquals("2024-06-05", saved.basisDate)
            assertEquals(today.toString(), saved.checkedDate)
            assertEquals(1, saved.history.size)
        } finally { scope2.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun checkSplitsLaterSplitAcrossDays() = runBlocking {
        val file = File(temp.root, "later_split.preferences_pb")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val day1 = LocalDate.of(2026, 12, 7)
            val day2 = LocalDate.of(2026, 12, 9)
            val clock1 = Clock.fixed(day1.atTime(12, 0).atZone(eastern).toInstant(), eastern)
            val clock2 = Clock.fixed(day2.atTime(12, 0).atZone(eastern).toInstant(), eastern)
            val data = PreferenceDataStoreFactory.create(scope = scope) { file }
            val store = MarketStore(data) { day1 }
            // Lot A saved day before (basis 12-06): due on day 1, future event ignored, checkedDate stamped 12-07.
            val priorBasis = Lot("n1", "NVDA", 20.0, 180.0, "2026-02-10", basisDate = "2026-12-06")
            // Lot B saved on day 1 (basis 12-07): not due on day 1, due on day 2 after 12-08 split.
            val day1Basis = Lot("n2", "NVDA", 20.0, 180.0, "2026-02-10", basisDate = "2026-12-07")
            store.addLot(priorBasis)
            store.addLot(day1Basis)
            val fakeYahoo = object : MarketData {
                override suspend fun quote(ticker: Ticker) = null
                override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) = emptyMap<String, Quote>()
                override suspend fun history(symbol: String, range: ChartRange) = null
                override suspend fun search(query: String) = emptyList<Ticker>()
                override suspend fun news() = emptyList<Article>()
                override suspend fun splits(symbol: String, from: LocalDate, zone: ZoneId, clock: Clock) =
                    listOf(SplitEvent("NVDA", "2026-12-08", 2.0, 1.0))
            }
            val attempts = mutableMapOf<String, Pair<String, List<Lot>>>()
            checkSplits(store, fakeYahoo, clock1, attempts)
            val afterDay1 = store.state.first().lots.associateBy(Lot::id)
            assertEquals(20.0, afterDay1.getValue("n1").shares, 0.0)
            assertEquals(180.0, afterDay1.getValue("n1").unitCost, 0.0)
            assertEquals("2026-12-07", afterDay1.getValue("n1").checkedDate)
            assertTrue(afterDay1.getValue("n1").history.isEmpty())
            assertEquals(day1Basis, afterDay1.getValue("n2"))

            checkSplits(store, fakeYahoo, clock2, attempts)
            val afterDay2 = store.state.first().lots.associateBy(Lot::id)
            for (id in listOf("n1", "n2")) {
                val lot = afterDay2.getValue(id)
                assertEquals(40.0, lot.shares, 0.0)
                assertEquals(90.0, lot.unitCost, 0.0)
                assertEquals(3600.0, lot.totalCost, 0.0)
                assertEquals("2026-12-09", lot.checkedDate)
                assertEquals(1, lot.history.size)
            }
            assertEquals("2026-12-06", afterDay2.getValue("n1").basisDate)
            assertEquals("2026-12-07", afterDay2.getValue("n2").basisDate)

            val snapshot = store.state.first().lots
            checkSplits(store, fakeYahoo, clock2, attempts)
            assertEquals(snapshot, store.state.first().lots)
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }

    @Test fun shimKeepsBasisForSingleLot() = runBlocking {
        val file = File(temp.root, "shim_basis.preferences_pb")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope) { file }
            val store = MarketStore(data) { today }
            store.addLot(Lot("n1", "NVDA", 10.0, 100.0, "2024-06-03", basisDate = "2026-12-07"))
            store.position("NVDA") { it!!.copy(shares = 5.0, totalCost = 500.0) }
            val single = store.state.first().lots.single()
            assertEquals(5.0, single.shares, 0.0)
            assertEquals("2026-12-07", single.basisDate)

            // Multi-lot symbol collapses to null basisDate
            store.addLot(Lot("n2", "NVDA", 5.0, 120.0, "2025-03-14", basisDate = "2026-12-08"))
            store.position("NVDA") { it!!.copy(shares = 12.0, totalCost = 1200.0) }
            val collapsed = store.state.first().lots.single()
            assertEquals(12.0, collapsed.shares, 0.0)
            assertNull(collapsed.basisDate)
        } finally { scope.coroutineContext.job.cancelAndJoin() }
    }
}
