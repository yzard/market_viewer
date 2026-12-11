package info.zhuoyin.marketviewer

import android.content.*
import android.net.Uri
import android.app.Activity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun NewsHeader(modifier: Modifier, close: (() -> Unit)?) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    Column(modifier) {
        Spacer(Modifier.fillMaxWidth().height(.5.dp).background(Color(p.text).copy(alpha = if (p.dark) .14f else .08f)))
        Spacer(Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).size(36.dp, 5.dp)
            .background(Color(p.text).copy(alpha = if (p.dark) .28f else .22f), CircleShape))
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(ctx.getString(R.string.news_title), 22, p.text, weight = FontWeight.Bold)
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.Bottom) {
                    Label(ctx.getString(R.string.news_from_yahoo), 13, p.secondary, weight = FontWeight.Medium)
                    if (close != null) Brand(Modifier.padding(start = 8.dp))
                }
            }
            if (close == null) Brand(Modifier.align(Alignment.Bottom)) else IconButton(onClick = close, modifier = Modifier.semantics { contentDescription = ctx.getString(R.string.news_close) }) {
                Box(Modifier.size(30.dp).background(Color(p.elevated), CircleShape), contentAlignment = Alignment.Center) {
                    Label("×", 17, p.secondary, weight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable private fun Brand(modifier: Modifier) {
    val p = LocalPalette.current
    Row(modifier) {
        Label("yahoo!", 14, p.yahoo, weight = FontWeight.ExtraBold, letterSpacing = (-.4).sp)
        Label("finance", 14, p.secondary, weight = FontWeight.Medium, letterSpacing = (-.4).sp)
    }
}

internal tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

internal fun Context.openNews(url: String): Boolean {
    val link = webLink(url) ?: return false
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE)
    val host = activity()
    if (host == null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
        (host ?: this).startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) { false }
      catch (_: SecurityException) { false }
      catch (_: android.util.AndroidRuntimeException) { false }
}

/** Rows shown for one stock's own news, in the sheet and on the detail page (same cache, same items). */
internal const val SymbolNewsShown = 8

/** Sheet filter chips: "All" followed by every watchlist symbol, in watchlist order. */
internal fun newsFilters(tickers: List<Ticker>): List<String> = listOf("All") + tickers.map(Ticker::symbol).distinct()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(app: MarketApplication, state: MarketState, busy: Boolean, refresh: () -> Unit, close: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val snack = remember { SnackbarHostState() }
    val openArticle = articleOpener(snack)
    var selected by rememberSaveable { mutableStateOf("All") }
    val filters = newsFilters(state.tickers)
    val filter = selected.takeIf { it in filters } ?: "All"
    val stock = filter.takeIf { it != "All" }
    // The selected stock's own news, from the same per-symbol cache as DetailNews. Not re-filtered by tag:
    // RSS fallback results carry no symbols.
    var stockNews by remember(stock) { mutableStateOf<List<Article>?>(null) }
    var stockFailed by remember(stock) { mutableStateOf(false) }
    var stockRetry by remember(stock) { mutableIntStateOf(0) }
    LaunchedEffect(stock, stockRetry) {
        if (stock != null) {
            stockFailed = false
            try { stockNews = app.symbolHeadlines(stock, false) } catch (_: java.io.IOException) { stockFailed = true }
        }
    }
    val articles = if (stock == null) state.snapshot.news else stockNews.orEmpty().take(SymbolNewsShown)
    val skeleton = if (stock == null) busy && state.snapshot.news.isEmpty() else stockNews == null && !stockFailed
    val list = remember(filter) { LazyListState() }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        scrimColor = Color.Black.copy(alpha = if (p.dark) .5f else .3f), containerColor = Color(p.surface), dragHandle = null, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(.88f)) {
            Column {
                NewsHeader(Modifier.fillMaxWidth().padding(bottom = 12.dp), close)
                if (filters.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    filters.forEach { symbol ->
                        val active = filter == symbol
                        Box(Modifier.testTag("newsChip-$symbol").clip(CircleShape).background(Color(if (active) p.text else p.elevated)).clickable { selected = symbol }
                            .height(28.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Label(if (symbol == "All") ctx.getString(R.string.news_filter_all) else symbol, 13, if (active) p.canvas else p.secondary, weight = FontWeight.SemiBold)
                        }
                    }
                }
                HorizontalDivider(thickness = .5.dp, color = Color(p.divider))
                if (stock == null) {
                    if (state.snapshot.newsFailed || (!busy && state.snapshot.news.isEmpty())) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Label(if (state.snapshot.news.isEmpty()) ctx.getString(R.string.news_unable_load) else ctx.getString(R.string.news_showing_saved), 14, p.secondary)
                            TextButton(onClick = refresh) { Text(ctx.getString(R.string.action_retry)) }
                        }
                    }
                } else if (stockFailed) {
                    Row(Modifier.fillMaxWidth().testTag("newsSheetFailed"), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Label(ctx.getString(R.string.news_unable_load), 14, p.secondary)
                        TextButton(onClick = { stockRetry++ }) { Text(ctx.getString(R.string.action_retry)) }
                    }
                }
                LazyColumn(Modifier.weight(1f), state = list) {
                    if (skeleton) items(4) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LoadingBar(Modifier.size(90.dp, 12.dp))
                                LoadingBar(Modifier.fillMaxWidth().height(18.dp))
                                LoadingBar(Modifier.fillMaxWidth(.7f).height(18.dp))
                            }
                            LoadingBar(Modifier.size(76.dp))
                        }
                    }
                    if (stock != null && stockNews?.isEmpty() == true) item {
                        Label(ctx.getString(R.string.detail_news_empty, stock), 14, p.secondary,
                            Modifier.fillMaxWidth().testTag("newsSheetEmpty").padding(16.dp))
                    }
                    itemsIndexed(articles, key = { _, article -> article.link }) { index, article ->
                        ArticleRow(article, Modifier.testTag("newsSheetItem-$index"), true, 76.dp, openArticle) {
                            val symbols = article.symbols.filter { key -> state.tickers.any { it.symbol == key } }.take(2)
                            if (symbols.isNotEmpty()) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                symbols.forEach { symbol ->
                                    val value = state.snapshot.quotes[symbol]?.percent
                                    val color = p.market(value, state.settings.invert)
                                    Label(if (value == null) symbol else "$symbol ${formatChange(value, true)}",
                                        11, color.stroke, Modifier.background(Color(color.stroke).copy(alpha = if (p.dark) .14f else .12f), RoundedCornerShape(5.dp))
                                            .height(20.dp).padding(horizontal = 7.dp, vertical = 2.dp), FontWeight.SemiBold)
                                }
                            }
                        }
                        Rule()
                    }
                }
                HorizontalDivider(thickness = .5.dp, color = Color(p.divider))
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    ExternalLink(Color(p.secondary))
                    Label(ctx.getString(R.string.news_footer_hint), 12, p.secondary)
                }
            }
            SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable private fun articleOpener(snack: SnackbarHostState): (String) -> Unit {
    val ctx = LocalContext.current
    val context = androidx.activity.compose.LocalActivity.current ?: ctx
    val scope = rememberCoroutineScope()
    return { link ->
        if (!context.openNews(link)) scope.launch {
            if (snack.showSnackbar(ctx.getString(R.string.news_no_browser), ctx.getString(R.string.news_copy_link)) == SnackbarResult.ActionPerformed)
                context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Article", link))
        }
    }
}

@Composable private fun ArticleRow(article: Article, modifier: Modifier, showImage: Boolean, imageSize: Dp,
    open: (String) -> Unit, chips: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    Row(modifier.fillMaxWidth().clickable {
        open(article.link)
    }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(article.publisher) }
                if (article.time > 0) append(" · ${ctx.age(article.time * 1000)}")
            }, fontSize = 12.sp, lineHeight = 16.sp, color = Color(p.secondary))
            Label(article.title, 16, p.text, Modifier.padding(top = 4.dp), FontWeight.SemiBold, 3, lineHeight = 21.sp, letterSpacing = (-.1).sp)
            chips()
        }
        var imageFailed by remember(article.image) { mutableStateOf(false) }
        if (showImage && article.image != null && !imageFailed) AsyncImage(model = article.image, contentDescription = null,
            modifier = Modifier.padding(start = 12.dp, top = 2.dp).size(imageSize).clip(RoundedCornerShape(10.dp)).background(Color(p.elevated)),
            contentScale = ContentScale.Crop, onError = { imageFailed = true })
    }
}

@Composable internal fun DetailNews(app: MarketApplication, symbol: String, compact: Boolean, refresh: Int) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val shape = RoundedCornerShape(14.dp)
    val snack = remember { SnackbarHostState() }
    val open = articleOpener(snack)
    var expanded by remember(symbol) { mutableStateOf(false) }
    var articles by remember(symbol) { mutableStateOf<List<Article>?>(null) }
    var failed by remember(symbol) { mutableStateOf(false) }
    var retry by remember(symbol) { mutableIntStateOf(0) }
    var lastRefresh by remember(symbol) { mutableIntStateOf(refresh) }
    LaunchedEffect(symbol, expanded, refresh, retry) {
        val force = lastRefresh != refresh
        lastRefresh = refresh
        if (expanded) {
            failed = false
            try { articles = app.symbolHeadlines(symbol, force) } catch (_: java.io.IOException) { failed = true }
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(shape).background(Color(p.surface)).border(.5.dp, Color(p.divider), shape)) {
        Row(Modifier.fillMaxWidth().testTag("detailNewsToggle").clickable(role = Role.Button) { expanded = !expanded }
            .semantics { stateDescription = ctx.getString(if (expanded) R.string.a11y_expanded else R.string.a11y_collapsed) }
            .heightIn(min = 48.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(ctx.getString(R.string.detail_news_title), 15, p.text, weight = FontWeight.SemiBold)
            Label(" · Yahoo Finance", 12, p.secondary, Modifier.weight(1f))
            Label(if (expanded) "⌃" else "⌄", 16, p.secondary)
        }
        if (expanded) {
            Rule()
            if (failed) Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Label(ctx.getString(R.string.news_unable_load), 13, p.secondary)
                TextButton(onClick = { retry++ }) { Text(ctx.getString(R.string.action_retry)) }
            } else if (articles == null) Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { LoadingBar(Modifier.fillMaxWidth(.7f).height(12.dp)) }
            } else if (articles.isNullOrEmpty()) Label(ctx.getString(R.string.detail_news_empty, symbol), 13, p.secondary, Modifier.padding(14.dp))
            articles.orEmpty().take(SymbolNewsShown).forEachIndexed { index, article ->
                ArticleRow(article, Modifier.testTag("detailNewsItem-$index"), !compact, 56.dp, open) {}
                Rule()
            }
            if (!articles.isNullOrEmpty()) Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                ExternalLink(Color(p.secondary))
                Label(ctx.getString(R.string.news_footer_hint), 12, p.secondary)
            }
            SnackbarHost(snack)
        }
    }
}

@Composable private fun ExternalLink(color: Color) {
    Canvas(Modifier.size(13.dp)) {
        val w = size.width
        fun line(x: Float, y: Float, xx: Float, yy: Float) = drawLine(color,
            androidx.compose.ui.geometry.Offset(x*w, y*w), androidx.compose.ui.geometry.Offset(xx*w, yy*w), 1.4.dp.toPx())
        line(.12f,.28f,.48f,.28f); line(.12f,.28f,.12f,.88f); line(.12f,.88f,.78f,.88f); line(.78f,.88f,.78f,.55f)
        line(.43f,.55f,.88f,.10f); line(.56f,.10f,.88f,.10f); line(.88f,.10f,.88f,.42f)
    }
}
