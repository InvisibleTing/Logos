package io.github.invisibleting.logos.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.data.Referencia
import io.github.invisibleting.logos.data.Termino

enum class Seccion(val titulo: String, val icono: ImageVector) {
    INICIO("Inicio", Icons.Outlined.Home),
    BIBLIA("Biblia", Icons.AutoMirrored.Outlined.MenuBook),
    BUSCAR("Buscar", Icons.Outlined.Search),
    DICCIONARIO("Diccionario", Icons.Outlined.LocalLibrary),
    NOTAS("Mis notas", Icons.Outlined.BookmarkBorder),
}

/** Navegación sencilla de la app: una sección activa y pantallas que se abren encima. */
object Nav {
    var seccion by mutableStateOf(Seccion.INICIO)
    var ajustes by mutableStateOf(false)
    var termino by mutableStateOf<Termino?>(null)

    /** Versículo que el lector debe mostrar y resaltar al abrirse. */
    var destacado by mutableStateOf<Referencia?>(null)

    fun irA(ref: Referencia) {
        Prefs.libro = ref.libro
        Prefs.capitulo = ref.capitulo
        destacado = if (ref.desde > 0) ref else null
        ajustes = false
        termino = null
        seccion = Seccion.BIBLIA
    }

    fun abrirTermino(t: Termino) {
        termino = t
        seccion = Seccion.DICCIONARIO
    }

    /** Devuelve true si atendió el botón atrás. */
    fun atras(): Boolean = when {
        ajustes -> { ajustes = false; true }
        termino != null -> { termino = null; true }
        seccion != Seccion.INICIO -> { seccion = Seccion.INICIO; true }
        else -> false
    }
}
