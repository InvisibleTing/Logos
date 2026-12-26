package io.github.invisibleting.logos.data

import android.content.Context
import android.content.SharedPreferences

/** Ajustes guardados en el teléfono. */
object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.getSharedPreferences("logos_ajustes", Context.MODE_PRIVATE)
    }

    /** 0 = sistema, 1 = día, 2 = noche */
    var themeMode: Int
        get() = sp.getInt("theme_mode", 0)
        set(v) = sp.edit().putInt("theme_mode", v).apply()

    var palette: String
        get() = sp.getString("palette", "logos") ?: "logos"
        set(v) = sp.edit().putString("palette", v).apply()

    var fontScale: Float
        get() = sp.getFloat("font_scale", 1f)
        set(v) = sp.edit().putFloat("font_scale", v).apply()

    var intro: Boolean
        get() = sp.getBoolean("intro", true)
        set(v) = sp.edit().putBoolean("intro", v).apply()

    var autoUpdate: Boolean
        get() = sp.getBoolean("auto_update", true)
        set(v) = sp.edit().putBoolean("auto_update", v).apply()

    var version: String
        get() = sp.getString("version", "") ?: ""
        set(v) = sp.edit().putString("version", v).apply()

    var book: String
        get() = sp.getString("book", "JHN") ?: "JHN"
        set(v) = sp.edit().putString("book", v).apply()

    var chapter: Int
        get() = sp.getInt("chapter", 1)
        set(v) = sp.edit().putInt("chapter", v).apply()

    var lastError: String
        get() = sp.getString("last_error", "") ?: ""
        set(v) = sp.edit().putString("last_error", v).apply()

    /** Para mostrar «Novedades» una sola vez después de actualizar. */
    var seenVersion: String
        get() = sp.getString("seen_version", "") ?: ""
        set(v) = sp.edit().putString("seen_version", v).apply()

    // ── Fondo vivo y cristal ──
    var liveBg: Boolean
        get() = sp.getBoolean("live_bg", true)
        set(v) = sp.edit().putBoolean("live_bg", v).apply()
    var liveMove: Boolean
        get() = sp.getBoolean("live_move", true)
        set(v) = sp.edit().putBoolean("live_move", v).apply()
    var liveTilt: Boolean
        get() = sp.getBoolean("live_tilt", true)
        set(v) = sp.edit().putBoolean("live_tilt", v).apply()
    var liquid: Boolean
        get() = sp.getBoolean("liquid", true)
        set(v) = sp.edit().putBoolean("liquid", v).apply()

    // ── Lectura en voz alta ──
    var ttsRate: Float
        get() = sp.getFloat("tts_rate", 1f)
        set(v) = sp.edit().putFloat("tts_rate", v).apply()
    /** -50..50 */
    var ttsPitch: Int
        get() = sp.getInt("tts_pitch", 0)
        set(v) = sp.edit().putInt("tts_pitch", v).apply()
    /** Al terminar un capítulo sigue con el siguiente. */
    var ttsContinue: Boolean
        get() = sp.getBoolean("tts_continue", true)
        set(v) = sp.edit().putBoolean("tts_continue", v).apply()
    /** Leer también los títulos de sección. */
    var ttsHeadings: Boolean
        get() = sp.getBoolean("tts_headings", true)
        set(v) = sp.edit().putBoolean("tts_headings", v).apply()
    /** Nombre de la voz elegida del teléfono ("" = la de fábrica en español). */
    var ttsVoice: String
        get() = sp.getString("tts_voice", "") ?: ""
        set(v) = sp.edit().putString("tts_voice", v).apply()
}
