package io.github.invisibleting.logos.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.util.JsonReader
import android.util.JsonToken
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.ZipFile

/** Una Biblia encontrada en el archivo elegido. */
data class Found(val key: String, val title: String, val entry: String?, val size: Long)

/**
 * Importa las Biblias en JSON de bible-data-es-spa (el zip completo o un .json suelto).
 * Los textos no van dentro de la app: cada persona importa los suyos.
 */
object Importer {
    private val KNOWN = mapOf(
        "RVR1960" to "Reina-Valera 1960",
        "LBLA" to "La Biblia de las Américas",
        "NVI" to "Nueva Versión Internacional",
        "NVI-ES" to "Nueva Versión Internacional (Castellano)",
        "NBLA" to "Nueva Biblia de las Américas",
        "NTV" to "Nueva Traducción Viviente",
        "RVA2015" to "Reina Valera Actualizada",
        "RVC" to "Reina Valera Contemporánea",
        "DHH94I" to "Dios Habla Hoy",
        "DHHS94" to "Dios Habla Hoy Estándar",
        "TLA" to "Traducción en Lenguaje Actual",
        "TLAI" to "Traducción en Lenguaje Actual Interconfesional",
    )
    private val ORDER = listOf("RVR1960", "LBLA", "NVI", "NBLA", "NTV", "RVA2015", "RVC", "NVI-ES", "TLA", "TLAI", "DHH94I", "DHHS94")
    val DEFAULTS = setOf("RVR1960", "LBLA", "NVI")

    private fun workDir(context: Context) = File(context.cacheDir, "import").apply { mkdirs() }
    private fun source(context: Context) = File(workDir(context), "fuente.bin")

    fun cleanup(context: Context) {
        workDir(context).deleteRecursively()
    }

    private fun keyFor(path: String): String {
        val file = path.substringAfterLast('/')
        var abbr = file.substringBefore("_vid_").substringBefore(".json").uppercase()
        if (path.contains("spa_es/")) abbr += "-ES"
        return abbr
    }

    /** Copia el archivo elegido y dice qué Biblias trae. */
    fun scan(context: Context, uri: Uri): List<Found> {
        cleanup(context)
        val f = source(context)
        context.contentResolver.openInputStream(uri)!!.use { input ->
            f.outputStream().use { input.copyTo(it, 1 shl 16) }
        }
        val isZip = f.inputStream().use { s ->
            val b = ByteArray(2)
            s.read(b) == 2 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte()
        }
        val found = if (isZip) {
            ZipFile(f).use { z ->
                z.entries().asSequence()
                    .filter { !it.isDirectory && it.name.endsWith(".json") && ("/" + it.name).contains("/data/") }
                    .map { e -> keyFor(e.name).let { k -> Found(k, KNOWN[k] ?: k, e.name, e.size) } }
                    .toList()
            }
        } else {
            val (abbr, title) = f.inputStream().use { readHeader(it) }
            val k = abbr.ifBlank { "BIBLIA" }.uppercase()
            listOf(Found(k, title.ifBlank { KNOWN[k] ?: k }, null, f.length()))
        }
        return found.sortedBy { ORDER.indexOf(it.key).let { i -> if (i < 0) 99 else i } }
    }

    private fun readHeader(input: InputStream): Pair<String, String> {
        var abbr = ""
        var title = ""
        JsonReader(InputStreamReader(BufferedInputStream(input), Charsets.UTF_8)).use { r ->
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "local_abbreviation" -> abbr = r.nextStringOrEmpty()
                    "local_title" -> title = r.nextStringOrEmpty()
                    "books" -> return abbr to title
                    else -> r.skipValue()
                }
            }
        }
        return abbr to title
    }

    private fun JsonReader.nextStringOrEmpty(): String =
        if (peek() == JsonToken.NULL) { nextNull(); "" } else nextString()

    /** Importa las Biblias elegidas. progress(0..1, texto). */
    fun import(context: Context, chosen: List<Found>, progress: (Float, String) -> Unit) {
        val db = Db.db
        val f = source(context)
        val totalBooks = chosen.size * 66f
        var doneBooks = 0
        val zip = if (chosen.any { it.entry != null }) ZipFile(f) else null
        try {
            chosen.forEachIndexed { pos, item ->
                progress(doneBooks / totalBooks, "${item.key} · preparando")
                val stream = if (item.entry != null) zip!!.getInputStream(zip.getEntry(item.entry)) else f.inputStream()
                stream.use { s ->
                    readBible(db, s, item, pos) { bookName ->
                        doneBooks++
                        progress((doneBooks / totalBooks).coerceAtMost(0.99f), "${item.key} · $bookName")
                    }
                }
            }
        } finally {
            zip?.close()
        }
        progress(1f, "Listo")
    }

    private class Acc(val verse: Int, val end: Int, val heading: String, val para: Boolean, val text: StringBuilder)

    private fun readBible(db: SQLiteDatabase, input: InputStream, item: Found, pos: Int, onBook: (String) -> Unit) {
        val verseSql = db.compileStatement(
            "INSERT INTO verses(version, book, chapter, verse, verse_end, heading, para, text) VALUES(?,?,?,?,?,?,?,?)"
        )
        val ftsSql = db.compileStatement("INSERT INTO verses_fts(docid, text) VALUES(?,?)")
        var title = item.title
        var copyright = ""
        JsonReader(InputStreamReader(BufferedInputStream(input, 1 shl 16), Charsets.UTF_8)).use { r ->
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "local_title" -> r.nextStringOrEmpty().let { if (it.isNotBlank() && item.entry == null) title = it }
                    "copyright" -> copyright = readCopyright(r)
                    "books" -> {
                        Bible.deleteVersion(item.key)
                        r.beginArray()
                        var idx = 0
                        while (r.hasNext()) {
                            val name = readBook(r, db, item.key, idx, verseSql, ftsSql)
                            idx++
                            onBook(name)
                        }
                        r.endArray()
                    }
                    else -> r.skipValue()
                }
            }
            r.endObject()
        }
        db.insertWithOnConflict("versions", null, ContentValues().apply {
            put("abbr", item.key)
            put("title", title)
            put("copyright", copyright)
            put("pos", pos)
        }, SQLiteDatabase.CONFLICT_REPLACE)
        verseSql.close()
        ftsSql.close()
    }

    private fun readCopyright(r: JsonReader): String {
        if (r.peek() == JsonToken.NULL) { r.nextNull(); return "" }
        var text = ""
        r.beginObject()
        while (r.hasNext()) {
            if (r.nextName() == "text") text = r.nextStringOrEmpty() else r.skipValue()
        }
        r.endObject()
        return text
    }

    private fun readBook(
        r: JsonReader, db: SQLiteDatabase, version: String, idx: Int,
        verseSql: android.database.sqlite.SQLiteStatement, ftsSql: android.database.sqlite.SQLiteStatement
    ): String {
        var usfm = ""
        var name = ""
        var chapters = 0
        db.beginTransaction()
        try {
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "usfm" -> usfm = r.nextStringOrEmpty()
                    "human" -> name = r.nextStringOrEmpty()
                    "chapters" -> {
                        r.beginArray()
                        while (r.hasNext()) {
                            if (readChapter(r, version, usfm, verseSql, ftsSql)) chapters++
                        }
                        r.endArray()
                    }
                    else -> r.skipValue()
                }
            }
            r.endObject()
            db.insertWithOnConflict("books", null, ContentValues().apply {
                put("version", version); put("idx", idx); put("usfm", usfm)
                put("name", name.ifBlank { Bible.NAMES[usfm] ?: usfm }); put("chapters", chapters)
            }, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return name
    }

    /** Lee un capítulo; devuelve true si tenía versículos. */
    private fun readChapter(
        r: JsonReader, version: String, bookUsfm: String,
        verseSql: android.database.sqlite.SQLiteStatement, ftsSql: android.database.sqlite.SQLiteStatement
    ): Boolean {
        var chapter = 0
        val verses = ArrayList<Acc>()
        r.beginObject()
        while (r.hasNext()) {
            when (r.nextName()) {
                "usfm" -> chapter = r.nextStringOrEmpty().substringAfterLast('.').toIntOrNull() ?: 0
                "items" -> readItems(r, verses)
                else -> r.skipValue()
            }
        }
        r.endObject()
        if (chapter <= 0 || verses.isEmpty()) return false
        for (a in verses) {
            val text = a.text.toString().trim()
            verseSql.clearBindings()
            verseSql.bindString(1, version)
            verseSql.bindString(2, bookUsfm)
            verseSql.bindLong(3, chapter.toLong())
            verseSql.bindLong(4, a.verse.toLong())
            verseSql.bindLong(5, a.end.toLong())
            verseSql.bindString(6, a.heading)
            verseSql.bindLong(7, if (a.para) 1 else 0)
            verseSql.bindString(8, text)
            val id = verseSql.executeInsert()
            ftsSql.clearBindings()
            ftsSql.bindLong(1, id)
            ftsSql.bindString(2, Db.ftsText(text))
            ftsSql.executeInsert()
        }
        return true
    }

    /**
     * Cada elemento es un título (heading/section), una etiqueta (título de salmo o «Selah»)
     * o un versículo con sus líneas. Los títulos se guardan junto al versículo que sigue;
     * las líneas que empiezan con «~» son títulos de salmo (se muestran en cursiva).
     */
    private fun readItems(r: JsonReader, out: ArrayList<Acc>) {
        val pending = ArrayList<String>()
        r.beginArray()
        while (r.hasNext()) {
            var type = ""
            val nums = ArrayList<Int>()
            val lines = ArrayList<String>()
            var np = false
            r.beginObject()
            while (r.hasNext()) {
                when (r.nextName()) {
                    "type" -> type = r.nextStringOrEmpty()
                    "verse_numbers" -> { r.beginArray(); while (r.hasNext()) nums += r.nextInt(); r.endArray() }
                    "lines" -> {
                        r.beginArray()
                        while (r.hasNext()) r.nextStringOrEmpty().trim().let { if (it.isNotEmpty()) lines += it }
                        r.endArray()
                    }
                    "np" -> np = if (r.peek() == JsonToken.BOOLEAN) r.nextBoolean() else { r.skipValue(); false }
                    else -> r.skipValue()
                }
            }
            r.endObject()
            if (lines.isEmpty()) continue
            val last = out.lastOrNull()
            when {
                type == "verse" && nums.isEmpty() -> last?.text?.append('\n')?.append(lines.joinToString("\n"))
                type == "verse" -> {
                    val n = nums.first()
                    if (last != null && last.verse == n) {
                        last.text.append(if (np) "\n" else " ").append(lines.joinToString("\n"))
                    } else {
                        out += Acc(n, nums.last(), pending.joinToString("\n"), np, StringBuilder(lines.joinToString("\n")))
                        pending.clear()
                    }
                }
                type.startsWith("heading") || type.startsWith("section") -> pending += lines
                type == "label" -> {
                    if (last == null || pending.isNotEmpty()) {
                        pending.addAll(lines.map { "~$it" })
                    } else {
                        last.text.append("  ").append(lines.joinToString(" "))
                    }
                }
                else -> {}
            }
        }
        r.endArray()
    }
}
