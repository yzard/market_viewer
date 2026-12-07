package info.zhuoyin.marketviewer

import java.time.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class PositionsTest {
    private val ticker = Ticker("NVDA","")
    private val holding = Position(10.0,80.0,"2024-06-03")
    @Test fun tradeDateAndPriceBasisAcrossSessions() {
        for ((time,session) in listOf("02:00" to Session.OVERNIGHT,"07:00" to Session.PRE_MARKET,"11:00" to Session.REGULAR,
            "18:00" to Session.AFTER_HOURS,"21:30" to Session.OVERNIGHT)) {
            val instant = LocalDateTime.parse("2026-12-07T$time").atZone(eastern).toInstant()
            val market = marketSchedule(ticker,VenueInfo(),Clock.fixed(instant,eastern))!!
            val beforeOpen = session == Session.OVERNIGHT || session == Session.PRE_MARKET
            val regularTime = if (beforeOpen) market.window.regular - 86_400 else market.window.regular
            val print = SessionPrint(session,104.0,instant.epochSecond,"Fixture")
            val quote = Quote(100.0,95.0,emptyList(),0,marketTime = regularTime,print = print)
            val mark = if (session == Session.REGULAR) 100.0 else 104.0
            val result = returns(holding,quote,market)
            assertEquals(mark,result.mark)
            assertEquals((mark - if (beforeOpen) 100 else 95)*10,result.day)
            assertEquals((mark-80)*10,result.unrealized)
            assertEquals(result.unrealized,returns(holding.copy(entryDate=market.tradeDate.toString()),quote,market).day)
            assertNull(returns(holding,null,market).value)
        }
    }

    @Test fun splitsAreOrderedFilteredAndPersistedOnce() {
        val forward = SplitEvent("NVDA","2024-06-10",10.0,1.0)
        val reverse = SplitEvent("NVDA","2024-06-11",1.0,4.0)
        val today = LocalDate.parse("2024-06-11")
        val events = listOf(reverse,forward,forward,forward.copy(date=holding.entryDate),reverse.copy(date="2025-01-01"))
        val result = holding.adjust("NVDA",events,today)
        assertEquals(25.0,result.shares,0.0)
        assertEquals(32.0,result.avgCost,0.0)
        assertEquals(holding.totalCost,result.totalCost,0.0)
        val restored = Json.decodeFromString<PositionBook>(Json.encodeToString(PositionBook(1,mapOf("NVDA" to result))))
        assertEquals(result,restored.positions.getValue("NVDA").adjust("NVDA",events,today))
        assertEquals(listOf("NVDA:2024-06-10:10:1","NVDA:2024-06-11:1:4"),result.history.map { it.event.id })
        assertTrue(PositionBook().positions.isEmpty())
    }

    @Test fun splitParserUsesProviderDateAndRatio() {
        val json = """{"chart":{"result":[{"meta":{"symbol":"NVDA"},"events":{"splits":{"1":{"date":1718026200,"numerator":10,"denominator":1}}}}]}}"""
        assertEquals("NVDA:2024-06-10:10:1",parseSplits(json,"NVDA",eastern).single().id)
    }
}
