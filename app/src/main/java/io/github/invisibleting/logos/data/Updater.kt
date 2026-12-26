package io.github.invisibleting.logos.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import io.github.invisibleting.logos.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Busca la última versión en GitHub Releases, la descarga y la instala. */
object Updater {
    private const val REPO = "InvisibleTing/Logos"

    data class Release(val version: String, val notes: String, val apkUrl: String?, val pageUrl: String)

    /** Versión nueva por ofrecer (la pantalla principal muestra el aviso cuando no es null). */
    var offer by androidx.compose.runtime.mutableStateOf<Release?>(null)
    @Volatile private var lastCheck = 0L

    /**
     * Busca versión nueva. Al volver a la app se revisa como mucho cada 30 minutos;
     * con [force] (botón de Ajustes) siempre. Devuelve la última versión encontrada o null si falló.
     */
    suspend fun check(force: Boolean = false): Release? {
        val now = System.currentTimeMillis()
        if (!force && now - lastCheck < 30 * 60_000L) return null
        lastCheck = now
        val r = latest() ?: return null
        if (isNewer(r.version) && r.apkUrl != null) offer = r
        return r
    }

    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "Logos-Android")
            c.useCaches = false
            if (c.responseCode != 200) error("GitHub respondió ${c.responseCode}")
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            val body = c.inputStream.bufferedReader().use { it.readText() }
            val o = JSONObject(body)
            val assets = o.optJSONArray("assets")
            var apk: String? = null
            if (assets != null) for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) { apk = a.optString("browser_download_url"); break }
            }
            Release(o.optString("tag_name").removePrefix("v"), o.optString("body"), apk, o.optString("html_url"))
        }.getOrNull()
    }

    /** true si a es más nueva que b (compara 0.1.10 > 0.1.9). */
    fun isNewer(a: String, b: String = BuildConfig.VERSION_NAME): Boolean {
        val x = a.split('.', '-').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.', '-').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    suspend fun download(context: Context, url: String, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { deleteRecursively(); mkdirs() }
        val out = File(dir, "Logos.apk")
        var conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 15_000
        // GitHub redirige a otro dominio; se sigue a mano por si acaso.
        var hops = 0
        while (conn.responseCode in 300..399 && hops++ < 5) {
            val next = conn.getHeaderField("Location")
            conn.disconnect()
            conn = URL(next).openConnection() as HttpURLConnection
        }
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: -1L
        conn.inputStream.use { input ->
            out.outputStream().use { o ->
                val buf = ByteArray(1 shl 16)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    o.write(buf, 0, n)
                    done += n
                    if (total > 0) progress(done.toFloat() / total)
                }
            }
        }
        out
    }

    /** Devuelve false si falta el permiso de instalar apps (abre la pantalla para darlo). */
    fun install(context: Context, apk: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return true
    }
}
