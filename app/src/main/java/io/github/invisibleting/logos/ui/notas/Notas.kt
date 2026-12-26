package io.github.invisibleting.logos.ui.notas

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.invisibleting.logos.LogosApp
import io.github.invisibleting.logos.data.Marca
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.ui.Nav
import io.github.invisibleting.logos.ui.theme.SerifLectura
import io.github.invisibleting.logos.ui.theme.SerifTitulos
import io.github.invisibleting.logos.ui.theme.colorSubrayado
import io.github.invisibleting.logos.ui.theme.temaOscuro
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

private data class Fila(val marca: Marca, val texto: String)

@Composable
fun Notas() {
    var pestana by rememberSaveable { mutableIntStateOf(0) }
    val cambios by LogosApp.usuario.cambios.collectAsState()
    val version = Prefs.version
    val filas by produceState<List<Fila>?>(null, pestana, cambios, version) {
        value = withContext(Dispatchers.IO) {
            LogosApp.usuario.listarMarcas(pestana).map { m ->
                Fila(m, LogosApp.biblia.texto(version, m.referencia))
            }
        }
    }
    val oscuro = temaOscuro()

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Text(
            "Mis notas", fontFamily = SerifTitulos, fontSize = 30.sp, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 6.dp),
        )
        TabRow(selectedTabIndex = pestana, containerColor = MaterialTheme.colorScheme.background) {
            listOf("Subrayados", "Notas", "Favoritos").forEachIndexed { i, t ->
                Tab(selected = pestana == i, onClick = { pestana = i }, text = { Text(t) })
            }
        }
        val f = filas
        if (f != null && f.isEmpty()) {
            Text(
                when (pestana) {
                    0 -> "Aún no subrayas nada. En la Biblia, toca un versículo y elige un color."
                    1 -> "Aún no tienes notas. Toca un versículo y elige «Nota»."
                    else -> "Aún no tienes favoritos. Toca un versículo y elige «Favorito»."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), modifier = Modifier.fillMaxSize()) {
            items(f ?: emptyList(), key = { "${it.marca.libro}-${it.marca.capitulo}-${it.marca.versiculo}" }) { fila ->
                val m = fila.marca
                Card(
                    onClick = { Nav.irA(m.referencia) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                ) {
                    Column(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 14.dp, end = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (m.color > 0) {
                                Surface(shape = CircleShape, color = colorSubrayado(m.color, oscuro).copy(alpha = 1f), modifier = Modifier.size(12.dp)) {}
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(m.referencia.texto, fontFamily = SerifTitulos, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            Text(
                                DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(m.fecha)),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            IconButton(onClick = { LogosApp.usuario.borrarMarca(m, pestana) }) {
                                Icon(Icons.Outlined.DeleteOutline, "Quitar")
                            }
                        }
                        Text(fila.texto, fontFamily = SerifLectura, fontSize = 15.sp, lineHeight = 22.sp, maxLines = 5, modifier = Modifier.padding(end = 12.dp))
                        if (m.nota.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.padding(end = 12.dp),
                            ) {
                                Text(
                                    m.nota, fontStyle = FontStyle.Italic,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
