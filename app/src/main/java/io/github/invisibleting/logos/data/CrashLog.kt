package io.github.invisibleting.logos.data

import android.content.Context
import android.os.Build
import io.github.invisibleting.logos.BuildConfig
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Guarda el último error para el botón «Copiar informe de errores». */
object CrashLog {
    fun install(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching { record("Cierre inesperado", e) }
            previous?.uncaughtException(thread, e)
        }
    }

    fun record(where: String, e: Throwable) {
        val sw = StringWriter()
        e.printStackTrace(PrintWriter(sw))
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date())
        Prefs.lastError = "[$time] $where\n" + sw.toString().take(6000)
    }

    fun report(): String = buildString {
        appendLine("Logos v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Teléfono: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Biblias: " + runCatching { Bible.versions().joinToString { it.abbr } }.getOrDefault("?"))
        appendLine("Diccionario: " + runCatching { Bible.dictCount().toString() }.getOrDefault("?") + " términos")
        appendLine()
        val err = Prefs.lastError
        if (err.isBlank()) append("Sin errores registrados.") else append(err)
    }
}
