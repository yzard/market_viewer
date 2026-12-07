package info.zhuoyin.marketviewer

import android.util.Log
import java.io.IOException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

internal class SessionCookies : CookieJar {
    private val cookies = mutableListOf<Cookie>()

    @Synchronized override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        for (cookie in cookies) {
            this.cookies.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
            if (cookie.expiresAt > System.currentTimeMillis()) this.cookies.add(cookie)
        }
    }

    @Synchronized override fun loadForRequest(url: HttpUrl): List<Cookie> {
        cookies.removeAll { it.expiresAt <= System.currentTimeMillis() }
        return cookies.filter { it.matches(url) }
    }

    @Synchronized fun clear() = cookies.clear()
}

internal class YahooSessionUnavailable : IOException("Yahoo session temporarily unavailable")

internal class HttpFailure(val status: Int, val retryMillis: Long) : IOException("Finance service returned HTTP $status")

private const val SOURCE_LOG = "MarketSources"

internal val marketHttp = OkHttpClient.Builder()
    .connectTimeout(5, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS)
    .callTimeout(20, TimeUnit.SECONDS).retryOnConnectionFailure(false)
    .addInterceptor { chain ->
        val request = chain.request().newBuilder().header("User-Agent",
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36").build()
        val response = chain.proceed(request)
        if (Log.isLoggable(SOURCE_LOG, Log.DEBUG)) {
            Log.d(SOURCE_LOG, "${request.url.host}${request.url.encodedPath} HTTP ${response.code}")
        }
        response
    }.build()

internal suspend fun OkHttpClient.get(url: HttpUrl): String = kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
    val call = newCall(Request.Builder().url(url).build())
    continuation.invokeOnCancellation { call.cancel() }
    call.enqueue(object : okhttp3.Callback {
        override fun onFailure(call: okhttp3.Call,error: IOException) {
            continuation.resumeWith(Result.failure(error))
        }
        override fun onResponse(call: okhttp3.Call,response: okhttp3.Response) {
            val result = try { Result.success(response.use(::readBody)) }
                catch (error: IOException) { Result.failure(error) }
            continuation.resumeWith(result)
        }
    })
}

private fun readBody(response: okhttp3.Response): String {
    if (!response.isSuccessful) {
        val header = response.header("Retry-After").orEmpty()
        val seconds = header.toLongOrNull() ?: try {
            ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toEpochSecond() - System.currentTimeMillis() / 1000
        } catch (_: DateTimeParseException) { 0L }
        throw HttpFailure(response.code, seconds.coerceIn(0, 86400) * 1000)
    }
    return response.body?.string() ?: throw IOException("Empty finance response")
}

internal class YahooSession(
    private val get: suspend (HttpUrl) -> String,
    private val cookies: SessionCookies,
    private val clock: () -> Long,
    private val pause: suspend (Long) -> Unit,
) {
    private val lock = Mutex()
    private var crumb: String? = null
    @Volatile var nextAttempt = 0L
        private set
    private val query = "https://query1.finance.yahoo.com/".toHttpUrl()

    private suspend fun open(): String {
        // fc.yahoo.com commonly sets its domain cookie on an HTTP 404.
        try { get("https://fc.yahoo.com/".toHttpUrl()) }
        catch (error: HttpFailure) { if (error.status != 404) throw error }
        catch (_: UnknownHostException) { /* Try the landing page with the same jar. */ }
        catch (_: SSLException) { /* The landing page uses a separate TLS endpoint. */ }
        if (cookies.loadForRequest(query).isEmpty()) get("https://finance.yahoo.com/".toHttpUrl())
        if (cookies.loadForRequest(query).isEmpty()) throw IOException("Yahoo session cookie unavailable")
        val value = get(query.resolve("v1/test/getcrumb")!!).trim()
        if (value.isEmpty() || value.length > 128 || value.any { it !in '!'..'~' || it == '<' || it == '>' })
            throw IOException("Invalid Yahoo session response")
        return value
    }

    // Serialize access so an entire watchlist shares one refresh and one rejection cooldown.
    suspend fun fetch(url: HttpUrl): String = lock.withLock {
        if (clock() < nextAttempt) throw YahooSessionUnavailable()
        for (attempt in 0..1) {
            try {
                if (cookies.loadForRequest(query).isEmpty()) crumb = null
                if (crumb == null) crumb = open()
                return get(url.newBuilder().addQueryParameter("crumb", crumb).build())
            } catch (error: IOException) {
                val rejected = error is HttpFailure && error.status in setOf(401, 429)
                if (crumb != null && !rejected) throw error
                crumb = null
                cookies.clear()
                val backoff = (error as? HttpFailure)?.retryMillis ?: 0
                if (rejected && attempt == 0 && backoff <= 5000) {
                    pause(maxOf(1500, backoff))
                } else {
                    nextAttempt = clock() + maxOf(5 * 60_000, backoff)
                    throw YahooSessionUnavailable()
                }
            }
        }
        throw IOException("Yahoo session unavailable")
    }
}

internal fun yahooSession(): YahooSession {
    val cookies = SessionCookies()
    val client = marketHttp.newBuilder().cookieJar(cookies).build()
    return YahooSession(client::get, cookies, System::currentTimeMillis) { delay(it) }
}
