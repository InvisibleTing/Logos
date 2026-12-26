package io.github.invisibleting.logos.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File

data class Versiculo(val numero: Int, val texto: String)

data class Resultado(val libro: Int, val capitulo: Int, val versiculo: Int, val texto: String) {
    val referencia get() = Referencia(libro, capitulo, versiculo)
}

data class Version(
    val codigo: String,
    val nombre: String,
    val incluida: Boolean,
    val licencia: String = "",
    val credito: String = "",
)

/**
 * Acceso al texto bíblico. Las versiones libres vienen dentro de la app en
 * assets/biblias.db; las importadas viven en logos.db. Las dos bases usan la misma tabla «versiculos».
 */
class Biblia(private val context: Context, private val usuario: DatosUsuario) {

    private var base: SQLiteDatabase? = null

    /** false si el APK se compiló sin la base (por ejemplo, sin correr tools/preparar_biblia.py). */
    var disponible = false
        private set

    /** Versiones que trae la app, en el orden en que se muestran. */
    private var incluidas = listOf(Version(Prefs.VERSION_BASE, "Reina-Valera 1909", true, "Dominio público"))

    /** Copia la base desde el APK la primera vez o después de cada actualización. */
    @Synchronized
    fun abrir(versionApp: Long) {
        if (base != null) return
        val destino = context.getDatabasePath(ARCHIVO)
        runCatching {
            if (!destino.exists() || Prefs.baseCopiada != versionApp) {
                destino.parentFile?.mkdirs()
                val tmp = File(destino.parentFile, "$ARCHIVO.tmp")
                context.assets.open(ARCHIVO).use { input -> tmp.outputStream().use { input.copyTo(it) } }
                if (destino.exists()) destino.delete()
                if (!tmp.renameTo(destino)) error("no se pudo guardar la base de las Biblias")
                context.deleteDatabase("biblia_rv1909.db") // la usaban las versiones 0.1.x
                Prefs.baseCopiada = versionApp
            }
            val db = SQLiteDatabase.openDatabase(destino.path, null, SQLiteDatabase.OPEN_READONLY)
            incluidas = db.rawQuery("SELECT codigo, nombre, licencia, credito FROM versiones ORDER BY orden", null).use { c ->
                buildList {
                    while (c.moveToNext()) add(Version(c.getString(0), c.getString(1), true, c.getString(2), c.getString(3)))
                }
            }
            base = db
            disponible = true
        }.onFailure { disponible = false }
    }

    fun versiones(): List<Version> {
        val propias = incluidas.map { it.codigo }.toSet()
        return incluidas + usuario.versionesImportadas()
            .filter { it.first !in propias }
            .map { Version(it.first, it.second, false) }
    }

    fun nombreVersion(codigo: String): String =
        versiones().firstOrNull { it.codigo == codigo }?.nombre ?: codigo

    /** Si la versión elegida ya no existe (se borró), vuelve a la incluida. */
    fun versionValida(codigo: String): String =
        if (versiones().any { it.codigo == codigo }) codigo else Prefs.VERSION_BASE

    private fun dbDe(version: String): SQLiteDatabase? =
        if (incluidas.any { it.codigo == version }) base else usuario.db()

    fun capitulo(version: String, libro: Int, capitulo: Int): List<Versiculo> {
        val db = dbDe(version) ?: return emptyList()
        return db.rawQuery(
            "SELECT versiculo, texto FROM versiculos WHERE version = ? AND libro = ? AND capitulo = ? ORDER BY versiculo",
            arrayOf(version, libro.toString(), capitulo.toString())
        ).use { c ->
            buildList { while (c.moveToNext()) add(Versiculo(c.getInt(0), c.getString(1))) }
        }
    }

    /** Los mismos versículos en todas las versiones, para compararlos. */
    fun comparar(libro: Int, capitulo: Int, versiculos: Collection<Int>): List<Pair<Version, List<Versiculo>>> =
        versiones().map { v -> v to capitulo(v.codigo, libro, capitulo).filter { it.numero in versiculos } }

    /** Texto de una referencia (uno o varios versículos, o el capítulo entero si no trae versículo). */
    fun texto(version: String, ref: Referencia): String {
        val vs = capitulo(version, ref.libro, ref.capitulo)
        val elegidos = when {
            ref.desde <= 0 -> vs
            ref.hasta > ref.desde -> vs.filter { it.numero in ref.desde..ref.hasta }
            else -> vs.filter { it.numero == ref.desde }
        }
        return if (elegidos.size == 1) elegidos[0].texto
        else elegidos.joinToString(" ") { "${it.numero} ${it.texto}" }
    }

    /**
     * Busca palabras en el texto, sin importar acentos ni mayúsculas. Todas las palabras
     * deben aparecer en el versículo. Entre comillas busca la frase exacta.
     * filtro: 0 = toda la Biblia, 1 = Antiguo Testamento, 2 = Nuevo Testamento, >= 100 = libro (filtro - 100).
     */
    fun buscar(version: String, consulta: String, filtro: Int, limite: Int = 1000): List<Resultado> {
        val db = dbDe(version) ?: return emptyList()
        val q = consulta.trim()
        if (q.length < 2) return emptyList()
        val terminos = if (q.length > 2 && q.startsWith('"') && q.endsWith('"'))
            listOf(plano(q.trim('"')))
        else
            plano(q).split(Regex("\\s+")).filter { it.isNotBlank() }
        if (terminos.isEmpty()) return emptyList()
        val donde = StringBuilder("version = ? AND ")
        val args = arrayListOf(version)
        terminos.forEachIndexed { i, t ->
            if (i > 0) donde.append(" AND ")
            donde.append("plano LIKE ? ESCAPE '\\'")
            args += "%" + t.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        }
        when {
            filtro == 1 -> donde.append(" AND libro <= 39")
            filtro == 2 -> donde.append(" AND libro >= 40")
            filtro >= 100 -> { donde.append(" AND libro = ?"); args += (filtro - 100).toString() }
        }
        val sql = "SELECT libro, capitulo, versiculo, texto FROM versiculos WHERE $donde " +
            "ORDER BY libro, capitulo, versiculo LIMIT $limite"
        return db.rawQuery(sql, args.toTypedArray()).use { c ->
            buildList { while (c.moveToNext()) add(Resultado(c.getInt(0), c.getInt(1), c.getInt(2), c.getString(3))) }
        }
    }

    /** Cuántos versículos tiene una versión (para mostrar en Ajustes). */
    fun cuentaVersiculos(version: String): Int {
        val db = dbDe(version) ?: return 0
        return db.rawQuery("SELECT COUNT(*) FROM versiculos WHERE version = ?", arrayOf(version)).use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    companion object {
        const val ARCHIVO = "biblias.db"
    }
}
