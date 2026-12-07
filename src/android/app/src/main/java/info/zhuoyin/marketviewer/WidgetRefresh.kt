package info.zhuoyin.marketviewer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.*
import android.os.SystemClock
import androidx.work.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

object WidgetRefresh {
    const val ALARM = "info.zhuoyin.marketviewer.ALARM"
    const val MANUAL = "info.zhuoyin.marketviewer.REFRESH"
    private const val PERIODIC = "widget-periodic"
    private const val SHORT = "widget-short"
    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun action(context: Context, action: String) = PendingIntent.getBroadcast(context, 0,
        Intent(context, RefreshReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE)

    @Synchronized
    fun configure(context: Context, interval: Interval, rearm: Boolean = false) {
        val manager = WorkManager.getInstance(context)
        val alarms = context.getSystemService(AlarmManager::class.java)
        val alarm = action(context, ALARM)
        val schedule = if (StockWidget.ids(context).isEmpty()) Schedule.None else interval.schedule
        if (schedule != Schedule.Alarm) {
            alarms.cancel(alarm)
            manager.cancelUniqueWork(SHORT)
        }
        if (schedule != Schedule.Periodic) manager.cancelUniqueWork(PERIODIC)
        when (schedule) {
            Schedule.Periodic -> {
                val request = PeriodicWorkRequestBuilder<QuoteWorker>(interval.minutes.toLong(), TimeUnit.MINUTES)
                    .setConstraints(network).setInputData(workDataOf("minutes" to interval.minutes)).build()
                manager.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
            }
            Schedule.Alarm -> {
                // Keep an existing deadline across process starts and widget redraws.
                val prefs = context.getSharedPreferences("alarm", Context.MODE_PRIVATE)
                val now = SystemClock.elapsedRealtime()
                val previous = prefs.getLong("due", 0)
                val period = interval.minutes * 60_000L
                val due = if (!rearm && prefs.getInt("minutes", 0) == interval.minutes && previous in now..now+period) previous else now + period
                prefs.edit().putLong("due", due).putInt("minutes", interval.minutes).apply()
                alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, due, alarm)
            }
            Schedule.None -> Unit
        }
    }

    fun enqueue(context: Context, minutes: Int) {
        val request = OneTimeWorkRequestBuilder<QuoteWorker>().setConstraints(network)
            .setInputData(workDataOf("minutes" to minutes)).build()
        WorkManager.getInstance(context).enqueueUniqueWork(if (minutes < 0) "widget-manual" else SHORT,
            ExistingWorkPolicy.KEEP, request)
    }
}

class QuoteWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as MarketApplication
        val minutes = inputData.getInt("minutes", -1)
        if (StockWidget.ids(app).isEmpty()) return Result.success()
        if (minutes >= 0 && app.store.state.first().settings.interval.minutes != minutes) return Result.success()
        app.refresh(minAge = minutes.coerceAtLeast(0) * 60_000L)
        StockWidget.updateAll(app, app.store.state.first())
        return Result.success()
    }
}

class RefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as MarketApplication
        val pending = goAsync()
        app.scope.launch {
            try {
                val interval = app.store.state.first().settings.interval
                when (intent.action) {
                    WidgetRefresh.MANUAL -> WidgetRefresh.enqueue(app, -1)
                    WidgetRefresh.ALARM -> {
                        if (interval.schedule == Schedule.Alarm) WidgetRefresh.enqueue(app, interval.minutes)
                        WidgetRefresh.configure(app, interval, true)
                    }
                    else -> WidgetRefresh.configure(app, interval, true)
                }
            } finally { pending.finish() }
        }
    }
}
