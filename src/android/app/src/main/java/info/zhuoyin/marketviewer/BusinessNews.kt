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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun NewsHeader(modifier: Modifier, close: (() -> Unit)?) {
    val p = LocalPalette.current
    Column(modifier) {
        Spacer(Modifier.fillMaxWidth().height(.5.dp).background(Color(p.text).copy(alpha = .10f)))
        Spacer(Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).size(36.dp, 5.dp)
            .background(Color(p.text).copy(alpha = .26f), CircleShape))
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label("Business News", 22, p.text, weight = FontWeight.Bold)
                Label("From Yahoo Finance", 13, p.secondary)
            }
            Label("yahoo!", 14, p.yahoo, weight = FontWeight.ExtraBold)
            Label("finance", 14, p.secondary, weight = FontWeight.Medium)
            if (close != null) IconButton(onClick = close) { Label("×", 22, p.secondary) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(state: MarketState, busy: Boolean, refresh: () -> Unit, close: () -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableStateOf("All") }
    val filters = listOf("All") + state.tickers.map { it.symbol }.filter { symbol -> state.snapshot.news.any { symbol in it.symbols } }
    val filter = selected.takeIf { it in filters } ?: "All"
    val articles = state.snapshot.news.filter { filter == "All" || filter in it.symbols }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(p.surface), dragHandle = null, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(.88f)) {
            Column {
                NewsHeader(Modifier.fillMaxWidth().padding(bottom = 12.dp), close)
                if (filters.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    filters.forEach { symbol ->
                        val active = filter == symbol
                        Box(Modifier.clip(CircleShape).background(Color(if (active) p.text else p.elevated)).clickable { selected = symbol }
                            .height(28.dp).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Label(symbol, 12, if (active) p.canvas else p.secondary)
                        }
                    }
                }
                HorizontalDivider(thickness = .5.dp, color = Color(p.divider))
                if (state.snapshot.newsFailed || (!busy && state.snapshot.news.isEmpty())) {
                    TextButton(onClick = refresh) { Text(if (state.snapshot.news.isEmpty()) "Unable to load Business News · Retry" else "Showing saved news · Retry") }
                }
                LazyColumn {
                    if (busy && state.snapshot.news.isEmpty()) items(4) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LoadingBar(Modifier.size(90.dp, 12.dp)); LoadingBar(Modifier.fillMaxWidth(.8f).height(18.dp))
                        }
                    }
                    items(articles, key = Article::link) { article ->
                        Row(Modifier.fillMaxWidth().clickable {
                            val uri = Uri.parse(article.link)
                            try {
                                val toolbar = CustomTabColorSchemeParams.Builder().setToolbarColor(p.surface).build()
                                CustomTabsIntent.Builder().setDefaultColorSchemeParams(toolbar)
                                    .setColorScheme(if (p.dark) CustomTabsIntent.COLOR_SCHEME_DARK else CustomTabsIntent.COLOR_SCHEME_LIGHT)
                                    .setShowTitle(true).setUrlBarHidingEnabled(true).setShareState(CustomTabsIntent.SHARE_STATE_ON)
                                    .build().launchUrl(context, uri)
                            } catch (_: ActivityNotFoundException) {
                                try { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                catch (_: ActivityNotFoundException) { scope.launch {
                                    if (snack.showSnackbar("No browser app found", "Copy link") == SnackbarResult.ActionPerformed)
                                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Article", article.link))
                                } }
                            }
                        }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Label(listOf(article.publisher, if (article.time > 0) age(article.time * 1000) else "").filter(String::isNotBlank).joinToString(" · "),
                                    12, p.secondary)
                                Label(article.title, 16, p.text, Modifier.padding(top = 4.dp), FontWeight.SemiBold, 3)
                                val symbols = article.symbols.filter { key -> state.tickers.any { it.symbol == key } }.take(2)
                                if (symbols.isNotEmpty()) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    symbols.forEach { symbol ->
                                        val value = state.snapshot.quotes[symbol]?.percent
                                        val color = p.market(value, state.settings.invert)
                                        Label(if (value == null) symbol else "$symbol ${formatChange(value, true)}",
                                            11, color.stroke, Modifier.background(Color(color.fill).copy(alpha = .14f), RoundedCornerShape(5.dp))
                                                .padding(horizontal = 5.dp, vertical = 2.dp), FontWeight.Medium)
                                    }
                                }
                            }
                            var imageFailed by remember(article.image) { mutableStateOf(false) }
                            if (article.image != null && !imageFailed) AsyncImage(model = article.image, contentDescription = null,
                                modifier = Modifier.padding(start = 12.dp).size(76.dp).clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop, onError = { imageFailed = true })
                        }
                        Rule()
                    }
                }
            }
            SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
        }
    }
}
