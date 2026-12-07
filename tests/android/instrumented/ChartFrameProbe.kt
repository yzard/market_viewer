package info.zhuoyin.marketviewer

import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.time.Clock
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlin.math.sin
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onCompletion
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test

@CaptureOnly
class ChartFrameProbe {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private fun time() = SystemClock.elapsedRealtimeNanos() / 1_000_000
    private fun replayHistory(): String {
        val json = instrumentation.context.assets.open("nvda-dec4.json").bufferedReader().use { JSONObject(it.readText()) }
        val result = json.getJSONObject("chart").getJSONArray("result").getJSONObject(0)
        val start = result.getJSONObject("meta").getJSONObject("currentTradingPeriod").getJSONObject("regular").getLong("end") - 19 * 3600
        val quote = JSONObject()
        val times = JSONArray()
        for (i in 0 until 245) {
            times.put(start + i * 300)
            val open = 138 + sin(i * .18) * 1.7 + i * .008
            val close = open + if (i % 2 == 0) .17 else -.17
            for ((key, value) in mapOf("open" to open, "close" to close, "low" to minOf(open,close)-.09,
                "high" to maxOf(open,close)+.1, "volume" to (900+i*4).toDouble())) {
                if (!quote.has(key)) quote.put(key, JSONArray())
                quote.getJSONArray(key).put(value)
            }
        }
        result.put("timestamp", times).getJSONObject("indicators").put("quote", JSONArray().put(quote))
        return json.toString()
    }
    private fun replaySales(): String {
        val series = JSONArray()
        val start = LocalDateTime.parse("2026-12-03T21:00")
        for (i in 0 until 245) {
            val wall = start.plusMinutes(i.toLong())
            val label = wall.format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.US))
            series.put(JSONObject().put("x", wall.toInstant(java.time.ZoneOffset.UTC).toEpochMilli())
                .put("y", 138 + sin(i * .09)).put("z", JSONObject().put("dateTime", label)))
        }
        return JSONObject().put("data", JSONObject().put("symbol","NVDA").put("timeAsOf","Dec 4, 2026 1:04 AM ET").put("chart",series)).toString()
    }
    // The three broad session fills distinguish a chart from the white skeleton and launch window.
    private fun hasSessionBands(frame: Bitmap): Boolean {
        val night = Color.rgb(244, 244, 252)
        val activeNight = Color.rgb(234, 233, 249)
        val pre = Color.rgb(242, 248, 250)
        val futurePre = Color.rgb(247, 251, 252)
        val post = Color.rgb(246, 240, 252)
        val futurePost = Color.rgb(249, 245, 253)
        val counts = IntArray(3)
        val pixels = IntArray(337 * 295)
        frame.getPixels(pixels, 0, 337, 205, 65, 337, 295)
        for (pixel in pixels) {
            when (pixel) {
                night, activeNight -> counts[0]++
                pre, futurePre -> counts[1]++
                post, futurePost -> counts[2]++
            }
        }
        return counts.all { it > 400 }
    }

    @Test fun measure() {
        val mode = requireNotNull(InstrumentationRegistry.getArguments().getString("latency"))
        require(mode in setOf("immediate", "slow", "blocked", "live"))
        val app = instrumentation.targetContext.applicationContext as FixtureApplication
        val out = File(app.filesDir, "frames-$mode").apply { mkdirs() }
        app.clock = if (mode == "live") Clock.systemUTC() else Clock.fixed(
            LocalDateTime.parse("2026-12-04T17:45").atZone(eastern).toInstant(), eastern)
        runBlocking {
            app.store.changeSettings { it.copy(interval = Interval.Manual, theme = Theme.Light) }
            app.store.select("NVDA")
        }
        val yahooBody = replayHistory()
        val salesBody = replaySales()
        val live = Yahoo()
        val ready = AtomicLong()
        val done = AtomicLong()
        ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).use { sink ->
            val client = marketHttp.newBuilder().proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", sink.localPort))).build()
            val nasdaq = Yahoo(yahooSession()) { url ->
                when (mode) {
                    "blocked" -> client.get(url)
                    "live" -> marketHttp.get(url)
                    "slow" -> { Thread.sleep(2000); salesBody }
                    else -> salesBody
                }
            }
            app.testSource = object : MarketData by live {
                override suspend fun sessionQuotes(tickers: List<Ticker>, clock: Clock, liveOnly: Boolean) =
                    if (mode == "live") live.sessionQuotes(tickers, clock) else emptyMap()
                override suspend fun history(symbol: String, range: ChartRange): ChartHistory? {
                    val result = if (mode == "live") live.history(symbol, range) else withContext(Dispatchers.IO) { parseHistory(yahooBody, range) }
                    requireNotNull(result)
                    ready.set(time())
                    Log.i("ChartFrame", "$mode historyReady=${ready.get()} bars=${result.bars.size}")
                    return result
                }
                override fun lastSales(ticker: Ticker, info: VenueInfo, schedule: MarketSchedule) =
                    nasdaq.lastSales(ticker, info, schedule)
                        .onEach { Log.i("ChartFrame", "$mode series=${it.size} at=${time()}") }
                        .onCompletion { done.set(time()) }
            }
            val stop = AtomicBoolean()
            val firstFrame = AtomicLong()
            val captures = thread {
                var previousStart = 0L
                while (!stop.get()) {
                    val start = time()
                    val shot = instrumentation.uiAutomation.takeScreenshot()
                    val end = time()
                    if (shot != null) {
                        val small = Bitmap.createScaledBitmap(shot, 550, 442, true)
                        File(out, "${start}_${end}.png").outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 90, it) }
                        val historyReady = ready.get()
                        if (historyReady > 0 && firstFrame.get() == 0L && hasSessionBands(small)) {
                            firstFrame.set(end)
                            Log.i("ChartFrame", "$mode lastNegativeStart=$previousStart firstPositiveStart=$start firstPositiveEnd=$end")
                        }
                        previousStart = start
                        small.recycle()
                        shot.recycle()
                    }
                    Thread.sleep((125 - (time() - start)).coerceAtLeast(1))
                }
            }
            try {
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    val until = time() + 60000
                    while ((done.get() == 0L || firstFrame.get() == 0L) && time() < until) Thread.sleep(30)
                    check(ready.get() > 0 && done.get() > 0 && firstFrame.get() > 0)
                    Log.i("ChartFrame", "$mode salesDone=${done.get()}")
                    Thread.sleep(400)
                    scenario.onActivity {
                        val view = it.window.decorView
                        check(view.width == 2200 && view.height == 1768) { "Expected 2200x1768, measured ${view.width}x${view.height}" }
                    }
                }
            } finally {
                stop.set(true)
                captures.join()
                app.testSource = null
            }
        }
    }
}
