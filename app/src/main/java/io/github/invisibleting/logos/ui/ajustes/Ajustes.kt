package io.github.invisibleting.logos.ui.ajustes

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.invisibleting.logos.BuildConfig
import io.github.invisibleting.logos.LogosApp
import io.github.invisibleting.logos.data.Actualizador
import io.github.invisibleting.logos.data.Diccionario
import io.github.invisibleting.logos.data.Errores
import io.github.invisibleting.logos.data.Importador
import io.github.invisibleting.logos.data.Lanzamiento
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.data.Version
import io.github.invisibleting.logos.data.VersiculoImportado
import io.github.invisibleting.logos.ui.comun.MarcaLogos
import io.github.invisibleting.logos.ui.theme.Oro
import io.github.invisibleting.logos.ui.theme.Paletas
import io.github.invisibleting.logos.ui.theme.SerifLectura
import io.github.invisibleting.logos.ui.theme.SerifTitulos
import io.github.invisibleting.logos.util.Compartir
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Una versión ya leída del archivo, esperando nombre antes de guardarse. */
private class Pendiente(val versiculos: List<VersiculoImportado>, val sugerido: String, val codigoSugerido: String? = null)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Ajustes(
    alCerrar: () -> Unit,
    verGuia: () -> Unit,
    verActualizacion: (Lanzamiento) -> Unit,
    verNovedades: (Lanzamiento) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var versiones by remember { mutableStateOf(emptyList<Version>()) }
    var conteos by remember { mutableStateOf(emptyMap<String, Int>()) }
    var recarga by remember { mutableIntStateOf(0) }
    var trabajando by remember { mutableStateOf<String?>(null) }
    var progreso by remember { mutableStateOf<Float?>(null) }
    var pendiente by remember { mutableStateOf<Pendiente?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var borrar by remember { mutableStateOf<Version?>(null) }
    var buscando by remember { mutableStateOf(false) }

    LaunchedEffect(recarga) {
        withContext(Dispatchers.IO) {
            val vs = LogosApp.biblia.versiones()
            versiones = vs
            conteos = vs.associate { it.codigo to LogosApp.biblia.cuentaVersiculos(it.codigo) }
        }
    }

    fun nombreArchivo(uri: Uri): String =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }?.substringBeforeLast('.') ?: "Versión importada"

    val elegirBiblia = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        trabajando = "Leyendo el archivo…"
        progreso = null
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)!!.use { Importador.leer(it) }
                }
            }.onSuccess { pendiente = Pendiente(it.versiculos, it.nombre ?: nombreArchivo(uri), it.codigo) }
                .onFailure { aviso = "No se pudo importar: ${it.message ?: "archivo no válido"}" }
            trabajando = null
        }
    }

    val elegirDiccionario = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        trabajando = "Importando diccionario…"
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val texto = context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                    val terminos = Diccionario.leer(texto)
                    if (terminos.isEmpty()) error("el archivo no tiene términos con «t» y «d»")
                    LogosApp.usuario.guardarTerminos(terminos)
                    LogosApp.diccionario.recargar()
                    terminos.size
                }
            }.onSuccess { aviso = "Se importaron $it términos al diccionario." }
                .onFailure { aviso = "No se pudo importar: ${it.message ?: "archivo no válido"}" }
            trabajando = null
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text("Ajustes") },
                navigationIcon = { IconButton(onClick = alCerrar) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {

                Seccion("Apariencia")
                Etiqueta("Tema")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                    listOf("Sistema", "Claro", "Oscuro").forEachIndexed { i, t ->
                        SegmentedButton(
                            selected = Prefs.tema == i,
                            onClick = { Prefs.tema = i },
                            shape = SegmentedButtonDefaults.itemShape(i, 3),
                        ) { Text(t) }
                    }
                }
                Etiqueta("Paleta")
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Paletas.forEachIndexed { i, p ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { Prefs.paleta = i }) {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .background(p.muestra, CircleShape)
                                    .border(2.dp, if (Prefs.paleta == i) Oro else Color.Transparent, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { if (Prefs.paleta == i) Icon(Icons.Filled.Check, null, tint = Color.White) }
                            Text(p.nombre, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Etiqueta("Tamaño de letra: ${Prefs.tamLetra.toInt()}")
                Slider(
                    value = Prefs.tamLetra, onValueChange = { Prefs.tamLetra = it }, valueRange = 14f..32f,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Text(
                    "En el principio era el Verbo, y el Verbo era con Dios, y el Verbo era Dios.",
                    fontFamily = if (Prefs.letraSerif) SerifLectura else FontFamily.Default,
                    fontSize = Prefs.tamLetra.sp, lineHeight = (Prefs.tamLetra * Prefs.interlineado).sp,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Interruptor("Letra serif para leer", "Lora, más cómoda para textos largos", Prefs.letraSerif) { Prefs.letraSerif = it }
                Interruptor("Animación de entrada", "Al abrir Logos desde el ícono", Prefs.intro) { Prefs.intro = it }

                Seccion("Versiones de la Biblia")
                versiones.forEach { v ->
                    ListItem(
                        headlineContent = { Text("${v.codigo} · ${v.nombre}") },
                        supportingContent = {
                            Text(
                                (if (v.incluida) "Incluida · ${v.licencia}" else "Importada") +
                                    " · ${conteos[v.codigo] ?: 0} versículos" +
                                    (if (v.credito.isNotBlank()) "\n${v.credito}" else "")
                            )
                        },
                        leadingContent = {
                            if (Prefs.version == v.codigo) Icon(Icons.Filled.Check, "En uso", tint = MaterialTheme.colorScheme.primary)
                            else Spacer(Modifier.width(24.dp))
                        },
                        trailingContent = {
                            if (!v.incluida) IconButton(onClick = { borrar = v }) { Icon(Icons.Outlined.DeleteOutline, "Borrar") }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { Prefs.version = v.codigo },
                    )
                }
                FilledTonalButton(
                    onClick = { elegirBiblia.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Outlined.FileOpen, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Importar versión (JSON)")
                }
                Nota(
                    "Puedes cargar otra versión desde un archivo JSON que tengas derecho a usar. " +
                        "Se guarda solo en tu teléfono. La RVR1960, LBLA y NVI requieren permiso de sus editoriales: para verlas, selecciona un versículo y toca «RVR1960+»."
                )

                Seccion("Diccionario")
                FilledTonalButton(
                    onClick = { elegirDiccionario.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Outlined.FileOpen, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Importar términos (JSON)")
                }
                Nota("Formato: [{\"t\": \"Término\", \"c\": \"Categoría\", \"d\": \"Definición\", \"r\": [\"Jn 3:16\"]}]")
                if (Prefs.opcionesAvanzadas) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    LogosApp.usuario.borrarTerminosImportados()
                                    LogosApp.diccionario.recargar()
                                }
                                aviso = "Se borraron los términos importados."
                            }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) { Text("Borrar términos importados") }
                }

                Seccion("Actualizaciones")
                Interruptor("Buscar al abrir", "Avisa cuando hay una versión nueva en GitHub", Prefs.buscarActualizaciones) {
                    Prefs.buscarActualizaciones = it
                }
                Row(Modifier.padding(horizontal = 12.dp)) {
                    TextButton(
                        enabled = !buscando,
                        onClick = {
                            buscando = true
                            scope.launch {
                                runCatching { Actualizador.ultimo() }
                                    .onSuccess {
                                        if (Actualizador.esMasNueva(it.version)) verActualizacion(it)
                                        else aviso = "Ya tienes la versión más reciente (${BuildConfig.VERSION_NAME})."
                                    }
                                    .onFailure { aviso = "No se pudo consultar GitHub. Revisa tu conexión." }
                                buscando = false
                            }
                        },
                    ) { Text(if (buscando) "Buscando…" else "Buscar ahora") }
                    TextButton(onClick = {
                        scope.launch {
                            val l = Actualizador.deVersion(BuildConfig.VERSION_NAME)
                            if (l != null) verNovedades(l) else aviso = "No se encontraron las novedades de esta versión."
                        }
                    }) { Text("Novedades de esta versión") }
                }

                Seccion("Ayuda")
                ListItem(
                    headlineContent = { Text("Ver la guía rápida") },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { alCerrar(); verGuia() },
                )
                ListItem(
                    headlineContent = { Text("Copiar informe de errores") },
                    supportingContent = {
                        Text(if (Errores.hayError()) "Hay un cierre inesperado guardado" else "Datos técnicos para reportar un problema")
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { Compartir.copiar(context, Errores.informe(), "Informe copiado") },
                )
                Interruptor("Opciones avanzadas", "Interlineado y herramientas extra", Prefs.opcionesAvanzadas) {
                    Prefs.opcionesAvanzadas = it
                }
                if (Prefs.opcionesAvanzadas) {
                    Etiqueta("Interlineado: ${"%.2f".format(Prefs.interlineado)}")
                    Slider(
                        value = Prefs.interlineado, onValueChange = { Prefs.interlineado = it }, valueRange = 1.2f..2.1f,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    if (Errores.hayError()) TextButton(
                        onClick = { Errores.borrar(); aviso = "Registro de errores borrado." },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    ) { Text("Borrar registro de errores") }
                }

                Seccion("Acerca de")
                Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MarcaLogos(Modifier.size(width = 64.dp, height = 44.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Logos ${BuildConfig.VERSION_NAME}", fontFamily = SerifTitulos, fontSize = 22.sp)
                        Text("Biblia y diccionario bíblico sin internet", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Nota(
                    "Gratis y de código abierto (licencia MIT). Cada Biblia conserva su propia licencia, indicada arriba en «Versiones de la Biblia». " +
                        "Diccionario escrito para Logos. Fuentes Crimson Pro y Lora (licencia OFL)."
                )
                TextButton(
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/InvisibleTing/Logos"))) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) { Text("Código en GitHub") }
            }
        }
    }

    trabajando?.let { msg ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(msg) },
            text = {
                val p = progreso
                if (p == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {},
        )
    }

    pendiente?.let { pen ->
        var nombre by remember(pen) { mutableStateOf(pen.sugerido) }
        var codigo by remember(pen) {
            mutableStateOf(
                (pen.codigoSugerido ?: pen.sugerido).uppercase().filter { it.isLetterOrDigit() }
                    .take(if (pen.codigoSugerido != null) 10 else 8).ifBlank { "MIA" }
            )
        }
        val repetido = versiones.any { it.incluida && it.codigo == codigo }
        AlertDialog(
            onDismissRequest = { pendiente = null },
            title = { Text("Importar versión") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Se encontraron ${pen.versiculos.size} versículos.")
                    OutlinedTextField(value = nombre, onValueChange = { nombre = it }, label = { Text("Nombre") }, singleLine = true)
                    OutlinedTextField(
                        value = codigo,
                        onValueChange = { codigo = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(10) },
                        label = { Text("Abreviatura (ej. RVR1960)") },
                        singleLine = true,
                        isError = repetido,
                        supportingText = { if (repetido) Text("Esa abreviatura ya la usa una versión incluida") },
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = codigo.isNotBlank() && nombre.isNotBlank() && !repetido, onClick = {
                    val p = pen
                    pendiente = null
                    trabajando = "Guardando ${codigo}…"
                    progreso = 0f
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                LogosApp.usuario.guardarVersion(codigo, nombre.trim(), p.versiculos) { progreso = it }
                            }
                        }.onSuccess {
                            Prefs.version = codigo
                            aviso = "Listo: $codigo ya está disponible en el lector."
                        }.onFailure { aviso = "No se pudo guardar: ${it.message}" }
                        trabajando = null
                        progreso = null
                        recarga++
                    }
                }) { Text("Importar") }
            },
            dismissButton = { TextButton(onClick = { pendiente = null }) { Text("Cancelar") } },
        )
    }

    borrar?.let { v ->
        AlertDialog(
            onDismissRequest = { borrar = null },
            title = { Text("¿Borrar ${v.codigo}?") },
            text = { Text("Se quitará «${v.nombre}» de este teléfono. Tus subrayados y notas se conservan.") },
            confirmButton = {
                TextButton(onClick = {
                    borrar = null
                    scope.launch {
                        withContext(Dispatchers.IO) { LogosApp.usuario.borrarVersion(v.codigo) }
                        if (Prefs.version == v.codigo) Prefs.version = Prefs.VERSION_BASE
                        recarga++
                    }
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { borrar = null }) { Text("Cancelar") } },
        )
    }

    aviso?.let { a ->
        AlertDialog(
            onDismissRequest = { aviso = null },
            text = { Text(a) },
            confirmButton = { TextButton(onClick = { aviso = null }) { Text("Entendido") } },
        )
    }
}

@Composable
private fun Seccion(titulo: String) {
    Column {
        Spacer(Modifier.height(18.dp))
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Text(
            titulo.uppercase(), color = Oro, letterSpacing = 2.sp,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp),
        )
    }
}

@Composable
private fun Etiqueta(texto: String) {
    Text(texto, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 6.dp))
}

@Composable
private fun Nota(texto: String) {
    Text(
        texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
    )
}

@Composable
private fun Interruptor(titulo: String, sub: String, valor: Boolean, cambiar: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(titulo) },
        supportingContent = { Text(sub) },
        trailingContent = { Switch(checked = valor, onCheckedChange = cambiar) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { cambiar(!valor) },
    )
}

@Suppress("unused")
private val formaBoton = RoundedCornerShape(16.dp)
