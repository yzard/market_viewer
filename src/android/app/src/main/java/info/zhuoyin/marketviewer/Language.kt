package info.zhuoyin.marketviewer

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.staticCompositionLocalOf
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.Serializable

@Serializable
enum class Language { System, English, Chinese;
    fun resolve(device: Locale): Locale =
        if (this == Chinese || this == System && device.language == "zh") Locale.SIMPLIFIED_CHINESE else Locale.US
}

internal fun Context.localized(language: Language): Context {
    val config = Configuration(resources.configuration)
    config.setLocale(language.resolve(config.locales[0]))
    return createConfigurationContext(config)
}

internal val LocalAppLocale = staticCompositionLocalOf { Locale.US }

internal fun Locale.dateFormat(pattern: String): DateTimeFormatter {
    val selected = if (language != "zh") pattern else when (pattern) {
        "MMMM d", "MMM d" -> "M月d日"
        "EEE MMM d" -> "M月d日 E"
        "EEE h:mm a z" -> "E HH:mm z"
        "EEE h:mm a" -> "E HH:mm"
        "h:mm:ss a" -> "HH:mm:ss"
        "h:mm a", "h a", "h:mm" -> "HH:mm"
        "MMM d h:mm a" -> "M月d日 HH:mm"
        "MMM d, yyyy" -> "yyyy年M月d日"
        "MMM" -> "M月"
        else -> pattern
    }
    return DateTimeFormatter.ofPattern(selected, this)
}

internal fun ChartRange.title(ctx: Context) = ctx.getString(listOf(R.string.range_1d, R.string.range_1w,
    R.string.range_1m, R.string.range_3m, R.string.range_1y, R.string.range_5y)[ordinal])

internal fun Session.title(ctx: Context) = ctx.getString(when (this) {
    Session.OVERNIGHT -> R.string.session_overnight
    Session.PRE_MARKET -> R.string.session_pre_market
    Session.REGULAR -> R.string.session_regular
    Session.AFTER_HOURS -> R.string.session_after_hours
    Session.PAUSED -> R.string.session_paused
    else -> R.string.session_closed
})
