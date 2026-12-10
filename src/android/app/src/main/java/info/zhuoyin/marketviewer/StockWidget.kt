package info.zhuoyin.marketviewer

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.content.res.Configuration
import android.net.Uri
import android.os.*
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.ScaleXSpan
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.*
import kotlin.math.roundToInt

enum class WidgetSize { Small, Medium, Large }

data class Cell(val width: Int, val height: Int, val size: WidgetSize, val radius: Float = 24f) {
    val tier get() = when { width < 155 -> 0; width < 240 -> 1; width < 290 -> 2; else -> 3 }
    val header get() = size == WidgetSize.Large
    val compact get() = tier < 2
    val horizontal get() = if (if (size == WidgetSize.Small) width < 155 else width < 290)
        (.42f * radius).roundToInt().coerceIn(11, 13) else (.46f * radius).roundToInt().coerceIn(12, 15)
    private val base get() = (.29f * radius).roundToInt().coerceIn(7, 10)
    val top get() = if (header && height < 325) minOf(base, if (radius <= 28) 7 else 8) else base
    val bottom get() = top
    val headerHeight get() = if (header) 27.5f else 0f
    private fun available(extended: Boolean) = height - top - bottom - headerHeight - if (extended) 16.5f else 0f
    fun visibleRows(extended: Boolean) = ((available(extended) + .5f) / if (header) 37.5f else 32.5f).toInt().coerceAtLeast(1)
    fun rowHeight(extended: Boolean): Float {
        val count = visibleRows(extended)
        val exact = (available(extended) - (count-1)*.5f) / count
        if (header && exact > 39f) return 37f
        return kotlin.math.floor(2f*exact).coerceIn(0f,80f)/2f
    }
    val chartWidth get() = when (size) {
        WidgetSize.Small -> 28
        WidgetSize.Medium -> if (width < 330) 48 else 56
        WidgetSize.Large -> if (width < 330) 50 else 58
    }
    val chartHeight get() = when (size) {
        WidgetSize.Small -> 16
        WidgetSize.Medium -> if (width < 330) 18 else 20
        WidgetSize.Large -> if (width < 330) 19 else 21
    }
}

internal data class WidgetRows(val count: Int,val bodyPixels: Int,val extraPadding: Int) {
    fun height(index: Int): Int {
        val i = index.mod(count)
        return ((i+1)*bodyPixels.toFloat()/count).roundToInt() - (i*bodyPixels.toFloat()/count).roundToInt()
    }
}

private fun Cell.rowPixels(extended: Boolean,density: Float): WidgetRows {
    fun px(dp: Int) = (dp*density).roundToInt()
    val divider = (.5f*density).roundToInt().coerceAtLeast(1)
    val headerPixels = if (header) px(25) + divider + px(2) else 0
    val available = px(height)-px(top)-px(bottom)-headerPixels-(if (extended) px(16)+divider else 0)
    val count = visibleRows(extended)
    val dividers = (count-1)*divider
    val body = minOf((count*rowHeight(extended)*density).roundToInt(),available-dividers).coerceAtLeast(count)
    val extra = (available-body-dividers).coerceAtLeast(0)
    return WidgetRows(count, body, extra)
}

private fun Context.radiusDp(): Float = if (Build.VERSION.SDK_INT >= 31)
    (resources.getDimension(android.R.dimen.system_app_widget_background_radius)/resources.displayMetrics.density).takeIf { it > 0 }?.coerceIn(16f,32f) ?: 24f else 24f

private fun Context.px(dp: Int) = (dp * resources.displayMetrics.density).roundToInt()
fun Context.systemDark() = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
private fun updated(state: MarketState, locale: Locale): String = state.snapshot.quotes.filterKeys { key -> state.tickers.any { it.symbol == key } }
    .values.maxOfOrNull(Quote::fetched)?.let { Instant.ofEpochMilli(it).atZone(eastern).format(locale.dateFormat("EEE h:mm a")) }.orEmpty()

private fun Session.chineseTitle() = when (this) { Session.OVERNIGHT -> "夜盘"; Session.PRE_MARKET -> "盘前"; Session.AFTER_HOURS -> "盘后"; Session.REGULAR -> "盘中"; else -> "休市" }
internal val MarketSchedule.widgetDate get() =
    (if (session.active || session == Session.PAUSED) tradeDate else now.toLocalDate()).format(locale.dateFormat("MMM d"))

private fun Session.widgetLabel(short: Boolean) = when (this) {
    Session.OVERNIGHT -> if (short) "☾ Night" else "☾ Overnight"
    Session.PRE_MARKET -> "☀ Pre"
    Session.AFTER_HOURS -> "◐ Post"
    else -> label
}

private val MarketSchedule?.showWidgetCaption get() =
    this != null && (session != Session.REGULAR || window.early)

internal data class WidgetSessionLine(val tag: String, val price: String, val change: String?) {
    val displayText get() = text.replaceFirst("☀", "☀\uFE0E")
    val text = listOfNotNull(tag.takeIf(String::isNotEmpty), price, change).joinToString(" ")
}

internal fun sessionLine(quote: Quote?, schedule: MarketSchedule?, level: Int): WidgetSessionLine? {
    val print = quote.activePrint(schedule) ?: return null
    val change = print.percentFrom(quote)?.takeIf { level == 0 }?.let { formatChange(it,true) }
    return WidgetSessionLine(if (level >= 2) "" else print.session.glyph,formatPrice(print.price),change)
}

private fun WidgetSessionLine.styled(palette: Palette, session: Session, changeColor: Int) =
    SpannableString(displayText).apply {
        val tagEnd = if (tag.isEmpty()) length else indexOf(' ')
        setSpan(ForegroundColorSpan(session.tint(palette)), 0, tagEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        change?.let { setSpan(ForegroundColorSpan(changeColor), length - it.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
    }

internal fun widgetCaption(cell: Cell, market: MarketSchedule?, close: String, updated: String): Pair<String,String> {
    if (market == null) return close to updated
    val session = market.session
    val small = cell.size == WidgetSize.Small
    val large = cell.size == WidgetSize.Large
    val baseline = if (small && cell.tier == 0) close.removePrefix("Close · ").removePrefix("收盘 · ") else close
    val clock = "$updated ↻".trim()
    if (!session.active) {
        if (market.chinese) return market.reopenLine(true) to if (small) baseline else clock
        val next = market.compactStart
        val status = when {
            session == Session.PAUSED -> "Paused"
            market.holidayWeekend && small -> "Closed"
            market.holidayClosure && !(market.window.early && market.now.dayOfWeek == java.time.DayOfWeek.THURSDAY && !large) -> "Holiday"
            else -> "Closed"
        }
        val short = "$status · Starts $next"
        return when (cell.size) {
            WidgetSize.Small -> "$status · ${next.removeSuffix(" tonight").replace(" 9 PM"," 9p")}" to baseline
            WidgetSize.Medium -> short to clock
            WidgetSize.Large -> baseline to if (market.holidayClosure) short else market.reopenLine(true).removePrefix("Paused · ")
        }
    }
    if (market.window.early && session in setOf(Session.REGULAR,Session.PRE_MARKET)) {
        val end = market.timeLabel(market.window.close,"h:mm a")
        if (market.chinese) return when (cell.size) {
            WidgetSize.Small -> "提前收盘" to "$end 美东"
            WidgetSize.Medium -> "提前收盘 $end 美东" to clock
            WidgetSize.Large -> "提前收盘 · 常规时段至 $end" to ""
        }
        return when (cell.size) {
            WidgetSize.Small -> "Early close" to "$end ET"
            WidgetSize.Medium -> "Early close $end ET" to clock
            WidgetSize.Large -> "Early close · Regular ends $end" to ""
        }
    }
    val day = market.tradeDate.format(if (market.chinese && cell.tier < 3) market.compactDay else market.dayFormat)
    if (market.chinese) {
        val title = session.chineseTitle()
        return when (cell.size) {
            WidgetSize.Small -> "${session.glyph} $title" to baseline
            WidgetSize.Medium -> "${session.glyph} ${day}交易日 · $baseline" to clock
            WidgetSize.Large -> baseline to "${session.glyph} ${day}交易日"
        }
    }
    val post = session == Session.AFTER_HOURS
    val earlyPost = post && market.window.early
    val end = market.timeLabel(market.window.end,"h:mm a")
    return when (cell.size) {
        WidgetSize.Small -> {
            val tag = when {
                earlyPost -> "◐ Post · ${end.replace(":00","")}"
                cell.tier == 0 || (session == Session.OVERNIGHT && baseline.length >= "Close · Wed Sep 30".length) -> session.widgetLabel(true)
                else -> "${session.glyph} ${session.label}"
            }
            tag to baseline
        }
        WidgetSize.Medium -> {
            val tag = if (post) "◐ Post" else "${session.glyph} ${if (cell.tier < 3) market.widgetDate else day} trading day"
            val closeDate = if (!post && cell.tier < 3) baseline.removePrefix("Close · ") else baseline
            "$tag · $closeDate" to clock
        }
        WidgetSize.Large -> baseline to if (earlyPost) "◐ Ends $end ET"
            else "${session.glyph} $day trading day"
    }
}

open class StockWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = redraw(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = redraw(context)
    override fun onDisabled(context: Context) = redraw(context)
    private fun redraw(context: Context) {
        val app = context.applicationContext as MarketApplication
        val pending = goAsync()
        app.scope.launch {
            try {
                val state = app.store.state.first()
                WidgetRefresh.configure(app,state)
                updateAll(app, state)
            } finally { pending.finish() }
        }
    }

    companion object {
        val providers = listOf(SmallWidget::class.java, MediumWidget::class.java, LargeWidget::class.java)
        fun ids(context: Context): List<Int> {
            val manager = AppWidgetManager.getInstance(context)
            return providers.flatMap { manager.getAppWidgetIds(ComponentName(context, it)).toList() }
        }

        fun updateAll(context: Context, state: MarketState) {
            val manager = AppWidgetManager.getInstance(context)
            val dark = state.settings.theme.dark(context.systemDark())
            for (id in ids(context)) {
                val options = manager.getAppWidgetOptions(id)
                val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 132)
                val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140)
                val provider = manager.getAppWidgetInfo(id)?.provider ?: continue
                val size = WidgetSize.entries[providers.indexOfFirst { it.name == provider.className }.takeIf { it >= 0 } ?: continue]
                val fallback = Cell(width, height, size)
                val views = if (Build.VERSION.SDK_INT >= 31) {
                    val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty()
                    if (sizes.isEmpty()) frame(context, id, fallback, state, dark)
                    else RemoteViews(sizes.distinct().take(16).associateWith { frame(context, id, Cell(it.width.toInt(), it.height.toInt(), size), state, dark) })
                } else frame(context, id, fallback, state, dark)
                manager.updateAppWidget(id, views)
                manager.notifyAppWidgetViewDataChanged(id, R.id.ticker_list)
            }
        }

        fun frame(base: Context, id: Int?, bounds: Cell, state: MarketState, dark: Boolean): RemoteViews {
            val cell = bounds.copy(radius = base.radiusDp())
            val context = base.localized(state.settings.language)
            val locale = context.resources.configuration.locales[0]
            val p = Palette(dark)
            return RemoteViews(context.packageName, R.layout.widget).apply {
                setInt(R.id.card, "setBackgroundResource", if (dark) R.drawable.widget_dark else R.drawable.widget_light)
                val clock = (context.applicationContext as MarketApplication).clock
                val market = state.headerSchedule(clock)?.copy(locale = locale)
                val extended = market.showWidgetCaption
                val visibility = if (extended) View.VISIBLE else View.GONE
                setViewVisibility(R.id.caption_bar, visibility)
                setViewVisibility(R.id.caption_rule, visibility)
                val density = context.resources.displayMetrics.density
                val padding = cell.rowPixels(extended,density).extraPadding
                setViewPadding(R.id.content,context.px(cell.horizontal),context.px(cell.top)+padding/2,
                    context.px(cell.horizontal),context.px(cell.bottom)+padding-padding/2)
                if (Build.VERSION.SDK_INT >= 31) setViewLayoutMargin(R.id.short_indicator,RemoteViews.MARGIN_TOP,
                    maxOf(cell.top+16f,cell.radius),TypedValue.COMPLEX_UNIT_DIP)
                setViewVisibility(R.id.header, if (cell.header) View.VISIBLE else View.GONE)
                setViewVisibility(R.id.header_rule, if (cell.header) View.VISIBLE else View.GONE)
                setInt(R.id.header_rule, "setBackgroundColor", p.divider)
                for (indicator in listOf(R.id.short_indicator, R.id.tall_indicator)) {
                    val show = state.tickers.size > cell.visibleRows(extended) && ((indicator == R.id.tall_indicator) == cell.header)
                    setViewVisibility(indicator, if (show) View.VISIBLE else View.GONE)
                    setImageViewResource(indicator, if (dark) R.drawable.thumb_dark else R.drawable.thumb_light)
                }
                setTextViewText(R.id.date,market?.widgetDate ?: clock.instant().atZone(eastern).format(locale.dateFormat("MMM d")))
                val (left,right) = widgetCaption(cell,market,market?.let { state.closeLabel(it, compact = cell.tier < 3) } ?: "Close",updated(state,locale))
                setTextViewText(R.id.caption_left,left)
                setTextViewText(R.id.caption_right,right)
                setTextColor(R.id.caption_left,if (cell.header || market == null) p.secondary else market.session.tint(p))
                setTextColor(R.id.caption_right,if (cell.header && market != null) market.session.tint(p) else p.secondary)
                setInt(R.id.caption_rule,"setBackgroundColor",p.divider)
                setTextViewText(R.id.timestamp, if (cell.compact) "" else updated(state,locale))
                setTextViewText(R.id.widget_title,context.getString(R.string.stocks))
                setContentDescription(R.id.refresh,context.getString(R.string.refresh))
                setTextColor(R.id.widget_title, p.text)
                val session = market?.session
                setViewVisibility(R.id.session_tag, if (market.showWidgetCaption) View.VISIBLE else View.GONE)
                if (session != null) {
                    val early = market.window.early && session in setOf(Session.REGULAR,Session.PRE_MARKET)
                    val tag = if (early) market.timeLabel(market.window.close,"h:mm a") else if (!session.active) (if (session == Session.PAUSED) "Paused" else "Closed")
                        else if (cell.tier < 3) session.glyph else "${session.glyph} ${session.label}"
                    setTextViewText(R.id.session_tag,if (market.chinese && !early) "${session.glyph} ${session.title(context)}".trim() else tag)
                    setTextColor(R.id.session_tag,session.tint(p))
                    setInt(R.id.session_tag,"setBackgroundResource",R.drawable.session_tag)
                }
                listOf(R.id.date, R.id.timestamp).forEach { setTextColor(it, p.secondary) }
                setInt(R.id.refresh, "setColorFilter", p.secondary)
                if (id == null) return@apply
                setOnClickPendingIntent(R.id.caption_bar, WidgetRefresh.action(context, WidgetRefresh.MANUAL))
                setOnClickPendingIntent(R.id.refresh, WidgetRefresh.action(context, WidgetRefresh.MANUAL))
                val adapter = Intent(context, TickerService::class.java).apply {
                    data = Uri.parse("marketviewer://widget/$id/${cell.width}/${cell.height}/$dark/${state.settings.invert}/${locale.toLanguageTag()}")
                    putExtra("size", cell.size.name); putExtra("width", cell.width); putExtra("height", cell.height); putExtra("dark", dark)
                }
                setRemoteAdapter(R.id.ticker_list, adapter)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                // Keep a footer refresh out of the app task so finishing returns to the launcher.
                val tap = Intent(context, WidgetTapActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                setPendingIntentTemplate(R.id.ticker_list, PendingIntent.getActivity(context, id, tap, flags))
            }
        }

    }
}

internal class WidgetRowSet(base: Context, bounds: Cell, val state: MarketState, private val dark: Boolean) {
    private val cell = bounds.copy(radius = base.radiusDp())
    private val context = base.localized(state.settings.language)
    private val locale = context.resources.configuration.locales[0]
    private val p = Palette(dark)
    private val density = context.resources.displayMetrics.density
    private val clock = (base.applicationContext as MarketApplication).clock.let { java.time.Clock.fixed(it.instant(), it.zone) }
    private val market = state.headerSchedule(clock)
    private val rows = cell.rowPixels(market.showWidgetCaption, density)
    private val entries = state.tickers.map { ticker ->
        val quote = state.snapshot.availableQuote(ticker.symbol)
        WidgetEntry(ticker, quote, marketSchedule(ticker, quote?.venue ?: VenueInfo(), clock),
            if (cell.compact && quote == null) "—" else formatChange(quote?.percent, true))
    }
    private val fit = cell.fit(entries, density)

    fun row(position: Int): RemoteViews {
        val ticker = state.tickers.getOrNull(position)
        if (ticker == null) return RemoteViews(context.packageName, R.layout.widget_footer).apply {
            setInt(R.id.footer, "setMinimumHeight", context.px(if (cell.compact) 28 else 30))
            setTextColor(R.id.footer, p.secondary)
            val session = market?.session
            setTextViewText(R.id.footer, if (session == Session.CLOSED_WEEKEND || session == Session.CLOSED_HOLIDAY) context.getString(R.string.widget_footer_closed,updated(state,locale)) else if (cell.compact) "${updated(state,locale)} ↻" else context.getString(R.string.widget_footer_updated,updated(state,locale)))
            setOnClickFillInIntent(R.id.footer, Intent().putExtra("refresh", true))
        }
        val entry = entries[position]
        val quote = entry.quote
        val color = p.market(quote?.percent, state.settings.invert)
        val regularCap = when (color.family) {
            "green" -> if (dark) R.drawable.cap_dark_green else R.drawable.cap_light_green
            "red" -> if (dark) R.drawable.cap_dark_red else R.drawable.cap_light_red
            else -> if (dark) R.drawable.cap_dark_neutral else R.drawable.cap_light_neutral
        }
        val cap = when {
            !cell.compact -> regularCap
            quote == null && cell.tier == 0 -> 0
            color.family == "green" -> if (dark) R.drawable.small_dark_green else R.drawable.small_light_green
            color.family == "red" -> if (dark) R.drawable.small_dark_red else R.drawable.small_light_red
            else -> if (dark) R.drawable.small_dark_neutral else R.drawable.small_light_neutral
        }
        return RemoteViews(context.packageName, R.layout.widget_row).apply {
            val bodyHeight = rows.height(position)
            setInt(R.id.columns,"setMinimumHeight",bodyHeight)
            if (Build.VERSION.SDK_INT >= 31) setViewLayoutHeight(R.id.columns,bodyHeight.toFloat(),TypedValue.COMPLEX_UNIT_PX)
            setInt(R.id.rule, "setBackgroundColor", p.divider)
            setViewVisibility(R.id.rule, if ((position+1) % rows.count == 0) View.GONE else View.VISIBLE)
            val schedule = entry.schedule
            val style = fit.style
            val line = sessionLine(quote, schedule, fit.level)
            val print = quote.activePrint(schedule)
            val sessionText = if (line != null && schedule != null)
                line.styled(p, schedule.session, p.market(print?.percentFrom(quote),state.settings.invert).stroke) else null
            val company = ticker.name.takeIf { cell.header }
            val symbol = SpannableString(ticker.symbol)
            val symbolPaint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.DEFAULT_BOLD
                textSize = style.symbol * density
            }
            val symbolWidth = symbolPaint.measureText(ticker.symbol)
            if (symbolWidth > fit.symbolPx && symbolWidth > 0) {
                val scale = (fit.symbolPx / symbolWidth).coerceIn(.85f, 1f)
                symbol.setSpan(ScaleXSpan(scale), 0, symbol.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            setTextViewText(R.id.symbol, symbol)
            val sessionId = if (fit.stacked) R.id.stacked_quote else R.id.session_quote
            setViewVisibility(R.id.stacked_quote, if (fit.stacked) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.session_quote, if (!fit.stacked && fit.sessionPx > 0) View.VISIBLE else View.GONE)
            val gap = if (fit.stacked) 0 else context.px(style.symbolGap)
            setInt(sessionId, "setWidth", fit.sessionPx + gap)
            setViewPadding(sessionId, gap, 0, 0, 0)
            setTextViewText(sessionId, sessionText ?: "")
            setTextColor(sessionId, p.secondary)
            setTextViewText(R.id.company, company)
            setViewVisibility(R.id.company, if (company == null) View.GONE else View.VISIBLE)
            setTextViewText(R.id.price, formatPrice(quote?.price))
            setTextViewText(R.id.change, entry.change)
            setTextColor(R.id.symbol, p.text); setTextColor(R.id.company, p.secondary)
            setTextColor(R.id.price, if (quote == null) p.secondary else p.text)
            setTextColor(R.id.change, color.text)
            setInt(R.id.change, "setBackgroundResource", cap)
            setInt(R.id.change, "setWidth", fit.capPx)
            setInt(R.id.change, "setHeight", (style.capHeight * density).roundToInt())
            setViewPadding(R.id.price, 0, 0, 0, if (cell.header) (1.5f*density).toInt() else 0)
            setInt(R.id.price, "setWidth", fit.pricePx)
            val capPad = context.px(style.capPad)
            setViewPadding(R.id.change, capPad, 0, capPad, 0)
            setViewPadding(R.id.identity, 0, 0, context.px(style.chartGap), 0)
            setViewPadding(R.id.numbers, context.px(style.priceGap), 0, 0, 0)
            listOf(R.id.symbol to style.symbol, sessionId to style.session, R.id.company to 10.5f,
                R.id.price to style.price, R.id.change to style.change)
                .forEach { (id, size) -> setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, size) }
            setImageViewBitmap(R.id.chart, Sparkline.bitmap(style.sparkWidth, style.sparkHeight,
                density, quote, p, state.settings.invert))
            setOnClickFillInIntent(R.id.item, Intent().putExtra("symbol", ticker.symbol))
        }
    }
}

class SmallWidget : StockWidget()
class MediumWidget : StockWidget()
class LargeWidget : StockWidget()

class TickerService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val cell = Cell(intent.getIntExtra("width", 132), intent.getIntExtra("height", 140), WidgetSize.valueOf(requireNotNull(intent.getStringExtra("size"))))
        val dark = intent.getBooleanExtra("dark", systemDark())
        return object : RemoteViewsFactory {
            private val loading = WidgetRowSet(this@TickerService, cell, MarketState(tickers = listOf(Ticker("…", ""))), dark)
            @Volatile private var dataset = loading
            override fun onDataSetChanged() {
                val state = runBlocking { (application as MarketApplication).store.state.first() }
                dataset = WidgetRowSet(this@TickerService, cell, state, dark)
            }
            override fun onCreate() = onDataSetChanged()
            override fun onDestroy() {}
            override fun getCount() = dataset.state.tickers.let { it.size + if (cell.header && it.isNotEmpty()) 0 else 1 }
            override fun getViewAt(position: Int) = dataset.row(position)
            override fun getLoadingView() = loading.row(0)
            override fun getViewTypeCount() = 2
            override fun getItemId(position: Int) = dataset.state.tickers.getOrNull(position)?.symbol?.fold(17L) { id, c -> id * 31 + c.code } ?: -1L
            override fun hasStableIds() = true
        }
    }
}

class WidgetTapActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra("refresh", false)) WidgetRefresh.enqueue(this, -1)
        else startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }
}
