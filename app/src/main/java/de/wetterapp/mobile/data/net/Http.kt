package de.wetterapp.mobile.data.net

import android.content.Context
import de.wetterapp.mobile.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class HttpException(val code: Int, message: String) : IOException(message)

object Http {
    /** Eindeutige App-Kennung, u. a. von MET Norway, OpenFreeMap und Overpass verlangt. */
    val userAgent: String =
        "WetterApp/${BuildConfig.VERSION_NAME} (Android; ${BuildConfig.APPLICATION_ID}; +${BuildConfig.USER_AGENT_CONTACT})"

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
    }

    @Volatile
    private var client: OkHttpClient? = null

    fun client(context: Context): OkHttpClient = client ?: synchronized(this) {
        client ?: build(context.applicationContext).also { client = it }
    }

    private fun build(context: Context): OkHttpClient {
        val ua = Interceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", userAgent).build())
        }
        // Nur HTTPS zulassen (zusätzlich zur network_security_config).
        val httpsOnly = Interceptor { chain ->
            val req = chain.request()
            if (!req.isHttps) throw IOException("Unverschlüsselte Verbindung blockiert: ${req.url.host}")
            chain.proceed(req)
        }
        return OkHttpClient.Builder()
            .cache(Cache(File(context.cacheDir, "http"), 30L * 1024 * 1024))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .callTimeout(40, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(httpsOnly)
            .addInterceptor(ua)
            .build()
    }

    /** Suspendierender GET, liefert die Response (Aufrufer muss sie schließen). */
    suspend fun execute(client: OkHttpClient, request: Request): Response =
        suspendCancellableCoroutine { cont ->
            val call: Call = client.newCall(request)
            cont.invokeOnCancellation { runCatching { call.cancel() } }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    cont.resume(response)
                }
            })
        }

    suspend fun getString(client: OkHttpClient, url: String, headers: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.get().build()
            execute(client, req).use { resp ->
                if (!resp.isSuccessful) throw HttpException(resp.code, "HTTP ${resp.code} bei ${req.url.host}")
                resp.body?.string() ?: throw IOException("Leere Antwort von ${req.url.host}")
            }
        }

    suspend fun getBytes(client: OkHttpClient, url: String): ByteArray = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).get().build()
        execute(client, req).use { resp ->
            if (!resp.isSuccessful) throw HttpException(resp.code, "HTTP ${resp.code} bei ${req.url.host}")
            resp.body?.bytes() ?: ByteArray(0)
        }
    }
}

/** Verständliche deutsche Fehlermeldung für die Oberfläche. */
fun Throwable.userMessage(): String = when (this) {
    is HttpException -> when (code) {
        429 -> "Abruflimit des Anbieters erreicht – bitte später erneut versuchen."
        in 500..599 -> "Der Datenanbieter ist gerade nicht erreichbar ($code)."
        403 -> "Der Anbieter hat die Anfrage abgelehnt (403)."
        404 -> "Für diesen Ort liefert der Anbieter keine Daten."
        else -> message ?: "Fehler beim Laden ($code)."
    }
    is java.net.UnknownHostException -> "Keine Internetverbindung."
    is java.net.SocketTimeoutException -> "Zeitüberschreitung beim Laden der Daten."
    is java.io.InterruptedIOException -> "Zeitüberschreitung beim Laden der Daten."
    is kotlinx.serialization.SerializationException -> "Unerwartetes Datenformat des Anbieters."
    is IOException -> message ?: "Netzwerkfehler."
    else -> message ?: "Unbekannter Fehler."
}
