@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package io.github.invisibleting.logos.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.invisibleting.logos.data.Bible
import io.github.invisibleting.logos.data.DictEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun DictionaryScreen(state: AppState) {
    var entries by remember { mutableStateOf<List<DictEntry>>(emptyList()) }
    var open by remember { mutableLongStateOf(-1L) }
    var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(state.dictQuery, state.rev) {
        delay(150)
        entries = withContext(Dispatchers.IO) { Bible.dictSearch(state.dictQuery) }
        val q = io.github.invisibleting.logos.data.Db.norm(state.dictQuery.trim())
        open = entries.firstOrNull { io.github.invisibleting.logos.data.Db.norm(it.term) == q && q.isNotEmpty() }?.id ?: open
    }
    LaunchedEffect(state.version) {
        names = withContext(Dispatchers.IO) {
            if (state.version.isBlank()) emptyMap() else Bible.books(state.version).associate { it.usfm to it.name }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text("Diccionario bíblico", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp))
        OutlinedTextField(
            value = state.dictQuery,
            onValueChange = { state.dictQuery = it },
            placeholder = { Text("Buscar un término (arca, pacto, Sion…)") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = { if (state.dictQuery.isNotEmpty()) IconButton(onClick = { state.dictQuery = "" }) { Icon(Icons.Outlined.Close, "Borrar") } },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        Text(
            "${entries.size} términos", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(entries, key = { it.id }) { e ->
                val expanded = open == e.id
                SectionCard(
                    modifier = Modifier.animateContentSize(),
                    onClick = { open = if (expanded) -1L else e.id }
                ) {
                    Text(e.term, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        e.definition, style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis
                    )
                    if (expanded && e.refs.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            e.refs.forEach { r ->
                                val p = Bible.parseRef(r)
                                if (p == null) Text(r, style = MaterialTheme.typography.bodySmall)
                                else AssistChip(
                                    onClick = { if (state.versions.isNotEmpty()) state.openReader(p.first, p.second, p.third) },
                                    label = {
                                        val bn = names[p.first] ?: Bible.NAMES[p.first] ?: p.first
                                        Text(if (p.third > 0) "$bn ${p.second}:${p.third}" else "$bn ${p.second}")
                                    }
                                )
                            }
                        }
                    }
                    if (expanded && e.source.isNotBlank() && e.source != "Logos") {
                        Spacer(Modifier.height(6.dp))
                        Text("Fuente: ${e.source}", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
