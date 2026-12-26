@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.invisibleting.logos.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.invisibleting.logos.R
import io.github.invisibleting.logos.audio.Speech
import io.github.invisibleting.logos.data.Bible
import io.github.invisibleting.logos.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal val SOFT = Color(0xFFF4EBD6)
internal val GOLD = Color(0xFFE8C46A)
internal val GOLD_SOFT = Color(0xFFF3DC9A)
private val NIGHT = Color(0xFF070B1C)

fun fmtTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

fun fmtSpeed(r: Float): String = (if (r % 1f == 0f) "%.0f" else if ((r * 10) % 1f == 0f) "%.1f" else "%.2f").format(r) + "×"

/**
 * «Escuchando»: la marca de Logos en cristal, el libro y el capítulo, el versículo que se lee y el arco
 * con los controles. La paloma (o tocar la marca) abre la vista de constelaciones. Siempre en tonos de noche.
 */
@Composable
fun PlayerScreen(state: AppState) {
    var sheet by remember { mutableStateOf(false) }
    val here = Speech.active
    BackHandler { if (state.showFlight) state.showFlight = false else state.showPlayer = false }

    fun start() {
        if (Speech.active) Speech.toggle()
        else if (state.version.isNotBlank()) Speech.play(state.version, state.book, state.chapter, state.targetVerse)
    }

    Crossfade(state.showFlight && here, animationSpec = tween(450), label = "constelaciones") { flying ->
        if (flying) FlightScreen(onClose = { state.showFlight = false })
        else Box(Modifier.fillMaxSize().background(NIGHT)) {
            ArtBackground(strong = true)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to NIGHT.copy(alpha = 0.30f), 0.5f to NIGHT.copy(alpha = 0.55f), 0.72f to NIGHT.copy(alpha = 0.9f), 1f to NIGHT.copy(alpha = 0.97f)
            )))
            CompositionLocalProvider(LocalContentColor provides SOFT) {
                Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(56.dp)) {
                        IconButton(onClick = { state.showPlayer = false }, modifier = Modifier.align(Alignment.CenterStart)) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Atrás")
                        }
                        Text("ESCUCHANDO", Modifier.align(Alignment.Center), style = Type.Strap, color = SOFT)
                        TextButton(onClick = {
                            if (here) state.openReader(Speech.book, Speech.chapter, Speech.current?.verse ?: 0)
                            else state.showPlayer = false
                            state.showPlayer = false
                        }, modifier = Modifier.align(Alignment.CenterEnd)) { Text("Ver texto", color = GOLD_SOFT) }
                    }
                    if (state.versions.isEmpty()) {
                        EmptyState("Aún no hay Biblias", "Importa tus Biblias para escucharlas.")
                        return@Column
                    }
                    val bookName = if (here) Speech.bookName else remember(state.version, state.book) { Bible.bookName(state.version, state.book) }
                    val chapter = if (here) Speech.chapter else state.chapter
                    val version = if (here) Speech.version else state.version

                    @Composable
                    fun Art(mod: Modifier) = BoxWithConstraints(mod.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        val w: Dp = minOf(maxWidth * 0.62f, maxHeight * 0.95f, 320.dp)
                        Column(
                            Modifier.width(w).glass(corner = 28, frost = 12)
                                .clickable(enabled = here) { state.showFlight = true }
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(painterResource(R.drawable.marca_logos), null, Modifier.fillMaxWidth(0.8f).heightIn(max = w * 0.5f))
                            Spacer(Modifier.height(6.dp))
                            val line = Speech.current
                            val txt = if (here && line != null) line.text else "Toca ▶ para escuchar $bookName $chapter"
                            Text(
                                txt, fontFamily = Garamond, fontStyle = FontStyle.Italic, fontSize = 15.sp, lineHeight = 20.sp,
                                color = SOFT.copy(alpha = 0.9f), textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    @Composable
                    fun Controls() {
                        Text(bookName, Modifier.padding(horizontal = 22.dp), fontFamily = Script, fontSize = if (bookName.length > 14) 38.sp else 46.sp,
                            lineHeight = 48.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, color = SOFT)
                        Text("Capítulo $chapter · $version", Modifier.padding(horizontal = 26.dp, vertical = 2.dp), fontFamily = Garamond,
                            fontStyle = FontStyle.Italic, fontSize = 17.sp, color = SOFT.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                        Box(Modifier.height(22.dp), contentAlignment = Alignment.Center) {
                            when {
                                here && Speech.loading -> LinearProgressIndicator(Modifier.width(160.dp), color = GOLD, trackColor = SOFT.copy(alpha = 0.2f))
                                here && Speech.status.isNotBlank() -> Text(Speech.status, Modifier.padding(horizontal = 24.dp), color = GOLD_SOFT, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Speech.sleepEndChapter -> Text("⏲ se detiene al terminar el capítulo", color = GOLD_SOFT, fontSize = 12.sp)
                                Speech.sleepAt > 0 -> Text("⏲ se detiene en " + fmtTime(Speech.sleepAt - System.currentTimeMillis()), color = GOLD_SOFT, fontSize = 12.sp)
                            }
                        }
                        Dial(here, onPlay = { start() }, onWords = { state.showFlight = true }, onVoice = { sheet = true })
                    }

                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                        if (maxWidth > maxHeight) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                            Art(Modifier.weight(0.8f).fillMaxSize())
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Controls() }
                        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Art(Modifier.weight(1f).fillMaxWidth()); Controls()
                        }
                    }
                }
            }
        }
    }
    if (sheet) ModalBottomSheet(onDismissRequest = { sheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        VoiceSettings()
    }
}

private const val A0 = -0.90f
private const val A1 = -0.10f

/** El arco: avance del capítulo (se arrastra para saltar de versículo), controles y tiempo restante. */
@Composable
private fun Dial(here: Boolean, onPlay: () -> Unit, onWords: () -> Unit, onVoice: () -> Unit) {
    val total = Speech.lines.size
    val ready = here && total > 0
    var drag by remember { mutableFloatStateOf(-1f) }
    val now = if (!ready) 0f else Speech.idx / (total - 1).coerceAtLeast(1).toFloat()
    val shown = if (drag >= 0f) drag else now
    val count by rememberUpdatedState(total)
    val can by rememberUpdatedState(ready)
    val beat = produceState(0.5f, here && Speech.playing) {
        if (here && Speech.playing) {
            val s = withFrameNanos { it }; var last = 0f
            while (true) withFrameNanos { val t = (it - s) / 1e9f; if (t - last > 0.031f) { last = t; value = 0.35f + 0.65f * sin(t * 7f) } }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
        val w = minOf(maxWidth, 460.dp, (LocalConfiguration.current.screenHeightDp * 0.78f).dp)
        Box(Modifier.width(w).height(w * 0.69f)) {
            Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
                val cx = size.width / 2f; val cy = size.width * 0.63f; val r = size.width * 0.485f
                fun frac(p: Offset) = ((atan2(p.y - cy, p.x - cx) / PI.toFloat() - A0) / (A1 - A0)).coerceIn(0f, 1f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val d = hypot(down.position.x - cx, down.position.y - cy)
                    if (!can || down.position.y > cy || d > r * 1.02f || d < r * 0.72f) return@awaitEachGesture
                    down.consume(); drag = frac(down.position)
                    while (true) {
                        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) { Speech.seek((drag * (count - 1)).roundToInt()); break }
                        c.consume(); drag = frac(c.position)
                    }
                    drag = -1f
                }
            }) {
                val u = size.width; val c = Offset(u / 2, u * 0.63f); val r1 = u * 0.611f; val r2 = u * 0.485f
                val band = Path().apply {
                    arcTo(Rect(c, r1), A0 * 180f, (A1 - A0) * 180f, true); arcTo(Rect(c, r2), A1 * 180f, (A0 - A1) * 180f, false); close()
                }
                drawPath(band, Brush.verticalGradient(listOf(Color(0xFF3A4E9A).copy(alpha = 0.40f), Color(0xFF1F2A60).copy(alpha = 0.10f)), startY = c.y - r1, endY = c.y))
                drawPath(band, GOLD_SOFT.copy(alpha = 0.30f), style = Stroke(1.1f * density))
                for (i in 0..60) {
                    val q = i / 60f; val a = (A0 + (A1 - A0) * q) * PI.toFloat(); val on = ready && q <= shown + 0.001f
                    val len = u * (if (i % 5 == 0) 0.037f else 0.020f); val out = r2 - u * 0.022f
                    drawLine(if (on) GOLD else SOFT.copy(alpha = 0.30f), Offset(c.x + cos(a) * out, c.y + sin(a) * out),
                        Offset(c.x + cos(a) * (out - len), c.y + sin(a) * (out - len)), (if (on) 2f else 1.2f) * density)
                }
                if (ready) {
                    val a = (A0 + (A1 - A0) * shown) * PI.toFloat(); val rr = r2 - u * 0.098f
                    lightDove(Offset(c.x + cos(a) * rr, c.y + sin(a) * rr), u * 0.05f, beat.value, 1f, (a + PI.toFloat() / 2) * 0.4f, 1f, true)
                }
            }
            @Composable fun spot(x: Float, y: Float, s: Dp, content: @Composable () -> Unit) =
                Box(Modifier.offset(w * x - s / 2, w * y - s / 2).size(s), contentAlignment = Alignment.Center) { content() }
            @Composable fun onArc(a: Float, s: Dp, content: @Composable () -> Unit) =
                spot(0.5f + cos(a * PI.toFloat()) * 0.548f, 0.63f + sin(a * PI.toFloat()) * 0.548f, s, content)
            onArc(-0.785f, 60.dp) {
                TextButton(onClick = {
                    val steps = listOf(0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
                    Prefs.ttsRate = steps.firstOrNull { it > Prefs.ttsRate + 0.01f } ?: steps.first()
                    Speech.settingsChanged()
                }, contentPadding = PaddingValues(0.dp)) {
                    Text(fmtSpeed(Prefs.ttsRate), color = SOFT, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                }
            }
            onArc(-0.64f, 48.dp) {
                IconButton(onClick = onWords, enabled = here) {
                    Icon(painterResource(R.drawable.ic_dove), "Ver las palabras", tint = Color.White.copy(alpha = if (here) 1f else 0.4f), modifier = Modifier.size(28.dp))
                }
            }
            onArc(-0.5f, 74.dp) {
                Box(
                    Modifier.size(70.dp).shadow(22.dp, CircleShape, ambientColor = GOLD, spotColor = GOLD).clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xFFFFF3D2), Color(0xFFE2B95A)))).clickable(onClick = onPlay),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(if (here && Speech.playing) R.drawable.ic_n_pause else R.drawable.ic_n_play), "Reproducir o pausar",
                        tint = Color(0xFF141B38), modifier = Modifier.size(36.dp))
                }
            }
            onArc(-0.36f, 48.dp) {
                IconButton(onClick = onVoice) {
                    Icon(painterResource(R.drawable.ic_n_timer), "Voz y temporizador",
                        tint = if (Speech.sleepAt > 0 || Speech.sleepEndChapter) GOLD else SOFT)
                }
            }
            onArc(-0.215f, 48.dp) {
                IconButton(onClick = { Speech.stop() }, enabled = here) {
                    Icon(painterResource(R.drawable.ic_n_stop), "Detener", tint = SOFT.copy(alpha = if (here) 1f else 0.35f))
                }
            }
            Column(Modifier.offset(y = w * 0.375f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val i = if (drag >= 0f) (drag * (total - 1)).roundToInt() else Speech.idx
                val line = Speech.lines.getOrNull(i)
                val label = when {
                    !ready -> "—"
                    line == null || line.heading -> if (line?.verse ?: 0 > 0) "v. ${line?.verse}" else "Inicio"
                    else -> "v. ${line.label}"
                }
                val last = Speech.lines.lastOrNull { !it.heading }?.verse ?: 0
                Text(if (ready) "$label / $last" else "—", fontFamily = Garamond, fontWeight = FontWeight.Medium, fontSize = 28.sp, lineHeight = 30.sp)
                val left = if (ready) Speech.lines.drop(Speech.idx).sumOf { it.text.length } else 0
                Text(if (ready) "≈ " + fmtTime((left / (14.5f * Prefs.ttsRate)).toLong() * 1000) + " restante" else "Toca para escuchar",
                    color = SOFT.copy(alpha = 0.75f), fontSize = 11.sp)
            }
            @Composable fun round(x: Float, icon: Int, label: String, tap: () -> Unit) = spot(x, 0.435f, 54.dp) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Color(0xFF3A4E9A).copy(alpha = 0.28f))
                        .border(1.dp, GOLD_SOFT.copy(alpha = 0.4f), CircleShape).clickable(enabled = here, onClick = tap),
                    contentAlignment = Alignment.Center
                ) { Icon(painterResource(icon), label, tint = SOFT.copy(alpha = if (here) 1f else 0.4f), modifier = Modifier.size(24.dp)) }
            }
            round(0.285f, R.drawable.ic_n_rew, "Versículo anterior") { Speech.skip(-1) }
            round(0.715f, R.drawable.ic_n_ff, "Versículo siguiente") { Speech.skip(1) }
            Row(Modifier.offset(y = w * 0.555f).fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { Speech.chapterSkip(-1) }, enabled = here) {
                    Icon(painterResource(R.drawable.ic_n_prev), "Capítulo anterior", tint = SOFT.copy(alpha = if (here) 0.9f else 0.35f))
                }
                Text("CAPÍTULO", Modifier.padding(horizontal = 6.dp), style = Type.Strap.copy(fontSize = 9.sp), color = SOFT.copy(alpha = 0.7f))
                IconButton(onClick = { Speech.chapterSkip(1) }, enabled = here) {
                    Icon(painterResource(R.drawable.ic_n_next), "Capítulo siguiente", tint = SOFT.copy(alpha = if (here) 0.9f else 0.35f))
                }
            }
        }
    }
}

/** Voz, velocidad, tono y temporizador. */
@Composable
fun VoiceSettings() {
    val context = LocalContext.current
    var rate by remember { mutableFloatStateOf(Prefs.ttsRate) }
    var pitch by remember { mutableIntStateOf(Prefs.ttsPitch) }
    var cont by remember { mutableStateOf(Prefs.ttsContinue) }
    var heads by remember { mutableStateOf(Prefs.ttsHeadings) }
    var voice by remember { mutableStateOf(Prefs.ttsVoice) }
    var voices by remember { mutableStateOf<List<android.speech.tts.Voice>>(emptyList()) }
    LaunchedEffect(Unit) { voices = withContext(Dispatchers.Main) { Speech.voices() } }

    Column(Modifier.padding(horizontal = 20.dp).verticalScroll(rememberScrollState())) {
        Text("Voz y temporizador", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        GroupTitle("Temporizador")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 15, 30, 60).forEach { m ->
                val on = if (m == 0) Speech.sleepAt == 0L && !Speech.sleepEndChapter else false
                FilterChip(selected = on, onClick = { Speech.setSleep(m) }, label = { Text(if (m == 0) "No" else "$m min") })
            }
        }
        FilterChip(selected = Speech.sleepEndChapter, onClick = { Speech.sleepAt = 0L; Speech.sleepEndChapter = !Speech.sleepEndChapter },
            label = { Text("Al terminar el capítulo") })
        GroupTitle("Velocidad · ${fmtSpeed(rate)}")
        Slider(value = rate, valueRange = 0.5f..2.5f, steps = 7, onValueChange = { rate = (it * 4).roundToInt() / 4f },
            onValueChangeFinished = { Prefs.ttsRate = rate; Speech.settingsChanged() })
        GroupTitle("Tono · ${if (pitch > 0) "+" else ""}$pitch")
        Slider(value = pitch.toFloat(), valueRange = -50f..50f, onValueChange = { pitch = it.roundToInt() },
            onValueChangeFinished = { Prefs.ttsPitch = pitch; Speech.settingsChanged() })
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Seguir con el capítulo siguiente", Modifier.weight(1f))
            Switch(checked = cont, onCheckedChange = { cont = it; Prefs.ttsContinue = it })
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Leer los títulos de sección", Modifier.weight(1f))
            Switch(checked = heads, onCheckedChange = { heads = it; Prefs.ttsHeadings = it })
        }
        GroupTitle("Voz del teléfono")
        if (voices.isEmpty()) {
            Text("Se usa la voz en español de fábrica.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.heightIn(max = 260.dp)) {
            LazyColumn {
                item {
                    VoiceRow("De fábrica", "La que tenga el teléfono para español", voice.isBlank()) {
                        voice = ""; Prefs.ttsVoice = ""; Speech.settingsChanged(); Speech.preview()
                    }
                }
                items(voices, key = { it.name }) { v ->
                    val country = v.locale.displayCountry.ifBlank { v.locale.country }
                    VoiceRow("Voz ${voices.indexOf(v) + 1} · $country", v.name, voice == v.name) {
                        voice = v.name; Prefs.ttsVoice = v.name; Speech.settingsChanged(); Speech.preview()
                    }
                }
            }
        }
        OutlinedButton(onClick = {
            runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Instalar más voces (ajustes del teléfono)") }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun VoiceRow(title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
