package info.zhuoyin.marketviewer

import android.app.Application
import android.content.res.Configuration
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

enum class RefreshTrigger { Manual, ShortAlarm, PeriodicWidget, ManualWidget, ScreenOn }

open class MarketApplication : Application() {
    open val clock: java.time.Clock = java.time.Clock.systemUTC()
    val store by lazy { MarketStore(marketPreferences) { java.time.LocalDate.now(clock.withZone(eastern)) } }
    open val yahoo: MarketData = Yahoo()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val busy = MutableStateFlow(false)
    private val lock = Mutex()
    private val slots = Semaphore(4)

    private val headlines = android.util.LruCache<String, Pair<Long, List<Article>>>(12)
    private val newsLock = Mutex()

    internal suspend fun symbolHeadlines(symbol: String, refresh: Boolean): List<Article> = newsLock.withLock {
        val cached = headlines.get(symbol)
        if (!refresh && cached != null && clock.millis() - cached.first in 0 until 300_000L) cached.second
        else yahoo.symbolNews(symbol).also { headlines.put(symbol, clock.millis() to it) }
    }

    /** Test seam: the per-symbol cache outlives Activities, and connected tests share one process. */
    internal fun clearSymbolHeadlines() = headlines.evictAll()

    internal suspend fun marketHeadlines(refresh: Boolean) = newsLock.withLock {
        val snapshot = store.state.first().snapshot
        if (!refresh && !snapshot.newsFailed && snapshot.newsFetched > 0 && clock.millis() - snapshot.newsFetched in 0 until 300_000L)
            return@withLock
        try {
            val articles = yahoo.news()
            store.saveSnapshot { it.copy(news = articles, newsFetched = clock.millis(), newsFailed = false) }
        } catch (_: IOException) {
            store.saveSnapshot { it.copy(newsFailed = true) }
        }
    }

    internal val pollStatus = MutableStateFlow(PollStatus())
    private val live = MutableStateFlow<Map<String,Quote>>(emptyMap())
    internal val screenState by lazy { combine(store.state,live) { state, latest ->
        val quotes = state.snapshot.quotes + latest.filter { (symbol,q) -> q.fetched >= (state.snapshot.quotes[symbol]?.fetched ?: 0) }
        state.copy(snapshot = state.snapshot.copy(quotes = quotes))
    } }
    private val splitLock = Mutex()
    private val splitAttempts = mutableMapOf<String,Pair<String,List<Lot>>>()
    internal suspend fun checkSplits() = splitLock.withLock {
        checkSplits(store, yahoo, clock, splitAttempts)
    }

    private var lastWidgetSync = 0L
    private val sparkSync = mutableMapOf<String,Long>()
    internal var lastLaunchRefresh = Long.MIN_VALUE

    internal suspend fun poll(poller: ForegroundPoller, symbols: List<Ticker>) = coroutineScope {
        val base = screenState.first()
        val cache = MutableStateFlow(base.snapshot)
        val observer = launch { screenState.collect { cache.value = it.snapshot } }
        val bootstrap = launch {
            while (true) {
                val due = symbols.filter { ticker ->
                    val quote = cache.value.quotes[ticker.symbol]
                    val market = marketSchedule(ticker,quote?.venue ?: VenueInfo(),clock)
                    val last = sparkSync[ticker.symbol]
                    (last == null && (quote == null || quote.closes.isEmpty()) ||
                        market?.session == Session.REGULAR && clock.millis() - (last ?: 0) >= 300_000)
                }
                due.map { ticker -> async {
                    slots.withPermit {
                        val chart = try { yahoo.quote(ticker) } catch (_: IOException) { null }
                        sparkSync[ticker.symbol] = clock.millis()
                        if (chart != null) live.update { latest ->
                            val old = latest[ticker.symbol] ?: cache.value.quotes[ticker.symbol]
                            val merged = if (old == null) chart else {
                                val newer = (chart.marketTime ?: 0) >= (old.marketTime ?: 0)
                                (if (newer) chart else old).copy(closes = chart.closes,print = old.print,
                                    yearHigh = chart.yearHigh ?: old.yearHigh,yearLow = chart.yearLow ?: old.yearLow)
                            }
                            latest + (ticker.symbol to merged)
                        }
                    }
                } }.awaitAll()
                delay(300_000)
            }
        }
        launch { checkSplits() }
        try {
            poller.run(symbols, { cache.value }, { due ->
                val slow = launch { delay(1200); pollStatus.update { it.copy(updating = true) } }
                try { yahoo.sessionQuotes(due,clock,liveOnly = true) } finally { slow.cancel(); pollStatus.update { it.copy(updating = false) } }
            }, { rows ->
                val snapshot = cache.value
                val changed = rows.mapNotNull { (symbol,row) ->
                    val old = listOfNotNull(live.value[symbol],snapshot.quotes[symbol]).maxByOrNull(Quote::fetched)
                    val market = marketSchedule(symbols.first { it.symbol == symbol },row.venue,clock)
                    val merged = mergeQuote(old,row,market)
                    // A confirmed unchanged price still advances the freshness clock.
                    val received = if (row.fetched > merged.fetched) merged.copy(fetched = row.fetched) else merged
                    if (old == received) null else symbol to received
                }.toMap()
                if (changed.isNotEmpty()) live.update { it + changed }
                if (clock.millis() - lastWidgetSync >= 60_000) {
                    lastWidgetSync = clock.millis()
                    persistQuotes()
                }
            }, { status -> pollStatus.value = if (yahoo.quoteRetryAfter > clock.millis()) status.copy(failures = maxOf(1,status.failures)) else status })
        } finally { observer.cancel(); bootstrap.cancel() }
    }

    private suspend fun persistQuotes() {
        val latest = live.value
        if (latest.isEmpty()) return
        store.saveSnapshot { snapshot -> snapshot.copy(quotes = snapshot.quotes + latest.filter { (symbol,q) ->
            q.fetched >= (snapshot.quotes[symbol]?.fetched ?: 0)
        }) }
    }

    fun addOrRestore(ticker: Ticker, index: Int, cached: Quote?, select: Boolean) = scope.launch {
        store.addOrRestore(ticker,index,cached,select) { symbol ->
            refresh(symbol)
            StockWidget.updateAll(this@MarketApplication,store.state.first())
        }
    }

    fun flushWidgets() { scope.launch { persistQuotes(); StockWidget.updateAll(this@MarketApplication,store.state.first()) } }

    override fun onCreate() {
        super.onCreate()
        WidgetRefresh.listen(this)
        scope.launch {
            store.migratePositions(java.time.LocalDate.now(clock.withZone(eastern)))
            var previous: MarketState? = null
            store.state.collect { state ->
                val prior = previous
                if (prior?.settings?.interval != state.settings.interval || prior.tickers != state.tickers)
                    WidgetRefresh.configure(this@MarketApplication,state)
                if (prior?.settings != state.settings || prior.tickers != state.tickers || prior.snapshot != state.snapshot)
                    StockWidget.updateAll(this@MarketApplication,state)
                previous = state
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        scope.launch { StockWidget.updateAll(this@MarketApplication, store.state.first()) }
    }

    suspend fun refresh(only: String? = null, trigger: RefreshTrigger = RefreshTrigger.Manual, widgetMinutes: Int? = null) = lock.withLock {
        val current = store.state.first()
        val widget = trigger in setOf(RefreshTrigger.PeriodicWidget, RefreshTrigger.ShortAlarm, RefreshTrigger.ManualWidget, RefreshTrigger.ScreenOn)
        if (widget && StockWidget.ids(this).isEmpty()) return@withLock
        if (widgetMinutes != null && widgetMinutes != current.settings.interval.minutes) return@withLock
        val timed = trigger == RefreshTrigger.ShortAlarm
        if (timed && shortRefreshDue(current, clock, getSystemService(android.os.PowerManager::class.java).isInteractive) > clock.millis()) return@withLock
        busy.value = true
        try {
            val tickers = (if (widget) current.tickers else current.portfolioTickers()).filter { only == null || it.symbol == only }
            coroutineScope {
                val listings = tickers.map { ticker ->
                    val info = current.snapshot.quotes[ticker.symbol]?.venue
                    ticker.copy(exchangeCode = info?.exchange?.ifBlank { ticker.exchangeCode } ?: ticker.exchangeCode,
                        assetType = info?.type?.ifBlank { ticker.assetType } ?: ticker.assetType)
                }
                val batch = async { try { yahoo.sessionQuotes(listings,clock) } catch (_: IOException) { emptyMap() } }
                val quoteOnly = (timed || trigger == RefreshTrigger.PeriodicWidget || trigger == RefreshTrigger.ScreenOn) && tickers.isNotEmpty() && tickers.all {
                    val old = current.snapshot.quotes[it.symbol]
                    old != null && old.closes.isNotEmpty() && marketSchedule(it,old.venue,clock)?.session == Session.OVERNIGHT
                }
                val updates = tickers.map { ticker -> async {
                    slots.withPermit {
                        try {
                            val official = batch.await()[ticker.symbol]
                            val old = current.snapshot.quotes[ticker.symbol]
                            val chart = when {
                                official != null && official.closes.isNotEmpty() -> official
                                quoteOnly && official != null && old?.marketTime == official.marketTime -> old
                                else -> yahoo.quote(ticker)
                            }
                            val quote = official?.copy(closes = chart?.closes.orEmpty(),
                                previous = official.previous ?: chart?.previous,
                                yearHigh = official.yearHigh ?: chart?.yearHigh, yearLow = official.yearLow ?: chart?.yearLow,
                                venue = official.venue.copy(periods = chart?.venue?.periods.orEmpty())) ?: chart
                            ticker.symbol to Result.success(quote)
                        }
                        catch (error: IOException) {
                            val official = batch.await()[ticker.symbol]
                            ticker.symbol to (official?.let { Result.success(it) } ?: Result.failure(error))
                        }
                    }
                } }.awaitAll()
                store.saveSnapshot { old ->
                    val quotes = old.quotes.toMutableMap()
                    val failed = if (only == null) mutableSetOf() else old.failed.toMutableSet()
                    updates.forEach { (symbol, result) ->
                        result.onSuccess { quote ->
                            failed.remove(symbol)
                            val ticker = tickers.first { it.symbol == symbol }
                            val cached = old.quotes[symbol]
                            val market = marketSchedule(ticker, quote?.venue ?: cached?.venue ?: VenueInfo(), clock)
                            if (quote == null) {
                                if (cached.activePrint(market) != null || market.waitingSession(cached) != null) failed.add(symbol)
                                else if (only == null || symbol !in quotes) quotes.remove(symbol) else failed.add(symbol)
                            } else {
                                quotes[symbol] = quote.retainPrint(cached, market).retainPrint(live.value[symbol], market).copy(yearHigh = quote.yearHigh ?: cached?.yearHigh,
                                    yearLow = quote.yearLow ?: cached?.yearLow)
                            }
                        }.onFailure { failed.add(symbol) }
                    }
                    old.copy(quotes = quotes, failed = failed, attempted = if (only == null) clock.millis() else old.attempted)
                }
            }
        } finally { busy.value = false }
    }
}

internal suspend fun checkSplits(
    store: MarketStore,
    yahoo: MarketData,
    clock: java.time.Clock,
    splitAttempts: MutableMap<String, Pair<String, List<Lot>>>,
) {
    val state = store.state.first()
    for ((symbol, group) in state.lots.groupBy(Lot::symbol)) {
        val ticker = state.tickers.find { it.symbol == symbol } ?: Ticker(symbol, "")
        val venue = resolveVenue(ticker, state.snapshot.quotes[symbol]?.venue ?: VenueInfo())
        val date = splitTradeDate(state, symbol, clock)
        val due = group.filter { it.splitCutoff < date.toString() && it.checkedDate != date.toString() }
        if (due.isEmpty()) continue
        val attempt = date.toString() to due
        if (splitAttempts[symbol] == attempt) continue
        val earliest = due.mapNotNull { parseIsoDate(it.splitCutoff) }.minOrNull() ?: continue
        val events = try { yahoo.splits(symbol, earliest, venue.zone, clock) }
            catch (_: IOException) { splitAttempts[symbol] = attempt; continue }
        splitAttempts[symbol] = attempt
        if (events.isEmpty()) continue
        for (lot in due) store.updateLot(lot.id) { current ->
            if (current != lot) current else lot.adjust(events, date).copy(checkedDate = date.toString())
        }
    }
}
