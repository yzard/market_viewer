package info.zhuoyin.marketviewer

import android.app.Activity
import android.app.Instrumentation
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class AccountPortfolioDeviceTest {
    @get:Rule val ui = createEmptyComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as FixtureApplication
    private fun state() = runBlocking { app.store.state.first() }
    private fun click(tag: String) = ui.onNodeWithTag(tag).performClick()
    private fun addAccount() {
        if (ui.onAllNodesWithTag("accountList").fetchSemanticsNodes().isNotEmpty()) {
            ui.onNodeWithTag("accountList").performScrollToIndex(state().accounts.entries.size + 1)
        }
        ui.onNodeWithTag("newAccount").assertIsDisplayed().performClick()
    }
    private fun text(label: String) = ui.onNodeWithText(label).performClick()
    private fun enter(tag: String, value: String) = ui.onNodeWithTag(tag).performScrollTo().performTextReplacement(value)

    private fun checkLotBadge(row: String, theme: Theme) {
        val badge = ui.onNode(hasText("#1") and hasAnyAncestor(hasTestTag(row)), useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        badge.assertIsDisplayed().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val result = layouts.single()
        assertFalse("$row truncated", result.isLineEllipsized(0))
        assertTrue("$row clipped", result.getLineRight(0) <= result.size.width + 1f)
        assertFalse(result.didOverflowHeight)
        assertEquals(Color(Palette(theme == Theme.Dark).lotBadgeText), result.layoutInput.style.color)
    }

    private fun checkMultiFileImport() {
        val first = app.cacheDir.resolve("sample-one.csv")
        val second = app.cacheDir.resolve("sample-two.csv")
        first.writeText("""
            "NVDA Lot Details for Demo as of 1:00 PM ET, 12/14/2026"
            Open Date,Quantity,Cost/Share,Cost Basis
            05/06/2026,100,99,9900
            Total,100,--,9900
        """.trimIndent())
        second.writeText("invalid")
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action != Intent.ACTION_OPEN_DOCUMENT) return null
                assertTrue(intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE,false))
                val selection = ClipData.newRawUri("lots",Uri.fromFile(first))
                selection.addItem(ClipData.Item(Uri.fromFile(second)))
                return Instrumentation.ActivityResult(Activity.RESULT_OK,Intent().apply { clipData=selection })
            }
        }
        inst.addMonitor(monitor)
        try {
            val before = state()
            click("importLots")
            text("Auto-detect")
            ui.waitUntil(5000) { ui.onAllNodesWithText("File 2",substring=true).fetchSemanticsNodes().isNotEmpty() }
            ui.onNode(hasText("Done") and hasAnyAncestor(isDialog())).performClick()
            assertEquals(before.allLots,state().allLots)
            second.writeText("""
                AMD (EXAMPLE)
                Test account
                Acquired,Quantity,Average cost basis,Cost basis total
                06/01/2026,1.25,100,125
                The data and information in this spreadsheet is provided for reference.
                Brokerage services are provided by Fidelity Brokerage Services.
                Date downloaded Dec-14-2026 8:50 a.m ET
            """.trimIndent())
            click("importLots")
            text("Auto-detect")
            ui.waitUntil(5000) { ui.onAllNodesWithTag("appendLots").fetchSemanticsNodes().isNotEmpty() }
            ui.onNodeWithText("Files to append · 2").assertExists()
            assertEquals(before.allLots,state().allLots)
            click("appendLots")
            ui.waitUntil(5000) { state().lots.size == before.lots.size + 2 }
            val added = state().allLots.drop(before.allLots.size)
            assertEquals(listOf("NVDA","AMD"),added.map(Lot::symbol))
            assertTrue(added.all { it.accountId == before.accounts.selected })
            assertEquals(before.allLots,state().allLots.take(before.allLots.size))
            ui.waitUntil(5000) { ui.onAllNodesWithText("Lots added",substring=true).fetchSemanticsNodes().isNotEmpty() }
            ui.onNode(hasText("Done") and hasAnyAncestor(isDialog())).performClick()
        } finally {
            inst.removeMonitor(monitor)
            first.delete()
            second.delete()
        }
    }

    @Test fun accountSwitchTaxEditingPrivacyAndLotUndo() {
        val theme = if (InstrumentationRegistry.getArguments().getString("lotTheme") == "light") Theme.Light else Theme.Dark
        assumeTrue(UiDevice.getInstance(inst).executeShellCommand("getprop ro.kernel.qemu").trim() == "1")
        val saved = runBlocking { app.marketPreferences.data.first() }
        val clock = app.clock
        val source = app.testSource
        val replay = app.replay
        val priorLaunch = app.lastLaunchRefresh
        try {
            app.useReplay("2026-12-15T12:00")
            app.lastLaunchRefresh = app.clock.millis()
            val q = Quote(119.22,123.62, listOf(123.62,119.22),app.clock.millis(),venue=VenueInfo("NMS"),currency="USD")
            val tickers = listOf("NVDA","AMD","AAPL","MSFT","QQQ").map { symbol ->
                defaults.firstOrNull { it.symbol==symbol } ?: Ticker(symbol,symbol,exchangeCode="NMS")
            }
            val quotes = tickers.mapIndexed { i,t ->
                t.symbol to q.copy(price=listOf(119.22,415.79,327.68,422.28,626.53)[i],
                    previous=listOf(123.62,408.5,332.67,428.19,631.8)[i])
            }.toMap()
            app.testSource = object : MarketData by app.yahoo {
                override suspend fun sessionQuotes(tickers: List<Ticker>,clock: Clock,liveOnly: Boolean) = if(liveOnly) emptyMap() else quotes
                override suspend fun quote(ticker: Ticker) = quotes[ticker.symbol]
                override suspend fun history(symbol: String,range: ChartRange) = app.replay
                override suspend fun yearEnd(symbol: String,date: LocalDate,zone: ZoneId) = null
                override suspend fun splits(symbol: String,from: LocalDate,zone: ZoneId,clock: Clock) = emptyList<SplitEvent>()
            }
            runBlocking {
                app.marketPreferences.edit { it.clear() }
                app.store.changeSettings { it.copy(language=Language.English,theme=theme,interval=Interval.Manual) }
                app.store.editList { tickers }
                app.store.addLot(Lot("long","NVDA",80.0,86.0,"2024-05-16"))
                app.store.addLot(Lot("short","NVDA",60.0,98.0,"2026-03-09"))
                app.store.addLot(Lot("third","NVDA",40.0,112.0,"2026-10-12"))
                app.store.addLot(Lot("two","AMD",35.0,296.0,"2025-02-10"))
                app.store.addLot(Lot("three","AAPL",30.0,274.0,"2025-08-01"))
                app.store.addLot(Lot("four","MSFT",24.0,439.0,"2026-08-07"))
                app.store.addLot(Lot("five","QQQ",12.0,581.0,"2026-05-05"))
                app.store.saveSnapshot { Snapshot(quotes=quotes,attempted=app.clock.millis()) }
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNodeWithContentDescription("More").performClick()
                ui.onNodeWithText("Edit Positions").assertDoesNotExist()
                text("Portfolio")
                ui.onNodeWithTag("importLots").assertDoesNotExist()
                ui.onNodeWithTag("accountSettings").assertDoesNotExist()
                ui.onNodeWithTag("pnlEditColumns").assertIsDisplayed()
                ui.onNodeWithTag("taxSummary").assertHasNoClickAction()
                val title = ui.onNodeWithTag("portfolioTitle").fetchSemanticsNode().boundsInRoot
                val gear = ui.onNodeWithTag("taxSettings").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                assertTrue(gear.left >= title.right && gear.left - title.right < gear.width / 4)
                assertTrue(gear.center.y in title.top..title.bottom)
                val exit = ui.onNodeWithTag("portfolioExit").fetchSemanticsNode().boundsInRoot
                assertTrue(exit.left >= gear.right && exit.center.y in title.top..title.bottom)
                if (ui.onAllNodesWithTag("toggleRail").fetchSemanticsNodes().isNotEmpty()) {
                    ui.onNode(hasTestTag("taxSettings") and hasAnyAncestor(hasTestTag("accountRail"))).assertIsDisplayed()
                    val rail = ui.onNodeWithTag("accountRail").fetchSemanticsNode().boundsInRoot
                    val toggle = ui.onNodeWithTag("toggleRail").fetchSemanticsNode().boundsInRoot
                    assertTrue(exit.right <= rail.right && toggle.center.y > rail.bottom - toggle.height)
                    val add = ui.onNodeWithTag("newAccount").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    assertTrue(add.top >= ui.onNodeWithTag("account_default").fetchSemanticsNode().boundsInRoot.bottom)
                    val before = ui.onNodeWithTag("accountContent").fetchSemanticsNode().boundsInRoot.width
                    click("toggleRail")
                    ui.onNodeWithTag("account_default").assertDoesNotExist()
                    ui.onNodeWithTag("portfolioTitle").assertDoesNotExist()
                    ui.onNode(hasTestTag("taxSettings") and hasAnyAncestor(hasTestTag("accountRail"))).assertIsDisplayed()
                    ui.onNodeWithTag("newAccount").assertDoesNotExist()
                    val collapsedExit = ui.onNodeWithTag("portfolioExit").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                    assertEquals(exit.top,collapsedExit.top,1f)
                    assertTrue(collapsedExit.bottom <= ui.onNodeWithTag("taxSettings").fetchSemanticsNode().boundsInRoot.top)
                    assertTrue(ui.onNodeWithTag("accountContent").fetchSemanticsNode().boundsInRoot.width > before)
                    click("toggleRail")
                    ui.onNodeWithTag("account_default").assertExists()
                }
                click("editHoldings")
                click("importLots")
                ui.onNodeWithText("Auto-detect").assertIsDisplayed()
                ui.onNodeWithText("Charles Schwab").assertIsDisplayed()
                ui.onNodeWithText("Fidelity").assertIsDisplayed()
                ui.onNodeWithText("Cancel").performClick()
                ui.onNodeWithTag("holdingsEditor").assertIsDisplayed()
                ui.onNodeWithTag("lotRow_long").assertDoesNotExist()
                click("expand_NVDA")
                ui.onNodeWithTag("lotRow_long").assertExists()
                ui.onNodeWithTag("lotRow_short").assertExists()
                checkLotBadge("lotRow_long", theme)
                ui.onNodeWithTag("lotSymbol_long",useUnmergedTree=true).assertDoesNotExist()
                ui.onAllNodesWithText("NVDA").assertCountEquals(1)
                click("expand_NVDA")
                ui.onNodeWithTag("lotRow_long").assertDoesNotExist()
                click("lotGroup_NVDA")
                ui.onNodeWithTag("lotRow_long").assertExists()
                ui.onNode(hasText("NVDA") and hasAnyAncestor(hasTestTag("lotRow_long")),
                    useUnmergedTree=true).assertDoesNotExist()
                ui.onNode(hasText("NVDA") and hasAnyAncestor(hasTestTag("lotEntryRow")),
                    useUnmergedTree=true).assertDoesNotExist()
                ui.onNode(hasTestTag("lotHeader_symbol") and !hasAnyAncestor(hasTestTag("holdingsEditor")),
                    useUnmergedTree=true).assertDoesNotExist()
                ui.onNodeWithTag("lotCost_long").assertExists()
                click("finishSymbolLots")
                ui.onNodeWithTag("pnlEditColumns").assertDoesNotExist()
                click("accountSettings")
                enter("accountName","Core")
                ui.onNodeWithTag("accountAGI").assertDoesNotExist()
                click("saveAccount")
                ui.waitUntil(5000) { state().accounts.active.name=="Core" }
                click("finishHoldings")
                click("taxSettings")
                text("Married filing jointly")
                enter("accountAGI","128000")
                ui.onNodeWithTag("residenceInfo").performScrollTo().performClick()
                click("closeHelp")
                ui.onNodeWithTag("residence").performScrollTo().performClick()
                click("residence_NewYorkCity")
                enter("residentIncome","129000")
                enter("SelfExternal","4500")
                enter("SpouseExternal","2500")
                click("saveHousehold")
                ui.waitUntil(5000) { state().accounts.household?.agi==128000.0 }
                assertEquals(Residence.NewYorkCity,state().accounts.household!!.residence)
                assertEquals(129000.0,state().accounts.household!!.stateIncome!!,0.0)
                for (id in listOf("shares","avg_cost","open_pnl","open_pct","st_tax","lt_tax","state_tax","city_tax","total_tax")) {
                    ui.onNodeWithTag("pnlHeader_$id").assertExists()
                }
                ui.onNodeWithTag("pnlEditColumns").assertIsDisplayed()
                val prefs = state().pnlTable
                click("pnlEditColumns")
                ui.onNodeWithTag("pnlColCheck_symbol").assertIsNotEnabled()
                ui.onNodeWithTag("pnlColUp_open_pct").performScrollTo().performClick()
                ui.waitUntil(5000) { state().taxTable.order[3] == "open_pct" }
                ui.onNodeWithTag("pnlColCheck_open_pct").performScrollTo().performClick()
                ui.waitUntil(5000) { "open_pct" in state().taxTable.hidden }
                for (id in listOf("open_date","price","market_value")) {
                    ui.onNode(hasScrollToIndexAction() and hasAnyAncestor(hasTestTag("pnlColumnSheet")))
                        .performScrollToKey(id)
                    ui.onNodeWithTag("pnlColCheck_$id").assertIsOff().performClick()
                    ui.waitUntil(5000) { id !in state().taxTable.hidden }
                }
                click("finishColumns")
                for (id in listOf("open_date","price","market_value")) {
                    ui.onNodeWithTag("pnlHeader_$id").assertExists()
                }
                ui.onNodeWithTag("pnlHeader_open_pct").assertDoesNotExist()
                assertEquals(prefs, state().pnlTable)
                fun cell(tag: String, value: String) {
                    ui.onNode(hasText(value) and hasAnyAncestor(hasTestTag("pnlCell_$tag")),
                        useUnmergedTree = true).assertExists()
                }
                cell("NVDA_shares","180")
                cell("NVDA_avg_cost","$95.78")
                click("expandHolding_NVDA")
                cell("lot_long_shares","80")
                cell("lot_long_avg_cost","$86.00")
                checkLotBadge("taxRow_lot_long", theme)
                ui.onNodeWithTag("taxRow_lot_short").assertExists()
                click("returnsTab")
                ui.onNodeWithTag("pnlHeader_open_pct").assertExists()
                ui.onNodeWithTag("pnlEditColumns").assertIsDisplayed()
                checkLotBadge("pnlScrollRow_lot_long", theme)
                ui.onNodeWithTag("pnlScrollRow_lot_short").assertExists()
                click("expandHolding_NVDA")
                ui.onNodeWithTag("pnlScrollRow_lot_long").assertDoesNotExist()
                click("taxTab")
                ui.onNodeWithTag("pnlEditColumns").assertIsDisplayed()
                ui.onNodeWithTag("pnlHeader_open_pct").assertDoesNotExist()
                click("pnlEditColumns")
                click("pnlColReset")
                click("finishColumns")
                ui.onNodeWithTag("pnlHeader_open_pct").assertExists()
                ui.onNodeWithTag("taxRow_NVDA").performScrollTo().performClick()
                ui.onNodeWithTag("importLots").assertDoesNotExist()
                click("removeLot_short")
                text("Delete")
                ui.waitUntil(5000) { state().lots.size==6 }
                text("Undo")
                ui.waitUntil(5000) { state().lots.size==7 }
                text("Done")
                addAccount()
                enter("accountName","Pension")
                text("Traditional IRA")
                enter("iraAge","55")
                enter("iraAmount","5000")
                ui.onNodeWithTag("iraIncome").assertDoesNotExist()
                ui.onNodeWithText("Spouse").performScrollTo().performClick()
                click("saveAccount")
                ui.waitUntil(5000) { state().accounts.active.name=="Pension" }
                assertEquals(Taxpayer.Spouse,state().accounts.active.pension.taxpayer)
                val ira = state().accounts.selected
                assertTrue(state().lots.isEmpty())
                runBlocking { app.store.addLot(Lot("ira","NVDA",100.0,99.0,"2026-05-06",accountId=ira)) }
                ui.waitUntil(5000) { ui.onAllNodesWithTag("pnlHeader_ira_tax").fetchSemanticsNodes().isNotEmpty() }
                ui.onNodeWithTag("pnlHeader_st_tax").assertDoesNotExist()
                ui.onNodeWithTag("pnlHeader_state_tax").assertExists()
                ui.onNodeWithTag("pnlHeader_city_tax").assertExists()
                ui.onNodeWithTag("pnlHeader_withdrawal").assertExists()
                ui.onNodeWithTag("pnlHeader_shares").assertExists()
                ui.onNodeWithTag("pnlHeader_avg_cost").assertExists()
                addAccount()
                enter("accountName","Long term")
                text("Roth / Tax Free")
                ui.onNodeWithTag("accountAGI").assertDoesNotExist()
                click("saveAccount")
                ui.waitUntil(5000) { state().accounts.active.type==AccountType.Roth }
                addAccount()
                enter("accountName","Employer")
                text("401(k)")
                ui.onNodeWithTag("iraAge").assertTextContains("59.5")
                ui.onNodeWithTag("plan55").performScrollTo().performClick()
                ui.onNodeWithTag("iraAge").assertTextContains("55")
                ui.onNodeWithTag("exceptionInfo").performScrollTo().performClick()
                click("closeHelp")
                ui.onNodeWithTag("exception").assertIsOff()
                ui.onNodeWithTag("planStandard").performScrollTo().performClick()
                ui.onNodeWithTag("periodic").performScrollTo().performClick()
                enter("iraAmount","8000")
                click("saveAccount")
                ui.waitUntil(5000) { state().accounts.active.type==AccountType.Traditional401k }
                assertEquals(59.5,state().accounts.active.age!!,0.0)
                assertTrue(state().accounts.active.pension.periodic)
                assertEquals(Residence.NewYorkCity,state().accounts.household!!.residence)
                val linked = state().accounts.entries.single { it.id == ira }
                assertEquals(Taxpayer.Spouse,linked.pension.taxpayer)
                assertEquals(4500.0,state().accounts.household!!.self.external,0.0)
                assertEquals(5000.0,linked.withdrawal!!,0.0)
                assertTrue(state().accounts.household!!.joint)
                val employer = state().accounts.selected
                runBlocking { app.store.addLot(Lot("plan","NVDA",100.0,99.0,"2026-05-06",accountId=employer)) }
                ui.waitUntil(5000) { ui.onAllNodesWithTag("pnlHeader_ira_tax").fetchSemanticsNodes().isNotEmpty() }
                click("editHoldings")
                click("accountSettings")
                ui.onNodeWithTag("combinedTax").performScrollTo().assertTextContains("Household estimates (3)",substring=true)
                ui.onNodeWithText("$13,000.00").performScrollTo().assertIsDisplayed()
                ui.onNodeWithText("$12,500.00").performScrollTo().assertIsDisplayed()
                ui.onNodeWithText("$25,000.00").performScrollTo().assertIsDisplayed()
                click("saveAccount")
                click("finishHoldings")
                ui.onNode(hasTestTag("accountList") or hasTestTag("accountStrip")).performScrollToIndex(0)
                click("allAccounts")
                ui.onNodeWithTag("editHoldings").assertDoesNotExist()
                ui.onNodeWithTag("allTaxTotal").assertExists()
                ui.onNodeWithTag("overviewByAccount").assertIsSelected()
                click("overview_default")
                ui.onNodeWithTag("overview_default").assertIsSelected()
                click("overviewBySymbol")
                ui.onNodeWithTag("overview_NVDA").performScrollTo().performClick()
                ui.onNodeWithTag("overview_NVDA").assertIsSelected()
                ui.onNodeWithContentDescription("Hide positions").performClick()
                ui.onNodeWithTag("allocation").assertDoesNotExist()
                ui.onNodeWithText("Core").assertDoesNotExist()
                ui.onNodeWithText("NVDA").assertDoesNotExist()
                ui.onNodeWithContentDescription("Show positions").performClick()
                ui.waitUntil(5000) { ui.onAllNodesWithTag("overview_NVDA").fetchSemanticsNodes().isNotEmpty() }
                click("overviewClose")
                assertEquals(employer,state().accounts.selected)
                ui.onNode(hasTestTag("accountList") or hasTestTag("accountStrip")).performScrollToIndex(0)
                click("allAccounts")
                ui.onNodeWithTag("overviewDetails").assertIsDisplayed().performClick()
                ui.onNodeWithTag("pnlScrollRow_NVDA").performScrollTo()
                cell("NVDA_shares","380")
                click("expandHolding_NVDA")
                cell("account_NVDA_default_shares","180")
                cell("account_NVDA_${ira}_shares","100")
                cell("account_NVDA_${employer}_shares","100")
                ui.onNodeWithTag("taxTab").performScrollTo().performClick()
                ui.onNodeWithTag("taxRow_NVDA").performScrollTo()
                cell("NVDA_shares","380")
                ui.onNodeWithTag("pnlHeader_retirement_federal").assertExists()
                assertEquals(employer,state().accounts.selected)
                ui.onNodeWithTag("taxRow_account_NVDA_$employer").performScrollTo().performClick()
                ui.onNodeWithTag("editHoldings").assertExists()
                runBlocking { app.store.deleteLot("plan") }
                addAccount()
                enter("accountName","Roth plan")
                ui.onNodeWithText("Roth 401(k)").performScrollTo().performClick()
                ui.onNodeWithTag("fiveYearsInfo").performScrollTo().performClick()
                click("closeHelp")
                ui.onNodeWithTag("fiveYears").performClick()
                click("saveAccount")
                ui.waitUntil(5000) { state().accounts.active.type==AccountType.Roth401k }
                assertTrue(state().accounts.active.configured)
                val selectedAccount = hasTestTag("account_${state().accounts.selected}")
                ui.onNode(hasScrollToIndexAction() and hasAnyDescendant(selectedAccount)).performScrollToKey(DEFAULT_ACCOUNT)
                click("account_default")
                ui.waitUntil(5000) { state().accounts.selected==DEFAULT_ACCOUNT }
                assertEquals(7,state().lots.size)
                assertEquals("Core",state().accounts.active.name)
                click("account_default")
                ui.onNodeWithTag("accountName").assertDoesNotExist()
                click("editHoldings")
                click("accountSettings")
                enter("accountName","Family")
                click("saveAccount")
                ui.waitUntil(5000) { state().accounts.active.name=="Family" }
                click("finishHoldings")
                assertEquals(DEFAULT_ACCOUNT,state().accounts.selected)
                assertEquals("Pension",state().accounts.entries.single { it.id == ira }.name)
                assertEquals(7,state().lots.size)
                assertEquals(128000.0,state().accounts.household!!.agi!!,0.0)
                ui.onNodeWithContentDescription("Hide positions").performClick()
                ui.onNodeWithTag("taxSettings").assertDoesNotExist()
                ui.onNodeWithText("Pension").assertDoesNotExist()
                ui.onNodeWithText("128,000",substring=true).assertDoesNotExist()
                ui.onNodeWithTag("taxRow_NVDA").assertDoesNotExist()
                ui.onNodeWithContentDescription("Show positions").performClick()
                // Showing holdings waits for the protected frame to reach the window.
                ui.waitUntil(5000) {
                    ui.onAllNodesWithContentDescription("Hide positions").fetchSemanticsNodes().isNotEmpty()
                }
                ui.onNodeWithTag("taxRow_NVDA").assertExists()
                click("portfolioExit")
                click("stockRow_NVDA")
                ui.onNodeWithTag("positionCard_$ira").performScrollTo().performClick()
                ui.waitUntil(5000) { state().accounts.selected==ira }
                ui.waitUntil(5000) { ui.onAllNodesWithText("ETA Tax").fetchSemanticsNodes().isNotEmpty() }
                click("editHoldings")
                click("expand_NVDA")
                ui.onNodeWithTag("lotRow_ira").assertExists()
                ui.onNodeWithTag("lotRow_long").assertDoesNotExist()
                checkMultiFileImport()
                click("finishHoldings")
                ui.onNodeWithText("ETA Tax").assertExists()
            }
        } finally {
            app.testSource=source
            app.clock=clock
            app.replay=replay
            app.lastLaunchRefresh=priorLaunch
            runBlocking { app.marketPreferences.updateData { saved } }
        }
    }
}
