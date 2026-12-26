package io.github.invisibleting.logos.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import io.github.invisibleting.logos.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class Lanzamiento(val version: String, val notas: String, val apk: String?, val pagina: String)

/** Busca, descarga e instala nuevas versiones publicadas en GitHub Releases. */
object Actualizador {
    private const val REPO = "InvisibleTing/Logos"

    private fun pedir(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 12_000
        c.readTimeout = 15_000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("User-Agent", "Logos-Android")
        try {
            if (c.responseCode != 200) throw IllegalStateException("GitHub respondió ${c.responseCode}")
            return c.inputStream.bufferedReader().readText()
        } finally {
            c.disconnect()
        }
    }

    private fun leer(o: JSONObject): Lanzamiento {
        val assets = o.optJSONArray("assets") ?: JSONArray()
        var apk: String? = null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.optString("name").endsWith(".apk")) { apk = a.optString("browser_download_url"); break }
        }
        return Lanzamiento(
            version = o.optString("tag_name").removePrefix("v"),
            notas = o.optString("body").trim(),
            apk = apk,
            pagina = o.optString("html_url"),
        )
    }

    suspend fun ultimo(): Lanzamiento = withContext(Dispatchers.IO) {
        leer(JSONObject(pedir("https://api.github.com/repos/$REPO/releases/latest")))
    }

    /** Novedades de una versión concreta (por ejemplo, la instalada). */
    suspend fun deVersion(version: String): Lanzamiento? = withContext(Dispatchers.IO) {
        runCatching { leer(JSONObject(pedir("https://api.github.com/repos/$REPO/releases/tags/v$version"))) }.getOrNull()
    }

    /** true si [nueva] es mayor que la instalada. Compara 0.10.0 > 0.9.3 correctamente. */
    fun esMasNueva(nueva: String, actual: String = BuildConfig.VERSION_NAME): Boolean {
        fun partes(v: String) = v.split('.', '-').mapNotNull { it.toIntOrNull() } + listOf(0, 0, 0)
        val a = partes(nueva)
        val b = partes(actual)
        for (i in 0 until 3) if (a[i] != b[i]) return a[i] > b[i]
        return false
    }

    suspend fun descargar(context: Context, url: String, progreso: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "actualizaciones").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val destino = File(dir, "Logos.apk")
            var c = URL(url).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "Logos-Android")
            // GitHub redirige a otro dominio; se sigue a mano por si el sistema no lo hace.
            var saltos = 0
            while (c.responseCode in 300..399 && saltos++ < 5) {
                val siguiente = c.getHeaderField("Location")
                c.disconnect()
                c = URL(siguiente).openConnection() as HttpURLConnection
                c.setRequestProperty("User-Agent", "Logos-Android")
            }
            try {
                if (c.responseCode != 200) throw IllegalStateException("La descarga respondió ${c.responseCode}")
                val total = c.contentLengthLong.takeIf { it > 0 } ?: -1L
                c.inputStream.use { input ->
                    destino.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var leido = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            leido += n
                            if (total > 0) progreso(leido.toFloat() / total)
                        }
                    }
                }
            } finally {
                c.disconnect()
            }
            destino
        }

    /** Abre el instalador de Android. Si falta el permiso, abre la pantalla para darlo. */
    fun instalar(context: Context, apk: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.archivos", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return true
    }
}
