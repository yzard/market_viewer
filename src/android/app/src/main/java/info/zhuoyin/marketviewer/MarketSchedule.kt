package info.zhuoyin.marketviewer

import java.time.*
import java.util.Locale
import kotlinx.serialization.Serializable

val eastern: ZoneId = ZoneId.of("America/New_York")
enum class Session(val label: String, val active: Boolean = true) {
    OVERNIGHT("Overnight"), PRE_MARKET("Pre-Market"), REGULAR("Regular"), AFTER_HOURS("After Hours"),
    PAUSED("Paused",false), CLOSED_WEEKEND("Market closed",false), CLOSED_HOLIDAY("Market closed",false)
}

@Serializable
data class VenueInfo(val exchange: String = "", val type: String = "", val zone: String = "",
    val periods: List<ProviderPeriod> = emptyList())

@Serializable
data class ProviderPeriod(val session: Session, val start: Long, val end: Long)

data class Venue(val name: String, val kind: CalendarKind, val zone: ZoneId, val nasdaq: Boolean = false) {
    val label get() = when (kind) {
        CalendarKind.US -> "US 23/5 · " + (if (nasdaq) "Nasdaq" else "NYSE Arca")
        CalendarKind.CRYPTO -> "Crypto · 24/7"
        CalendarKind.TORONTO -> "TSX · 9:30 AM–4:00 PM ET"
        else -> name
    }
}

fun resolveVenue(ticker: Ticker, info: VenueInfo): Venue {
    val code = info.exchange.ifBlank { ticker.exchangeCode }.ifBlank { ticker.exchange.substringBefore(" ·") }.uppercase(Locale.ROOT)
    val type = info.type.ifBlank { ticker.assetType }.ifBlank { ticker.exchange.substringAfter(" · ","") }
    val symbol = ticker.symbol
    if (type == "CRYPTOCURRENCY" || code == "CCC" || (type.isBlank() && symbol.endsWith("-USD")))
        return Venue("Crypto",CalendarKind.CRYPTO,ZoneOffset.UTC)
    if (symbol.endsWith(".TO") || code in setOf("TOR","TSX","TORONTO"))
        return Venue("TSX",CalendarKind.TORONTO,ZoneId.of("America/Toronto"))
    if (symbol.endsWith(".HK") || code in setOf("HKG","HKEX"))
        return Venue("HKEX",CalendarKind.HONG_KONG,ZoneId.of("Asia/Hong_Kong"))
    if (symbol.endsWith(".L") || code in setOf("LSE","LONDON"))
        return Venue("London Stock Exchange",CalendarKind.LONDON,ZoneId.of("Europe/London"))
    if (symbol in setOf("ES=F","MES=F","NQ=F","MNQ=F","RTY=F","YM=F","MYM=F","M2K=F"))
        return Venue("CME Globex · equity index",CalendarKind.CME,ZoneId.of("America/Chicago"))
    if (type in setOf("","EQUITY","ETF") && !symbol.endsWith("=F")) {
        val listing = when (code) {
            "NMS","NGM","NCM","NASDAQ","NASDAQGS","NASDAQGM","NASDAQCM" -> "Nasdaq"
            "NYQ","NYSE" -> "NYSE"
            "PCX","ARCX","NYSE ARCA","NYSEARCA" -> "NYSE Arca"
            "ASE","NYSEAMERICAN" -> "NYSE American"
            "BTS","BATS","CBOE" -> "Cboe BZX"
            "" -> defaults.find { it.symbol == symbol }?.let { if (symbol == "VOO") "NYSE Arca" else "Nasdaq" }
            else -> null
        }
        if (listing != null) return Venue(listing,CalendarKind.US,eastern,listing == "Nasdaq")
    }
    val zone = try { ZoneId.of(info.zone) } catch (_: DateTimeException) { ZoneOffset.UTC }
    return Venue(code.ifBlank { "Exchange" } + " · exchange periods",CalendarKind.PROVIDER,zone)
}

data class TradeWindow(val date: LocalDate, val start: Long, val overnightEnd: Long, val pre: Long,
    val regular: Long, val close: Long, val end: Long, val early: Boolean)

data class MarketSchedule(val venue: Venue, val now: ZonedDateTime, val session: Session,
    val tradeDate: LocalDate, val window: TradeWindow, val nextOpen: Long?, val holiday: String?, val locale: Locale = Locale.US) {
    internal val chinese get() = locale.language == "zh"
    internal val dayFormat get() = locale.dateFormat("EEE MMM d")
    internal val compactDay get() = if (chinese) locale.dateFormat("M/d E") else dayFormat
    internal val compactTime get() = locale.dateFormat("EEE h:mm a")
    val resume: String get() {
        val next = nextOpen?.let { Instant.ofEpochSecond(it).atZone(venue.zone) } ?: return if (chinese) "下次开盘时间未知" else "Next open unavailable"
        val day = if (next.toLocalDate() == now.toLocalDate()) "" else next.format(locale.dateFormat("EEE "))
        return day + next.format(locale.dateFormat("h:mm a"))
    }
    val closedReason get() = when (session) {
        Session.PAUSED -> "Paused"
        Session.CLOSED_HOLIDAY -> holiday ?: "Holiday"
        else -> "Weekend"
    }
    private val nextEvening get() = nextOpen?.let { Instant.ofEpochSecond(it).atZone(venue.zone) }
    internal val holidayWeekend get() = venue.kind == CalendarKind.US && nextEvening?.dayOfWeek == DayOfWeek.MONDAY &&
        nextEvening?.toLocalDate() != now.toLocalDate() && now.dayOfWeek in setOf(DayOfWeek.FRIDAY,DayOfWeek.SATURDAY,DayOfWeek.SUNDAY)
    val holidayClosure get() = session == Session.CLOSED_HOLIDAY || holidayWeekend
    val compactStart get(): String {
        val open = nextEvening ?: return if (chinese) "下次开盘时间未知" else "Next open unavailable"
        val tonight = open.toLocalDate() == now.toLocalDate() && open.hour >= 17
        if (chinese) return (if (tonight) "今晚 " else "") + resume
        return resume.replace(":00", "") + if (tonight) " tonight" else ""
    }
    fun reopenLine(compact: Boolean): String {
        val open = nextEvening ?: return if (chinese) "下次开盘时间未知" else "Next open unavailable"
        val next = venue.tradeDate(open.toInstant()).format(dayFormat)
        if (chinese) {
            val prefix = when { holidayWeekend -> "节假日周末 · "; session == Session.CLOSED_HOLIDAY -> "节假日 · "; session == Session.PAUSED -> "休市暂停 · "; else -> "" }
            return "$prefix${next}交易日 ${compactStart} 开盘"
        }
        if (venue.kind != CalendarKind.US) return "$next trading day starts $resume"
        val same = open.toLocalDate() == now.toLocalDate()
        val prefix = when {
            holidayWeekend -> "Holiday weekend · "
            session == Session.CLOSED_HOLIDAY -> "Holiday · "
            session == Session.PAUSED -> "Paused · "
            else -> ""
        }
        if (compact) return "$prefix$next starts $compactStart"
        val time = when {
            same -> "${open.format(locale.dateFormat("h:mm a"))} tonight"
            open.dayOfWeek == DayOfWeek.SUNDAY && (session != Session.CLOSED_HOLIDAY || now.dayOfWeek == DayOfWeek.FRIDAY) -> resume
            else -> "${open.format(dayFormat)}, ${open.format(locale.dateFormat("h:mm a"))}"
        }
        return "$prefix$next trading day starts $time"
    }
    private fun activeDayLine(compact: Boolean, stamp: Long): String {
        val day = tradeDate.format(dayFormat)
        if (chinese) {
            val date = if (compact) tradeDate.format(compactDay) else day
            val ends = if (window.early && session == Session.AFTER_HOURS) " · ${timeLabel(window.end,"h:mm a")} 结束" else ""
            return "${date}交易日 · ${timeLabel(stamp,if (compact) "EEE h:mm a" else "EEE h:mm a z")}$ends"
        }
        if (compact) return "$day trading day · ${Instant.ofEpochSecond(stamp).atZone(venue.zone).format(compactTime)}"
        val ends = if (window.early && session == Session.AFTER_HOURS) " · Ends ${timeLabel(window.end,"h:mm a")}" else ""
        return "$day trading day · ${timeLabel(stamp)}$ends"
    }

    fun detailDayLine(compact: Boolean, quoteTime: Long?) = when {
        !session.active -> reopenLine(compact)
        session == Session.REGULAR && !window.early -> null
        else -> activeDayLine(compact, quoteTime ?: now.toEpochSecond())
    }

    fun listStatus(compact: Boolean): String {
        val wall = if (compact) now.format(compactTime) else timeLabel()
        if (chinese && !session.active) return "${reopenLine(compact)} · $wall"
        if (session.active) {
            if (compact && window.early && session in setOf(Session.REGULAR,Session.PRE_MARKET))
                return if (chinese) "${timeLabel(window.close,"h:mm a")} 收盘 · $wall" else "Closes ${timeLabel(window.close,"h:mm a")} · $wall"
            return activeDayLine(compact, now.toEpochSecond())
        }
        val reopen = when {
            compact && session == Session.CLOSED_HOLIDAY && holiday != null && !holidayWeekend ->
                reopenLine(true)
            compact && holidayClosure -> "Holiday · Starts $compactStart"
            compact && window.early && session == Session.PAUSED -> "Starts $compactStart"
            else -> reopenLine(compact).removePrefix("Paused · ")
        }
        return "$reopen · $wall"
    }

    internal fun compactHeaderLines(): Pair<String,String> {
        val context = when {
            !session.active || window.early && session in setOf(Session.REGULAR,Session.PRE_MARKET) ->
                listStatus(true).substringBeforeLast(" · ")
            chinese -> "${tradeDate.format(compactDay)}交易日"
            else -> "${tradeDate.format(dayFormat)} trading day"
        }
        return context to timeLabel()
    }

    fun accepts(stamp: Long, kind: Session): Boolean = stamp <= now.toEpochSecond() && when (kind) {
        Session.OVERNIGHT -> stamp in window.start until window.overnightEnd
        Session.PRE_MARKET -> stamp in window.pre until window.regular
        Session.AFTER_HOURS -> stamp in window.close until window.end
        else -> false
    }
}

internal fun MarketSchedule.zoneLabel(time: Long, compact: Boolean): String {
    val zone = venue.zone.id
    if (chinese) when (zone) {
        "America/New_York", "America/Toronto" -> return if (compact) "美东" else "美东时间"
        "America/Chicago" -> return if (compact) "美中" else "美中时间"
        "Europe/London" -> return if (compact) "伦敦" else "伦敦时间"
        "Asia/Hong_Kong" -> return if (compact) "港时" else "香港时间"
        "UTC", "Etc/UTC", "Z" -> return "UTC"
    }
    if (compact && zone in setOf("America/New_York", "America/Toronto")) return "ET"
    return Instant.ofEpochSecond(time).atZone(venue.zone).format(locale.dateFormat("z"))
}

internal fun MarketSchedule.timeLabel(time: Long = now.toEpochSecond(), pattern: String = "EEE h:mm a z"): String {
    val stamp = Instant.ofEpochSecond(time).atZone(venue.zone)
    return when (pattern) {
        "z" -> zoneLabel(time, false)
        "EEE h:mm a z" -> stamp.format(compactTime) + " " + zoneLabel(time, false)
        else -> stamp.format(locale.dateFormat(pattern))
    }
}

fun Venue.tradeDate(stamp: Instant): LocalDate {
    val local = stamp.atZone(zone)
    val rolls = kind == CalendarKind.US && local.hour >= 21 || kind == CalendarKind.CME && local.hour >= 17
    return local.toLocalDate().plusDays(if (rolls) 1 else 0)
}

internal fun Venue.window(date: LocalDate): TradeWindow {
    val early = earlyDay(kind,date)
    fun at(hour: Int, minute: Int = 0, offset: Long = 0) =
        date.plusDays(offset).atTime(hour,minute).atZone(zone).toEpochSecond()
    if (kind == CalendarKind.US) {
        // NYSE calendar footnote 8 gives a shortened late session before Christmas 2027.
        val shortLate = early || (!nasdaq && date == LocalDate.of(2027,12,23))
        return TradeWindow(date,at(21,offset=-1),if (nasdaq) at(3,55) else at(4),
            at(4),at(9,30),at(if (early) 13 else 16),at(if (shortLate) 17 else 20),early)
    }
    val (start,end) = when (kind) {
        CalendarKind.TORONTO -> at(9,30) to at(if (early) 13 else 16)
        CalendarKind.LONDON -> at(8) to at(if (early) 12 else 16,30)
        CalendarKind.HONG_KONG -> at(9,30) to at(if (early) 12 else 16)
        CalendarKind.CME -> at(17,offset=-1) to at(16)
        CalendarKind.CRYPTO -> at(0) to at(0,offset=1)
        else -> error("Provider periods required")
    }
    return TradeWindow(date,start,start,start,start,end,end,early)
}

private fun providerSchedule(venue: Venue, now: ZonedDateTime, info: VenueInfo): MarketSchedule? {
    val stamp = now.toEpochSecond()
    val periods = info.periods.sortedBy { it.start }
    val current = periods.firstOrNull { stamp in it.start until it.end }
    fun dateOf(period: ProviderPeriod): LocalDate {
        val time = if (period.session == Session.PRE_MARKET) period.end else period.end-1
        return Instant.ofEpochSecond(time).atZone(venue.zone).toLocalDate()
    }
    val regulars = periods.filter { it.session == Session.REGULAR }
    val reference = current ?: periods.lastOrNull { it.start <= stamp } ?: periods.firstOrNull() ?: return null
    val date = dateOf(reference)
    val reg = regulars.firstOrNull { dateOf(it) == date } ?: return null
    val sameDay = periods.filter { dateOf(it) == date }
    val start = sameDay.minOf { it.start }
    val end = sameDay.maxOf { it.end }
    val window = TradeWindow(date,start,start,start,reg.start,reg.end,end,false)
    val session = current?.session ?: if (now.dayOfWeek.value >= 6) Session.CLOSED_WEEKEND else Session.PAUSED
    val next = periods.firstOrNull { it.start > stamp && (current == null || it.start >= end) }
    return MarketSchedule(venue,now,session,current?.let(::dateOf) ?: now.toLocalDate(),window,next?.start,null)
}

fun marketSchedule(ticker: Ticker, info: VenueInfo, clock: Clock): MarketSchedule? {
    val venue = resolveVenue(ticker,info)
    val now = clock.instant().atZone(venue.zone)
    val stamp = now.toEpochSecond()
    val today = now.toLocalDate()
    val date = venue.tradeDate(now.toInstant())
    val kind = venue.kind
    if (kind == CalendarKind.PROVIDER || kind == CalendarKind.HONG_KONG && date.year !in 2026..2027 ||
        kind == CalendarKind.CME && (date in holidays(CalendarKind.US,date.year) || earlyDay(CalendarKind.US,date))) {
        return providerSchedule(venue,now,info)
    }
    fun trading(d: LocalDate) = businessDay(kind,d)
    val candidate = venue.window(date)
    val lunch = kind == CalendarKind.HONG_KONG && trading(date) && !candidate.early && now.hour == 12
    val session = when {
        lunch -> Session.PAUSED
        trading(date) && stamp in candidate.start until candidate.end -> when {
            stamp < candidate.pre -> Session.OVERNIGHT // Nasdaq handoff retains the overnight label until pre-market.
            stamp < candidate.regular -> Session.PRE_MARKET
            stamp < candidate.close -> Session.REGULAR
            else -> Session.AFTER_HOURS
        }
        date in holidays(kind,date.year) || today in holidays(kind,today.year) -> Session.CLOSED_HOLIDAY
        today.dayOfWeek.value >= 6 || today.dayOfWeek == DayOfWeek.FRIDAY && stamp >= venue.window(today).end -> Session.CLOSED_WEEKEND
        kind == CalendarKind.US && !trading(today.plusDays(1)) -> Session.CLOSED_HOLIDAY
        else -> Session.PAUSED
    }
    var display = date
    while (!trading(display) || venue.window(display).start > stamp) display = display.minusDays(1)
    var next = date
    while (!trading(next) || venue.window(next).start <= stamp) next = next.plusDays(1)
    val nextOpen = if (kind == CalendarKind.HONG_KONG && trading(today) && !candidate.early && stamp >= candidate.start && now.hour < 13)
        today.atTime(13,0).atZone(venue.zone).toEpochSecond() else venue.window(next).start
    return MarketSchedule(venue,now,session,date,venue.window(display),nextOpen,
        holidays(kind,date.year)[date] ?: holidays(kind,today.year)[today])
}
