package io.github.invisibleting.logos.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Una marca sobre un versículo: color de subrayado, favorito y nota. */
data class Marca(
    val libro: Int,
    val capitulo: Int,
    val versiculo: Int,
    val color: Int,
    val favorito: Boolean,
    val nota: String,
    val fecha: Long,
) {
    val referencia get() = Referencia(libro, capitulo, versiculo)
}

/**
 * Base de datos propia del usuario (logos.db): subrayados, notas, favoritos,
 * versiones importadas y términos de diccionario importados.
 */
class DatosUsuario(context: Context) :
    SQLiteOpenHelper(context, "logos.db", null, 1) {

    /** Sube cada vez que cambian las marcas, para que las pantallas se refresquen. */
    private val _cambios = MutableStateFlow(0)
    val cambios: StateFlow<Int> = _cambios

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE marcas (
                libro INTEGER NOT NULL, capitulo INTEGER NOT NULL, versiculo INTEGER NOT NULL,
                color INTEGER NOT NULL DEFAULT 0, favorito INTEGER NOT NULL DEFAULT 0,
                nota TEXT NOT NULL DEFAULT '', fecha INTEGER NOT NULL,
                PRIMARY KEY (libro, capitulo, versiculo))"""
        )
        db.execSQL("CREATE TABLE versiones (codigo TEXT PRIMARY KEY, nombre TEXT NOT NULL, fecha INTEGER NOT NULL)")
        db.execSQL(
            """CREATE TABLE versiculos (
                version TEXT NOT NULL, libro INTEGER NOT NULL, capitulo INTEGER NOT NULL,
                versiculo INTEGER NOT NULL, texto TEXT NOT NULL, plano TEXT NOT NULL)"""
        )
        db.execSQL("CREATE INDEX idx_vers ON versiculos (version, libro, capitulo, versiculo)")
        db.execSQL(
            """CREATE TABLE diccionario (
                termino TEXT PRIMARY KEY, categoria TEXT NOT NULL DEFAULT '',
                definicion TEXT NOT NULL, referencias TEXT NOT NULL DEFAULT '')"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Versión 1: aún no hay migraciones.
    }

    // ---------- marcas ----------

    private fun avisar() { _cambios.value = _cambios.value + 1 }

    fun marcasDe(libro: Int, capitulo: Int): Map<Int, Marca> =
        readableDatabase.rawQuery(
            "SELECT libro, capitulo, versiculo, color, favorito, nota, fecha FROM marcas WHERE libro = ? AND capitulo = ?",
            arrayOf(libro.toString(), capitulo.toString())
        ).use { c ->
            buildMap { while (c.moveToNext()) leerMarca(c).let { put(it.versiculo, it) } }
        }

    fun marca(libro: Int, capitulo: Int, versiculo: Int): Marca? =
        readableDatabase.rawQuery(
            "SELECT libro, capitulo, versiculo, color, favorito, nota, fecha FROM marcas WHERE libro = ? AND capitulo = ? AND versiculo = ?",
            arrayOf(libro.toString(), capitulo.toString(), versiculo.toString())
        ).use { c -> if (c.moveToFirst()) leerMarca(c) else null }

    /** tipo: 0 subrayados, 1 notas, 2 favoritos. */
    fun listarMarcas(tipo: Int): List<Marca> {
        val donde = when (tipo) {
            0 -> "color > 0"
            1 -> "nota <> ''"
            else -> "favorito = 1"
        }
        return readableDatabase.rawQuery(
            "SELECT libro, capitulo, versiculo, color, favorito, nota, fecha FROM marcas WHERE $donde ORDER BY fecha DESC",
            null
        ).use { c -> buildList { while (c.moveToNext()) add(leerMarca(c)) } }
    }

    private fun leerMarca(c: android.database.Cursor) = Marca(
        libro = c.getInt(0), capitulo = c.getInt(1), versiculo = c.getInt(2),
        color = c.getInt(3), favorito = c.getInt(4) == 1, nota = c.getString(5) ?: "",
        fecha = c.getLong(6),
    )

    private fun guardar(m: Marca) {
        val db = writableDatabase
        if (m.color == 0 && !m.favorito && m.nota.isBlank()) {
            db.delete(
                "marcas", "libro = ? AND capitulo = ? AND versiculo = ?",
                arrayOf(m.libro.toString(), m.capitulo.toString(), m.versiculo.toString())
            )
        } else {
            db.insertWithOnConflict("marcas", null, ContentValues().apply {
                put("libro", m.libro); put("capitulo", m.capitulo); put("versiculo", m.versiculo)
                put("color", m.color); put("favorito", if (m.favorito) 1 else 0)
                put("nota", m.nota); put("fecha", System.currentTimeMillis())
            }, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    private fun base(libro: Int, capitulo: Int, versiculo: Int) =
        marca(libro, capitulo, versiculo) ?: Marca(libro, capitulo, versiculo, 0, false, "", 0)

    fun subrayar(libro: Int, capitulo: Int, versiculos: Collection<Int>, color: Int) {
        writableDatabase.beginTransaction()
        try {
            versiculos.forEach { guardar(base(libro, capitulo, it).copy(color = color)) }
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
        avisar()
    }

    fun favorito(libro: Int, capitulo: Int, versiculos: Collection<Int>, valor: Boolean) {
        writableDatabase.beginTransaction()
        try {
            versiculos.forEach { guardar(base(libro, capitulo, it).copy(favorito = valor)) }
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
        avisar()
    }

    fun nota(libro: Int, capitulo: Int, versiculo: Int, texto: String) {
        guardar(base(libro, capitulo, versiculo).copy(nota = texto.trim()))
        avisar()
    }

    fun borrarMarca(m: Marca, tipo: Int) {
        val actual = marca(m.libro, m.capitulo, m.versiculo) ?: return
        guardar(
            when (tipo) {
                0 -> actual.copy(color = 0)
                1 -> actual.copy(nota = "")
                else -> actual.copy(favorito = false)
            }
        )
        avisar()
    }

    // ---------- versiones importadas ----------

    fun versionesImportadas(): List<Pair<String, String>> =
        readableDatabase.rawQuery("SELECT codigo, nombre FROM versiones ORDER BY fecha", null).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0) to c.getString(1)) }
        }

    fun borrarVersion(codigo: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("versiculos", "version = ?", arrayOf(codigo))
            db.delete("versiones", "codigo = ?", arrayOf(codigo))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Guarda una versión completa de una vez. Reemplaza la anterior con el mismo código. */
    fun guardarVersion(
        codigo: String,
        nombre: String,
        versiculos: List<VersiculoImportado>,
        progreso: (Float) -> Unit,
    ) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("versiculos", "version = ?", arrayOf(codigo))
            db.insertWithOnConflict("versiones", null, ContentValues().apply {
                put("codigo", codigo); put("nombre", nombre); put("fecha", System.currentTimeMillis())
            }, SQLiteDatabase.CONFLICT_REPLACE)
            val st = db.compileStatement(
                "INSERT INTO versiculos (version, libro, capitulo, versiculo, texto, plano) VALUES (?, ?, ?, ?, ?, ?)"
            )
            versiculos.forEachIndexed { i, v ->
                st.clearBindings()
                st.bindString(1, codigo)
                st.bindLong(2, v.libro.toLong())
                st.bindLong(3, v.capitulo.toLong())
                st.bindLong(4, v.versiculo.toLong())
                st.bindString(5, v.texto)
                st.bindString(6, plano(v.texto))
                st.executeInsert()
                if (i % 500 == 0) progreso(i.toFloat() / versiculos.size)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        progreso(1f)
    }

    fun db(): SQLiteDatabase = readableDatabase

    // ---------- diccionario importado ----------

    fun guardarTerminos(terminos: List<Termino>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            terminos.forEach { t ->
                db.insertWithOnConflict("diccionario", null, ContentValues().apply {
                    put("termino", t.termino); put("categoria", t.categoria)
                    put("definicion", t.definicion); put("referencias", t.referencias.joinToString("|"))
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun terminosImportados(): List<Termino> =
        readableDatabase.rawQuery("SELECT termino, categoria, definicion, referencias FROM diccionario", null).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    Termino(
                        termino = c.getString(0), categoria = c.getString(1), definicion = c.getString(2),
                        referencias = c.getString(3).split('|').filter { it.isNotBlank() }, importado = true,
                    )
                )
            }
        }

    fun borrarTerminosImportados() {
        writableDatabase.delete("diccionario", null, null)
    }
}

data class VersiculoImportado(val libro: Int, val capitulo: Int, val versiculo: Int, val texto: String)
