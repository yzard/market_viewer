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
    fun configure(context: Context, state: MarketState) {
        val interval = state.settings.interval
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
                val clock = (context.applicationContext as MarketApplication).clock
                val delay = (refreshDue(state,clock,true)-clock.millis()).coerceAtLeast(1000)
                val due = SystemClock.elapsedRealtime() + delay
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

internal suspend fun MarketApplication.refreshWidget(minutes: Int) {
    val trigger = if (minutes == -1) RefreshTrigger.ManualWidget else {
        when (Interval.entries.find { it.minutes == minutes }?.schedule) {
            Schedule.Alarm -> RefreshTrigger.ShortAlarm
            Schedule.Periodic -> RefreshTrigger.PeriodicWidget
            else -> return
        }
    }
    refresh(trigger = trigger, widgetMinutes = minutes.takeIf { it >= 0 })
}

class QuoteWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as MarketApplication
        val minutes = inputData.getInt("minutes", -1)
        app.refreshWidget(minutes)
        WidgetRefresh.configure(app,app.store.state.first())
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
                val state = app.store.state.first()
                val interval = state.settings.interval
                when (intent.action) {
                    WidgetRefresh.MANUAL -> WidgetRefresh.enqueue(app, -1)
                    WidgetRefresh.ALARM -> {
                        if (interval.schedule == Schedule.Alarm) WidgetRefresh.enqueue(app, interval.minutes)
                    }
                    else -> WidgetRefresh.configure(app,state)
                }
            } finally { pending.finish() }
        }
    }
}
