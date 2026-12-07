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
    private val watchlist = stringPreferencesKey("watchlist")
    private val settings = stringPreferencesKey("settings")
    private val cache = stringPreferencesKey("snapshot")
    private inline fun <reified T> Preferences.read(key: Preferences.Key<String>, initial: T): T =
        this[key]?.let { codec.decodeFromString<T>(it) } ?: initial

    val state = data.data.map {
        MarketState(it.read(watchlist, defaults), it.read(settings, Settings()), it.read(cache, Snapshot()))
    }

    suspend fun changeSettings(transform: (Settings) -> Settings) {
        data.edit { it[settings] = codec.encodeToString(transform(it.read(settings, Settings()))) }
    }
    suspend fun editList(transform: (List<Ticker>) -> List<Ticker>) {
        data.edit {
            val tickers = transform(it.read(watchlist, defaults)).distinctBy(Ticker::symbol)
            it[watchlist] = codec.encodeToString(tickers)
            it[cache] = codec.encodeToString(it.read(cache, Snapshot()).forList(tickers))
        }
    }
    suspend fun move(symbol: String, target: String) = editList { tickers ->
        val from = tickers.indexOfFirst { it.symbol == symbol }
        val to = tickers.indexOfFirst { it.symbol == target }
        if (from < 0 || to < 0 || from == to) tickers
        else tickers.toMutableList().apply { add(to, removeAt(from)) }
    }
    suspend fun restore(ticker: Ticker, index: Int) = editList { tickers ->
        if (tickers.any { it.symbol == ticker.symbol }) tickers
        else tickers.toMutableList().apply { add(index.coerceIn(0, size), ticker) }
    }
    suspend fun saveSnapshot(transform: (Snapshot) -> Snapshot) {
        data.edit { it[cache] = codec.encodeToString(transform(it.read(cache, Snapshot())).forList(it.read(watchlist, defaults))) }
    }
    private fun Snapshot.forList(tickers: List<Ticker>): Snapshot {
        val symbols = tickers.map(Ticker::symbol).toSet()
        return copy(quotes = quotes.filterKeys(symbols::contains), failed = failed.intersect(symbols))
    }
}
