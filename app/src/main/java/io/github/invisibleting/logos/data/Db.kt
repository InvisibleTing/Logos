package io.github.invisibleting.logos.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import java.text.Normalizer
import java.util.Locale

/** Base de datos local: Biblias importadas, subrayados, notas y diccionario. */
object Db {
    private lateinit var helper: Helper

    fun init(context: Context) {
        helper = Helper(context.applicationContext)
    }

    val db: SQLiteDatabase get() = helper.writableDatabase

    private class Helper(private val app: Context) : SQLiteOpenHelper(app, "logos_v3.db", null, 1) {
        init {
            setWriteAheadLoggingEnabled(true)
        }

        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE versions(abbr TEXT PRIMARY KEY, title TEXT, copyright TEXT, pos INTEGER)")
            db.execSQL("CREATE TABLE books(version TEXT, idx INTEGER, usfm TEXT, name TEXT, chapters INTEGER, PRIMARY KEY(version, usfm))")
            db.execSQL(
                "CREATE TABLE verses(id INTEGER PRIMARY KEY, version TEXT, book TEXT, chapter INTEGER, " +
                    "verse INTEGER, verse_end INTEGER, heading TEXT, para INTEGER, text TEXT)"
            )
            db.execSQL("CREATE INDEX ix_verses ON verses(version, book, chapter, verse)")
            // Texto normalizado (sin acentos ni signos) para buscar sin importar tildes.
            db.execSQL("CREATE VIRTUAL TABLE verses_fts USING fts4(text)")
            db.execSQL(
                "CREATE TABLE marks(book TEXT, chapter INTEGER, verse INTEGER, color INTEGER, note TEXT, " +
                    "updated INTEGER, PRIMARY KEY(book, chapter, verse))"
            )
            db.execSQL("CREATE TABLE dict(id INTEGER PRIMARY KEY, term TEXT, norm TEXT, definition TEXT, refs TEXT, source TEXT)")
            db.execSQL("CREATE INDEX ix_dict ON dict(norm)")
            seedDictionary(app, db)
            runCatching { migrateOld(app, db) }.onFailure { CrashLog.record("Pasar notas de la 0.2", it) }
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    }

    /**
     * Logos 0.1–0.2 guardaba subrayados, notas y favoritos en «logos.db» (libros numerados 1–66).
     * Se copian una sola vez a la base nueva; los favoritos sin color quedan subrayados en dorado.
     */
    private fun migrateOld(context: Context, db: SQLiteDatabase) {
        val old = context.getDatabasePath("logos.db")
        if (!old.exists()) return
        val order = Bible.NAMES.keys.toList()
        SQLiteDatabase.openDatabase(old.path, null, SQLiteDatabase.OPEN_READONLY).use { o ->
            o.rawQuery("SELECT libro, capitulo, versiculo, color, favorito, nota, fecha FROM marcas", null).use { c ->
                while (c.moveToNext()) {
                    val book = order.getOrNull(c.getInt(0) - 1) ?: continue
                    var color = c.getInt(3).coerceIn(0, 5)
                    if (color == 0 && c.getInt(4) == 1) color = 1
                    val note = c.getString(5) ?: ""
                    if (color == 0 && note.isBlank()) continue
                    db.insertWithOnConflict("marks", null, ContentValues().apply {
                        put("book", book); put("chapter", c.getInt(1)); put("verse", c.getInt(2))
                        put("color", color); put("note", note); put("updated", c.getLong(6))
                    }, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
        }
    }

    /** Carga el diccionario inicial incluido en la app (assets/diccionario.json). */
    fun seedDictionary(context: Context, db: SQLiteDatabase) {
        val json = context.assets.open("diccionario.json").bufferedReader().use { it.readText() }
        insertDictionary(db, JSONArray(json), "Logos")
    }

    /** Acepta claves en español o inglés: termino/definicion/referencias, term/definition/refs o t/d/r. */
    fun insertDictionary(db: SQLiteDatabase, arr: JSONArray, source: String): Int {
        var n = 0
        db.beginTransaction()
        try {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val term = o.optString("termino", o.optString("term", o.optString("t", ""))).trim()
                val def = o.optString("definicion", o.optString("definition", o.optString("d", ""))).trim()
                if (term.isEmpty() || def.isEmpty()) continue
                val refsAny = o.opt("referencias") ?: o.opt("refs") ?: o.opt("r")
                val refs = when (refsAny) {
                    is JSONArray -> (0 until refsAny.length()).joinToString(";") { refsAny.optString(it) }
                    null -> ""
                    else -> refsAny.toString()
                }
                db.delete("dict", "norm = ? AND source = ?", arrayOf(norm(term), source))
                db.insert("dict", null, ContentValues().apply {
                    put("term", term)
                    put("norm", norm(term))
                    put("definition", def)
                    put("refs", refs)
                    put("source", source)
                })
                n++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return n
    }

    private val marks = Regex("\\p{Mn}+")
    private val nonWord = Regex("[^a-z0-9]+")

    /** Minúsculas y sin acentos: «Jehová» → «jehova», «ñ» → «n». */
    fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(marks, "")

    /** Texto para el índice de búsqueda: solo letras y números separados por espacios. */
    fun ftsText(s: String): String = norm(s).replace(nonWord, " ").trim()
}
