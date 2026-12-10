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
    OPEN_PCT(R.string.pnl_col_open_pct, 76, 56, 132);

    val id = name.lowercase(Locale.ROOT)
    val locked get() = this == SYMBOL
    companion object {
        val byId = entries.associateBy { it.id }
        val defaults = entries.map { it.id }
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
    }?.takeIf(Double::isFinite)
}

@Serializable
data class PnlTablePrefs(
    val version: Int = VERSION,
    val order: List<String> = PnlColumn.defaults,
    val hidden: Set<String> = emptySet(),
    val widthsDp: Map<String, Int> = emptyMap(),
    val sortColumn: String = PnlColumn.MARKET_VALUE.id,
    val sortAscending: Boolean = false,
) {
    fun normalized(): PnlTablePrefs {
        val known = PnlColumn.byId
        val symbol = PnlColumn.SYMBOL.id
        val openDate = PnlColumn.OPEN_DATE.id
        // Migration 1 -> 2: decided on the RAW stored order, before any normalization.
        val insertOpenDate = version < 2 && openDate !in order
        val base = (listOf(symbol) + order.filter(known::containsKey) +
            PnlColumn.defaults.filterNot { insertOpenDate && it == openDate }).distinct()
        val ordered = if (!insertOpenDate) base
            else base.toMutableList().apply { add(indexOf(PnlColumn.AVG_COST.id) + 1, openDate) }
        val hiddenIds = hidden.intersect(known.keys) - symbol - (if (insertOpenDate) setOf(openDate) else emptySet())
        val widths = widthsDp.mapNotNull { (id, width) ->
            val col = known[id] ?: return@mapNotNull null
            if (insertOpenDate && id == openDate) return@mapNotNull null
            val clamped = width.coerceIn(col.minWidth, col.maxWidth)
            if (clamped == col.defaultWidth) null else id to clamped
        }.toMap()
        val fallback = if (PnlColumn.MARKET_VALUE.id in hiddenIds) symbol else PnlColumn.MARKET_VALUE.id
        val sort = sortColumn.takeIf { it in known && it !in hiddenIds } ?: fallback
        return copy(version = VERSION, order = ordered, hidden = hiddenIds, widthsDp = widths,
            sortColumn = sort, sortAscending = if (sort == sortColumn) sortAscending else sort == symbol)
    }

    fun defaultSort(): Pair<String, Boolean> =
        if (PnlColumn.MARKET_VALUE.id in hidden) PnlColumn.SYMBOL.id to true else PnlColumn.MARKET_VALUE.id to false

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
        fun decode(raw: String?): PnlTablePrefs {
            if (raw == null) return PnlTablePrefs()
            return try {
                val obj = codec.parseToJsonElement(raw).jsonObject
                val versioned = if ("version" in obj) obj else JsonObject(obj + ("version" to JsonPrimitive(1)))
                codec.decodeFromJsonElement(serializer(), versioned).normalized()
            } catch (_: IllegalArgumentException) {
                PnlTablePrefs()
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
