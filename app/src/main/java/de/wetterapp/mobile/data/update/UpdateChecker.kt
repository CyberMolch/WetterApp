package de.wetterapp.mobile.data.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import de.wetterapp.mobile.BuildConfig
import de.wetterapp.mobile.data.net.Http
import de.wetterapp.mobile.data.net.HttpException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

/**
 * Format der update.json im Branch "updates" des öffentlichen Repositorys.
 * Beispiel siehe UPDATE.md.
 */
@Serializable
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String? = null,
    val minSdk: Int = 29,
    val publishedAt: String? = null,
    val changelog: List<String> = emptyList(),
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val latest: String) : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    data class ReadyToInstall(val info: UpdateInfo, val file: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * In-App-Aktualisierung: prüft die öffentliche update.json, lädt die signierte APK,
 * prüft die SHA-256-Prüfsumme und übergibt sie dem Android-Paketinstaller.
 * Android installiert das Update nur, wenn Application-ID und Signatur übereinstimmen –
 * die Daten der App bleiben dabei erhalten.
 */
class UpdateChecker(private val context: Context, private val client: OkHttpClient) {

    val currentVersionCode: Int = BuildConfig.VERSION_CODE
    val currentVersionName: String = BuildConfig.VERSION_NAME
    val isDebugBuild: Boolean = BuildConfig.DEBUG

    suspend fun check(): UpdateState = try {
        val text = Http.getString(client, BuildConfig.UPDATE_URL, mapOf("Cache-Control" to "no-cache"))
        val info = Http.json.decodeFromString(UpdateInfo.serializer(), text)
        if (info.versionCode > currentVersionCode && android.os.Build.VERSION.SDK_INT >= info.minSdk) UpdateState.Available(info)
        else UpdateState.UpToDate(info.versionName)
    } catch (e: HttpException) {
        if (e.code == 404) UpdateState.Failed("Noch kein Update-Kanal veröffentlicht.")
        else UpdateState.Failed("Update-Prüfung nicht erreichbar (HTTP ${e.code}).")
    } catch (e: Exception) {
        UpdateState.Failed("Update-Prüfung nicht erreichbar.")
    }

    suspend fun download(info: UpdateInfo, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "WetterApp-${info.versionName}.apk")
        val req = Request.Builder().url(info.apkUrl).build()
        Http.execute(client, req).use { resp ->
            if (!resp.isSuccessful) throw HttpException(resp.code, "Download fehlgeschlagen (HTTP ${resp.code})")
            val body = resp.body ?: throw IllegalStateException("Leerer Download")
            val total = body.contentLength().takeIf { it > 0 }
            val digest = MessageDigest.getInstance("SHA-256")
            body.byteStream().use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var read: Int
                    var done = 0L
                    while (input.read(buf).also { read = it } != -1) {
                        out.write(buf, 0, read)
                        digest.update(buf, 0, read)
                        done += read
                        if (total != null) onProgress(done.toFloat() / total)
                    }
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            if (info.sha256 != null && !info.sha256.equals(hash, ignoreCase = true)) {
                target.delete()
                throw IllegalStateException("Prüfsumme stimmt nicht – Download verworfen.")
            }
        }
        target
    }

    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Öffnet die Systemeinstellung "Unbekannte Apps installieren" für diese App. */
    fun openInstallPermissionSettings() {
        val i = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(i)
        } catch (_: ActivityNotFoundException) {
        }
    }

    fun install(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(i)
    }
}
