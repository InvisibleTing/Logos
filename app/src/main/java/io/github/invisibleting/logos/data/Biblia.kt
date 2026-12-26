package io.github.invisibleting.logos.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File

data class Versiculo(val numero: Int, val texto: String)

data class Resultado(val libro: Int, val capitulo: Int, val versiculo: Int, val texto: String) {
    val referencia get() = Referencia(libro, capitulo, versiculo)
}

data class Version(val codigo: String, val nombre: String, val incluida: Boolean)

/**
 * Acceso al texto bíblico. La Reina-Valera 1909 (dominio público) viene dentro de la app
 * en assets/biblia_rv1909.db; las versiones importadas viven en logos.db.
 */
class Biblia(private val context: Context, private val usuario: DatosUsuario) {

    private var base: SQLiteDatabase? = null

    /** false si el APK se compiló sin la base (por ejemplo, sin correr tools/preparar_biblia.py). */
    var disponible = false
        private set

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
                tmp.renameTo(destino)
                Prefs.baseCopiada = versionApp
            }
            base = SQLiteDatabase.openDatabase(destino.path, null, SQLiteDatabase.OPEN_READONLY)
            disponible = true
        }.onFailure { disponible = false }
    }

    fun versiones(): List<Version> =
        listOf(Version(Prefs.VERSION_BASE, "Reina-Valera 1909", true)) +
            usuario.versionesImportadas().map { Version(it.first, it.second, false) }

    fun nombreVersion(codigo: String): String =
        versiones().firstOrNull { it.codigo == codigo }?.nombre ?: codigo

    /** Si la versión elegida ya no existe (se borró), vuelve a la incluida. */
    fun versionValida(codigo: String): String =
        if (versiones().any { it.codigo == codigo }) codigo else Prefs.VERSION_BASE

    private fun dbDe(version: String): Pair<SQLiteDatabase?, Boolean> =
        if (version == Prefs.VERSION_BASE) base to false else usuario.db() to true

    fun capitulo(version: String, libro: Int, capitulo: Int): List<Versiculo> {
        val (db, importada) = dbDe(version)
        db ?: return emptyList()
        val sql = if (importada)
            "SELECT versiculo, texto FROM versiculos WHERE version = ? AND libro = ? AND capitulo = ? ORDER BY versiculo"
        else
            "SELECT versiculo, texto FROM versiculos WHERE libro = ? AND capitulo = ? ORDER BY versiculo"
        val args = if (importada) arrayOf(version, libro.toString(), capitulo.toString())
        else arrayOf(libro.toString(), capitulo.toString())
        return db.rawQuery(sql, args).use { c ->
            buildList { while (c.moveToNext()) add(Versiculo(c.getInt(0), c.getString(1))) }
        }
    }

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
        val (db, importada) = dbDe(version)
        db ?: return emptyList()
        val q = consulta.trim()
        if (q.length < 2) return emptyList()
        val terminos = if (q.length > 2 && q.startsWith('"') && q.endsWith('"'))
            listOf(plano(q.trim('"')))
        else
            plano(q).split(Regex("\\s+")).filter { it.isNotBlank() }
        if (terminos.isEmpty()) return emptyList()
        val donde = StringBuilder()
        val args = ArrayList<String>()
        if (importada) { donde.append("version = ? AND "); args += version }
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
        val (db, importada) = dbDe(version)
        db ?: return 0
        val c = if (importada) db.rawQuery("SELECT COUNT(*) FROM versiculos WHERE version = ?", arrayOf(version))
        else db.rawQuery("SELECT COUNT(*) FROM versiculos", null)
        return c.use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    companion object {
        const val ARCHIVO = "biblia_rv1909.db"
    }
}
