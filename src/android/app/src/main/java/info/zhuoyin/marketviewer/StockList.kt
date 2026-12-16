package info.zhuoyin.marketviewer

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StockList(state: MarketState, list: LazyListState, openDetail: (Ticker) -> Unit, busy: Boolean, edit: Boolean, snack: SnackbarHostState, refresh: () -> Unit,
              open: (String) -> Unit, toggleEdit: () -> Unit, restore: () -> Unit, move: (Ticker, Ticker) -> Unit, sidebar: Int, selected: String?, attemptFinished: Boolean, remove: (Ticker) -> Unit, geometry: SidebarRow? = null) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val clock = displayClock()
    val locale = LocalAppLocale.current
    val schedule = state.headerSchedule(clock)?.copy(locale = locale)
    val density = LocalDensity.current
    val compact by remember(list, density, sidebar) { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > with(density) { (if (sidebar > 0) 44.dp else 60.dp).toPx() } } }
    var points by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val openTicker by rememberUpdatedState(openDetail)
    if (edit) {
        // The optional quote banner shifts lazy indices. Anchor the editor by symbol.
        val first = remember(list) {
            val key = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == list.firstVisibleItemIndex }?.key
            state.tickers.indexOfFirst { it.symbol == key }.coerceAtLeast(0)
        }
        val editor = rememberLazyListState(first)
        Box {
            EditWatchlist(state.tickers, editor, selected.takeIf { sidebar > 0 }, toggleEdit, move, remove, restore)
            key(snack) { SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) }
        }
        return
    }
    val canvas = Color(if (sidebar == 0) p.canvas else if (p.dark) 0xff0e0e10.toInt() else 0xfff5f5f7.toInt())
    BoxWithConstraints(Modifier.fillMaxSize().background(canvas)) {
        val banner = state.quoteBanner(clock.millis(), attemptFinished)
        val paneWidth = maxWidth
        val narrow = paneWidth < 360.dp
        PullToRefreshBox(isRefreshing = busy, onRefresh = refresh,
            modifier = Modifier.fillMaxSize()) {
            LazyColumn(state = list, contentPadding = PaddingValues(bottom = 16.dp), modifier = Modifier.fillMaxSize()) {
                item(key = "header") {
                    Column(Modifier.semantics { customActions = listOf(CustomAccessibilityAction(ctx.getString(R.string.refresh)) { refresh(); true }) }.padding(start = 16.dp, top = 8.dp, bottom = 12.dp)) {
                        Label(ctx.getString(R.string.stocks), if (sidebar > 0) 26 else 34, p.text, weight = FontWeight.Bold, lineHeight = if (sidebar > 0) 29.sp else 38.sp, letterSpacing = (-.4).sp)
                        val today = LocalDate.now(clock.withZone(ZoneId.systemDefault()))
                        val fullDate = today.format(locale.dateFormat("MMMM d"))
                        val dateText = if (sidebar > 0) {
                            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                            val baseStyle = LocalTextStyle.current
                            val fullWidth = with(density) {
                                measurer.measure(fullDate, baseStyle.merge(androidx.compose.ui.text.TextStyle(fontSize = 22.sp,
                                    fontWeight = FontWeight.SemiBold, letterSpacing = (-.4).sp, fontFeatureSettings = "tnum")),
                                    maxLines = 1, softWrap = false).size.width.toDp()
                            }
                            if (16.dp + fullWidth > paneWidth - 100.dp - 8.dp) today.format(locale.dateFormat("MMM d")) else fullDate
                        } else fullDate
                        Label(dateText, if (sidebar > 0) 22 else 34, p.secondary, Modifier.offset(y = (-2).dp).testTag("listDate"), FontWeight.SemiBold, lineHeight = if (sidebar > 0) 25.sp else 38.sp, letterSpacing = (-.4).sp)
                        if (schedule?.session == Session.REGULAR) LiveStatus(schedule,false,null)
                        if (schedule != null && (sidebar > 0 || schedule.session != Session.REGULAR || schedule.window.early)) {
                            val tight = narrow || density.fontScale >= 1.2f
                            val early = schedule.window.early && schedule.session in setOf(Session.PRE_MARKET,Session.REGULAR)
                            val chip = if (early) ctx.getString(R.string.session_early_close,schedule.timeLabel(schedule.window.close,"h:mm a")) else schedule.session.title(ctx)
                            Column(Modifier.fillMaxWidth().heightIn(min = 38.dp).padding(end = 16.dp)) {
                                if (tight) {
                                    val (context, wall) = schedule.compactHeaderLines()
                                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                                        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                                        val text = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontFeatureSettings = "tnum")
                                        val wallWidth = measurer.measure(wall, text).size.width
                                        val chipWidth = measurer.measure(chip,text.copy(fontWeight=FontWeight.SemiBold)).size.width
                                        val fits = wallWidth + chipWidth + with(density) { 40.dp.toPx() } <= constraints.maxWidth
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                SessionChip(schedule.session, chip)
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                    Label(context,11,p.secondary,lines = 2)
                                                    if (fits) ZoneClock(wall)
                                                }
                                            }
                                            if (!fits) ZoneClock(wall)
                                        }
                                    }
                                } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SessionChip(schedule.session, chip)
                                    Label(schedule.listStatus(false),11,p.secondary, Modifier.weight(1f),lines = 3)
                                }
                                val close = state.closeLabel(schedule)
                                Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                                    Label(if (tight) close else ctx.getString(R.string.list_capsules_prefix,close),10,p.secondary)
                                    LiveStatus(schedule,true,null)
                                }
                            }
                        }
                    }
                    Rule()
                }
                if (banner != null) item(key = "status") {
                    QuoteStatusBanner(state,clock.millis(),refresh)
                }
                itemsIndexed(state.tickers, key = { _, ticker -> ticker.symbol }) { index, ticker ->
                    val quote = state.snapshot.availableQuote(ticker.symbol)
                    val row: @Composable () -> Unit = {
                        StockRow(ticker, state.positions[ticker.symbol], quote, marketSchedule(ticker,quote?.venue ?: VenueInfo(),clock), narrow, sidebar, geometry, sidebar > 0 && ticker.symbol == selected, points, state.settings.invert,
                            toggleEdit, busy && quote == null && state.snapshot.attempted == 0L, index < state.tickers.lastIndex && (sidebar == 0 || (ticker.symbol != selected && state.tickers[index + 1].symbol != selected)), {
                                if (quote != null) points = !points else scope.launch {
                                    snack.currentSnackbarData?.dismiss()
                                    snack.showSnackbar(ctx.getString(R.string.list_quote_unavailable_snack, ticker.symbol))
                                }
                            }) {
                            openTicker(ticker)
                        }
                    }
                    val onRemove by rememberUpdatedState(remove)
                    val swipe = rememberSwipeToDismissBoxState(confirmValueChange = { target ->
                        if (target == SwipeToDismissBoxValue.EndToStart) onRemove(ticker)
                        false
                    }, positionalThreshold = { distance -> distance * .4f })
                    SwipeToDismissBox(state = swipe, enableDismissFromStartToEnd = false,
                        backgroundContent = {
                            Box(Modifier.fillMaxSize().background(Color(if (p.dark) 0xffff453a else 0xffd70015))
                                .padding(end = 18.dp), contentAlignment = Alignment.CenterEnd) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Delete, null, Modifier.size(18.dp), tint = Color.White)
                                    Label(ctx.getString(R.string.action_delete), 14, -1, weight = FontWeight.SemiBold)
                                }
                            }
                        }) { Box(Modifier.background(canvas)) { row() } }
                }
                if (state.tickers.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Label(ctx.getString(R.string.empty_watchlist_title), 20, p.text, weight = FontWeight.Bold)
                        Label(ctx.getString(R.string.empty_watchlist_body), 14, p.secondary)
                        TextButton(onClick = { open("Search") }) { Text(ctx.getString(R.string.empty_search_cta)) }
                        TextButton(onClick = restore) { Text(ctx.getString(R.string.empty_restore_cta)) }
                    }
                }
            }
        }
        if (compact) Box(Modifier.fillMaxWidth().height(56.dp)
            .background(if (sidebar == 0) Color(p.canvas) else if (p.dark) Color(0xff161618) else Color(0xfff5f5f7))
            .clickable(interactionSource = null,indication = null) {},
            contentAlignment = if (sidebar > 0) Alignment.CenterStart else Alignment.Center) {
            Label(ctx.getString(R.string.stocks),17,p.text,Modifier.padding(start = if (sidebar > 0) 16.dp else 0.dp),FontWeight.Bold)
            HorizontalDivider(Modifier.align(Alignment.BottomCenter),.5.dp,Color(p.divider))
        }
        var menu by remember { mutableStateOf(false) }
        Box(Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = if (compact) 6.dp else 10.dp)) {
            Row(Modifier.testTag("listActions").height(48.dp).drawBehind {
                val h = 36.dp.toPx(); val y = (size.height - h) / 2
                val origin = androidx.compose.ui.geometry.Offset(0f, y); val bounds = androidx.compose.ui.geometry.Size(size.width, h)
                val radius = androidx.compose.ui.geometry.CornerRadius(h / 2)
                drawRoundRect(Color(p.elevated), origin, bounds, radius)
                drawRoundRect(Color(p.border), origin, bounds, radius, style = Stroke(.5.dp.toPx()))
            }, verticalAlignment = Alignment.CenterVertically) {
                if (sidebar == 0) PositionVisibilityButton(Modifier.width(42.dp))
                IconButton(onClick = { menu = true }, modifier = Modifier.width(42.dp)) {
                    Icon(Icons.Default.MoreVert, ctx.getString(R.string.action_more), Modifier.size(20.dp).rotate(90f), tint = Color(p.text))
                }
                IconButton(onClick = { open("Search") }, modifier = Modifier.width(42.dp)) {
                    Icon(Icons.Default.Search, ctx.getString(R.string.action_search), Modifier.size(18.dp), tint = Color(if (p.dark) p.text else 0xff1c1c1e.toInt()))
                }
            }
            DropdownMenu(menu, { menu = false }, modifier = Modifier.width(216.dp), shape = RoundedCornerShape(14.dp), containerColor = Color(p.surface)) {
                for ((label, icon) in listOf(R.string.menu_pnl to Icons.Default.Star,
                    R.string.menu_edit_watchlist to Icons.Default.Edit, R.string.menu_edit_positions to Icons.Default.List,
                    R.string.news_title to Icons.Default.Info, R.string.menu_settings to Icons.Default.Settings)) {
                    if (label == R.string.menu_settings) Rule()
                    DropdownMenuItem(text = { Text(ctx.getString(label)) }, leadingIcon = {
                        if (label == R.string.menu_pnl) Canvas(Modifier.size(20.dp)) {
                            val points = listOf(.08f to .76f,.38f to .45f,.56f to .58f,.92f to .19f)
                            points.zipWithNext().forEach { (a,b) -> drawLine(Color(p.text),
                                androidx.compose.ui.geometry.Offset(a.first*size.width,a.second*size.height),
                                androidx.compose.ui.geometry.Offset(b.first*size.width,b.second*size.height),1.6.dp.toPx()) }
                        } else Icon(icon, null)
                    }, onClick = {
                        menu = false
                        when (label) {
                            R.string.menu_edit_watchlist -> toggleEdit()
                            R.string.menu_edit_positions -> open("Positions")
                            R.string.news_title -> open("News")
                            R.string.menu_pnl -> open("PnL")
                            else -> open("Settings")
                        }
                    })
                }
            }
        }
        key(snack) { SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)) }
    }
}

@Composable internal fun QuoteStatusBanner(state: MarketState, now: Long, refresh: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val last = state.tickers.mapNotNull { state.snapshot.quotes[it.symbol]?.fetched }.maxOrNull()
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(10.dp))
        .background(if (last == null) Color(if (p.dark) 0xff2c1616 else 0xfffeeceb) else Color(if (p.dark) 0xff2c2210 else 0xfffff7e6)).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(if (last == null) ctx.getString(R.string.list_error_load) else ctx.getString(R.string.list_stale_age,ctx.age(last, now)),
            13, if (last == null) (if (p.dark) 0xffff6961.toInt() else 0xffc62828.toInt()) else (if (p.dark) 0xffffd60a.toInt() else 0xff9a6700.toInt()), Modifier.weight(1f))
        TextButton(onClick = refresh) { Text(ctx.getString(R.string.action_retry)) }
    }
}

@Composable private fun ZoneClock(time: String) {
    Text(time,modifier = Modifier.fillMaxWidth(),color = Color(LocalPalette.current.secondary),fontSize = 11.sp,
        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"), softWrap = false,
        maxLines = 1)
}

internal fun android.content.Context.age(time: Long, now: Long = System.currentTimeMillis()): String {
    val minutes = ((now - time) / 60_000).coerceAtLeast(0)
    return when {
        minutes < 1 -> getString(R.string.age_just_now)
        minutes < 60 -> getString(R.string.age_minutes,minutes)
        minutes < 1440 -> getString(R.string.age_hours,minutes/60)
        else -> getString(R.string.age_days,minutes/1440)
    }
}

private fun String.widthTemplate() = buildString(length) {
    for (c in this@widthTemplate) append(if (c.isDigit()) '0' else if (c == '-') '+' else c)
}

@Composable internal fun sidebarNeeds(state: MarketState): SidebarNeeds {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val density = LocalDensity.current
    // Keep one measurement per ticker plus recurring numeric templates across ticks.
    val measurer = androidx.compose.ui.text.rememberTextMeasurer(cacheSize = state.tickers.size + 64)
    val base = LocalTextStyle.current
    return remember(state.tickers, state.snapshot.quotes, ctx, density, base, measurer) {
        fun w(text: String, size: Int, weight: FontWeight = FontWeight.Normal, spacing: Float = 0f) = with(density) {
            measurer.measure(text.widthTemplate(), base.merge(androidx.compose.ui.text.TextStyle(fontSize = size.sp, fontWeight = weight,
                letterSpacing = spacing.sp, fontFeatureSettings = "tnum")), maxLines = 1, softWrap = false).size.width.toDp().value
        }
        val titles = listOf(Session.OVERNIGHT, Session.PRE_MARKET, Session.AFTER_HOURS).maxOf { w(it.title(ctx), 11, FontWeight.SemiBold) }
        val awaiting = w(ctx.getString(R.string.session_awaiting_quote), 11)
        // Reserve the same space in both modes without sizing the pane from private numbers.
        val shares = ctx.getString(R.string.pos_row_shares_short, "00000")
        val badge = 15f + w(shares, 10)
        var line = 32f + w(shares, 11) + w(" · $0,000,000", 11) + 8f + w("+$000,000 (+00.00%)", 11)
        val percentWidth = w("+00.00%", 11, FontWeight.SemiBold)
        var symbol = 0f; var price = 0f; var change = 0f
        for (t in state.tickers) {
            val q = state.snapshot.availableQuote(t.symbol)
            symbol = maxOf(symbol, w(t.symbol, 17, FontWeight.Bold, -.2f) + badge)
            val formattedPrice = formatPrice(q?.price)
            price = maxOf(price, w(formattedPrice, 16, FontWeight.SemiBold, -.1f))
            change = maxOf(change, w(formatChange(q?.percent, true), 13, FontWeight.SemiBold, -.1f), w(formatChange(q?.change, false), 13, FontWeight.SemiBold, -.1f))
            if (q != null) {
                val extPrice = maxOf(w(formattedPrice, 11, FontWeight.SemiBold), q.print?.let { w(formatPrice(it.price), 11, FontWeight.SemiBold) } ?: 0f)
                val extPct = maxOf(percentWidth, q.print?.let { w(formatChange(it.percentFrom(q), true), 11, FontWeight.SemiBold) } ?: 0f)
                line = maxOf(line, 32f + 14f + titles + 4f + maxOf(extPrice + 4f + extPct, awaiting))
            }
        }
        SidebarNeeds(symbol, price, change, line)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StockRow(ticker: Ticker, position: Position?, quote: Quote?, schedule: MarketSchedule?, narrow: Boolean, sidebar: Int, geometry: SidebarRow?, active: Boolean, points: Boolean, invert: Boolean,
                     edit: () -> Unit, loading: Boolean, divider: Boolean, changeClick: () -> Unit, click: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val market = p.market(quote?.percent, invert)
    val extended = quote.activePrint(schedule)
    val session = extended?.session ?: schedule.waitingSession(quote)
    val s = ticker.symbol
    val editLabel = ctx.getString(R.string.menu_edit_watchlist)
    val hidden = LocalPositionsHidden.current
    val shares = if (hidden) ctx.getString(R.string.pos_row_shares_short, MASK) else position?.let { ctx.getString(R.string.pos_row_shares_short, decimal(it.shares)) }
    val scale = if (geometry != null) LocalDensity.current.fontScale.coerceAtLeast(1f) else 1f
    Box(Modifier.fillMaxWidth().height(74.dp * scale)
        .testTag("stockRow_$s")
        .combinedClickable(onClick = click, onLongClickLabel = editLabel, onLongClick = edit)
        .semantics { contentDescription = "$s, ${ticker.name}, " +
            (quote?.let { formatPrice(it.price) + ", " + formatChange(it.percent, true) } ?: ctx.getString(R.string.a11y_stock_row_unavailable)) }) {
        if (active) {
            val shape = RoundedCornerShape(12.dp)
            Spacer(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 2.dp)
                .shadow(if (p.dark) 0.dp else 1.dp, shape)
                .background(if (p.dark) Color(0xff242428) else Color.White, shape)
                .border(.5.dp, Color(p.border), shape))
            Spacer(Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(3.dp, 28.dp).background(Color(p.accent), CircleShape))
        }
        Row(Modifier.fillMaxSize().padding(bottom = 16.dp * scale).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (geometry != null || narrow) 8.dp else 12.dp)) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Label(s, 17, p.text, Modifier.testTag("rowSymbol_$s"), FontWeight.Bold, lineHeight = 21.sp, letterSpacing = (-.2).sp)
                    if (session != null && shares != null) Label(shares, 10, p.secondary,
                        Modifier.testTag("rowShares_$s").background(Color(p.elevated), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp))
                }
                Label(ticker.name, 13, p.secondary, Modifier.padding(top = 2.dp).testTag("rowName_$s"), lineHeight = 16.sp)
            }
            val width = geometry?.sparkline?.dp ?: if (narrow) 60.dp else 76.dp
            if (width > 0.dp) {
                val spark = Modifier.size(width, if (sidebar > 0) 30.dp else 34.dp).testTag("rowSpark_$s")
                if (loading) LoadingBar(spark) else Canvas(spark) {
                    Sparkline.draw(drawContext.canvas.nativeCanvas, size.width, size.height, density, quote, p, invert, false, true)
                }
            }
            Column(Modifier.width(geometry?.right?.dp ?: if (narrow) 72.dp else 88.dp).testTag("rowRight_$s"), horizontalAlignment = Alignment.End) {
                if (loading) LoadingBar(Modifier.size(52.dp, 16.dp)) else Label(formatPrice(quote?.price), 16,
                    if (quote == null) p.secondary else p.text, Modifier.testTag("rowPrice_$s"), FontWeight.SemiBold, lineHeight = 20.sp, letterSpacing = (-.1).sp)
                Spacer(Modifier.height(4.dp))
                val cap = Modifier.size(geometry?.let { (it.right - 4).dp } ?: if (narrow) 68.dp else 74.dp, 24.dp).testTag("rowChange_$s")
                if (loading) LoadingBar(cap) else Box(cap.combinedClickable(onClick = changeClick, onLongClickLabel = editLabel, onLongClick = edit).background(Color(market.fill), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp), contentAlignment = Alignment.CenterEnd) {
                    Label(formatChange(if (points) quote?.change else quote?.percent, !points), 13, market.text, Modifier.testTag("rowChangeText_$s"), FontWeight.SemiBold, lineHeight = 16.sp, letterSpacing = (-.1).sp)
                }
            }
        }
        if (hidden && session == null) {
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(18.dp * scale).padding(horizontal = 16.dp)) {
                Label("$shares · $MASK", 11, p.secondary, Modifier.weight(1f))
                Label("$MASK ($MASK)", 11, p.secondary)
            }
        } else if (position != null && shares != null && session == null) {
            val value = quote?.price?.times(position.shares)
            val gain = value?.minus(position.totalCost)
            val cur = quote?.currency.orEmpty()
            val percent = gain?.takeIf { position.totalCost > 0 }?.let { " (${formatChange(it/position.totalCost*100,true)})" }.orEmpty()
            if (geometry != null) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(min = 18.dp * scale).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                Label(shares, 11, p.secondary, Modifier.testTag("rowPosShares_$s"))
                Label(" · " + money(value, cur, digits = 0), 11, p.secondary, Modifier.weight(1f).testTag("rowPosValue_$s"))
                Spacer(Modifier.width(8.dp))
                Label(money(gain, cur, true, 0) + percent, 11, p.market(gain, invert).stroke, Modifier.testTag("rowPosGain_$s"))
            } else Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(18.dp).padding(horizontal = 16.dp)) {
                Label(shares + " · " + money(value, cur, digits = 0), 11, p.secondary, Modifier.weight(1f))
                Label(money(gain, cur, true, if (narrow) 0 else 2) + percent, 11, p.market(gain, invert).stroke)
            }
        }
        if (session != null) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(min = 18.dp * scale).padding(horizontal = 16.dp).testTag("rowSession_$s"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SessionIcon(session, 10.dp)
            Label(session.title(ctx), 11, session.tint(p), Modifier.weight(1f).testTag("rowSessionTitle_$s"), FontWeight.SemiBold)
            if (extended == null) Label(ctx.getString(R.string.session_awaiting_quote), 11, p.secondary, Modifier.testTag("rowSessionAwaiting_$s"))
            else {
                Label(formatPrice(extended.price), 11, p.text, Modifier.testTag("rowSessionPrice_$s"), FontWeight.SemiBold)
                val percent = extended.percentFrom(quote)
                Label(formatChange(percent, true), 11, p.market(percent, invert).stroke, Modifier.testTag("rowSessionPct_$s"), FontWeight.SemiBold)
            }
        }
        if (divider) HorizontalDivider(Modifier.align(Alignment.BottomCenter).padding(start = 16.dp), .5.dp, Color(p.divider))
    }
}

@Composable
fun LoadingBar(modifier: Modifier) {
    val p = LocalPalette.current
    val base = Color(if (p.dark) 0xff1c1c1e else 0xffebebf0)
    val highlight = Color(if (p.dark) 0xff2c2c2e else 0xfff7f7fa)
    if (!android.animation.ValueAnimator.areAnimatorsEnabled()) {
        Spacer(modifier.background(base, RoundedCornerShape(5.dp)))
        return
    }
    val position by rememberInfiniteTransition(label = "Loading").animateFloat(-1f, 1f,
        infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "Sweep")
    Spacer(modifier.clip(RoundedCornerShape(5.dp)).drawBehind {
        val x = position * size.width
        drawRect(Brush.horizontalGradient(listOf(base, highlight, base), x, x + size.width))
    })
}

@Composable internal fun LiveStatus(market: MarketSchedule, compact: Boolean, attribution: String?) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val app = ctx.applicationContext as MarketApplication
    val status by app.pollStatus.collectAsState()
    val p = LocalPalette.current
    val last = status.success
    if (last == 0L && status.failures == 0 && !status.updating && market.session.active && attribution == null) return
    val delayed = status.failures > 0 || last > 0 && app.clock.millis()-last > (market.quoteCadence() ?: 30_000)*2
    val time = market.timeLabel(last/1000,"h:mm:ss a")
    val text = when {
        !market.session.active -> ctx.getString(R.string.live_as_of,market.timeLabel(market.window.end))
        status.updating -> ctx.getString(R.string.live_updating)
        delayed -> ctx.getString(R.string.live_delayed_retry)
        last == 0L -> ""
        compact -> time
        else -> ctx.getString(R.string.live_updated,time)
    }
    val active = market.session.active && text.isNotEmpty()
    Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (active) {
            Spacer(Modifier.size(5.dp).background(Color(if (delayed) Session.PAUSED.tint(p) else p.market(1.0,false).stroke),CircleShape))
        }
        Label(listOfNotNull(text.takeIf(String::isNotBlank),attribution).joinToString(" · "),11,p.secondary,lines = 2)
    }
}
