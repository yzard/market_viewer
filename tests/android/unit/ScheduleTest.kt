package info.zhuoyin.marketviewer

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class ScheduleTest {
    private fun clock(at: String) = Clock.fixed(LocalDateTime.parse(at).atZone(eastern).toInstant(),eastern)
    private fun schedule(at: String, code: String = "NMS") =
        requireNotNull(marketSchedule(Ticker("TEST",""),VenueInfo(code,"EQUITY"),clock(at)))
    private fun assertResume(m: MarketSchedule, at: String) = assertEquals(clock(at).instant().epochSecond,m.nextOpen)

    @Test fun sundayNightAndMondayMorningShareMondayDate() {
        for (at in listOf("2026-12-06T21:00","2026-12-06T23:59","2026-12-07T00:00","2026-12-07T03:54:59")) {
            val m = schedule(at)
            assertEquals(Session.OVERNIGHT,m.session)
            assertEquals(LocalDate.parse("2026-12-07"),m.tradeDate)
            assertEquals(clock("2026-12-06T21:00").instant().epochSecond,m.window.start)
            assertEquals(clock("2026-12-07T20:00").instant().epochSecond,m.window.end)
        }
    }

    @Test fun nasdaqHandoffRetainsOvernightLabelAndRejectsLateNasdaqTrades() {
        val m = schedule("2026-12-07T03:55")
        assertEquals(Session.OVERNIGHT,m.session)
        assertEquals(m.now.toEpochSecond(),m.window.overnightEnd)
        assertFalse(m.accepts(m.window.overnightEnd,Session.OVERNIGHT))
        val arca = schedule("2026-12-07T03:59:59","PCX")
        assertTrue(arca.accepts(arca.now.toEpochSecond(),Session.OVERNIGHT))
        for (code in listOf("PCX","NMS")) assertEquals(Session.PRE_MARKET,schedule("2026-12-07T04:00",code).session)
    }

    @Test fun ordinaryBoundariesAreHalfOpen() {
        assertEquals(Session.REGULAR,schedule("2026-12-07T09:30").session)
        assertEquals(Session.AFTER_HOURS,schedule("2026-12-07T16:00").session)
        for (at in listOf("2026-12-07T20:00","2026-12-07T20:30")) {
            val m = schedule(at)
            assertEquals(Session.PAUSED,m.session)
            assertEquals("Paused · Tue Dec 8 trading day starts 9:00 PM tonight",m.detailDayLine(false, null))
            assertEquals(LocalDate.parse("2026-12-07"),m.tradeDate)
        }
        for (at in listOf("2026-12-11T20:00","2026-12-11T22:00","2026-12-13T20:59")) {
            val m = schedule(at)
            assertEquals(Session.CLOSED_WEEKEND,m.session)
            assertResume(m,"2026-12-13T21:00")
        }
    }

    @Test fun christmas2026ClosesAtFiveThursdayAndReopensSunday() {
        val m = schedule("2026-12-24T13:00")
        assertTrue(m.window.early)
        assertEquals(Session.AFTER_HOURS,m.session)
        assertEquals(clock("2026-12-24T17:00").instant().epochSecond,m.window.end)
        for (at in listOf("2026-12-24T17:00","2026-12-24T21:00","2026-12-25T14:00","2026-12-27T20:59")) {
            val closed = schedule(at)
            assertFalse(closed.session.active)
            assertResume(closed,"2026-12-27T21:00")
            assertEquals(m.window,closed.window)
        }
        assertEquals(Session.OVERNIGHT,schedule("2026-12-27T21:00").session)
    }

    @Test fun newYear2027UsesThursdayFullClose() {
        val thu = schedule("2026-12-31T19:59")
        assertFalse(thu.window.early)
        assertEquals(Session.AFTER_HOURS,thu.session)
        for (at in listOf("2026-12-31T20:00","2027-01-01T12:00","2027-01-03T20:59")) assertResume(schedule(at),"2027-01-03T21:00")
        assertEquals(Session.OVERNIGHT,schedule("2027-01-03T21:00").session)
        assertTrue(businessDay(CalendarKind.US,LocalDate.parse("2027-12-31")))
    }

    @Test fun mlkSuppressesSundayNightButReopensMondayNight() {
        for (at in listOf("2027-01-17T21:00","2027-01-18T14:00","2027-01-18T20:59")) {
            val m = schedule(at)
            assertEquals(Session.CLOSED_HOLIDAY,m.session)
            assertResume(m,"2027-01-18T21:00")
            assertEquals(LocalDate.parse("2027-01-15"),m.window.date)
        }
        assertEquals("Holiday · Tue Jan 19 trading day starts 9:00 PM tonight",schedule("2027-01-18T14:00").detailDayLine(false, null))
        val open = schedule("2027-01-18T21:00")
        assertEquals(Session.OVERNIGHT,open.session)
        assertEquals(LocalDate.parse("2027-01-19"),open.tradeDate)
    }

    @Test fun thanksgivingReopensForAnEarlyFridayTradeDate() {
        val m = schedule("2026-11-26T12:00")
        assertEquals(Session.CLOSED_HOLIDAY,m.session)
        assertResume(m,"2026-11-26T21:00")
        val open = schedule("2026-11-26T21:00")
        assertEquals(Session.OVERNIGHT,open.session)
        assertTrue(open.window.early)
        assertEquals(clock("2026-11-27T13:00").instant().epochSecond,open.window.close)
        assertEquals(clock("2026-11-27T17:00").instant().epochSecond,open.window.end)
    }

    @Test fun goodFridayJuneteenthAndJulyObservance() {
        for ((at, holiday) in listOf("2027-03-26T10:00" to "Good Friday","2027-06-18T10:00" to "Juneteenth",
            "2027-07-05T10:00" to "Independence Day","2026-07-03T10:00" to "Independence Day")) {
            val m = schedule(at)
            assertEquals(Session.CLOSED_HOLIDAY,m.session)
            assertEquals(holiday,m.holiday)
        }
        assertFalse(schedule("2026-07-02T12:00").window.early)
        assertFalse(schedule("2027-07-02T12:00").window.early)
        assertTrue(schedule("2028-07-03T12:00").window.early)
    }

    @Test fun nonUsAndFallbackUseTheirOwnPeriods() {
        val c = clock("2027-01-18T14:00")
        fun market(symbol: String, info: VenueInfo = VenueInfo()) = marketSchedule(Ticker(symbol,""),info,c)!!
        assertEquals(Session.REGULAR,market("X.TO").session)
        assertEquals(Session.REGULAR,market("BTC-USD").session)
        assertEquals(CalendarKind.LONDON,market("X.L").venue.kind)
        val future = marketSchedule(Ticker("ES=F",""),VenueInfo(),clock("2026-12-06T18:00"))!!
        assertEquals(Session.REGULAR,future.session)
        assertEquals(LocalDate.parse("2026-12-07"),future.tradeDate)
        val fallback = market("ABC",VenueInfo("OTHER",periods = listOf(ProviderPeriod(Session.REGULAR,c.instant().epochSecond-60,c.instant().epochSecond+60))))
        assertEquals(Session.REGULAR,fallback.session)
        assertEquals(CalendarKind.PROVIDER,fallback.venue.kind)
    }

    @Test fun hongKongLunchAndLunarNewYearUseHongKongTime() {
        fun hongKong(at: String): MarketSchedule {
            val zone = ZoneId.of("Asia/Hong_Kong")
            val fixed = Clock.fixed(LocalDateTime.parse(at).atZone(zone).toInstant(),zone)
            return requireNotNull(marketSchedule(Ticker("0700.HK",""),VenueInfo(),fixed))
        }
        val lunch = hongKong("2026-12-07T12:30")
        assertEquals(Session.PAUSED,lunch.session)
        assertEquals("1:00 PM",lunch.resume)
        assertTrue(hongKong("2027-02-05T11:00").window.early)
        assertEquals(Session.CLOSED_HOLIDAY,hongKong("2027-02-08T10:00").session)
    }

    @Test fun arcaChristmas2027FootnoteChangesOnlyTheLateClose() {
        val date = "2027-12-23T16:30"
        val arca = schedule(date,"PCX")
        assertFalse(arca.window.early)
        assertEquals(clock("2027-12-23T16:00").instant().epochSecond,arca.window.close)
        assertEquals(clock("2027-12-23T17:00").instant().epochSecond,arca.window.end)
        assertEquals(clock("2027-12-23T20:00").instant().epochSecond,schedule(date).window.end)
    }

    @Test fun dstUsesEasternWallTimeAndKeepsTheMondayTradeDate() {
        val summer = schedule("2027-03-14T21:00")
        assertEquals(Session.OVERNIGHT,summer.session)
        assertEquals(Instant.parse("2027-03-15T01:00:00Z").epochSecond,summer.window.start)
        assertEquals(LocalDate.parse("2027-03-15"),summer.tradeDate)
    }

    @Test fun refreshSleepsUntilOpenAfterFinalSettlement() {
        fun due(at: String, last: String, widget: Boolean = false): Long {
            val state = MarketState(listOf(Ticker("NVDA","")),Settings(interval = Interval.One),
                Snapshot(attempted = clock(last).millis()))
            return refreshDue(state,clock(at),widget)
        }
        assertEquals(clock("2026-12-07T20:02").millis(),due("2026-12-07T20:00","2026-12-07T19:59"))
        assertEquals(clock("2026-12-07T21:00").millis(),due("2026-12-07T20:30","2026-12-07T20:02"))
        assertEquals(clock("2026-12-06T21:06").millis(),due("2026-12-06T21:05","2026-12-06T21:05"))
        assertEquals(clock("2026-12-06T21:10").millis(),due("2026-12-06T21:05","2026-12-06T21:05",true))
        assertEquals(clock("2027-01-18T21:00").millis(),due("2027-01-17T22:00","2027-01-15T20:02"))
    }
}
