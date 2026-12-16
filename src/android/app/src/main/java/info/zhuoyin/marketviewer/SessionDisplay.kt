package info.zhuoyin.marketviewer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.Clock
import kotlinx.coroutines.delay

internal val LocalMarketClock = staticCompositionLocalOf { Clock.systemUTC() }
@Composable internal fun displayClock(): Clock {
    val clock = LocalMarketClock.current
    val instant by produceState(clock.instant(),clock) {
        while (true) {
            value = clock.instant()
            delay(60_000 - clock.millis().mod(60_000L))
        }
    }
    return Clock.fixed(maxOf(instant,clock.instant()),clock.zone)
}

internal val Session.glyph get() = when (this) {
    Session.OVERNIGHT -> "☾"
    Session.PRE_MARKET -> "☀"
    Session.AFTER_HOURS -> "◐"
    else -> ""
}

internal data class SessionColors(val text: Int,val background: Int,val border: Int,val chart: Int,val divider: Int)

private val darkSessionColors = mapOf(
    Session.OVERNIGHT to SessionColors(0xff9e9bff.toInt(),0x295e5ce6.toInt(),0x407d7aff.toInt(),0x145e5ce6.toInt(),0x4d7d7aff.toInt()),
    Session.PRE_MARKET to SessionColors(0xff64d2ff.toInt(),0x2432ade6.toInt(),0x405ac8fa.toInt(),0x1232ade6.toInt(),0x4d64d2ff.toInt()),
    Session.AFTER_HOURS to SessionColors(0xffbf94ff.toInt(),0x24a277ff.toInt(),0x40a277ff.toInt(),0x14a277ff.toInt(),0x4da277ff.toInt()),
    Session.PAUSED to SessionColors(0xffffb340.toInt(),0x24ff9f0a.toInt(),0x40ff9f0a.toInt(),0x40ff9f0a.toInt(),0x38ffffff.toInt()),
    Session.CLOSED_WEEKEND to SessionColors(0xffaeaeb2.toInt(),0xff2c2c2e.toInt(),0x14ffffff.toInt(),0x14ffffff.toInt(),0x14ffffff.toInt()),
)

private val lightSessionColors = mapOf(
    Session.OVERNIGHT to SessionColors(0xff4338ca.toInt(),0x144845c7.toInt(),0x334845c7.toInt(),0x0f4845c7.toInt(),0x404845c7.toInt()),
    Session.PRE_MARKET to SessionColors(0xff006b9a.toInt(),0x140071a4.toInt(),0x330071a4.toInt(),0x0d0071a4.toInt(),0x400071a4.toInt()),
    Session.AFTER_HOURS to SessionColors(0xff6001d2.toInt(),0x146001d2.toInt(),0x336001d2.toInt(),0x0f6001d2.toInt(),0x406001d2.toInt()),
    Session.PAUSED to SessionColors(0xff8a5a00.toInt(),0x1a9a6700.toInt(),0x339a6700.toInt(),0x339a6700.toInt(),0x33000000.toInt()),
    Session.CLOSED_WEEKEND to SessionColors(0xff5a5a5e.toInt(),0xffefeff4.toInt(),0x0f000000.toInt(),0x0f000000.toInt(),0x0f000000.toInt()),
)

internal fun Session.colors(p: Palette): SessionColors {
    val colors = if (p.dark) darkSessionColors else lightSessionColors
    return colors[this] ?: colors.getValue(Session.CLOSED_WEEKEND)
}
internal fun Session.tint(p: Palette) = colors(p).text

internal val Session.icon: Int? get() = when (this) {
    Session.OVERNIGHT -> R.drawable.session_overnight
    Session.PRE_MARKET -> R.drawable.session_pre_market
    Session.AFTER_HOURS -> R.drawable.session_after_hours
    else -> null
}

@Composable internal fun SessionIcon(session: Session,size: Dp) {
    session.icon?.let { Icon(painterResource(it),null,Modifier.size(size),tint = Color(session.tint(LocalPalette.current))) }
}

internal fun Quote?.activePrint(schedule: MarketSchedule?) = this?.print?.takeIf {
    schedule != null && it.session == schedule.session && schedule.accepts(it.time,it.session)
}

internal fun MarketSchedule?.waitingSession(quote: Quote?): Session? =
    this?.session?.takeIf { quote != null && this.venue.kind == CalendarKind.US &&
        (it == Session.PRE_MARKET || it == Session.AFTER_HOURS) && quote.activePrint(this) == null }

internal fun MarketState.headerSchedule(clock: Clock): MarketSchedule? {
    var first: MarketSchedule? = null
    for (ticker in tickers) {
        val market = marketSchedule(ticker, snapshot.quotes[ticker.symbol]?.venue ?: VenueInfo(), clock) ?: continue
        if (market.venue.kind == CalendarKind.US) return market
        if (first == null) first = market
    }
    return first
}

@Composable internal fun SessionChip(session: Session, label: String = session.label) {
    val p = LocalPalette.current
    val colors = (if (label == "Market closed") Session.CLOSED_WEEKEND else session).colors(p)
    val tint = colors.text
    val shape = RoundedCornerShape(6.dp)
    Row(Modifier.height(20.dp).background(Color(colors.background),shape).border(.5.dp,Color(colors.border),shape)
        .padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        SessionIcon(session,10.dp)
        Label(label,11,tint,weight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun SessionHeader(schedule: MarketSchedule, print: SessionPrint?, price: Double?, invert: Boolean, landscape: Boolean) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val session = schedule.session
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val compact = configuration.screenWidthDp < 360 || configuration.fontScale >= 1.2f
    if (session != Session.REGULAR) FlowRow(Modifier.padding(top = if (landscape) 2.dp else 7.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        SessionChip(session,if (session.active) session.title(ctx) else ctx.getString(R.string.session_closed))
        if (!session.active) {
            val reason = if (session == Session.PAUSED) "" else "${schedule.reason(ctx)} · "
            val wall = if (compact) schedule.now.format(schedule.compactTime) else schedule.timeLabel()
            Label(reason + wall,12,p.secondary)
        }
        else if (print != null) {
            Label(formatPrice(print.price),13,p.text,weight = FontWeight.SemiBold)
            val delta = price?.let { print.price-it } ?: print.change
            val percent = price?.takeIf { it > 0 }?.let { 100*(print.price-it)/it } ?: print.percent
            if (delta != null && percent != null) Label("${formatChange(delta,false)} (${formatChange(percent,true)})",
                13,p.market(delta,invert).stroke,weight = FontWeight.SemiBold)
        } else Label(if (session == Session.OVERNIGHT) ctx.getString(R.string.session_no_overnight_trades) else ctx.getString(R.string.session_awaiting_quote),12,p.secondary)
        if (landscape) schedule.detailDayLine(true, print?.time)?.let { Label(it, 11, p.secondary) }
    }
    if (schedule.window.early && session in setOf(Session.PRE_MARKET,Session.REGULAR)) {
        val chip = RoundedCornerShape(6.dp)
        val gold = if (p.dark) 0xffffd60a.toInt() else 0xff8a5a00.toInt()
        Label(ctx.getString(R.string.session_early_close,schedule.timeLabel(schedule.window.close,"h:mm a")),11,gold,
            Modifier.padding(top = 4.dp).background(Color(if (p.dark) 0xff2c2210 else 0xfffff7e6),chip)
                .border(.5.dp,Color(gold).copy(alpha = .25f),chip).padding(horizontal = 7.dp,vertical = 3.dp))
    }
    if (schedule.window.early && session in setOf(Session.PRE_MARKET,Session.REGULAR))
        Label(ctx.getString(R.string.session_early_close_detail,schedule.timeLabel(schedule.window.close,"h:mm a"),schedule.timeLabel(schedule.window.end,"h:mm a")),12,p.secondary)
    if (!landscape || session == Session.REGULAR) schedule.detailDayLine(compact, print?.time)?.let { text ->
        Row(Modifier.padding(top = 5.dp),verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Spacer(Modifier.size(5.dp).background(Color(session.tint(p)),CircleShape))
            Label(text,12,p.secondary,lines = 2)
        }
    }
}
