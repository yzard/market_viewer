package info.zhuoyin.marketviewer

import java.time.Clock

/** Absolute wall-clock deadline shared by the foreground timer and widget alarms. */
fun refreshDue(state: MarketState, clock: Clock, widget: Boolean): Long {
    val now = clock.millis()
    val previous = state.snapshot.attempted
    val minutes = state.settings.interval.minutes
    val period = minutes * 60_000L
    if (minutes !in 1..5 || state.tickers.isEmpty()) return previous + period
    if (previous == 0L) return now
    return state.tickers.minOf { ticker ->
        val market = marketSchedule(ticker,state.snapshot.quotes[ticker.symbol]?.venue ?: VenueInfo(),clock)
        if (market == null) return@minOf previous + period
        val window = market.window
        if (market.session.active) {
            val cadence = if (widget && market.session == Session.OVERNIGHT) maxOf(period,300_000) else period
            val nextBoundary = when (market.session) {
                Session.OVERNIGHT -> window.pre
                Session.PRE_MARKET -> window.regular
                Session.REGULAR -> window.close
                else -> window.end
            }
            val sessionStart = when (market.session) {
                Session.OVERNIGHT -> window.start
                Session.PRE_MARKET -> window.pre
                Session.REGULAR -> window.regular
                else -> window.close
            }
            if (previous < sessionStart*1000) now else minOf(previous + cadence,nextBoundary*1000)
        } else if (market.nextOpen != null && market.nextOpen < window.end) {
            market.nextOpen*1000
        } else {
            val settlement = (window.end+120)*1000
            when {
                previous < settlement -> maxOf(now,settlement)
                market.nextOpen != null -> market.nextOpen*1000
                else -> previous + period
            }
        }
    }
}
