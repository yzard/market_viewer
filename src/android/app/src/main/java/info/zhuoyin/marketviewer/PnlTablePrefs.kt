package info.zhuoyin.marketviewer

import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

enum class PnlColumn(val label: Int, val defaultWidth: Int, val minWidth: Int, val maxWidth: Int) {
    SYMBOL(R.string.pnl_col_symbol, 76, 64, 132),
    SHARES(R.string.pnl_col_shares, 72, 52, 140),
    AVG_COST(R.string.pnl_col_avg_cost, 80, 60, 148),
    OPEN_DATE(R.string.pnl_col_open_date, 96, 64, 140),
    PRICE(R.string.pnl_col_price, 78, 60, 148),
    MARKET_VALUE(R.string.pnl_col_market_value, 96, 72, 180),
    TODAY_PNL(R.string.pnl_col_today_pnl, 92, 68, 180),
    TODAY_PCT(R.string.pnl_col_today_pct, 72, 56, 132),
    YTD_PNL(R.string.pnl_col_ytd_pnl, 96, 72, 180),
    YTD_PCT(R.string.pnl_col_ytd_pct, 76, 56, 132),
    OPEN_PNL(R.string.pnl_col_open_pnl, 96, 72, 180),
    OPEN_PCT(R.string.pnl_col_open_pct, 76, 56, 132),
    ST_TAX(R.string.tax_st, 94, 68, 180),
    LT_TAX(R.string.tax_lt, 94, 68, 180),
    STATE_TAX(R.string.tax_state, 92, 64, 180),
    CITY_TAX(R.string.tax_city, 92, 64, 180),
    TOTAL_TAX(R.string.tax_total, 94, 68, 180),
    WITHDRAWAL(R.string.tax_withdraw, 96, 72, 180),
    RETIREMENT_FEDERAL(R.string.retirement_federal, 104, 72, 180),
    IRA_TAX(R.string.tax_ira, 94, 68, 180);

    val id = name.lowercase(Locale.ROOT)
    val taxAmount get() = when (this) {
        ST_TAX, LT_TAX, STATE_TAX, CITY_TAX, TOTAL_TAX, WITHDRAWAL, RETIREMENT_FEDERAL, IRA_TAX -> true
        else -> false
    }
    val locked get() = this == SYMBOL
    companion object {
        val byId = entries.associateBy { it.id }
        val returnsColumns = entries.filterNot { it.taxAmount }
        val defaults = returnsColumns.map { it.id }
    }

    internal fun number(h: Holding): Double? = when (this) {
        SYMBOL -> null
        SHARES -> h.position.shares
        AVG_COST -> h.position.avgCost
        OPEN_DATE -> h.openDate?.toEpochDay()?.toDouble()
        PRICE -> h.mark.mark
        MARKET_VALUE -> h.mark.value
        TODAY_PNL -> h.today?.amount
        TODAY_PCT -> h.today?.percent
        YTD_PNL -> h.ytd?.amount
        YTD_PCT -> h.ytd?.percent
        OPEN_PNL -> h.open?.amount
        OPEN_PCT -> h.open?.percent
        ST_TAX -> h.tax?.short
        LT_TAX -> h.tax?.long
        STATE_TAX -> h.tax?.state
        CITY_TAX -> h.tax?.city
        TOTAL_TAX -> h.tax?.total
        WITHDRAWAL -> h.tax?.withdrawal
        RETIREMENT_FEDERAL -> h.tax?.iraTax
        IRA_TAX -> h.tax?.total
    }?.takeIf(Double::isFinite)
}

enum class PortfolioTable(val key: String, columns: List<PnlColumn>, val primarySort: PnlColumn) {
    RETURNS("pnlTable.v1", PnlColumn.returnsColumns, PnlColumn.MARKET_VALUE),
    TAXABLE("taxableTable.v1", listOf(PnlColumn.SYMBOL, PnlColumn.SHARES, PnlColumn.AVG_COST,
        PnlColumn.OPEN_PNL, PnlColumn.OPEN_PCT, PnlColumn.ST_TAX, PnlColumn.LT_TAX,
        PnlColumn.STATE_TAX, PnlColumn.CITY_TAX, PnlColumn.TOTAL_TAX,
        PnlColumn.OPEN_DATE, PnlColumn.PRICE, PnlColumn.MARKET_VALUE),
        PnlColumn.TOTAL_TAX),
    ALL_ACCOUNTS("allAccountsTable.v1", listOf(PnlColumn.SYMBOL, PnlColumn.SHARES, PnlColumn.AVG_COST,
        PnlColumn.OPEN_PNL, PnlColumn.OPEN_PCT, PnlColumn.TOTAL_TAX, PnlColumn.ST_TAX, PnlColumn.LT_TAX,
        PnlColumn.RETIREMENT_FEDERAL, PnlColumn.STATE_TAX, PnlColumn.CITY_TAX, PnlColumn.WITHDRAWAL,
        PnlColumn.OPEN_DATE, PnlColumn.PRICE, PnlColumn.MARKET_VALUE), PnlColumn.TOTAL_TAX),
    RETIREMENT("retirementTable.v1", listOf(PnlColumn.SYMBOL, PnlColumn.SHARES, PnlColumn.AVG_COST,
        PnlColumn.OPEN_PNL, PnlColumn.OPEN_PCT, PnlColumn.MARKET_VALUE, PnlColumn.WITHDRAWAL,
        PnlColumn.STATE_TAX, PnlColumn.CITY_TAX, PnlColumn.IRA_TAX,
        PnlColumn.OPEN_DATE, PnlColumn.PRICE),
        PnlColumn.MARKET_VALUE);

    val ids = columns.map { it.id }
    val byId = columns.associateBy { it.id }
    val optional = when (key) {
        "allAccountsTable.v1", "taxableTable.v1" -> setOf("open_date", "price", "market_value")
        "retirementTable.v1" -> setOf("open_date", "price")
        else -> emptySet()
    }
    fun defaults() = PnlTablePrefs(order = ids, hidden = optional, sortColumn = primarySort.id, table = this)
}

@Serializable
data class PnlTablePrefs(
    val version: Int = VERSION,
    val order: List<String> = PnlColumn.defaults,
    val hidden: Set<String> = emptySet(),
    val widthsDp: Map<String, Int> = emptyMap(),
    val sortColumn: String = PnlColumn.MARKET_VALUE.id,
    val sortAscending: Boolean = false,
    @kotlinx.serialization.Transient val table: PortfolioTable = PortfolioTable.RETURNS,
) {
    fun normalized(): PnlTablePrefs {
        val known = table.byId
        val symbol = PnlColumn.SYMBOL.id
        val openDate = PnlColumn.OPEN_DATE.id
        // Migration 1 -> 2: decided on the RAW stored order, before any normalization.
        val insertOpenDate = table == PortfolioTable.RETURNS && version < 2 && openDate !in order
        val base = (listOf(symbol) + order.filter(known::containsKey) +
            table.ids.filterNot { insertOpenDate && it == openDate }).distinct()
        val ordered = if (!insertOpenDate) base
            else base.toMutableList().apply { add(indexOf(PnlColumn.AVG_COST.id) + 1, openDate) }
        val hiddenIds = (hidden + (table.optional - order.toSet())).intersect(known.keys) - symbol - (if (insertOpenDate) setOf(openDate) else emptySet())
        val widths = widthsDp.mapNotNull { (id, width) ->
            val col = known[id] ?: return@mapNotNull null
            if (insertOpenDate && id == openDate) return@mapNotNull null
            val clamped = width.coerceIn(col.minWidth, col.maxWidth)
            if (clamped == col.defaultWidth) null else id to clamped
        }.toMap()
        val fallback = if (table.primarySort.id in hiddenIds) symbol else table.primarySort.id
        val sort = sortColumn.takeIf { it in known && it !in hiddenIds } ?: fallback
        return copy(version = VERSION, order = ordered, hidden = hiddenIds, widthsDp = widths,
            sortColumn = sort, sortAscending = if (sort == sortColumn) sortAscending else sort == symbol)
    }

    fun forResidence(residence: Residence): PnlTablePrefs {
        if (table == PortfolioTable.RETURNS || residence == Residence.NewYorkCity) return this
        val excluded = if (residence == Residence.FederalOnly) setOf("state_tax","city_tax") else setOf("city_tax")
        val visible = copy(order = order.filterNot(excluded::contains))
        if (sortColumn !in excluded) return visible
        val (column, ascending) = defaultSort()
        return visible.copy(sortColumn = column, sortAscending = ascending)
    }

    fun defaultSort(): Pair<String, Boolean> =
        if (table.primarySort.id in hidden) PnlColumn.SYMBOL.id to true else table.primarySort.id to false

    fun width(col: PnlColumn) = widthsDp[col.id] ?: col.defaultWidth
    fun resize(col: PnlColumn, dp: Int) = copy(widthsDp = widthsDp + (col.id to dp))
    fun sort(col: PnlColumn): PnlTablePrefs {
        val (defaultColumn, defaultAscending) = defaultSort()
        return when {
            sortColumn != col.id -> copy(sortColumn = col.id, sortAscending = true)
            col.id == defaultColumn -> copy(sortAscending = !sortAscending)
            sortAscending -> copy(sortAscending = false)
            else -> copy(sortColumn = defaultColumn, sortAscending = defaultAscending)
        }
    }
    fun toggle(col: PnlColumn) = if (col.locked) this else copy(hidden =
        if (col.id in hidden) hidden - col.id else hidden + col.id)
    fun move(col: PnlColumn, to: String): PnlTablePrefs {
        val index = order.indexOf(to)
        if (col.locked || index < 1 || col.id == to) return this
        return copy(order = order.toMutableList().apply { remove(col.id); add(index, col.id) })
    }

    internal fun sorted(rows: List<Holding>): List<Holding> {
        val col = PnlColumn.byId.getValue(sortColumn)
        val symbols = compareBy<Holding> { it.ticker.symbol.uppercase(Locale.ROOT) }
        if (col.locked) return rows.sortedWith(if (sortAscending) symbols else symbols.reversed())
        val numbers = compareBy<Holding> { col.number(it) }
        return rows.sortedWith(compareBy<Holding> { col.number(it) == null }
            .then(if (sortAscending) numbers else numbers.reversed()).then(symbols))
    }

    companion object {
        const val VERSION = 2
        private val codec = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        /** Never throws. null -> defaults; corrupt -> defaults; missing "version" -> treated as 1. */
        fun decode(raw: String?, table: PortfolioTable): PnlTablePrefs {
            if (raw == null) return table.defaults()
            return try {
                val obj = codec.parseToJsonElement(raw).jsonObject
                val versioned = if ("version" in obj) obj else JsonObject(obj + ("version" to JsonPrimitive(1)))
                codec.decodeFromJsonElement(serializer(), versioned).copy(table = table).normalized()
            } catch (_: IllegalArgumentException) {
                table.defaults()
            }
        }

        fun encode(prefs: PnlTablePrefs): String = codec.encodeToString(serializer(), prefs)
    }
}

internal fun PnlTablePrefs.orderKey(rows: List<Holding>): Any {
    val col = PnlColumn.byId.getValue(sortColumn)
    return listOf(
        sortColumn,
        sortAscending,
        rows.map { it.ticker.symbol }.toSet(),
        rows.filter { col.number(it) == null }.map { it.ticker.symbol }.toSet(),
    )
}

internal fun List<Holding>.inOrder(symbols: List<String>): List<Holding> {
    val bySymbol = associateBy { it.ticker.symbol }
    val ordered = symbols.toSet()
    return symbols.mapNotNull(bySymbol::get) + filter { it.ticker.symbol !in ordered }
}
