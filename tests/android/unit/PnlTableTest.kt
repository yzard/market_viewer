package info.zhuoyin.marketviewer

import androidx.datastore.preferences.core.*
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PnlTableTest {
    @get:Rule val temp = TemporaryFolder()

    private val d11 = listOf(
        "symbol", "shares", "avg_cost", "price", "market_value",
        "today_pnl", "today_pct", "ytd_pnl", "ytd_pct", "open_pnl", "open_pct",
    )
    private val d12 = listOf(
        "symbol", "shares", "avg_cost", "open_date", "price", "market_value",
        "today_pnl", "today_pct", "ytd_pnl", "ytd_pct", "open_pnl", "open_pct",
    )

    private fun jsonArray(ids: List<String>) = ids.joinToString(",", "[", "]") { "\"$it\"" }

    @Test fun taxTableLayoutsKeepOnlyTheirOwnColumns() {
        for (table in listOf(PortfolioTable.TAXABLE, PortfolioTable.RETIREMENT)) {
            val defaults = table.defaults()
            assertEquals(listOf("symbol","shares","avg_cost","open_pnl","open_pct"), defaults.order.take(5))
            val edited = defaults.move(PnlColumn.OPEN_PCT, "shares").toggle(PnlColumn.OPEN_PNL)
                .resize(PnlColumn.SHARES, 88).sort(PnlColumn.OPEN_PCT)
            assertEquals(edited, PnlTablePrefs.decode(PnlTablePrefs.encode(edited), table))
            assertEquals(defaults, PnlTablePrefs.decode("{broken", table))
            val hidden = edited.toggle(PnlColumn.OPEN_PCT).normalized()
            assertEquals(table.primarySort.id, hidden.sortColumn)
            assertEquals("symbol", hidden.toggle(table.primarySort).normalized().sortColumn)
            assertEquals(defaults, defaults.copy(order = listOf("today_pct", "unknown_column")).normalized())
        }
        assertEquals("$1.23", PnlColumn.TOTAL_TAX.formats(1.23, "USD", false).first())
        assertFalse("total_tax" in PortfolioTable.RETIREMENT.ids)
        assertFalse("ira_tax" in PortfolioTable.TAXABLE.ids)
    }

    @Test fun additionalTaxColumnsAreOptionalAndMigrateWithoutChangingPriorChoices() {
        for (table in listOf(PortfolioTable.TAXABLE, PortfolioTable.RETIREMENT)) {
            val defaults = table.defaults()
            assertTrue(defaults.order.containsAll(listOf("open_date","price","market_value")))
            val old = defaults.copy(order=defaults.order - table.optional, hidden=setOf("shares"))
            val restored = PnlTablePrefs.decode(PnlTablePrefs.encode(old),table)
            assertEquals(setOf("shares") + table.optional, restored.hidden)
            val visible = restored.toggle(PnlColumn.OPEN_DATE).toggle(PnlColumn.PRICE)
            assertEquals(visible,PnlTablePrefs.decode(PnlTablePrefs.encode(visible),table))
        }
        val tax = PortfolioTable.TAXABLE.defaults().sort(PnlColumn.CITY_TAX)
        assertEquals("total_tax",tax.forResidence(Residence.NewYork).sortColumn)
        assertFalse("state_tax" in tax.forResidence(Residence.FederalOnly).order)
        assertTrue("city_tax" in tax.forResidence(Residence.NewYorkCity).order)
    }

    @Test fun taxTableKeepsLotPriceAndUsesExactWeightedBasisForTotal() {
        val first = Lot("first","ABC",3.0,1.23,"2024-01-01",totalCost=3.70)
        val second = Lot("second","ABC",1.0,6.30,"2026-01-01")
        fun row(lots: List<Lot>) = holding(Ticker("ABC","ABC"), lots, Quote(5.0,4.0,emptyList(),1,currency="USD"),
            null, LocalDate.of(2026,12,18), null)
        val total = PortfolioLine(row(listOf(first, second)).copy(tax=TaxShare(1.0,2.0,0.0,0.0,0.0,0.0)),0,true,null)
        val lot = PortfolioLine(row(listOf(first)),1,true,null)
        assertEquals(1.23, lot.value(PnlColumn.AVG_COST))
        assertEquals(2.50, total.value(PnlColumn.AVG_COST))
        assertEquals(4.0, total.value(PnlColumn.SHARES))
        assertEquals(100.0, total.value(PnlColumn.OPEN_PCT))
        assertEquals(3.0, total.value(PnlColumn.TOTAL_TAX))
        val lower = total.holding.copy(tax=TaxShare(0.0,0.5,0.0,0.0,0.0,0.0))
        assertEquals(listOf(total.holding,lower,lot.holding),
            PortfolioTable.TAXABLE.defaults().sorted(listOf(lot.holding,lower,total.holding)))
    }

    @Test fun orderWidthsAndVisibilityNormalize() {
        val prefs = PnlTablePrefs(99, listOf("future", "price", "price", "symbol"),
            setOf("symbol", "avg_cost", "future"), mapOf("price" to 999, "shares" to -5, "symbol" to 76, "future" to 1),
            "future", true).normalized()
        assertEquals(listOf("symbol","price","shares","avg_cost","open_date","market_value","today_pnl","today_pct",
            "ytd_pnl","ytd_pct","open_pnl","open_pct"), prefs.order)
        assertEquals(setOf("avg_cost"), prefs.hidden)
        assertEquals(mapOf("price" to 148, "shares" to 52), prefs.widthsDp)
        assertEquals("market_value", prefs.sortColumn)
        assertFalse(prefs.sortAscending)
        assertEquals(2, prefs.version)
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
                        store.updateTable(PortfolioTable.RETURNS) { wanted }
                    }
                    1 -> {
                        assertEquals(wanted, store.state.first().pnlTable)
                        data.edit { it[stringPreferencesKey("pnlTable.v1")] = "{broken" }
                    }
                    2 -> {
                        assertEquals(PnlTablePrefs(), store.state.first().pnlTable)
                        store.updateTable(PortfolioTable.RETURNS) { it.sort(PnlColumn.SYMBOL) }
                        assertEquals("symbol", store.state.first().pnlTable.sortColumn)
                    }
                }
            } finally { scope.coroutineContext.job.cancelAndJoin() }
        }
    }

    @Test fun rawMetricsSortIndependentlyWithMissingLastAndAlphabeticalTies() {
        val date = LocalDate.parse("2026-12-09")
        fun row(symbol: String, qty: Double, cost: Double, price: Double?, prev: Double, year: Double?) =
            holding(Ticker(symbol, symbol), listOf(Lot("v1-$symbol", symbol, qty, cost, "2025-01-03")),
                price?.let { Quote(it, prev, emptyList(), 0) }, null, date,
                year?.let { YearEndClose(2025, "2025-12-31", it, date.toString()) })
        val a = row("A", 100.0, 98.0, 100.0, 99.0, 97.0)
        val b = row("B", 1.0, 4.0, 10.0, 8.0, 6.0)
        val z = row("Z", 25.0, 0.0, null, 0.0, null)
        val rows = listOf(z, b, a.copy(ticker = Ticker("C", "")), a)
        val ascending = listOf("ABCZ","BZAC","ZBAC","ABCZ","BACZ","BACZ","BACZ","ACBZ","BACZ","ACBZ","BACZ","ACBZ")
        val descending = listOf("ZCBA","ACZB","ACBZ","ABCZ","ACBZ","ACBZ","ACBZ","BACZ","ACBZ","BACZ","ACBZ","BACZ")
        for ((i, col) in PnlColumn.returnsColumns.withIndex()) for (asc in listOf(true, false)) {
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

    @Test fun defaultsIncludeOpenDateAfterAvgCost() {
        assertEquals(d12, PnlColumn.defaults)
        assertEquals("open_date", PnlColumn.OPEN_DATE.id)
        assertEquals(96, PnlColumn.OPEN_DATE.defaultWidth)
        assertEquals(64, PnlColumn.OPEN_DATE.minWidth)
        assertEquals(140, PnlColumn.OPEN_DATE.maxWidth)
        assertEquals(2, PnlTablePrefs().version)
        assertEquals(PnlTablePrefs(), PnlTablePrefs().normalized())
        assertEquals(R.string.pnl_col_open_date, PnlColumn.OPEN_DATE.label)
    }

    @Test fun migratesV1LayoutsInsertingOpenDateAfterAvgCost() {
        val m5In = listOf("symbol","avg_cost","today_pct","shares","price","market_value","today_pnl","ytd_pnl","ytd_pct","open_pnl","open_pct")
        val m5Out = listOf("symbol","avg_cost","open_date","today_pct","shares","price","market_value","today_pnl","ytd_pnl","ytd_pct","open_pnl","open_pct")
        val m6In = listOf("symbol","shares","price","market_value","today_pnl","today_pct","ytd_pnl","ytd_pct","open_pnl","open_pct","avg_cost")
        val m6Out = m6In + "open_date"
        val m7In = listOf("symbol","today_pct","shares","avg_cost","price","market_value","today_pnl","ytd_pnl","ytd_pct","open_pnl","open_pct")
        val m7Out = listOf("symbol","today_pct","shares","avg_cost","open_date","price","market_value","today_pnl","ytd_pnl","ytd_pct","open_pnl","open_pct")
        val m8Out = listOf("symbol","price","shares","avg_cost","open_date","market_value","today_pnl","today_pct","ytd_pnl","ytd_pct","open_pnl","open_pct")
        val m9In = listOf("symbol","shares","open_date","avg_cost","price","market_value","today_pnl","today_pct","ytd_pnl","ytd_pct","open_pnl","open_pct")
        val m11In = d12.filterNot { it == "open_date" } + "open_date"

        data class Case(val name: String, val raw: String?, val expected: PnlTablePrefs)
        val cases = listOf(
            Case("M1", null, PnlTablePrefs()),
            Case("M2", """{"sortColumn":"symbol","sortAscending":true}""", PnlTablePrefs(sortColumn = "symbol", sortAscending = true)),
            Case("M3", """{"order":${jsonArray(d11)}}""", PnlTablePrefs()),
            Case("M4", """{"version":1,"order":${jsonArray(d11)}}""", PnlTablePrefs()),
            Case("M5", """{"order":${jsonArray(m5In)}}""", PnlTablePrefs(order = m5Out)),
            Case("M6", """{"order":${jsonArray(m6In)}}""", PnlTablePrefs(order = m6Out)),
            Case("M7", """{"order":${jsonArray(m7In)},"hidden":["avg_cost"],"widthsDp":{"market_value":116},"sortColumn":"today_pct","sortAscending":false}""",
                PnlTablePrefs(order = m7Out, hidden = setOf("avg_cost"), widthsDp = mapOf("market_value" to 116), sortColumn = "today_pct", sortAscending = false)),
            Case("M8", """{"order":["symbol","price","shares"]}""", PnlTablePrefs(order = m8Out)),
            Case("M9", """{"order":${jsonArray(m9In)}}""", PnlTablePrefs(order = m9In)),
            Case("M10", """{"order":${jsonArray(d11)},"hidden":["open_date"],"widthsDp":{"open_date":120}}""", PnlTablePrefs()),
            Case("M11", """{"version":2,"order":${jsonArray(m11In)}}""", PnlTablePrefs(order = m11In)),
            Case("M12", """{"version":2,"order":${jsonArray(d12)},"hidden":["open_date"]}""", PnlTablePrefs(hidden = setOf("open_date"))),
            Case("M13", """{"version":2,"order":${jsonArray(d12)},"hidden":["open_date"],"sortColumn":"open_date","sortAscending":true}""",
                PnlTablePrefs(hidden = setOf("open_date"), sortColumn = "market_value", sortAscending = false)),
            Case("M14", """{"version":2,"order":${jsonArray(d11)}}""", PnlTablePrefs(order = d11 + "open_date")),
            Case("M15", """{"version":99,"order":${jsonArray(listOf("dividend") + d12)},"hidden":["dividend"],"futureKey":1}""", PnlTablePrefs()),
            Case("M16", """{"version":0,"order":${jsonArray(d11)}}""", PnlTablePrefs()),
            Case("M17a", "{broken", PnlTablePrefs()),
            Case("M17b", "[]", PnlTablePrefs()),
            Case("M17c", "42", PnlTablePrefs()),
            Case("M17d", "\"x\"", PnlTablePrefs()),
            Case("M17e", """{"version":"two"}""", PnlTablePrefs()),
            Case("M17f", """{"order":5}""", PnlTablePrefs()),
            Case("M18", """{"version":2,"order":${jsonArray(d12)},"sortColumn":"open_date","sortAscending":false}""",
                PnlTablePrefs(sortColumn = "open_date", sortAscending = false)),
        )
        for (c in cases) {
            val actual = PnlTablePrefs.decode(c.raw, PortfolioTable.RETURNS)
            assertEquals(c.name, c.expected, actual)
            assertEquals("${c.name} version", 2, actual.version)
            assertEquals("${c.name} idempotent", actual, actual.normalized())
            val encoded = PnlTablePrefs.encode(actual)
            assertEquals("${c.name} round-trip", actual, PnlTablePrefs.decode(encoded, PortfolioTable.RETURNS))
            val obj = Json.parseToJsonElement(encoded).jsonObject
            assertEquals("${c.name} encoded version", "2", obj["version"]?.jsonPrimitive?.content)
            assertEquals("${c.name} encoded order len", 12, obj["order"]?.jsonArray?.size)
        }
    }

    @Test fun storeMigratesLegacyPayloadOnceAndRespectsLaterHide() = runBlocking {
        val file = File(temp.root, "pnl_migrate.preferences_pb")
        val m7In = listOf("symbol","today_pct","shares","avg_cost","price","market_value","today_pnl","ytd_pnl","ytd_pct","open_pnl","open_pct")
        val m7Raw = """{"order":${jsonArray(m7In)},"hidden":["avg_cost"],"widthsDp":{"market_value":116},"sortColumn":"today_pct","sortAscending":false}"""
        suspend fun open(block: suspend (androidx.datastore.core.DataStore<Preferences>, MarketStore) -> Unit) {
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            try {
                val data = PreferenceDataStoreFactory.create(scope = scope) { file }
                block(data, MarketStore(data))
            } finally { scope.coroutineContext.job.cancelAndJoin() }
        }
        open { data, store ->
            data.edit { it[stringPreferencesKey("pnlTable.v1")] = m7Raw }
            assertEquals("open_date", store.state.first().pnlTable.order[4])
            store.updateTable(PortfolioTable.RETURNS) { it.toggle(PnlColumn.OPEN_DATE) }
            val persisted = data.data.first()[stringPreferencesKey("pnlTable.v1")]!!
            assertTrue(persisted.contains("\"version\":2"))
            assertTrue(persisted.contains("\"open_date\""))
        }
        open { _, store ->
            val prefs = store.state.first().pnlTable
            assertTrue("open_date" in prefs.hidden)
            assertEquals("open_date", prefs.order[4])
            store.updateTable(PortfolioTable.RETURNS) { it.move(PnlColumn.OPEN_DATE, "open_pct") }
        }
        open { _, store ->
            val prefs = store.state.first().pnlTable
            assertEquals("open_date", prefs.order.last())
        }
    }

    @Test fun openDateSortsChronologicallyWithInvalidLastAndSymbolTies() {
        val date = LocalDate.parse("2026-12-09")
        fun row(sym: String, entry: String) =
            holding(Ticker(sym, sym), listOf(Lot("l-$sym", sym, 10.0, 100.0, entry)), Quote(110.0, 105.0, emptyList(), 0), null, date, null)
        val rows = listOf(
            row("B", "2025-03-14"),
            row("D", "2024-06-03"),
            row("A", "2025-03-14"),
            row("E", ""),
            row("F", "2026-02-30"),
            row("G", "garbage"),
        )
        assertEquals("DABEFG", PnlTablePrefs(sortColumn = "open_date", sortAscending = true).sorted(rows).joinToString("") { it.ticker.symbol })
        assertEquals("ABDEFG", PnlTablePrefs(sortColumn = "open_date", sortAscending = false).sorted(rows).joinToString("") { it.ticker.symbol })
        assertTrue(PnlTablePrefs().sort(PnlColumn.OPEN_DATE).sortAscending)
    }

    @Test fun parseIsoDateIsStrict() {
        assertEquals(LocalDate.of(2026, 2, 10), parseIsoDate("2026-02-10"))
        for (bad in listOf("", " ", "garbage", "2026-02-30", "2026-2-10", "+12026-01-01", null)) {
            assertNull("Expected null for '$bad'", parseIsoDate(bad))
        }
    }

    @Test fun openDateTextsPerLocale() {
        val today = LocalDate.of(2026, 12, 9)
        val d = LocalDate.of(2026, 2, 10)
        assertEquals(listOf("2026/02/10", "26/02/10"), openDateTexts(d, today, true, "今日"))
        assertEquals(listOf("Feb 10, 2026", "2/10/26"), openDateTexts(d, today, false, "Today"))
        assertEquals(listOf("今日"), openDateTexts(today, today, true, "今日"))
        assertEquals(listOf("Today"), openDateTexts(today, today, false, "Today"))
        assertEquals(listOf("—"), openDateTexts(null, today, true, "今日"))
        assertEquals(listOf("—"), openDateTexts(null, today, false, "Today"))
        assertEquals("2026年2月10日", openDateSpoken(d, true))
        assertEquals("February 10, 2026", openDateSpoken(d, false))
    }

    @Test fun thirdTapRestoresDefault() {
        for (col in listOf(PnlColumn.TODAY_PCT, PnlColumn.SYMBOL, PnlColumn.OPEN_DATE, PnlColumn.YTD_PNL)) {
            val s1 = PnlTablePrefs().sort(col)
            assertEquals(col.id, s1.sortColumn)
            assertTrue(s1.sortAscending)
            val s2 = s1.sort(col)
            assertEquals(col.id, s2.sortColumn)
            assertFalse(s2.sortAscending)
            val s3 = s2.sort(col)
            assertEquals(PnlTablePrefs(), s3)
        }
    }

    @Test fun defaultColumnTogglesOnly() {
        var p = PnlTablePrefs()
        for (expectedAsc in listOf(true, false, true, false)) {
            p = p.sort(PnlColumn.MARKET_VALUE)
            assertEquals("market_value", p.sortColumn)
            assertEquals(expectedAsc, p.sortAscending)
        }
        var fromOther = PnlTablePrefs(sortColumn = "price", sortAscending = true)
        for (expectedAsc in listOf(true, false, true)) {
            fromOther = fromOther.sort(PnlColumn.MARKET_VALUE)
            assertEquals("market_value", fromOther.sortColumn)
            assertEquals(expectedAsc, fromOther.sortAscending)
        }
    }

    @Test fun hiddenDefaultFallsBackToSymbol() {
        val base = PnlTablePrefs(hidden = setOf("market_value")).normalized()
        assertEquals("symbol", base.sortColumn)
        assertTrue(base.sortAscending)
        val p1 = base.sort(PnlColumn.PRICE)
        assertEquals("price" to true, p1.sortColumn to p1.sortAscending)
        assertEquals(p1, p1.normalized())
        val p2 = p1.sort(PnlColumn.PRICE)
        assertEquals("price" to false, p2.sortColumn to p2.sortAscending)
        assertEquals(p2, p2.normalized())
        val p3 = p2.sort(PnlColumn.PRICE)
        assertEquals("symbol" to true, p3.sortColumn to p3.sortAscending)
        assertEquals(p3, p3.normalized())
        val s1 = p3.sort(PnlColumn.SYMBOL)
        assertEquals("symbol" to false, s1.sortColumn to s1.sortAscending)
        assertEquals(s1, s1.normalized())
        val s2 = s1.sort(PnlColumn.SYMBOL)
        assertEquals("symbol" to true, s2.sortColumn to s2.sortAscending)
        assertEquals(s2, s2.normalized())
    }

    @Test fun cycleIsDeterministic() {
        for (hidden in listOf(emptySet(), setOf("market_value"))) {
            val defCol = if ("market_value" in hidden) "symbol" else "market_value"
            val defAsc = defCol == "symbol"
            for (startCol in PnlColumn.returnsColumns) {
                if (startCol.id in hidden) continue
                for (startAsc in listOf(true, false)) {
                    val start = PnlTablePrefs(hidden = hidden, sortColumn = startCol.id, sortAscending = startAsc)
                    for (tap in PnlColumn.returnsColumns) {
                        if (tap.id in hidden) continue
                        val actual = start.sort(tap)
                        val expected = when {
                            startCol != tap -> tap.id to true
                            tap.id == defCol -> tap.id to !startAsc
                            startAsc -> tap.id to false
                            else -> defCol to defAsc
                        }
                        assertEquals("hidden=$hidden start=${startCol.id}/$startAsc tap=${tap.id}",
                            expected, actual.sortColumn to actual.sortAscending)
                    }
                }
            }
        }
    }

    @Test fun storePersistsResetAcrossReopen() = runBlocking {
        val file = File(temp.root, "pnl_reset.preferences_pb")
        suspend fun open(block: suspend (androidx.datastore.core.DataStore<Preferences>, MarketStore) -> Unit) {
            val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
            try {
                val data = PreferenceDataStoreFactory.create(scope = scope) { file }
                block(data, MarketStore(data))
            } finally { scope.coroutineContext.job.cancelAndJoin() }
        }
        open { data, store ->
            repeat(3) { store.updateTable(PortfolioTable.RETURNS) { it.sort(PnlColumn.PRICE) } }
            val raw = data.data.first()[stringPreferencesKey("pnlTable.v1")]!!
            assertTrue(raw.contains("\"sortColumn\":\"market_value\""))
            assertTrue(raw.contains("\"sortAscending\":false"))
        }
        open { _, store ->
            val p = store.state.first().pnlTable
            assertEquals("market_value", p.sortColumn)
            assertFalse(p.sortAscending)
        }
    }

    @Test fun orderKeyIgnoresPriceTicksAndChangesOnStructuralOrNullTransitions() {
        val date = LocalDate.parse("2026-12-09")
        fun row(sym: String, shares: Double, price: Double?) = holding(
            Ticker(sym, sym),
            listOf(Lot("l-$sym", sym, shares, 100.0, "2025-01-03", basisDate = "2026-12-09")),
            price?.let { Quote(it, 100.0, emptyList(), 0) },
            null,
            date,
            null,
        )
        val prefs = PnlTablePrefs() // default: market_value descending
        val r1 = listOf(row("NVDA", 100.0, 138.0), row("VOO", 25.0, 670.0))
        val r2 = listOf(row("NVDA", 100.0, 195.0), row("VOO", 25.0, 610.0))
        // U1a: equal when only prices change (all non-null)
        assertEquals(prefs.orderKey(r1), prefs.orderKey(r2))
        // U1b: differs on sort column change
        assertNotEquals(prefs.orderKey(r1), prefs.sort(PnlColumn.PRICE).orderKey(r1))
        // U1c: differs on sort direction change
        assertNotEquals(prefs.orderKey(r1), prefs.sort(PnlColumn.MARKET_VALUE).orderKey(r1))
        // U1d: differs when a symbol is added or removed
        assertNotEquals(prefs.orderKey(r1), prefs.orderKey(r1 + row("AAPL", 10.0, 200.0)))
        assertNotEquals(prefs.orderKey(r1), prefs.orderKey(r1.take(1)))
        // U1e: differs when a row's sort value transitions null <-> non-null
        val withNull = listOf(row("NVDA", 100.0, null), row("VOO", 25.0, 670.0))
        assertNotEquals(prefs.orderKey(r1), prefs.orderKey(withNull))
        assertEquals(prefs.orderKey(r1), prefs.orderKey(listOf(row("NVDA", 100.0, 150.0), row("VOO", 25.0, 670.0))))
    }

    @Test fun inOrderKeepsFrozenSequenceDropsRemovedAndAppendsNew() {
        val date = LocalDate.parse("2026-12-09")
        fun row(sym: String, price: Double) = holding(
            Ticker(sym, sym),
            listOf(Lot("l-$sym", sym, 10.0, 100.0, "2025-01-03", basisDate = "2026-12-09")),
            Quote(price, 100.0, emptyList(), 0),
            null,
            date,
            null,
        )
        // U2: frozen order kept, removed symbols dropped, new symbols appended in input order
        val rows = listOf(row("AAPL", 240.0), row("NVDA", 195.0), row("AMD", 145.0), row("VOO", 610.0))
        val ordered = rows.inOrder(listOf("VOO", "GONE", "NVDA"))
        assertEquals(listOf("VOO", "NVDA", "AAPL", "AMD"), ordered.map { it.ticker.symbol })
    }

    @Test fun frozenOrderHoldsAcrossPriceSwapUntilReordered() {
        val date = LocalDate.parse("2026-12-09")
        fun row(sym: String, shares: Double, price: Double) = holding(
            Ticker(sym, sym),
            listOf(Lot("l-$sym", sym, shares, 100.0, "2025-01-03", basisDate = "2026-12-09")),
            Quote(price, 100.0, emptyList(), 0),
            null,
            date,
            null,
        )
        val prefs = PnlTablePrefs() // market_value descending
        val before = listOf(row("NVDA", 100.0, 138.81), row("VOO", 25.0, 669.37))
        val oldOrder = prefs.sorted(before).map { it.ticker.symbol }
        assertEquals(listOf("VOO", "NVDA"), oldOrder)

        val afterSwap = listOf(row("NVDA", 100.0, 195.00), row("VOO", 25.0, 610.00))
        assertEquals(prefs.orderKey(before), prefs.orderKey(afterSwap))
        val frozen = afterSwap.inOrder(oldOrder)
        val liveSorted = prefs.sorted(afterSwap)
        // U3: freeze is observable after price swap, and explicit reorder matches sorted(newRows)
        assertEquals(listOf("VOO", "NVDA"), frozen.map { it.ticker.symbol })
        assertEquals(listOf("NVDA", "VOO"), liveSorted.map { it.ticker.symbol })
        assertNotEquals(frozen.map { it.ticker.symbol }, liveSorted.map { it.ticker.symbol })

        val reordered = afterSwap.inOrder(prefs.sorted(afterSwap).map { it.ticker.symbol })
        assertEquals(liveSorted.map { it.ticker.symbol }, reordered.map { it.ticker.symbol })
    }

    @Test fun everySortTapChangesOrderKey() {
        val date = LocalDate.parse("2026-12-09")
        fun row(sym: String, shares: Double, price: Double) = holding(
            Ticker(sym, sym),
            listOf(Lot("l-$sym", sym, shares, 100.0, "2025-01-03", basisDate = "2026-12-09")),
            Quote(price, 100.0, emptyList(), 0),
            null,
            date,
            null,
        )
        val rows = listOf(
            row("NVDA", 100.0, 138.81),
            row("VOO", 25.0, 669.37),
            row("QQQ", 12.0, 590.20),
            row("AAPL", 40.0, 245.10),
        )
        for (hidden in listOf(emptySet(), setOf(PnlColumn.MARKET_VALUE.id))) {
            val visible = PnlColumn.returnsColumns.filterNot { it.id in hidden }
            for (startCol in visible) {
                for (startAsc in listOf(true, false)) {
                    val p = PnlTablePrefs(
                        hidden = hidden,
                        sortColumn = startCol.id,
                        sortAscending = startAsc,
                    ).normalized()
                    for (col in visible) {
                        assertNotEquals(
                            "hidden=$hidden start=${startCol.id}/$startAsc tap=${col.id}",
                            p.orderKey(rows),
                            p.sort(col).normalized().orderKey(rows),
                        )
                    }
                }
            }
        }
    }

    @Test fun cycleAfterPriceChangeSortsByNewValues() {
        val date = LocalDate.parse("2026-12-09")
        val lots = mapOf(
            "NVDA" to Lot("nvda-1", "NVDA", 100.0, 118.40, "2024-06-03", basisDate = "2026-12-09"),
            "VOO" to Lot("voo-1", "VOO", 25.0, 512.30, "2025-03-14", basisDate = "2026-12-09"),
            "QQQ" to Lot("qqq-1", "QQQ", 12.0, 455.00, "2024-11-20", basisDate = "2026-12-09"),
            "AAPL" to Lot("aapl-1", "AAPL", 40.0, 228.50, "2026-02-10", basisDate = "2026-12-09"),
        )
        val phases = mapOf(
            "A" to mapOf("NVDA" to 138.81, "VOO" to 669.37, "QQQ" to 590.20, "AAPL" to 245.10),
            "B" to mapOf("NVDA" to 700.0, "VOO" to 100.0, "QQQ" to 300.0, "AAPL" to 50.0),
            "C" to mapOf("NVDA" to 60.0, "VOO" to 500.0, "QQQ" to 900.0, "AAPL" to 200.0),
            "D" to mapOf("NVDA" to 20.0, "VOO" to 300.0, "QQQ" to 100.0, "AAPL" to 400.0),
            "E" to mapOf("NVDA" to 200.0, "VOO" to 40.0, "QQQ" to 1500.0, "AAPL" to 80.0),
            "F" to mapOf("NVDA" to 50.0, "VOO" to 800.0, "QQQ" to 100.0, "AAPL" to 300.0),
        )
        fun rowsFor(phase: String): List<Holding> {
            val prices = phases.getValue(phase)
            return listOf("NVDA", "VOO", "QQQ", "AAPL").map { sym ->
                holding(
                    Ticker(sym, sym),
                    listOf(lots.getValue(sym)),
                    Quote(prices.getValue(sym), 100.0, emptyList(), 0),
                    null,
                    date,
                    null,
                )
            }
        }

        // Mirror PortfolioScreen.kt:80-83 remember(state.pnlTable.orderKey(rows)) + rows.inOrder(order).
        var key: Any? = null
        var order: List<String> = emptyList()
        fun show(p: PnlTablePrefs, rows: List<Holding>): List<String> {
            val nextKey = p.orderKey(rows)
            if (nextKey != key) {
                key = nextKey
                order = p.sorted(rows).map { it.ticker.symbol }
            }
            return rows.inOrder(order).map { it.ticker.symbol }
        }

        var prefs = PnlTablePrefs()
        // Step 0: open P&L (phase A, default MV desc)
        assertEquals(listOf("VOO", "NVDA", "AAPL", "QQQ"), show(prefs, rowsFor("A")))
        // Step 1: refresh to phase B -> stays frozen
        assertEquals(listOf("VOO", "NVDA", "AAPL", "QQQ"), show(prefs, rowsFor("B")))
        // Step 2: tap price (1st, asc) -> sorted by B prices
        prefs = prefs.sort(PnlColumn.PRICE).normalized()
        assertEquals(listOf("AAPL", "VOO", "QQQ", "NVDA"), show(prefs, rowsFor("B")))
        // Step 3: refresh to phase C -> stays frozen
        assertEquals(listOf("AAPL", "VOO", "QQQ", "NVDA"), show(prefs, rowsFor("C")))
        // Step 4: tap price (2nd, desc) -> sorted by C prices
        prefs = prefs.sort(PnlColumn.PRICE).normalized()
        assertEquals(listOf("QQQ", "VOO", "AAPL", "NVDA"), show(prefs, rowsFor("C")))
        // Step 5: refresh to phase D -> stays frozen
        assertEquals(listOf("QQQ", "VOO", "AAPL", "NVDA"), show(prefs, rowsFor("D")))
        // Step 6: tap price (3rd, default MV desc) -> sorted by D market values
        prefs = prefs.sort(PnlColumn.PRICE).normalized()
        assertEquals(PnlColumn.MARKET_VALUE.id to false, prefs.sortColumn to prefs.sortAscending)
        assertEquals(listOf("AAPL", "VOO", "NVDA", "QQQ"), show(prefs, rowsFor("D")))
        // Step 7: refresh to phase E -> stays frozen
        assertEquals(listOf("AAPL", "VOO", "NVDA", "QQQ"), show(prefs, rowsFor("E")))
        // Step 8: tap market_value (asc) -> sorted by E market values
        prefs = prefs.sort(PnlColumn.MARKET_VALUE).normalized()
        assertEquals(PnlColumn.MARKET_VALUE.id to true, prefs.sortColumn to prefs.sortAscending)
        assertEquals(listOf("VOO", "AAPL", "QQQ", "NVDA"), show(prefs, rowsFor("E")))
        // Step 9: refresh to phase F -> stays frozen
        assertEquals(listOf("VOO", "AAPL", "QQQ", "NVDA"), show(prefs, rowsFor("F")))
        // Step 10: tap market_value (desc) -> sorted by F market values
        prefs = prefs.sort(PnlColumn.MARKET_VALUE).normalized()
        assertEquals(PnlColumn.MARKET_VALUE.id to false, prefs.sortColumn to prefs.sortAscending)
        assertEquals(listOf("VOO", "AAPL", "NVDA", "QQQ"), show(prefs, rowsFor("F")))
    }
}
