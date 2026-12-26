package io.github.invisibleting.logos.ui.comun

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.invisibleting.logos.BuildConfig
import io.github.invisibleting.logos.R
import io.github.invisibleting.logos.data.Actualizador
import io.github.invisibleting.logos.data.Lanzamiento
import kotlinx.coroutines.launch

/** La paloma y el libro del ícono. */
@Composable
fun MarcaLogos(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.marca_logos), contentDescription = "Logos", modifier = modifier)
}

/** Muestra notas de versión escritas en Markdown sencillo (títulos, viñetas y **negritas**). */
@Composable
fun TextoNovedades(md: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        md.lines().map { it.trimEnd() }.filter { it.isNotBlank() }.forEach { linea ->
            when {
                linea.startsWith("#") -> Text(
                    linea.trimStart('#').trim(), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)
                )
                linea.trimStart().startsWith("- ") || linea.trimStart().startsWith("* ") -> Row {
                    Text("•  ", color = MaterialTheme.colorScheme.secondary)
                    Text(negritas(linea.trimStart().drop(2)), style = MaterialTheme.typography.bodyMedium)
                }
                else -> Text(negritas(linea), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun negritas(s: String) = buildAnnotatedString {
    val partes = s.split("**")
    partes.forEachIndexed { i, p ->
        if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(p) } else append(p)
    }
}

@Composable
fun DialogoNovedades(l: Lanzamiento, alCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Novedades de la versión ${l.version}") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                TextoNovedades(l.notas.ifBlank { "Mejoras y correcciones." })
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Entendido") } },
    )
}

@Composable
fun DialogoActualizacion(lanzamiento: Lanzamiento, alCerrar: () -> Unit, alDescartar: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var progreso by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (progreso == null) alCerrar() },
        title = { Text("Hay una nueva versión: ${lanzamiento.version}") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "Tienes la ${BuildConfig.VERSION_NAME}. Esto trae la nueva:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                TextoNovedades(lanzamiento.notas.ifBlank { "Mejoras y correcciones." })
                progreso?.let {
                    Spacer(Modifier.height(16.dp))
                    Text("Descargando… ${(it * 100).toInt()} %", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth())
                }
                error?.let {
                    Spacer(Modifier.height(12.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = progreso == null,
                onClick = {
                    val url = lanzamiento.apk
                    if (url == null) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(lanzamiento.pagina)))
                        alCerrar()
                        return@TextButton
                    }
                    error = null
                    progreso = 0f
                    scope.launch {
                        runCatching { Actualizador.descargar(context, url) { p -> progreso = p } }
                            .onSuccess { apk ->
                                progreso = null
                                if (!Actualizador.instalar(context, apk)) {
                                    error = "Permite «Instalar apps desconocidas» para Logos y vuelve a tocar Actualizar."
                                }
                            }
                            .onFailure {
                                progreso = null
                                error = "No se pudo descargar: ${it.message ?: "error de red"}"
                            }
                    }
                },
            ) { Text("Actualizar") }
        },
        dismissButton = {
            Row {
                TextButton(enabled = progreso == null, onClick = alDescartar) { Text("Omitir esta") }
                TextButton(enabled = progreso == null, onClick = alCerrar) { Text("Luego") }
            }
        },
    )
}

private data class PaginaGuia(val icono: ImageVector, val titulo: String, val texto: String)

private val paginasGuia = listOf(
    PaginaGuia(
        Icons.AutoMirrored.Outlined.MenuBook, "Lee sin internet",
        "Vienen cinco versiones dentro de la app: cámbialas o compáralas con el botón de arriba a la izquierda. Toca el nombre del libro arriba para cambiar de libro y capítulo.",
    ),
    PaginaGuia(
        Icons.Outlined.TouchApp, "Toca un versículo",
        "Al tocarlo se selecciona: puedes subrayarlo con colores, escribir una nota, marcarlo como favorito, copiarlo o compartirlo como texto o imagen.",
    ),
    PaginaGuia(
        Icons.Outlined.LocalLibrary, "Diccionario bíblico",
        "Busca personajes, lugares y palabras. Desde un versículo seleccionado, el botón Diccionario te muestra los términos que aparecen en él.",
    ),
    PaginaGuia(
        Icons.Outlined.Search, "Busca cualquier palabra",
        "Escribe palabras o una cita como «Jn 3:16». No importan los acentos. Para una frase exacta, ponla entre comillas.",
    ),
    PaginaGuia(
        Icons.Outlined.BookmarkBorder, "Tus notas, siempre a mano",
        "En «Mis notas» están tus subrayados, notas y favoritos. Otras versiones de la Biblia se agregan en Ajustes → Versiones.",
    ),
)

@Composable
fun GuiaRapida(alCerrar: () -> Unit) {
    var pagina by remember { mutableIntStateOf(0) }
    val p = paginasGuia[pagina]
    AlertDialog(
        onDismissRequest = {},
        icon = {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Icon(p.icono, null, Modifier.padding(14.dp).size(30.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        },
        title = { Text(p.titulo) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(p.texto, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    paginasGuia.indices.forEach { i ->
                        Surface(
                            shape = CircleShape,
                            color = if (i == pagina) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.size(if (i == pagina) 10.dp else 8.dp),
                        ) {}
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (pagina < paginasGuia.lastIndex) pagina++ else alCerrar() }) {
                Text(if (pagina < paginasGuia.lastIndex) "Siguiente" else "Empezar")
            }
        },
        dismissButton = {
            if (pagina < paginasGuia.lastIndex) TextButton(onClick = alCerrar) { Text("Saltar") }
            else Spacer(Modifier.width(1.dp))
        },
    )
}
