package info.zhuoyin.marketviewer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.FoldingFeature
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal val LocalQuotesVisible = compositionLocalOf { true }
val LocalPalette = staticCompositionLocalOf { Palette(false) }

@Composable
fun Label(value: String, size: Int, color: Int, modifier: Modifier = Modifier,
          weight: FontWeight = FontWeight.Normal, lines: Int = 1, lineHeight: TextUnit = (size * 1.2f).sp,
          letterSpacing: TextUnit = 0.sp) {
    Text(value, modifier, color = Color(color), fontSize = size.sp, fontWeight = weight,
        lineHeight = lineHeight, letterSpacing = letterSpacing, maxLines = lines, overflow = TextOverflow.Ellipsis,
        style = TextStyle(fontFeatureSettings = "tnum"))
}

class MainActivity : ComponentActivity() {
    override fun onStop() {
        super.onStop()
        (application as MarketApplication).flushWidgets()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        super.onCreate(savedInstanceState)
        val app = application as MarketApplication
        setContent {
            val state by remember { app.screenState }.collectAsStateWithLifecycle(initialValue = null)
            val model = state ?: return@setContent
            val dark = model.settings.theme.dark(isSystemInDarkTheme())
            val p = remember(dark) { Palette(dark) }
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
            }
            val config = androidx.compose.ui.platform.LocalConfiguration.current
            val context = remember(model.settings.language, config) { localized(model.settings.language) }
            CompositionLocalProvider(androidx.activity.compose.LocalActivity provides this,
                androidx.activity.compose.LocalActivityResultRegistryOwner provides this,
                androidx.compose.ui.platform.LocalContext provides context,
                androidx.compose.ui.platform.LocalConfiguration provides context.resources.configuration,
                LocalAppLocale provides context.resources.configuration.locales[0], LocalPalette provides p, LocalMarketClock provides app.clock) {
                MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(p.accent), surface = Color(p.surface))
                    else lightColorScheme(primary = Color(p.accent), surface = Color(p.surface))) {
                    val layout by remember { WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this) }
                        .collectAsStateWithLifecycle(initialValue = null)
                    PositionPrivacy(window) {
                        MarketScreen(app, model, layout?.displayFeatures?.filterIsInstance<FoldingFeature>()?.firstOrNull())
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketScreen(app: MarketApplication, model: MarketState, fold: FoldingFeature?) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val hidden = LocalPositionsHidden.current
    val state = remember(model, hidden) { if (hidden) model.forScreenshot() else model }
    var page by rememberSaveable { mutableStateOf("Stocks") }
    var edit by rememberSaveable { mutableStateOf(false) }
    var restore by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snack = remember(hidden) { SnackbarHostState() }
    val busy by app.busy.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val poller = remember(app.clock) { ForegroundPoller(app.clock) }
    var manual by remember { mutableIntStateOf(0) }
    val refresh: () -> Unit = {
        if (!app.busy.value) scope.launch {
            app.refresh()
            poller.reset()
            manual++
        }
        Unit
    }
    var attemptFinished by remember { mutableStateOf(false) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            attemptFinished = false
            try {
                val now = app.clock.millis()
                if (app.lastLaunchRefresh == Long.MIN_VALUE || now - app.lastLaunchRefresh !in 0 until 10_000) {
                    app.refresh(trigger=RefreshTrigger.Launch)
                    app.lastLaunchRefresh = app.clock.millis()
                }
                poller.reset()
                attemptFinished = true
                kotlinx.coroutines.awaitCancellation()
            } finally { attemptFinished = false }
        }
    }
    var explicit by rememberSaveable { mutableStateOf(false) }
    var coverAnchor by rememberSaveable { mutableIntStateOf(-1) }
    var coverOffset by rememberSaveable { mutableIntStateOf(0) }
    var opened by rememberSaveable { mutableStateOf<Ticker?>(null) }
    var preview by rememberSaveable { mutableStateOf<Ticker?>(null) }
    val selected = state.tickers.find { it.symbol == state.lastOpenedSymbol } ?: state.tickers.firstOrNull()
    val compactList = androidx.compose.foundation.lazy.rememberLazyListState()
    val portraitList = androidx.compose.foundation.lazy.rememberLazyListState()
    val landscapeList = androidx.compose.foundation.lazy.rememberLazyListState()
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val openDetail: (Ticker) -> Unit = { ticker ->
        focus.clearFocus()
        explicit = true
        opened = ticker
        preview = ticker.takeUnless { candidate -> state.tickers.any { it.symbol == candidate.symbol } }
        if (preview == null) scope.launch { app.store.select(ticker.symbol) }
    }
    val remove: (Ticker) -> Unit = { ticker ->
        val index = state.tickers.indexOfFirst { it.symbol == ticker.symbol }
        val reselect = selected?.symbol == ticker.symbol
        scope.launch {
            app.store.editList { current -> current.filterNot { it.symbol == ticker.symbol } }
            snack.currentSnackbarData?.dismiss()
            if (snack.undo(ctx,ctx.getString(if (state.allLots.any { it.symbol == ticker.symbol }) R.string.list_removed_kept_snack else R.string.list_removed_snack, ticker.symbol),ctx.getString(R.string.action_undo)) == SnackbarResult.ActionPerformed) {
                app.addOrRestore(ticker,index,state.snapshot.quotes[ticker.symbol],reselect)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color(p.canvas))) {
        val tier = sidebarWidth(maxWidth.value.toInt(), maxHeight.value.toInt(), fold?.state)
        val wide = tier > 0
        val density = LocalDensity.current
        val hinge = fold?.takeIf { it.isSeparating && it.orientation == FoldingFeature.Orientation.VERTICAL }
        val hingeStart = hinge?.let { with(density) { it.bounds.left.toDp() } }?.takeIf { it in 280.dp..440.dp }
        val needs = if (wide) sidebarNeeds(state) else SidebarNeeds(0f, 0f, 0f, 0f)
        val row = sidebarRow(tier, maxWidth.value.toInt(), needs, hingeStart?.value?.toInt())
        val sidebar = row.width.dp
        val gutter = if (hingeStart != null && hinge != null) with(density) { hinge.bounds.width().toDp().coerceAtLeast(1.dp) } else 1.dp
        val showDetail = wide || (explicit && !edit)
        val ticker = if (!wide && explicit) opened ?: selected else preview ?: selected
        LaunchedEffect(wide, ticker) {
            if (wide && explicit) opened = ticker
        }
        LaunchedEffect(preview, state.tickers) {
            val added = preview?.takeIf { candidate -> state.tickers.any { it.symbol == candidate.symbol } }
            if (added != null) { app.store.select(added.symbol); preview = null }
        }
        var searchDetail by rememberSaveable { mutableStateOf<Ticker?>(null) }
        val visible = searchDetail ?: ticker?.takeIf { showDetail && page == "Stocks" }
        val watching = attemptFinished && (page == "Stocks" || page == "Portfolio" || searchDetail != null)
        val liveSymbols = remember(visible,model.tickers,model.allLots,model.positions.keys) { (listOfNotNull(visible) + model.portfolioTickers()).distinctBy(Ticker::symbol) }
        LaunchedEffect(lifecycle, watching, liveSymbols, manual) {
            if (watching) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                app.poll(poller,liveSymbols)
            } else {
                poller.reset()
                app.pollStatus.value = PollStatus()
            }
        }
        var newsRequested by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { if (page == "News") page = "Stocks" }
        val closePage = { page = "Stocks"; searchDetail = null }
        val openPortfolio: (String) -> Unit = { accountId ->
            scope.launch {
                if (accountId != model.accounts.selected) app.store.selectAccount(accountId)
                searchDetail = null
                page = "Portfolio"
            }
        }
        val closeDetail = {
            if (coverAnchor >= 0) {
                compactList.requestScrollToItem(coverAnchor.coerceAtMost(state.tickers.size), coverOffset)
                coverAnchor = -1
            }
            explicit = false
            preview = null
        }
        BackHandler(page != "Stocks" || edit || (!wide && explicit)) {
            when {
                searchDetail != null -> searchDetail = null
                page != "Stocks" -> closePage()
                edit -> edit = false
                else -> closeDetail()
            }
        }
        // A tall inner display can fit every row. Keep the cover's scroll state intact
        // until the reader actually scrolls a different pane.
        val mode = if (!wide) 0 else if (maxWidth < maxHeight) 1 else 2
        val lists = listOf(compactList, portraitList, landscapeList)
        val list = lists[mode]
        var lastScrolledMode by rememberSaveable { mutableIntStateOf(-1) }
        LaunchedEffect(mode) {
            if (lastScrolledMode >= 0 && lastScrolledMode != mode) {
                val source = lists[lastScrolledMode]
                list.requestScrollToItem(source.firstVisibleItemIndex, source.firstVisibleItemScrollOffset)
            }
            snapshotFlow { list.isScrollInProgress }.collect { scrolling ->
                if (scrolling) {
                    lastScrolledMode = mode
                    if (wide) coverAnchor = -1
                }
            }
        }
        var aligned by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(wide) {
            if (wide && !aligned) {
                aligned = true
                val index = state.tickers.indexOfFirst { it.symbol == state.lastOpenedSymbol }
                if (!explicit && lastScrolledMode < 0 && list.firstVisibleItemIndex == 0 && index > 0) list.scrollToItem(index + 1)
            }
        }
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            val covered = page != "Stocks"
            val portfolioPane = wide && page == "Portfolio"
            val hideList = covered || (!wide && showDetail && ticker != null)
            Box((if (wide) Modifier.width(sidebar) else Modifier.fillMaxWidth()).fillMaxHeight()
                .testTag("watchlistPane")
                .then(if (hideList) Modifier.clearAndSetSemantics {} else Modifier)) {
                StockList(state, list, { next ->
                    if (!wide) {
                        coverAnchor = list.firstVisibleItemIndex
                        coverOffset = list.firstVisibleItemScrollOffset
                    }
                    if (portfolioPane) closePage()
                    openDetail(next)
                }, busy, edit, snack, refresh, { searchDetail = null; newsRequested = it == "News"; page = it }, { if (portfolioPane) closePage(); edit = !edit },
                    { restore = true }, { from, to -> scope.launch { app.store.move(from.symbol, to.symbol) } },
                    row.width, ticker?.symbol.takeUnless { portfolioPane }, attemptFinished, remove, row.takeIf { wide })
            }
            if (wide) Spacer(Modifier.padding(start = sidebar).width(gutter).fillMaxHeight().background(Color(p.divider)))
            if (showDetail && (wide || ticker != null)) Box(Modifier.fillMaxSize()
                .padding(start = if (wide) sidebar + gutter else 0.dp)
                .then(if (covered) Modifier.clearAndSetSemantics {} else Modifier.testTag("rightPane"))
                .background(Color(p.canvas)), contentAlignment = Alignment.TopCenter) {
                if (ticker != null) key(ticker.symbol) {
                    val markRead = if (wide) Modifier.pointerInput(ticker) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (!explicit) {
                                explicit = true
                                opened = ticker
                                scope.launch { app.store.select(ticker.symbol) }
                            }
                        }
                    } else Modifier
                    val width = if (wide) Modifier.widthIn(max = 760.dp) else Modifier
                    Box(width.fillMaxSize().then(markRead)) {
                        CompositionLocalProvider(LocalQuotesVisible provides (page == "Stocks")) { StockDetail(app, state, ticker, state.snapshot.quotes[ticker.symbol], state.settings.invert, if (wide) null else "Stocks", openPortfolio, closeDetail) }
                    }
                } else Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Label(ctx.getString(R.string.empty_watchlist_title), 20, p.text, weight = FontWeight.Bold)
                    Label(ctx.getString(R.string.empty_watchlist_body), 14, p.secondary)
                    TextButton(onClick = { page = "Search" }) { Text(ctx.getString(R.string.empty_search_cta)) }
                    TextButton(onClick = { restore = true }) { Text(ctx.getString(R.string.empty_restore_cta)) }
                }
            }
            if (page == "News" && newsRequested) {
                var reload by remember { mutableIntStateOf(0) }
                var loading by remember { mutableStateOf(true) }
                LaunchedEffect(reload) {
                    loading = true
                    try { app.marketHeadlines(reload > 0) } finally { loading = false }
                }
                NewsScreen(app, state, loading, { reload++ }, closePage)
            } else if (covered && page != "News") {
                if (!portfolioPane) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .55f))
                    .clickable(interactionSource = null, indication = null, onClick = closePage))
                val card = if (portfolioPane) Modifier.testTag("rightPane") else if (wide) Modifier.align(Alignment.Center).padding(24.dp).widthIn(max = 560.dp)
                    .heightIn(max = 720.dp).fillMaxHeight(.88f).clip(RoundedCornerShape(20.dp)) else Modifier
                Box(card.fillMaxSize().background(Color(if (page == "Settings") p.grouped else p.canvas))
                    .pointerInput(Unit) {}) {
                    when (page) {
                        "Portfolio" -> Box(if (searchDetail != null) Modifier.clearAndSetSemantics {} else Modifier) {
                            AccountPortfolio(app,state,portfolioPane,attemptFinished,refresh,closePage,{ page = "Search" }) { searchDetail = it }
                        }
                        "Settings" -> SettingsScreen(state.settings, closePage) { change -> scope.launch { app.store.changeSettings(change) } }
                        "Search" -> Box(if (searchDetail != null) Modifier.clearAndSetSemantics {} else Modifier) {
                            SearchScreen(app, state.tickers, closePage, { result ->
                                if (wide) { closePage(); openDetail(result) } else searchDetail = result
                            }, view = { symbol ->
                                closePage()
                                scope.launch {
                                    val latest = app.store.state.first()
                                    val index = latest.tickers.indexOfFirst { it.symbol == symbol }
                                    if (index >= 0) {
                                        if (wide) openDetail(latest.tickers[index])
                                        list.scrollToItem(index + 1 + if (latest.quoteBanner(app.clock.millis(),attemptFinished) == null) 0 else 1)
                                    }
                                }
                            })
                        }
                    }
                    searchDetail?.let { result -> key(result.symbol) {
                        StockDetail(app, state, result, state.snapshot.quotes[result.symbol], state.settings.invert, if (page == "Portfolio") "Portfolio" else "Search", openPortfolio) { searchDetail = null }
                    } }
                }
            }
        }
    }
    if (restore) AlertDialog(onDismissRequest = { restore = false }, title = { Text(ctx.getString(R.string.restore_dialog_title)) },
        text = { Text(ctx.getString(R.string.restore_dialog_body)) }, confirmButton = {
            TextButton(onClick = { restore = false; scope.launch { app.store.editList { defaults } } }) { Text(ctx.getString(R.string.action_restore)) }
        }, dismissButton = { TextButton(onClick = { restore = false }) { Text(ctx.getString(R.string.action_cancel)) } })
}

internal suspend fun SnackbarHostState.undo(ctx: android.content.Context, message: String, action: String): SnackbarResult? {
    val manager = ctx.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
    val timeout = if (android.os.Build.VERSION.SDK_INT >= 29) manager.getRecommendedTimeoutMillis(7000,
        android.view.accessibility.AccessibilityManager.FLAG_CONTENT_TEXT or android.view.accessibility.AccessibilityManager.FLAG_CONTENT_CONTROLS) else 7000
    return kotlinx.coroutines.withTimeoutOrNull(timeout.coerceAtLeast(7000).toLong()) {
        showSnackbar(message,action,duration = SnackbarDuration.Indefinite)
    }
}
