package info.zhuoyin.marketviewer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

internal class PnlLayout(val prefs: PnlTablePrefs, val scroll: ScrollState, val viewport: Dp, val inset: Dp) {
    val columns = prefs.order.filterNot(prefs.hidden::contains).map(PnlColumn.byId::getValue)
    var active by mutableStateOf<PnlColumn?>(null)
    var resizeWidth by mutableStateOf<Int?>(null)
    var finger by mutableFloatStateOf(0f) // Viewport dp
    fun max(col: PnlColumn) = if (col.locked) (viewport.value * .4f).toInt().coerceIn(col.minWidth, col.maxWidth) else col.maxWidth
    fun width(col: PnlColumn) = (if (col == active) resizeWidth else null)?.dp ?: prefs.width(col).coerceAtMost(max(col)).dp
    fun right(col: PnlColumn, offset: Float): Float {
        var x = 0f
        for (c in columns) {
            x += width(c).value
            if (col == c) break
        }
        return if (col.locked) x else x - offset
    }
    fun target(source: PnlColumn, offset: Float): PnlColumn {
        val others = columns.drop(1).filter { it != source }
        val insertion = others.count { finger >= right(it, offset) - width(it).value / 2 }
        return columns[1 + insertion]
    }
}

@Composable
private fun TableStrip(layout: PnlLayout, modifier: Modifier, cell: @Composable (PnlColumn) -> Unit) {
    val p = LocalPalette.current
    Box(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            cell(PnlColumn.SYMBOL)
            Row(Modifier.weight(1f).horizontalScroll(layout.scroll, enabled = layout.active == null),
                verticalAlignment = Alignment.CenterVertically) {
                layout.columns.drop(1).forEach { col -> key(col) { cell(col) } }
                if (layout.columns.sumOf { layout.width(it).value.toDouble() } > layout.viewport.value)
                    Spacer(Modifier.width(layout.inset))
            }
        }
        val frozenWidth = layout.width(PnlColumn.SYMBOL)
        Spacer(Modifier.matchParentSize().drawWithContent {
            val x = frozenWidth.toPx()
            val scrolled = layout.scroll.value > 0
            drawLine(if (scrolled) Color(if (p.dark) 0xff3a3a3c else 0xffd1d1d6) else Color(p.divider),
                androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height),
                if (scrolled) 1.dp.toPx() else .5.dp.toPx())
            if (scrolled) drawRect(Brush.horizontalGradient(
                listOf(Color.Black.copy(alpha = if (p.dark) .45f else .12f), Color.Transparent), x, x + 6.dp.toPx()),
                topLeft = androidx.compose.ui.geometry.Offset(x, 0f), size = androidx.compose.ui.geometry.Size(6.dp.toPx(), size.height))
            val col = layout.active
            if (col != null && layout.resizeWidth != null) {
                val edge = layout.right(col, layout.scroll.value.toDp().value).dp.toPx()
                drawLine(Color(p.accent), androidx.compose.ui.geometry.Offset(edge, 0f),
                    androidx.compose.ui.geometry.Offset(edge, size.height), 2.5.dp.toPx())
            }
        })
    }
}

@Composable
internal fun PnlHoldingRow(layout: PnlLayout, line: PortfolioLine, invert: Boolean, busy: Boolean,
                           waitingYear: Boolean, toggle: () -> Unit, open: () -> Unit) {
    val h = line.holding
    val key = line.key
    val rowTag = if (layout.prefs.table == PortfolioTable.RETURNS) "pnlScrollRow_$key" else "taxRow_$key"
    val p = LocalPalette.current
    Column(Modifier.background(Color(if (line.isDetail) p.lotBackground else p.canvas))) {
        TableStrip(layout, Modifier.testTag(rowTag).clickable(onClick = open)) { col ->
            Box(Modifier.width(layout.width(col)).heightIn(min = 48.dp).testTag("pnlCell_${key}_${col.id}")
                .padding(horizontal = if (col.locked) 0.dp else 8.dp, vertical = 4.dp),
                contentAlignment = if (col.locked) Alignment.CenterStart else Alignment.CenterEnd) {
                if (col.locked) Box(Modifier.padding(start=6.dp)) {
                    PortfolioSymbol(line,toggle)
                } else HoldingCell(col, line, invert, busy && h.mark.mark == null, waitingYear && h.ytd == null)
            }
        }
        HoldingRule(line.isDetail)
    }
}

@Composable
internal fun PnlTableHeader(layout: PnlLayout, update: UpdateTable) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val p = LocalPalette.current
    val density = LocalDensity.current
    val feedback = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val nudge = remember { Animatable(0f) }
    val save by rememberUpdatedState(update)
    val active = layout.active
    if (active != null && layout.resizeWidth == null) LaunchedEffect(layout, active) {
        var last = active
        while (layout.active == active) withFrameMillis {
            if (layout.active != active) return@withFrameMillis
            val delta = when {
                layout.finger > layout.viewport.value - 48 -> (layout.finger - layout.viewport.value + 48) / 8
                layout.finger < layout.width(PnlColumn.SYMBOL).value + 48 -> (layout.finger - layout.width(PnlColumn.SYMBOL).value - 48) / 8
                else -> 0f
            }.coerceIn(-6f, 6f)
            with(density) {
                if (delta != 0f) layout.scroll.dispatchRawDelta(delta.dp.toPx())
                val target = layout.target(active, layout.scroll.value.toDp().value)
                if (target != last) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                last = target
            }
        }
    }
    val gestures = Modifier.pointerInput(layout) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val x = down.position.x.toDp().value
            val offset = layout.scroll.value.toDp().value
            val frozen = layout.width(PnlColumn.SYMBOL).value
            val divider = layout.columns.firstOrNull {
                val edge = layout.right(it, offset)
                (it.locked || edge > frozen && x > frozen) && abs(x - edge) <= 10f
            }
            val col = divider ?: layout.columns.firstOrNull { x <= layout.right(it, offset) } ?: return@awaitEachGesture
            val releasedOrMoved = withTimeoutOrNull(400L) {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.first()
                    if (!change.pressed || change.isConsumed || event.changes.size != 1 ||
                        (change.position - down.position).getDistance() >= viewConfiguration.touchSlop) return@withTimeoutOrNull true
                } while (true)
            }
            if (releasedOrMoved != null) return@awaitEachGesture
            if (col.locked && divider == null) {
                view.announceForAccessibility(ctx.getString(R.string.pnl_a11y_col_locked, ctx.getString(col.label)))
                scope.launch { nudge.animateTo(0f, keyframes { durationMillis = 180; 3f at 45; -3f at 115 }) }
            }
            val initial = layout.width(col).value
            try {
                if (divider != null || !col.locked) {
                    layout.finger = x
                    layout.resizeWidth = if (divider == null) null else initial.toInt()
                    layout.active = col
                    feedback.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed || event.changes.size != 1) break
                    layout.finger = change.position.x.toDp().value
                    change.consume()
                    if (divider != null) {
                        val next = (initial + layout.finger - x).roundToInt().coerceIn(col.minWidth, layout.max(col))
                        if (next != layout.resizeWidth && (next == col.minWidth || next == layout.max(col)))
                            feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        layout.resizeWidth = next
                    }
                    if (!change.pressed) {
                        val width = layout.resizeWidth
                        if (width != null) save { it.resize(col, width) }
                        else if (!col.locked) {
                            val to = layout.target(col, layout.scroll.value.toDp().value)
                            save { it.move(col, to.id) }
                        }
                        break
                    }
                }
            } finally {
                layout.active = null
                layout.resizeWidth = null
            }
        }
    }
    Box(Modifier.fillMaxWidth().clipToBounds().background(Color(p.canvas)).then(gestures).testTag("pnlTableHeader")) {
        TableStrip(layout, Modifier) { col ->
            val title = ctx.getString(col.label)
            val sorted = layout.prefs.sortColumn == col.id
            val direction = if (layout.prefs.sortAscending) "▴" else "▾"
            val description = ctx.getString(when {
                !sorted -> R.string.pnl_a11y_not_sorted
                layout.prefs.sortAscending -> R.string.pnl_a11y_sorted_asc
                else -> R.string.pnl_a11y_sorted_desc
            }, title) + if (col.locked) ", " + ctx.getString(R.string.pnl_col_locked) else ""
            val actions = buildList {
                if (!col.locked) {
                    for (delta in listOf(-1, 1)) {
                        val target = layout.columns.getOrNull(layout.columns.indexOf(col) + delta)
                        if (target == null || target.locked) continue
                        add(CustomAccessibilityAction(ctx.getString(if (delta < 0) R.string.pnl_a11y_move_left else R.string.pnl_a11y_move_right, title)) {
                            update { it.move(col, target.id) }; true
                        })
                    }
                    add(CustomAccessibilityAction(ctx.getString(R.string.pnl_a11y_hide_col)) { update { it.toggle(col) }; true })
                }
                for (step in listOf(-16, 16)) {
                    val new = (layout.width(col).value.toInt() + step).coerceIn(col.minWidth, layout.max(col))
                    if (new.dp != layout.width(col)) add(CustomAccessibilityAction(ctx.getString(
                        if (step > 0) R.string.pnl_a11y_widen_col else R.string.pnl_a11y_narrow_col)) {
                        update { it.resize(col, new) }; true
                    })
                }
            }
            val (defaultColumn, defaultAscending) = layout.prefs.defaultSort()
            val isResetTap = sorted && col.id != defaultColumn && !layout.prefs.sortAscending
            val nextAction = when {
                !sorted -> ctx.getString(R.string.pnl_a11y_action_sort_asc)
                col.id == defaultColumn -> ctx.getString(
                    if (layout.prefs.sortAscending) R.string.pnl_a11y_action_sort_desc else R.string.pnl_a11y_action_sort_asc)
                layout.prefs.sortAscending -> ctx.getString(R.string.pnl_a11y_action_sort_desc)
                else -> {
                    val defCol = PnlColumn.byId.getValue(defaultColumn)
                    ctx.getString(
                        if (defaultAscending) R.string.pnl_a11y_action_sort_reset_symbol else R.string.pnl_a11y_action_sort_reset,
                        ctx.getString(defCol.label))
                }
            }
            Box(Modifier.width(layout.width(col)).heightIn(min = 44.dp)
                .then(if (col.locked) Modifier.background(Color(if (p.dark) 0xff141416 else 0xfff2f2f7)) else Modifier)
                .testTag("pnlHeader_${col.id}")
                .clickable(role = Role.Button, onClickLabel = nextAction) {
                    update { it.sort(col) }
                    if (isResetTap) view.announceForAccessibility(ctx.getString(R.string.pnl_a11y_sort_reset_done))
                }
                .semantics { contentDescription = description; customActions = actions }) {
                Row(Modifier.align(if (col.locked) Alignment.CenterStart else Alignment.CenterEnd)
                    .then(if (col.locked) Modifier.offset { IntOffset(nudge.value.dp.roundToPx(), 0) } else Modifier)
                    .padding(start = if (col.locked) layout.inset else 6.dp, end = 6.dp)
                    .alpha(if (active == col && layout.resizeWidth == null) .25f else 1f),
                    verticalAlignment = Alignment.CenterVertically) {
                    Label(title, 11, if (sorted && !col.locked) p.text else if (col.locked && !sorted) p.market(null, false).stroke else p.secondary,
                        Modifier.weight(1f, fill = false), FontWeight.SemiBold, lines = 2)
                    if (sorted) Label(direction, 10, if (col.locked) p.secondary else p.text, Modifier.padding(start = 2.dp))
                }
                Spacer(Modifier.align(Alignment.CenterEnd).size(1.dp, 18.dp).background(Color(p.divider)).testTag("pnlDivider_${col.id}"))
            }
        }
        Box(Modifier.align(Alignment.BottomCenter)) { Rule() }
        if (active != null) {
            val offset = with(density) { layout.scroll.value.toDp().value }
            val width = layout.resizeWidth
            val target = if (width == null) layout.target(active, offset) else active
            val edge = layout.right(target, offset) - if (width == null &&
                layout.columns.indexOf(target) <= layout.columns.indexOf(active)) layout.width(target).value else 0f
            Spacer(Modifier.offset(x = edge.dp).size(2.5.dp, 44.dp).background(Color(p.accent))
                .testTag(if (width == null) "pnlInsertionLine" else "pnlResizeGuide"))
            val origin = if (width == null) layout.finger else edge
            Label(if (width == null) ctx.getString(active.label) else ctx.getString(R.string.pnl_width_dp, width),
                11, p.text, Modifier.align(Alignment.CenterStart)
                    .offset(x = (origin - 28f).coerceIn(0f, (layout.viewport.value - 60).coerceAtLeast(0f)).dp)
                    .shadow(4.dp, RoundedCornerShape(8.dp)).background(Color(p.elevated))
                    .border(1.dp, Color(p.accent), RoundedCornerShape(8.dp)).padding(6.dp)
                    .testTag(if (width == null) "pnlDragGhost" else "pnlWidthBadge"))
        }
    }
}

@Composable
internal fun MaskedPnlTable(layout: PnlLayout) {
    val p = LocalPalette.current
    Column {
        repeat(MASKED_ROWS + 1) { row ->
            TableStrip(layout, Modifier) { col ->
                Box(Modifier.width(layout.width(col)).height(48.dp)
                    .padding(start = if (col.locked) layout.inset else 8.dp, end = 8.dp),
                    contentAlignment = if (col.locked) Alignment.CenterStart else Alignment.CenterEnd) {
                    if (row == 0) Label(LocalContext.current.getString(col.label), 11, p.secondary, weight = FontWeight.SemiBold)
                    else Label(MASK, 14, p.secondary)
                }
            }
            Rule()
        }
    }
}
