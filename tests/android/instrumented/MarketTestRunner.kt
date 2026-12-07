package info.zhuoyin.marketviewer

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

const val UNLISTED = "TESTNA"

class MarketTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
        super.newApplication(cl, FixtureApplication::class.java.name, context)
}

class FixtureApplication : MarketApplication() {
    override var clock: java.time.Clock = java.time.Clock.systemUTC()
    var replay: ChartHistory? = null
    fun useReplay(at: String) {
        clock = java.time.Clock.fixed(java.time.LocalDateTime.parse(at).atZone(eastern).toInstant(),eastern)
        val body = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context.assets
            .open("nvda-dec4.json").bufferedReader().use { it.readText() }
        val chart = requireNotNull(parseHistory(body,ChartRange.Day))
        val ticker = Ticker("NVDA","")
        val displayed = requireNotNull(marketSchedule(ticker,chart.venue,clock)).window
        // Before the regular open, replay the last completed regular session.
        val window = if (clock.instant().epochSecond < displayed.regular) {
            val before = java.time.Clock.fixed(java.time.Instant.ofEpochSecond(displayed.start-1),eastern)
            requireNotNull(marketSchedule(ticker,chart.venue,before)).window
        } else displayed
        val offset = window.regular - requireNotNull(chart.regular).first
        replay = chart.copy(bars = chart.bars.map { it.copy(time = it.time+offset) },marketTime = window.close,
            regular = window.regular until window.close,extended = null)
    }
    private val live = Yahoo()
    var testSource: MarketData? = null
    override val yahoo: MarketData get() = testSource ?: fixtureSource
    private val fixtureSource = object : MarketData by live {
        override suspend fun sessionQuotes(tickers: List<Ticker>, clock: java.time.Clock, liveOnly: Boolean) =
            if (replay != null) emptyMap() else live.sessionQuotes(tickers.filter { it.symbol != UNLISTED },clock,liveOnly)
        override fun lastSales(ticker: Ticker, info: VenueInfo, schedule: MarketSchedule) =
            if (replay != null) kotlinx.coroutines.flow.flowOf(emptyList()) else live.lastSales(ticker,info,schedule)
        override suspend fun search(query: String) = if (query.equals(UNLISTED, true)) emptyList() else live.search(query)
        override suspend fun quote(ticker: Ticker) = if (ticker.symbol == UNLISTED) null else live.quote(ticker)
        override suspend fun history(symbol: String, range: ChartRange) =
            when (symbol) {
                "NVDA" -> replay ?: live.history(symbol,range)
                UNLISTED -> null
                "TESTCLOSED" -> {
                    val close = if (range == ChartRange.Day) "" else "104"
                    parseHistory("""{"chart":{"result":[{"meta":{"regularMarketPrice":104,"chartPreviousClose":100,
                        "regularMarketTime":500,"currentTradingPeriod":{"regular":{"start":100,"end":500}}},
                        "timestamp":[300],"indicators":{"quote":[{"open":[100],"high":[104],"low":[100],"close":[$close]}]}}]}}""",range)
                }
                else -> live.history(symbol, range)
            }
    }
}
