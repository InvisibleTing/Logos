package io.github.invisibleting.logos.data

import android.util.JsonReader
import android.util.JsonToken
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.InputStreamReader

/**
 * Lee una Biblia en JSON para importarla. Formatos aceptados:
 *  1. {"books": [{"name": "Génesis", "chapters": [{"chapter": 1, "verses": [{"verse": 1, "text": "…"}]}]}]}
 *  2. [{"abbrev": "gn", "chapters": [["v1", "v2", …], …]}, …]   (un arreglo de 66 libros)
 *  3. [{"libro": 1, "capitulo": 1, "versiculo": 1, "texto": "…"}, …]   (también book/chapter/verse/text)
 *  4. {"verses": [ …igual que el 3… ]}
 *  5. {"local_title": "…", "books": [{"usfm": "GEN", "chapters": [{"usfm": "GEN.1",
 *      "items": [{"type": "verse", "verse_numbers": [1], "lines": ["…"]}]}]}]}
 *     (libros con códigos USFM y capítulos divididos en «items»)
 *
 * El archivo se lee por partes con JsonReader y se descartan los campos pesados que no hacen
 * falta (como «html»), para que un archivo de 30 MB no agote la memoria del teléfono.
 */
object Importador {

    class Error(msg: String) : Exception(msg)

    /** Lo que se sacó del archivo: los versículos y, si el archivo los trae, un nombre y una abreviatura. */
    class Lectura(val versiculos: List<VersiculoImportado>, val nombre: String?, val codigo: String?)

    /** Campos que se saltan al leer: copias en HTML y enlaces que no sirven para importar. */
    private val IGNORAR = setOf("html", "rlw_lines", "previous", "next")

    /** Códigos USFM de los 66 libros, en orden (con algunas variantes). */
    private val USFM: List<List<String>> = (
        "GEN EXO LEV NUM DEU JOS JDG RUT 1SA 2SA 1KI 2KI 1CH 2CH EZR NEH EST JOB PSA PRO ECC SNG/SOS " +
            "ISA JER LAM EZK/EZE DAN HOS JOL/JOE AMO OBA JON MIC NAM/NAH HAB ZEP HAG ZEC MAL " +
            "MAT MRK/MAR LUK JHN/JOH ACT ROM 1CO 2CO GAL EPH PHP/PHI COL 1TH 2TH 1TI 2TI TIT PHM HEB JAS " +
            "1PE 2PE 1JN 2JN 3JN JUD REV"
        ).split(" ").map { it.split("/") }

    private fun libroUsfm(codigo: String): Int? {
        val c = codigo.trim().uppercase()
        val i = USFM.indexOfFirst { c in it }
        return if (i >= 0) i + 1 else null
    }

    fun leer(entrada: InputStream): Lectura {
        val raiz = try {
            JsonReader(InputStreamReader(sinBom(entrada), Charsets.UTF_8)).use { r ->
                r.isLenient = true
                leerValor(r)
            }
        } catch (e: OutOfMemoryError) {
            throw Error("El archivo es demasiado grande para la memoria de este teléfono.")
        } catch (e: Error) {
            throw e
        } catch (e: Exception) {
            throw Error("El archivo no es JSON válido.")
        }

        var nombre: String? = null
        var codigo: String? = null
        val lista = when (raiz) {
            is JSONObject -> {
                nombre = raiz.optString("local_title").ifBlank { raiz.optString("title") }.ifBlank { null }
                codigo = raiz.optString("local_abbreviation").ifBlank { raiz.optString("abbreviation") }.ifBlank { null }
                when {
                    raiz.has("books") && esUsfm(raiz.getJSONArray("books")) -> deUsfm(raiz.getJSONArray("books"))
                    raiz.has("books") -> deLibros(raiz.getJSONArray("books"))
                    raiz.has("verses") -> deLista(raiz.getJSONArray("verses"))
                    raiz.has("libros") -> deLibros(raiz.getJSONArray("libros"))
                    else -> throw Error("No reconozco el formato del archivo (no tiene «books» ni «verses»).")
                }
            }
            is JSONArray -> {
                val primero = raiz.optJSONObject(0)
                    ?: throw Error("El archivo está vacío o no es una lista de libros o versículos.")
                if (primero.has("chapters") || primero.has("capitulos")) deLibros(raiz) else deLista(raiz)
            }
            else -> throw Error("El archivo no es JSON válido.")
        }
        if (lista.size < 100) throw Error("Solo encontré ${lista.size} versículos; revisa que el archivo sea una Biblia completa.")
        return Lectura(lista, nombre, codigo)
    }

    // ---------- lectura por partes ----------

    /** Salta la marca BOM de UTF-8 si el archivo la trae. */
    private fun sinBom(entrada: InputStream): InputStream {
        val b = BufferedInputStream(entrada, 64 * 1024)
        b.mark(3)
        val bom = ByteArray(3)
        val n = b.read(bom)
        val tiene = n == 3 && bom[0] == 0xEF.toByte() && bom[1] == 0xBB.toByte() && bom[2] == 0xBF.toByte()
        if (!tiene) b.reset()
        return b
    }

    private fun leerValor(r: JsonReader): Any = when (r.peek()) {
        JsonToken.BEGIN_OBJECT -> {
            val o = JSONObject()
            r.beginObject()
            while (r.hasNext()) {
                val k = r.nextName()
                if (k in IGNORAR) r.skipValue() else o.put(k, leerValor(r))
            }
            r.endObject()
            o
        }
        JsonToken.BEGIN_ARRAY -> {
            val a = JSONArray()
            r.beginArray()
            while (r.hasNext()) a.put(leerValor(r))
            r.endArray()
            a
        }
        JsonToken.STRING -> r.nextString()
        JsonToken.NUMBER -> {
            val s = r.nextString()
            s.toLongOrNull() ?: s.toDoubleOrNull() ?: s
        }
        JsonToken.BOOLEAN -> r.nextBoolean()
        JsonToken.NULL -> { r.nextNull(); JSONObject.NULL }
        else -> throw Error("El archivo no es JSON válido.")
    }

    // ---------- formato 5: libros con códigos USFM y capítulos con «items» ----------

    private fun esUsfm(libros: JSONArray): Boolean {
        val lib = libros.optJSONObject(0) ?: return false
        val cap = lib.optJSONArray("chapters")?.optJSONObject(0) ?: return false
        return lib.has("usfm") && cap.has("items")
    }

    private fun deUsfm(libros: JSONArray): List<VersiculoImportado> {
        // Un versículo puede venir partido en varios «items» (poesía): se juntan en orden.
        val textos = LinkedHashMap<Triple<Int, Int, Int>, String>(32000)
        for (i in 0 until libros.length()) {
            val lib = libros.optJSONObject(i) ?: continue
            // Los libros deuterocanónicos (Tobías, Macabeos…) no están entre los 66 y se dejan fuera.
            val num = libroUsfm(lib.optString("usfm"))
                ?: Libros.buscar(lib.optString("human"))?.takeIf { lib.optString("usfm").isBlank() }
                ?: continue
            val caps = lib.optJSONArray("chapters") ?: continue
            for (c in 0 until caps.length()) {
                val cap = caps.optJSONObject(c) ?: continue
                // «GEN.1» → 1; las introducciones («GEN.INTRO») se saltan.
                val nc = cap.optString("usfm").substringAfterLast('.').toIntOrNull() ?: continue
                val items = cap.optJSONArray("items") ?: continue
                for (j in 0 until items.length()) {
                    val item = items.optJSONObject(j) ?: continue
                    if (item.optString("type") != "verse") continue
                    // Si une varios versículos ([3, 4]), el texto queda en el primero.
                    val nv = item.optJSONArray("verse_numbers")?.optInt(0, -1) ?: -1
                    if (nv <= 0) continue
                    val lineas = item.optJSONArray("lines") ?: continue
                    val t = limpiar((0 until lineas.length()).joinToString(" ") { k -> lineas.optString(k) })
                    if (t.isEmpty()) continue
                    val clave = Triple(num, nc, nv)
                    textos[clave] = textos[clave]?.let { "$it $t" } ?: t
                }
            }
        }
        return textos.map { (k, t) -> VersiculoImportado(k.first, k.second, k.third, t) }
    }

    // ---------- formatos 1 a 4 ----------

    private fun numeroLibro(o: JSONObject, indice: Int): Int {
        for (k in listOf("book_id", "bookId", "numero", "number", "libro_id")) {
            val n = o.optInt(k, -1)
            if (n in 1..66) return n
        }
        for (k in listOf("name", "nombre", "book", "libro", "abbrev", "abrev")) {
            val v = o.opt(k)
            if (v is Number && v.toInt() in 1..66) return v.toInt()
            if (v is String) Libros.buscar(v)?.let { return it }
        }
        if (indice in 0..65) return indice + 1
        throw Error("No pude identificar el libro número ${indice + 1}.")
    }

    private fun deLibros(libros: JSONArray): List<VersiculoImportado> {
        val out = ArrayList<VersiculoImportado>(32000)
        for (i in 0 until libros.length()) {
            val lib = libros.optJSONObject(i) ?: continue
            val num = numeroLibro(lib, i)
            val caps = lib.optJSONArray("chapters") ?: lib.optJSONArray("capitulos") ?: continue
            for (c in 0 until caps.length()) {
                when (val cap = caps.get(c)) {
                    is JSONArray -> for (v in 0 until cap.length()) {
                        val t = limpiar(cap.optString(v))
                        if (t.isNotEmpty()) out += VersiculoImportado(num, c + 1, v + 1, t)
                    }
                    is JSONObject -> {
                        val nc = cap.optInt("chapter", cap.optInt("capitulo", c + 1))
                        val vs = cap.optJSONArray("verses") ?: cap.optJSONArray("versiculos") ?: continue
                        for (v in 0 until vs.length()) {
                            when (val ver = vs.get(v)) {
                                is JSONObject -> {
                                    val nv = ver.optInt("verse", ver.optInt("versiculo", v + 1))
                                    val t = limpiar(ver.optString("text").ifBlank { ver.optString("texto") })
                                    if (t.isNotEmpty()) out += VersiculoImportado(num, nc, nv, t)
                                }
                                is String -> limpiar(ver).takeIf { it.isNotEmpty() }
                                    ?.let { out += VersiculoImportado(num, nc, v + 1, it) }
                            }
                        }
                    }
                }
            }
        }
        return out
    }

    private fun deLista(vs: JSONArray): List<VersiculoImportado> {
        val out = ArrayList<VersiculoImportado>(vs.length())
        for (i in 0 until vs.length()) {
            val o = vs.optJSONObject(i) ?: continue
            val libroValor = o.opt("book_id") ?: o.opt("libro") ?: o.opt("book") ?: o.opt("book_name")
            val libro = when (libroValor) {
                is Number -> libroValor.toInt()
                is String -> libroValor.toIntOrNull() ?: Libros.buscar(libroValor)
                else -> null
            } ?: continue
            if (libro !in 1..66) continue
            val cap = o.optInt("chapter", o.optInt("capitulo", -1))
            val ver = o.optInt("verse", o.optInt("versiculo", -1))
            val t = limpiar(o.optString("text").ifBlank { o.optString("texto") })
            if (cap > 0 && ver > 0 && t.isNotEmpty()) out += VersiculoImportado(libro, cap, ver, t)
        }
        return out
    }

    /** Quita etiquetas HTML o de Strong que traen algunos archivos. */
    private fun limpiar(s: String): String =
        s.replace(Regex("<[^>]+>"), "")
            .replace(Regex("\\{[^}]*\\}"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
}
