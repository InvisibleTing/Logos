package io.github.invisibleting.logos.data

import android.content.ContentValues
import android.database.Cursor
import java.time.LocalDate

data class VersionInfo(val abbr: String, val title: String, val copyright: String)
data class BookInfo(val usfm: String, val name: String, val chapters: Int)
data class Verse(val verse: Int, val verseEnd: Int, val heading: String, val para: Boolean, val text: String) {
    val label: String get() = if (verseEnd > verse) "$verse-$verseEnd" else "$verse"
}
data class Hit(val book: String, val bookName: String, val chapter: Int, val verse: Int, val text: String)
data class Mark(val book: String, val chapter: Int, val verse: Int, val color: Int, val note: String, val updated: Long)
data class DictEntry(val id: Long, val term: String, val definition: String, val refs: List<String>, val source: String)

/** Consultas a la base de datos. Llamar desde un hilo de fondo salvo las pequeñas. */
object Bible {
    private val db get() = Db.db

    /** Libros del Nuevo Testamento (para el filtro de búsqueda). */
    val NT = setOf(
        "MAT", "MRK", "LUK", "JHN", "ACT", "ROM", "1CO", "2CO", "GAL", "EPH", "PHP", "COL", "1TH", "2TH",
        "1TI", "2TI", "TIT", "PHM", "HEB", "JAS", "1PE", "2PE", "1JN", "2JN", "3JN", "JUD", "REV"
    )

    /** Nombres de respaldo cuando la versión elegida no tiene el libro. */
    val NAMES = mapOf(
        "GEN" to "Génesis", "EXO" to "Éxodo", "LEV" to "Levítico", "NUM" to "Números", "DEU" to "Deuteronomio",
        "JOS" to "Josué", "JDG" to "Jueces", "RUT" to "Rut", "1SA" to "1 Samuel", "2SA" to "2 Samuel",
        "1KI" to "1 Reyes", "2KI" to "2 Reyes", "1CH" to "1 Crónicas", "2CH" to "2 Crónicas", "EZR" to "Esdras",
        "NEH" to "Nehemías", "EST" to "Ester", "JOB" to "Job", "PSA" to "Salmos", "PRO" to "Proverbios",
        "ECC" to "Eclesiastés", "SNG" to "Cantares", "ISA" to "Isaías", "JER" to "Jeremías", "LAM" to "Lamentaciones",
        "EZK" to "Ezequiel", "DAN" to "Daniel", "HOS" to "Oseas", "JOL" to "Joel", "AMO" to "Amós", "OBA" to "Abdías",
        "JON" to "Jonás", "MIC" to "Miqueas", "NAM" to "Nahúm", "HAB" to "Habacuc", "ZEP" to "Sofonías",
        "HAG" to "Hageo", "ZEC" to "Zacarías", "MAL" to "Malaquías", "MAT" to "Mateo", "MRK" to "Marcos",
        "LUK" to "Lucas", "JHN" to "Juan", "ACT" to "Hechos", "ROM" to "Romanos", "1CO" to "1 Corintios",
        "2CO" to "2 Corintios", "GAL" to "Gálatas", "EPH" to "Efesios", "PHP" to "Filipenses", "COL" to "Colosenses",
        "1TH" to "1 Tesalonicenses", "2TH" to "2 Tesalonicenses", "1TI" to "1 Timoteo", "2TI" to "2 Timoteo",
        "TIT" to "Tito", "PHM" to "Filemón", "HEB" to "Hebreos", "JAS" to "Santiago", "1PE" to "1 Pedro",
        "2PE" to "2 Pedro", "1JN" to "1 Juan", "2JN" to "2 Juan", "3JN" to "3 Juan", "JUD" to "Judas",
        "REV" to "Apocalipsis"
    )


    /** Abreviaturas cortas (Gn, Éx, Mt…). */
    val ABBR: Map<String, String> = mapOf("GEN" to "Gn", "EXO" to "Éx", "LEV" to "Lv", "NUM" to "Nm", "DEU" to "Dt", "JOS" to "Jos", "JDG" to "Jue", "RUT" to "Rt", "1SA" to "1S", "2SA" to "2S", "1KI" to "1R", "2KI" to "2R", "1CH" to "1Cr", "2CH" to "2Cr", "EZR" to "Esd", "NEH" to "Neh", "EST" to "Est", "JOB" to "Job", "PSA" to "Sal", "PRO" to "Pr", "ECC" to "Ec", "SNG" to "Cnt", "ISA" to "Is", "JER" to "Jer", "LAM" to "Lm", "EZK" to "Ez", "DAN" to "Dn", "HOS" to "Os", "JOL" to "Jl", "AMO" to "Am", "OBA" to "Abd", "JON" to "Jon", "MIC" to "Mi", "NAM" to "Nah", "HAB" to "Hab", "ZEP" to "Sof", "HAG" to "Hag", "ZEC" to "Zac", "MAL" to "Mal", "MAT" to "Mt", "MRK" to "Mr", "LUK" to "Lc", "JHN" to "Jn", "ACT" to "Hch", "ROM" to "Ro", "1CO" to "1Co", "2CO" to "2Co", "GAL" to "Gá", "EPH" to "Ef", "PHP" to "Fil", "COL" to "Col", "1TH" to "1Ts", "2TH" to "2Ts", "1TI" to "1Ti", "2TI" to "2Ti", "TIT" to "Tit", "PHM" to "Flm", "HEB" to "He", "JAS" to "Stg", "1PE" to "1P", "2PE" to "2P", "1JN" to "1Jn", "2JN" to "2Jn", "3JN" to "3Jn", "JUD" to "Jud", "REV" to "Ap")

    /** Grupo de cada libro, como en la primera versión de Logos. */
    val GROUP: Map<String, String> = mapOf("GEN" to "Pentateuco", "EXO" to "Pentateuco", "LEV" to "Pentateuco", "NUM" to "Pentateuco", "DEU" to "Pentateuco", "JOS" to "Históricos", "JDG" to "Históricos", "RUT" to "Históricos", "1SA" to "Históricos", "2SA" to "Históricos", "1KI" to "Históricos", "2KI" to "Históricos", "1CH" to "Históricos", "2CH" to "Históricos", "EZR" to "Históricos", "NEH" to "Históricos", "EST" to "Históricos", "JOB" to "Poéticos", "PSA" to "Poéticos", "PRO" to "Poéticos", "ECC" to "Poéticos", "SNG" to "Poéticos", "ISA" to "Profetas mayores", "JER" to "Profetas mayores", "LAM" to "Profetas mayores", "EZK" to "Profetas mayores", "DAN" to "Profetas mayores", "HOS" to "Profetas menores", "JOL" to "Profetas menores", "AMO" to "Profetas menores", "OBA" to "Profetas menores", "JON" to "Profetas menores", "MIC" to "Profetas menores", "NAM" to "Profetas menores", "HAB" to "Profetas menores", "ZEP" to "Profetas menores", "HAG" to "Profetas menores", "ZEC" to "Profetas menores", "MAL" to "Profetas menores", "MAT" to "Evangelios", "MRK" to "Evangelios", "LUK" to "Evangelios", "JHN" to "Evangelios", "ACT" to "Historia", "ROM" to "Cartas de Pablo", "1CO" to "Cartas de Pablo", "2CO" to "Cartas de Pablo", "GAL" to "Cartas de Pablo", "EPH" to "Cartas de Pablo", "PHP" to "Cartas de Pablo", "COL" to "Cartas de Pablo", "1TH" to "Cartas de Pablo", "2TH" to "Cartas de Pablo", "1TI" to "Cartas de Pablo", "2TI" to "Cartas de Pablo", "TIT" to "Cartas de Pablo", "PHM" to "Cartas de Pablo", "HEB" to "Cartas generales", "JAS" to "Cartas generales", "1PE" to "Cartas generales", "2PE" to "Cartas generales", "1JN" to "Cartas generales", "2JN" to "Cartas generales", "3JN" to "Cartas generales", "JUD" to "Cartas generales", "REV" to "Profecía")

    /** Versículos para «Versículo del día» (uno distinto cada día). */
    private val DAILY = listOf(
        "JHN.3.16", "PSA.23.1", "PHP.4.13", "JER.29.11", "ROM.8.28", "PRO.3.5", "ISA.41.10", "MAT.11.28",
        "JOS.1.9", "PSA.46.1", "ROM.12.2", "2TI.1.7", "MAT.6.33", "PSA.119.105", "1CO.13.4", "GAL.5.22",
        "HEB.11.1", "ISA.40.31", "PSA.37.4", "1JN.1.9", "EPH.2.8", "PSA.27.1", "LAM.3.22", "MAT.5.14",
        "JHN.14.6", "ROM.5.8", "PRO.18.10", "PSA.91.1", "2CO.5.17", "JAS.1.5", "PHP.4.6", "PSA.34.8",
        "ISA.26.3", "JHN.8.32", "ROM.10.9", "1PE.5.7", "PSA.121.1", "MIC.6.8", "MAT.28.19", "DEU.31.8",
        "PSA.139.14", "JHN.15.5", "HEB.13.8", "ROM.15.13", "PRO.16.3", "COL.3.23", "1TH.5.16", "PSA.51.10",
        "ISA.53.5", "JHN.1.1", "PSA.100.4", "NUM.6.24", "ZEP.3.17", "EPH.6.10", "PSA.16.11", "REV.21.4",
        "MAT.7.7", "JHN.11.25", "ROM.8.38", "PSA.103.2", "2CH.7.14", "HEB.4.16", "PSA.32.8", "GAL.2.20"
    )

    fun dailyRef(day: LocalDate = LocalDate.now()): Triple<String, Int, Int> {
        val p = DAILY[(day.toEpochDay() % DAILY.size).toInt()].split(".")
        return Triple(p[0], p[1].toInt(), p[2].toInt())
    }

    private inline fun <T> Cursor.list(read: Cursor.() -> T): List<T> = use {
        val out = ArrayList<T>(count)
        while (moveToNext()) out += read()
        out
    }

    fun versions(): List<VersionInfo> =
        db.rawQuery("SELECT abbr, title, copyright FROM versions ORDER BY pos, abbr", null)
            .list { VersionInfo(getString(0), getString(1) ?: "", getString(2) ?: "") }

    fun books(version: String): List<BookInfo> =
        db.rawQuery("SELECT usfm, name, chapters FROM books WHERE version = ? ORDER BY idx", arrayOf(version))
            .list { BookInfo(getString(0), getString(1), getInt(2)) }

    fun bookName(version: String, usfm: String): String =
        db.rawQuery("SELECT name FROM books WHERE version = ? AND usfm = ?", arrayOf(version, usfm)).use {
            if (it.moveToFirst()) it.getString(0) else NAMES[usfm] ?: usfm
        }

    fun chapter(version: String, book: String, chapter: Int): List<Verse> =
        db.rawQuery(
            "SELECT verse, verse_end, heading, para, text FROM verses WHERE version = ? AND book = ? AND chapter = ? ORDER BY verse",
            arrayOf(version, book, chapter.toString())
        ).list { Verse(getInt(0), getInt(1), getString(2) ?: "", getInt(3) == 1, getString(4) ?: "") }

    /** Texto de un versículo (incluye versículos combinados como 1-2). */
    fun verseText(version: String, book: String, chapter: Int, verse: Int): String? =
        db.rawQuery(
            "SELECT text FROM verses WHERE version = ? AND book = ? AND chapter = ? AND verse <= ? AND verse_end >= ? LIMIT 1",
            arrayOf(version, book, chapter.toString(), verse.toString(), verse.toString())
        ).use { if (it.moveToFirst()) it.getString(0) else null }

    fun compare(book: String, chapter: Int, verse: Int): List<Pair<String, String>> =
        versions().mapNotNull { v -> verseText(v.abbr, book, chapter, verse)?.let { v.abbr to it } }

    /** Búsqueda sin acentos. scope: 0 = todo, 1 = Antiguo, 2 = Nuevo Testamento. */
    fun search(version: String, query: String, scope: Int, limit: Int = 800): List<Hit> {
        val terms = Db.ftsText(query).split(' ').filter { it.isNotBlank() }
        if (terms.isEmpty()) return emptyList()
        val match = terms.joinToString(" ") { "$it*" }
        val names = books(version).associate { it.usfm to it.name }
        val out = ArrayList<Hit>()
        db.rawQuery(
            "SELECT v.book, v.chapter, v.verse, v.text FROM verses_fts f JOIN verses v ON v.id = f.docid " +
                "WHERE verses_fts MATCH ? AND v.version = ? ORDER BY v.id",
            arrayOf(match, version)
        ).use { c ->
            while (c.moveToNext() && out.size < limit) {
                val b = c.getString(0)
                val nt = b in NT
                if (scope == 1 && nt || scope == 2 && !nt) continue
                out += Hit(b, names[b] ?: NAMES[b] ?: b, c.getInt(1), c.getInt(2), c.getString(3))
            }
        }
        return out
    }

    // ── Subrayados y notas (valen para todas las versiones) ──

    fun marks(book: String, chapter: Int): Map<Int, Mark> =
        db.rawQuery(
            "SELECT book, chapter, verse, color, note, updated FROM marks WHERE book = ? AND chapter = ?",
            arrayOf(book, chapter.toString())
        ).list { readMark() }.associateBy { it.verse }

    fun allMarks(): List<Mark> =
        db.rawQuery("SELECT book, chapter, verse, color, note, updated FROM marks ORDER BY updated DESC", null)
            .list { readMark() }

    private fun Cursor.readMark() =
        Mark(getString(0), getInt(1), getInt(2), getInt(3), getString(4) ?: "", getLong(5))

    fun setMark(book: String, chapter: Int, verse: Int, color: Int? = null, note: String? = null) {
        val old = marks(book, chapter)[verse]
        val c = color ?: old?.color ?: 0
        val n = note ?: old?.note ?: ""
        if (c == 0 && n.isBlank()) {
            db.delete("marks", "book = ? AND chapter = ? AND verse = ?", arrayOf(book, chapter.toString(), verse.toString()))
            return
        }
        db.insertWithOnConflict("marks", null, ContentValues().apply {
            put("book", book); put("chapter", chapter); put("verse", verse)
            put("color", c); put("note", n); put("updated", System.currentTimeMillis())
        }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteMark(m: Mark) {
        db.delete("marks", "book = ? AND chapter = ? AND verse = ?", arrayOf(m.book, m.chapter.toString(), m.verse.toString()))
    }

    // ── Diccionario ──

    fun dictCount(): Int = db.rawQuery("SELECT COUNT(*) FROM dict", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    private fun Cursor.readDict() = DictEntry(
        getLong(0), getString(1), getString(2),
        (getString(3) ?: "").split(';').map { it.trim() }.filter { it.isNotEmpty() }, getString(4) ?: ""
    )

    fun dictSearch(query: String): List<DictEntry> {
        val q = Db.norm(query.trim())
        val sql = "SELECT id, term, definition, refs, source FROM dict"
        if (q.isEmpty()) return db.rawQuery("$sql ORDER BY norm", null).list { readDict() }
        val starts = db.rawQuery("$sql WHERE norm LIKE ? ORDER BY norm", arrayOf("$q%")).list { readDict() }
        val inside = db.rawQuery(
            "$sql WHERE norm NOT LIKE ? AND (norm LIKE ? OR definition LIKE ?) ORDER BY norm LIMIT 100",
            arrayOf("$q%", "%$q%", "%${query.trim()}%")
        ).list { readDict() }
        return starts + inside
    }

    /** Términos del diccionario que aparecen en un versículo (singular y plural). */
    fun dictForText(text: String): List<DictEntry> {
        val words = Db.ftsText(text).split(' ').filter { it.length > 2 }.toSet()
        if (words.isEmpty()) return emptyList()
        val forms = words.flatMap { w ->
            listOfNotNull(w, w.removeSuffix("es").takeIf { it != w }, w.removeSuffix("s").takeIf { it != w })
        }.toSet().toList()
        val out = ArrayList<DictEntry>()
        forms.chunked(400).forEach { part ->
            val marksQ = part.joinToString(",") { "?" }
            out += db.rawQuery(
                "SELECT id, term, definition, refs, source FROM dict WHERE norm IN ($marksQ) ORDER BY norm",
                part.toTypedArray()
            ).list { readDict() }
        }
        return out.distinctBy { it.id }
    }

    fun deleteVersion(abbr: String) {
        db.beginTransaction()
        try {
            db.execSQL("DELETE FROM verses_fts WHERE docid IN (SELECT id FROM verses WHERE version = ?)", arrayOf(abbr))
            db.delete("verses", "version = ?", arrayOf(abbr))
            db.delete("books", "version = ?", arrayOf(abbr))
            db.delete("versions", "abbr = ?", arrayOf(abbr))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Convierte «GEN.6.14» en (GEN, 6, 14). */
    fun parseRef(ref: String): Triple<String, Int, Int>? {
        val p = ref.trim().split('.')
        if (p.size < 2) return null
        val ch = p[1].toIntOrNull() ?: return null
        val v = p.getOrNull(2)?.substringBefore('-')?.toIntOrNull() ?: 0
        return Triple(p[0].uppercase(), ch, v)
    }
}
