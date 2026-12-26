package io.github.invisibleting.logos.data

import android.content.Context
import android.os.Build
import io.github.invisibleting.logos.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Guarda el último cierre inesperado para poder copiarlo desde Ajustes. */
object Errores {
    private lateinit var archivo: File

    fun init(context: Context) {
        archivo = File(context.filesDir, "ultimo_error.txt")
        val previo = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { hilo, e ->
            runCatching {
                val fecha = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                archivo.writeText("Fecha: $fecha\nHilo: ${hilo.name}\n\n${e.stackTraceToString()}")
            }
            previo?.uncaughtException(hilo, e)
        }
    }

    fun hayError(): Boolean = ::archivo.isInitialized && archivo.exists()

    fun borrar() { if (::archivo.isInitialized) archivo.delete() }

    /** Informe técnico para pegar en el chat cuando algo falla. */
    fun informe(extra: String = ""): String = buildString {
        appendLine("Logos ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Teléfono: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Arquitectura: ${Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("Versión bíblica: ${Prefs.version}")
        if (extra.isNotBlank()) appendLine(extra)
        appendLine()
        if (hayError()) {
            appendLine("— Último cierre inesperado —")
            append(runCatching { archivo.readText() }.getOrDefault("(no se pudo leer)"))
        } else {
            append("Sin cierres inesperados registrados.")
        }
    }
}
