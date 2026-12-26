@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.invisibleting.logos.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.invisibleting.logos.R
import io.github.invisibleting.logos.data.Bible
import io.github.invisibleting.logos.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppHeader(state: AppState) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painterResource(R.drawable.marca_logos), contentDescription = null,
            modifier = Modifier.size(width = 72.dp, height = 50.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Logos", style = Type.Page, color = MaterialTheme.colorScheme.onBackground)
            Text("BIBLIA Y DICCIONARIO", style = Type.Strap, color = MaterialTheme.colorScheme.secondary)
        }
        DayNightButton(state)
        IconButton(onClick = { state.showSettings = true }) { Icon(Icons.Outlined.Settings, "Ajustes") }
    }
}

fun androidx.compose.ui.graphics.Color.luminanceIsDark(): Boolean =
    (0.299f * red + 0.587f * green + 0.114f * blue) < 0.5f

@Composable
fun HomeScreen(state: AppState) {
    val context = LocalContext.current
    val importFlow = rememberImportFlow()
    var daily by remember { mutableStateOf<Pair<String, String>?>(null) }
    var lastName by remember { mutableStateOf("") }
    val (dBook, dCh, dV) = remember { Bible.dailyRef() }

    LaunchedEffect(state.version, state.rev) {
        if (state.version.isBlank()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val text = Bible.verseText(state.version, dBook, dCh, dV)
            val ref = "${Bible.bookName(state.version, dBook)} $dCh:$dV"
            daily = text?.let { ref to it }
            lastName = Bible.bookName(state.version, state.book)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader(state)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Spacer(Modifier.height(4.dp))
            ImportProgressCard()
            if (state.versions.isEmpty()) {
                SectionCard(title = "Bienvenido") {
                    Text(
                        "Para empezar, importa tus Biblias. Elige el archivo bible-data-es-spa (.zip) que descargaste " +
                            "o un archivo .json de una versión. Se guardan en el teléfono y después todo funciona sin internet.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(16.dp))
                    ImportButton(importFlow)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "El diccionario bíblico ya viene incluido.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SectionCard(title = "Diccionario", onClick = { state.tab = 3 }) {
                    Text("Consulta términos bíblicos aunque todavía no hayas importado una Biblia.",
                        style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                SectionCard(title = "Versículo del día") {
                    val d = daily
                    if (d == null) {
                        Text("Cargando…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(
                            "“${d.second.replace('\n', ' ')}”",
                            fontFamily = Serif, fontStyle = FontStyle.Italic,
                            fontSize = (19 * state.fontScale).sp, lineHeight = (28 * state.fontScale).sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "${d.first} · ${state.version}", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary, textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { state.openReader(dBook, dCh, dV) }) { Text("Leer capítulo") }
                            IconButton(onClick = { state.listen(dBook, dCh, dV) }) {
                                Icon(painterResource(R.drawable.ic_n_headphones), "Escuchar")
                            }
                            IconButton(onClick = { copyText(context, "Versículo", "“${d.second}” ${d.first} (${state.version})") }) {
                                Icon(Icons.Outlined.ContentCopy, "Copiar")
                            }
                            IconButton(onClick = { shareText(context, "“${d.second}”\n${d.first} (${state.version})") }) {
                                Icon(Icons.Outlined.Share, "Compartir")
                            }
                        }
                    }
                }
                SectionCard(title = "Continuar") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(12.dp))
                        Text("${lastName.ifBlank { Bible.NAMES[state.book] ?: state.book }} ${state.chapter}",
                            style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.weight(1f))
                        Text(state.version, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { state.openReader(state.book, state.chapter) }) { Text("Leer") }
                        OutlinedButton(onClick = { state.listen() }) {
                            Icon(painterResource(R.drawable.ic_n_headphones), null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Escuchar")
                        }
                    }
                }
                SectionCard(title = "Explorar la Biblia") {
                    Text("ANTIGUO TESTAMENTO", style = GroupStyle, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(8.dp))
                    GroupChips(state, Bible.GROUP.filterKeys { it !in Bible.NT }.values.distinct())
                    Spacer(Modifier.height(14.dp))
                    Text("NUEVO TESTAMENTO", style = GroupStyle, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(8.dp))
                    GroupChips(state, Bible.GROUP.filterKeys { it in Bible.NT }.values.distinct())
                }
                OutlinedButton(onClick = importFlow.launch, modifier = Modifier.fillMaxWidth()) {
                    Text("Importar más versiones")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Grupos de libros (Pentateuco, Históricos…): abren el selector en ese grupo. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun GroupChips(state: AppState, groups: List<String>) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        groups.forEach { g ->
            val n = Bible.GROUP.count { it.value == g }
            androidx.compose.material3.AssistChip(
                onClick = { state.pickerGroup = g; state.tab = 1 },
                label = { Text("$g · $n") }
            )
        }
    }
}
