package io.github.invisibleting.logos.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.invisibleting.logos.data.Bible
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.data.VersionInfo

/** Estado compartido por todas las pantallas. */
class AppState {
    var tab by mutableIntStateOf(0)
    var showSettings by mutableStateOf(false)
    /** Pantalla «Escuchando» y vista de constelaciones. */
    var showPlayer by mutableStateOf(false)
    var showFlight by mutableStateOf(false)
    var themeMode by mutableIntStateOf(Prefs.themeMode)
    var palette by mutableStateOf(Prefs.palette)
    var fontScale by mutableFloatStateOf(Prefs.fontScale)
    var versions by mutableStateOf<List<VersionInfo>>(emptyList())
    var version by mutableStateOf(Prefs.version)
    var book by mutableStateOf(Prefs.book)
    var chapter by mutableIntStateOf(Prefs.chapter)
    /** Versículo al que hay que saltar al abrir el lector (0 = ninguno). */
    var targetVerse by mutableIntStateOf(0)
    /** Sube cuando cambian subrayados, notas o datos, para recargar. */
    var rev by mutableIntStateOf(0)
    var dictQuery by mutableStateOf("")
    /** Abrir el selector de libros en este grupo (Pentateuco, Evangelios…). */
    var pickerGroup by mutableStateOf<String?>(null)

    fun refreshVersions() {
        versions = runCatching { Bible.versions() }.getOrDefault(emptyList())
        if (versions.none { it.abbr == version }) {
            version = versions.firstOrNull { it.abbr == "RVR1960" }?.abbr ?: versions.firstOrNull()?.abbr ?: ""
            Prefs.version = version
        }
        rev++
    }

    fun selectVersion(abbr: String) {
        version = abbr
        Prefs.version = abbr
    }

    fun openReader(book: String, chapter: Int, verse: Int = 0) {
        this.book = book
        this.chapter = chapter
        targetVerse = verse
        Prefs.book = book
        Prefs.chapter = chapter
        showSettings = false
        showPlayer = false
        tab = 1
    }

    fun goChapter(book: String, chapter: Int) {
        this.book = book
        this.chapter = chapter
        targetVerse = 0
        Prefs.book = book
        Prefs.chapter = chapter
    }

    /** Abre «Escuchando»; si no está leyendo, empieza por el capítulo indicado. */
    fun listen(book: String = this.book, chapter: Int = this.chapter, verse: Int = 0) {
        if (version.isBlank()) return
        val audio = io.github.invisibleting.logos.audio.Speech
        if (!audio.active || audio.book != book || audio.chapter != chapter || audio.version != version) {
            audio.play(version, book, chapter, verse)
        } else if (verse > 0) audio.seekVerse(verse)
        showPlayer = true
    }

    fun openDictionary(term: String) {
        dictQuery = term
        showSettings = false
        tab = 3
    }
}
