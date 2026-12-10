package info.zhuoyin.marketviewer

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

val Context.marketPreferences by preferencesDataStore("market")
private val codec = Json { ignoreUnknownKeys = true }

class MarketStore(private val data: DataStore<Preferences>) {
    private val selection = stringPreferencesKey("lastOpenedSymbol")
    private val watchlist = stringPreferencesKey("watchlist")
    private val settings = stringPreferencesKey("settings")
    private val cache = stringPreferencesKey("snapshot")
    private inline fun <reified T> Preferences.read(key: Preferences.Key<String>, initial: T): T =
        this[key]?.let { codec.decodeFromString<T>(it) } ?: initial

    private val positions = stringPreferencesKey("positions.v1")
    private val yearEnds = stringPreferencesKey("yearEndCloses.v1")
    private val pnlTableKey = stringPreferencesKey("pnlTable.v1")
    private fun Preferences.pnlTable() = try {
        read(pnlTableKey, PnlTablePrefs()).normalized()
    } catch (_: kotlinx.serialization.SerializationException) {
        PnlTablePrefs()
    }

    suspend fun updatePnlTable(transform: (PnlTablePrefs) -> PnlTablePrefs) {
        data.edit { prefs ->
            val current = prefs.pnlTable()
            val next = transform(current).normalized()
            if (next != current) prefs[pnlTableKey] = codec.encodeToString(next)
        }
    }

    suspend fun saveYearEnd(symbol: String, expected: Position, close: YearEndClose) {
        data.edit {
            if (it.read(positions, PositionBook()).positions[symbol] == expected) {
                val saved = it.read(yearEnds, emptyMap<String, YearEndClose>())
                it[yearEnds] = codec.encodeToString(saved + (symbol to close))
            }
        }
    }
    suspend fun position(symbol: String, transform: (Position?) -> Position?) {
        data.edit { prefs ->
            val book = prefs.read(positions,PositionBook())
            val old = book.positions[symbol]
            val next = transform(old)
            if (next == null && old != null) {
                prefs[cache] = codec.encodeToString(prefs.read(cache, Snapshot()).forList(prefs.read(watchlist,defaults),book.positions.keys - symbol))
                prefs[yearEnds] = codec.encodeToString(prefs.read(yearEnds, emptyMap<String, YearEndClose>()) - symbol)
            }
            if (next != old) prefs[positions] = codec.encodeToString(book.copy(positions =
                if (next == null) book.positions - symbol else book.positions + (symbol to next)))
        }
    }
    val state = data.data.map {
        MarketState(it.read(watchlist, defaults), it.read(settings, Settings()), it.read(cache, Snapshot()), it[selection],it.read(positions,PositionBook()).positions,it.read(yearEnds, emptyMap()), it.pnlTable())
    }

    suspend fun select(symbol: String) {
        data.edit { it[selection] = symbol }
    }

    suspend fun changeSettings(transform: (Settings) -> Settings) {
        data.edit { it[settings] = codec.encodeToString(transform(it.read(settings, Settings()))) }
    }
    suspend fun editList(transform: (List<Ticker>) -> List<Ticker>) {
        data.edit {
            val previous = it.read(watchlist, defaults)
            val tickers = transform(previous).distinctBy(Ticker::symbol)
            val selected = it[selection] ?: previous.firstOrNull()?.symbol
            val index = previous.indexOfFirst { ticker -> ticker.symbol == selected }
            if (index >= 0 && tickers.none { ticker -> ticker.symbol == selected }) {
                val neighbor = tickers.getOrNull(index) ?: tickers.lastOrNull()
                if (neighbor == null) it.remove(selection) else it[selection] = neighbor.symbol
            }
            it[watchlist] = codec.encodeToString(tickers)
            it[cache] = codec.encodeToString(it.read(cache, Snapshot()).forList(tickers, it.read(positions, PositionBook()).positions.keys))
        }
    }
    suspend fun move(symbol: String, target: String) = editList { tickers ->
        val from = tickers.indexOfFirst { it.symbol == symbol }
        val to = tickers.indexOfFirst { it.symbol == target }
        if (from < 0 || to < 0 || from == to) tickers
        else tickers.toMutableList().apply { add(to, removeAt(from)) }
    }
    suspend fun addOrRestore(ticker: Ticker, index: Int, quote: Quote?, reselect: Boolean, request: suspend (String) -> Unit) {
        data.edit { prefs ->
            val tickers = prefs.read(watchlist, defaults)
            if (tickers.none { it.symbol == ticker.symbol }) {
                val restored = tickers.toMutableList().apply { add(index.coerceIn(0, size), ticker) }
                prefs[watchlist] = codec.encodeToString(restored)
                if (quote != null) {
                    val snapshot = prefs.read(cache, Snapshot())
                    prefs[cache] = codec.encodeToString(snapshot.copy(quotes = snapshot.quotes + (ticker.symbol to quote)))
                }
            }
            if (reselect) prefs[selection] = ticker.symbol
        }
        request(ticker.symbol)
    }
    suspend fun saveSnapshot(transform: (Snapshot) -> Snapshot) {
        data.edit { it[cache] = codec.encodeToString(transform(it.read(cache, Snapshot())).forList(it.read(watchlist, defaults), it.read(positions, PositionBook()).positions.keys)) }
    }
    private fun Snapshot.forList(tickers: List<Ticker>, held: Set<String>): Snapshot {
        val symbols = tickers.map(Ticker::symbol).toSet() + held
        return copy(quotes = quotes.filterKeys(symbols::contains), failed = failed.intersect(symbols))
    }
}
