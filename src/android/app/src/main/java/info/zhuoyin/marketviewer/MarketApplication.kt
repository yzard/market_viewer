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

enum class RefreshTrigger { Manual, Foreground, ShortAlarm, PeriodicWidget, ManualWidget }

open class MarketApplication : Application() {
    open val clock: java.time.Clock = java.time.Clock.systemUTC()
    val store by lazy { MarketStore(marketPreferences) }
    open val yahoo: MarketData = Yahoo()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val busy = MutableStateFlow(false)
    private val lock = Mutex()
    private val slots = Semaphore(4)

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            var interval: Interval? = null
            store.state.collect { state ->
                if (interval != state.settings.interval || state.settings.interval.schedule == Schedule.Alarm) {
                    WidgetRefresh.configure(this@MarketApplication, state)
                    interval = state.settings.interval
                }
                StockWidget.updateAll(this@MarketApplication, state)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        scope.launch { StockWidget.updateAll(this@MarketApplication, store.state.first()) }
    }

    suspend fun refresh(only: String? = null, trigger: RefreshTrigger = RefreshTrigger.Manual, widgetMinutes: Int? = null) = lock.withLock {
        val current = store.state.first()
        val widget = trigger in setOf(RefreshTrigger.PeriodicWidget, RefreshTrigger.ShortAlarm, RefreshTrigger.ManualWidget)
        if (widget && StockWidget.ids(this).isEmpty()) return@withLock
        if (widgetMinutes != null && widgetMinutes != current.settings.interval.minutes) return@withLock
        val timed = trigger == RefreshTrigger.Foreground || trigger == RefreshTrigger.ShortAlarm
        if (timed && refreshDue(current,clock,widget) > clock.millis()) return@withLock
        busy.value = true
        try {
            val tickers = current.tickers.filter { only == null || it.symbol == only }
            coroutineScope {
                val listings = tickers.map { ticker ->
                    val info = current.snapshot.quotes[ticker.symbol]?.venue
                    ticker.copy(exchangeCode = info?.exchange?.ifBlank { ticker.exchangeCode } ?: ticker.exchangeCode,
                        assetType = info?.type?.ifBlank { ticker.assetType } ?: ticker.assetType)
                }
                val batch = async { yahoo.sessionQuotes(listings,clock) }
                val quoteOnly = (timed || trigger == RefreshTrigger.PeriodicWidget) && tickers.isNotEmpty() && tickers.all {
                    val old = current.snapshot.quotes[it.symbol]
                    old != null && old.closes.isNotEmpty() && marketSchedule(it,old.venue,clock)?.session == Session.OVERNIGHT
                }
                val headlines = if (only == null && !quoteOnly) async { try { yahoo.news() } catch (_: IOException) { null } } else null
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
                val news = headlines?.await()
                store.saveSnapshot { old ->
                    val quotes = old.quotes.toMutableMap()
                    val failed = if (only == null) mutableSetOf() else old.failed.toMutableSet()
                    updates.forEach { (symbol, result) ->
                        result.onSuccess { quote ->
                            failed.remove(symbol)
                            if (quote == null) quotes.remove(symbol) else {
                                val cached = old.quotes[symbol]
                                quotes[symbol] = quote.copy(yearHigh = quote.yearHigh ?: cached?.yearHigh,
                                    yearLow = quote.yearLow ?: cached?.yearLow)
                            }
                        }.onFailure { failed.add(symbol) }
                    }
                    Snapshot(quotes, news ?: old.news, failed, if (headlines != null) news == null else old.newsFailed,
                        if (only == null) clock.millis() else old.attempted)
                }
            }
        } finally { busy.value = false }
    }
}
