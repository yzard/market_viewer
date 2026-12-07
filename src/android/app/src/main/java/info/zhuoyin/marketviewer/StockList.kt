package info.zhuoyin.marketviewer

import android.os.Build
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockList(state: MarketState, list: LazyListState, openDetail: (Ticker) -> Unit, busy: Boolean, edit: Boolean, snack: SnackbarHostState, refresh: () -> Unit,
              open: (String) -> Unit, toggleEdit: () -> Unit, restore: () -> Unit, move: (Ticker, Ticker) -> Unit, sidebar: Int, selected: String?, remove: (Ticker) -> Unit) {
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
        val first = (list.firstVisibleItemIndex - 1).coerceIn(0, state.tickers.lastIndex.coerceAtLeast(0))
        val editor = rememberLazyListState(first)
        Box {
            EditWatchlist(state.tickers, editor, selected.takeIf { sidebar > 0 }, toggleEdit, move, remove, restore)
            SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
        return
    }
    val canvas = Color(if (sidebar == 0) p.canvas else if (p.dark) 0xff0e0e10.toInt() else 0xfff5f5f7.toInt())
    val layer = rememberGraphicsLayer()
    BoxWithConstraints(Modifier.fillMaxSize().background(canvas)) {
        val availableHeight = constraints.maxHeight.toFloat()
        val dockHeight = if (sidebar > 0) 72.dp else 96.dp
        val narrow = maxWidth < 360.dp
        PullToRefreshBox(isRefreshing = busy, onRefresh = refresh,
            modifier = Modifier.fillMaxSize().drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) }) {
            LazyColumn(state = list, contentPadding = PaddingValues(bottom = dockHeight + 16.dp), modifier = Modifier.fillMaxSize()) {
                item(key = "header") {
                    Column(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 12.dp)) {
                        Label(ctx.getString(R.string.stocks), if (sidebar > 0) 26 else 34, p.text, weight = FontWeight.Bold, lineHeight = if (sidebar > 0) 29.sp else 38.sp, letterSpacing = (-.4).sp)
                        Label(LocalDate.now(clock.withZone(ZoneId.systemDefault())).format(locale.dateFormat("MMMM d")), if (sidebar > 0) 22 else 34, p.secondary, Modifier.offset(y = (-2).dp), FontWeight.SemiBold, lineHeight = if (sidebar > 0) 25.sp else 38.sp, letterSpacing = (-.4).sp)
                        if (schedule?.session == Session.REGULAR) LiveStatus(schedule,false,null)
                        if (schedule != null && (schedule.session != Session.REGULAR || schedule.window.early)) {
                            val tight = narrow || density.fontScale >= 1.2f
                            val early = schedule.window.early && schedule.session in setOf(Session.PRE_MARKET,Session.REGULAR)
                            val chip = if (early) ctx.getString(R.string.session_early_close,schedule.timeLabel(schedule.window.close,"h:mm a")) else schedule.session.title(ctx)
                            Column(Modifier.fillMaxWidth().heightIn(min = 38.dp).padding(end = 16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SessionChip(schedule.session, chip)
                                    Label(schedule.listStatus(tight),11,p.secondary, Modifier.weight(1f),lines = 3)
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
                if (state.snapshot.failed.any { symbol -> state.tickers.any { it.symbol == symbol } }) item(key = "status") {
                    val last = state.snapshot.quotes.filterKeys { it in state.snapshot.failed }.values.minOfOrNull(Quote::fetched)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (last == null) Color(if (p.dark) 0xff2c1616 else 0xfffeeceb) else Color(if (p.dark) 0xff2c2210 else 0xfffff7e6)).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Label(if (last == null) ctx.getString(R.string.list_error_load) else ctx.getString(R.string.list_offline_age,ctx.age(last)),
                            13, if (last == null) (if (p.dark) 0xffff6961.toInt() else 0xffc62828.toInt()) else (if (p.dark) 0xffffd60a.toInt() else 0xff9a6700.toInt()), Modifier.weight(1f))
                        TextButton(onClick = refresh) { Text(ctx.getString(R.string.action_retry)) }
                    }
                }
                itemsIndexed(state.tickers, key = { _, ticker -> ticker.symbol }) { index, ticker ->
                    val quote = state.snapshot.availableQuote(ticker.symbol)
                    val row: @Composable () -> Unit = {
                        StockRow(ticker, state.positions[ticker.symbol], quote, quote.activePrint(marketSchedule(ticker,quote?.venue ?: VenueInfo(),clock)), narrow, sidebar, sidebar > 0 && ticker.symbol == selected, points, state.settings.invert,
                            busy && quote == null && state.snapshot.attempted == 0L, index < state.tickers.lastIndex && (sidebar == 0 || (ticker.symbol != selected && state.tickers[index + 1].symbol != selected)), {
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
            Row(Modifier.height(48.dp).drawBehind {
                val h = 36.dp.toPx(); val y = (size.height - h) / 2
                val origin = androidx.compose.ui.geometry.Offset(0f, y); val bounds = androidx.compose.ui.geometry.Size(size.width, h)
                val radius = androidx.compose.ui.geometry.CornerRadius(h / 2)
                drawRoundRect(Color(p.elevated), origin, bounds, radius)
                drawRoundRect(Color(p.border), origin, bounds, radius, style = Stroke(.5.dp.toPx()))
            }, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { menu = true }, modifier = Modifier.width(42.dp)) {
                    Icon(Icons.Default.MoreVert, ctx.getString(R.string.action_more), Modifier.size(20.dp).rotate(90f), tint = Color(p.text))
                }
                IconButton(onClick = { open("Search") }, modifier = Modifier.width(42.dp)) {
                    Icon(Icons.Default.Search, ctx.getString(R.string.action_search), Modifier.size(18.dp), tint = Color(if (p.dark) p.text else 0xff1c1c1e.toInt()))
                }
            }
            DropdownMenu(menu, { menu = false }, modifier = Modifier.width(216.dp), shape = RoundedCornerShape(14.dp), containerColor = Color(p.surface)) {
                for (option in listOf("Edit Watchlist", "Refresh Now", "Settings")) DropdownMenuItem(text = { Column {
                    Text(ctx.getString(when (option) { "Edit Watchlist" -> R.string.menu_edit_watchlist; "Settings" -> R.string.menu_settings; else -> R.string.menu_refresh_now }))
                    if (option == "Refresh Now" && state.snapshot.attempted > 0)
                        Label(ctx.age(state.snapshot.attempted), 12, p.secondary)
                } }, leadingIcon = { Icon(when (option) {
                    "Edit Watchlist" -> Icons.Default.Edit
                    "Refresh Now" -> Icons.Default.Refresh
                    else -> Icons.Default.Settings
                }, null) }, onClick = {
                    menu = false
                    when (option) { "Edit Watchlist" -> toggleEdit(); "Refresh Now" -> refresh(); else -> open("Settings") }
                })
            }
        }
        val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(dockHeight).shadow(if (p.dark) 0.dp else 12.dp, shape).clip(shape)
            .pointerInput(Unit) { detectVerticalDragGestures { _, delta -> if (delta < -2f) open("News") } }
            .clickable { open("News") }) {
            if (Build.VERSION.SDK_INT >= 31) Spacer(Modifier.fillMaxSize().blur(24.dp).drawWithContent {
                translate(top = size.height - availableHeight) { drawLayer(layer) }
            })
            NewsHeader(Modifier.fillMaxSize().background(Color(if (Build.VERSION.SDK_INT >= 31) p.sheet else p.sheetFallback)), null)
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 100.dp))
    }
}

internal fun android.content.Context.age(time: Long): String {
    val minutes = ((System.currentTimeMillis() - time) / 60_000).coerceAtLeast(0)
    return when {
        minutes < 1 -> getString(R.string.age_just_now)
        minutes < 60 -> getString(R.string.age_minutes,minutes)
        minutes < 1440 -> getString(R.string.age_hours,minutes/60)
        else -> getString(R.string.age_days,minutes/1440)
    }
}

@Composable
private fun StockRow(ticker: Ticker, position: Position?, quote: Quote?, print: SessionPrint?, narrow: Boolean, sidebar: Int, active: Boolean, points: Boolean, invert: Boolean,
                     loading: Boolean, divider: Boolean, changeClick: () -> Unit, click: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val market = p.market(quote?.percent, invert)
    val extended = print
    Box(Modifier.fillMaxWidth().height(if (extended != null || position != null) 74.dp else if (sidebar > 0) 66.dp else 68.dp)
        .clickable(onClick = click)
        .semantics { contentDescription = "${ticker.symbol}, ${ticker.name}, " +
            (quote?.let { formatPrice(it.price) + ", " + formatChange(it.percent, true) } ?: ctx.getString(R.string.a11y_stock_row_unavailable)) }) {
        if (active) {
            val shape = RoundedCornerShape(12.dp)
            Spacer(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 2.dp)
                .shadow(if (p.dark) 0.dp else 1.dp, shape)
                .background(if (p.dark) Color(0xff242428) else Color.White, shape)
                .border(.5.dp, Color(p.border), shape))
            Spacer(Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(3.dp, 28.dp).background(Color(p.accent), CircleShape))
        }
        Row(Modifier.fillMaxSize().padding(bottom = if (extended == null && position == null) 0.dp else 16.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (narrow) 8.dp else 12.dp)) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Label(ticker.symbol, 17, p.text, weight = FontWeight.Bold, lineHeight = 21.sp, letterSpacing = (-.2).sp)
                    if (extended != null && position != null) Label(ctx.getString(R.string.pos_row_shares_short,decimal(position.shares)),10,p.secondary,
                        Modifier.background(Color(p.elevated),RoundedCornerShape(4.dp)).padding(horizontal = 5.dp))
                }
                Label(ticker.name, 13, p.secondary, Modifier.padding(top = 2.dp), lineHeight = 16.sp)
            }
            val width = when (sidebar) { 264 -> 0.dp; 304 -> 54.dp; 324 -> 60.dp; 360 -> 72.dp; else -> if (narrow) 60.dp else 76.dp }
            if (loading) LoadingBar(Modifier.size(width, if (sidebar > 0) 30.dp else 34.dp)) else Canvas(Modifier.size(width, if (sidebar > 0) 30.dp else 34.dp)) {
                Sparkline.draw(drawContext.canvas.nativeCanvas, size.width, size.height, density, quote, p, invert, false, true)
            }
            Column(Modifier.width(if (narrow) 72.dp else 88.dp), horizontalAlignment = Alignment.End) {
                if (loading) LoadingBar(Modifier.size(52.dp, 16.dp)) else Label(formatPrice(quote?.price), 16,
                    if (quote == null) p.secondary else p.text, weight = FontWeight.SemiBold, lineHeight = 20.sp, letterSpacing = (-.1).sp)
                Spacer(Modifier.height(4.dp))
                val cap = Modifier.size(if (narrow) 68.dp else 74.dp, 24.dp)
                if (loading) LoadingBar(cap) else Box(cap.clickable(onClick = changeClick).background(Color(market.fill), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp), contentAlignment = Alignment.CenterEnd) {
                    Label(formatChange(if (points) quote?.change else quote?.percent, !points), 13, market.text, weight = FontWeight.SemiBold, lineHeight = 16.sp, letterSpacing = (-.1).sp)
                }
            }
        }
        if (position != null && extended == null) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(18.dp).padding(horizontal = 16.dp)) {
            val value = quote?.price?.times(position.shares)
            val gain = value?.minus(position.totalCost)
            Label(ctx.getString(R.string.pos_row_shares_short,decimal(position.shares)) + " · " + money(value,quote?.currency.orEmpty(),digits = 0),11,p.secondary,Modifier.weight(1f))
            val percent = gain?.takeIf { position.totalCost > 0 }?.let { " (${formatChange(it/position.totalCost*100,true)})" }.orEmpty()
            Label(money(gain,quote?.currency.orEmpty(),true,if (narrow) 0 else 2)+percent,11,p.market(gain,invert).stroke)
        }
        if (extended != null) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(18.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            SessionIcon(extended.session,10.dp)
            Label(extended.session.title(ctx),11,extended.session.tint(p),Modifier.weight(1f),FontWeight.SemiBold)
            Label(formatPrice(extended.price),11,p.text,weight = FontWeight.SemiBold)
            val percent = extended.percentFrom(quote)
            Label(formatChange(percent,true),11,p.market(percent,invert).stroke,weight = FontWeight.SemiBold)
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
            val alpha = if (!delayed && !status.updating && android.animation.ValueAnimator.areAnimatorsEnabled()) {
                rememberInfiniteTransition(label="Live").animateFloat(1f,.4f,
                    infiniteRepeatable(tween(1200),RepeatMode.Reverse),label="Freshness").value
            } else 1f
            Spacer(Modifier.size(5.dp).alpha(alpha).background(Color(if (delayed) Session.PAUSED.tint(p) else p.market(1.0,false).stroke),CircleShape))
        }
        Label(listOfNotNull(text.takeIf(String::isNotBlank),attribution).joinToString(" · "),11,p.secondary,lines = 2)
    }
}
