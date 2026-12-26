package io.github.invisibleting.logos.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.invisibleting.logos.R
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.glass.backdrop.backdrops.LayerBackdrop
import io.github.invisibleting.logos.glass.backdrop.backdrops.layerBackdrop
import io.github.invisibleting.logos.glass.backdrop.backdrops.rememberLayerBackdrop
import io.github.invisibleting.logos.glass.backdrop.drawBackdrop
import io.github.invisibleting.logos.glass.backdrop.effects.blur
import io.github.invisibleting.logos.glass.backdrop.effects.lens
import io.github.invisibleting.logos.glass.backdrop.effects.vibrancy
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * Fondo vivo y cristal líquido, traídos de Shorekeeper:
 * un cielo azul marino con luz dorada (o crema de día), destellos que brillan, motas de luz que suben,
 * movimiento al inclinar el teléfono, y tarjetas de cristal que difuminan y curvan el fondo (Android 13+).
 */

object Live {
    /** Fondo con cielo y luz detrás de las pantallas. */
    var on by mutableStateOf(Prefs.liveBg)
    /** Destellos y motas que se mueven. */
    var move by mutableStateOf(Prefs.liveMove)
    /** El fondo se mueve un poco al inclinar el teléfono. */
    var tilt by mutableStateOf(Prefs.liveTilt)
    /** Cristal líquido real (Android 13+). */
    var liquid by mutableStateOf(Prefs.liquid)

    fun putOn(v: Boolean) { on = v; Prefs.liveBg = v }
    fun putMove(v: Boolean) { move = v; Prefs.liveMove = v }
    fun putTilt(v: Boolean) { tilt = v; Prefs.liveTilt = v }
    fun putLiquid(v: Boolean) { liquid = v; Prefs.liquid = v }

    // Inclinación suavizada (-1..1).
    var tx by mutableFloatStateOf(0f)
    var ty by mutableFloatStateOf(0f)

    val liquidAvailable: Boolean get() = Build.VERSION.SDK_INT >= 33
}

/** Escucha la inclinación del teléfono mientras el fondo esté en pantalla. */
@Composable
fun TiltListener() {
    if (!Live.on || !Live.tilt) return
    val ctx = LocalContext.current
    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val s = sm.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val l = object : SensorEventListener {
            private var sx = Live.tx
            private var sy = Live.ty
            override fun onSensorChanged(e: SensorEvent) {
                val x = (e.values[0] / 9.81f).coerceIn(-1f, 1f)
                val y = ((e.values[1] / 9.81f) - 0.75f).coerceIn(-1f, 1f)
                sx += (x - sx) * 0.08f
                sy += (y - sy) * 0.08f
                if (abs(sx - Live.tx) > 0.006f || abs(sy - Live.ty) > 0.006f) { Live.tx = sx; Live.ty = sy }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (s != null) sm.registerListener(l, s, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(l) }
    }
}

// ── Cristal ──

/** El fondo que muestrea el cristal. Lo graba [ArtBackground]. */
class GlassSlot(val layer: LayerBackdrop) {
    var active by mutableStateOf(false)
}

val LocalGlass = staticCompositionLocalOf<GlassSlot?> { null }

@Composable
fun GlassScope(content: @Composable () -> Unit) {
    val b = rememberLayerBackdrop()
    val slot = remember(b) { GlassSlot(b) }
    CompositionLocalProvider(LocalGlass provides slot) { content() }
}

/** Superficie translúcida cuando no hay cristal líquido. */
@Composable
fun glassColor(): Color = MaterialTheme.colorScheme.surface.copy(alpha = if (LocalDark.current) 0.62f else 0.74f)

/**
 * Tarjeta de cristal. Con Android 13+ y el cristal líquido encendido, difumina y curva el fondo de verdad,
 * con el canto iluminado; si no, es un panel translúcido con borde fino.
 */
@Composable
fun Modifier.glass(corner: Int = 20, frost: Int = 9, tint: Color? = null): Modifier {
    val shape = RoundedCornerShape(corner.dp)
    val slot = LocalGlass.current
    val dark = LocalDark.current
    if (slot != null && slot.active && Live.on && Live.liquid && corner > 10 && Build.VERSION.SDK_INT >= 33) {
        val d = LocalDensity.current
        val fill = (tint ?: MaterialTheme.colorScheme.surface).copy(alpha = (if (dark) 0.40f else 0.52f) + (if (frost > 9) 0.1f else 0f))
        val scale = 0.33f
        val blurPx = with(d) { frost.dp.toPx() } * scale
        val bandPx = with(d) { 20.dp.toPx() } * scale
        val amountPx = with(d) { 24.dp.toPx() } * scale
        return this.then(remember(slot, corner, frost, fill, d) {
            Modifier.drawBackdrop(
                backdrop = slot.layer, shape = { shape },
                effects = {
                    vibrancy()
                    blur(blurPx)
                    lens(min(bandPx, min(size.width, size.height) / 2f), amountPx, depthEffect = true, chromaticAberration = true)
                },
                onDrawSurface = { drawRect(fill) },
                backdropScale = scale,
            )
        })
    }
    val base = if (Live.on) glassColor() else MaterialTheme.colorScheme.surfaceContainer
    return this.clip(shape).background(tint?.copy(alpha = 0.93f) ?: base)
        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (Live.on) 0.45f else 0.9f), shape)
}

// ── Fondo ──

/** Imagen propia de fondo (res/drawable/fondo.png), si se agrega; si no, el cielo dibujado. */
private fun fondoId(ctx: Context): Int = ctx.resources.getIdentifier("fondo", "drawable", ctx.packageName)

/** Fondo de toda la app. Lo de abajo (quieto) es lo que difumina el cristal; los destellos van encima. */
@Composable
fun ArtBackground(strong: Boolean = false) {
    val bg = MaterialTheme.colorScheme.background
    val dark = LocalDark.current
    val slot = LocalGlass.current
    val ctx = LocalContext.current
    val img = remember { fondoId(ctx) }
    if (slot != null) SideEffect { slot.active = Live.on }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .then(if (slot != null) Modifier.layerBackdrop(slot.layer) else Modifier)
                .background(bg)
        ) {
            if (Live.on) {
                val dens = LocalDensity.current.density
                val m = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = 1.08f; scaleY = 1.08f
                    translationX = -Live.tx * 12f * dens
                    translationY = Live.ty * 12f * dens
                }
                if (img != 0) {
                    Image(painterResource(img), null, m.graphicsLayer { alpha = if (strong) 1f else if (dark) 0.85f else 0.6f },
                        contentScale = ContentScale.Crop)
                } else {
                    Canvas(m) { drawSky(dark) }
                }
                // Degradado que ayuda a leer.
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0f to bg.copy(alpha = if (strong) 0f else 0.05f),
                    0.55f to bg.copy(alpha = if (strong) 0.15f else 0.25f),
                    1f to bg.copy(alpha = if (strong) 0.6f else 0.65f),
                )))
            }
        }
        if (Live.on) {
            TiltListener()
            if (Live.move) LiveLayer(dark)
        }
    }
}

/** Cielo dibujado: azul marino con luz dorada de lo alto (o crema cálido de día). */
private fun DrawScope.drawSky(dark: Boolean) {
    val w = size.width
    val h = size.height
    if (dark) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF15204A), Color(0xFF0B1230), Color(0xFF060A1A)), 0f, h))
        drawRect(Brush.radialGradient(listOf(Color(0xFFE8C46A).copy(alpha = 0.30f), Color(0xFFE8C46A).copy(alpha = 0.06f), Color.Transparent),
            Offset(w * 0.5f, -h * 0.05f), h * 0.75f))
        drawRect(Brush.radialGradient(listOf(Color(0xFF4A63B8).copy(alpha = 0.22f), Color.Transparent), Offset(w * 0.1f, h * 0.75f), w * 0.9f))
    } else {
        drawRect(Brush.verticalGradient(listOf(Color(0xFFFFF7E4), Color(0xFFFBF3E2), Color(0xFFEFE6D2)), 0f, h))
        drawRect(Brush.radialGradient(listOf(Color(0xFFF3D48A).copy(alpha = 0.55f), Color(0xFFF3D48A).copy(alpha = 0.10f), Color.Transparent),
            Offset(w * 0.5f, -h * 0.05f), h * 0.8f))
        drawRect(Brush.radialGradient(listOf(Color(0xFF9FB2E0).copy(alpha = 0.25f), Color.Transparent), Offset(w * 0.1f, h * 0.8f), w * 0.9f))
    }
    // Rayos de luz desde arriba.
    val top = Offset(w * 0.5f, -h * 0.08f)
    val ray = if (dark) Color(0xFFF3DC9A) else Color(0xFFFFFFFF)
    for (i in 0 until 9) {
        val a = (-0.55f + i * 0.14f)
        val len = h * (0.85f + 0.1f * sin(i * 1.7f))
        val spread = 0.035f + 0.01f * cos(i * 2.3f)
        val p = Path().apply {
            moveTo(top.x, top.y)
            lineTo(top.x + sin(a - spread) * len, top.y + cos(a - spread) * len)
            lineTo(top.x + sin(a + spread) * len, top.y + cos(a + spread) * len)
            close()
        }
        drawPath(p, Brush.radialGradient(listOf(ray.copy(alpha = if (dark) 0.10f else 0.22f), Color.Transparent), top, len))
    }
    // Estrellas quietas.
    if (dark) {
        val r = java.util.Random(3)
        repeat(120) {
            val x = r.nextFloat() * w
            val y = r.nextFloat() * h * 0.9f
            drawCircle(Color.White.copy(alpha = 0.15f + r.nextFloat() * 0.45f), (0.6f + r.nextFloat() * 1.2f) * density / 2.6f, Offset(x, y))
        }
    }
}

private class Spark(val x: Float, val y: Float, val size: Float, val speed: Float, val phase: Float)
private class Mote(val x: Float, val y: Float, val size: Float, val speed: Float, val phase: Float)

/** Destellos y motas de luz encima del fondo. Solo se redibuja; no recalcula la pantalla. */
@Composable
fun LiveLayer(dark: Boolean) {
    val sparks = remember { val r = java.util.Random(11); List(26) { Spark(r.nextFloat(), r.nextFloat() * 0.85f, 0.5f + r.nextFloat(), 0.6f + r.nextFloat() * 1.4f, r.nextFloat() * 6.28f) } }
    val motes = remember { val r = java.util.Random(7); List(16) { Mote(r.nextFloat(), r.nextFloat(), 0.6f + r.nextFloat() * 0.9f, 0.01f + r.nextFloat() * 0.02f, r.nextFloat() * 6.28f) } }
    val time = produceState(0f) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { val t = (it - start) / 1_000_000_000f; if (t - value >= 0.031f) value = t }
    }
    val gold = if (dark) Color(0xFFF3DC9A) else Color(0xFFC9A04A)
    Canvas(Modifier.fillMaxSize()) {
        val t = time.value
        val k = if (dark) 1f else 0.75f
        for (s in sparks) {
            val a = ((sin(t * s.speed + s.phase) + 1f) / 2f).let { it * it } * 0.9f * k
            if (a < 0.03f) continue
            val c = Offset(s.x * size.width + Live.tx * 10f, s.y * size.height + Live.ty * 10f)
            star(c, 4.5f * s.size * density / 2.6f, (if (dark) Color.White else gold).copy(alpha = a))
        }
        for (m in motes) {
            val prog = ((m.y - t * m.speed) % 1f + 1f) % 1f
            val x = (m.x + sin(t * 0.4f + m.phase) * 0.05f) * size.width + Live.tx * 22f
            val y = (prog * 1.2f - 0.1f) * size.height + Live.ty * 22f
            val edge = minOf(prog, 1f - prog).coerceIn(0f, 0.15f) / 0.15f
            val r = 3.2f * m.size * density / 2.6f
            val c = Offset(x, y)
            val a = 0.55f * edge * k * (0.6f + 0.4f * sin(t * 1.3f + m.phase))
            drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = a * 0.5f), Color.Transparent), c, r * 5f), r * 5f, c)
            drawCircle(gold.copy(alpha = a), r * 0.55f, c)
        }
    }
}

fun DrawScope.star(c: Offset, r: Float, color: Color) {
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = color.alpha * 0.45f), Color.Transparent), c, r * 3f), r * 3f, c)
    val p = Path().apply {
        moveTo(c.x, c.y - r * 1.6f); lineTo(c.x + r * 0.3f, c.y - r * 0.3f); lineTo(c.x + r * 1.6f, c.y)
        lineTo(c.x + r * 0.3f, c.y + r * 0.3f); lineTo(c.x, c.y + r * 1.6f); lineTo(c.x - r * 0.3f, c.y + r * 0.3f)
        lineTo(c.x - r * 1.6f, c.y); lineTo(c.x - r * 0.3f, c.y - r * 0.3f); close()
    }
    drawPath(p, color)
}

/**
 * Paloma de luz vista de lado, con el ala que aletea. [beat] -1..1 sube y baja el ala;
 * [dir] 1 = mira a la derecha; [pitch] inclina el cuerpo.
 */
fun DrawScope.lightDove(center: Offset, size: Float, beat: Float, dir: Float, pitch: Float, alpha: Float, glow: Boolean = true) {
    if (alpha <= 0.01f) return
    val cream = Color(0xFFFFF8E8).copy(alpha = alpha)
    val gold = Color(0xFFF3DC9A).copy(alpha = alpha)
    if (glow) drawCircle(Brush.radialGradient(listOf(Color(0xFFF3DC9A).copy(alpha = 0.35f * alpha), Color.Transparent), center, size * 2.6f), size * 2.6f, center)
    translate(center.x, center.y) {
        rotate(pitch * 57.3f * dir, Offset.Zero) {
            val s = size
            val f = dir
            // ala lejana
            val farTip = Offset(-0.15f * s * f, -s * (0.55f + 0.5f * beat))
            drawPath(Path().apply {
                moveTo(0.05f * s * f, -0.12f * s)
                quadraticBezierTo(-0.05f * s * f, farTip.y * 0.6f, farTip.x, farTip.y)
                quadraticBezierTo(-0.32f * s * f, -0.2f * s, -0.25f * s * f, -0.05f * s)
                close()
            }, gold.copy(alpha = alpha * 0.55f))
            // cuerpo
            drawPath(Path().apply {
                moveTo(0.62f * s * f, -0.18f * s)                         // pico
                quadraticBezierTo(0.5f * s * f, -0.34f * s, 0.36f * s * f, -0.26f * s)   // cabeza
                quadraticBezierTo(0.2f * s * f, -0.2f * s, -0.15f * s * f, -0.12f * s)   // lomo
                lineTo(-0.62f * s * f, -0.22f * s)                         // cola arriba
                lineTo(-0.58f * s * f, 0.02f * s)                          // cola abajo
                quadraticBezierTo(-0.1f * s * f, 0.18f * s, 0.25f * s * f, 0.04f * s)    // vientre
                quadraticBezierTo(0.45f * s * f, -0.04f * s, 0.62f * s * f, -0.18f * s)
                close()
            }, cream)
            // ala cercana
            val tip = Offset(-0.32f * s * f, -s * (0.75f * beat + 0.05f))
            drawPath(Path().apply {
                moveTo(0.18f * s * f, -0.12f * s)
                quadraticBezierTo(0.05f * s * f, tip.y * 0.7f - 0.1f * s, tip.x, tip.y)
                quadraticBezierTo(-0.32f * s * f, -0.02f * s, -0.12f * s * f, -0.02f * s)
                close()
            }, cream)
            drawCircle(Color(0xFF1F2A44).copy(alpha = alpha), s * 0.03f, Offset(0.44f * s * f, -0.23f * s))
        }
    }
}

/** Botón rápido de día / noche, igual en todas las pantallas. */
@Composable
fun DayNightButton(state: AppState) {
    val dark = LocalDark.current
    IconButton(onClick = {
        state.themeMode = if (dark) 1 else 2
        Prefs.themeMode = state.themeMode
    }) {
        Icon(painterResource(if (dark) R.drawable.ic_sun else R.drawable.ic_moon), if (dark) "Modo día" else "Modo noche")
    }
}
