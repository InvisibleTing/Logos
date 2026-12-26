@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package io.github.invisibleting.logos.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.invisibleting.logos.BuildConfig
import io.github.invisibleting.logos.data.Bible
import io.github.invisibleting.logos.data.CrashLog
import io.github.invisibleting.logos.data.Db
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.data.Updater
import io.github.invisibleting.logos.data.VersionInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

@Composable
fun SettingsScreen(state: AppState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val importFlow = rememberImportFlow()
    var dictCount by remember { mutableIntStateOf(0) }
    var deleting by remember { mutableStateOf<VersionInfo?>(null) }
    var intro by remember { mutableStateOf(Prefs.intro) }
    var auto by remember { mutableStateOf(Prefs.autoUpdate) }
    var checking by remember { mutableStateOf(false) }
    var showCredits by remember { mutableStateOf(false) }
    var voiceSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.rev) { dictCount = withContext(Dispatchers.IO) { Bible.dictCount() } }

    val dictPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val n = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                    val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Importado"
                    Db.insertDictionary(Db.db, JSONArray(text), name)
                }.onFailure { CrashLog.record("Importar diccionario", it) }.getOrNull()
            }
            toast(context, if (n == null) "El archivo no es un diccionario JSON válido." else "Se agregaron $n términos.")
            state.rev++
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { state.showSettings = false }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Volver") }
            Text("Ajustes", style = Type.Page, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
            DayNightButton(state)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            GroupTitle("Apariencia")
            SectionCard {
                Text("Modo", fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Sistema", "Día", "Noche").forEachIndexed { i, label ->
                        SegmentedButton(
                            selected = state.themeMode == i,
                            onClick = { state.themeMode = i; Prefs.themeMode = i },
                            shape = SegmentedButtonDefaults.itemShape(i, 3)
                        ) { Text(label) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Tema", fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Palettes.forEach { p ->
                        FilterChip(
                            selected = state.palette == p.id,
                            onClick = { state.palette = p.id; Prefs.palette = p.id },
                            label = { Text(p.name) },
                            leadingIcon = {
                                Box(Modifier.size(16.dp).background(
                                    if (state.themeMode == 1) p.primaryL else p.primaryD, CircleShape))
                            }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Tamaño de letra al leer", fontWeight = FontWeight.Medium)
                Slider(
                    value = state.fontScale, valueRange = 0.8f..1.8f,
                    onValueChange = { state.fontScale = it },
                    onValueChangeFinished = { Prefs.fontScale = state.fontScale }
                )
                SwitchRow("Animación de entrada", "Al abrir desde el ícono. Tócala para saltarla.", intro) {
                    intro = it; Prefs.intro = it
                }
            }

            GroupTitle("Fondo y cristal")
            SectionCard {
                SwitchRow("Fondo con luz", "Cielo azul marino con luz dorada detrás de las pantallas (crema de día).", Live.on) { Live.putOn(it) }
                if (Live.on) {
                    SwitchRow("Destellos y luz en movimiento", "Estrellas que brillan y motas de luz que suben.", Live.move) { Live.putMove(it) }
                    SwitchRow("Moverse al inclinar", "El fondo se desplaza un poco al inclinar el teléfono.", Live.tilt) { Live.putTilt(it) }
                    SwitchRow(
                        "Cristal líquido",
                        if (Live.liquidAvailable) "Las tarjetas difuminan y curvan el fondo, con el canto iluminado." else "Necesita Android 13 o más nuevo.",
                        Live.liquid && Live.liquidAvailable
                    ) { if (Live.liquidAvailable) Live.putLiquid(it) }
                }
            }

            GroupTitle("Lectura en voz alta")
            SectionCard {
                Text("Escucha cualquier capítulo con la voz del teléfono, con temporizador y controles en la notificación.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { voiceSheet = true }, modifier = Modifier.fillMaxWidth()) { Text("Voz, velocidad y temporizador") }
            }

            GroupTitle("Biblias")
            SectionCard {
                ImportProgressCard()
                if (state.versions.isEmpty()) {
                    Text("No hay Biblias importadas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state.versions.forEach { v ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(v.abbr + if (v.abbr == state.version) "  · principal" else "", fontWeight = FontWeight.Bold)
                            Text(v.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (v.abbr != state.version) TextButton(onClick = { state.selectVersion(v.abbr) }) { Text("Usar") }
                        IconButton(onClick = { deleting = v }) { Icon(Icons.Outlined.DeleteOutline, "Borrar ${v.abbr}") }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                }
                Spacer(Modifier.height(12.dp))
                ImportButton(importFlow)
            }

            GroupTitle("Diccionario")
            SectionCard {
                Text("$dictCount términos")
                Text(
                    "Puedes agregar otro diccionario en JSON: una lista de objetos con «termino», «definicion» y, si quieres, «referencias» (por ejemplo «GEN.6.14»).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { dictPicker.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Importar diccionario (.json)")
                }
            }

            GroupTitle("Actualizaciones")
            SectionCard {
                Text("Versión instalada: ${BuildConfig.VERSION_NAME}")
                SwitchRow("Buscar al abrir", "Avisa cuando hay una versión nueva en GitHub.", auto) { auto = it; Prefs.autoUpdate = it }
                OutlinedButton(enabled = !checking, modifier = Modifier.fillMaxWidth(), onClick = {
                    checking = true
                    scope.launch {
                        val r = Updater.latest()
                        checking = false
                        when {
                            r == null -> toast(context, "No se pudo consultar GitHub.")
                            Updater.isNewer(r.version) -> {
                                toast(context, "Hay una versión nueva: ${r.version}. Se ofrecerá al volver a abrir la app.")
                                Prefs.autoUpdate = true; auto = true
                            }
                            else -> toast(context, "Ya tienes la última versión.")
                        }
                    }
                }) { Text(if (checking) "Buscando…" else "Buscar actualización ahora") }
            }

            GroupTitle("Ayuda")
            SectionCard {
                OutlinedButton(onClick = { copyText(context, "Informe Logos", CrashLog.report(), "Informe copiado") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Copiar informe de errores")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { showCredits = true }, modifier = Modifier.fillMaxWidth()) { Text("Créditos y derechos") }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (voiceSheet) androidx.compose.material3.ModalBottomSheet(onDismissRequest = { voiceSheet = false }) { VoiceSettings() }

    deleting?.let { v ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("¿Borrar ${v.abbr}?") },
            text = { Text("Se borra el texto de esta versión del teléfono. Tus subrayados y notas se conservan. Puedes volver a importarla.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch {
                        withContext(Dispatchers.IO) { Bible.deleteVersion(v.abbr) }
                        state.refreshVersions()
                    }
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } }
        )
    }

    if (showCredits) {
        AlertDialog(
            onDismissRequest = { showCredits = false },
            title = { Text("Créditos") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Logos ${BuildConfig.VERSION_NAME} · app libre y gratuita (MIT) de InvisibleTing.")
                    Text("Formato de datos: bible-data-es-spa de mrk214 (MIT).")
                    Text("Diccionario inicial: redactado para Logos.")
                    Text("Cristal líquido: biblioteca backdrop de Kyant0 (Apache 2.0).")
                    Text("Letras: EB Garamond, Pinyon Script y Montserrat (SIL OFL).")
                    Text("Fondo vivo, modo audio y constelaciones: traídos de Shorekeeper.")
                    Text("Derechos de cada versión:", fontWeight = FontWeight.Bold)
                    state.versions.forEach { Text("${it.abbr}: ${it.copyright.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = { TextButton(onClick = { showCredits = false }) { Text("Cerrar") } }
        )
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
