package info.zhuoyin.marketviewer

import java.time.DayOfWeek.*
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters.*
import java.util.concurrent.ConcurrentHashMap

enum class CalendarKind { US, TORONTO, LONDON, HONG_KONG, CRYPTO, CME, PROVIDER }

private fun LocalDate.weekday() = dayOfWeek.value < 6
private fun LocalDate.mondayIfWeekend() = if (weekday()) this else with(next(MONDAY))
private fun LocalDate.observed() = when (dayOfWeek) {
    SATURDAY -> minusDays(1)
    SUNDAY -> plusDays(1)
    else -> this
}

// Gregorian computus (Meeus/Jones/Butcher).
private fun easter(year: Int): LocalDate {
    val a = year % 19
    val b = year / 100
    val c = year % 100
    val h = (19*a + b - b/4 - (b-(b+8)/25+1)/3 + 15) % 30
    val l = (32 + 2*(b%4) + 2*(c/4) - h - c%4) % 7
    val n = h + l - 7*((a + 11*h + 22*l)/451) + 114
    return LocalDate.of(year, n/31, n%31+1)
}

private val holidayCache = ConcurrentHashMap<Pair<CalendarKind,Int>, Map<LocalDate,String>>()

fun holidays(kind: CalendarKind, year: Int): Map<LocalDate,String> = holidayCache.computeIfAbsent(kind to year) {
    fun date(m: Int, d: Int) = LocalDate.of(year,m,d)
    fun monday(m: Int, n: Int) = date(m,1).with(dayOfWeekInMonth(n,MONDAY))
    val christmas = date(12,25)
    val newYear = date(1,1)
    val goodFriday = easter(year).minusDays(2)
    buildMap {
        if (kind == CalendarKind.US) {
            if (newYear.dayOfWeek != SATURDAY) put(newYear.observed(),"New Year's Day")
            put(monday(1,3),"MLK Day")
            put(monday(2,3),"Presidents' Day")
            put(goodFriday,"Good Friday")
            put(date(5,31).with(previousOrSame(MONDAY)),"Memorial Day")
            put(date(6,19).observed(),"Juneteenth")
            put(date(7,4).observed(),"Independence Day")
            put(monday(9,1),"Labor Day")
            put(date(11,1).with(dayOfWeekInMonth(4,THURSDAY)),"Thanksgiving")
            put(christmas.observed(),"Christmas")
        } else if (kind == CalendarKind.HONG_KONG) {
            // Published HKEX weekday closures. Later calendars use exchange periods.
            val closures = when (year) {
                2026 -> listOf("01-01","02-17","02-18","02-19","04-03","04-06","04-07","05-01","05-25","06-19","07-01","10-01","10-19","12-25")
                2027 -> listOf("01-01","02-08","02-09","03-26","03-29","04-05","05-13","06-09","07-01","09-16","10-01","10-08","12-27")
                else -> emptyList()
            }
            closures.forEach { put(LocalDate.parse("$year-$it"),"Hong Kong public holiday") }
        } else if (kind == CalendarKind.TORONTO || kind == CalendarKind.LONDON) {
            put(newYear.mondayIfWeekend(),"New Year's Day")
            put(goodFriday,"Good Friday")
            val christmasObserved = christmas.mondayIfWeekend()
            put(christmasObserved,"Christmas")
            val boxing = christmas.plusDays(1).mondayIfWeekend()
            put(if (boxing == christmasObserved) boxing.plusDays(1) else boxing,"Boxing Day")
            if (kind == CalendarKind.TORONTO) {
                put(monday(2,3),"Family Day")
                put(date(5,24).with(previousOrSame(MONDAY)),"Victoria Day")
                put(date(7,1).mondayIfWeekend(),"Canada Day")
                put(monday(8,1),"Civic Holiday")
                put(monday(9,1),"Labour Day")
                put(monday(10,2),"Thanksgiving")
            } else {
                put(goodFriday.plusDays(3),"Easter Monday")
                put(monday(5,1),"Early May bank holiday")
                put(date(5,31).with(previousOrSame(MONDAY)),"Spring bank holiday")
                put(date(8,31).with(previousOrSame(MONDAY)),"Summer bank holiday")
            }
        }
    }
}

internal fun businessDay(kind: CalendarKind, date: LocalDate) =
    kind == CalendarKind.CRYPTO || (date.weekday() && date !in holidays(kind,date.year))

internal fun earlyDay(kind: CalendarKind, date: LocalDate): Boolean {
    if (!businessDay(kind,date)) return false
    return when (kind) {
        CalendarKind.US -> date.monthValue == 7 && date.dayOfMonth == 3 ||
            date.monthValue == 12 && date.dayOfMonth == 24 ||
            date.monthValue == 11 && holidays(kind,date.year)[date.minusDays(1)] == "Thanksgiving"
        CalendarKind.HONG_KONG -> date.monthValue == 12 && date.dayOfMonth in setOf(24,31) ||
            date == LocalDate.of(2026,2,16) || date == LocalDate.of(2027,2,5)
        CalendarKind.TORONTO -> date.monthValue == 12 && date.dayOfMonth == 24
        CalendarKind.LONDON -> date.monthValue == 12 && date.dayOfMonth in setOf(24,31)
        else -> false
    }
}
