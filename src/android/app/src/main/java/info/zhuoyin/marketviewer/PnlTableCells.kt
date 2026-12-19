package info.zhuoyin.marketviewer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs

private val zhDate = DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.SIMPLIFIED_CHINESE)
private val zhDateCompact = DateTimeFormatter.ofPattern("yy/MM/dd", Locale.SIMPLIFIED_CHINESE)
private val enDate = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
private val enDateCompact = DateTimeFormatter.ofPattern("M/d/yy", Locale.US)

/** Display candidates, widest first, for the auto-shrink ladder. */
internal fun openDateTexts(date: LocalDate?, today: LocalDate, chinese: Boolean, todayLabel: String): List<String> = when {
    date == null -> listOf("—")
    date == today -> listOf(todayLabel)
    chinese -> listOf(date.format(zhDate), date.format(zhDateCompact))
    else -> listOf(date.format(enDate), date.format(enDateCompact))
}

/** Full spoken date for TalkBack. */
internal fun openDateSpoken(date: LocalDate, chinese: Boolean): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
        .withLocale(if (chinese) Locale.SIMPLIFIED_CHINESE else Locale.US))

internal fun gainPercent(value: Double?) = when {
    value == null -> "—"
    abs(value) >= 1000 -> String.format(Locale.ROOT, "%+,.0f%%", value)
    else -> formatChange(value, true)
}

private fun shares(value: Double, digits: Int) = NumberFormat.getNumberInstance(Locale.US).apply {
    maximumFractionDigits = digits
}.format(value)

internal fun PnlColumn.formats(value: Double?, currency: String, chinese: Boolean): List<String> {
    if (value == null) return listOf("—")
    val magnitude = abs(value)
    val price = this == PnlColumn.AVG_COST || this == PnlColumn.PRICE
    val pct = this in listOf(PnlColumn.TODAY_PCT, PnlColumn.YTD_PCT, PnlColumn.OPEN_PCT)
    val signed = !price && this != PnlColumn.MARKET_VALUE && !taxAmount
    val values = mutableListOf(when {
        this == PnlColumn.SHARES -> shares(value, 6)
        pct -> gainPercent(value)
        else -> money(value, currency, signed, if (price && magnitude < 1) 4 else 2)
    })
    when {
        this == PnlColumn.SHARES -> listOf(4, 2, 0).forEach { values.add(shares(value, it)) }
        pct && magnitude >= 100 -> values.add(String.format(Locale.ROOT, "%+,.0f%%", value))
        price || (!pct && chinese && magnitude in 1000.0..9999.99) -> values.add(money(value, currency, signed, 0))
    }
    val (scale, suffix) = when {
        chinese && magnitude >= 1e8 -> 1e8 to "亿"
        chinese && magnitude >= 1e4 -> 1e4 to "万"
        !chinese && magnitude >= 1e9 -> 1e9 to "B"
        !chinese && magnitude >= 1e6 -> 1e6 to "M"
        !chinese && magnitude >= 1e3 -> 1e3 to "K"
        else -> return values.distinct()
    }
    val compact = value / scale
    when {
        this == PnlColumn.SHARES -> values.add(shares(compact, 2) + suffix)
        pct && magnitude >= 1e4 -> values.add(String.format(Locale.ROOT, "%+.0f", compact) + suffix + "%")
        !pct -> values.add(money(compact, currency, signed, if (suffix == "K" && magnitude >= 1e5) 1 else 2) + suffix)
    }
    return values.distinct()
}

@Composable
internal fun FitText(
    texts: List<String>,
    base: Float,
    weight: FontWeight,
    color: Int,
    spoken: String? = null,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.End,
) {
    val style = TextStyle(fontWeight = weight, fontFeatureSettings = "tnum")
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier, contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.CenterEnd) {
        val width = constraints.maxWidth
        val (text, size) = remember(texts, width, measurer, base, style) {
            for (candidate in texts) {
                for (step in (base * 2).toInt() downTo 19) {
                    val sp = (step / 2f).sp
                    val measured = measurer.measure(candidate, style.copy(fontSize = sp), softWrap = false,
                        constraints = Constraints(maxWidth = width), maxLines = 1)
                    if (!measured.hasVisualOverflow && measured.multiParagraph.maxIntrinsicWidth <= width)
                        return@remember candidate to sp
                }
            }
            texts.last() to 9.5.sp
        }
        val textMod = Modifier.fillMaxWidth().clipToBounds()
            .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier)
        BasicText(text, textMod,
            style = style.copy(fontSize = size, color = Color(color), textAlign = align),
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun HoldingCell(col: PnlColumn, line: PortfolioLine, invert: Boolean, loading: Boolean, waitingYear: Boolean) {
    val h = line.holding
    val p = LocalPalette.current
    val caption = if (line.isDetail) p.lotCaption else p.secondary
    val locale = LocalAppLocale.current
    val ctx = LocalContext.current
    if (col == PnlColumn.OPEN_DATE) {
        val chinese = locale.language == "zh"
        val todayLabel = ctx.getString(R.string.pnl_open_date_today)
        val texts = remember(h.openDate, h.date, chinese, todayLabel) { openDateTexts(h.openDate, h.date, chinese, todayLabel) }
        val spoken = ctx.getString(col.label) + ", " + when (val d = h.openDate) {
            null -> ctx.getString(R.string.pnl_unavailable_a11y)
            h.date -> todayLabel + ", " + openDateSpoken(d, chinese)
            else -> openDateSpoken(d, chinese)
        }
        FitText(texts, base = 13f, FontWeight.Medium,
            color = if (h.openDate == null) p.market(null, false).stroke else caption, spoken)
        return
    }
    val raw = line.value(col)
    if (raw == null && (loading || waitingYear && col in listOf(PnlColumn.YTD_PNL, PnlColumn.YTD_PCT))) {
        LoadingBar(Modifier.size(44.dp, 13.dp))
        return
    }
    val currency = if (col.taxAmount) "USD" else h.currency
    val texts = remember(col, raw, currency, locale) { col.formats(raw, currency, locale.language == "zh") }
    val gain = when (col) {
        PnlColumn.TODAY_PNL, PnlColumn.TODAY_PCT -> h.today
        PnlColumn.YTD_PNL, PnlColumn.YTD_PCT -> h.ytd
        PnlColumn.OPEN_PNL, PnlColumn.OPEN_PCT -> h.open
        else -> null
    }
    val color = when {
        raw == null -> p.market(null, invert).stroke
        col == PnlColumn.MARKET_VALUE || col.taxAmount -> if (line.isDetail) p.lotValue else p.text
        gain == null || gain.amount == 0.0 -> caption
        else -> p.market(gain.amount, invert).stroke
    }
    val bold = !line.isDetail && col.ordinal >= PnlColumn.MARKET_VALUE.ordinal
    val base = if (bold && col !in listOf(PnlColumn.TODAY_PCT, PnlColumn.YTD_PCT, PnlColumn.OPEN_PCT)) 13.5f else 13f
    val direction = when {
        raw == null || gain == null || gain.amount == 0.0 -> ""
        gain.amount > 0.0 -> ctx.getString(R.string.pnl_up) + " "
        else -> ctx.getString(R.string.pnl_down) + " "
    }
    val spoken = ctx.getString(col.label) + ", " + direction +
        if (raw == null) ctx.getString(R.string.pnl_unavailable_a11y) else texts.first()
    FitText(texts, base, if (bold) FontWeight.SemiBold else FontWeight.Medium, color, spoken)
}
