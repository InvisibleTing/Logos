package io.github.invisibleting.logos.data

import android.content.Context
import org.json.JSONArray

/** Una entrada del diccionario bíblico. */
data class Termino(
    val termino: String,
    val categoria: String,
    val definicion: String,
    val referencias: List<String>,
    val alias: List<String> = emptyList(),
    val importado: Boolean = false,
) {
    /** Formas en que la palabra puede aparecer en un versículo. */
    val claves: List<String> by lazy { (listOf(termino) + alias).map { plano(it) } }
}

/**
 * Diccionario bíblico. El incluido (assets/diccionario.json) es texto original escrito para Logos,
 * así que se puede distribuir libremente. Se le suman los términos que el usuario importe.
 */
class Diccionario(private val context: Context, private val usuario: DatosUsuario) {

    @Volatile
    private var cache: List<Termino>? = null

    fun todos(): List<Termino> {
        cache?.let { return it }
        val incluidos = runCatching { leer(context.assets.open("diccionario.json").bufferedReader().readText()) }
            .getOrDefault(emptyList())
        val importados = usuario.terminosImportados()
        val nombres = importados.map { plano(it.termino) }.toSet()
        // Si el usuario importa un término con el mismo nombre, el suyo reemplaza al incluido.
        val lista = (incluidos.filter { plano(it.termino) !in nombres } + importados)
            .sortedBy { plano(it.termino) }
        cache = lista
        return lista
    }

    fun recargar() { cache = null }

    fun categorias(): List<String> = todos().map { it.categoria }.filter { it.isNotBlank() }.distinct().sorted()

    fun buscar(consulta: String, categoria: String?): List<Termino> {
        val q = plano(consulta.trim())
        return todos().filter { t ->
            (categoria == null || t.categoria == categoria) &&
                (q.isEmpty() || t.claves.any { it.contains(q) } || plano(t.definicion).contains(q))
        }.sortedWith(compareBy({ !it.claves.any { k -> k.startsWith(q) } }, { plano(it.termino) }))
    }

    fun porNombre(nombre: String): Termino? {
        val k = plano(nombre)
        return todos().firstOrNull { t -> t.claves.any { it == k } }
    }

    /** Términos del diccionario que aparecen en un texto (para el lector). */
    fun terminosEn(texto: String): List<Termino> {
        val p = " " + plano(texto).replace(Regex("[^\\p{L}\\p{N}]+"), " ") + " "
        return todos().filter { t -> t.claves.any { k -> k.length >= 3 && p.contains(" $k ") } }
    }

    companion object {
        /**
         * Lee un diccionario en JSON. Acepta:
         *  [{"t": "Término", "c": "Categoría", "d": "Definición", "r": ["Jn 3:16"], "a": ["alias"]}]
         *  o con nombres largos: termino/categoria/definicion/referencias/alias (o word/definition en inglés).
         */
        fun leer(json: String): List<Termino> {
            val arr = JSONArray(json)
            return buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val termino = o.optString("t").ifBlank { o.optString("termino") }.ifBlank { o.optString("word") }.trim()
                    val definicion = o.optString("d").ifBlank { o.optString("definicion") }.ifBlank { o.optString("definition") }.trim()
                    if (termino.isEmpty() || definicion.isEmpty()) continue
                    val categoria = o.optString("c").ifBlank { o.optString("categoria") }.trim()
                    val refs = (o.optJSONArray("r") ?: o.optJSONArray("referencias"))?.let { a ->
                        List(a.length()) { a.optString(it) }.filter { it.isNotBlank() }
                    } ?: emptyList()
                    val alias = (o.optJSONArray("a") ?: o.optJSONArray("alias"))?.let { a ->
                        List(a.length()) { a.optString(it) }.filter { it.isNotBlank() }
                    } ?: emptyList()
                    add(Termino(termino, categoria, definicion, refs, alias))
                }
            }
        }
    }
}
