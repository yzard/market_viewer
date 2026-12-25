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

enum class RefreshTrigger { Launch, Manual, ShortAlarm, PeriodicWidget, ManualWidget, ScreenOn }

open class MarketApplication : Application() {
    open val clock: java.time.Clock = java.time.Clock.systemUTC()
    val store by lazy { MarketStore(marketPreferences) { java.time.LocalDate.now(clock.withZone(eastern)) } }
    open val yahoo: MarketData by lazy {
        val session = yahooSession()
        session.limits.restore(getSharedPreferences("market-retry",MODE_PRIVATE))
        Yahoo(session,marketHttp::get)
    }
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
        val quotes = state.snapshot.quotes + latest.filter { (symbol,q) -> newest(q,state.snapshot.quotes[symbol]) === q }
        state.copy(snapshot = state.snapshot.copy(quotes = quotes))
    } }
    private val splitLock = Mutex()
    private val splitAttempts = mutableMapOf<String,Pair<String,List<Lot>>>()
    internal suspend fun checkSplits() = splitLock.withLock {
        checkSplits(store, yahoo, clock, splitAttempts)
    }

    private var lastWidgetSync = 0L
    private val sparkSync = java.util.concurrent.ConcurrentHashMap<String,Long>()
    internal var lastLaunchRefresh = Long.MIN_VALUE

    internal suspend fun poll(poller: ForegroundPoller, symbols: List<Ticker>) = coroutineScope {
        val bySymbol = symbols.associateBy(Ticker::symbol)
        val base = screenState.first()
        val cache = MutableStateFlow(base.snapshot)
        val observer = launch { screenState.collect { cache.value = it.snapshot } }
        val bootstrap = launch {
            while (true) {
                val due = symbols.filter { ticker ->
                    val snapshot = cache.value
                    val quote = snapshot.quotes[ticker.symbol]
                    val market = marketSchedule(ticker,quote?.venue ?: VenueInfo(),clock)
                    val last = sparkSync[ticker.symbol]
                    if (market?.session == Session.REGULAR && quote != null && last == null && quote.closes.isNotEmpty())
                        sparkSync.putIfAbsent(ticker.symbol,quote.fetched)
                    val missed = ticker.symbol in snapshot.failed && (last ?: 0L) < snapshot.attempted &&
                        (quote?.fetched ?: 0L) < snapshot.attempted
                    missed || needsChart(quote,market,last,clock.millis())
                }
                due.map { ticker -> async {
                    slots.withPermit {
                        val chart = withTimeoutOrNull(6_000L) {
                            try { yahoo.quote(ticker) } catch (_: IOException) { null }
                        }
                        sparkSync[ticker.symbol] = clock.millis()
                        if (chart != null) live.update { latest ->
                            val old = newest(latest[ticker.symbol],cache.value.quotes[ticker.symbol])
                            val merged = when {
                                old == null -> chart
                                chart.marketTime != null && chart.marketTime >= (old.marketTime ?: 0) ||
                                    old.marketTime == null && chart.marketTime == null ->
                                    receivedQuote(ticker,old,chart,clock)
                                else -> old.withChart(chart)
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
                try { loadQuotes(due,true) { publishLive(bySymbol,cache.value,it) } } finally { slow.cancel(); pollStatus.update { it.copy(updating = false) } }
            }, { rows ->
                publishLive(bySymbol,cache.value,rows)
                if (clock.millis() - lastWidgetSync >= 60_000) {
                    lastWidgetSync = clock.millis()
                    persistQuotes()
                }
            }, { status -> pollStatus.value = if (yahoo.quoteRetryAfter > clock.millis()) status.copy(failures = maxOf(1,status.failures)) else status })
        } finally { observer.cancel(); bootstrap.cancel() }
    }

    private fun publishLive(tickers: Map<String,Ticker>, snapshot: Snapshot, rows: Map<String,Quote>) {
        live.update { latest ->
            val changed = rows.mapNotNull { (symbol,row) ->
                val ticker = tickers[symbol] ?: return@mapNotNull null
                val old = newest(latest[symbol],snapshot.quotes[symbol])
                val merged = receivedQuote(ticker,old,row,clock)
                if (old == merged) null else symbol to merged
            }
            if (changed.isEmpty()) latest else latest + changed
        }
    }

    private suspend fun persistQuotes() {
        val latest = live.value
        if (latest.isEmpty()) return
        store.saveSnapshot { snapshot -> snapshot.copy(quotes = snapshot.quotes + latest.filter { (symbol,q) ->
            newest(q,snapshot.quotes[symbol]) === q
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

    private suspend fun loadQuotes(tickers: List<Ticker>, liveOnly: Boolean,
        publish: suspend (Map<String,Quote>) -> Unit): Map<String,Quote> {
        val source = yahoo
        return if (source is Yahoo) source.quoteBatches(tickers,clock,liveOnly,publish)
            else source.sessionQuotes(tickers,clock,liveOnly)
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
            val listings = tickers.map { ticker ->
                val info = current.snapshot.quotes[ticker.symbol]?.venue
                ticker.copy(exchangeCode = info?.exchange?.ifBlank { ticker.exchangeCode } ?: ticker.exchangeCode,
                    assetType = info?.type?.ifBlank { ticker.assetType } ?: ticker.assetType)
            }
            // New price timestamps must not keep an old sparkline fresh indefinitely.
            for (ticker in listings) {
                val cached = current.snapshot.quotes[ticker.symbol] ?: continue
                if (cached.closes.isNotEmpty() && !sparkSync.containsKey(ticker.symbol) &&
                    marketSchedule(ticker,cached.venue,clock)?.session == Session.REGULAR)
                    sparkSync.putIfAbsent(ticker.symbol,cached.fetched)
            }
            val bySymbol = listings.associateBy(Ticker::symbol)
            val published = mutableMapOf<String,Quote>()
            suspend fun publish(rows: Map<String,Quote>) {
                val changes = rows.filter { (symbol,row) -> symbol in bySymbol && published[symbol] != row }
                if (changes.isEmpty()) return
                published.putAll(changes)
                store.saveSnapshot { snapshot ->
                    val quotes = snapshot.quotes.toMutableMap()
                    changes.forEach { (symbol,row) ->
                        val cached = newest(live.value[symbol],quotes[symbol])
                        quotes[symbol] = receivedQuote(bySymbol.getValue(symbol),cached,row,clock)
                    }
                    snapshot.copy(quotes=quotes,failed=snapshot.failed - changes.keys)
                }
            }
            val batch = try {
                loadQuotes(listings,false) { rows ->
                    if (widget) publish(rows) else publishLive(bySymbol,current.snapshot,rows)
                }
            } catch (_: IOException) { emptyMap() }
            publish(batch)
            // Launch continues straight into the foreground chart loader. No second chart pass here.
            if (trigger != RefreshTrigger.Launch) {
                val publishedSnapshot = store.state.first().snapshot
                val pending = tickers.filter { ticker ->
                    val row = batch[ticker.symbol] ?: return@filter true
                    val cached = publishedSnapshot.quotes[ticker.symbol]
                    val market = marketSchedule(ticker,cached?.venue ?: row.venue,clock)
                    val manual = trigger == RefreshTrigger.Manual || trigger == RefreshTrigger.ManualWidget
                    val retryMissing = manual && current.snapshot.quotes[ticker.symbol]?.closes.isNullOrEmpty()
                    row.closes.isEmpty() && (retryMissing || needsChart(cached,market,sparkSync[ticker.symbol],clock.millis()))
                }
                val charts = java.util.concurrent.ConcurrentHashMap<String,Quote>()
                withTimeoutOrNull(6_000L) {
                    pending.map { ticker -> async {
                        slots.withPermit {
                            val chart = try { yahoo.quote(ticker) } catch (_: IOException) { null }
                            if (chart != null) {
                                val official = batch[ticker.symbol]
                                charts[ticker.symbol] = if (official == null) chart else official.withChart(chart)
                                sparkSync[ticker.symbol] = clock.millis()
                            }
                        }
                    } }.awaitAll()
                }
                publish(charts)
            }
            store.saveSnapshot { snapshot ->
                val missing = bySymbol.keys - published.keys
                snapshot.copy(failed=(snapshot.failed - published.keys) + missing,
                    attempted=if (only == null) clock.millis() else snapshot.attempted)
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
    for ((symbol, group) in state.allLots.groupBy(Lot::symbol)) {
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
