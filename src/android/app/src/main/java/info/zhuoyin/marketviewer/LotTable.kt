package info.zhuoyin.marketviewer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal fun normalizeDecimal(raw: String): String? {
    val t = raw.trim().replace('，', ',').replace('．', '.')
    val normalized = if (',' in t && '.' !in t && t.count { it == ',' } == 1) t.replace(',', '.') else t
    return normalized.takeIf { it.matches(Regex("[0-9]+([.][0-9]*)?|[.][0-9]+")) }
}

internal fun parseDecimalInput(raw: String): Double? =
    normalizeDecimal(raw)?.toDoubleOrNull()?.takeIf(Double::isFinite)

internal fun decimalPlaces(raw: String): Int =
    normalizeDecimal(raw)?.substringAfter('.', "")?.length ?: Int.MAX_VALUE

internal fun validShares(raw: String): Boolean {
    val v = parseDecimalInput(raw) ?: return false
    return v > 0.0 && v <= 1e9 && decimalPlaces(raw) <= 6
}

internal fun validCost(raw: String): Boolean {
    val v = parseDecimalInput(raw) ?: return false
    return v >= 0.0 && v <= 1e7 && decimalPlaces(raw) <= 6
}

internal fun validDate(date: LocalDate?, today: LocalDate): Boolean =
    date != null && !date.isBefore(LocalDate.of(1970, 1, 1)) && !date.isAfter(today)

internal fun formatLotCost(value: Double): String {
    val plain = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    val dot = plain.indexOf('.')
    return when {
        dot < 0 -> "$plain.00"
        plain.length - dot - 1 < 2 -> plain + "0".repeat(2 - (plain.length - dot - 1))
        else -> plain
    }
}

private val lotZhFull = DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.SIMPLIFIED_CHINESE)
private val lotZhCompact = DateTimeFormatter.ofPattern("yy/MM/dd", Locale.SIMPLIFIED_CHINESE)
private val lotEnFull = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private val lotEnCompact = DateTimeFormatter.ofPattern("M/d/yy", Locale.US)

internal fun lotDateTexts(date: LocalDate?, today: LocalDate, chinese: Boolean, compact: Boolean, todayLabel: String): List<String> = when {
    date == null -> listOf(todayLabel)
    date == today -> listOf(todayLabel)
    compact && chinese -> listOf(date.format(lotZhCompact))
    compact -> listOf(date.format(lotEnCompact))
    chinese -> listOf(date.format(lotZhFull), date.format(lotZhCompact))
    else -> listOf(date.format(lotEnFull), date.format(lotEnCompact))
}

@Serializable
internal data class Draft(
    val key: String,
    val symbol: String,
    val cost: String = "",
    val shares: String = "",
    val date: String? = null,
)

private data class LotLine(val lot: Lot, val summary: Position?) {
    val key get() = if (summary == null) "lot-${lot.id}" else "group-${lot.symbol}"
}

internal sealed interface TableRow {
    data class LotRow(val lot: Lot) : TableRow
    data class DraftRow(val draft: Draft) : TableRow
    data object Entry : TableRow
}

@Serializable
internal data class EntryState(
    val cost: String = "",
    val shares: String = "",
    val date: String? = null,
)

@Serializable
internal data class LotTableState(
    val drafts: List<Draft> = emptyList(),
    val entry: EntryState = EntryState(),
) {
    /** Persisted lots in stored order, then drafts in creation order, then exactly one Entry. */
    fun rows(lots: List<Lot>): List<TableRow> =
        lots.map(TableRow::LotRow) + drafts.map(TableRow::DraftRow) + TableRow.Entry

    /** Magnifier pick: the entry row becomes a draft carrying anything already typed; a fresh entry row follows. */
    fun pick(symbol: String, key: String): LotTableState =
        copy(drafts = drafts + Draft(key, symbol, entry.cost, entry.shares, entry.date), entry = EntryState())

    fun edit(key: String, change: (Draft) -> Draft) =
        copy(drafts = drafts.map { if (it.key == key) change(it) else it })

    fun discard(key: String) =
        copy(drafts = drafts.filterNot { it.key == key })

    /** Returns the lot to persist (or null if not yet valid) and the state without that draft. */
    fun commit(key: String, today: (String) -> LocalDate, newId: () -> String): Pair<Lot?, LotTableState> {
        val d = drafts.firstOrNull { it.key == key } ?: return null to this
        if (!validCost(d.cost) || !validShares(d.shares)) return null to this
        val cost = parseDecimalInput(d.cost) ?: return null to this
        val shares = parseDecimalInput(d.shares) ?: return null to this
        val tradeToday = today(d.symbol)
        val date = if (d.date != null) {
            val parsed = parseIsoDate(d.date)
            if (!validDate(parsed, tradeToday)) return null to this
            requireNotNull(parsed).toString()
        } else {
            tradeToday.toString()
        }
        return Lot(newId(), d.symbol, shares, cost, date, shares * cost) to discard(key)
    }
}

internal fun lotOrdinals(lots: List<Lot>): Map<String, Pair<Int, Int>> {
    val totals = lots.groupingBy(Lot::symbol).eachCount()
    val seen = mutableMapOf<String, Int>()
    return lots.associate { lot ->
        val ordinal = (seen[lot.symbol] ?: 0) + 1
        seen[lot.symbol] = ordinal
        lot.id to (ordinal to totals.getValue(lot.symbol))
    }
}

private val tableStateJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

internal val LotTableStateSaver: Saver<LotTableState, String> = Saver(
    save = { tableStateJson.encodeToString(it) },
    restore = {
        try {
            tableStateJson.decodeFromString<LotTableState>(it)
        } catch (_: IllegalArgumentException) {
            LotTableState()
        }
    },
)

private sealed interface DateTarget {
    data class ForLot(val lot: Lot) : DateTarget
    data class ForDraft(val draft: Draft) : DateTarget
    data object ForEntry : DateTarget
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun LotTable(
    app: MarketApplication,
    state: MarketState,
    estimate: TaxEstimate?,
    importedId: String?,
    fixedSymbol: String? = null,
    onDraftCountChange: (Int) -> Unit = {},
    dismissDraftsSignal: Int = 0,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val p = LocalPalette.current
    val locale = LocalAppLocale.current
    val chinese = locale.language == "zh"
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val clock = displayClock()
    val snack = remember { SnackbarHostState() }

    val lots = remember(state.lots, fixedSymbol) {
        if (fixedSymbol == null) state.lots else state.lots.filter { it.symbol == fixedSymbol }
    }
    var tableState by rememberSaveable(fixedSymbol, stateSaver = LotTableStateSaver) { mutableStateOf(LotTableState()) }
    var picking by rememberSaveable(fixedSymbol) { mutableStateOf(false) }
    var dateTarget by remember { mutableStateOf<DateTarget?>(null) }
    var splitDialogLot by remember { mutableStateOf<Lot?>(null) }

    // Draft count callback so parent PortfolioScreen knows whether back/close needs confirmation.
    LaunchedEffect(tableState.drafts.size) { onDraftCountChange(tableState.drafts.size) }
    LaunchedEffect(dismissDraftsSignal) {
        if (dismissDraftsSignal > 0) tableState = tableState.copy(drafts = emptyList())
    }

    // Track in-progress edits for committed lots keyed by lot id so scrolling never loses typing.
    val costEdits = remember { mutableStateMapOf<String, String>() }
    val sharesEdits = remember { mutableStateMapOf<String, String>() }
    val latestStateLots by rememberUpdatedState(lots)
    DisposableEffect(Unit) {
        onDispose {
            val snapshotLots = latestStateLots.associateBy(Lot::id)
            val pendingCost = costEdits.toMap()
            val pendingShares = sharesEdits.toMap()
            if (pendingCost.isNotEmpty() || pendingShares.isNotEmpty()) {
                app.scope.launch {
                    val currentState = app.store.state.first()
                    val ids = (pendingCost.keys + pendingShares.keys)
                    for (id in ids) {
                        val lot = snapshotLots[id] ?: continue
                        val newCost = pendingCost[id]?.takeIf(::validCost)?.let(::parseDecimalInput)
                        val newShares = pendingShares[id]?.takeIf(::validShares)?.let(::parseDecimalInput)
                        if ((newCost != null && newCost != lot.unitCost) || (newShares != null && newShares != lot.shares)) {
                            val basis = splitTradeDate(currentState, lot.symbol, app.clock)
                            app.store.updateLot(id) { cur ->
                                val c = newCost ?: cur.unitCost
                                val s = newShares ?: cur.shares
                                cur.entered(s, c, basis)
                            }
                        }
                    }
                }
            }
        }
    }

    // Focus requesters for auto-focusing newly picked draft rows and returning focus to search on cancel.
    val entrySearchFocus = remember { FocusRequester() }
    val draftFocusRequesters = remember { mutableMapOf<String, Pair<FocusRequester, FocusRequester>>() }
    var pendingDraftFocus by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var returnFocusToSearch by remember { mutableStateOf(false) }

    val list = rememberLazyListState()
    var flat by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(listOf<String>()) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    val grouped = fixedSymbol == null && !flat
    val groups = remember(lots) { lots.groupBy(Lot::symbol) }
    val lines = remember(groups,expanded,grouped,lots) {
        if (!grouped) lots.map { LotLine(it,null) }
        else buildList {
            for ((symbol, group) in groups) {
                add(LotLine(group.first(),group.mergedPosition()))
                if (symbol in expanded) group.forEach { add(LotLine(it,null)) }
            }
        }
    }
    val imported = remember(importedId,lots) { lots.find { it.id == importedId }?.symbol }
    LaunchedEffect(importedId, imported) {
        if (imported != null) {
            flat = false
            expanded = listOf(imported)
            list.scrollToItem(2 + groups.keys.indexOf(imported))
        }
    }
    var focusedItemKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(focusedItemKey) {
        val key = focusedItemKey ?: return@LaunchedEffect
        val info = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
        val index = info?.index ?: run {
            val keys = lines.map { it.key } + tableState.drafts.map { "draft-${it.key}" } + "entry"
            keys.indexOf(key).let { if (it < 0) -1 else it + 2 }
        }
        if (index >= 0) {
            val vh = list.layoutInfo.viewportSize.height
            list.animateScrollToItem(index, scrollOffset = -(vh / 3))
        }
    }

    LaunchedEffect(pendingDraftFocus, tableState.drafts) {
        val (key, focusCost) = pendingDraftFocus ?: return@LaunchedEffect
        val pair = draftFocusRequesters[key] ?: return@LaunchedEffect
        focusedItemKey = "draft-$key"
        withFrameNanos { }
        runCatching { (if (focusCost) pair.first else pair.second).requestFocus() }
        pendingDraftFocus = null
    }

    LaunchedEffect(returnFocusToSearch, picking) {
        if (returnFocusToSearch && !picking) {
            withFrameNanos { }
            runCatching { entrySearchFocus.requestFocus() }
            returnFocusToSearch = false
        }
    }

    val tickersBySymbol = remember(state.tickers) { state.tickers.associateBy(Ticker::symbol) }
    val ordinals = remember(lots) { lotOrdinals(lots) }

    fun tradeDate(symbol: String?): LocalDate {
        if (symbol == null) return LocalDate.now(clock.withZone(eastern))
        val ticker = tickersBySymbol[symbol] ?: Ticker(symbol, "")
        val info = state.snapshot.quotes[symbol]?.venue ?: VenueInfo()
        return marketSchedule(ticker, info, clock)?.tradeDate
            ?: resolveVenue(ticker, info).tradeDate(clock.instant())
    }

    fun commitLotCost(lot: Lot) {
        val raw = costEdits[lot.id] ?: return
        if (!validCost(raw)) return
        val v = parseDecimalInput(raw) ?: return
        costEdits.remove(lot.id)
        if (v != lot.unitCost) {
            val basis = splitTradeDate(state, lot.symbol, app.clock)
            scope.launch {
                app.store.updateLot(lot.id) { it.entered(it.shares, v, basis) }
            }
        }
    }

    fun commitLotShares(lot: Lot) {
        val raw = sharesEdits[lot.id] ?: return
        if (!validShares(raw)) return
        val v = parseDecimalInput(raw) ?: return
        sharesEdits.remove(lot.id)
        if (v != lot.shares) {
            val basis = splitTradeDate(state, lot.symbol, app.clock)
            scope.launch {
                app.store.updateLot(lot.id) { it.entered(v, it.unitCost, basis) }
            }
        }
    }

    fun tryCommitDraft(key: String) {
        val (lot, next) = tableState.commit(key, ::tradeDate) { UUID.randomUUID().toString() }
        if (lot != null) {
            val basis = splitTradeDate(state, lot.symbol, app.clock)
            val stamped = lot.copy(basisDate = basis.toString(), accountId = state.accounts.selected)
            tableState = next
            draftFocusRequesters.remove(key)
            scope.launch {
                app.store.addLot(stamped)
            }
        }
    }

    fun tryCommitFixedEntry() {
        val sym = fixedSymbol ?: return
        val e = tableState.entry
        if (!validCost(e.cost) || !validShares(e.shares)) return
        val cost = parseDecimalInput(e.cost) ?: return
        val shares = parseDecimalInput(e.shares) ?: return
        val today = tradeDate(sym)
        val date = if (e.date != null) {
            val parsed = parseIsoDate(e.date)
            if (!validDate(parsed, today)) return
            requireNotNull(parsed).toString()
        } else today.toString()
        val basis = splitTradeDate(state, sym, app.clock)
        val lot = Lot(UUID.randomUUID().toString(), sym, shares, cost, date, shares * cost, basisDate = basis.toString(), accountId = state.accounts.selected)
        tableState = tableState.copy(entry = EntryState())
        scope.launch {
            app.store.addLot(lot)
        }
    }

    fun deleteCommittedLot(lot: Lot) {
        costEdits.remove(lot.id)
        sharesEdits.remove(lot.id)
        scope.launch {
            val removed = app.store.deleteLot(lot.id) ?: return@launch
            snack.currentSnackbarData?.dismiss()
            val result = snack.showSnackbar(
                ctx.getString(R.string.lot_deleted_snack, lot.symbol),
                ctx.getString(R.string.action_undo),
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                app.store.restoreLot(removed.first, removed.second)
            }
        }
    }

    fun moveCommittedLot(lot: Lot, toIndex: Int) {
        scope.launch {
            app.store.moveLot(lot.id, toIndex)
            view.announceForAccessibility(ctx.getString(R.string.lot_a11y_moved, toIndex + 1))
        }
    }

    // Drag-to-reorder state (global view only, fixedSymbol == null)
    val canReorder = fixedSymbol == null && flat
    var picked by remember(lots) { mutableStateOf<Lot?>(null) }
    var destination by remember(lots) { mutableIntStateOf(0) }
    var finger by remember { mutableFloatStateOf(0f) }
    var grab by remember { mutableFloatStateOf(0f) }
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val handleBounds = remember { mutableStateMapOf<String, Rect>() }

    val displayLots = remember(lots, picked, destination) {
        val from = lots.indexOfFirst { it.id == picked?.id }
        if (from < 0) lots else lots.toMutableList().apply { add(destination.coerceIn(0, lastIndex), removeAt(from)) }
    }
    // Pointer input outlives recomposition. Use the current visual order on every move.
    val rowIndices by rememberUpdatedState(remember(displayLots) {
        displayLots.indices.associateBy { "lot-${displayLots[it].id}" }
    })
    val edgePx = with(density) { 56.dp.toPx() }
    val approxRowHeightPx = with(density) { 48.dp.toPx() }

    fun updateDragTarget() {
        val center = finger - grab + approxRowHeightPx / 2f
        var distance = Float.POSITIVE_INFINITY
        var nextDest = destination
        for (item in list.layoutInfo.visibleItemsInfo) {
            val index = rowIndices[item.key] ?: continue
            val delta = abs(center - (item.offset + item.size / 2f))
            if (delta < distance) {
                nextDest = index
                distance = delta
            }
        }
        if (nextDest != destination) {
            destination = nextDest
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(picked) {
        if (picked != null) while (true) {
            withFrameMillis { }
            val bottom = list.layoutInfo.viewportEndOffset
            val speed = when {
                finger < edgePx -> -((edgePx - finger) / edgePx).coerceIn(0f, 1f)
                finger > bottom - edgePx -> ((finger - bottom + edgePx) / edgePx).coerceIn(0f, 1f)
                else -> 0f
            }
            if (speed != 0f && list.scrollBy(speed * approxRowHeightPx / 6f) != 0f) updateDragTarget()
        }
    }

    val latestLots by rememberUpdatedState(lots)
    val dragModifier = if (!canReorder) Modifier else Modifier.pointerInput(list) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val currentLots = latestLots
            val visibleKeys = list.layoutInfo.visibleItemsInfo.map { it.key }.toSet()
            val hitLot = currentLots.firstOrNull { lot ->
                "lot-${lot.id}" in visibleKeys && handleBounds[lot.id]?.contains(down.position) == true
            } ?: return@awaitEachGesture
            val from = currentLots.indexOfFirst { it.id == hitLot.id }
            if (from < 0) return@awaitEachGesture
            val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "lot-${hitLot.id}" }
                ?: return@awaitEachGesture
            down.consume()
            grab = down.position.y - item.offset
            finger = down.position.y
            destination = from
            picked = hitLot
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            try {
                var dropped = false
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    finger = change.position.y
                    change.consume()
                    updateDragTarget()
                    if (!change.pressed) {
                        dropped = true
                        break
                    }
                }
                if (dropped && destination != from) {
                    moveCommittedLot(hitLot, destination)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            } finally {
                picked = null
            }
        }
    }

    // Keep the editor state and scroll anchor mounted, but compose no private cells.
    if (LocalPositionsHidden.current) {
        MaskedLots()
        return
    }

    detail?.let { symbol ->
        SymbolLotsSheet(app,state,tickersBySymbol[symbol] ?: Ticker(symbol,""),allowImport=true) { detail=null }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val compact = maxWidth < 480.dp
        val inset = if (compact) 8.dp else 16.dp
        val symbolW = if (!compact) 112.dp else if (grouped) 80.dp else 64.dp
        val dateW = if (compact) 72.dp else 144.dp
        val btnW = if (compact) 40.dp else 48.dp
        val cellPad = if (compact) 6.dp else 8.dp
        val costWeight = if (compact) 0.55f else 1f
        val sharesWeight = if (compact) 0.45f else 1f
        val tableWidthMod = if (compact) Modifier.fillMaxWidth() else Modifier.widthIn(max = 720.dp).fillMaxWidth()

        val symbolCount = remember(lots) { lots.map(Lot::symbol).distinct().size }
        val todayLabel = ctx.getString(R.string.lot_date_today)
        val watchedSymbols = tickersBySymbol.keys

        Box(
            Modifier
                .fillMaxSize()
                .imePadding()
                .clipToBounds()
                .then(if (picking) Modifier.clearAndSetSemantics {} else Modifier)
                .onGloballyPositioned { containerCoords = it }
                .then(dragModifier),
        ) {
            LazyColumn(
                state = list,
                modifier = tableWidthMod.fillMaxHeight(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                item(key = "section") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = inset, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Label(
                            if (fixedSymbol == null) ctx.getString(R.string.positions_section_lots, lots.size, symbolCount)
                            else ctx.resources.getQuantityString(R.plurals.csv_count, lots.size, lots.size),
                            12, p.secondary, Modifier.weight(1f), FontWeight.SemiBold,
                        )
                        if (fixedSymbol == null) TextButton(onClick = {
                            focusManager.clearFocus()
                            flat = !flat
                        },modifier=Modifier.testTag("lotViewMode")) {
                            Text(ctx.getString(if (flat) R.string.csv_by_symbol else R.string.csv_all))
                        }
                    }
                }

                stickyHeader(key = "header") {
                    Column(Modifier.fillMaxWidth().background(Color(p.canvas))) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .padding(horizontal = inset),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (fixedSymbol == null) Box(
                                Modifier.width(symbolW).padding(horizontal = cellPad).testTag("lotHeader_symbol"),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Label(ctx.getString(R.string.lot_col_symbol), 11, p.secondary, weight = FontWeight.SemiBold)
                            }
                            Box(
                                Modifier.weight(costWeight).padding(horizontal = cellPad).testTag("lotHeader_cost"),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Label(ctx.getString(R.string.lot_col_cost), 11, p.secondary, weight = FontWeight.SemiBold)
                            }
                            Box(
                                Modifier.weight(sharesWeight).padding(horizontal = cellPad).testTag("lotHeader_shares"),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Label(ctx.getString(R.string.lot_col_shares), 11, p.secondary, weight = FontWeight.SemiBold)
                            }
                            Box(
                                Modifier.width(dateW).padding(horizontal = cellPad).testTag("lotHeader_date"),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Label(ctx.getString(if(grouped) R.string.csv_lots_date else R.string.lot_col_date), 11, p.secondary, weight = FontWeight.SemiBold)
                            }
                            if (canReorder) Spacer(Modifier.width(btnW))
                            Spacer(Modifier.width(btnW))
                        }
                        Rule()
                    }
                }

                val visibleLines = if (picked == null) lines else displayLots.map { LotLine(it,null) }
                itemsIndexed(visibleLines, key = { _, line -> line.key }) { index, line ->
                    val lot = line.lot
                    val symbol = lot.symbol
                    if (line.summary != null) {
                        val open = symbol in expanded
                        val position = line.summary
                        Row(Modifier.fillMaxWidth().background(Color(p.canvas))
                            .padding(horizontal=inset).heightIn(min=54.dp),verticalAlignment=Alignment.CenterVertically) {
                            Row(Modifier.weight(1f).testTag("lotGroup_$symbol").clickable {
                                focusManager.clearFocus()
                                detail = symbol
                            }.heightIn(min=54.dp),verticalAlignment=Alignment.CenterVertically) {
                                Box(Modifier.width(symbolW).padding(start=cellPad)) {
                                    ExpandableSymbol(symbol,open,"expand_$symbol") {
                                        focusManager.clearFocus()
                                        expanded = if (open) expanded - symbol else expanded + symbol
                                    }
                                }
                                Box(Modifier.weight(costWeight).padding(horizontal=cellPad),contentAlignment=Alignment.CenterEnd) {
                                    Label(formatLotCost(java.math.BigDecimal.valueOf(position.avgCost)
                                        .setScale(4,java.math.RoundingMode.HALF_UP).toDouble()),14,p.text,weight=FontWeight.SemiBold,lines=2)
                                }
                                Box(Modifier.weight(sharesWeight).padding(horizontal=cellPad),contentAlignment=Alignment.CenterEnd) {
                                    Label(decimal(groups.getValue(symbol).sumOf { BigDecimal.valueOf(it.shares) }.toDouble()),14,p.text,weight=FontWeight.SemiBold,lines=2)
                                }
                                Box(Modifier.width(dateW).padding(horizontal=cellPad),contentAlignment=Alignment.CenterEnd) {
                                    val count = groups.getValue(symbol).size
                                    Label(ctx.resources.getQuantityString(R.plurals.csv_count,count,count),12,p.secondary)
                                }
                            }
                            Spacer(Modifier.width(btnW))
                        }
                        Rule()
                        return@itemsIndexed
                    }
                    val (lotOrdinal, lotTotal) = ordinals.getValue(lot.id)
                    val trade = tradeDate(lot.symbol)
                    val parsedDate = parseIsoDate(lot.date)
                    val currency = state.snapshot.quotes[lot.symbol]?.currency.orEmpty()
                    val unwatched = lot.symbol !in watchedSymbols
                    val costText = costEdits[lot.id] ?: formatLotCost(lot.unitCost)
                    val sharesText = sharesEdits[lot.id] ?: decimal(lot.shares)
                    val costErr = if (costText.isNotEmpty() && !validCost(costText)) ctx.getString(R.string.pos_err_avg_cost) else null
                    val sharesErr = if (sharesText.isNotEmpty() && !validShares(sharesText)) ctx.getString(R.string.pos_err_shares) else null
                    val rowError = costErr ?: sharesErr

                    val spokenDate = parsedDate?.let { openDateSpoken(it, chinese) } ?: lot.date
                    val rowA11y = ctx.getString(
                        R.string.lot_row_a11y,
                        lot.symbol, lotOrdinal, lotTotal,
                        formatLotCost(lot.unitCost), decimal(lot.shares), spokenDate,
                    )
                    val customRowActions = buildList {
                        if (canReorder) {
                            if (index > 0) {
                                add(CustomAccessibilityAction(ctx.getString(R.string.a11y_move_up)) { moveCommittedLot(lot, index - 1); true })
                                add(CustomAccessibilityAction(ctx.getString(R.string.a11y_move_to_top)) { moveCommittedLot(lot, 0); true })
                            }
                            if (index < lots.lastIndex) {
                                add(CustomAccessibilityAction(ctx.getString(R.string.a11y_move_down)) { moveCommittedLot(lot, index + 1); true })
                            }
                        }
                        add(CustomAccessibilityAction(ctx.getString(R.string.lot_a11y_delete, lot.symbol, lotOrdinal)) {
                            deleteCommittedLot(lot); true
                        })
                        if (lot.history.isNotEmpty()) {
                            add(CustomAccessibilityAction(ctx.getString(R.string.lot_split_history)) {
                                splitDialogLot = lot; true
                            })
                        }
                        if (unwatched) {
                            add(CustomAccessibilityAction(ctx.getString(R.string.positions_watch)) {
                                val ticker = defaults.find { it.symbol == lot.symbol } ?: Ticker(lot.symbol, "")
                                app.addOrRestore(ticker, Int.MAX_VALUE, state.snapshot.quotes[lot.symbol], false)
                                true
                            })
                        }
                    }

                    Column(
                        Modifier
                            .fillMaxWidth()
                            .animateItem(fadeInSpec = tween(150), fadeOutSpec = tween(150), placementSpec = tween(180))
                            .alpha(if (picked?.id == lot.id) 0f else 1f)
                            .then(if (grouped) Modifier.background(Color(p.lotBackground)) else Modifier)
                            .testTag("lotRow_${lot.id}")
                            .semantics(mergeDescendants = false) {
                                contentDescription = rowA11y
                                customActions = customRowActions
                            },
                    ) {
                        LotRowContent(
                            symbol = lot.symbol.takeIf { canReorder },
                            currency = currency,
                            unwatched = unwatched,
                            onWatch = {
                                val ticker = defaults.find { it.symbol == lot.symbol } ?: Ticker(lot.symbol, "")
                                app.addOrRestore(ticker, Int.MAX_VALUE, state.snapshot.quotes[lot.symbol], false)
                            },
                            costValue = costText,
                            onCostChange = { costEdits[lot.id] = it },
                            onCostCommit = { commitLotCost(lot) },
                            costError = costErr,
                            costLabel = ctx.getString(R.string.lot_cell_cost_a11y, lot.symbol, lotOrdinal),
                            costTag = "lotCost_${lot.id}",
                            sharesValue = sharesText,
                            onSharesChange = { sharesEdits[lot.id] = it },
                            onSharesCommit = { commitLotShares(lot) },
                            sharesError = sharesErr,
                            sharesLabel = ctx.getString(R.string.lot_cell_shares_a11y, lot.symbol, lotOrdinal),
                            sharesTag = "lotShares_${lot.id}",
                            sharesImeAction = if (index == visibleLines.lastIndex && tableState.drafts.isEmpty()) ImeAction.Done else ImeAction.Next,
                            dateTexts = lotDateTexts(parsedDate, trade, chinese, compact, todayLabel),
                            dateColor = if (grouped) p.lotCaption else p.secondary,
                            dateLabel = ctx.getString(R.string.lot_cell_date_a11y, lot.symbol, lotOrdinal) + ", " + spokenDate,
                            dateTag = "lotDate_${lot.id}",
                            hasSplit = lot.history.isNotEmpty(),
                            onDateClick = { dateTarget = DateTarget.ForLot(lot) },
                            onDateLongClick = if (lot.history.isNotEmpty()) ({ splitDialogLot = lot }) else null,
                            symbolTag = "lotSymbol_${lot.id}",
                            lotNumber = if (grouped) lotOrdinal else null,
                            showHandle = canReorder,
                            handleEnabled = true,
                            handleTag = "lotHandle_${lot.id}",
                            handleLabel = ctx.getString(R.string.lot_a11y_reorder, lot.symbol, lotOrdinal),
                            onHandlePositioned = { coords ->
                                val parent = containerCoords
                                if (parent != null && parent.isAttached && coords.isAttached) {
                                    handleBounds[lot.id] = parent.localBoundingBoxOf(coords, clipBounds = false)
                                }
                            },
                            deleteTag = "lotDelete_${lot.id}",
                            deleteLabel = ctx.getString(R.string.lot_a11y_delete, lot.symbol, lotOrdinal),
                            onDelete = { deleteCommittedLot(lot) },
                            isDraft = false,
                            lifted = false,
                            compact = compact,
                            inset = inset,
                            symbolW = symbolW,
                            dateW = dateW,
                            btnW = btnW,
                            cellPad = cellPad,
                            costWeight = costWeight,
                            sharesWeight = sharesWeight,
                            onFocusKey = { focusedItemKey = "lot-${lot.id}" },
                            onDone = { focusManager.clearFocus() },
                        )
                        if (grouped && state.accounts.active.type == AccountType.Taxable) {
                            val term = when (lot.longTerm(trade)) {
                                true -> R.string.tax_long
                                false -> R.string.tax_short
                                null -> R.string.tax_unknown_date
                            }
                            val tax = estimate?.shares?.get(lot.id)?.total
                            Label(ctx.getString(term)+"  ·  "+ctx.getString(R.string.tax_estimated)+" "+money(tax,"USD"),
                                12,p.lotCaption,Modifier.padding(start=inset+cellPad+4.dp,end=inset,bottom=8.dp),lines=2)
                        }
                        if (rowError != null) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = inset + cellPad, end = inset + cellPad, bottom = 4.dp)
                                    .semantics { error(rowError) },
                            ) {
                                Text(rowError, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, lineHeight = 16.sp)
                            }
                        }
                        HoldingRule(grouped)
                    }
                }

                itemsIndexed(tableState.drafts, key = { _, draft -> "draft-${draft.key}" }) { _, draft ->
                    val requesters = draftFocusRequesters.getOrPut(draft.key) { FocusRequester() to FocusRequester() }
                    val trade = tradeDate(draft.symbol)
                    val parsedDate = draft.date?.let(::parseIsoDate)
                    val currency = state.snapshot.quotes[draft.symbol]?.currency.orEmpty()
                    val costErr = if (draft.cost.isNotEmpty() && !validCost(draft.cost)) ctx.getString(R.string.pos_err_avg_cost) else null
                    val sharesErr = if (draft.shares.isNotEmpty() && !validShares(draft.shares)) ctx.getString(R.string.pos_err_shares) else null
                    val rowError = costErr ?: sharesErr
                    val draftA11y = ctx.getString(R.string.lot_draft_a11y, draft.symbol)
                    val dateColor = if (draft.date == null) p.market(null, false).stroke else p.secondary

                    Column(
                        Modifier
                            .fillMaxWidth()
                            .animateItem(fadeInSpec = tween(150), fadeOutSpec = tween(150), placementSpec = tween(180))
                            .testTag("lotDraft_${draft.key}")
                            .semantics(mergeDescendants = false) {
                                contentDescription = draftA11y
                            },
                    ) {
                        LotRowContent(
                            symbol = draft.symbol,
                            currency = currency,
                            unwatched = draft.symbol !in watchedSymbols,
                            onWatch = null,
                            costValue = draft.cost,
                            costPlaceholder = ctx.getString(R.string.lot_col_cost),
                            onCostChange = { v -> tableState = tableState.edit(draft.key) { it.copy(cost = v) } },
                            onCostCommit = { tryCommitDraft(draft.key) },
                            costError = costErr,
                            costLabel = ctx.getString(R.string.lot_col_cost) + ", " + draft.symbol,
                            costTag = "lotDraftCost_${draft.key}",
                            costFocusRequester = requesters.first,
                            sharesValue = draft.shares,
                            sharesPlaceholder = ctx.getString(R.string.lot_col_shares),
                            onSharesChange = { v -> tableState = tableState.edit(draft.key) { it.copy(shares = v) } },
                            onSharesCommit = { tryCommitDraft(draft.key) },
                            sharesError = sharesErr,
                            sharesLabel = ctx.getString(R.string.lot_col_shares) + ", " + draft.symbol,
                            sharesTag = "lotDraftShares_${draft.key}",
                            sharesFocusRequester = requesters.second,
                            sharesImeAction = ImeAction.Done,
                            dateTexts = lotDateTexts(parsedDate, trade, chinese, compact, todayLabel),
                            dateColor = dateColor,
                            dateLabel = if (parsedDate == null) ctx.getString(R.string.lot_entry_date_a11y) else openDateSpoken(parsedDate, chinese),
                            dateTag = "lotDraftDate_${draft.key}",
                            hasSplit = false,
                            onDateClick = { dateTarget = DateTarget.ForDraft(draft) },
                            onDateLongClick = if (draft.date != null) ({
                                tableState = tableState.edit(draft.key) { it.copy(date = null) }
                            }) else null,
                            symbolTag = "lotDraftSymbol_${draft.key}",
                            lotNumber = null,
                            showHandle = canReorder,
                            handleEnabled = false,
                            handleTag = "lotDraftHandle_${draft.key}",
                            handleLabel = ctx.getString(R.string.lot_a11y_reorder_draft),
                            onHandlePositioned = null,
                            deleteTag = "lotDraftDelete_${draft.key}",
                            deleteLabel = ctx.getString(R.string.action_delete) + " " + draft.symbol,
                            onDelete = {
                                draftFocusRequesters.remove(draft.key)
                                tableState = tableState.discard(draft.key)
                            },
                            isDraft = true,
                            lifted = false,
                            compact = compact,
                            inset = inset,
                            symbolW = symbolW,
                            dateW = dateW,
                            btnW = btnW,
                            cellPad = cellPad,
                            costWeight = costWeight,
                            sharesWeight = sharesWeight,
                            onFocusKey = { focusedItemKey = "draft-${draft.key}" },
                            onDone = {
                                tryCommitDraft(draft.key)
                                focusManager.clearFocus()
                            },
                        )
                        if (rowError != null) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = inset + cellPad, end = inset + cellPad, bottom = 4.dp)
                                    .semantics { error(rowError) },
                            ) {
                                Text(rowError, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, lineHeight = 16.sp)
                            }
                        }
                        Rule()
                    }
                }

                // Always-last empty entry row
                item(key = "entry") {
                    val e = tableState.entry
                    val trade = tradeDate(fixedSymbol)
                    val parsedDate = e.date?.let(::parseIsoDate)
                    val entryDateColor = if (e.date == null) p.market(null, false).stroke else p.secondary
                    val costErr = if (fixedSymbol != null && e.cost.isNotEmpty() && !validCost(e.cost)) ctx.getString(R.string.pos_err_avg_cost) else null
                    val sharesErr = if (fixedSymbol != null && e.shares.isNotEmpty() && !validShares(e.shares)) ctx.getString(R.string.pos_err_shares) else null
                    val entryErr = costErr ?: sharesErr

                    Column(
                        Modifier
                            .fillMaxWidth()
                            .animateItem(fadeInSpec = tween(150), placementSpec = tween(180))
                            .testTag("lotEntryRow"),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = inset),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (fixedSymbol == null) Box(
                                Modifier.width(symbolW),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                IconButton(
                                    onClick = { picking = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .focusRequester(entrySearchFocus)
                                        .testTag("lotEntrySearch")
                                        .semantics { contentDescription = ctx.getString(R.string.lot_search_placeholder) },
                                ) {
                                    Icon(Icons.Default.Search, null, Modifier.size(22.dp), tint = Color(p.accent))
                                }
                            }
                            InlineDecimalCell(
                                valueColor = p.text,
                                value = e.cost,
                                placeholder = ctx.getString(R.string.lot_col_cost),
                                onValueChange = { v -> tableState = tableState.copy(entry = tableState.entry.copy(cost = v)) },
                                onCommit = { if (fixedSymbol != null) tryCommitFixedEntry() },
                                imeAction = ImeAction.Next,
                                onDone = {
                                    if (fixedSymbol != null) tryCommitFixedEntry()
                                    focusManager.clearFocus()
                                },
                                hasError = costErr != null,
                                label = ctx.getString(R.string.lot_col_cost),
                                tag = "lotEntryCost",
                                cellPad = cellPad,
                                modifier = Modifier.weight(costWeight),
                                onFocused = { focusedItemKey = "entry" },
                            )
                            InlineDecimalCell(
                                valueColor = p.text,
                                value = e.shares,
                                placeholder = ctx.getString(R.string.lot_col_shares),
                                onValueChange = { v -> tableState = tableState.copy(entry = tableState.entry.copy(shares = v)) },
                                onCommit = { if (fixedSymbol != null) tryCommitFixedEntry() },
                                imeAction = ImeAction.Done,
                                onDone = {
                                    if (fixedSymbol != null) tryCommitFixedEntry()
                                    focusManager.clearFocus()
                                },
                                hasError = sharesErr != null,
                                label = ctx.getString(R.string.lot_col_shares),
                                tag = "lotEntryShares",
                                cellPad = cellPad,
                                modifier = Modifier.weight(sharesWeight),
                                onFocused = { focusedItemKey = "entry" },
                            )
                            Box(
                                Modifier
                                    .width(dateW)
                                    .heightIn(min = 48.dp)
                                    .testTag("lotEntryDate")
                                    .combinedClickable(
                                        onClick = { dateTarget = DateTarget.ForEntry },
                                        onLongClick = { tableState = tableState.copy(entry = tableState.entry.copy(date = null)) },
                                    )
                                    .semantics {
                                        contentDescription = ctx.getString(R.string.lot_entry_date_a11y)
                                        customActions = listOf(
                                            CustomAccessibilityAction(ctx.getString(R.string.lot_date_set_today)) {
                                                tableState = tableState.copy(entry = tableState.entry.copy(date = null))
                                                true
                                            },
                                        )
                                    }
                                    .padding(horizontal = cellPad),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                FitText(
                                    texts = lotDateTexts(parsedDate, trade, chinese, compact, todayLabel),
                                    base = 13f,
                                    weight = FontWeight.Medium,
                                    color = entryDateColor,
                                )
                            }
                            // Entry row never gets handle or delete buttons; keep empty spacers for alignment.
                            if (canReorder) Spacer(Modifier.width(btnW))
                            Spacer(Modifier.width(btnW))
                        }
                        if (entryErr != null) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = inset + cellPad, end = inset + cellPad, bottom = 4.dp)
                                    .semantics { error(entryErr) },
                            ) {
                                Text(entryErr, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, lineHeight = 16.sp)
                            }
                        }
                        Rule()
                    }
                }

                item(key = "footnote") {
                    Label(
                        ctx.getString(R.string.lot_footnote),
                        11, p.secondary,
                        Modifier.padding(horizontal = inset + cellPad, vertical = 10.dp),
                        lines = 4,
                    )
                }
            }

            // Lifted ghost overlay while dragging a lot row
            picked?.let { lot ->
                val trade = tradeDate(lot.symbol)
                val parsedDate = parseIsoDate(lot.date)
                val currency = state.snapshot.quotes[lot.symbol]?.currency.orEmpty()
                Box(
                    tableWidthMod
                        .offset { IntOffset(0, (finger - grab).roundToInt()) }
                        .padding(horizontal = 4.dp)
                        .shadow(8.dp, RoundedCornerShape(12.dp))
                        .background(Color(p.elevated), RoundedCornerShape(12.dp))
                        .clearAndSetSemantics {},
                ) {
                    LotRowContent(
                        symbol = lot.symbol,
                        currency = currency,
                        unwatched = lot.symbol !in watchedSymbols,
                        onWatch = null,
                        costValue = costEdits[lot.id] ?: formatLotCost(lot.unitCost),
                        onCostChange = {},
                        onCostCommit = {},
                        costError = null,
                        costLabel = "",
                        costTag = "",
                        sharesValue = sharesEdits[lot.id] ?: decimal(lot.shares),
                        onSharesChange = {},
                        onSharesCommit = {},
                        sharesError = null,
                        sharesLabel = "",
                        sharesTag = "",
                        sharesImeAction = ImeAction.Done,
                        dateTexts = lotDateTexts(parsedDate, trade, chinese, compact, todayLabel),
                        dateColor = p.secondary,
                        dateLabel = "",
                        dateTag = "",
                        hasSplit = lot.history.isNotEmpty(),
                        onDateClick = {},
                        onDateLongClick = null,
                        symbolTag = "",
                        lotNumber = null,
                        showHandle = canReorder,
                        handleEnabled = true,
                        handleTag = "",
                        handleLabel = "",
                        onHandlePositioned = null,
                        deleteTag = "",
                        deleteLabel = "",
                        onDelete = {},
                        isDraft = false,
                        lifted = true,
                        compact = compact,
                        inset = inset,
                        symbolW = symbolW,
                        dateW = dateW,
                        btnW = btnW,
                        cellPad = cellPad,
                        costWeight = costWeight,
                        sharesWeight = sharesWeight,
                        onFocusKey = {},
                        onDone = {},
                    )
                }
            }

            SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(16.dp)) { message ->
                Snackbar(
                    message,
                    modifier = Modifier.border(.5.dp, Color(if (p.dark) 0x1affffff else p.divider), RoundedCornerShape(12.dp)),
                    shape = RoundedCornerShape(12.dp),
                    containerColor = Color(if (p.dark) p.elevated else p.surface),
                    contentColor = Color(p.text),
                    actionColor = Color(p.accent),
                )
            }
        }

        // Full-size search pick overlay inside LotTable
        if (picking && fixedSymbol == null) {
            BackHandler {
                picking = false
                returnFocusToSearch = true
            }
            Box(Modifier.fillMaxSize().testTag("lotPickOverlay")) {
                SearchScreen(
                    app = app,
                    watchlist = state.tickers,
                    close = {
                        picking = false
                        returnFocusToSearch = true
                    },
                    detail = {},
                    view = {},
                    pick = { ticker ->
                        val key = UUID.randomUUID().toString()
                        val hadCost = tableState.entry.cost.isNotBlank()
                        tableState = tableState.pick(ticker.symbol, key)
                        picking = false
                        pendingDraftFocus = key to !hadCost
                    },
                )
            }
        }
    }

    // Material 3 DatePickerDialog
    dateTarget?.let { target ->
        val sym = when (target) {
            is DateTarget.ForLot -> target.lot.symbol
            is DateTarget.ForDraft -> target.draft.symbol
            DateTarget.ForEntry -> fixedSymbol
        }
        val current = when (target) {
            is DateTarget.ForLot -> parseIsoDate(target.lot.date)
            is DateTarget.ForDraft -> target.draft.date?.let(::parseIsoDate)
            DateTarget.ForEntry -> tableState.entry.date?.let(::parseIsoDate)
        }
        val trade = tradeDate(sym)
        val end = trade.toEpochDay() * 86_400_000L
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = (current ?: trade).toEpochDay() * 86_400_000L,
            yearRange = 1970..trade.year,
            initialDisplayMode = if (LocalConfiguration.current.screenHeightDp < 480) DisplayMode.Input else DisplayMode.Picker,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= end
                override fun isSelectableYear(year: Int) = year <= trade.year
            },
        )
        DatePickerDialog(
            properties = androidx.compose.ui.window.DialogProperties(securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn, usePlatformDefaultWidth = false),
            onDismissRequest = { dateTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        picker.selectedDateMillis?.let { millis ->
                            val pickedDate = LocalDate.ofEpochDay(millis / 86_400_000L)
                            if (validDate(pickedDate, trade)) {
                                val iso = pickedDate.toString()
                                when (target) {
                                    is DateTarget.ForLot -> {
                                        val basis = splitTradeDate(state, target.lot.symbol, app.clock)
                                        scope.launch {
                                            app.store.updateLot(target.lot.id) { it.redated(iso, basis) }
                                        }
                                    }
                                    is DateTarget.ForDraft -> {
                                        tableState = tableState.edit(target.draft.key) { it.copy(date = iso) }
                                        tryCommitDraft(target.draft.key)
                                    }
                                    DateTarget.ForEntry -> {
                                        tableState = tableState.copy(entry = tableState.entry.copy(date = iso))
                                        if (fixedSymbol != null) tryCommitFixedEntry()
                                    }
                                }
                            }
                        }
                        dateTarget = null
                    },
                    modifier = Modifier.testTag("lotDateConfirm"),
                ) { Text(ctx.getString(R.string.action_done)) }
            },
            dismissButton = {
                TextButton(onClick = { dateTarget = null }) { Text(ctx.getString(R.string.action_cancel)) }
            },
        ) {
            DatePicker(picker, showModeToggle = true)
        }
    }

    // Split history dialog on long-press of split-adjusted date cell
    splitDialogLot?.let { lot ->
        val currency = state.snapshot.quotes[lot.symbol]?.currency.orEmpty()
        AlertDialog(
            properties = androidx.compose.ui.window.DialogProperties(securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn),
            onDismissRequest = { splitDialogLot = null },
            title = { Text(ctx.getString(R.string.lot_split_history) + " · " + lot.symbol) },
            text = {
                CompositionLocalProvider(LocalContext provides ctx) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { SplitHistory(lot.asPosition(), currency) }
                }
            },
            confirmButton = {
                TextButton(onClick = { splitDialogLot = null }) { Text(ctx.getString(R.string.action_done)) }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LotRowContent(
    symbol: String?,
    currency: String,
    unwatched: Boolean,
    onWatch: (() -> Unit)?,
    costValue: String,
    costPlaceholder: String? = null,
    onCostChange: (String) -> Unit,
    onCostCommit: () -> Unit,
    costError: String?,
    costLabel: String,
    costTag: String,
    costFocusRequester: FocusRequester? = null,
    sharesValue: String,
    sharesPlaceholder: String? = null,
    onSharesChange: (String) -> Unit,
    onSharesCommit: () -> Unit,
    sharesError: String?,
    sharesLabel: String,
    sharesTag: String,
    sharesFocusRequester: FocusRequester? = null,
    sharesImeAction: ImeAction,
    dateTexts: List<String>,
    dateColor: Int,
    dateLabel: String,
    dateTag: String,
    hasSplit: Boolean,
    onDateClick: () -> Unit,
    onDateLongClick: (() -> Unit)?,
    symbolTag: String,
    lotNumber: Int?,
    showHandle: Boolean,
    handleEnabled: Boolean,
    handleTag: String,
    handleLabel: String,
    onHandlePositioned: ((LayoutCoordinates) -> Unit)?,
    deleteTag: String,
    deleteLabel: String,
    onDelete: () -> Unit,
    isDraft: Boolean,
    lifted: Boolean,
    compact: Boolean,
    inset: Dp,
    symbolW: Dp,
    dateW: Dp,
    btnW: Dp,
    cellPad: Dp,
    costWeight: Float,
    sharesWeight: Float,
    onFocusKey: () -> Unit,
    onDone: () -> Unit,
) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .drawBehind { if (isDraft) drawRect(Color(p.accent), size = Size(2.dp.toPx(), size.height)) }
            .padding(horizontal = inset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
            if (lotNumber != null) {
                Box(Modifier.width(symbolW).padding(start = cellPad + 4.dp, end = cellPad)) {
                    LotBadge(lotNumber)
                }
            } else if (symbol != null) {
                val symMod = Modifier
                    .width(symbolW)
                    .heightIn(min = 48.dp)
                    .then(if (symbolTag.isNotEmpty()) Modifier.testTag(symbolTag) else Modifier)
                    .then(
                        if (unwatched && onWatch != null) {
                            Modifier.combinedClickable(onClick = {}, onLongClick = onWatch)
                                .semantics {
                                    customActions = listOf(CustomAccessibilityAction(ctx.getString(R.string.positions_watch)) { onWatch(); true })
                                }
                        } else Modifier
                    )
                    .padding(horizontal = cellPad)
                Row(symMod, verticalAlignment = Alignment.CenterVertically) {
                    Label(symbol, 16, p.text, Modifier.weight(1f, fill = false), FontWeight.Bold)
                    if (currency.isNotBlank() && currency != "USD") {
                        Label(" $currency", 11, p.secondary)
                    }
                    if (unwatched) {
                        Spacer(Modifier.padding(start = 4.dp).size(4.dp).background(Color(p.secondary), CircleShape))
                    }
                }
            }

            // Cost cell
            InlineDecimalCell(
                valueColor = if (lotNumber != null) p.lotValue else p.text,
                value = costValue,
                placeholder = costPlaceholder,
                onValueChange = onCostChange,
                onCommit = onCostCommit,
                imeAction = ImeAction.Next,
                onDone = onDone,
                hasError = costError != null,
                label = costLabel,
                tag = costTag,
                cellPad = cellPad,
                focusRequester = costFocusRequester,
                readOnly = lifted,
                modifier = Modifier.weight(costWeight),
                onFocused = onFocusKey,
            )

            // Shares cell
            InlineDecimalCell(
                valueColor = if (lotNumber != null) p.lotValue else p.text,
                value = sharesValue,
                placeholder = sharesPlaceholder,
                onValueChange = onSharesChange,
                onCommit = onSharesCommit,
                imeAction = sharesImeAction,
                onDone = {
                    onSharesCommit()
                    onDone()
                },
                hasError = sharesError != null,
                label = sharesLabel,
                tag = sharesTag,
                cellPad = cellPad,
                focusRequester = sharesFocusRequester,
                readOnly = lifted,
                modifier = Modifier.weight(sharesWeight),
                onFocused = onFocusKey,
            )

            // Date cell
            val dateMod = Modifier
                .width(dateW)
                .heightIn(min = 48.dp)
                .then(if (dateTag.isNotEmpty()) Modifier.testTag(dateTag) else Modifier)
                .combinedClickable(onClick = onDateClick, onLongClick = onDateLongClick)
                .then(if (dateLabel.isNotEmpty()) Modifier.semantics { contentDescription = dateLabel } else Modifier)
                .padding(horizontal = cellPad)
            Row(dateMod, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                FitText(
                    texts = dateTexts,
                    base = 13f,
                    weight = FontWeight.Medium,
                    color = dateColor,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (hasSplit) {
                    Spacer(Modifier.padding(start = 3.dp).size(6.dp).background(Color(p.accent), CircleShape))
                }
            }

            // Drag handle
            if (showHandle) {
                val handleColor = if (lifted) p.text else p.secondary
                Column(
                    Modifier
                        .size(btnW, 48.dp)
                        .alpha(if (handleEnabled) 1f else 0.38f)
                        .then(if (handleTag.isNotEmpty()) Modifier.testTag(handleTag) else Modifier)
                        .then(if (onHandlePositioned != null && handleEnabled) Modifier.onGloballyPositioned(onHandlePositioned) else Modifier)
                        .then(if (handleLabel.isNotEmpty()) Modifier.semantics { contentDescription = handleLabel } else Modifier),
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    repeat(3) {
                        Spacer(Modifier.size(18.dp, 2.dp).background(Color(handleColor), CircleShape))
                    }
                }
            }

            // Delete button
            Box(
                Modifier
                    .size(btnW, 48.dp)
                    .then(if (deleteTag.isNotEmpty()) Modifier.testTag(deleteTag) else Modifier)
                    .clickable(onClick = onDelete)
                    .then(if (deleteLabel.isNotEmpty()) Modifier.semantics { contentDescription = deleteLabel } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(if (compact) 20.dp else 22.dp),
                    tint = Color(p.secondary),
                )
            }
        }
}

@Composable
private fun InlineDecimalCell(
    valueColor: Int,
    value: String,
    placeholder: String?,
    onValueChange: (String) -> Unit,
    onCommit: () -> Unit,
    imeAction: ImeAction,
    onDone: () -> Unit,
    hasError: Boolean,
    label: String,
    tag: String,
    cellPad: Dp,
    focusRequester: FocusRequester? = null,
    readOnly: Boolean = false,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
) {
    val p = LocalPalette.current
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var wasFocused by remember { mutableStateOf(false) }
    val underlineColor = when {
        hasError -> MaterialTheme.colorScheme.error
        focused -> Color(p.accent)
        else -> Color.Transparent
    }
    val textColor = when {
        hasError -> MaterialTheme.colorScheme.error
        focused -> Color(p.text)
        else -> Color(valueColor)
    }

    Box(
        modifier
            .heightIn(min = 48.dp)
            .padding(horizontal = cellPad),
        contentAlignment = Alignment.CenterEnd,
    ) {
        if (readOnly) {
            FitText(
                texts = listOf(value.ifEmpty { placeholder.orEmpty() }),
                base = 14f,
                weight = FontWeight.Medium,
                color = if (value.isEmpty()) p.market(null, false).stroke else p.text,
            )
        } else {
            val fieldMod = Modifier
                .fillMaxWidth()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .then(if (tag.isNotEmpty()) Modifier.testTag(tag) else Modifier)
                .then(if (label.isNotEmpty()) Modifier.semantics { contentDescription = label } else Modifier)
                .onFocusChanged { state ->
                    val now = state.isFocused
                    if (now && !focused) onFocused()
                    if (wasFocused && !now) onCommit()
                    wasFocused = now
                    focused = now
                }
            Column(Modifier.fillMaxWidth()) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = fieldMod,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = textColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                        textAlign = TextAlign.End,
                    ),
                    cursorBrush = SolidColor(Color(p.accent)),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = imeAction,
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = {
                            onCommit()
                            focusManager.moveFocus(FocusDirection.Next)
                        },
                        onDone = {
                            onCommit()
                            onDone()
                        },
                    ),
                    decorationBox = { inner ->
                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.CenterEnd) {
                            if (value.isEmpty() && placeholder != null) {
                                Text(
                                    placeholder,
                                    color = Color(p.market(null, false).stroke),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else if (!focused && value.isNotEmpty()) {
                                // Show auto-shrunk text when unfocused so long numbers never clip.
                                FitText(
                                    texts = listOf(value),
                                    base = 14f,
                                    weight = FontWeight.Medium,
                                    color = if (hasError) textColor.toArgb() else p.text,
                                )
                            }
                            Box(Modifier.alpha(if (focused || value.isEmpty()) 1f else 0f)) { inner() }
                        }
                    },
                )
                HorizontalDivider(thickness = 1.dp, color = underlineColor)
            }
        }
    }
}
