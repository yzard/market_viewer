package info.zhuoyin.marketviewer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class SymbolMismatch(val actual: String, val expected: String) : Exception()

@Composable
internal fun LotImport(app: MarketApplication, state: MarketState, symbol: String?, imported: (String) -> Unit) {
    if (LocalPositionsHidden.current) return
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val account = state.accounts.active
    var choosingBroker by rememberSaveable(account.id, symbol) { mutableStateOf(false) }
    var selectedBroker by rememberSaveable { mutableStateOf<LotBroker?>(null) }
    var target by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember(account.id, symbol) { mutableStateOf<LotImportPlan?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    suspend fun applyBatch(plan: LotImportPlan) {
        if (!app.store.importLots(account.id, plan)) {
            message = ctx.getString(R.string.csv_changed)
            return
        }
        imported(plan.batches.first().lots.first().id)
        message = ctx.getString(R.string.csv_success, account.title(ctx), plan.symbols.joinToString(), plan.count)
        app.scope.launch { app.refresh(plan.symbols.singleOrNull()) }
    }

    var fileNumber by remember { mutableIntStateOf(0) }
    fun fail(reason: String) {
        message = if (fileNumber == 0) reason else ctx.getString(R.string.csv_file_error,fileNumber,reason)
    }

    fun runImport(action: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                action()
            } catch (error: SymbolMismatch) {
                fail(ctx.getString(R.string.csv_mismatch,error.actual,error.expected))
            } catch (error: WrongLotBroker) {
                fail(ctx.getString(R.string.csv_wrong_broker,error.detected.title))
            } catch (error: InvalidLotFile) {
                fail(if (error.line > 0) ctx.getString(R.string.csv_invalid_line,error.line)
                    else ctx.getString(R.string.csv_invalid))
            } catch (_: IOException) {
                fail(ctx.getString(R.string.csv_io))
            } catch (_: SecurityException) {
                fail(ctx.getString(R.string.csv_io))
            } finally {
                fileNumber = 0
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val broker = selectedBroker
        selectedBroker = null
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        if (target != account.id) {
            message = ctx.getString(R.string.csv_changed)
            return@rememberLauncherForActivityResult
        }
        runImport {
            val today = LocalDate.now(app.clock.withZone(eastern))
            val reports = uris.mapIndexed { index, uri ->
                fileNumber = if (uris.size > 1) index + 1 else 0
                val batch = withContext(Dispatchers.IO) {
                    val stream = ctx.contentResolver.openInputStream(uri) ?: throw IOException()
                    stream.use { readLotBatch(it,account.id,today,broker) }
                }
                if (symbol != null && symbol != batch.symbol) throw SymbolMismatch(batch.symbol,symbol)
                batch
            }
            fileNumber = 0
            val plan = withContext(Dispatchers.Default) { LotImportPlan(reports,state.lots) }
            if (reports.size == 1 && plan.previous.isEmpty()) applyBatch(plan) else pending = plan
        }
    }
    val tint = Color(LocalPalette.current.accent)
    IconButton(onClick = {
        focus.clearFocus()
        choosingBroker = true
    }, enabled = !busy, modifier = Modifier.testTag("importLots")) {
        if (busy) CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp)
        else Canvas(Modifier.size(22.dp).semantics { contentDescription = ctx.getString(R.string.csv_import) }) {
            fun line(x: Float,y: Float,toX: Float,toY: Float) = drawLine(tint,Offset(size.width*x,size.height*y),
                Offset(size.width*toX,size.height*toY),2.dp.toPx(),StrokeCap.Round)
            line(.5f,.66f,.5f,.08f)
            line(.24f,.34f,.5f,.08f)
            line(.76f,.34f,.5f,.08f)
            line(.1f,.64f,.1f,.9f)
            line(.1f,.9f,.9f,.9f)
            line(.9f,.9f,.9f,.64f)
        }
    }
    val secure = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn)
    if (choosingBroker) {
        AlertDialog(properties=secure, onDismissRequest={ choosingBroker=false },
            title={ Text(ctx.getString(R.string.csv_choose_broker)) },
            text={
                Column {
                    (listOf(null) + LotBroker.entries).forEachIndexed { index, broker ->
                        if (index > 0) HorizontalDivider()
                        ListItem(
                            headlineContent={ Text(broker?.title ?: ctx.getString(R.string.csv_auto)) },
                            supportingContent={ Text(broker?.let { "${it.report} · CSV" } ?: ctx.getString(R.string.csv_multi)) },
                            colors=ListItemDefaults.colors(containerColor=Color.Transparent),
                            modifier=Modifier.fillMaxWidth().clickable {
                                choosingBroker = false
                                target = account.id
                                selectedBroker = broker
                                picker.launch(arrayOf("text/*","application/csv","application/vnd.ms-excel","application/octet-stream"))
                            },
                        )
                    }
                }
            },
            confirmButton={ TextButton(onClick={ choosingBroker=false }) { Text(ctx.getString(R.string.action_cancel)) } })
    }
    pending?.let { review ->
        val title = if (review.batches.size == 1) ctx.getString(R.string.csv_append_title,review.batches.single().symbol)
            else ctx.getString(R.string.csv_multi_title,review.batches.size)
        AlertDialog(properties=secure,onDismissRequest={ pending=null },
            title={ Text(title) },
            text={ LotReview(review,account.title(ctx)) },
            confirmButton={ TextButton(onClick={ pending=null; runImport { applyBatch(review) } },
                modifier=Modifier.testTag("appendLots")) { Text(ctx.getString(R.string.csv_append)) } },
            dismissButton={ TextButton(onClick={ pending=null }) { Text(ctx.getString(R.string.action_cancel)) } })
    }
    message?.let { text ->
        AlertDialog(properties=secure,onDismissRequest={ message=null }, text={ Text(text,Modifier.verticalScroll(rememberScrollState())) },
            confirmButton={ TextButton(onClick={ message=null }) { Text(ctx.getString(R.string.action_done)) } })
    }
}

@Composable
private fun LotReview(plan: LotImportPlan, account: String) {
    val ctx = LocalContext.current
    Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        if (plan.batches.size > 1) {
            Text(ctx.getString(R.string.csv_multi_summary,account,plan.symbols.size,plan.count),
                style=MaterialTheme.typography.titleMedium)
        }
        plan.batches.forEachIndexed { index,batch ->
            val shares = decimal(batch.lots.sumOf { java.math.BigDecimal.valueOf(it.shares) }.toDouble())
            val cost = money(batch.lots.sumOf(Lot::totalCost),"USD")
            if (plan.batches.size == 1) {
                Text(ctx.getString(R.string.csv_append_body,account,plan.previous.size,batch.asOf.toString(),
                    plan.count,shares,cost,plan.previous.size+plan.count))
            } else {
                HorizontalDivider()
                Text(ctx.getString(R.string.csv_report,index+1,batch.symbol,batch.asOf.toString(),batch.lots.size,shares,cost))
            }
            if (plan.overlaps[index]) Text(ctx.getString(R.string.csv_overlap),color=MaterialTheme.colorScheme.error)
        }
    }
}
