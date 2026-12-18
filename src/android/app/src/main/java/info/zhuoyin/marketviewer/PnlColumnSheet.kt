package info.zhuoyin.marketviewer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

internal typealias UpdateTable = ((PnlTablePrefs) -> PnlTablePrefs) -> Unit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PnlColumnSheet(prefs: PnlTablePrefs, update: UpdateTable, close: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val feedback = LocalHapticFeedback.current
    ModalBottomSheet(onDismissRequest = close, modifier = Modifier.testTag("pnlColumnSheet"),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), sheetMaxWidth = 540.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), containerColor = Color(p.surface)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(ctx.getString(R.string.pnl_edit_columns_title), 20, p.text, Modifier.weight(1f), FontWeight.Bold)
                TextButton(onClick = close,modifier=Modifier.testTag("finishColumns")) { Text(ctx.getString(R.string.action_done)) }
            }
            Label(ctx.getString(R.string.pnl_edit_columns_subtitle), 12, p.secondary, lines = 2)
            Rule()
            LazyColumn(Modifier.weight(1f, fill = false)) {
                itemsIndexed(prefs.order, key = { _, id -> id }) { index, id ->
                    val col = PnlColumn.byId.getValue(id)
                    val title = ctx.getString(col.label)
                    val visible = id !in prefs.hidden
                    Row(Modifier.fillMaxWidth().animateItem().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(visible, { update { it.toggle(col) } }, Modifier.testTag("pnlColCheck_$id").semantics {
                            contentDescription = if (col.locked) ctx.getString(R.string.pnl_a11y_col_locked_row, title) else title
                        }, enabled = !col.locked, colors = CheckboxDefaults.colors(disabledCheckedColor = Color(p.secondary)))
                        Row(Modifier.weight(1f).clickable(enabled = !col.locked) { update { it.toggle(col) } }
                            .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                            Label(title, 15, if (visible && !col.locked) p.text else p.secondary)
                            if (col.locked) Label(ctx.getString(R.string.pnl_col_locked), 11, p.secondary,
                                Modifier.padding(start = 8.dp).background(Color(p.elevated), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp))
                        }
                        if (col.locked) Icon(Icons.Default.Lock, null, Modifier.padding(end = 16.dp).size(16.dp), tint = Color(p.secondary))
                        else for (left in listOf(true, false)) {
                            val delta = if (left) -1 else 1
                            IconButton(onClick = {
                                update { current ->
                                    val to = current.order.getOrNull(current.order.indexOf(id) + delta)
                                    if (to == null) current else current.move(col, to)
                                }
                                feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }, enabled = if (left) index > 1 else index < prefs.order.lastIndex,
                                modifier = Modifier.testTag(if (left) "pnlColUp_$id" else "pnlColDown_$id").semantics {
                                    contentDescription = ctx.getString(if (left) R.string.pnl_a11y_move_left else R.string.pnl_a11y_move_right, title)
                                }) { Text(if (left) "↑" else "↓", fontSize = 18.sp) }
                        }
                    }
                    Rule()
                }
            }
            TextButton(onClick = { update { it.table.defaults() }; feedback.performHapticFeedback(HapticFeedbackType.LongPress) },
                modifier = Modifier.fillMaxWidth().testTag("pnlColReset")) { Text(ctx.getString(R.string.pnl_col_reset)) }
        }
    }
}
