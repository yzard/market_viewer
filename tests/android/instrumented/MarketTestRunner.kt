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
    private val live = Yahoo()
    override val yahoo: MarketData = object : MarketData by live {
        override suspend fun search(query: String) = if (query.equals(UNLISTED, true)) emptyList() else live.search(query)
        override suspend fun quote(ticker: Ticker) = if (ticker.symbol == UNLISTED) null else live.quote(ticker)
        override suspend fun history(symbol: String, range: ChartRange) =
            when (symbol) {
                UNLISTED -> null
                "TESTCLOSED" -> {
                    val close = if (range == ChartRange.Day) "" else "104"
                    parseHistory("""{"chart":{"result":[{"meta":{"regularMarketPrice":104,"chartPreviousClose":100,
                        "regularMarketTime":500,"currentTradingPeriod":{"regular":{"start":100,"end":500}}},
                        "timestamp":[300],"indicators":{"quote":[{"open":[100],"close":[$close]}]}}]}}""",range)
                }
                else -> live.history(symbol, range)
            }
    }
}
