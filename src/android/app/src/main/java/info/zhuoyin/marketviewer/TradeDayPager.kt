package info.zhuoyin.marketviewer

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.launch

internal data class PagerStatus(val page: Int, val offsetFraction: Float, val scrolling: Boolean)
internal val PagerStatusKey = SemanticsPropertyKey<PagerStatus>("PagerStatus")

internal fun priorWindows(venue: Venue, current: TradeWindow): List<TradeWindow> {
    if (venue.kind == CalendarKind.PROVIDER) return emptyList()
    return generateSequence(current.date.minusDays(1)) { it.minusDays(1) }
        .filter { businessDay(venue.kind,it) }.take(5).map { venue.window(it) }.toList()
}

internal fun historicalGain(mark: Double?, close: Double?): Gain? =
    if (mark != null && close != null && close > 0) Gain(mark - close, close) else null

@Composable internal fun TradeDayPager(app: MarketApplication, symbol: String, history: ChartHistory, market: MarketSchedule,
    print: SessionPrint?, regular: RegularSession?, invert: Boolean, pending: Boolean, month: ChartHistory?) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val days = remember(market.venue,market.window) { listOf(market.window) + priorWindows(market.venue,market.window) }
    val pager = rememberPagerState { days.size }
    var scrubbing by remember(symbol) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val cache = remember(symbol,market.window.date) { mutableStateMapOf<LocalDate,ChartHistory>() }
    var daily by remember(symbol, market.window.date) { mutableStateOf(month) }
    LaunchedEffect(pager.currentPage != 0, symbol, month) {
        if (month != null) daily = month
        else if (pager.currentPage != 0 && daily == null) {
            daily = try { app.yahoo.history(symbol, ChartRange.Month)?.takeIf { it.range == ChartRange.Month } }
                catch (_: IOException) { null }
        }
    }
    fun navigate(index: Int) {
        scope.launch {
            if (android.animation.ValueAnimator.areAnimatorsEnabled()) pager.animateScrollToPage(index)
            else pager.scrollToPage(index)
        }
    }
    Column {
        HorizontalPager(pager, reverseLayout = true, beyondViewportPageCount = 1, userScrollEnabled = !scrubbing,
            pageSpacing = 16.dp,
            verticalAlignment = Alignment.Top,
            flingBehavior = PagerDefaults.flingBehavior(pager,
                snapPositionalThreshold = .25f,
                snapAnimationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                    visibilityThreshold = Int.VisibilityThreshold.toFloat(),
                )),
            modifier = Modifier.fillMaxWidth().testTag("tradeDayPager").semantics {
                this[PagerStatusKey] = PagerStatus(pager.currentPage, pager.currentPageOffsetFraction, pager.isScrollInProgress)
            }) { index ->
            val window = days[index]
            if (index == 0) DayChart(symbol,history,market,print,regular,invert,pending,days.size > 1,false,null,null) { scrubbing = it }
            else {
                var failed by remember(window) { mutableStateOf(false) }
                var retry by remember(window) { mutableIntStateOf(0) }
                LaunchedEffect(window,retry) {
                    if (window.date !in cache) {
                        val result = try { app.yahoo.priorDay(symbol,window) } catch (_: IOException) { null }
                        if (result == null || result.bars.none { it.time in window.start until window.end }) failed = true
                        else cache[window.date] = result
                    }
                }
                val data = cache[window.date]
                if (data == null) Box(Modifier.fillMaxWidth().height(LocalChartHeight.current), contentAlignment = Alignment.Center) {
                    if (failed) TextButton(onClick = { failed = false; retry++ }) { Text(ctx.getString(R.string.action_retry)) }
                    else Label("…",16,p.secondary)
                } else {
                    val close = daily?.bars?.lastOrNull { Instant.ofEpochSecond(it.time).atZone(market.venue.zone).toLocalDate() == window.date }?.close
                        ?: data.bars.lastOrNull { it.time in window.regular until window.close }?.close
                    val selected = market.copy(window = window,tradeDate = window.date,session = Session.AFTER_HOURS,
                        now = Instant.ofEpochSecond(window.end).atZone(market.venue.zone))
                    DayChart(symbol,data,selected,null,null,invert,false,true,true,close,print?.price ?: regular?.close) { scrubbing = it }
                }
            }
        }
        if (days.size > 1) {
            val page = pager.currentPage
            val date = days[page].date.format(market.dayFormat)
            val title = if (page == 0 && market.session.active) ctx.getString(R.string.chart_day_today)
                else date + if (market.chinese) "交易日" else " trading day"
            Row(Modifier.fillMaxWidth().semantics {
                contentDescription = ctx.getString(R.string.chart_page_a11y,title,page+1,days.size)
                customActions = buildList {
                    if (page < days.lastIndex) add(CustomAccessibilityAction(ctx.getString(R.string.chart_page_earlier)) { navigate(page+1); true })
                    if (page > 0) add(CustomAccessibilityAction(ctx.getString(R.string.chart_page_later)) { navigate(page-1); true })
                }
            },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { navigate(page+1) }, enabled = page < days.lastIndex) {
                    Label("‹",22,if (page < days.lastIndex) p.accent else p.secondary,Modifier.semantics { contentDescription = ctx.getString(R.string.chart_page_earlier) })
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Label(title,12,p.secondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { for (i in days.indices.reversed())
                        Spacer(Modifier.size(4.dp).background(Color(if (i == page) p.text else p.divider), CircleShape)) }
                }
                IconButton(onClick = { navigate(page-1) }, enabled = page > 0) {
                    Label("›",22,if (page > 0) p.accent else p.secondary,Modifier.semantics { contentDescription = ctx.getString(R.string.chart_page_later) })
                }
            }
        }
    }
}
