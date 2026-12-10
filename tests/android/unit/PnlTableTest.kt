package info.zhuoyin.marketviewer

import androidx.datastore.preferences.core.*
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PnlTableTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun orderWidthsAndVisibilityNormalize() {
        val prefs = PnlTablePrefs(99, listOf("future", "price", "price", "symbol"),
            setOf("symbol", "avg_cost", "future"), mapOf("price" to 999, "shares" to -5, "symbol" to 76, "future" to 1),
            "future", true).normalized()
        assertEquals(listOf("symbol","price","shares","avg_cost","market_value","today_pnl","today_pct",
            "ytd_pnl","ytd_pct","open_pnl","open_pct"), prefs.order)
        assertEquals(setOf("avg_cost"), prefs.hidden)
        assertEquals(mapOf("price" to 148, "shares" to 52), prefs.widthsDp)
        assertEquals("market_value", prefs.sortColumn)
        assertFalse(prefs.sortAscending)
        assertEquals(1, prefs.version)
        assertEquals(prefs, prefs.normalized())
    }

    @Test fun activeSortAlwaysVisible() {
        val initial = PnlTablePrefs().sort(PnlColumn.OPEN_PCT)
        assertTrue(initial.sortAscending)
        assertFalse(initial.sort(PnlColumn.OPEN_PCT).sortAscending)
        val fallback = initial.toggle(PnlColumn.OPEN_PCT).normalized()
        assertEquals("market_value", fallback.sortColumn)
        assertFalse(fallback.sortAscending)
        val symbol = fallback.toggle(PnlColumn.MARKET_VALUE).normalized()
        assertEquals("symbol", symbol.sortColumn)
        assertTrue(symbol.sortAscending)
    }

    @Test fun storeSurvivesReopenAndCorruptValues() = runBlocking {
        val file = File(temp.root, "pnl.preferences_pb")
        val wanted = PnlTablePrefs().move(PnlColumn.YTD_PCT, "shares").toggle(PnlColumn.AVG_COST)
            .resize(PnlColumn.MARKET_VALUE, 120).sort(PnlColumn.TODAY_PCT)
        for (stage in 0..2) {
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            try {
                val data = PreferenceDataStoreFactory.create(scope = scope) { file }
                val store = MarketStore(data)
                when (stage) {
                    0 -> {
                        assertEquals(PnlTablePrefs(), store.state.first().pnlTable)
                        store.updatePnlTable { wanted }
                    }
                    1 -> {
                        assertEquals(wanted, store.state.first().pnlTable)
                        data.edit { it[stringPreferencesKey("pnlTable.v1")] = "{broken" }
                    }
                    2 -> {
                        assertEquals(PnlTablePrefs(), store.state.first().pnlTable)
                        store.updatePnlTable { it.sort(PnlColumn.SYMBOL) }
                        assertEquals("symbol", store.state.first().pnlTable.sortColumn)
                    }
                }
            } finally { scope.coroutineContext.job.cancelAndJoin() }
        }
    }

    @Test fun rawMetricsSortIndependentlyWithMissingLastAndAlphabeticalTies() {
        val date = LocalDate.parse("2026-12-09")
        fun row(symbol: String, qty: Double, cost: Double, price: Double?, prev: Double, year: Double?) =
            holding(Ticker(symbol, symbol), Position(qty, cost, "2025-01-03"),
                price?.let { Quote(it, prev, emptyList(), 0) }, null, date,
                year?.let { YearEndClose(2025, "2025-12-31", it, date.toString()) })
        val a = row("A", 100.0, 98.0, 100.0, 99.0, 97.0)
        val b = row("B", 1.0, 4.0, 10.0, 8.0, 6.0)
        val z = row("Z", 25.0, 0.0, null, 0.0, null)
        val rows = listOf(z, b, a.copy(ticker = Ticker("C", "")), a)
        val ascending = listOf("ABCZ","BZAC","ZBAC","BACZ","BACZ","BACZ","ACBZ","BACZ","ACBZ","BACZ","ACBZ")
        val descending = listOf("ZCBA","ACZB","ACBZ","ACBZ","ACBZ","ACBZ","BACZ","ACBZ","BACZ","ACBZ","BACZ")
        for ((i, col) in PnlColumn.entries.withIndex()) for (asc in listOf(true, false)) {
            val actual = PnlTablePrefs(sortColumn = col.id, sortAscending = asc).sorted(rows).joinToString("") { it.ticker.symbol }
            assertEquals("${col.id} ascending=$asc", (if (asc) ascending else descending)[i], actual)
        }
    }

    @Test fun formattingPreservesSignsAndNativeCurrencyAtBothScales() {
        assertEquals(listOf("12.345678","12.3457","12.35","12"), PnlColumn.SHARES.formats(12.345678,"USD",false))
        assertEquals("-CA$1.23M", PnlColumn.OPEN_PNL.formats(-1234567.0,"CAD",false).last())
        assertEquals("-CA$123.46万", PnlColumn.OPEN_PNL.formats(-1234567.0,"CAD",true).last())
        assertEquals("+12K%", PnlColumn.YTD_PCT.formats(12345.0,"USD",false).last())
        assertEquals("0.00%", PnlColumn.OPEN_PCT.formats(0.0,"USD",true).first())
    }
}
