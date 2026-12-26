@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package io.github.invisibleting.logos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.invisibleting.logos.data.Bible
import io.github.invisibleting.logos.data.BookInfo
import io.github.invisibleting.logos.data.DictEntry
import io.github.invisibleting.logos.data.Mark
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.data.Verse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReaderScreen(state: AppState) {
    val importFlow = rememberImportFlow()
    if (state.versions.isEmpty()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
            ImportProgressCard()
            EmptyState("Aún no hay Biblias", "Importa el archivo de Biblias para leer sin conexión.", "Importar Biblias", importFlow.launch)
        }
        return
    }
    val scope = rememberCoroutineScope()
    var books by remember { mutableStateOf<List<BookInfo>>(emptyList()) }
    var verses by remember { mutableStateOf<List<Verse>>(emptyList()) }
    var marks by remember { mutableStateOf<Map<Int, Mark>>(emptyMap()) }
    var selected by remember { mutableStateOf<Verse?>(null) }
    var picker by remember { mutableStateOf(false) }
    var sizeMenu by remember { mutableStateOf(false) }
    var versionMenu by remember { mutableStateOf(false) }
    val list = rememberLazyListState()

    LaunchedEffect(state.version) {
        books = withContext(Dispatchers.IO) { Bible.books(state.version) }
        if (books.isNotEmpty() && books.none { it.usfm == state.book }) state.goChapter(books.first().usfm, 1)
    }
    LaunchedEffect(state.version, state.book, state.chapter, state.targetVerse) {
        verses = withContext(Dispatchers.IO) { Bible.chapter(state.version, state.book, state.chapter) }
        val target = state.targetVerse
        val idx = if (target > 0) verses.indexOfFirst { target in it.verse..it.verseEnd } else -1
        list.scrollToItem(if (idx >= 0) idx + 1 else 0)
    }
    LaunchedEffect(state.book, state.chapter, state.rev) {
        marks = withContext(Dispatchers.IO) { Bible.marks(state.book, state.chapter) }
    }

    val bookInfo = books.firstOrNull { it.usfm == state.book }
    val bookIndex = books.indexOfFirst { it.usfm == state.book }
    fun go(delta: Int) {
        val b = bookInfo ?: return
        val next = state.chapter + delta
        when {
            next in 1..b.chapters -> state.goChapter(b.usfm, next)
            delta > 0 && bookIndex < books.lastIndex -> state.goChapter(books[bookIndex + 1].usfm, 1)
            delta < 0 && bookIndex > 0 -> books[bookIndex - 1].let { state.goChapter(it.usfm, it.chapters) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Barra superior: libro y capítulo, versión, tamaño de letra.
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(24.dp)).clickable { picker = true }.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${bookInfo?.name ?: Bible.NAMES[state.book] ?: state.book} ${state.chapter}",
                    style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary
                )
                Icon(Icons.Outlined.KeyboardArrowDown, null)
            }
            Spacer(Modifier.weight(1f))
            Box {
                AssistChip(onClick = { versionMenu = true }, label = { Text(state.version) })
                DropdownMenu(expanded = versionMenu, onDismissRequest = { versionMenu = false }) {
                    state.versions.forEach { v ->
                        DropdownMenuItem(
                            text = { Column { Text(v.abbr, fontWeight = FontWeight.Bold); Text(v.title, style = MaterialTheme.typography.bodySmall) } },
                            onClick = { state.selectVersion(v.abbr); versionMenu = false }
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { sizeMenu = true }) { Icon(Icons.Outlined.FormatSize, "Tamaño de letra") }
                DropdownMenu(expanded = sizeMenu, onDismissRequest = { sizeMenu = false }) {
                    Column(Modifier.padding(horizontal = 16.dp).width(240.dp)) {
                        Text("Tamaño de letra", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = state.fontScale, valueRange = 0.8f..1.8f,
                            onValueChange = { state.fontScale = it },
                            onValueChangeFinished = { Prefs.fontScale = state.fontScale }
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Box(Modifier.weight(1f)) {
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Text(
                        "${bookInfo?.name ?: ""} ${state.chapter}".trim(),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                    )
                }
                itemsIndexed(verses, key = { i, v -> "$i-${v.verse}" }) { _, v ->
                    VerseRow(v, marks[v.verse], state.fontScale, selected?.verse == v.verse) { selected = v }
                }
                item {
                    val copy = state.versions.firstOrNull { it.abbr == state.version }?.copyright.orEmpty()
                    if (copy.isNotBlank()) Text(
                        copy, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 24.dp)
                    )
                }
            }
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FilledTonalIconButton(onClick = { go(-1) }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Outlined.ChevronLeft, "Capítulo anterior")
                }
                FilledTonalIconButton(onClick = { go(1) }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Outlined.ChevronRight, "Capítulo siguiente")
                }
            }
        }
    }

    if (picker) BookPicker(books, state.book, onDismiss = { picker = false }) { b, ch ->
        picker = false
        state.goChapter(b, ch)
    }

    selected?.let { v ->
        VerseSheet(
            state = state,
            bookName = bookInfo?.name ?: state.book,
            verse = v,
            mark = marks[v.verse],
            onDismiss = { selected = null },
            onChanged = {
                scope.launch {
                    marks = withContext(Dispatchers.IO) { Bible.marks(state.book, state.chapter) }
                    state.rev++
                }
            }
        )
    }
}

@Composable
private fun VerseRow(v: Verse, mark: Mark?, scale: Float, isSelected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        if (v.heading.isNotBlank()) {
            v.heading.split('\n').forEach { h ->
                if (h.startsWith("~")) Text(
                    h.removePrefix("~"), fontStyle = FontStyle.Italic, fontSize = (14 * scale).sp,
                    color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                ) else Text(
                    h, fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = (17 * scale).sp,
                    color = cs.primary, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp)
                )
            }
        }
        val bg = when {
            isSelected -> cs.primary.copy(alpha = 0.14f)
            mark != null && mark.color in 1..HighlightColors.size -> HighlightColors[mark.color - 1].copy(alpha = 0.32f)
            else -> Color.Transparent
        }
        val text = buildAnnotatedString {
            withStyle(SpanStyle(color = cs.secondary, fontWeight = FontWeight.Bold, fontSize = (11 * scale).sp, baselineShift = BaselineShift.Superscript)) {
                append(v.label)
            }
            append(" ")
            append(v.text)
            if (mark != null && mark.note.isNotBlank()) {
                withStyle(SpanStyle(color = cs.secondary)) { append("  ✎") }
            }
        }
        Text(
            text,
            fontFamily = Serif,
            fontSize = (18 * scale).sp,
            lineHeight = (29 * scale).sp,
            color = cs.onBackground,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (v.para) 6.dp else 0.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(bg)
                .clickable(onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun BookPicker(books: List<BookInfo>, current: String, onDismiss: () -> Unit, onPick: (String, Int) -> Unit) {
    var book by remember { mutableStateOf<BookInfo?>(null) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        val b = book
        if (b == null) {
            val ot = books.filter { it.usfm !in Bible.NT }
            val nt = books.filter { it.usfm in Bible.NT }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(104.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 640.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) { GroupTitle("Antiguo Testamento") }
                items(ot, key = { "o" + it.usfm }) { BookCell(it, it.usfm == current) { book = it } }
                item(span = { GridItemSpan(maxLineSpan) }) { GroupTitle("Nuevo Testamento") }
                items(nt, key = { "n" + it.usfm }) { BookCell(it, it.usfm == current) { book = it } }
            }
        } else {
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { book = null }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Libros") }
                Text(b.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(56.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 560.dp)
            ) {
                items((1..b.chapters).toList()) { ch ->
                    Box(
                        Modifier.aspectRatio(1f).clip(CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { onPick(b.usfm, ch) },
                        contentAlignment = Alignment.Center
                    ) { Text("$ch", fontWeight = FontWeight.Medium) }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BookCell(b: BookInfo, current: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(16.dp))
            .background(if (current) cs.primaryContainer else cs.surfaceContainer)
            .border(1.dp, cs.outline, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) { Text(b.name, maxLines = 2, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) }
}

@Composable
private fun VerseSheet(
    state: AppState, bookName: String, verse: Verse, mark: Mark?,
    onDismiss: () -> Unit, onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editNote by remember { mutableStateOf(false) }
    var compare by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var words by remember { mutableStateOf<List<DictEntry>>(emptyList()) }
    val ref = "$bookName ${state.chapter}:${verse.label}"
    val plain = "“${verse.text.replace('\n', ' ')}” $ref (${state.version})"

    LaunchedEffect(verse) { words = withContext(Dispatchers.IO) { Bible.dictForText(verse.text) } }

    fun save(color: Int? = null, note: String? = null) {
        scope.launch {
            withContext(Dispatchers.IO) { Bible.setMark(state.book, state.chapter, verse.verse, color, note) }
            onChanged()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
            Text(ref, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                HighlightColors.forEachIndexed { i, c ->
                    val on = mark?.color == i + 1
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(c)
                            .border(if (on) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            .clickable { save(color = if (on) 0 else i + 1) }
                    )
                }
                if ((mark?.color ?: 0) > 0) IconButton(onClick = { save(color = 0) }) { Icon(Icons.Outlined.Close, "Quitar subrayado") }
            }
            Spacer(Modifier.height(12.dp))
            if (mark != null && mark.note.isNotBlank()) {
                Text(mark.note, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { editNote = true }, label = { Text(if (mark?.note.isNullOrBlank()) "Nota" else "Editar nota") },
                    leadingIcon = { Icon(Icons.Outlined.EditNote, null) })
                AssistChip(onClick = { copyText(context, "Versículo", plain) }, label = { Text("Copiar") },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) })
                AssistChip(onClick = { shareText(context, plain) }, label = { Text("Compartir") },
                    leadingIcon = { Icon(Icons.Outlined.Share, null) })
                if (state.versions.size > 1) AssistChip(
                    onClick = { scope.launch { compare = withContext(Dispatchers.IO) { Bible.compare(state.book, state.chapter, verse.verse) } } },
                    label = { Text("Comparar") }, leadingIcon = { Icon(Icons.Outlined.Compare, null) })
            }
            if (words.isNotEmpty()) {
                GroupTitle("En el diccionario")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    words.forEach { w ->
                        AssistChip(onClick = { onDismiss(); state.openDictionary(w.term) }, label = { Text(w.term) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Notes, null) })
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (editNote) {
        var text by remember { mutableStateOf(mark?.note ?: "") }
        AlertDialog(
            onDismissRequest = { editNote = false },
            title = { Text("Nota · $ref") },
            text = {
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, minLines = 4,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)
                )
            },
            confirmButton = { TextButton(onClick = { save(note = text.trim()); editNote = false }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { editNote = false }) { Text("Cancelar") } }
        )
    }

    compare?.let { rows ->
        AlertDialog(
            onDismissRequest = { compare = null },
            title = { Text("$bookName ${state.chapter}:${verse.verse}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { (abbr, t) ->
                        Column {
                            Text(abbr, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                            Text(t.replace('\n', ' '), fontFamily = Serif)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { compare = null }) { Text("Cerrar") } }
        )
    }
}
