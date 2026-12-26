package io.github.invisibleting.logos.data

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Lee una Biblia en JSON para importarla. Formatos aceptados:
 *  1. {"books": [{"name": "Génesis", "chapters": [{"chapter": 1, "verses": [{"verse": 1, "text": "…"}]}]}]}
 *  2. [{"abbrev": "gn", "chapters": [["v1", "v2", …], …]}, …]   (un arreglo de 66 libros)
 *  3. [{"libro": 1, "capitulo": 1, "versiculo": 1, "texto": "…"}, …]   (también book/chapter/verse/text)
 *  4. {"verses": [ …igual que el 3… ]}
 */
object Importador {

    class Error(msg: String) : Exception(msg)

    fun leer(json: String): List<VersiculoImportado> {
        val raiz = JSONTokener(json.trimStart('\uFEFF')).nextValue()
        val lista = when (raiz) {
            is JSONObject -> when {
                raiz.has("books") -> deLibros(raiz.getJSONArray("books"))
                raiz.has("verses") -> deLista(raiz.getJSONArray("verses"))
                raiz.has("libros") -> deLibros(raiz.getJSONArray("libros"))
                else -> throw Error("No reconozco el formato del archivo (no tiene «books» ni «verses»).")
            }
            is JSONArray -> {
                val primero = raiz.optJSONObject(0)
                    ?: throw Error("El archivo está vacío o no es una lista de libros o versículos.")
                if (primero.has("chapters") || primero.has("capitulos")) deLibros(raiz) else deLista(raiz)
            }
            else -> throw Error("El archivo no es JSON válido.")
        }
        if (lista.size < 100) throw Error("Solo encontré ${lista.size} versículos; revisa que el archivo sea una Biblia completa.")
        return lista
    }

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
