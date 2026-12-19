package info.zhuoyin.marketviewer

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

val Context.marketPreferences by preferencesDataStore("market")
private val codec = Json { ignoreUnknownKeys = true }

class MarketStore(
    private val data: DataStore<Preferences>,
    private val today: () -> LocalDate = { LocalDate.now(eastern) },
) {
    private val selection = stringPreferencesKey("lastOpenedSymbol")
    private val watchlist = stringPreferencesKey("watchlist")
    private val settings = stringPreferencesKey("settings")
    private val cache = stringPreferencesKey("snapshot")
    private inline fun <reified T> Preferences.read(key: Preferences.Key<String>, initial: T): T =
        this[key]?.let { codec.decodeFromString<T>(it) } ?: initial
    private inline fun <reified T> Preferences.readOrNull(key: Preferences.Key<String>): T? =
        this[key]?.let { try { codec.decodeFromString<T>(it) } catch (_: IllegalArgumentException) { null } }

    private val accountsKey = stringPreferencesKey("investmentAccounts.v1")
    private fun Preferences.accounts() = read(accountsKey, AccountBook())

    suspend fun selectAccount(id: String) {
        data.edit { prefs ->
            val accounts = prefs.accounts()
            if (accounts.entries.any { it.id == id } && id != accounts.selected) {
                prefs[accountsKey] = codec.encodeToString(accounts.copy(selected = id))
            }
        }
    }

    suspend fun saveHousehold(profile: Household) {
        data.edit { prefs ->
            val book = prefs.accounts()
            prefs[accountsKey] = codec.encodeToString(book.copy(household=profile))
        }
    }

    suspend fun saveAccount(account: InvestmentAccount): Boolean {
        var saved = false
        data.edit { prefs ->
            val updated = prefs.accounts().save(account) ?: return@edit
            prefs[accountsKey] = codec.encodeToString(updated)
            saved = true
        }
        return saved
    }

    private val positions = stringPreferencesKey("positions.v1")
    private val lotsKey = stringPreferencesKey("positions.v2")
    private val corruptLotsKey = stringPreferencesKey("positions.v2.corrupt")
    private val yearEnds = stringPreferencesKey("yearEndCloses.v1")
    private fun Preferences.tablePrefs(table: PortfolioTable) =
        PnlTablePrefs.decode(this[stringPreferencesKey(table.key)], table)

    private fun Preferences.lotBook(): LotBook =
        decodeLots(this[lotsKey])
            ?: readOrNull<PositionBook>(positions)?.let { migrateLots(it, read(watchlist, defaults).map(Ticker::symbol), today()) }
            ?: LotBook()

    private fun MutablePreferences.writeLots(next: LotBook) {
        val existing = this[lotsKey]
        if (existing != null && decodeLots(existing) == null && this[corruptLotsKey] == null) {
            this[corruptLotsKey] = existing
        }
        this[lotsKey] = encodeLots(next)
    }

    suspend fun migratePositions(today: LocalDate) {
        data.edit { prefs ->
            if (prefs[lotsKey] != null) return@edit
            val v1 = prefs.readOrNull<PositionBook>(positions) ?: return@edit
            prefs[lotsKey] = encodeLots(migrateLots(v1, prefs.read(watchlist, defaults).map(Ticker::symbol), today))
        }
    }

    suspend fun updateTable(table: PortfolioTable, transform: (PnlTablePrefs) -> PnlTablePrefs) {
        data.edit { prefs ->
            val current = prefs.tablePrefs(table)
            val next = transform(current).copy(table = table).normalized()
            if (next != current) prefs[stringPreferencesKey(table.key)] = PnlTablePrefs.encode(next)
        }
    }

    suspend fun saveYearEnd(symbol: String, expected: List<Lot>, close: YearEndClose) {
        data.edit {
            if (expected.isEmpty()) return@edit
            val accounts = expected.groupBy(Lot::accountId)
            val current = it.lotBook().lots.filter { lot -> lot.accountId in accounts && lot.symbol == symbol }
            if (current.groupBy(Lot::accountId) == accounts) {
                val saved = it.read(yearEnds, emptyMap<String, YearEndClose>())
                it[yearEnds] = codec.encodeToString(saved + (symbol to close))
            }
        }
    }

    // Compare every affected symbol with the review snapshot in one append transaction.
    internal suspend fun importLots(accountId: String, plan: LotImportPlan): Boolean {
        require(plan.batches.all { batch ->
            batch.lots.isNotEmpty() && batch.lots.all { it.symbol == batch.symbol && it.accountId == accountId }
        })
        val additions = plan.batches.flatMap(LotBatch::lots)
        var applied = false
        data.edit { prefs ->
            if (prefs.accounts().selected != accountId) return@edit
            val raw = prefs[lotsKey]
            val book = if (raw == null) prefs.lotBook() else decodeLots(raw) ?: return@edit
            fun matches(lot: Lot) = lot.accountId == accountId && lot.symbol in plan.symbols
            if (book.lots.filter(::matches) != plan.previous) return@edit
            val ids = book.lots.mapTo(mutableSetOf(), Lot::id)
            if (additions.any { !ids.add(it.id) }) return@edit
            prefs.writeLots(book.copy(lots = book.lots + additions))
            applied = true
        }
        return applied
    }

    suspend fun addLot(lot: Lot) {
        data.edit { prefs ->
            val book = prefs.lotBook()
            require(prefs.accounts().entries.any { it.id == lot.accountId })
            require(book.lots.none { it.id == lot.id })
            prefs.writeLots(book.copy(lots = book.lots + lot))
        }
    }

    suspend fun updateLot(id: String, transform: (Lot) -> Lot) {
        data.edit { prefs ->
            val book = prefs.lotBook()
            val index = book.lots.indexOfFirst { it.id == id }
            if (index < 0) return@edit
            val old = book.lots[index]
            val next = transform(old)
            require(next.accountId == old.accountId && next.id == id)
            if (next != old) {
                val updated = book.lots.toMutableList().apply { set(index, next) }
                prefs.writeLots(book.copy(lots = updated))
            }
        }
    }

    suspend fun deleteLot(id: String): Pair<Int, Lot>? {
        var removed: Pair<Int, Lot>? = null
        data.edit { prefs ->
            val book = prefs.lotBook()
            val index = book.lots.indexOfFirst { it.id == id }
            if (index < 0) return@edit
            val lot = book.lots[index]
            val remaining = book.lots.toMutableList().apply { removeAt(index) }
            removed = index to lot
            prefs.writeLots(book.copy(lots = remaining))
            if (remaining.none { it.symbol == lot.symbol }) {
                prefs[cache] = codec.encodeToString(prefs.snapshot()
                    .forList(prefs.read(watchlist, defaults), remaining.map(Lot::symbol).toSet()))
                prefs[yearEnds] = codec.encodeToString(prefs.read(yearEnds, emptyMap<String, YearEndClose>()) - lot.symbol)
            }
        }
        return removed
    }

    suspend fun restoreLot(index: Int, lot: Lot) {
        data.edit { prefs ->
            val book = prefs.lotBook()
            if (book.lots.any { it.id == lot.id }) return@edit
            val restored = book.lots.toMutableList().apply { add(index.coerceIn(0, size), lot) }
            prefs.writeLots(book.copy(lots = restored))
        }
    }

    suspend fun moveLot(id: String, toIndex: Int) {
        data.edit { prefs ->
            val book = prefs.lotBook()
            val from = book.lots.indexOfFirst { it.id == id }
            if (from < 0) return@edit
            val indices = book.lots.indices.filter { book.lots[it].accountId == book.lots[from].accountId }
            val target = indices[toIndex.coerceIn(0, indices.lastIndex)]
            if (from == target) return@edit
            val moved = book.lots.toMutableList().apply { add(target, removeAt(from)) }
            prefs.writeLots(book.copy(lots = moved))
        }
    }

    suspend fun dismissSplit(accountId: String, symbol: String, eventId: String) {
        data.edit { prefs ->
            val book = prefs.lotBook()
            var changed = false
            val updated = book.lots.map { lot ->
                if (lot.accountId == accountId && lot.symbol == symbol && lot.history.any { it.event.id == eventId } && lot.dismissed != eventId) {
                    changed = true
                    lot.copy(dismissed = eventId)
                } else lot
            }
            if (changed) prefs.writeLots(book.copy(lots = updated))
        }
    }

    /** Compatibility shim: treats the symbol's lots as ONE position. */
    suspend fun position(symbol: String, transform: (Position?) -> Position?) {
        data.edit { prefs ->
            val book = prefs.lotBook()
            val accountId = prefs.accounts().selected
            fun matches(lot: Lot) = lot.accountId == accountId && lot.symbol == symbol
            val group = book.lots.filter(::matches)
            val old = if (group.isEmpty()) null else group.mergedPosition()
            val next = transform(old)
            if (next == null) {
                if (group.isEmpty()) return@edit
                val remaining = book.lots.filterNot(::matches)
                prefs.writeLots(book.copy(lots = remaining))
                prefs[cache] = codec.encodeToString(prefs.snapshot()
                    .forList(prefs.read(watchlist, defaults), remaining.map(Lot::symbol).toSet()))
                if (remaining.none { it.symbol == symbol }) prefs[yearEnds] = codec.encodeToString(prefs.read(yearEnds, emptyMap<String, YearEndClose>()) - symbol)
            } else if (next != old || group.size != 1) {
                val firstIndex = book.lots.indexOfFirst(::matches)
                val id = group.firstOrNull()?.id ?: "$accountId-v1-$symbol"
                val date = parseIsoDate(next.entryDate)?.toString() ?: today().toString()
                val lot = Lot(
                    id, symbol, next.shares, next.avgCost, date, next.totalCost,
                    next.history, next.dismissed, next.checkedDate,
                    basisDate = group.singleOrNull()?.basisDate, accountId = accountId,
                )
                val updated = book.lots.filterNot(::matches).toMutableList()
                if (firstIndex >= 0) updated.add(firstIndex.coerceAtMost(updated.size), lot) else updated.add(lot)
                prefs.writeLots(book.copy(lots = updated))
            }
        }
    }

    // The UI, widgets and poller collect independently. Key the single cached
    // chart snapshot by its stored JSON so selection/settings writes can reuse it.
    private var decodedSnapshot: Pair<String, Snapshot>? = null

    @Synchronized
    private fun Preferences.snapshot(): Snapshot {
        val raw = this[cache] ?: return Snapshot()
        decodedSnapshot?.let { (key, value) -> if (key == raw) return value }
        val value = codec.decodeFromString<Snapshot>(raw)
        decodedSnapshot = raw to value
        return value
    }

    val state = data.data.map {
        val accounts = it.accounts()
        val allLots = it.lotBook().lots
        val lots = allLots.filter { lot -> lot.accountId == accounts.selected }
        val taxTable = if (accounts.active.type.preTaxRetirement) PortfolioTable.RETIREMENT else PortfolioTable.TAXABLE
        MarketState(it.read(watchlist, defaults), it.read(settings, Settings()), it.snapshot(),
            it[selection], lots.merged(), it.read(yearEnds, emptyMap()), it.tablePrefs(PortfolioTable.RETURNS),
            lots, accounts, allLots, it.tablePrefs(taxTable), it.tablePrefs(PortfolioTable.ALL_ACCOUNTS))
    }.flowOn(Dispatchers.Default)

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
            it[cache] = codec.encodeToString(it.snapshot().forList(tickers, it.lotBook().lots.map(Lot::symbol).toSet()))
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
                    val snapshot = prefs.snapshot()
                    prefs[cache] = codec.encodeToString(snapshot.copy(quotes = snapshot.quotes + (ticker.symbol to quote)))
                }
            }
            if (reselect) prefs[selection] = ticker.symbol
        }
        request(ticker.symbol)
    }
    suspend fun saveSnapshot(transform: (Snapshot) -> Snapshot) {
        data.edit { it[cache] = codec.encodeToString(transform(it.snapshot()).forList(it.read(watchlist, defaults), it.lotBook().lots.map(Lot::symbol).toSet())) }
    }
    private fun Snapshot.forList(tickers: List<Ticker>, held: Set<String>): Snapshot {
        val symbols = tickers.map(Ticker::symbol).toSet() + held
        return copy(quotes = quotes.filterKeys(symbols::contains), failed = failed.intersect(symbols))
    }
}
