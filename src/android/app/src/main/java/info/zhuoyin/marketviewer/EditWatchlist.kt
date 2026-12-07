package info.zhuoyin.marketviewer

import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

@Composable
internal fun EditWatchlist(tickers: List<Ticker>, list: LazyListState, selected: String?, done: () -> Unit,
                           move: (Ticker, Ticker) -> Unit, remove: (Ticker) -> Unit, restore: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val edge = with(density) { 56.dp.toPx() }
    val rowHeight = with(density) { 58.dp.toPx() }
    val onMove by rememberUpdatedState(move)
    var picked by remember(tickers) { mutableStateOf<Ticker?>(null) }
    var destination by remember(tickers) { mutableIntStateOf(0) }
    var finger by remember { mutableFloatStateOf(0f) }
    var grab by remember { mutableFloatStateOf(0f) }
    val order = remember(tickers, picked, destination) {
        val from = tickers.indexOf(picked)
        if (from < 0) tickers else tickers.toMutableList().apply { add(destination, removeAt(from)) }
    }
    fun target() {
        val center = finger - grab + rowHeight / 2
        val visible = list.layoutInfo.visibleItemsInfo.filter { it.index in tickers.indices }
        val hit = visible.minByOrNull { kotlin.math.abs(center - it.offset - it.size / 2f) } ?: return
        if (hit.index != destination) {
            destination = hit.index
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    LaunchedEffect(picked) {
        if (picked != null) while (true) {
            withFrameMillis { }
            val bottom = list.layoutInfo.viewportEndOffset
            val speed = when {
                finger < edge -> -((edge - finger) / edge).coerceIn(0f, 1f)
                finger > bottom - edge -> ((finger - bottom + edge) / edge).coerceIn(0f, 1f)
                else -> 0f
            }
            if (speed != 0f && list.scrollBy(speed * rowHeight / 6) != 0f) target()
        }
    }
    Column(Modifier.fillMaxSize().background(Color(p.canvas)).navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(ctx.getString(R.string.menu_edit_watchlist), 20, p.text, weight = FontWeight.Bold)
                Label(ctx.getString(R.string.edit_subtitle), 12, p.secondary, lines = 2)
            }
            Box(Modifier.height(48.dp).clickable(onClick = done), contentAlignment = Alignment.Center) {
                Box(Modifier.widthIn(min = 68.dp).height(34.dp).background(Color(p.accent), CircleShape), contentAlignment = Alignment.Center) {
                    Label(ctx.getString(R.string.action_done), 14, -1, weight = FontWeight.SemiBold)
                }
            }
        }
        Rule()
        Box(Modifier.fillMaxSize().clipToBounds().pointerInput(tickers, list) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val item = list.layoutInfo.visibleItemsInfo.firstOrNull {
                    down.position.y >= it.offset && down.position.y < it.offset + it.size
                } ?: return@awaitEachGesture
                val ticker = tickers.getOrNull(item.index) ?: return@awaitEachGesture
                if (down.position.x < 48.dp.toPx()) return@awaitEachGesture
                val start = if (down.position.x >= size.width - 56.dp.toPx()) down
                    else awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                start.consume()
                grab = start.position.y - item.offset
                finger = start.position.y
                destination = item.index
                picked = ticker
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                try {
                    var dropped = false
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == start.id } ?: break
                        if (change.isConsumed) break
                        finger = change.position.y
                        change.consume()
                        target()
                        if (!change.pressed) { dropped = true; break }
                    }
                    if (dropped && destination != item.index) {
                        onMove(ticker, tickers[destination])
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                } finally { picked = null }
            }
        }) {
            LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
                itemsIndexed(order, key = { _, ticker -> ticker.symbol }) { index, ticker ->
                    val actions = buildList {
                        fun action(label: String, to: Int) {
                            add(CustomAccessibilityAction(label) { move(ticker, tickers[to]); true })
                        }
                        if (index > 0) { action(ctx.getString(R.string.a11y_move_up), index - 1); action(ctx.getString(R.string.a11y_move_to_top), 0) }
                        if (index < tickers.lastIndex) action(ctx.getString(R.string.a11y_move_down), index + 1)
                        add(CustomAccessibilityAction(ctx.getString(R.string.a11y_remove_symbol, ticker.symbol)) { remove(ticker); true })
                    }
                    Box(Modifier.animateItem(placementSpec = tween(180)).alpha(if (picked == ticker) 0f else 1f)
                        .semantics { customActions = actions }) {
                        EditRow(ticker, false) { remove(ticker) }
                        if (selected == ticker.symbol) Spacer(Modifier.align(Alignment.CenterStart).size(3.dp, 36.dp)
                            .background(Color(p.accent), CircleShape))
                    }
                }
                item("restore") { TextButton(onClick = restore, modifier = Modifier.fillMaxWidth()) { Text(ctx.getString(R.string.edit_restore_default)) } }
            }
            picked?.let { ticker ->
                Box(Modifier.offset { IntOffset(0, (finger - grab).roundToInt()) }.padding(horizontal = 8.dp)
                    .shadow(8.dp, RoundedCornerShape(12.dp)).background(Color(p.elevated)).clearAndSetSemantics {}) {
                    EditRow(ticker, true) {}
                }
            }
        }
    }
}

@Composable private fun EditRow(ticker: Ticker, lifted: Boolean, remove: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().height(58.dp)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clickable(onClick = remove).semantics { contentDescription = ctx.getString(R.string.a11y_remove_symbol, ticker.symbol) },
                contentAlignment = Alignment.Center) {
                Box(Modifier.size(22.dp).background(Color(if (p.dark) 0xffff453a else 0xffd70015), CircleShape), contentAlignment = Alignment.Center) {
                    Spacer(Modifier.size(11.dp, 2.dp).background(Color.White, CircleShape))
                }
            }
            Column(Modifier.weight(1f)) {
                Label(ticker.symbol, 17, p.text, weight = FontWeight.Bold)
                Label(ticker.name, 13, p.secondary)
            }
            Column(Modifier.size(48.dp).semantics { contentDescription = ctx.getString(R.string.a11y_reorder_symbol, ticker.symbol) },
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                repeat(3) { Spacer(Modifier.size(18.dp, 2.dp).background(Color(if (lifted) p.text else p.secondary), CircleShape)) }
            }
        }
        HorizontalDivider(Modifier.align(Alignment.BottomCenter).padding(start = 52.dp), .5.dp, Color(p.divider))
    }
}
