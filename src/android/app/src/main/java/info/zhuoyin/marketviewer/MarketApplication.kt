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

open class MarketApplication : Application() {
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
                if (interval != state.settings.interval) {
                    WidgetRefresh.configure(this@MarketApplication, state.settings.interval)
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

    suspend fun refresh(only: String? = null, minAge: Long = 0) = lock.withLock {
        val current = store.state.first()
        if (minAge > 0 && System.currentTimeMillis() - current.snapshot.attempted in 0 until minAge) return@withLock
        busy.value = true
        try {
            val tickers = current.tickers.filter { only == null || it.symbol == only }
            coroutineScope {
                val headlines = if (only == null) async { try { yahoo.news() } catch (_: IOException) { null } } else null
                val updates = tickers.map { ticker -> async {
                    slots.withPermit {
                        try { ticker.symbol to Result.success(yahoo.quote(ticker)) }
                        catch (error: IOException) { ticker.symbol to Result.failure(error) }
                    }
                } }.awaitAll()
                val news = headlines?.await()
                store.saveSnapshot { old ->
                    val quotes = old.quotes.toMutableMap()
                    val failed = if (only == null) mutableSetOf() else old.failed.toMutableSet()
                    updates.forEach { (symbol, result) ->
                        result.onSuccess { quote ->
                            failed.remove(symbol)
                            if (quote == null) quotes.remove(symbol) else quotes[symbol] = quote
                        }.onFailure { failed.add(symbol) }
                    }
                    Snapshot(quotes, news ?: old.news, failed, if (only == null) news == null else old.newsFailed,
                        if (only == null) System.currentTimeMillis() else old.attempted)
                }
            }
        } finally { busy.value = false }
    }
}
