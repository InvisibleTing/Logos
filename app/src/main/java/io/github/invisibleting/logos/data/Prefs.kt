package io.github.invisibleting.logos.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Ajustes de la app. Cada valor es observable desde Compose y se guarda al cambiarlo. */
object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        sp = context.getSharedPreferences("logos", Context.MODE_PRIVATE)
        tema = sp.getInt("tema", TEMA_SISTEMA)
        paleta = sp.getInt("paleta", 0)
        tamLetra = sp.getFloat("tam_letra", 19f)
        interlineado = sp.getFloat("interlineado", 1.55f)
        letraSerif = sp.getBoolean("letra_serif", true)
        version = sp.getString("version", VERSION_BASE) ?: VERSION_BASE
        comparar = sp.getString("comparar", "") ?: ""
        libro = sp.getInt("libro", 43)
        capitulo = sp.getInt("capitulo", 1)
        intro = sp.getBoolean("intro", true)
        buscarActualizaciones = sp.getBoolean("buscar_act", true)
        guiaVista = sp.getBoolean("guia_vista", false)
        numerosEnLinea = sp.getBoolean("numeros_linea", false)
        opcionesAvanzadas = sp.getBoolean("avanzadas", false)
    }

    const val TEMA_SISTEMA = 0
    const val TEMA_CLARO = 1
    const val TEMA_OSCURO = 2
    const val VERSION_BASE = "RV1909"

    private val _tema = mutableIntStateOf(TEMA_SISTEMA)
    var tema: Int
        get() = _tema.intValue
        set(v) { _tema.intValue = v; sp.edit().putInt("tema", v).apply() }

    private val _paleta = mutableIntStateOf(0)
    var paleta: Int
        get() = _paleta.intValue
        set(v) { _paleta.intValue = v; sp.edit().putInt("paleta", v).apply() }

    private val _tamLetra = mutableFloatStateOf(19f)
    var tamLetra: Float
        get() = _tamLetra.floatValue
        set(v) { _tamLetra.floatValue = v; sp.edit().putFloat("tam_letra", v).apply() }

    private val _interlineado = mutableFloatStateOf(1.55f)
    var interlineado: Float
        get() = _interlineado.floatValue
        set(v) { _interlineado.floatValue = v; sp.edit().putFloat("interlineado", v).apply() }

    private val _letraSerif = mutableStateOf(true)
    var letraSerif: Boolean
        get() = _letraSerif.value
        set(v) { _letraSerif.value = v; sp.edit().putBoolean("letra_serif", v).apply() }

    private val _version = mutableStateOf(VERSION_BASE)
    var version: String
        get() = _version.value
        set(v) { _version.value = v; sp.edit().putString("version", v).apply() }

    /** Segunda versión que se muestra debajo de cada versículo; vacío si no se compara. */
    private val _comparar = mutableStateOf("")
    var comparar: String
        get() = _comparar.value
        set(v) { _comparar.value = v; sp.edit().putString("comparar", v).apply() }

    private var _libro by mutableIntStateOf(43)
    var libro: Int
        get() = _libro
        set(v) { _libro = v; sp.edit().putInt("libro", v).apply() }

    private var _capitulo by mutableIntStateOf(1)
    var capitulo: Int
        get() = _capitulo
        set(v) { _capitulo = v; sp.edit().putInt("capitulo", v).apply() }

    private var _intro by mutableStateOf(true)
    var intro: Boolean
        get() = _intro
        set(v) { _intro = v; sp.edit().putBoolean("intro", v).apply() }

    private var _buscarAct by mutableStateOf(true)
    var buscarActualizaciones: Boolean
        get() = _buscarAct
        set(v) { _buscarAct = v; sp.edit().putBoolean("buscar_act", v).apply() }

    private var _guiaVista by mutableStateOf(false)
    var guiaVista: Boolean
        get() = _guiaVista
        set(v) { _guiaVista = v; sp.edit().putBoolean("guia_vista", v).apply() }

    private var _numerosLinea by mutableStateOf(false)
    var numerosEnLinea: Boolean
        get() = _numerosLinea
        set(v) { _numerosLinea = v; sp.edit().putBoolean("numeros_linea", v).apply() }

    private var _avanzadas by mutableStateOf(false)
    var opcionesAvanzadas: Boolean
        get() = _avanzadas
        set(v) { _avanzadas = v; sp.edit().putBoolean("avanzadas", v).apply() }

    /** Versión de la base bíblica ya copiada al teléfono (para recopiarla tras actualizar la app). */
    var baseCopiada: Long
        get() = sp.getLong("base_copiada", -1L)
        set(v) { sp.edit().putLong("base_copiada", v).apply() }

    /** Última versión cuyo aviso de actualización se descartó. */
    var versionDescartada: String
        get() = sp.getString("version_descartada", "") ?: ""
        set(v) { sp.edit().putString("version_descartada", v).apply() }

    /** Última versión instalada cuyas novedades ya se mostraron. */
    var novedadesVistas: String
        get() = sp.getString("novedades_vistas", "") ?: ""
        set(v) { sp.edit().putString("novedades_vistas", v).apply() }
}
