package info.zhuoyin.marketviewer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.*
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import androidx.work.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

object WidgetRefresh {
    const val ALARM = "info.zhuoyin.marketviewer.ALARM"
    const val MANUAL = "info.zhuoyin.marketviewer.REFRESH"
    private const val PERIODIC = "widget-periodic"
    private const val SHORT = "widget-short"
    private const val COMPANION = "widget-short-companion"
    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun action(context: Context, action: String) = PendingIntent.getBroadcast(context, 0,
        Intent(context, RefreshReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE)

    @Synchronized
    fun configure(context: Context, state: MarketState) {
        val interval = state.settings.interval
        val manager = WorkManager.getInstance(context)
        val alarms = context.getSystemService(AlarmManager::class.java)
        val alarm = action(context, ALARM)
        val schedule = if (StockWidget.ids(context).isEmpty()) Schedule.None else interval.schedule
        if (schedule != Schedule.Alarm) {
            alarms.cancel(alarm)
            manager.cancelUniqueWork(SHORT)
            manager.cancelUniqueWork(COMPANION)
        }
        if (schedule != Schedule.Periodic) manager.cancelUniqueWork(PERIODIC)
        when (schedule) {
            Schedule.Periodic -> {
                val request = PeriodicWorkRequestBuilder<QuoteWorker>(interval.minutes.toLong(), TimeUnit.MINUTES)
                    .setConstraints(network).setInputData(workDataOf("minutes" to interval.minutes)).build()
                manager.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
            }
            Schedule.Alarm -> {
                val clock = (context.applicationContext as MarketApplication).clock
                val interactive = context.getSystemService(PowerManager::class.java).isInteractive
                val delay = (shortRefreshDue(state, clock, interactive) - clock.millis()).coerceAtLeast(1000)
                val due = SystemClock.elapsedRealtime() + delay
                val exact = tryScheduleExact(canUseExact(context)) {
                    alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, due, alarm)
                }
                if (exact) {
                    manager.cancelUniqueWork(COMPANION)
                    return
                }
                val companion = OneTimeWorkRequestBuilder<ShortRefreshTrigger>()
                    .setInitialDelay(delay, TimeUnit.MILLISECONDS).setConstraints(network)
                    .setInputData(workDataOf("minutes" to interval.minutes)).build()
                manager.enqueueUniqueWork(COMPANION, ExistingWorkPolicy.REPLACE, companion)
                alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, due, alarm)
            }
            Schedule.None -> Unit
        }
    }

    fun listen(app: MarketApplication) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != Intent.ACTION_SCREEN_ON && intent.action != Intent.ACTION_USER_PRESENT) return
                val pending = goAsync()
                app.scope.launch {
                    try {
                        if (StockWidget.ids(app).isEmpty()) return@launch
                        val state = app.store.state.first()
                        StockWidget.updateAll(app, state)
                        if (needsWakeRefresh(state, app.clock)) enqueueWake(app)
                        if (state.settings.interval.schedule == Schedule.Alarm) configure(app, state)
                    } finally { pending.finish() }
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_USER_PRESENT) }
        androidx.core.content.ContextCompat.registerReceiver(app, receiver, filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private var lastWake: Long? = null
    @Synchronized private fun enqueueWake(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (lastWake?.let { now - it < 60_000 } == true) return
        lastWake = now
        val request = OneTimeWorkRequestBuilder<QuoteWorker>().setConstraints(network)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(workDataOf("minutes" to -2)).build()
        WorkManager.getInstance(context).enqueueUniqueWork("widget-screen-on", ExistingWorkPolicy.KEEP, request)
    }

    fun enqueue(context: Context, minutes: Int): Operation {
        val request = OneTimeWorkRequestBuilder<QuoteWorker>().setConstraints(network)
            .apply { if (minutes > 0) setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST) }
            .setInputData(workDataOf("minutes" to minutes)).build()
        return WorkManager.getInstance(context).enqueueUniqueWork(if (minutes < 0) "widget-manual" else SHORT,
            ExistingWorkPolicy.KEEP, request)
    }
}

internal suspend fun MarketApplication.refreshWidget(minutes: Int) {
    val trigger = if (minutes == -2) RefreshTrigger.ScreenOn else if (minutes == -1) RefreshTrigger.ManualWidget else {
        when (Interval.entries.find { it.minutes == minutes }?.schedule) {
            Schedule.Alarm -> RefreshTrigger.ShortAlarm
            Schedule.Periodic -> RefreshTrigger.PeriodicWidget
            else -> return
        }
    }
    refresh(trigger = trigger, widgetMinutes = minutes.takeIf { it >= 0 })
}

internal inline fun tryScheduleExact(permitted: Boolean, schedule: () -> Unit): Boolean {
    if (!permitted) return false
    return try {
        schedule()
        true
    } catch (_: SecurityException) {
        // Permission can change between canScheduleExactAlarms() and scheduling.
        false
    }
}

internal fun canUseExact(context: Context) = Build.VERSION.SDK_INT < 31 ||
    context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

internal fun shortRefreshDue(state: MarketState, clock: java.time.Clock, interactive: Boolean): Long {
    val due = refreshDue(state, clock, true)
    if (state.settings.interval != Interval.One || interactive) return due
    val freshest = state.tickers.maxOfOrNull { state.snapshot.quotes[it.symbol]?.fetched ?: 0L } ?: 0L
    return maxOf(due, maxOf(state.snapshot.attempted, freshest) + 300_000L)
}

// Delayed work cannot be expedited. Both triggers submit the same immediate, unique fetch.
class ShortRefreshTrigger(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        WidgetRefresh.enqueue(applicationContext, inputData.getInt("minutes", 1)).await()
        return Result.success()
    }
}

class QuoteWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun getForegroundInfo(): ForegroundInfo {
        val context = applicationContext
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        val name = context.getString(R.string.refresh)
        manager.createNotificationChannel(android.app.NotificationChannel("widget_refresh", name, android.app.NotificationManager.IMPORTANCE_MIN))
        val notification = android.app.Notification.Builder(context, "widget_refresh")
            .setSmallIcon(R.drawable.market_icon).setContentTitle(name).build()
        return ForegroundInfo(19, notification)
    }

    override suspend fun doWork(): Result {
        val app = applicationContext as MarketApplication
        val minutes = inputData.getInt("minutes", -1)
        try {
            app.refreshWidget(minutes)
            StockWidget.updateAll(app, app.store.state.first())
        } finally {
            withContext(NonCancellable) { WidgetRefresh.configure(app, app.store.state.first()) }
        }
        return Result.success()
    }
}

class RefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as MarketApplication
        val pending = goAsync()
        app.scope.launch {
            try {
                val state = app.store.state.first()
                val interval = state.settings.interval
                when (intent.action) {
                    WidgetRefresh.MANUAL -> WidgetRefresh.enqueue(app, -1).await()
                    WidgetRefresh.ALARM -> {
                        if (interval.schedule == Schedule.Alarm) WidgetRefresh.enqueue(app, interval.minutes).await()
                    }
                    else -> WidgetRefresh.configure(app,state)
                }
            } finally { pending.finish() }
        }
    }
}

internal fun needsWakeRefresh(state: MarketState, clock: java.time.Clock): Boolean {
    val now = clock.millis()
    val latest = state.tickers.mapNotNull { state.snapshot.quotes[it.symbol]?.fetched }.maxOrNull()
    if (latest != null && now - latest < 60_000) return false
    return state.tickers.any {
        val quote = state.snapshot.quotes[it.symbol]
        val schedule = marketSchedule(it, quote?.venue ?: VenueInfo(), clock)
        val settlement = schedule?.let { market -> market.window.end * 1000 + 120_000 }
        schedule == null || schedule.session.active || quote == null ||
            settlement != null && now >= settlement && quote.fetched < settlement
    }
}
