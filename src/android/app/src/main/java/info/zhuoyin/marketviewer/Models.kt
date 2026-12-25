package info.zhuoyin.marketviewer

import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
data class Ticker(val symbol: String, val name: String, val exchange: String = "",
    val exchangeCode: String = "", val assetType: String = "") : java.io.Serializable

val defaults = listOf(
    Ticker("VOO", "Vanguard S&P 500 ETF"), Ticker("QQQ", "Invesco QQQ Trust"),
    Ticker("IBKR", "Interactive Brokers Group, Inc."), Ticker("NVDA", "NVIDIA Corporation"),
    Ticker("SPCX", "Space Exploration Technologies"), Ticker("AMD", "Advanced Micro Devices, Inc."),
    Ticker("AAPL", "Apple Inc."), Ticker("GOOG", "Alphabet Inc."), Ticker("AMZN", "Amazon.com, Inc."),
    Ticker("META", "Meta Platforms, Inc."), Ticker("TSLA", "Tesla, Inc.")
)

@Serializable
data class Quote(val price: Double, val previous: Double?, val closes: List<Double?>, val fetched: Long, val source: String = "Yahoo Finance",
    val venue: VenueInfo = VenueInfo(), val print: SessionPrint? = null, val marketTime: Long? = null,
    val regularOpen: Double? = null, val regularHigh: Double? = null, val regularLow: Double? = null, val regularVolume: Long? = null,
    val yearHigh: Double? = null, val yearLow: Double? = null, val currency: String = "",
    // Older snapshots and alternative feeds may have prices without per-bar timestamps.
    val sparkTimes: List<Long> = emptyList()) {
    val change get() = previous?.let { price - it }
    val percent get() = previous?.takeIf { it > 0 }?.let { (price - it) / it * 100 }
}

@Serializable
data class Article(val title: String, val link: String, val publisher: String, val time: Long, val image: String?,
                   val symbols: List<String> = emptyList())

@Serializable
enum class Theme(val label: String) { Light("Light"), Dark("Dark"), System("Follow System");
    fun dark(systemDark: Boolean) = this == Dark || (this == System && systemDark)
}

enum class Schedule { None, Alarm, Periodic }

@Serializable
enum class Interval(val minutes: Int, val label: String) {
    One(1,"1 minute"), Five(5,"5 minutes"), Fifteen(15,"15 minutes"), Thirty(30,"30 minutes"),
    Hour(60,"1 hour"), Manual(0,"Manual only");
    val schedule get() = when (minutes) {
        0 -> Schedule.None
        in 1..14 -> Schedule.Alarm
        else -> Schedule.Periodic
    }
}
@Serializable
data class Settings(val interval: Interval = Interval.Fifteen, val invert: Boolean = false, val theme: Theme = Theme.System, val language: Language = Language.System)

@Serializable
data class Snapshot(
    val quotes: Map<String, Quote> = emptyMap(), val news: List<Article> = emptyList(),
    val failed: Set<String> = emptySet(), val newsFailed: Boolean = false, val attempted: Long = 0, val newsFetched: Long = 0
)
fun Snapshot.availableQuote(symbol: String) = quotes[symbol]?.takeIf { it.percent?.isFinite() == true }

data class MarketState(val tickers: List<Ticker> = defaults, val settings: Settings = Settings(), val snapshot: Snapshot = Snapshot(),
    val lastOpenedSymbol: String? = null, val positions: Map<String,Position> = emptyMap(), val yearEnds: Map<String,YearEndClose> = emptyMap(),
    val pnlTable: PnlTablePrefs = PnlTablePrefs(), val lots: List<Lot> = emptyList(),
    val accounts: AccountBook = AccountBook(), val allLots: List<Lot> = lots,
    val taxTable: PnlTablePrefs = if (accounts.active.type.preTaxRetirement) PortfolioTable.RETIREMENT.defaults()
        else PortfolioTable.TAXABLE.defaults(),
    val allTaxTable: PnlTablePrefs = PortfolioTable.ALL_ACCOUNTS.defaults())

internal fun MarketState.closeLabel(market: MarketSchedule, compact: Boolean = false): String {
    val stamp = tickers.mapNotNull { ticker ->
        val quote = snapshot.quotes[ticker.symbol] ?: return@mapNotNull null
        quote.marketTime?.takeIf { resolveVenue(ticker, quote.venue).kind == market.venue.kind }
    }.maxOrNull()
    return stamp?.let { "${if (market.chinese) "收盘" else "Close"} · ${market.timeLabel(it,if (compact && market.chinese) "M/d E" else "EEE MMM d")}" } ?: if (market.chinese) "收盘" else "Close"
}

fun formatPrice(price: Double?) = price?.let { String.format(Locale.US, if (it < 1) "%.4f" else "%.2f", it) } ?: "—"
fun formatChange(value: Double?, percent: Boolean): String {
    if (value == null || !value.isFinite()) return "N/A"
    return String.format(Locale.US, if (value == 0.0) "%.2f" else "%+.2f", value) + if (percent) "%" else ""
}

internal fun MarketState.portfolioTickers(): List<Ticker> {
    val watched = tickers.map(Ticker::symbol).toSet()
    val held = positions.keys + allLots.map(Lot::symbol)
    return tickers + held.minus(watched).sorted().map { symbol ->
        defaults.find { it.symbol == symbol } ?: Ticker(symbol, "")
    }
}

internal const val STALE_AFTER_MS = 7_200_000L
internal enum class QuoteBanner { Stale, Empty }
internal fun MarketState.quoteBanner(now: Long, finished: Boolean): QuoteBanner? {
    if (!finished || tickers.isEmpty()) return null
    val latest = tickers.mapNotNull { snapshot.quotes[it.symbol]?.fetched }.maxOrNull()
        ?: return QuoteBanner.Empty.takeIf { tickers.any { it.symbol in snapshot.failed } }
    return QuoteBanner.Stale.takeIf { now - latest >= STALE_AFTER_MS }
}
