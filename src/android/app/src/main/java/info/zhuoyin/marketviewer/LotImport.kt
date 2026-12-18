package info.zhuoyin.marketviewer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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

private data class ImportReview(val batch: LotBatch, val previous: List<Lot>)

@Composable
internal fun LotImport(app: MarketApplication, state: MarketState, symbol: String?, imported: (String) -> Unit) {
    if (LocalPositionsHidden.current) return
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val account = state.accounts.active
    var target by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember(account.id, symbol) { mutableStateOf<ImportReview?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    suspend fun applyBatch(review: ImportReview) {
        val batch = review.batch
        if (!app.store.importLots(account.id, batch, review.previous)) {
            message = ctx.getString(R.string.csv_changed)
            return
        }
        imported(batch.lots.first().id)
        message = ctx.getString(R.string.csv_success, account.title(ctx), batch.symbol, batch.lots.size)
        app.scope.launch { app.refresh(batch.symbol) }
    }

    fun runImport(action: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                action()
            } catch (error: InvalidLotFile) {
                message = if (error.line > 0) ctx.getString(R.string.csv_invalid_line,error.line)
                    else ctx.getString(R.string.csv_invalid)
            } catch (_: IOException) {
                message = ctx.getString(R.string.csv_io)
            } catch (_: SecurityException) {
                message = ctx.getString(R.string.csv_io)
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (target != account.id) {
            message = ctx.getString(R.string.csv_changed)
            return@rememberLauncherForActivityResult
        }
        runImport {
            val batch = withContext(Dispatchers.IO) {
                val stream = ctx.contentResolver.openInputStream(uri) ?: throw IOException()
                stream.use { readLotBatch(it,account.id,LocalDate.now(app.clock.withZone(eastern))) }
            }
            if (symbol != null && symbol != batch.symbol) {
                message = ctx.getString(R.string.csv_mismatch, batch.symbol, symbol)
                return@runImport
            }
            val review = ImportReview(batch,state.lots.filter { it.symbol == batch.symbol })
            if (review.previous.isEmpty()) applyBatch(review) else pending = review
        }
    }
    val tint = Color(LocalPalette.current.accent)
    IconButton(onClick = {
        focus.clearFocus()
        target = account.id
        picker.launch(arrayOf("text/*","application/csv","application/vnd.ms-excel","application/octet-stream"))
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
    pending?.let { review ->
        val batch = review.batch
        AlertDialog(properties=secure,onDismissRequest={ pending=null },
            title={ Text(ctx.getString(R.string.csv_append_title,batch.symbol)) },
            text={
                val summary = ctx.getString(R.string.csv_append_body, account.title(ctx), review.previous.size,
                    batch.asOf.toString(), batch.lots.size, decimal(batch.lots.sumOf { java.math.BigDecimal.valueOf(it.shares) }.toDouble()),
                    money(batch.lots.sumOf(Lot::totalCost),"USD"), review.previous.size + batch.lots.size)
                val overlap = remember(review) { batch.overlaps(review.previous) }
                Text(if (overlap) summary + "\n\n" + ctx.getString(R.string.csv_overlap) else summary)
            },
            confirmButton={ TextButton(onClick={ pending=null; runImport { applyBatch(review) } },
                modifier=Modifier.testTag("appendLots")) { Text(ctx.getString(R.string.csv_append)) } },
            dismissButton={ TextButton(onClick={ pending=null }) { Text(ctx.getString(R.string.action_cancel)) } })
    }
    message?.let { text ->
        AlertDialog(properties=secure,onDismissRequest={ message=null }, text={ Text(text) },
            confirmButton={ TextButton(onClick={ message=null }) { Text(ctx.getString(R.string.action_done)) } })
    }
}
