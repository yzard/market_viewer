package info.zhuoyin.marketviewer

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CompletableDeferred
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

// Fixed row count keeps the size of the portfolio private.
internal const val MASKED_ROWS = 4
internal const val MASK = "••••"

// Construct a fresh model so new portfolio fields are private by default. Snapshot
// caches can contain symbols held outside the watchlist, including failed quotes.
internal fun MarketState.forScreenshot(): MarketState {
    val watched = tickers.mapTo(mutableSetOf(), Ticker::symbol)
    return MarketState(
        tickers = tickers,
        settings = settings,
        lastOpenedSymbol = lastOpenedSymbol?.takeIf { it in watched },
        snapshot = snapshot.copy(
            quotes = snapshot.quotes.filterKeys { it in watched },
            failed = snapshot.failed.intersect(watched),
        ),
    )
}

internal val LocalPositionsHidden = compositionLocalOf { false }
internal val LocalTogglePositions = compositionLocalOf<(() -> Unit)?> { null }

// Wait for a new draw after Compose has applied the mask. A timer can expire while
// the renderer is stalled, leaving the previous private buffer on screen.
private suspend fun Window.awaitMaskedFrame() {
    val view = decorView
    val frame = CompletableDeferred<Unit>()
    val vsync = withFrameNanos { it }
    if (Build.VERSION.SDK_INT >= 29 && view.isHardwareAccelerated) {
        val observer = view.viewTreeObserver
        val callback = Runnable { frame.complete(Unit) }
        observer.registerFrameCommitCallback(callback)
        try {
            view.invalidate()
            frame.await()
        } finally {
            if (observer.isAlive) observer.unregisterFrameCommitCallback(callback)
        }
    } else {
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            if (metrics.getMetric(FrameMetrics.VSYNC_TIMESTAMP) >= vsync) frame.complete(Unit)
        }
        addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
        try {
            view.invalidate()
            frame.await()
        } finally {
            removeOnFrameMetricsAvailableListener(listener)
        }
    }
}

@Composable
internal fun PositionPrivacy(window: Window, content: @Composable () -> Unit) {
    var requestedHidden by rememberSaveable { mutableStateOf(false) }
    var secureReady by remember { mutableStateOf(!requestedHidden) }
    val toggle = remember(window) {
        {
            // Keep dots on screen across both directions of the window flag change.
            secureReady = false
            requestedHidden = !requestedHidden
        }
    }
    val hidden = requestedHidden || !secureReady
    LaunchedEffect(requestedHidden, secureReady) {
        if (secureReady) return@LaunchedEffect
        val hiding = requestedHidden
        if (!hiding) window.addFlags(FLAG_SECURE)
        window.awaitMaskedFrame()
        if (hiding != requestedHidden) return@LaunchedEffect
        if (hiding) window.clearFlags(FLAG_SECURE) else secureReady = true
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalPositionsHidden provides hidden, LocalTogglePositions provides toggle, content = content,
    )
}

@Composable
internal fun PositionEye(description: String?) {
    val image = if (LocalPositionsHidden.current) R.drawable.eye_closed else R.drawable.eye_open
    Icon(painterResource(image), description, Modifier.size(22.dp), tint = Color(LocalPalette.current.text))
}

@Composable
internal fun PositionVisibilityButton(modifier: Modifier) {
    val toggle = LocalTogglePositions.current ?: return
    IconButton(onClick = toggle, modifier = modifier) {
        PositionEye(stringResource(if (LocalPositionsHidden.current) R.string.show_positions else R.string.hide_positions))
    }
}
