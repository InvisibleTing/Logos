package io.github.invisibleting.logos.ui.diccionario

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.invisibleting.logos.LogosApp
import io.github.invisibleting.logos.data.Libros
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.data.Termino
import io.github.invisibleting.logos.ui.Nav
import io.github.invisibleting.logos.ui.theme.Oro
import io.github.invisibleting.logos.ui.theme.SerifLectura
import io.github.invisibleting.logos.ui.theme.SerifTitulos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object Memoria {
    var consulta by mutableStateOf("")
    var categoria by mutableStateOf<String?>(null)
}

@Composable
fun DiccionarioPantalla() {
    val consulta = Memoria.consulta
    val categoria = Memoria.categoria
    val categorias by produceState(emptyList<String>()) {
        value = withContext(Dispatchers.Default) { LogosApp.diccionario.categorias() }
    }
    val lista by produceState<List<Termino>?>(null, consulta, categoria) {
        value = withContext(Dispatchers.Default) { LogosApp.diccionario.buscar(consulta, categoria) }
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Text(
            "Diccionario bíblico", fontFamily = SerifTitulos, fontSize = 30.sp, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp),
        )
        OutlinedTextField(
            value = consulta,
            onValueChange = { Memoria.consulta = it },
            placeholder = { Text("Personaje, lugar o palabra") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = {
                if (consulta.isNotEmpty()) IconButton(onClick = { Memoria.consulta = "" }) { Icon(Icons.Filled.Clear, "Borrar") }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(selected = categoria == null, onClick = { Memoria.categoria = null }, label = { Text("Todo") })
            categorias.forEach { c ->
                FilterChip(
                    selected = categoria == c,
                    onClick = { Memoria.categoria = if (categoria == c) null else c },
                    label = { Text(c) },
                )
            }
        }
        val l = lista
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp, top = 6.dp), modifier = Modifier.fillMaxSize()) {
            if (l != null) {
                item {
                    Text(
                        "${l.size} término${if (l.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelLarge, color = Oro,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                }
                items(l, key = { it.termino + it.importado }) { t ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { Nav.termino = t }
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Row {
                            Text(t.termino, fontFamily = SerifTitulos, fontSize = 20.sp, modifier = Modifier.weight(1f))
                            if (t.categoria.isNotBlank()) Text(
                                t.categoria, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(t.definicion, maxLines = 2, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalleTermino(t: Termino) {
    val version = Prefs.version
    val citas by produceState(emptyList<Pair<String, String>>(), t, version) {
        value = withContext(Dispatchers.IO) {
            t.referencias.mapNotNull { r ->
                Libros.leerReferencia(r)?.let { ref -> ref.texto to LogosApp.biblia.texto(version, ref) }
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(t.categoria.ifBlank { "Diccionario" }) },
            navigationIcon = { IconButton(onClick = { Nav.termino = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Text(t.termino, fontFamily = SerifTitulos, fontSize = 38.sp, color = MaterialTheme.colorScheme.primary)
            if (t.alias.isNotEmpty()) Text(
                "También: " + t.alias.joinToString(", "),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Text(t.definicion, fontFamily = SerifLectura, fontSize = 18.sp, lineHeight = 28.sp)
            if (t.referencias.isNotEmpty()) {
                Spacer(Modifier.height(22.dp))
                Text("PASAJES", color = Oro, letterSpacing = 2.sp, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                citas.forEach { (ref, texto) ->
                    Card(
                        onClick = { Libros.leerReferencia(ref)?.let { Nav.irA(it) } },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(ref, fontFamily = SerifTitulos, fontSize = 17.sp, color = MaterialTheme.colorScheme.primary)
                            if (texto.isNotBlank()) Text(texto, fontFamily = SerifLectura, fontSize = 15.sp, lineHeight = 22.sp, maxLines = 6)
                        }
                    }
                }
                // referencias que no se pudieron leer como cita: se muestran tal cual
                t.referencias.filter { Libros.leerReferencia(it) == null }.forEach {
                    AssistChip(onClick = {}, label = { Text(it) })
                }
            }
            if (t.importado) {
                Spacer(Modifier.height(16.dp))
                Text("Término importado por ti.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
