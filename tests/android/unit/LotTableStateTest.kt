package info.zhuoyin.marketviewer

import java.time.LocalDate
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class LotTableStateTest {
    private val lotA = Lot("a", "NVDA", 10.0, 100.0, "2025-01-02")
    private val lotB = Lot("b", "AAPL", 5.0, 200.0, "2025-03-14")

    @Test fun ordinalsFollowCommittedOrderWithinEachSymbol() {
        val second = lotA.copy(id = "second")
        val lots = listOf(lotA, lotB, second)
        assertEquals(mapOf("a" to (1 to 2), "b" to (1 to 1), "second" to (2 to 2)), lotOrdinals(lots))
        assertEquals(1 to 2, lotOrdinals(lots.reversed()).getValue("second"))
        assertEquals(1 to 1, lotOrdinals(lots.drop(1)).getValue("second"))
    }

    @Test fun entryRowIsAlwaysLast() {
        val lotSets = listOf(emptyList(), listOf(lotA), listOf(lotA, lotB))
        val draftSets = listOf(
            emptyList(),
            listOf(Draft("d1", "AMD")),
            listOf(Draft("d1", "AMD"), Draft("d2", "TSLA")),
        )
        for (lots in lotSets) for (drafts in draftSets) {
            val rows = LotTableState(drafts = drafts).rows(lots)
            assertEquals(TableRow.Entry, rows.last())
            assertEquals(1, rows.count { it is TableRow.Entry })
        }
    }

    @Test fun pickConvertsEntryToDraftAndAppendsFreshEntry() {
        val next = LotTableState().pick("AMD", "k1")
        assertEquals(EntryState(), next.entry)
        val rows = next.rows(listOf(lotA))
        assertEquals(3, rows.size)
        assertEquals(TableRow.LotRow(lotA), rows[0])
        assertEquals(TableRow.DraftRow(Draft("k1", "AMD")), rows[1])
        assertEquals(TableRow.Entry, rows[2])
    }

    @Test fun pickCarriesAlreadyTypedValues() {
        val start = LotTableState(entry = EntryState(cost = "142.5", shares = "10", date = "2026-02-10"))
        val next = start.pick("AMD", "k1")
        assertEquals(Draft("k1", "AMD", cost = "142.5", shares = "10", date = "2026-02-10"), next.drafts.single())
        assertEquals(EntryState(), next.entry)
    }

    @Test fun repeatedPicksStackDraftsInOrder() {
        val s = LotTableState().pick("AMD", "k1").pick("NVDA", "k2")
        assertEquals(listOf("AMD", "NVDA"), s.drafts.map(Draft::symbol))
        assertEquals(TableRow.Entry, s.rows(emptyList()).last())
    }

    @Test fun duplicateTickerAllowed() {
        val s = LotTableState().pick("NVDA", "k1").edit("k1") { it.copy(cost = "140", shares = "5") }
        assertTrue(s.rows(listOf(lotA)).any { it is TableRow.DraftRow && it.draft.symbol == "NVDA" })
        val (lot, after) = s.commit("k1", { LocalDate.of(2026, 12, 9) }, { "new-nvda" })
        assertNotNull(lot)
        assertEquals("NVDA", lot!!.symbol)
        assertEquals("new-nvda", lot.id)
        assertNotEquals(lotA.id, lot.id)
        assertTrue(after.drafts.isEmpty())
    }

    @Test fun commitRequiresValidCostAndShares() {
        val today = { _: String -> LocalDate.of(2026, 12, 9) }
        val s0 = LotTableState().pick("AMD", "k1")
        assertNull(s0.commit("k1", today) { "id" }.first)
        val s1 = s0.edit("k1") { it.copy(cost = "0", shares = "") }
        assertNull(s1.commit("k1", today) { "id" }.first)
        val s2 = s0.edit("k1") { it.copy(cost = "0", shares = "10") }
        val lot2 = s2.commit("k1", today) { "id" }.first!!
        assertEquals(0.0, lot2.unitCost, 0.0)
        assertEquals(10.0, lot2.shares, 0.0)
        val s3 = s0.edit("k1") { it.copy(cost = "1,5", shares = "2") }
        val lot3 = s3.commit("k1", today) { "id" }.first!!
        assertEquals(1.5, lot3.unitCost, 0.0)
        assertEquals(2.0, lot3.shares, 0.0)
        val s4 = s0.edit("k1") { it.copy(cost = "10", shares = "0") }
        assertNull(s4.commit("k1", today) { "id" }.first)
    }

    @Test fun commitDefaultsDateToTodayPerSymbol() {
        val today = { sym: String -> if (sym == "SHOP.TO") LocalDate.of(2026, 12, 10) else LocalDate.of(2026, 12, 9) }
        val s1 = LotTableState().pick("AMD", "k1").edit("k1") { it.copy(cost = "100", shares = "5") }
        assertEquals("2026-12-09", s1.commit("k1", today) { "id1" }.first!!.date)
        val s2 = LotTableState().pick("SHOP.TO", "k2").edit("k2") { it.copy(cost = "100", shares = "5") }
        assertEquals("2026-12-10", s2.commit("k2", today) { "id2" }.first!!.date)
        val s3 = LotTableState().pick("AMD", "k3").edit("k3") { it.copy(cost = "100", shares = "5", date = "2026-02-10") }
        assertEquals("2026-02-10", s3.commit("k3", today) { "id3" }.first!!.date)
    }

    @Test fun commitRemovesDraftAndKeepsEntryLast() {
        val s = LotTableState().pick("AMD", "k1").edit("k1") { it.copy(cost = "142.5", shares = "10") }
        val (lot, after) = s.commit("k1", { LocalDate.of(2026, 12, 9) }, { "l-amd" })
        assertNotNull(lot)
        assertTrue(after.drafts.isEmpty())
        val rows = after.rows(listOf(lotA, lot!!))
        assertEquals(listOf(TableRow.LotRow(lotA), TableRow.LotRow(lot), TableRow.Entry), rows)
    }

    @Test fun discardDraftHasNoSideEffect() {
        val s = LotTableState().pick("AMD", "k1").discard("k1")
        assertTrue(s.drafts.isEmpty())
        assertEquals(listOf(TableRow.Entry), s.rows(emptyList()))
    }

    @Test fun stateSurvivesSaver() {
        val original = LotTableState(
            drafts = listOf(Draft("k1", "AMD", "142.5", "10", "2026-02-10")),
            entry = EntryState(cost = "50", shares = "", date = null),
        )
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val encoded = json.encodeToString(original)
        val restored = json.decodeFromString<LotTableState>(encoded)
        assertEquals(original, restored)
    }
}
