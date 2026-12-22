package info.zhuoyin.marketviewer

import android.util.Log
import androidx.core.content.edit
import java.io.IOException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
        val seconds = header.trim().toLongOrNull() ?: try {
            ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toEpochSecond() - System.currentTimeMillis() / 1000
        } catch (_: DateTimeParseException) { 0L }
        throw HttpFailure(response.code, seconds.coerceIn(0, Long.MAX_VALUE / 1000) * 1000)
    }
    return response.body?.string() ?: throw IOException("Empty finance response")
}

// All callers, including anonymous charts and both Yahoo query hosts, share the same budget.
internal class RequestLimits(private val clock: () -> Long) {
    private class Source {
        val permits = Semaphore(2)
        val starts = Mutex()
        var previousStart: Long? = null
        @Volatile var until = 0L
    }

    private val sources = java.util.concurrent.ConcurrentHashMap<String,Source>()
    private var persisted: android.content.SharedPreferences? = null

    fun restore(preferences: android.content.SharedPreferences) {
        persisted = preferences
        for ((name,deadline) in preferences.all) {
            if (deadline is Long && deadline > clock()) sources[name] = Source().apply { until = deadline }
        }
    }

    val yahooUntil get() = sources["yahoo.com"]?.until ?: 0L

    suspend fun request(url: HttpUrl, get: suspend (HttpUrl) -> String): String {
        val name = if (url.host.endsWith(".yahoo.com")) "yahoo.com" else url.host
        val source = sources.computeIfAbsent(name) { Source() }
        fun checkDeadline() {
            if (source.until > clock()) throw IOException("Waiting for $name retry deadline")
        }
        checkDeadline()
        return source.permits.withPermit {
            source.starts.withLock {
                checkDeadline()
                source.previousStart?.let { last ->
                    val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - last)
                    if (elapsed < 250) delay(250 - elapsed)
                }
                checkDeadline()
                source.previousStart = System.nanoTime()
            }
            try {
                get(url)
            } catch (error: HttpFailure) {
                if (error.status == 429 || error.retryMillis > 0) {
                    val wait = error.retryMillis.takeIf { it > 0 } ?: 60_000L
                    val until = clock().coerceAtMost(Long.MAX_VALUE - wait) + wait
                    synchronized(source) {
                        if (until > source.until) {
                            source.until = until
                            persisted?.edit { putLong(name,until) }
                        }
                    }
                }
                throw error
            }
        }
    }
}

internal class YahooSession(
    private val get: suspend (HttpUrl) -> String,
    private val cookies: SessionCookies,
    private val clock: () -> Long,
    private val pause: suspend (Long) -> Unit,
) {
    private val lock = Mutex()
    private class Token(val value: String)
    private class SessionChanged : IOException()
    @Volatile private var token: Token? = null
    val limits = RequestLimits(clock)
    @Volatile private var retrySession = 0L
    val nextAttempt get() = maxOf(retrySession,limits.yahooUntil)
    private suspend fun request(url: HttpUrl) = limits.request(url,get)
    private val query = "https://query1.finance.yahoo.com/".toHttpUrl()

    private suspend fun open(): String {
        // fc.yahoo.com commonly sets its domain cookie on an HTTP 404.
        try { request("https://fc.yahoo.com/".toHttpUrl()) }
        catch (error: HttpFailure) { if (error.status != 404) throw error }
        catch (_: UnknownHostException) { /* Try the landing page with the same jar. */ }
        catch (_: SSLException) { /* The landing page uses a separate TLS endpoint. */ }
        if (cookies.loadForRequest(query).isEmpty()) request("https://finance.yahoo.com/".toHttpUrl())
        if (cookies.loadForRequest(query).isEmpty()) throw IOException("Yahoo session cookie unavailable")
        val value = request(query.resolve("v1/test/getcrumb")!!).trim()
        if (value.isEmpty() || value.length > 128 || value.any { it !in '!'..'~' || it == '<' || it == '>' })
            throw IOException("Invalid Yahoo session response")
        return value
    }

    // Serialize credentials only. A slow chart must not hold the session lock during network I/O.
    private suspend fun credentials(): Token = lock.withLock {
        if (clock() < nextAttempt) throw YahooSessionUnavailable()
        if (cookies.loadForRequest(query).isEmpty()) token = null
        token?.let { return it }
        try {
            Token(open()).also { token = it }
        } catch (error: IOException) {
            cookies.clear()
            if (limits.yahooUntil <= clock()) retrySession = clock() + 300_000L
            throw YahooSessionUnavailable()
        }
    }

    suspend fun fetch(url: HttpUrl): String {
        for (attempt in 0..1) {
            val current = credentials()
            try {
                return limits.request(url) {
                    if (current !== token) throw SessionChanged()
                    get(it.newBuilder().addQueryParameter("crumb",current.value).build())
                }
            } catch (_: SessionChanged) {
                continue
            } catch (error: HttpFailure) {
                if (error.status == 429 || error.retryMillis > 0) throw YahooSessionUnavailable()
                if (error.status != 401) throw error
                lock.withLock {
                    if (token === current) {
                        token = null
                        cookies.clear()
                        if (attempt == 0) pause(1500) else retrySession = clock() + 300_000L
                    }
                }
            }
        }
        throw YahooSessionUnavailable()
    }
}

internal fun yahooSession(): YahooSession {
    val cookies = SessionCookies()
    val client = marketHttp.newBuilder().cookieJar(cookies).build()
    return YahooSession(client::get, cookies, System::currentTimeMillis) { delay(it) }
}
