package io.github.invisibleting.logos.ui.buscar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.invisibleting.logos.LogosApp
import io.github.invisibleting.logos.data.Libros
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.data.Resultado
import io.github.invisibleting.logos.data.plano
import io.github.invisibleting.logos.ui.Nav
import io.github.invisibleting.logos.ui.theme.Oro
import io.github.invisibleting.logos.ui.theme.SerifLectura
import io.github.invisibleting.logos.ui.theme.SerifTitulos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Lo último buscado se conserva al cambiar de pestaña. */
private object Memoria {
    var consulta by mutableStateOf("")
    var filtro by mutableIntStateOf(0)
}

@Composable
fun Buscar() {
    val foco = LocalFocusManager.current
    val version = Prefs.version
    var resultados by remember { mutableStateOf<List<Resultado>?>(null) }
    var buscando by remember { mutableStateOf(false) }
    val consulta = Memoria.consulta
    val filtro = Memoria.filtro
    val cita = remember(consulta) { Libros.leerReferencia(consulta) }

    LaunchedEffect(consulta, filtro, version) {
        if (consulta.trim().length < 3) { resultados = null; return@LaunchedEffect }
        delay(350) // espera a que termine de escribir
        buscando = true
        resultados = withContext(Dispatchers.IO) { LogosApp.biblia.buscar(version, consulta, filtro) }
        buscando = false
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Text(
            "Buscar", fontFamily = SerifTitulos, fontSize = 30.sp, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp),
        )
        OutlinedTextField(
            value = consulta,
            onValueChange = { Memoria.consulta = it },
            placeholder = { Text("Palabras o una cita: Jn 3:16") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            trailingIcon = {
                if (consulta.isNotEmpty()) IconButton(onClick = { Memoria.consulta = "" }) { Icon(Icons.Filled.Clear, "Borrar") }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { foco.clearFocus() }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Toda la Biblia", "Antiguo T.", "Nuevo T.").forEachIndexed { i, t ->
                FilterChip(selected = filtro == i, onClick = { Memoria.filtro = i }, label = { Text(t) })
            }
        }
        if (buscando) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
        else Spacer(Modifier.height(10.dp))

        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
            if (cita != null) item {
                Card(
                    onClick = { Nav.irA(cita) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Outlined.MenuBook, null)
                        Spacer(Modifier.width(12.dp))
                        Text("Ir a ${cita.texto}", fontFamily = SerifTitulos, fontSize = 20.sp)
                    }
                }
            }
            val r = resultados
            when {
                r == null && cita == null -> item {
                    Consejos()
                }
                r != null && r.isEmpty() && !buscando && cita == null -> item {
                    Text(
                        "No encontré «$consulta» en ${LogosApp.biblia.nombreVersion(version)}.",
                        modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                r != null && r.isNotEmpty() -> {
                    item {
                        Text(
                            if (r.size >= 1000) "Más de 1000 versículos (se muestran los primeros 1000)"
                            else "${r.size} versículo${if (r.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelLarge, color = Oro,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                    }
                    items(r, key = { "${it.libro}-${it.capitulo}-${it.versiculo}" }) { res ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { Nav.irA(res.referencia) }
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Text(res.referencia.texto, fontFamily = SerifTitulos, fontSize = 17.sp, color = MaterialTheme.colorScheme.primary)
                            Text(resaltar(res.texto, consulta), fontFamily = SerifLectura, fontSize = 15.sp, lineHeight = 22.sp)
                        }
                        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Consejos() {
    Box(Modifier.fillMaxWidth().padding(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Consejos", fontFamily = SerifTitulos, fontSize = 20.sp)
            Text("• No importan los acentos ni las mayúsculas: «jesus» encuentra «Jesús».", style = MaterialTheme.typography.bodyMedium)
            Text("• Varias palabras: aparecen todas en el mismo versículo.", style = MaterialTheme.typography.bodyMedium)
            Text("• Entre comillas busca la frase exacta: \"el Señor es mi pastor\".", style = MaterialTheme.typography.bodyMedium)
            Text("• Escribe una cita (Sal 23, Ro 8:28) para ir directo.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Pone en negrita las palabras buscadas, sin importar acentos. */
@Composable
private fun resaltar(texto: String, consulta: String): AnnotatedString {
    val p = plano(texto)
    val q = consulta.trim()
    val terminos = if (q.length > 2 && q.startsWith('"') && q.endsWith('"')) listOf(plano(q.trim('"')))
    else plano(q).split(Regex("\\s+")).filter { it.length >= 2 }
    // Si quitar los acentos cambió el largo del texto, no se pueden alinear las posiciones.
    if (p.length != texto.length || terminos.isEmpty()) return AnnotatedString(texto)
    val marcas = BooleanArray(texto.length)
    terminos.forEach { t ->
        var i = p.indexOf(t)
        while (i >= 0) {
            for (k in i until (i + t.length).coerceAtMost(texto.length)) marcas[k] = true
            i = p.indexOf(t, i + t.length)
        }
    }
    val color = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        var i = 0
        while (i < texto.length) {
            val en = marcas[i]
            var j = i
            while (j < texto.length && marcas[j] == en) j++
            if (en) withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = color)) { append(texto.substring(i, j)) }
            else append(texto.substring(i, j))
            i = j
        }
    }
}
