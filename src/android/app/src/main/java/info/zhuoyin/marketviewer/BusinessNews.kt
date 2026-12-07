package info.zhuoyin.marketviewer

import android.content.*
import android.net.Uri
import androidx.browser.customtabs.*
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

fun articleTab(p: Palette): CustomTabsIntent {
    val scheme = if (p.dark) CustomTabsIntent.COLOR_SCHEME_DARK else CustomTabsIntent.COLOR_SCHEME_LIGHT
    val colors = CustomTabColorSchemeParams.Builder().setToolbarColor(p.surface).setSecondaryToolbarColor(p.surface)
        .setNavigationBarColor(p.canvas).setNavigationBarDividerColor(p.divider).build()
    return CustomTabsIntent.Builder().setDefaultColorSchemeParams(colors).setColorScheme(scheme).setColorSchemeParams(scheme, colors)
        .setShowTitle(true).setUrlBarHidingEnabled(true).setShareState(CustomTabsIntent.SHARE_STATE_ON).build()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(state: MarketState, busy: Boolean, refresh: () -> Unit, close: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalPalette.current
    val context = androidx.activity.compose.LocalActivity.current ?: ctx
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableStateOf("All") }
    val filters = listOf("All") + state.tickers.map { it.symbol }.filter { symbol -> state.snapshot.news.any { symbol in it.symbols } }
    val filter = selected.takeIf { it in filters } ?: "All"
    val articles = state.snapshot.news.filter { filter == "All" || filter in it.symbols }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        scrimColor = Color.Black.copy(alpha = if (p.dark) .5f else .3f), containerColor = Color(p.surface), dragHandle = null, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(.88f)) {
            Column {
                NewsHeader(Modifier.fillMaxWidth().padding(bottom = 12.dp), close)
                if (filters.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    filters.forEach { symbol ->
                        val active = filter == symbol
                        Box(Modifier.clip(CircleShape).background(Color(if (active) p.text else p.elevated)).clickable { selected = symbol }
                            .height(28.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Label(if (symbol == "All") ctx.getString(R.string.news_filter_all) else symbol, 13, if (active) p.canvas else p.secondary, weight = FontWeight.SemiBold)
                        }
                    }
                }
                HorizontalDivider(thickness = .5.dp, color = Color(p.divider))
                if (state.snapshot.newsFailed || (!busy && state.snapshot.news.isEmpty())) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Label(if (state.snapshot.news.isEmpty()) ctx.getString(R.string.news_unable_load) else ctx.getString(R.string.news_showing_saved), 14, p.secondary)
                        TextButton(onClick = refresh) { Text(ctx.getString(R.string.action_retry)) }
                    }
                }
                LazyColumn(Modifier.weight(1f)) {
                    if (busy && state.snapshot.news.isEmpty()) items(4) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LoadingBar(Modifier.size(90.dp, 12.dp))
                                LoadingBar(Modifier.fillMaxWidth().height(18.dp))
                                LoadingBar(Modifier.fillMaxWidth(.7f).height(18.dp))
                            }
                            LoadingBar(Modifier.size(76.dp))
                        }
                    }
                    items(articles, key = Article::link) { article ->
                        Row(Modifier.fillMaxWidth().clickable {
                            val uri = Uri.parse(article.link)
                            try {
                                articleTab(p).launchUrl(context, uri)
                            } catch (_: ActivityNotFoundException) {
                                try { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                catch (_: ActivityNotFoundException) { scope.launch {
                                    if (snack.showSnackbar(ctx.getString(R.string.news_no_browser), ctx.getString(R.string.news_copy_link)) == SnackbarResult.ActionPerformed)
                                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Article", article.link))
                                } }
                            }
                        }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(article.publisher) }
                                    if (article.time > 0) append(" · ${ctx.age(article.time * 1000)}")
                                }, fontSize = 12.sp, lineHeight = 16.sp, color = Color(p.secondary))
                                Label(article.title, 16, p.text, Modifier.padding(top = 4.dp), FontWeight.SemiBold, 3, lineHeight = 21.sp, letterSpacing = (-.1).sp)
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
                            var imageFailed by remember(article.image) { mutableStateOf(false) }
                            if (article.image != null && !imageFailed) AsyncImage(model = article.image, contentDescription = null,
                                modifier = Modifier.padding(start = 12.dp, top = 2.dp).size(76.dp).clip(RoundedCornerShape(10.dp)).background(Color(p.elevated)),
                                contentScale = ContentScale.Crop, onError = { imageFailed = true })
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

@Composable private fun ExternalLink(color: Color) {
    Canvas(Modifier.size(13.dp)) {
        val w = size.width
        fun line(x: Float, y: Float, xx: Float, yy: Float) = drawLine(color,
            androidx.compose.ui.geometry.Offset(x*w, y*w), androidx.compose.ui.geometry.Offset(xx*w, yy*w), 1.4.dp.toPx())
        line(.12f,.28f,.48f,.28f); line(.12f,.28f,.12f,.88f); line(.12f,.88f,.78f,.88f); line(.78f,.88f,.78f,.55f)
        line(.43f,.55f,.88f,.10f); line(.56f,.10f,.88f,.10f); line(.88f,.10f,.88f,.42f)
    }
}
