package io.github.invisibleting.logos.ui.lector

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FormatColorReset
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.invisibleting.logos.LogosApp
import io.github.invisibleting.logos.data.EnLinea
import io.github.invisibleting.logos.data.Libros
import io.github.invisibleting.logos.data.Marca
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.data.Referencia
import io.github.invisibleting.logos.data.Termino
import io.github.invisibleting.logos.data.Version
import io.github.invisibleting.logos.data.Versiculo
import io.github.invisibleting.logos.ui.Nav
import io.github.invisibleting.logos.ui.theme.Oro
import io.github.invisibleting.logos.ui.theme.SerifLectura
import io.github.invisibleting.logos.ui.theme.SerifTitulos
import io.github.invisibleting.logos.ui.theme.colorSubrayado
import io.github.invisibleting.logos.ui.theme.temaOscuro
import io.github.invisibleting.logos.util.Compartir
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Lector() {
    val context = LocalContext.current
    val libroN = Prefs.libro
    val cap = Prefs.capitulo
    val version = Prefs.version
    val libro = Libros.porNumero(libroN) ?: Libros.todos[42]
    val cambios by LogosApp.usuario.cambios.collectAsState()

    val versiculos by produceState<List<Versiculo>?>(null, version, libroN, cap) {
        value = null
        value = withContext(Dispatchers.IO) { LogosApp.biblia.capitulo(version, libroN, cap) }
    }
    val marcas by produceState(emptyMap<Int, Marca>(), libroN, cap, cambios) {
        value = withContext(Dispatchers.IO) { LogosApp.usuario.marcasDe(libroN, cap) }
    }
    val segunda = Prefs.comparar.takeIf { it.isNotEmpty() && it != version }
    val segundos by produceState<Map<Int, String>?>(null, segunda, libroN, cap) {
        value = null
        value = segunda?.let { s ->
            withContext(Dispatchers.IO) { LogosApp.biblia.capitulo(s, libroN, cap).associate { it.numero to it.texto } }
        }
    }
    // Se vuelve a leer al cerrar Ajustes, por si se importó o borró una versión.
    val versiones by produceState(emptyList<Version>(), Nav.ajustes) {
        value = withContext(Dispatchers.IO) { LogosApp.biblia.versiones() }
    }

    val seleccion = remember(libroN, cap) { mutableStateListOf<Int>() }
    var selector by remember { mutableStateOf(false) }
    var menuVersion by remember { mutableStateOf(false) }
    var menuTexto by remember { mutableStateOf(false) }
    var editarNota by remember { mutableStateOf<Int?>(null) }
    var verDiccionario by remember { mutableStateOf<List<Termino>?>(null) }
    var comparando by remember { mutableStateOf<List<Int>?>(null) }
    var enLinea by remember { mutableStateOf<List<Int>?>(null) }
    var resaltado by remember { mutableStateOf<Int?>(null) }
    val lista = rememberLazyListState()

    fun irCapitulo(delta: Int) {
        var l = libroN
        var c = cap + delta
        if (c < 1) {
            if (l <= 1) return
            l -= 1
            c = Libros.porNumero(l)!!.capitulos
        } else if (c > libro.capitulos) {
            if (l >= 66) return
            l += 1
            c = 1
        }
        Prefs.libro = l
        Prefs.capitulo = c
    }

    // Al abrir desde una búsqueda, nota o diccionario: ir al versículo y resaltarlo un momento.
    // Si hay una segunda versión, se espera a que cargue: su texto cambia el alto de la lista.
    val segundaLista = segunda == null || segundos != null
    var colocado by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(versiculos, segundaLista) {
        val vs = versiculos ?: return@LaunchedEffect
        if (!segundaLista) return@LaunchedEffect
        val cambioCapitulo = colocado != (libroN to cap)
        colocado = libroN to cap
        val d = Nav.destacado
        if (d != null && d.libro == libroN && d.capitulo == cap) {
            val i = vs.indexOfFirst { it.numero == d.desde }
            if (i >= 0) {
                lista.scrollToItem(i + 1)
                resaltado = d.desde
                Nav.destacado = null
                delay(2600)
                resaltado = null
            } else Nav.destacado = null
        } else if (cambioCapitulo) {
            lista.scrollToItem(0)
        }
    }

    val umbral = with(LocalDensity.current) { 110.dp.toPx() }
    val oscuro = temaOscuro()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { selector = true }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${libro.nombre} $cap", fontFamily = SerifTitulos, fontSize = 22.sp)
                        Icon(Icons.Filled.ArrowDropDown, null)
                    }
                },
                navigationIcon = {
                    Box {
                        TextButton(onClick = { menuVersion = true }) {
                            Text(if (segunda == null) version else "$version + $segunda", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        DropdownMenu(expanded = menuVersion, onDismissRequest = { menuVersion = false }) {
                            TituloMenu("Leer en")
                            versiones.forEach { v ->
                                DropdownMenuItem(
                                    text = { Text("${v.codigo} · ${v.nombre}") },
                                    trailingIcon = { if (v.codigo == version) Icon(Icons.Filled.Check, "En uso") },
                                    onClick = { Prefs.version = v.codigo; menuVersion = false },
                                )
                            }
                            HorizontalDivider()
                            TituloMenu("Mostrar también debajo")
                            DropdownMenuItem(
                                text = { Text("Ninguna") },
                                trailingIcon = { if (segunda == null) Icon(Icons.Filled.Check, "En uso") },
                                onClick = { Prefs.comparar = ""; menuVersion = false },
                            )
                            versiones.filter { it.codigo != version }.forEach { v ->
                                DropdownMenuItem(
                                    text = { Text("${v.codigo} · ${v.nombre}") },
                                    trailingIcon = { if (v.codigo == segunda) Icon(Icons.Filled.Check, "En uso") },
                                    onClick = { Prefs.comparar = v.codigo; menuVersion = false },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Agregar otra versión…") },
                                onClick = { menuVersion = false; Nav.ajustes = true },
                            )
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuTexto = true }) { Icon(Icons.Outlined.TextFields, "Tamaño de letra") }
                        DropdownMenu(expanded = menuTexto, onDismissRequest = { menuTexto = false }) {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).width(240.dp)) {
                                Text("Tamaño de letra: ${Prefs.tamLetra.toInt()}", style = MaterialTheme.typography.labelLarge)
                                Slider(value = Prefs.tamLetra, onValueChange = { Prefs.tamLetra = it }, valueRange = 14f..32f)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Letra de lectura", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                                    TextButton(onClick = { Prefs.letraSerif = !Prefs.letraSerif }) {
                                        Text(if (Prefs.letraSerif) "Serif" else "Sans")
                                    }
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )

            val vs = versiculos
            when {
                vs == null -> Box(Modifier.fillMaxSize())
                !LogosApp.biblia.disponible && version == Prefs.VERSION_BASE -> Mensaje(
                    "Esta copia de la app se compiló sin el texto bíblico. Compílala con GitHub Actions (ver COMPILAR.md)."
                )
                vs.isEmpty() -> Mensaje("Este capítulo no está en la versión $version.")
                else -> LazyColumn(
                    state = lista,
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = if (seleccion.isEmpty()) 24.dp else 150.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(libroN, cap) {
                            var arrastre = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { arrastre = 0f },
                                onDragEnd = {
                                    if (abs(arrastre) > umbral) irCapitulo(if (arrastre < 0) 1 else -1)
                                },
                                onHorizontalDrag = { _, d -> arrastre += d },
                            )
                        },
                ) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(libro.nombre.uppercase(), letterSpacing = 3.sp, color = Oro, style = MaterialTheme.typography.labelLarge)
                            Text("$cap", fontFamily = SerifTitulos, fontSize = 56.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    itemsIndexed(vs, key = { _, v -> v.numero }) { _, v ->
                        FilaVersiculo(
                            v = v,
                            marca = marcas[v.numero],
                            segundo = segundos?.let { m ->
                                "$segunda  " + (m[v.numero] ?: "(Esta versión lo omite o lo une con otro versículo.)")
                            },
                            seleccionado = v.numero in seleccion,
                            resaltado = resaltado == v.numero,
                            oscuro = oscuro,
                            onClick = { if (v.numero in seleccion) seleccion.remove(v.numero) else seleccion.add(v.numero) },
                            onNota = { editarNota = v.numero },
                        )
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 24.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            OutlinedButton(onClick = { irCapitulo(-1) }, enabled = !(libroN == 1 && cap == 1)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp)); Text("Anterior")
                            }
                            OutlinedButton(onClick = { irCapitulo(1) }, enabled = !(libroN == 66 && cap == libro.capitulos)) {
                                Text("Siguiente"); Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Barra de acciones para los versículos seleccionados
        AnimatedVisibility(
            visible = seleccion.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val elegidos = seleccion.sorted()
            val textoSel = (versiculos ?: emptyList()).filter { it.numero in seleccion }.sortedBy { it.numero }
            val refSel = Referencia(libroN, cap, elegidos.firstOrNull() ?: 0, if (elegidos.size > 1) elegidos.last() else 0)
            val contiguos = elegidos.isNotEmpty() && elegidos.last() - elegidos.first() == elegidos.size - 1
            val etiqueta = if (contiguos) refSel.texto else "${libro.nombre} $cap:${elegidos.joinToString(",")}"
            val cuerpo = if (textoSel.size == 1) textoSel[0].texto else textoSel.joinToString(" ") { "${it.numero} ${it.texto}" }
            val todosFav = elegidos.isNotEmpty() && elegidos.all { marcas[it]?.favorito == true }
            BarraSeleccion(
                etiqueta = etiqueta,
                oscuro = oscuro,
                alColor = { c -> LogosApp.usuario.subrayar(libroN, cap, elegidos, c); seleccion.clear() },
                alQuitarColor = { LogosApp.usuario.subrayar(libroN, cap, elegidos, 0); seleccion.clear() },
                favorito = todosFav,
                alFavorito = { LogosApp.usuario.favorito(libroN, cap, elegidos, !todosFav); seleccion.clear() },
                alNota = { editarNota = elegidos.first() },
                alCopiar = { Compartir.copiar(context, "“$cuerpo”\n— $etiqueta ($version)"); seleccion.clear() },
                alCompartir = { Compartir.texto(context, "“$cuerpo”\n— $etiqueta ($version)"); seleccion.clear() },
                alImagen = { Compartir.imagen(context, cuerpo, etiqueta, version); seleccion.clear() },
                alComparar = { comparando = elegidos },
                alEnLinea = { enLinea = elegidos },
                alDiccionario = { verDiccionario = LogosApp.diccionario.terminosEn(textoSel.joinToString(" ") { it.texto }) },
                alCerrar = { seleccion.clear() },
            )
        }
    }

    if (selector) SelectorPasaje(
        libroActual = libroN,
        alElegir = { l, c -> Prefs.libro = l; Prefs.capitulo = c; selector = false },
        alCerrar = { selector = false },
    )

    editarNota?.let { n ->
        DialogoNota(
            referencia = Referencia(libroN, cap, n).texto,
            inicial = marcas[n]?.nota ?: "",
            alGuardar = { t -> LogosApp.usuario.nota(libroN, cap, n, t); editarNota = null; seleccion.clear() },
            alCerrar = { editarNota = null },
        )
    }

    enLinea?.let { nums ->
        AlertDialog(
            onDismissRequest = { enLinea = null },
            title = { Text("Ver en otra versión") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "Se abre en YouVersion, que tiene permiso para mostrar estas versiones. Necesitas internet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    EnLinea.versiones.forEach { v ->
                        Text(
                            "${v.codigo} · ${v.nombre}",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    enLinea = null
                                    Compartir.abrir(context, EnLinea.enlace(v, libroN, cap, nums))
                                }
                                .padding(vertical = 13.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { enLinea = null }) { Text("Cancelar") } },
        )
    }

    comparando?.let { nums ->
        DialogoComparar(libroN, cap, nums, alCerrar = { comparando = null; seleccion.clear() })
    }

    verDiccionario?.let { terminos ->
        AlertDialog(
            onDismissRequest = { verDiccionario = null },
            title = { Text("En el diccionario") },
            text = {
                if (terminos.isEmpty()) Text("Ninguna palabra de estos versículos está en el diccionario todavía.")
                else Column(Modifier.verticalScroll(rememberScrollState())) {
                    terminos.forEach { t ->
                        ListItem(
                            headlineContent = { Text(t.termino, fontFamily = SerifTitulos, fontSize = 19.sp) },
                            supportingContent = { Text(t.definicion, maxLines = 2) },
                            overlineContent = { if (t.categoria.isNotBlank()) Text(t.categoria) },
                            modifier = Modifier.clickable {
                                verDiccionario = null
                                seleccion.clear()
                                Nav.abrirTermino(t)
                            },
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { verDiccionario = null }) { Text("Cerrar") } },
        )
    }
}

@Composable
private fun TituloMenu(texto: String) {
    Text(
        texto, style = MaterialTheme.typography.labelMedium, color = Oro,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** Los versículos elegidos en todas las versiones, una debajo de otra. */
@Composable
private fun DialogoComparar(libro: Int, capitulo: Int, versiculos: List<Int>, alCerrar: () -> Unit) {
    val textos by produceState<List<Pair<Version, List<Versiculo>>>>(emptyList(), libro, capitulo, versiculos) {
        value = withContext(Dispatchers.IO) { LogosApp.biblia.comparar(libro, capitulo, versiculos) }
    }
    val cita = "${Libros.porNumero(libro)?.nombre ?: ""} $capitulo:${versiculos.joinToString(",")}"
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(cita) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                textos.forEach { (v, vs) ->
                    Column {
                        Text("${v.codigo} · ${v.nombre}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(
                            when (vs.size) {
                                0 -> "Esta versión lo omite o lo une con otro versículo."
                                1 -> vs[0].texto
                                else -> vs.joinToString(" ") { "${it.numero} ${it.texto}" }
                            },
                            fontFamily = SerifLectura, fontSize = 16.sp, lineHeight = 24.sp,
                            color = if (vs.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Cerrar") } },
    )
}

@Composable
private fun Mensaje(texto: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(texto, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FilaVersiculo(
    v: Versiculo,
    marca: Marca?,
    segundo: String?,
    seleccionado: Boolean,
    resaltado: Boolean,
    oscuro: Boolean,
    onClick: () -> Unit,
    onNota: () -> Unit,
) {
    val fondoObjetivo = when {
        resaltado -> MaterialTheme.colorScheme.secondaryContainer
        marca != null && marca.color > 0 -> colorSubrayado(marca.color, oscuro)
        else -> Color.Transparent
    }
    val fondo by animateColorAsState(fondoObjetivo, label = "fondo")
    val tam = Prefs.tamLetra
    val familia = if (Prefs.letraSerif) SerifLectura else FontFamily.Default
    val texto = buildAnnotatedString {
        withStyle(SpanStyle(color = Oro, fontWeight = FontWeight.Bold, fontSize = (tam * 0.62f).sp, baselineShift = BaselineShift(0.3f))) {
            append("${v.numero} ")
        }
        append(v.texto)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
            .background(fondo, RoundedCornerShape(8.dp))
            .then(
                if (seleccionado) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                texto,
                fontFamily = familia,
                fontSize = tam.sp,
                lineHeight = (tam * Prefs.interlineado).sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (segundo != null) Text(
                segundo,
                fontFamily = familia,
                fontSize = (tam * 0.86f).sp,
                lineHeight = (tam * 0.86f * Prefs.interlineado).sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp, top = 2.dp, bottom = 8.dp),
            )
        }
        if (marca != null && (marca.favorito || marca.nota.isNotBlank())) {
            Column(Modifier.padding(start = 4.dp, top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (marca.favorito) Icon(Icons.Filled.Favorite, "Favorito", Modifier.size(16.dp), tint = Oro)
                if (marca.nota.isNotBlank()) Icon(
                    Icons.AutoMirrored.Outlined.StickyNote2, "Nota",
                    Modifier.size(18.dp).clickable(onClick = onNota), tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun BarraSeleccion(
    etiqueta: String,
    oscuro: Boolean,
    alColor: (Int) -> Unit,
    alQuitarColor: () -> Unit,
    favorito: Boolean,
    alFavorito: () -> Unit,
    alNota: () -> Unit,
    alCopiar: () -> Unit,
    alCompartir: () -> Unit,
    alImagen: () -> Unit,
    alComparar: () -> Unit,
    alEnLinea: () -> Unit,
    alDiccionario: () -> Unit,
    alCerrar: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(etiqueta, fontFamily = SerifTitulos, fontSize = 18.sp, modifier = Modifier.weight(1f), maxLines = 1)
                IconButton(onClick = alCerrar) { Icon(Icons.Filled.Close, "Quitar selección") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (1..5).forEach { c ->
                    Box(
                        Modifier
                            .size(32.dp)
                            .background(colorSubrayado(c, oscuro).copy(alpha = 1f), CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            .clickable { alColor(c) }
                    ) { Text("", Modifier.align(Alignment.Center)) }
                }
                IconButton(onClick = alQuitarColor) { Icon(Icons.Outlined.FormatColorReset, "Quitar color") }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                Accion(if (favorito) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "Favorito", alFavorito)
                Accion(Icons.AutoMirrored.Outlined.StickyNote2, "Nota", alNota)
                Accion(Icons.Outlined.Compare, "Comparar", alComparar)
                Accion(Icons.Outlined.Public, "RVR1960+", alEnLinea)
                Accion(Icons.Outlined.ContentCopy, "Copiar", alCopiar)
                Accion(Icons.Outlined.Share, "Compartir", alCompartir)
                Accion(Icons.Outlined.Image, "Imagen", alImagen)
                Accion(Icons.Outlined.LocalLibrary, "Diccionario", alDiccionario)
            }
        }
    }
}

@Composable
private fun Accion(icono: ImageVector, texto: String, onClick: () -> Unit) {
    Column(
        Modifier
            .width(72.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icono, texto)
        Text(texto, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun DialogoNota(referencia: String, inicial: String, alGuardar: (String) -> Unit, alCerrar: () -> Unit) {
    var texto by remember { mutableStateOf(inicial) }
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Nota · $referencia") },
        text = {
            OutlinedTextField(
                value = texto, onValueChange = { texto = it },
                placeholder = { Text("Escribe lo que aprendiste, una oración o un pensamiento…") },
                minLines = 4, maxLines = 10, modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { alGuardar(texto) }) { Text("Guardar") } },
        dismissButton = {
            Row {
                if (inicial.isNotBlank()) TextButton(onClick = { alGuardar("") }) { Text("Borrar") }
                TextButton(onClick = alCerrar) { Text("Cancelar") }
            }
        },
    )
}
