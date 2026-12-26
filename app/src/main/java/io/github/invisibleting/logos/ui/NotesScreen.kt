@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.invisibleting.logos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.invisibleting.logos.data.Bible
import io.github.invisibleting.logos.data.Mark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class MarkRow(val mark: Mark, val ref: String, val text: String)

@Composable
fun NotesScreen(state: AppState) {
    val scope = rememberCoroutineScope()
    var filter by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<List<MarkRow>>(emptyList()) }
    var toDelete by remember { mutableStateOf<MarkRow?>(null) }

    LaunchedEffect(state.rev, state.version) {
        rows = withContext(Dispatchers.IO) {
            val names = if (state.version.isBlank()) emptyMap() else Bible.books(state.version).associate { it.usfm to it.name }
            Bible.allMarks().map { m ->
                val name = names[m.book] ?: Bible.NAMES[m.book] ?: m.book
                val text = if (state.version.isBlank()) "" else Bible.verseText(state.version, m.book, m.chapter, m.verse) ?: ""
                MarkRow(m, "$name ${m.chapter}:${m.verse}", text)
            }
        }
    }

    val shown = when (filter) {
        1 -> rows.filter { it.mark.color > 0 }
        2 -> rows.filter { it.mark.note.isNotBlank() }
        else -> rows
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text("Subrayados y notas", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp))
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Todo", "Subrayados", "Notas").forEachIndexed { i, label ->
                FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(label) })
            }
        }
        if (shown.isEmpty()) {
            EmptyState("Nada todavía", "Toca un versículo en Leer para subrayarlo con color o escribir una nota.")
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(shown, key = { "${it.mark.book}.${it.mark.chapter}.${it.mark.verse}" }) { r ->
                SectionCard(onClick = { state.openReader(r.mark.book, r.mark.chapter, r.mark.verse) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (r.mark.color in 1..HighlightColors.size) {
                            Box(Modifier.size(14.dp).background(HighlightColors[r.mark.color - 1], CircleShape))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(r.ref, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = { toDelete = r }) { Icon(Icons.Outlined.DeleteOutline, "Borrar") }
                    }
                    if (r.text.isNotBlank()) Text(r.text.replace('\n', ' '), fontFamily = Serif, maxLines = 3,
                        overflow = TextOverflow.Ellipsis)
                    if (r.mark.note.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("✎ ${r.mark.note}", fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }

    toDelete?.let { r ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("¿Borrar ${r.ref}?") },
            text = { Text("Se quitan el subrayado y la nota de este versículo.") },
            confirmButton = {
                TextButton(onClick = {
                    toDelete = null
                    scope.launch { withContext(Dispatchers.IO) { Bible.deleteMark(r.mark) }; state.rev++ }
                }) { Text("Borrar") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } }
        )
    }
}
