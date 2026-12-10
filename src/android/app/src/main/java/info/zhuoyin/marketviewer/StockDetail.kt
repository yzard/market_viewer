package info.zhuoyin.marketviewer

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.repeatOnLifecycle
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
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale

private fun deltaText(change: Double, base: Double) =
    "${formatChange(change, false)} (${formatChange(100 * change / base, true)})"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockDetail(app: MarketApplication, state: MarketState, ticker: Ticker, quote: Quote?, member: Int, position: Position?, invert: Boolean, origin: String?, paneRemove: ((Ticker) -> Unit)?, back: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val locale = LocalAppLocale.current
    val p = LocalPalette.current
    val backLabel = ctx.getString(when (origin) { "Stocks" -> R.string.stocks; "PnL" -> R.string.pnl_title; else -> R.string.action_search })
    val symbol = ticker.symbol
    var range by rememberSaveable { mutableStateOf(ChartRange.Day) }
    var request by remember { mutableIntStateOf(0) }
    val cache = remember { mutableStateMapOf<ChartRange, ChartHistory>() }
    var displayed by remember { mutableStateOf<ChartHistory?>(null) }
    var loading by remember { mutableStateOf(true) }
    var missing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val clock = displayClock()
    val saved = quote
    val venueInfo = saved?.venue ?: displayed?.venue ?: VenueInfo()
    val active = marketSchedule(ticker,venueInfo,clock)
    val overnightSession by rememberUpdatedState(active?.session == Session.OVERNIGHT)
    val date = active?.tradeDate
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val visible = LocalQuotesVisible.current
    var reconcile by remember(symbol,range) { mutableIntStateOf(0) }
    LaunchedEffect(visible,active?.session,range) {
        if (visible && range == ChartRange.Day && active?.session?.active == true) lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                kotlinx.coroutines.delay(if (active.session in setOf(Session.PRE_MARKET,Session.AFTER_HOURS)) 120_000L else 60_000L)
                reconcile++
            }
        }
    }
    val latestSaved by rememberUpdatedState(saved)
    var initialHistory by remember { mutableStateOf(true) }
    LaunchedEffect(visible, symbol, range, request, date) {
        if (!visible) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            // Finish an in-flight read. Coalesce updates for this ticker while it runs.
            snapshotFlow { if (overnightSession) 0 else reconcile }.collect {
                val cached = cache[range]
                if (cached != null) displayed = cached
                loading = true
                failed = false
                try {
                    val raw = try { app.yahoo.history(symbol, range) } catch (error: IOException) {
                        currentCoroutineContext().ensureActive()
                        failed = true
                        if (cached != null || range != ChartRange.Day) throw error
                        null
                    }
                    currentCoroutineContext().ensureActive()
                    initialHistory = false
                    val chart = raw ?: if (range == ChartRange.Day) {
                        val regular = latestSaved
                        regular?.takeIf { it.marketTime != null }?.dayWithoutCandles(ticker)
                    } else null
                    currentCoroutineContext().ensureActive()
                    missing = !failed && chart == null && range == ChartRange.Day
                    if (chart != null) {
                        val market = marketSchedule(ticker, chart.venue, app.clock)
                        val retained = cache[range]?.sales.orEmpty().filter { market?.accepts(it.time, Session.OVERNIGHT) == true }
                        displayed = chart.copy(sales = bestSeries(chart.sales, retained)).also { cache[range] = it }
                    } else {
                        cache.remove(range)
                        displayed = null
                    }
                } catch (_: IOException) {
                    currentCoroutineContext().ensureActive()
                    failed = true
                    displayed = cache[range]
                }
                initialHistory = false
                loading = false
            }
        }
    }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val current = cache[ChartRange.Day] ?: displayed
    LaunchedEffect(quote,displayed,active?.session) {
        val chart = displayed ?: return@LaunchedEffect
        if (quote != null && active != null && range == ChartRange.Day) {
            val merged = chart.mergeTick(quote,active)
            if (merged !== chart) { cache[ChartRange.Day] = merged; displayed = merged }
        }
    }
    val regular = if (missing && quote == null) null else regularSession(current,quote,resolveVenue(ticker,venueInfo).zone,locale)
    val price = regular?.close
    val dayPrevious = regular?.previous
    val base = if (range == ChartRange.Day) dayPrevious else displayed?.takeIf { it.range == range }?.bars?.firstOrNull()?.open
    val end = if (range == ChartRange.Day) price else displayed?.takeIf { it.range == range }?.bars?.lastOrNull()?.close
    val change = if (base != null && end != null) end - base else null
    val schedule = marketSchedule(ticker,current?.venue ?: quote?.venue ?: VenueInfo(),clock)?.copy(locale = locale)
    val overnight = schedule?.takeIf {
        range == ChartRange.Day && displayed?.range == range && it.venue.kind == CalendarKind.US
    }
    var salesPending by remember(symbol, range, overnight?.window, request) { mutableStateOf(overnight != null) }
    LaunchedEffect(visible, symbol, range, overnight?.window, request, if (active?.session == Session.OVERNIGHT) reconcile else 0) {
        if (!visible) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            if (overnight == null) return@repeatOnLifecycle
            val day = cache[ChartRange.Day] ?: return@repeatOnLifecycle
            try {
                app.yahoo.lastSales(ticker, day.venue, overnight).collect { series ->
                    currentCoroutineContext().ensureActive()
                    val latest = cache[ChartRange.Day] ?: return@collect
                    val retained = latest.sales.filter { overnight.accepts(it.time, Session.OVERNIGHT) }
                    val best = bestSeries(retained, series)
                    if (best != latest.sales) {
                        displayed = latest.copy(sales = best).also { cache[ChartRange.Day] = it }
                    }
                }
            } finally {
                salesPending = false
            }
        }
    }
    val regularTime = regular?.time
    val print = saved.activePrint(schedule) ?: current?.extended?.let {
        val session = schedule?.session
        if (session != null && session.label == it.label && it.time != null && schedule.accepts(it.time,session))
            SessionPrint(session,it.price,it.time,"Yahoo Finance") else null
    }
    val tag = if (missing) "" else listOf(current?.exchange ?: ticker.exchange.substringBefore(" ·"), current?.currency.orEmpty())
        .filter(String::isNotBlank).joinToString(" · ")
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(p.canvas)).pointerInput(Unit) {}) {
        val compact = origin != null && maxHeight < 440.dp && maxWidth >= 600.dp
        val inlinePrice = maxWidth >= 560.dp
        val showScheduleTag = maxWidth >= 720.dp
        val total = chartTotalHeight(maxHeight)
        val paired = origin == null
        CompositionLocalProvider(LocalChartHeight provides total) {
            Column {
                Row(Modifier.fillMaxWidth().height(when { compact -> 44.dp; paired -> 40.dp; else -> 52.dp }).padding(start = 8.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    if (origin != null) Row(Modifier.height(48.dp).clickable(onClick = back).semantics { contentDescription = ctx.getString(R.string.nav_back_to, backLabel) },
                        verticalAlignment = Alignment.CenterVertically) {
                        BackChevron()
                        Label(backLabel, 16, p.accent)
                    }
                    else Row(Modifier.weight(1f).padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Label(symbol, 28, p.text, Modifier.alignByBaseline(), FontWeight.Bold)
                        Label(tag, 12, p.secondary, Modifier.alignByBaseline(), FontWeight.SemiBold)
                    }
                    if (compact) Row(Modifier.weight(1f).padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Label(symbol, 18, p.text, weight = FontWeight.Bold)
                        Label(tag, 12, p.secondary)
                        Label(ticker.name, 13, p.secondary, Modifier.weight(1f))
                        if (showScheduleTag && !missing && schedule != null) Label(ctx.getString(R.string.detail_schedule_prefix, schedule.venue.title(ctx)), 11, p.secondary)
                    }
                    Box(Modifier.height(48.dp).semantics { contentDescription = if (member < 0) ctx.getString(R.string.a11y_add_symbol, symbol) else ctx.getString(R.string.a11y_remove_watchlist, symbol) }
                        .clickable {
                            if (member >= 0 && paneRemove != null) { paneRemove(ticker); return@clickable }
                            scope.launch {
                                val removing = member >= 0
                                if (removing) app.store.editList { list -> list.filterNot { it.symbol == symbol } }
                                snack.currentSnackbarData?.dismiss()
                                if (removing) {
                                    if (snack.undo(ctx,ctx.getString(if (position != null) R.string.list_removed_kept_snack else R.string.detail_removed_snack, symbol),ctx.getString(R.string.action_undo)) == SnackbarResult.ActionPerformed) {
                                        app.addOrRestore(ticker,member,saved,false)
                                    }
                                } else {
                                    app.addOrRestore(ticker,Int.MAX_VALUE,saved,false)
                                    kotlinx.coroutines.withTimeoutOrNull(3000) { snack.showSnackbar(ctx.getString(R.string.detail_added_snack, symbol), duration = SnackbarDuration.Indefinite) }
                                }
                            }
                        }, contentAlignment = Alignment.Center) {
                        val added = member >= 0
                        Row(Modifier.height(32.dp).background(Color(if (added) p.elevated else p.accent), CircleShape)
                            .border(.5.dp, if (added) Color(p.border) else Color.Transparent, CircleShape).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(if (added) Icons.Default.Check else Icons.Default.Add, null, Modifier.size(14.dp),
                                tint = if (added) Color(p.market(1.0, false).stroke) else Color.White)
                            Label(ctx.getString(R.string.detail_watchlist_pill), 13, if (added) p.text else -1, weight = FontWeight.SemiBold)
                        }
                    }
                }
                PullToRefreshBox(isRefreshing = loading && request > 0, onRefresh = { request++ }) {
                    DetailColumns(compact, stats = {
                        Statistics(if (missing) null else current, regular, compact)
                        val positionQuote = regular?.let { reg ->
                            (quote ?: Quote(reg.close,reg.previous,emptyList(),0)).copy(price = reg.close,
                                previous = reg.previous,marketTime = reg.time,print = print)
                        } ?: quote
                        val currency = current?.currency?.takeIf(String::isNotBlank) ?: quote?.currency.orEmpty()
                        PositionCard(app, state, ticker, positionQuote, schedule, currency, invert)
                        DetailNews(app,symbol,compact,request)
                        val sources = listOfNotNull(quote?.source ?: "Yahoo Finance",print?.source).distinct().joinToString(" · ")
                        val attribution = if (schedule?.session?.active == true) sources else ctx.getString(R.string.detail_footer_pull,sources)
                        Box(Modifier.fillMaxWidth().testTag("attribution").padding(top = if (compact) 6.dp else 10.dp,
                            bottom = if (compact) 16.dp else 24.dp),contentAlignment = Alignment.Center) {
                            if (schedule != null) LiveStatus(schedule,false,attribution) else Label(attribution,11,p.secondary)
                        }
                    }) {
                        Column(Modifier.testTag("detailHeader")) {
                            if (!compact) {
                                if (!paired) Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Label(symbol, 28, p.text, Modifier.alignByBaseline(), FontWeight.Bold, lineHeight = 32.sp, letterSpacing = (-.4).sp)
                                    Label(tag, 12, p.secondary, Modifier.alignByBaseline(), FontWeight.SemiBold, letterSpacing = .2.sp)
                                }
                                Label(ticker.name, 14, p.secondary, Modifier.padding(top = 2.dp), lines = 2, lineHeight = 18.sp)
                                if (!missing && schedule != null) Label(ctx.getString(R.string.detail_schedule_prefix, schedule.venue.title(ctx)),12,p.secondary,Modifier.padding(top = 3.dp))
                                HorizontalDivider(Modifier.padding(top = if (paired) 6.dp else 10.dp, bottom = if (paired) 6.dp else 12.dp), .5.dp, Color(p.divider))
                            }
                            val hero: @Composable (Modifier) -> Unit = { modifier ->
                                Label(formatPrice(price), if (compact) 26 else 36, if (price == null) p.secondary else p.text,
                                    modifier, FontWeight.Bold, lineHeight = if (compact) 30.sp else 40.sp, letterSpacing = (-.6).sp)
                            }
                            if (!inlinePrice) hero(Modifier)
                            Row(Modifier.padding(top = if (compact || !inlinePrice) 4.dp else 0.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (inlinePrice) hero(Modifier.alignByBaseline())
                                Label(if (missing) ctx.getString(R.string.detail_quote_unavailable) else if (change != null && base != null) deltaText(change,base) else "—",
                                    15, if (change == null || missing) p.secondary else p.market(change, invert).stroke,
                                    Modifier.alignByBaseline(), FontWeight.SemiBold, lineHeight = 20.sp, letterSpacing = (-.1).sp)
                                if (!missing) {
                                    val context = if (range == ChartRange.Day && schedule?.session != Session.REGULAR && regularTime != null)
                                        (if (locale.language == "zh") "收盘 · " else "At close · ") + (schedule?.timeLabel(regularTime,"EEE MMM d") ?: current?.timeLabel(regularTime,"EEE MMM d",locale).orEmpty())
                                    else ctx.getString(listOf(R.string.ctx_today,R.string.ctx_past_week,R.string.ctx_past_month,R.string.ctx_past_3m,R.string.ctx_past_year,R.string.ctx_past_5y)[range.ordinal])
                                    Label(context,13,p.secondary,Modifier.alignByBaseline())
                                }
                            }
                            if (!missing && schedule != null) SessionHeader(schedule,print,price,invert,compact)
                        }
                        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = if (compact) 2.dp else 6.dp, bottom = if (compact) 0.dp else 2.dp)) {
                            Row(Modifier.horizontalScroll(rememberScrollState()).widthIn(min = maxWidth), horizontalArrangement = Arrangement.SpaceBetween) {
                                ChartRange.entries.forEach { choice ->
                                    val active = range == choice && !missing
                                    Box(Modifier.size(48.dp, when { compact -> 34.dp; paired -> 38.dp; else -> 48.dp }).clickable(enabled = !missing) { range = choice }.semantics { selected = active },
                                        contentAlignment = Alignment.Center) {
                                        Box(Modifier.size(44.dp,30.dp).background(if (active) Color(p.elevated) else Color.Transparent, RoundedCornerShape(8.dp))
                                            .border(.5.dp, if (active) Color(p.border) else Color.Transparent, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                                            Label(choice.title(ctx), 13, if (active) p.text else p.secondary, Modifier.alpha(if (missing) .55f else 1f),
                                                if (active) FontWeight.Bold else FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                        val chart = displayed ?: quote?.takeIf { range == ChartRange.Day && !loading && it.marketTime != null }?.dayWithoutCandles(ticker)
                        if (failed && chart != null) TextButton(onClick = { request++ }) { Text(ctx.getString(R.string.chart_request_failed)) }
                        var coldSkeleton by remember { mutableStateOf(false) }
                        when {
                            chart != null && (chart.bars.isNotEmpty() || (chart.range == ChartRange.Day &&
                                schedule != null && schedule.venue.kind != CalendarKind.PROVIDER)) -> {
                                val fade = remember { Animatable(if (coldSkeleton && android.animation.ValueAnimator.areAnimatorsEnabled()) 0f else 1f) }
                                LaunchedEffect(Unit) {
                                    coldSkeleton = false
                                    if (fade.value < 1f) fade.animateTo(1f, tween(160))
                                }
                                val switching = chart.range != range
                                Box(Modifier.graphicsLayer { alpha = fade.value.coerceAtLeast(.08f) }) {
                                    Crossfade(chart.range, Modifier.alpha(if (switching) .45f else 1f), animationSpec = tween(150), label = "Range") { target ->
                                        val data = if (target == chart.range) chart else cache[target]
                                        if (data?.range == ChartRange.Day && schedule != null)
                                            TradeDayPager(app,symbol,data,schedule,print,regular,invert,salesPending,cache[ChartRange.Month])
                                        else if (data != null && data.bars.isNotEmpty()) CandleChart(symbol,data,regular,invert)
                                    }
                                    if (switching) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                                }
                            }
                            loading && initialHistory && request == 0 -> {
                                SideEffect { coldSkeleton = true }
                                ChartSkeleton()
                            }
                            loading -> Spacer(Modifier.height(LocalChartHeight.current))
                            missing -> ChartNotice(ctx.getString(R.string.chart_unavailable_title), ctx.getString(R.string.chart_unavailable_body, symbol), ctx.getString(R.string.action_retry), true) { request++ }
                            failed -> ChartNotice(ctx.getString(R.string.chart_error_title), "", ctx.getString(R.string.action_retry), false) { request++ }
                            range == ChartRange.Day -> ChartNotice(ctx.getString(R.string.chart_closed_title), ctx.getString(R.string.chart_closed_body), ctx.getString(R.string.chart_view_1w), false) { range = ChartRange.Week }
                            else -> ChartNotice(ctx.getString(R.string.chart_no_data_range, range.title(ctx)), "", if (range == ChartRange.Month) ctx.getString(R.string.chart_view_1w) else ctx.getString(R.string.chart_switch_1m), false) {
                                range = if (range == ChartRange.Month) ChartRange.Week else ChartRange.Month
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable private fun DetailColumns(compact: Boolean, stats: @Composable () -> Unit, chart: @Composable () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(if (compact) .64f else 1f).verticalScroll(rememberScrollState())
            .padding(horizontal = if (compact) 12.dp else 16.dp)) {
            chart()
            if (compact) Spacer(Modifier.height(12.dp))
            if (!compact) stats()
        }
        if (compact) {
            VerticalDivider(Modifier.fillMaxHeight(), .5.dp, Color(p.divider))
            Column(Modifier.weight(.36f).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) { stats() }
        }
    }
}

@Composable private fun ChartNotice(title: String, message: String, action: String, unavailable: Boolean, click: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().height(LocalChartHeight.current).background(Color(p.surface), RoundedCornerShape(14.dp))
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

@Composable private fun Statistics(data: ChartHistory?, regular: RegularSession?, compact: Boolean) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val volume = regular?.volume?.let { n ->
        if (ctx.resources.configuration.locales[0].language == "zh") return@let when {
            n >= 100_000_000 -> String.format(Locale.ROOT,"%.2f亿", n / 1e8)
            n >= 10_000 -> String.format(Locale.ROOT,"%.1f", n / 1e4).removeSuffix(".0") + "万"
            else -> n.toString()
        }
        val unit = listOf(1_000_000_000 to "B", 1_000_000 to "M", 1_000 to "K").firstOrNull { n >= it.first }
        if (unit == null) n.toString() else String.format(Locale.US,"%.1f%s", n.toDouble()/unit.first, unit.second)
    } ?: "—"
    val values = listOf("Open" to formatPrice(regular?.open), "Prev Close" to formatPrice(regular?.previous),
        "Day High" to formatPrice(regular?.high), "Day Low" to formatPrice(regular?.low),
        "52W High" to regular?.yearHigh?.let(::formatPrice), "52W Low" to regular?.yearLow?.let(::formatPrice), "Volume" to volume, "Close" to formatPrice(regular?.close), "Exchange" to data?.exchange.orEmpty().ifBlank { "—" })
    Spacer(Modifier.height(8.dp))
    HorizontalDivider(thickness = .5.dp,color = Color(p.divider))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().testTag("statsHeader").heightIn(min = 20.dp),horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Label(if (!compact && this@BoxWithConstraints.maxWidth < 345.dp) ctx.getString(R.string.stats_header_compact) else ctx.getString(R.string.stats_header),11,p.secondary,weight = FontWeight.SemiBold)
            Label(regular?.label ?: ctx.getString(R.string.stats_unavailable),12,p.secondary)
        }
    }
    if (regular?.firstBarOpen == true) Label(ctx.getString(R.string.stats_first_bar_open),11,p.secondary)
    values.filter { !compact || it.first != "Close" }.chunked(if (compact) 1 else 2).forEach { pair ->
        HorizontalDivider(thickness = .5.dp, color = Color(p.divider))
        Row(Modifier.fillMaxWidth().testTag("statsRow-${pair.first().first}").height(30.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            pair.forEach { (label,value) ->
                Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Label(ctx.getString(statResource(label)),13,p.secondary)
                    if (value == null) Spacer(Modifier.size(44.dp,9.dp)
                        .background(Color(p.secondary).copy(alpha = .18f), RoundedCornerShape(3.dp))
                        .semantics { contentDescription = ctx.getString(R.string.a11y_stat_unavailable,ctx.getString(statResource(label))) })
                    else Label(value,13,if (value == "—") p.secondary else p.text,weight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun statResource(label: String) = when (label) {
    "Open" -> R.string.stat_open
    "Prev Close" -> R.string.stat_prev_close
    "Day High" -> R.string.stat_day_high
    "Day Low" -> R.string.stat_day_low
    "52W High" -> R.string.stat_52w_high
    "52W Low" -> R.string.stat_52w_low
    "Volume" -> R.string.stat_volume
    "Close" -> R.string.stat_close
    "Exchange" -> R.string.stat_exchange
    else -> error("Unknown statistic")
}
