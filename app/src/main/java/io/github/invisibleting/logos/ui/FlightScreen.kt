package io.github.invisibleting.logos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.invisibleting.logos.R
import io.github.invisibleting.logos.audio.Speech
import io.github.invisibleting.logos.data.Prefs
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/*
 * Constelaciones (de Shorekeeper): cada versículo es una constelación. La paloma vuela a la palabra que
 * dice la voz; la palabra crece con luz y luego queda pequeña junto a su estrella, unida a la anterior.
 */

private class Star(val text: String, val from: Int, val x: Float, val y: Float) { var at = -1f; var over = -1f }
private class Figure(val stars: List<Star>, val cx: Float, val cy: Float) { var start = 0f }

private fun ease(x: Float): Float { val k = x.coerceIn(0f, 1f); return if (k < 0.5f) 4 * k * k * k else { val q = -2 * k + 2; 1 - q * q * q / 2 } }
private fun fade(x: Float) = if (x <= 0f) 0f else 1f - exp(-8f * x)
private fun pop(x: Float) = if (x <= 0f) 0f else 1f - exp(-6.5f * x) * (cos(7f * x) + 0.9f * sin(7f * x))

/** Constelaciones, cámara y paloma. Unidades: 540 = ancho de la pantalla. */
private class FlightState {
    val figures = ArrayList<Figure>()
    var time = 0f
    var camX = 0f; var camY = 0f
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    var phase = 0f; var dir = 1f; var pitch = -0.1f
    val trail = ArrayDeque<Offset>()
    private var fromX = 0f; private var fromY = 0f; private var target: Star? = null; private var leftAt = -9f
    private var key = -1L; private var lineAt = 0f; private var first = 0
    private var heading = 0f; private var endX = 0f; private var endY = 0f
    var current = -1

    private fun chart(text: String, seed: Int) {
        val words = Regex("\\S+").findAll(text).map { it.value to it.range.first }.toList()
        if (words.isEmpty()) return
        val parts = (words.size + 7) / 8; val per = (words.size + parts - 1) / parts
        val r = java.util.Random(seed * 7919L + 17)
        words.chunked(per).forEach { ws ->
            if (figures.isNotEmpty()) {
                heading = (heading + (r.nextFloat() - 0.5f) * 2f).coerceIn(-1f, 1f)
                endX += cos(heading) * 520f; endY += sin(heading) * 420f
            }
            val n = ws.size; val spread = min(400f, n * 84f); var yy = 0f
            figures += Figure(ws.mapIndexed { j, (w, at) ->
                val xx = if (n == 1) 0f else -spread / 2 + spread * j / (n - 1) + (r.nextFloat() - 0.5f) * 20f
                yy = (yy + (r.nextFloat() - 0.5f) * 150f).coerceIn(-130f, 130f)
                Star(w, at, endX + xx, endY + yy)
            }, endX, endY)
        }
    }

    fun step(dt: Float) {
        time += dt
        val line = Speech.current
        if (line != null && !Speech.loading) {
            if (Speech.lineKey != key || figures.isEmpty()) {
                key = Speech.lineKey; lineAt = time
                while (figures.size > 6) { figures.removeAt(0); if (current >= 0) current-- }
                figures.lastOrNull()?.stars?.forEach { if (it.at < 0f) it.at = time; if (it.over < 0f) it.over = time }
                val start = figures.size
                chart(line.text, Speech.idx * 31 + Speech.chapter)
                first = start
                if (current < 0 && figures.isNotEmpty()) {
                    current = 0; val s = figures[0].stars[0]
                    x = s.x - 70f; y = s.y - 40f; fromX = x; fromY = y; camX = figures[0].cx; camY = figures[0].cy
                }
            }
            // ¿Qué palabra va diciendo? La voz lo avisa; si no, se calcula por la velocidad.
            var spoken = Speech.wordStart
            if (spoken < 0 && Speech.playing && time - lineAt > 0.9f) spoken = ((time - lineAt - 0.4f) * 14.5f * Prefs.ttsRate).toInt().coerceAtMost(line.text.length - 1)
            if (spoken >= 0) {
                var hit: Star? = null
                for (fi in first until figures.size) for (s in figures[fi].stars) if (s.from <= spoken) {
                    if (s.at < 0f) { s.at = time; if (fi != current) { figures[fi].start = time; current = fi } }
                    hit?.let { if (it.over < 0f) it.over = time }
                    hit = s
                }
                val h = hit
                if (h != null && h !== target) { target = h; fromX = x; fromY = y; leftAt = time }
            }
        }
        val goal = target; val px = x; val py = y
        if (goal != null) {
            val k = ease((time - leftAt) / 0.30f); val far = min(1f, hypot(goal.x - fromX, goal.y - fromY) / 90f)
            x = fromX + (goal.x - fromX) * k; y = fromY + (goal.y - fromY) * k - 40f * sin(PI.toFloat() * k) * far
        }
        if (dt > 0f) { val a = 1f - exp(-dt * 18f); vx += ((x - px) / dt - vx) * a; vy += ((y - py) / dt - vy) * a }
        if (vx > 60f) dir = 1f else if (vx < -60f) dir = -1f
        pitch += ((vy / 900f).coerceIn(-0.45f, 0.45f) - 0.10f - pitch) * (1f - exp(-dt * 10f))
        val moving = min(1f, hypot(vx, vy) / 260f)
        phase += dt * (if (Speech.playing) 5f + 12f * moving else 2.2f)
        trail.addFirst(Offset(x, y)); while (trail.size > 40) trail.removeLast()
        figures.getOrNull(current)?.let { val a = 1f - exp(-dt * 3.4f); camX += (it.cx - camX) * a; camY += (it.cy - camY) * a }
    }
}

/** Pantalla completa: la paloma vuela por las palabras mientras la voz lee. Un toque muestra los controles. */
@Composable
fun FlightScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val view = LocalView.current
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    val st = remember { FlightState() }
    var frame by remember { mutableLongStateOf(0L) }
    var controls by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { val dt = ((it - last) / 1e9f).coerceIn(0f, 0.1f); last = it; st.step(dt); frame = it }
    }
    LaunchedEffect(controls, Speech.playing) { if (controls && Speech.playing) { delay(5000); controls = false } }
    val measurer = rememberTextMeasurer(0)
    Box(Modifier.fillMaxSize().background(Color(0xFF070B1C)).clickable(remember { MutableInteractionSource() }, null) { controls = !controls }) {
        ArtBackground(strong = true)
        Box(Modifier.fillMaxSize().background(Color(0xFF060A1A).copy(alpha = 0.72f)))
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val k = constraints.maxWidth.coerceAtMost((constraints.maxHeight * 0.7f).toInt()) / 540f
            val big = remember(k) { HashMap<String, TextLayoutResult>() }
            val small = remember(k) { HashMap<String, TextLayoutResult>() }
            val bigStyle = remember(k) {
                with(density) { TextStyle(fontFamily = Garamond, fontWeight = FontWeight.Medium, fontSize = (46f * k).toSp(), color = Color(0xFFFFF8E8), shadow = Shadow(GOLD, Offset.Zero, 26f * k)) }
            }
            val smallStyle = remember(k) {
                with(density) { TextStyle(fontFamily = Grotesk, fontWeight = FontWeight.Medium, fontSize = (13f * k).toSp(), color = Color(0xFFE9DDBF)) }
            }
            Canvas(Modifier.fillMaxSize()) {
                frame
                drawFlight(st, k, measurer, big, small, bigStyle, smallStyle)
            }
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(top = 14.dp, start = 40.dp, end = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.width(38.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.35f)))
            Spacer(Modifier.height(14.dp))
            Text("${Speech.bookName} ${Speech.chapter}".uppercase(), style = Type.Strap, color = SOFT.copy(alpha = 0.85f), maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            val line = Speech.current
            Text(
                if (line == null || line.heading) Speech.version else "Versículo ${line.label} · ${Speech.version}",
                Modifier.padding(top = 4.dp), fontFamily = Garamond, fontStyle = FontStyle.Italic, fontSize = 15.sp,
                color = SOFT.copy(alpha = 0.7f), maxLines = 1, textAlign = TextAlign.Center
            )
            if (Speech.loading || Speech.status.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(if (Speech.loading) "Preparando el capítulo…" else Speech.status, color = GOLD_SOFT, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
        }
        AnimatedVisibility(!controls, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
            Text("TOCA PARA VER LOS CONTROLES", Modifier.navigationBarsPadding().padding(horizontal = 32.dp, vertical = 22.dp),
                style = Type.Strap.copy(fontSize = 9.sp), color = SOFT.copy(alpha = 0.55f), maxLines = 1, textAlign = TextAlign.Center)
        }
        AnimatedVisibility(controls, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
            Row(
                Modifier.navigationBarsPadding().padding(bottom = 26.dp).clip(RoundedCornerShape(34.dp))
                    .background(Color(0xFF1F2A60).copy(alpha = 0.78f)).padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                @Composable fun key(icon: Int, label: String, big: Boolean = false, tap: () -> Unit) =
                    IconButton(onClick = tap, modifier = Modifier.size(if (big) 60.dp else 48.dp)) {
                        Icon(painterResource(icon), label, tint = Color.White, modifier = Modifier.size(if (big) 34.dp else 24.dp))
                    }
                key(R.drawable.ic_n_rew, "Versículo anterior") { Speech.skip(-1) }
                key(if (Speech.playing) R.drawable.ic_n_pause else R.drawable.ic_n_play, "Reproducir o pausar", true) { Speech.toggle() }
                key(R.drawable.ic_n_ff, "Versículo siguiente") { Speech.skip(1) }
                key(R.drawable.ic_n_headphones, "Volver al reproductor") { onClose() }
            }
        }
    }
}

private fun DrawScope.drawFlight(
    st: FlightState, k: Float, measurer: TextMeasurer, big: HashMap<String, TextLayoutResult>,
    small: HashMap<String, TextLayoutResult>, bigStyle: TextStyle, smallStyle: TextStyle,
) {
    val t = st.time; val ox = size.width / 2 - st.camX * k; val oy = size.height * 0.48f - st.camY * k
    val line = GOLD_SOFT
    fun at(s: Star) = Offset(ox + s.x * k, oy + s.y * k)
    val cur = st.current
    for (fi in maxOf(0, cur - 3)..cur) {
        val f = st.figures.getOrNull(fi) ?: continue
        val live = fi == cur
        val al = if (live) 1f else (0.30f / (cur - fi) + (if (fi == cur - 1) 0.7f * (1f - fade((t - st.figures[cur].start) * 0.5f)) else 0f)).coerceAtMost(1f)
        val shown = f.stars.filter { it.at >= 0f }
        for (j in 1 until shown.size) {
            val a = at(shown[j - 1]); val b = at(shown[j]); val e = a + (b - a) * fade((t - shown[j].at) * 1.1f)
            drawLine(line.copy(alpha = 0.08f * al), a, e, 6f * k, StrokeCap.Round)
            drawLine(line.copy(alpha = 0.55f * al), a, e, 1.2f * k, StrokeCap.Round)
        }
        for (s in shown) {
            val c = at(s); val over = if (s.over >= 0f) t - s.over else -1f; val gone = if (live) fade(over) else 1f
            star(c, 3.6f * k, Color(0xFFFFF1CF).copy(alpha = (0.75f * al * gone).coerceIn(0f, 1f)))
            if (live && gone < 0.99f) {
                val lay = big.getOrPut(s.text) { measurer.measure(s.text, bigStyle, maxLines = 1, softWrap = false) }
                val fit = min(1f, (size.width - 28f * k) / lay.size.width)
                val z = fit * (0.74f + 0.26f * pop(t - s.at)) * (1f - 0.4f * gone); val hw = lay.size.width * z / 2
                val x = c.x.coerceIn(14f * k + hw, maxOf(14f * k + hw, size.width - 14f * k - hw)); val y = c.y - 84f * k
                withTransform({ translate(x - hw, y - lay.firstBaseline * z); scale(z, z, Offset.Zero) }) {
                    drawText(lay, alpha = (fade((t - s.at) * 1.6f) * (1f - gone)).coerceIn(0f, 1f))
                }
            }
            if (gone > 0.01f) {
                val lay = small.getOrPut(s.text) { measurer.measure(s.text, smallStyle, maxLines = 1, softWrap = false) }
                drawText(lay, topLeft = Offset(c.x + 7f * k, c.y + 5f * k), alpha = (al * gone * 0.92f).coerceIn(0f, 1f))
            }
        }
    }
    if (big.size > 400) big.clear()
    if (small.size > 400) small.clear()
    if (cur < 0) return
    st.trail.forEachIndexed { i, q ->
        if (i > 0 && i % 2 == 0) star(
            Offset(ox + q.x * k + sin(i * 5f + t) * 4f * k, oy + q.y * k + i * 0.6f * k), 1.8f * k * (1f - i / 44f),
            Color(0xFFF3DC9A).copy(alpha = (0.65f * (1f - i / 40f)).coerceIn(0f, 1f))
        )
    }
    val c = Offset(ox + st.x * k, oy + st.y * k)
    drawCircle(Brush.radialGradient(listOf(GOLD.copy(alpha = 0.30f), GOLD.copy(alpha = 0f)), c, 95f * k), 95f * k, c)
    lightDove(Offset(c.x - 6f * k * st.dir, c.y + (2f - 5f * sin(st.phase - 0.6f)) * k), 46f * k, sin(st.phase), st.dir, st.pitch, 1f, true)
}
