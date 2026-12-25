package info.zhuoyin.marketviewer

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.content.res.Configuration
import android.net.Uri
import android.os.*
import android.graphics.Bitmap
import android.graphics.Canvas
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
    private fun available(extended: Boolean) = height - top - bottom - headerHeight - if (header && extended) 16.5f else 0f
    fun visibleRows(extended: Boolean) = ((available(extended) + .5f) / if (header) 33.5f else 28.5f).toInt()
        .coerceIn(1, if (size == WidgetSize.Small) 5 else Int.MAX_VALUE)
    fun rowHeight(extended: Boolean): Float {
        val count = visibleRows(extended)
        val exact = (available(extended) - (count-1)*.5f) / count
        val snapped = kotlin.math.floor(2f * exact).coerceAtLeast(0f) / 2f
        return if (size == WidgetSize.Small) snapped else minOf(40f, snapped)
    }
    val chartWidth get() = when (size) {
        WidgetSize.Small -> 28
        WidgetSize.Medium -> if (width < 330) 48 else 54
        WidgetSize.Large -> if (width < 330) 50 else 56
    }
    val chartHeight get() = when (size) {
        WidgetSize.Small -> 15
        WidgetSize.Medium -> if (width < 330) 17 else 18
        WidgetSize.Large -> if (width < 330) 18 else 19
    }
}

internal data class WidgetRows(val count: Int,val bodyPixels: Int,val extraPadding: Int, val evenDivider: Int) {
    fun height(index: Int): Int {
        val i = index.mod(count)
        val total = bodyPixels + evenDivider * (count - 1)
        val pitch = ((i + 1) * total.toFloat() / count).roundToInt() - (i * total.toFloat() / count).roundToInt()
        return pitch - if (i < count - 1) evenDivider else 0
    }
}

private fun Cell.rowPixels(extended: Boolean,density: Float): WidgetRows {
    fun px(dp: Int) = (dp*density).roundToInt()
    val divider = (.5f*density).roundToInt().coerceAtLeast(1)
    val headerPixels = if (header) px(25) + divider + px(2) else 0
    val available = px(height)-px(top)-px(bottom)-headerPixels-(if (header && extended) px(16)+divider else 0)
    val count = visibleRows(extended)
    val dividers = (count-1)*divider
    val body = minOf((count*rowHeight(extended)*density).roundToInt(),available-dividers).coerceAtLeast(count)
    val extra = (available-body-dividers).coerceAtLeast(0)
    return WidgetRows(count, body, extra, if (size == WidgetSize.Small && rowHeight(extended) > 35f) divider else 0)
}

private fun Context.radiusDp(): Float = if (Build.VERSION.SDK_INT >= 31)
    (resources.getDimension(android.R.dimen.system_app_widget_background_radius)/resources.displayMetrics.density).takeIf { it > 0 }?.coerceIn(16f,32f) ?: 24f else 24f

private fun Context.px(dp: Int) = (dp * resources.displayMetrics.density).roundToInt()
fun Context.systemDark() = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
private fun updated(state: MarketState, locale: Locale): String = state.snapshot.quotes.filterKeys { key -> state.tickers.any { it.symbol == key } }
    .values.maxOfOrNull(Quote::fetched)?.let { Instant.ofEpochMilli(it).atZone(eastern).format(locale.dateFormat("EEE h:mm a")) }.orEmpty()

internal val MarketSchedule.widgetDate get() =
    (if (session.active || session == Session.PAUSED) tradeDate else now.toLocalDate()).format(locale.dateFormat("MMM d"))

private val MarketSchedule?.showWidgetCaption get() =
    this != null && (session != Session.REGULAR || window.early)

internal data class WidgetSessionLine(val session: Session, val price: String, val change: String?) {
    val text = listOfNotNull(price, change).joinToString(" ")
}

internal fun sessionLine(quote: Quote?, schedule: MarketSchedule?, level: Int): WidgetSessionLine? {
    val print = quote.activePrint(schedule) ?: return null
    val change = print.percentFrom(quote)?.takeIf { level == 0 }?.let { formatChange(it, true) }
    return WidgetSessionLine(print.session, formatPrice(print.price), change)
}

private fun WidgetSessionLine.styled(changeColor: Int) = SpannableString(text).apply {
    change?.let { setSpan(ForegroundColorSpan(changeColor), length - it.length, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
}

internal fun widgetCaption(cell: Cell, market: MarketSchedule, close: String, updated: String): Pair<String, String> {
    val session = market.session
    if (!session.active) {
        if (market.chinese) return market.reopenLine(true) to "$updated ↻".trim()
        val status = if (session == Session.PAUSED) "Paused" else if (market.holidayClosure) "Holiday" else "Closed"
        return close to if (market.holidayClosure) "$status · Starts ${market.compactStart}"
            else market.reopenLine(true).removePrefix("Paused · ")
    }
    if (market.window.early && session in setOf(Session.REGULAR, Session.PRE_MARKET)) {
        val end = market.timeLabel(market.window.close, "h:mm a")
        return (if (market.chinese) "提前收盘 · 常规时段至 $end" else "Early close · Regular ends $end") to ""
    }
    val day = market.tradeDate.format(if (market.chinese && cell.tier < 3) market.compactDay else market.dayFormat)
    if (market.chinese) return close to "${session.glyph} ${day}交易日"
    return close to if (session == Session.AFTER_HOURS && market.window.early)
        "◐ Ends ${market.timeLabel(market.window.end, "h:mm a")} ET" else "${session.glyph} $day trading day"
}

internal fun orientationCells(size: WidgetSize, minW: Int, maxW: Int, minH: Int, maxH: Int): Pair<Cell, Cell> {
    val widths = listOf(minW, maxW).filter { it >= 60 }.ifEmpty { listOf(if (size == WidgetSize.Small) 132 else 268) }
    val heights = listOf(minH, maxH).filter { it >= 60 }.ifEmpty { listOf(if (size == WidgetSize.Large) 292 else 140) }
    return Cell(widths.min(), heights.max(), size) to Cell(widths.max(), heights.min(), size)
}

private fun Bundle.reportedSizes() = if (Build.VERSION.SDK_INT >= 31)
    getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty() else emptyList()

internal fun Bundle.sizeKeys(portrait: Cell, landscape: Cell): List<SizeF> {
    val reported = reportedSizes().filter { it.width >= 60f && it.height >= 60f }.distinct()
    if (reported.isEmpty()) return emptyList()
    val keys = reported.toMutableList()
    val hasWidth = maxOf(getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)) >= 60
    val hasHeight = maxOf(getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT), getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)) >= 60
    if (hasWidth && hasHeight) {
        for (cell in listOf(portrait, landscape)) {
            val similarWidth = keys.filter { kotlin.math.abs(it.width - cell.width) <= 3 }
            if (cell.height >= reported.minOf { it.height } && similarWidth.none { cell.height <= it.height + 3 })
                keys.add(SizeF(cell.width.toFloat(), cell.height.toFloat()))
        }
    }
    return keys.take(16)
}

private val Context.debugWidget get() = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0

private inline fun Context.logWidgetSize(trigger: String, id: Int, provider: String, options: Bundle, resolved: () -> String) {
    if (debugWidget) android.util.Log.d("MVWidgetSize", "trigger=$trigger id=$id provider=$provider orientation=${resources.configuration.orientation} " +
        "dpi=${resources.displayMetrics.densityDpi} radius=${radiusDp()} min=${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)}x${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)} " +
        "max=${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)}x${options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)} sizes=${options.reportedSizes()} ${resolved()}")
}

open class StockWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = redraw(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        context.logWidgetSize("optionsChanged", id, javaClass.simpleName, options) { "" }
        redraw(context)
    }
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
                val provider = manager.getAppWidgetInfo(id)?.provider ?: continue
                val size = WidgetSize.entries[providers.indexOfFirst { it.name == provider.className }.takeIf { it >= 0 } ?: continue]
                val (portrait, landscape) = orientationCells(size,
                    options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH),
                    options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT))
                val keys = options.sizeKeys(portrait, landscape)
                fun cell(key: SizeF) = Cell(key.width.roundToInt(), key.height.roundToInt(), size)
                fun view(cell: Cell) = frame(context, id, cell, state, dark)
                context.logWidgetSize("updateAll", id, provider.shortClassName, options) {
                    val extended = state.headerSchedule((context.applicationContext as MarketApplication).clock).showWidgetCaption
                    val resolved = keys.map(::cell).ifEmpty { listOf(portrait, landscape).distinct() }
                    resolved.joinToString(prefix = "resolved=[", postfix = "]") { bounds ->
                        val actual = bounds.copy(radius = context.radiusDp())
                        "${actual.width}x${actual.height}->${actual.visibleRows(extended)}x${actual.rowHeight(extended)}dp"
                    }
                }
                val views = if (Build.VERSION.SDK_INT >= 31 && keys.isNotEmpty())
                    RemoteViews(keys.associateWith { view(cell(it)) })
                else if (portrait == landscape) view(portrait) else RemoteViews(view(landscape), view(portrait))
                manager.updateAppWidget(id, views)
                manager.notifyAppWidgetViewDataChanged(id, R.id.ticker_list)
            }
        }

        fun frame(base: Context, id: Int?, bounds: Cell, state: MarketState, dark: Boolean): RemoteViews {
            val cell = bounds.copy(radius = base.radiusDp())
            val context = base.localized(state.settings.language)
            val locale = context.resources.configuration.locales[0]
            val p = Palette(dark)
            val small = cell.size == WidgetSize.Small
            return RemoteViews(context.packageName, if (small) R.layout.widget_small_frame else R.layout.widget).apply {
                val background = if (dark) R.drawable.widget_dark else R.drawable.widget_light
                setInt(R.id.card, "setBackgroundResource", if (small) 0 else background)
                if (small) {
                    setInt(R.id.small_frame, "setBackgroundResource", background)
                    setInt(R.id.height_anchor, "setHeight", context.px(cell.height))
                }
                val clock = (context.applicationContext as MarketApplication).clock
                val market = state.headerSchedule(clock)?.copy(locale = locale)
                val extended = market.showWidgetCaption
                val visibility = if (cell.header && extended) View.VISIBLE else View.GONE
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
                if (cell.header && market != null) {
                    val (left, right) = widgetCaption(cell, market, state.closeLabel(market, compact = cell.tier < 3), updated(state, locale))
                    setTextViewText(R.id.caption_left, left)
                    setTextViewText(R.id.caption_right, right)
                    setTextColor(R.id.caption_left, p.secondary)
                    setTextColor(R.id.caption_right, market.session.tint(p))
                }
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
                if (cell.header) {
                    val refresh = WidgetRefresh.action(context, WidgetRefresh.MANUAL)
                    setOnClickPendingIntent(R.id.caption_bar, refresh)
                    setOnClickPendingIntent(R.id.refresh, refresh)
                }
                val adapter = Intent(context, TickerService::class.java).apply {
                    data = Uri.parse("marketviewer://widget/$id/${cell.width}/${cell.height}/${context.resources.displayMetrics.densityDpi}/$dark/${state.settings.invert}/${locale.toLanguageTag()}")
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

internal class WidgetRowSet(base: Context, bounds: Cell, private val state: MarketState, private val dark: Boolean) {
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
    private val fit = cell.fit(entries, density).also { chosen ->
        if (base.debugWidget) android.util.Log.d("MVWidgetSize",
            "trigger=fit cell=$cell rows=${rows.count} scale=${String.format(Locale.US, "%.2f", chosen.scale)} " +
                "change=${chosen.style.showSessionChange} gap=${String.format(Locale.US, "%.1f", chosen.gapDp)}dp " +
                "sym=${chosen.style.symbol} price=${chosen.style.price} spark=${chosen.style.sparkWidth}x${chosen.style.sparkHeight}")
    }

    private val icons = entries.mapNotNull { it.quote.activePrint(it.schedule)?.session }.distinct().associateWith { session ->
        val size = (fit.style.icon * density).roundToInt()
        val bitmap = Bitmap.createBitmap(context.resources.displayMetrics, size, size, Bitmap.Config.ARGB_8888)
        val drawable = requireNotNull(context.getDrawable(requireNotNull(session.icon))).mutate()
        drawable.setBounds(0, 0, size, size)
        drawable.setTint(session.tint(p))
        drawable.draw(Canvas(bitmap))
        bitmap
    }
    val count get() = entries.size.coerceAtLeast(1)
    fun itemId(position: Int) = entries.getOrNull(position)?.ticker?.symbol?.fold(17L) { id, c -> id * 31 + c.code } ?: -1L

    fun row(position: Int): RemoteViews {
        if (entries.isEmpty()) return RemoteViews(context.packageName, R.layout.widget_footer).apply {
            setInt(R.id.footer, "setMinimumHeight", context.px(if (cell.compact) 28 else 30))
            setTextColor(R.id.footer, p.secondary)
            val session = market?.session
            setTextViewText(R.id.footer, if (session == Session.CLOSED_WEEKEND || session == Session.CLOSED_HOLIDAY) context.getString(R.string.widget_footer_closed,updated(state,locale)) else if (cell.compact) "${updated(state,locale)} ↻" else context.getString(R.string.widget_footer_updated,updated(state,locale)))
            setOnClickFillInIntent(R.id.footer, Intent().putExtra("refresh", true))
        }
        val entry = entries[position]
        val ticker = entry.ticker
        val quote = entry.quote
        val color = p.market(quote?.percent, state.settings.invert)
        val regularCap = when (color.family) {
            "green" -> if (dark) R.drawable.cap_dark_green else R.drawable.cap_light_green
            "red" -> if (dark) R.drawable.cap_dark_red else R.drawable.cap_light_red
            else -> if (dark) R.drawable.cap_dark_neutral else R.drawable.cap_light_neutral
        }
        val cap = when {
            !cell.compact || (fit.style.capHeight >= 15.5f && (quote != null || cell.tier != 0)) -> regularCap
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
            val line = sessionLine(quote, schedule, style.sessionLevel)
            val print = quote.activePrint(schedule)
            val sessionText = line?.styled(p.market(print?.percentFrom(quote), state.settings.invert).stroke)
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
            val column = if (fit.stacked) R.id.stacked_row else R.id.session_col
            val icon = if (fit.stacked) R.id.stacked_icon else R.id.session_icon
            setViewVisibility(R.id.stacked_row, if (fit.stacked) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.session_col, if (!fit.stacked && fit.sessionPx > 0) View.VISIBLE else View.GONE)
            val gap = if (fit.stacked) 0 else context.px(style.symbolGap)
            setInt(column, "setMinimumWidth", fit.sessionPx + gap)
            setViewPadding(column, gap, 0, 0, 0)
            setViewVisibility(icon, if (line == null) View.GONE else View.VISIBLE)
            if (line != null) setImageViewBitmap(icon, icons.getValue(line.session))
            setContentDescription(icon, line?.session?.title(context))
            setViewPadding(icon, 0, 0, (style.iconGap * density).roundToInt(), 0)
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
            setViewPadding(R.id.price, 0, 0, 0, (fit.style.pricePad * density).roundToInt())
            setInt(R.id.price, "setWidth", fit.pricePx)
            val capPad = context.px(style.capPad)
            setViewPadding(R.id.change, capPad, 0, capPad, 0)
            setViewPadding(R.id.identity, 0, 0, context.px(style.chartGap), 0)
            setViewPadding(R.id.numbers, context.px(style.priceGap), 0, 0, 0)
            listOf(R.id.symbol to style.symbol, sessionId to style.session, R.id.company to 9.5f,
                R.id.price to style.price, R.id.change to style.change)
                .forEach { (id, size) -> setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, size) }
            setImageViewBitmap(R.id.chart, Sparkline.bitmap(style.sparkWidth, style.sparkHeight,
                density, quote, schedule, p, state.settings.invert))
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
        if (debugWidget) android.util.Log.d("MVWidgetSize", "trigger=factory cell=$cell dpi=${resources.displayMetrics.densityDpi} rows=${cell.copy(radius = radiusDp()).visibleRows(true)}")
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
            override fun getCount() = dataset.count
            override fun getViewAt(position: Int): RemoteViews? {
                val current = dataset
                return if (position in 0 until current.count) current.row(position) else null
            }
            override fun getLoadingView() = loading.row(0)
            override fun getViewTypeCount() = 2
            override fun getItemId(position: Int) = dataset.itemId(position)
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
