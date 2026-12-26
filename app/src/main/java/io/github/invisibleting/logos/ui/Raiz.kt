package io.github.invisibleting.logos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.invisibleting.logos.BuildConfig
import io.github.invisibleting.logos.LogosApp
import io.github.invisibleting.logos.data.Actualizador
import io.github.invisibleting.logos.data.Lanzamiento
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.ui.ajustes.Ajustes
import io.github.invisibleting.logos.ui.buscar.Buscar
import io.github.invisibleting.logos.ui.comun.DialogoActualizacion
import io.github.invisibleting.logos.ui.comun.DialogoNovedades
import io.github.invisibleting.logos.ui.comun.GuiaRapida
import io.github.invisibleting.logos.ui.diccionario.DetalleTermino
import io.github.invisibleting.logos.ui.diccionario.DiccionarioPantalla
import io.github.invisibleting.logos.ui.inicio.Inicio
import io.github.invisibleting.logos.ui.lector.Lector
import io.github.invisibleting.logos.ui.notas.Notas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun Raiz() {
    var lista by remember { mutableStateOf(false) }
    var actualizacion by remember { mutableStateOf<Lanzamiento?>(null) }
    var novedades by remember { mutableStateOf<Lanzamiento?>(null) }
    var guia by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            LogosApp.biblia.abrir(BuildConfig.VERSION_CODE.toLong())
            Prefs.version = LogosApp.biblia.versionValida(Prefs.version)
            if (Prefs.comparar.isNotEmpty() && LogosApp.biblia.versionValida(Prefs.comparar) != Prefs.comparar) Prefs.comparar = ""
            LogosApp.diccionario.todos() // deja el diccionario listo en memoria
        }
        lista = true
        val instalada = BuildConfig.VERSION_NAME
        when {
            !Prefs.guiaVista -> {
                guia = true
                Prefs.novedadesVistas = instalada
            }
            Prefs.novedadesVistas != instalada -> {
                Prefs.novedadesVistas = instalada
                novedades = Actualizador.deVersion(instalada)
            }
        }
        if (Prefs.buscarActualizaciones) {
            runCatching { Actualizador.ultimo() }.getOrNull()?.let { l ->
                if (Actualizador.esMasNueva(l.version) && l.version != Prefs.versionDescartada) actualizacion = l
            }
        }
    }

    BackHandler(enabled = Nav.ajustes || Nav.termino != null || Nav.seccion != Seccion.INICIO) { Nav.atras() }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (!lista) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        } else {
            Scaffold(
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Seccion.entries.forEach { s ->
                            NavigationBarItem(
                                selected = Nav.seccion == s,
                                onClick = {
                                    if (Nav.seccion == s && s == Seccion.DICCIONARIO) Nav.termino = null
                                    Nav.seccion = s
                                },
                                icon = { Icon(s.icono, contentDescription = null) },
                                label = { Text(s.titulo, maxLines = 1) },
                            )
                        }
                    }
                }
            ) { pad ->
                Box(Modifier.padding(bottom = pad.calculateBottomPadding()).fillMaxSize()) {
                    AnimatedContent(
                        targetState = Nav.seccion,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "seccion",
                    ) { s ->
                        when (s) {
                            Seccion.INICIO -> Inicio()
                            Seccion.BIBLIA -> Lector()
                            Seccion.BUSCAR -> Buscar()
                            Seccion.DICCIONARIO -> {
                                val t = Nav.termino
                                if (t == null) DiccionarioPantalla() else DetalleTermino(t)
                            }
                            Seccion.NOTAS -> Notas()
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = Nav.ajustes,
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut(),
            ) {
                Ajustes(
                    alCerrar = { Nav.ajustes = false },
                    verGuia = { guia = true },
                    verActualizacion = { actualizacion = it },
                    verNovedades = { novedades = it },
                )
            }
        }
    }

    if (guia) GuiaRapida(alCerrar = { guia = false; Prefs.guiaVista = true })
    novedades?.let { DialogoNovedades(it, alCerrar = { novedades = null }) }
    actualizacion?.let { l ->
        DialogoActualizacion(
            lanzamiento = l,
            alCerrar = { actualizacion = null },
            alDescartar = { Prefs.versionDescartada = l.version; actualizacion = null },
        )
    }
}
