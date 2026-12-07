package info.zhuoyin.marketviewer

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale

private fun deltaText(change: Double, base: Double) =
    "${formatChange(change, false)} (${formatChange(100 * change / base, true)})"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockDetail(app: MarketApplication, state: MarketState, ticker: Ticker, origin: String?, paneRemove: ((Ticker) -> Unit)?, back: () -> Unit) {
    val p = LocalPalette.current
    val symbol = ticker.symbol
    var range by rememberSaveable { mutableStateOf(ChartRange.Day) }
    var request by remember { mutableIntStateOf(0) }
    val cache = remember { mutableStateMapOf<ChartRange, ChartHistory>() }
    var displayed by remember { mutableStateOf<ChartHistory?>(null) }
    var loading by remember { mutableStateOf(true) }
    var missing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val clock = displayClock()
    val saved = state.snapshot.quotes[symbol]
    val venueInfo = saved?.venue ?: displayed?.venue ?: VenueInfo()
    val active = marketSchedule(ticker,venueInfo,clock)
    val date = active?.tradeDate
    val refreshChart = range == ChartRange.Day && state.settings.interval != Interval.Manual &&
        active?.session in setOf(Session.PRE_MARKET,Session.REGULAR,Session.AFTER_HOURS)
    val quoteUpdate = if (refreshChart) state.snapshot.attempted else 0L
    var directQuote by remember { mutableStateOf<Quote?>(null) }
    LaunchedEffect(symbol,request,date,if (saved == null) state.snapshot.attempted else 0L) {
        if (saved?.print == null || saved.regularOpen == null || saved.yearHigh == null || saved.yearLow == null || request > 0)
            directQuote = app.yahoo.sessionQuotes(listOf(ticker),app.clock)[symbol]
    }
    LaunchedEffect(range, request, date, active?.session, quoteUpdate) {
        val cached = cache[range]
        displayed = cached
        loading = true
        failed = false
        try {
            val raw = try { app.yahoo.history(symbol,range) } catch (error: IOException) {
                failed = true
                if (cached != null || range != ChartRange.Day) throw error
                null
            } ?: if (range == ChartRange.Day) {
                val fallback = directQuote ?: saved
                val regular = fallback ?: app.yahoo.sessionQuotes(listOf(ticker),app.clock)[symbol]
                regular?.takeIf { it.marketTime != null }?.dayWithoutCandles(ticker)
            } else null
            val schedule = raw?.let { marketSchedule(ticker,it.venue,app.clock) }
            val chart = if (raw != null && range == ChartRange.Day && schedule?.venue?.kind == CalendarKind.US) {
                val existing = cached?.sales.orEmpty().filter { schedule.accepts(it.time,Session.OVERNIGHT) }
                raw.copy(sales = bestSeries(existing,app.yahoo.lastSales(ticker,raw.venue,schedule)))
            } else raw
            missing = !failed && chart == null && range == ChartRange.Day
            if (chart != null) cache[range] = chart else cache.remove(range)
            displayed = chart
        } catch (_: IOException) {
            failed = true
            displayed = cached
        } finally { loading = false }
    }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val member = state.tickers.indexOfFirst { it.symbol == symbol }
    val current = cache[ChartRange.Day] ?: displayed
    val quote = listOfNotNull(directQuote,saved).sortedByDescending { it.fetched }.let { candidates ->
        candidates.firstOrNull()?.copy(yearHigh = candidates.firstNotNullOfOrNull { it.yearHigh },
            yearLow = candidates.firstNotNullOfOrNull { it.yearLow })
    }
    val regular = if (missing) null else regularSession(current,quote,resolveVenue(ticker,venueInfo).zone)
    val price = regular?.close
    val dayPrevious = regular?.previous
    val base = if (range == ChartRange.Day) dayPrevious else displayed?.takeIf { it.range == range }?.bars?.firstOrNull()?.open
    val end = if (range == ChartRange.Day) price else displayed?.takeIf { it.range == range }?.bars?.lastOrNull()?.close
    val change = if (base != null && end != null) end - base else null
    val schedule = marketSchedule(ticker,current?.venue ?: quote?.venue ?: VenueInfo(),clock)
    val regularTime = regular?.time
    val print = listOfNotNull(directQuote.activePrint(schedule),saved.activePrint(schedule)).maxByOrNull { it.time } ?: current?.extended?.let {
        val session = schedule?.session
        if (session != null && session.label == it.label && it.time != null && schedule.accepts(it.time,session))
            SessionPrint(session,it.price,it.time,"Yahoo Finance") else null
    }
    Box(Modifier.fillMaxSize().background(Color(p.canvas)).pointerInput(Unit) {}) {
        Column {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(start = 8.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                if (origin != null) Row(Modifier.height(48.dp).clickable(onClick = back).semantics { contentDescription = "Back to $origin" },
                    verticalAlignment = Alignment.CenterVertically) {
                    BackChevron()
                    Label(origin, 16, p.accent)
                }
                else Label(symbol, 28, p.text, Modifier.padding(start = 12.dp), FontWeight.Bold)
                Box(Modifier.height(48.dp).semantics { contentDescription = if (member < 0) "Add $symbol to watchlist" else "Remove $symbol from watchlist" }
                    .clickable {
                        if (member >= 0 && paneRemove != null) { paneRemove(ticker); return@clickable }
                        scope.launch {
                            val removing = member >= 0
                            app.store.editList { list -> if (removing) list.filterNot { it.symbol == symbol } else list + ticker }
                            snack.currentSnackbarData?.dismiss()
                            if (removing) {
                                if (snack.showSnackbar("Removed $symbol from watchlist", "Undo", duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed)
                                    app.store.restore(ticker, member, saved, false)
                            } else {
                                app.scope.launch { app.refresh(symbol) }
                                kotlinx.coroutines.withTimeoutOrNull(3000) { snack.showSnackbar("Added $symbol to watchlist", duration = SnackbarDuration.Indefinite) }
                            }
                        }
                    }, contentAlignment = Alignment.Center) {
                    val added = member >= 0
                    Row(Modifier.height(32.dp).background(Color(if (added) p.elevated else p.accent), CircleShape)
                        .border(.5.dp, if (added) Color(p.border) else Color.Transparent, CircleShape).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(if (added) Icons.Default.Check else Icons.Default.Add, null, Modifier.size(14.dp),
                            tint = if (added) Color(p.market(1.0, false).stroke) else Color.White)
                        Label("Watchlist", 13, if (added) p.text else -1, weight = FontWeight.SemiBold)
                    }
                }
            }
            PullToRefreshBox(isRefreshing = loading && request > 0, onRefresh = { request++ }) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                    Column(Modifier.testTag("detailHeader")) {
                        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (origin != null) Label(symbol, 28, p.text, Modifier.alignByBaseline(), FontWeight.Bold, lineHeight = 32.sp, letterSpacing = (-.4).sp)
                            val tag = if (missing) "" else listOf(current?.exchange ?: ticker.exchange.substringBefore(" ·"), current?.currency.orEmpty())
                                .filter(String::isNotBlank).joinToString(" · ")
                            Label(tag, 12, p.secondary, Modifier.alignByBaseline(), FontWeight.SemiBold, letterSpacing = .2.sp)
                        }
                        Label(ticker.name, 14, p.secondary, Modifier.padding(top = 2.dp), lines = 2, lineHeight = 18.sp)
                        if (!missing && schedule != null) Label("Schedule: ${schedule.venue.label}",12,p.secondary,Modifier.padding(top = 3.dp))
                        HorizontalDivider(Modifier.padding(top = 10.dp, bottom = 12.dp), .5.dp, Color(p.divider))
                        Label(formatPrice(price), 36, if (price == null) p.secondary else p.text, weight = FontWeight.Bold, lineHeight = 40.sp, letterSpacing = (-.6).sp)
                        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Label(if (missing) "Quote unavailable" else if (change != null && base != null) deltaText(change,base) else "—",
                                15, if (change == null || missing) p.secondary else p.market(change, state.settings.invert).stroke,
                                Modifier.alignByBaseline(), FontWeight.SemiBold, lineHeight = 20.sp, letterSpacing = (-.1).sp)
                            if (!missing) {
                                val context = if (range == ChartRange.Day && schedule?.session != Session.REGULAR && regularTime != null)
                                    "At close · " + (schedule?.timeLabel(regularTime,"EEE MMM d") ?: current?.timeLabel(regularTime,"EEE MMM d").orEmpty())
                                else range.context
                                Label(context,13,p.secondary,Modifier.alignByBaseline())
                            }
                        }
                        if (!missing && schedule != null) SessionHeader(schedule,print,price,state.settings.invert)
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp)) {
                        Row(Modifier.horizontalScroll(rememberScrollState()).widthIn(min = maxWidth), horizontalArrangement = Arrangement.SpaceBetween) {
                            ChartRange.entries.forEach { choice ->
                                val active = range == choice && !missing
                                Box(Modifier.size(48.dp).clickable(enabled = !missing) { range = choice }.semantics { selected = active },
                                    contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(44.dp,30.dp).background(if (active) Color(p.elevated) else Color.Transparent, RoundedCornerShape(8.dp))
                                        .border(.5.dp, if (active) Color(p.border) else Color.Transparent, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                                        Label(choice.label, 13, if (active) p.text else p.secondary, Modifier.alpha(if (missing) .55f else 1f),
                                            if (active) FontWeight.Bold else FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                    val chart = displayed
                    if (failed && chart != null) TextButton(onClick = { request++ }) { Text("Chart request failed · Retry") }
                    when {
                        chart?.range == ChartRange.Day && range == ChartRange.Day && schedule != null &&
                            (schedule.venue.kind != CalendarKind.PROVIDER || chart.bars.isNotEmpty()) ->
                            DayChart(symbol,chart,schedule,print,regular,state.settings.invert)
                        chart != null && chart.bars.isNotEmpty() -> Box {
                            Crossfade(chart, Modifier.alpha(if (loading) .45f else 1f), animationSpec = tween(150), label = "Range") {
                                CandleChart(symbol,it,regular,state.settings.invert)
                            }
                            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                        }
                        loading -> LoadingBar(Modifier.fillMaxWidth().height(256.dp))
                        missing -> ChartNotice("Chart Data Unavailable", "Yahoo Finance does not provide market quotes or candlestick history for $symbol.", "Retry", true) { request++ }
                        failed -> ChartNotice("Couldn’t load chart data", "", "Retry", false) { request++ }
                        range == ChartRange.Day -> ChartNotice("Market closed", "No intraday candles yet. Switch to 1W or 1M to view recent sessions.", "View 1W", false) { range = ChartRange.Week }
                        else -> ChartNotice("No candlestick data for ${range.label}", "", if (range == ChartRange.Month) "View 1W" else "Switch to 1M", false) {
                            range = if (range == ChartRange.Month) ChartRange.Week else ChartRange.Month
                        }
                    }
                    Statistics(if (missing) null else current,regular)
                    Text(listOfNotNull(quote?.source ?: "Yahoo Finance",print?.source).distinct().joinToString(" · ") + " · Pull to refresh", Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp),
                        fontSize = 12.sp, color = Color(p.secondary), textAlign = TextAlign.Center)
                }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable private fun ChartNotice(title: String, message: String, action: String, unavailable: Boolean, click: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().height(256.dp).background(Color(p.surface), RoundedCornerShape(14.dp))
        .border(.5.dp, Color(p.divider), RoundedCornerShape(14.dp)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (unavailable) Canvas(Modifier.fillMaxWidth().height(36.dp)) {
            val color = Color(p.secondary)
            drawLine(color.copy(alpha = .6f), Offset(0f,center.y), Offset(size.width,center.y), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(),3.dp.toPx())))
            for (i in -1..1) {
                val x = center.x + i * 8.dp.toPx()
                val y = center.y - i * 3.dp.toPx()
                drawLine(color, Offset(x,y-10.dp.toPx()), Offset(x,y+10.dp.toPx()), 1.5.dp.toPx())
                drawLine(color, Offset(x,y-4.dp.toPx()), Offset(x,y+4.dp.toPx()), 5.dp.toPx())
            }
        }
        Label(title, 15, p.text, weight = FontWeight.SemiBold)
        if (message.isNotEmpty()) Text(message, Modifier.padding(vertical = 6.dp), fontSize = 13.sp, lineHeight = 17.sp,
            color = Color(p.secondary), textAlign = TextAlign.Center)
        TextButton(onClick = click, colors = ButtonDefaults.textButtonColors(containerColor = Color(p.elevated)),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) { Text(action) }
    }
}

@Composable private fun Statistics(data: ChartHistory?, regular: RegularSession?) {
    val p = LocalPalette.current
    val volume = regular?.volume?.let { n ->
        val unit = listOf(1_000_000_000 to "B", 1_000_000 to "M", 1_000 to "K").firstOrNull { n >= it.first }
        if (unit == null) n.toString() else String.format(Locale.US,"%.1f%s", n.toDouble()/unit.first, unit.second)
    } ?: "—"
    val values = listOf("Open" to formatPrice(regular?.open), "Prev Close" to formatPrice(regular?.previous),
        "Day High" to formatPrice(regular?.high), "Day Low" to formatPrice(regular?.low),
        "52W High" to regular?.yearHigh?.let(::formatPrice), "52W Low" to regular?.yearLow?.let(::formatPrice), "Volume" to volume, "Close" to formatPrice(regular?.close), "Exchange" to data?.exchange.orEmpty().ifBlank { "—" })
    Spacer(Modifier.height(8.dp))
    HorizontalDivider(thickness = .5.dp,color = Color(p.divider))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 20.dp),horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Label(if (this@BoxWithConstraints.maxWidth < 345.dp) "STATS" else "KEY STATISTICS",11,p.secondary,weight = FontWeight.SemiBold)
            Label(regular?.label ?: "Session stats unavailable",12,p.secondary)
        }
    }
    if (regular?.firstBarOpen == true) Label("Open from first regular bar",11,p.secondary)
    values.chunked(2).forEach { pair ->
        HorizontalDivider(thickness = .5.dp, color = Color(p.divider))
        Row(Modifier.fillMaxWidth().height(30.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            pair.forEach { (label,value) ->
                Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Label(label,13,p.secondary)
                    if (value == null) Spacer(Modifier.size(44.dp,9.dp)
                        .background(Color(p.secondary).copy(alpha = .18f), RoundedCornerShape(3.dp))
                        .semantics { contentDescription = "$label unavailable" })
                    else Label(value,13,if (value == "—") p.secondary else p.text,weight = FontWeight.SemiBold)
                }
            }
        }
    }
}
