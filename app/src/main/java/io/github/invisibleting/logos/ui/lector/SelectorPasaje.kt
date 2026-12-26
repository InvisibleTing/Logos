package io.github.invisibleting.logos.ui.lector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.invisibleting.logos.data.Libro
import io.github.invisibleting.logos.data.Libros
import io.github.invisibleting.logos.ui.theme.Oro
import io.github.invisibleting.logos.ui.theme.SerifTitulos

/** Elegir libro y capítulo: primero el libro (por testamento y grupo), luego el capítulo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectorPasaje(libroActual: Int, alElegir: (Int, Int) -> Unit, alCerrar: () -> Unit) {
    var pestana by remember { mutableIntStateOf(if (libroActual <= 39) 0 else 1) }
    var libro by remember { mutableStateOf<Libro?>(null) }

    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column {
                TopAppBar(
                    title = { Text(libro?.nombre ?: "Elige un libro", fontFamily = SerifTitulos) },
                    navigationIcon = {
                        if (libro != null) IconButton(onClick = { libro = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver a los libros")
                        } else IconButton(onClick = alCerrar) { Icon(Icons.Filled.Close, "Cerrar") }
                    },
                )
                val l = libro
                if (l == null) {
                    TabRow(selectedTabIndex = pestana) {
                        Tab(selected = pestana == 0, onClick = { pestana = 0 }, text = { Text("Antiguo Testamento") })
                        Tab(selected = pestana == 1, onClick = { pestana = 1 }, text = { Text("Nuevo Testamento") })
                    }
                    val libros = Libros.todos.filter { if (pestana == 0) it.antiguo else !it.antiguo }
                    val grupos = libros.groupBy { it.grupo }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(104.dp),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        grupos.forEach { (grupo, lista) ->
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    grupo.uppercase(), color = Oro, letterSpacing = 2.sp,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                                )
                            }
                            items(lista, key = { it.numero }) { b ->
                                Surface(
                                    onClick = { if (b.capitulos == 1) alElegir(b.numero, 1) else libro = b },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (b.numero == libroActual) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.height(62.dp),
                                ) {
                                    Column(
                                        Modifier.padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(b.abrev, fontFamily = SerifTitulos, fontSize = 19.sp)
                                        Text(
                                            b.nombre, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(60.dp),
                        contentPadding = PaddingValues(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items((1..l.capitulos).toList()) { c ->
                            Surface(
                                onClick = { alElegir(l.numero, c) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.height(56.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$c", fontFamily = SerifTitulos, fontSize = 20.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
