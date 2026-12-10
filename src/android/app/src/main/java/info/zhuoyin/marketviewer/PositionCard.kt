package info.zhuoyin.marketviewer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import android.view.WindowManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import java.time.*
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch

internal fun money(value: Double?, currency: String, signed: Boolean = false, digits: Int = 2): String {
    if (value == null) return "—"
    val symbol = when (currency) { "", "USD" -> "$"; "CAD" -> "CA$"; "HKD" -> "HK$"; "GBP" -> "£"; "EUR" -> "€"; else -> "$currency " }
    val sign = if (value < 0) "-" else if (signed && value > 0) "+" else ""
    return sign + symbol + String.format(Locale.ROOT,"%,.${digits}f",abs(value))
}

@Composable internal fun PositionCard(app: MarketApplication, ticker: Ticker, pos: Position?, quote: Quote?,
                                      market: MarketSchedule?, currency: String, invert: Boolean) {
    val ctx = LocalContext.current
    val locale = LocalAppLocale.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val today = market?.tradeDate ?: LocalDate.now(app.clock.withZone(eastern))
    var editing by rememberSaveable(ticker.symbol) { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    if (pos == null) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).height(44.dp).border(.5.dp,Color(p.divider),shape)
            .clickable { editing = true }.padding(horizontal = 14.dp),verticalAlignment = Alignment.CenterVertically) {
            Label("⊕",18,p.accent)
            Label(ctx.getString(R.string.pos_add_cta),14,p.accent,Modifier.weight(1f).padding(start = 8.dp),FontWeight.SemiBold)
            Label("›",18,p.secondary)
        }
    } else {
        val result = returns(pos,quote,market)
        val format = locale.dateFormat("MMM d, yyyy")
        Column(Modifier.fillMaxWidth().padding(top = 12.dp).background(Color(p.surface),shape)
            .border(.5.dp,Color(p.divider),shape).padding(14.dp),verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(ctx.getString(R.string.pos_section_title),11,p.secondary,Modifier.weight(1f),FontWeight.SemiBold)
                result.basisSession?.let { Label(ctx.getString(R.string.pos_basis_extended,it.title(ctx)),10,it.tint(p)) }
                Label(ctx.getString(R.string.pos_edit),13,p.accent,Modifier.clickable { editing = true }.padding(8.dp))
            }
            Label(ctx.getString(R.string.pos_metric_market_value),12,p.secondary)
            Label(money(result.value,currency),22,p.text,weight = FontWeight.Bold)
            Label(ctx.getString(R.string.pos_metric_shares_avg,decimal(pos.shares),money(pos.avgCost,currency,
                digits = if (pos.avgCost < 1 || pos.history.isNotEmpty()) 4 else 2)),13,p.secondary)
            HorizontalDivider(thickness = .5.dp,color = Color(p.divider))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(Triple(R.string.pos_metric_day_pnl,result.day,result.dayPercent),
                    Triple(R.string.pos_metric_unrealized_pnl,result.unrealized,result.unrealizedPercent)).forEach { (label,value,percent) ->
                    Column(Modifier.weight(1f)) {
                        Label(ctx.getString(label),12,p.secondary)
                        val color = if (value == null || value == 0.0) p.secondary else p.market(value,invert).stroke
                        Label(money(value,currency,true),15,color,weight = FontWeight.Bold)
                        Label(percent?.let { "(${formatChange(it,true)})" } ?: "—",12,color)
                    }
                }
            }
            Label(ctx.getString(R.string.pos_metric_cost_since,money(pos.totalCost,currency),LocalDate.parse(pos.entryDate).format(format)),12,p.secondary,lines = 2)
            if (result.sameDay) Label(ctx.getString(R.string.pos_basis_today_entry),12,p.secondary)
            val latest = pos.history.lastOrNull()
            if (latest != null && latest.event.id != pos.dismissed) {
                val event = latest.event
                val id = if (event.numerator > event.denominator) R.string.pos_split_forward else R.string.pos_split_reverse
                Column(Modifier.fillMaxWidth().background(Color(p.accent).copy(alpha = .1f),RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }.padding(10.dp)) {
                    Label(ctx.getString(id,decimal(event.numerator),decimal(event.denominator),LocalDate.parse(event.date).format(format)),12,p.text,lines = 3)
                    if (expanded) {
                        SplitHistory(pos,currency)
                        TextButton(onClick = { scope.launch { app.store.position(ticker.symbol) { it?.copy(dismissed = event.id) } } }) {
                            Text(ctx.getString(R.string.pos_split_dismiss))
                        }
                    }
                }
            }
        }
    }
    if (editing) PositionEditor(ticker,pos,today,currency,quote?.activePrint(market)?.price ?: quote?.price,{ editing = false }) { next ->
        scope.launch {
            app.store.position(ticker.symbol) { current ->
                // Preserve split history if the entry still matches the form that the user opened.
                if (current == pos) next else current
            }
            editing = false
            if (next != null) app.scope.launch { app.checkSplits() }
        }
    }
}

@Composable private fun SplitHistory(position: Position, currency: String) {
    val ctx = LocalContext.current
    val format = LocalAppLocale.current.dateFormat("MMM d, yyyy")
    Label(ctx.getString(R.string.pos_split_history_title),13,LocalPalette.current.text)
    for (item in position.history.asReversed()) Label(ctx.getString(R.string.pos_split_history_item,
        LocalDate.parse(item.event.date).format(format),decimal(item.event.numerator)+":"+decimal(item.event.denominator),
        decimal(item.beforeShares),money(item.beforeCost,currency),decimal(item.afterShares),money(item.afterCost,currency)),
        12,LocalPalette.current.secondary,lines = 3)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun PositionEditor(ticker: Ticker, pos: Position?, today: LocalDate, currency: String, price: Double?,
                                       close: () -> Unit, save: (Position?) -> Unit) {
    val ctx = LocalContext.current
    val locale = LocalAppLocale.current
    val p = LocalPalette.current
    var shares by rememberSaveable { mutableStateOf(pos?.shares?.let(::decimal).orEmpty()) }
    var cost by rememberSaveable { mutableStateOf(pos?.avgCost?.let(::decimal).orEmpty()) }
    var date by rememberSaveable { mutableStateOf(pos?.entryDate ?: today.toString()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    val qty = shares.toDoubleOrNull()?.takeIf { shares.matches(Regex("[0-9]*[.]?[0-9]*")) && shares.substringAfter('.',"").length <= 6 && it > 0 && it <= 1e9 }
    val avg = cost.toDoubleOrNull()?.takeIf { cost.matches(Regex("[0-9]*[.]?[0-9]*")) && (cost.substringAfter('.',"").length <= 4 || pos?.avgCost == it) && it in 0.0..1e7 }
    val config = LocalConfiguration.current
    val short = config.screenHeightDp < 480
    val header: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = 18.dp, vertical = if (short) 6.dp else 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(ctx.getString(if (pos == null) R.string.pos_sheet_add_title else R.string.pos_sheet_edit_title,ticker.symbol),if (short) 17 else 19,p.text,Modifier.weight(1f),FontWeight.Bold)
                TextButton(onClick = close) { Text("×") }
            }
            Label(ctx.getString(R.string.pos_current_price,money(price,currency)),12,p.secondary)
        }
    }
    val fields: @Composable () -> Unit = {
        val focus = LocalFocusManager.current
        Column(Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(if (short) 6.dp else 8.dp)) {
            OutlinedTextField(shares,{ shares = it },Modifier.fillMaxWidth().testTag("positionShares"),label = { Text(ctx.getString(R.string.pos_field_shares)) },
                placeholder = { Text(ctx.getString(R.string.pos_field_shares_hint)) },singleLine = true,keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next))
            if (shares.isNotEmpty() && qty == null) Label(ctx.getString(R.string.pos_err_shares),12,p.secondary)
            OutlinedTextField(cost,{ cost = it },Modifier.fillMaxWidth().testTag("positionCost"),label = { Text(ctx.getString(R.string.pos_field_avg_cost)) },
                placeholder = { Text(ctx.getString(R.string.pos_field_avg_cost_hint)) },singleLine = true,keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }))
            if (cost.isNotEmpty() && avg == null) Label(ctx.getString(R.string.pos_err_avg_cost),12,p.secondary)
            Row(Modifier.fillMaxWidth().background(Color(p.elevated),RoundedCornerShape(10.dp)).padding(10.dp)) {
                Label(ctx.getString(R.string.pos_field_total_cost),13,p.secondary,Modifier.weight(1f))
                Label(money(if (qty != null && avg != null) qty*avg else null,currency),15,p.text)
            }
            Label(ctx.getString(R.string.pos_field_entry_date),13,p.secondary)
            Row {
                TextButton(onClick = { picking = true }) { Text(LocalDate.parse(date).format(locale.dateFormat("MMM d, yyyy"))) }
                TextButton(onClick = { date = today.toString() }) { Text(ctx.getString(R.string.pos_field_entry_date_today)) }
            }
            Label(ctx.getString(R.string.pos_field_entry_date_helper),12,p.secondary,lines = 3)
            if (pos != null) {
                if (pos.history.isNotEmpty()) SplitHistory(pos,currency)
            }
        }
    }
    val footer: @Composable (Dp) -> Unit = { height ->
        HorizontalDivider(thickness = .5.dp, color = Color(p.divider))
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (pos != null) TextButton(onClick = { removing = true }, modifier = Modifier.height(height).testTag("positionRemove")) {
                Text(ctx.getString(R.string.pos_remove_short), color = MaterialTheme.colorScheme.error)
            }
            Button(onClick = {
                if (qty != null && avg != null) save(Position(qty,avg,date,
                    if (pos?.shares == qty && pos.avgCost == avg) pos.totalCost else qty * avg,
                    pos?.history.orEmpty(),pos?.dismissed))
            },enabled = qty != null && avg != null,modifier = Modifier.weight(1f).height(height).testTag("positionSave"), shape = RoundedCornerShape(12.dp)) { Text(ctx.getString(R.string.pos_save)) }
        }
    }
    val body: @Composable () -> Unit = {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val buttonHeight = if (maxHeight < 260.dp) 44.dp else 48.dp
            Column {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    header()
                    fields()
                }
                footer(buttonHeight)
            }
        }
    }
    if (config.screenWidthDp >= 600 && !short) {
        // A floating dialog can receive smaller IME insets than the full activity beneath it.
        val activityView = LocalView.current.rootView
        Dialog(onDismissRequest = close, properties = DialogProperties(
            usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            val dialogView = LocalView.current
            val window = (dialogView.parent as DialogWindowProvider).window
            var coveredPixels by remember { mutableIntStateOf(0) }
            DisposableEffect(activityView, dialogView) {
                // Floating and activity windows can have different origins and inset values.
                // Translate the activity keyboard edge into the dialog content coordinates.
                val point = IntArray(2)
                val listener = android.view.ViewTreeObserver.OnPreDrawListener {
                    val keyboard = androidx.core.view.ViewCompat.getRootWindowInsets(activityView)
                        ?.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime())?.bottom ?: 0
                    activityView.getLocationOnScreen(point)
                    val edge = point[1] + activityView.height - keyboard
                    dialogView.getLocationOnScreen(point)
                    coveredPixels = if (keyboard > 0) (point[1] + dialogView.height - edge).coerceAtLeast(0) else 0
                    true
                }
                activityView.viewTreeObserver.addOnPreDrawListener(listener)
                dialogView.viewTreeObserver.addOnPreDrawListener(listener)
                onDispose {
                    if (activityView.viewTreeObserver.isAlive) activityView.viewTreeObserver.removeOnPreDrawListener(listener)
                    if (dialogView.viewTreeObserver.isAlive) dialogView.viewTreeObserver.removeOnPreDrawListener(listener)
                }
            }
            SideEffect {
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                window.setGravity(android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL)
            }
            val ime = maxOf(coveredPixels, WindowInsets.ime.getBottom(LocalDensity.current))
            val safe = WindowInsets.safeDrawing.union(WindowInsets(bottom = ime))
            Box(Modifier.fillMaxSize().windowInsetsPadding(safe)
                .padding(horizontal = 24.dp, vertical = 16.dp).padding(bottom = if (ime > 0) 8.dp else 0.dp),
                contentAlignment = if (ime > 0) Alignment.TopCenter else Alignment.Center) {
                Spacer(Modifier.matchParentSize().clickable(interactionSource = null, indication = null, onClick = close))
                Surface(Modifier.widthIn(max = 440.dp).fillMaxWidth().heightIn(max = 640.dp),
                    shape = RoundedCornerShape(20.dp)) { body() }
            }
        }
    } else {
        ModalBottomSheet(onDismissRequest = close, sheetMaxWidth = 560.dp, dragHandle = if (short) null else { { BottomSheetDefaults.DragHandle() } },
            contentWindowInsets = { WindowInsets(0) }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Box(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) { body() }
        }
    }
    if (picking) {
        val end = today.toEpochDay()*86_400_000L
        val picker = rememberDatePickerState(initialSelectedDateMillis = LocalDate.parse(date).toEpochDay()*86_400_000L,
            selectableDates = object : SelectableDates { override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= end })
        DatePickerDialog(onDismissRequest = { picking = false },confirmButton = {
            TextButton(onClick = { picker.selectedDateMillis?.let { date = LocalDate.ofEpochDay(it/86_400_000L).toString() }; picking = false }) { Text(ctx.getString(R.string.action_done)) }
        }) { DatePicker(picker) }
    }
    if (removing) AlertDialog(onDismissRequest = { removing = false },title = { Text(ctx.getString(R.string.pos_remove_dialog_title,ticker.symbol)) },
        text = { Text(ctx.getString(R.string.pos_remove_dialog_body,ticker.symbol)) },confirmButton = { TextButton(onClick = { save(null) }, modifier = Modifier.testTag("confirmRemovePosition")) { Text(ctx.getString(R.string.pos_remove_confirm)) } },
        dismissButton = { TextButton(onClick = { removing = false }) { Text(ctx.getString(R.string.action_cancel)) } })
}
