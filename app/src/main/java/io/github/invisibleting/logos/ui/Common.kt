@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.invisibleting.logos.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.invisibleting.logos.data.CrashLog
import io.github.invisibleting.logos.data.Found
import io.github.invisibleting.logos.data.ImportJob
import io.github.invisibleting.logos.data.Importer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tarjeta de sección de cristal: radio 20, padding 20 (Quetzal + cristal de Shorekeeper). */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().glass()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(20.dp)
    ) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
        }
        content()
    }
}

/** Encabezado de cada pantalla: nombre en letra caligráfica, una etiqueta y el botón de día/noche. */
@Composable
fun ScreenHeader(title: String, strap: String, state: AppState, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(strap.uppercase(), style = Type.Strap, color = MaterialTheme.colorScheme.secondary)
            Text(title, style = Type.Page, color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
        }
        actions()
        DayNightButton(state)
    }
}

@Composable
fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), style = GroupStyle, color = MaterialTheme.colorScheme.secondary,
        modifier = modifier.padding(top = 20.dp, bottom = 8.dp, start = 4.dp)
    )
}

@Composable
fun EmptyState(title: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) Button(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(action) }
    }
}

fun copyText(context: Context, label: String, text: String, toast: String = "Copiado") {
    val cm = context.getSystemService(ClipboardManager::class.java)
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, toast, Toast.LENGTH_SHORT).show()
}

fun shareText(context: Context, text: String) {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(i, "Compartir").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

/**
 * Botón para importar Biblias: elige el zip de bible-data-es-spa (o un .json),
 * muestra qué versiones trae y las importa en segundo plano.
 */
class ImportFlow(val launch: () -> Unit)

@Composable
fun rememberImportFlow(): ImportFlow {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf<List<Found>?>(null) }
    var scanning by remember { mutableStateOf(false) }
    val chosen = remember { mutableStateListOf<String>() }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scanning = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { Importer.scan(context, uri) }.onFailure { CrashLog.record("Leer archivo", it) }.getOrNull()
            }
            scanning = false
            if (result.isNullOrEmpty()) {
                toast(context, "Ese archivo no trae Biblias en el formato esperado.")
            } else {
                chosen.clear()
                val defaults = result.filter { it.key in Importer.DEFAULTS }.map { it.key }
                chosen.addAll(if (defaults.isNotEmpty()) defaults else result.map { it.key })
                found = result
            }
        }
    }

    if (scanning) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Leyendo archivo…") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        )
    }

    found?.let { list ->
        AlertDialog(
            onDismissRequest = { found = null; Importer.cleanup(context) },
            title = { Text("¿Qué Biblias importar?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Se guardan en el teléfono para leer sin conexión. Cada versión ocupa unos 15 MB.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    list.forEach { f ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                if (f.key in chosen) chosen.remove(f.key) else chosen.add(f.key)
                            }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = f.key in chosen, onCheckedChange = null)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(f.key, fontWeight = FontWeight.Bold)
                                Text(f.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(enabled = chosen.isNotEmpty(), onClick = {
                    val sel = list.filter { it.key in chosen }
                    found = null
                    if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    ImportJob.start(context, sel)
                }) { Text("Importar ${chosen.size}") }
            },
            dismissButton = { TextButton(onClick = { found = null; Importer.cleanup(context) }) { Text("Cancelar") } }
        )
    }

    return remember { ImportFlow { picker.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "*/*")) } }
}

/** Tarjeta con el progreso de la importación (solo aparece mientras importa o si falló). */
@Composable
fun ImportProgressCard() {
    val st by ImportJob.state.collectAsState()
    if (!st.running && st.error == null) return
    SectionCard(title = if (st.running) "Importando" else "No se pudo importar") {
        if (st.running) {
            Text(st.label, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(progress = { st.progress }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Text(
                "${(st.progress * 100).toInt()} % · puedes salir de la app, sigue en segundo plano.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(st.error ?: "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            Text(
                "En Ajustes → Ayuda puedes copiar el informe de errores.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ImportButton(flow: ImportFlow, text: String = "Importar Biblias") {
    Button(onClick = flow.launch, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(Icons.Outlined.FileOpen, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text)
    }
}
