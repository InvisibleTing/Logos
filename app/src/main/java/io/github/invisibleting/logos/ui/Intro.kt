package io.github.invisibleting.logos.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.em
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * Logos · animación de entrada (3,9 s, toque para saltar), al estilo de la de Rover:
 * 1. en la oscuridad azul marino parpadea una esfera de puntos dorados;
 * 2. crece y se vuelve un marco con la forma del ícono, con doble borde luminoso;
 * 3. dentro, los puntos dibujan el libro abierto y la paloma;
 * 4. los puntos vibran como una onda y la marca se vuelve sólida con resplandor;
 * 5. estallido: estrella, rayos, anillos, chispas;
 * 6. la marca sube y aparece LOGOS con un temblor en capas; un brillo lo recorre.
 */

private const val TOTAL = 3.9f
private val Night = Color(0xFF070B1C)
private val Navy = Color(0xFF1F2A44)
private val Cream = Color(0xFFFBF8F0)
private val GoldWhite = Color(0xFFFFF4D6)
private val GoldLight = Color(0xFFF3DC9A)
private val Gold = Color(0xFFE0B850)
private val GoldDeep = Color(0xFF9C7424)

private fun clamp01(x: Float) = x.coerceIn(0f, 1f)
private fun Color.a(alpha: Float) = copy(alpha = clamp01(alpha))
private fun seg(t: Float, a: Float, b: Float) = clamp01((t - a) / (b - a))
private fun easeOut(x: Float) = 1f - (1f - x).pow(3)
private fun easeInOut(x: Float) = if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f
private fun bell(t: Float, a: Float, m: Float, b: Float) =
    if (t < a || t > b) 0f else if (t < m) (t - a) / (m - a) else 1f - (t - m) / (b - m)

private class Lcg(seed: Long) {
    private var s = seed and 0xFFFFFFFFL
    fun next(): Float {
        s = (s * 1664525L + 1013904223L) and 0xFFFFFFFFL
        return (s.toDouble() / 4294967296.0).toFloat()
    }
}

// Marca en coordenadas de -0.5..0.5 (y hacia abajo).
private val LEFT_PAGE = listOf(
    Offset(-0.02f, 0.10f), Offset(-0.12f, 0.06f), Offset(-0.26f, 0.05f), Offset(-0.40f, 0.08f), Offset(-0.46f, 0.11f),
    Offset(-0.46f, 0.36f), Offset(-0.34f, 0.32f), Offset(-0.20f, 0.32f), Offset(-0.08f, 0.35f), Offset(-0.02f, 0.39f)
)
private val RIGHT_PAGE = LEFT_PAGE.map { Offset(-it.x, it.y) }
private val DOVE = listOf(
    Offset(-0.345f, -0.17f), Offset(-0.3f, -0.205f), Offset(-0.255f, -0.215f), Offset(-0.215f, -0.19f), Offset(-0.16f, -0.17f),
    Offset(-0.11f, -0.3f), Offset(-0.05f, -0.44f), Offset(-0.01f, -0.36f), Offset(0.02f, -0.25f), Offset(0.1f, -0.4f),
    Offset(0.12f, -0.3f), Offset(0.08f, -0.15f), Offset(0.18f, -0.12f), Offset(0.3f, -0.1f), Offset(0.27f, -0.05f),
    Offset(0.32f, -0.01f), Offset(0.14f, -0.03f), Offset(-0.04f, -0.04f), Offset(-0.16f, -0.08f), Offset(-0.24f, -0.13f), Offset(-0.29f, -0.155f)
)
private val SHAPES = listOf(LEFT_PAGE, RIGHT_PAGE, DOVE)

private fun inside(poly: List<Offset>, x: Float, y: Float): Boolean {
    var hit = false
    var j = poly.size - 1
    for (i in poly.indices) {
        val a = poly[i]; val b = poly[j]
        if ((a.y > y) != (b.y > y) && x < (b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x) hit = !hit
        j = i
    }
    return hit
}

private class Model {
    /** x, y, retraso, ángulo, brillo, forma (0..2) */
    val dots: List<FloatArray>
    val sky: List<FloatArray>
    val rays: List<FloatArray>
    val sparks: List<FloatArray>

    init {
        val r = Lcg(31)
        val d = ArrayList<FloatArray>()
        var guard = 0
        while (d.size < 820 && guard++ < 80000) {
            val x = r.next() - 0.5f
            val y = r.next() - 0.5f
            val s = SHAPES.indexOfFirst { inside(it, x, y) }
            if (s >= 0) d += floatArrayOf(x, y, r.next(), r.next() * 6.283f, r.next(), s.toFloat())
        }
        dots = d
        val r1 = Lcg(5)
        sky = List(70) { floatArrayOf(r1.next(), r1.next(), 0.4f + r1.next(), r1.next() * 6.28f, 0.6f + r1.next() * 1.6f) }
        val r2 = Lcg(9)
        rays = List(48) { floatArrayOf(r2.next() * 6.283f, 0.35f + r2.next() * 0.75f, 0.5f + r2.next()) }
        val r3 = Lcg(21)
        sparks = List(22) { floatArrayOf(r3.next() * 6.283f, 0.3f + r3.next() * 0.7f, 0.5f + r3.next(), r3.next() * 6.28f) }
    }
}

private fun DrawScope.sparkle(x: Float, y: Float, r: Float, col: Color, a: Float) {
    if (a <= 0.01f || r <= 0f) return
    val c = Offset(x, y)
    drawCircle(Brush.radialGradient(listOf(col.a(a * 0.5f), col.a(0f)), c, r * 3f), r * 3f, c)
    val k = r * 0.28f
    val l = r * 1.7f
    drawPath(Path().apply {
        moveTo(x, y - l); lineTo(x + k, y - k); lineTo(x + l, y); lineTo(x + k, y + k)
        lineTo(x, y + l); lineTo(x - k, y + k); lineTo(x - l, y); lineTo(x - k, y - k); close()
    }, col.a(a))
}

private fun polyPath(poly: List<Offset>, cx: Float, cy: Float, s: Float) = Path().apply {
    poly.forEachIndexed { i, p -> if (i == 0) moveTo(cx + p.x * s, cy + p.y * s) else lineTo(cx + p.x * s, cy + p.y * s) }
    close()
}

@Composable
fun LogosIntro(onFinished: () -> Unit) {
    val time = remember { Animatable(0f) }
    val model = remember { Model() }
    val measurer = rememberTextMeasurer()
    LaunchedEffect(Unit) {
        time.animateTo(TOTAL, tween((TOTAL * 1000).toInt(), easing = LinearEasing))
        onFinished()
    }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = 1f - seg(time.value, 3.55f, TOTAL) }
            .background(Night)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onFinished)
    ) {
        Canvas(Modifier.fillMaxSize()) { drawIntro(time.value, model, measurer) }
    }
}

private fun DrawScope.drawIntro(t: Float, m: Model, measurer: TextMeasurer) {
    val w = size.width
    val h = size.height
    val u = min(w, h * 0.6f)
    val cx = w / 2
    val rise = u * 0.12f * easeInOut(seg(t, 2.35f, 2.95f))
    val cy = h * 0.44f - rise
    drawRect(Brush.radialGradient(listOf(Navy.a(0.9f), Color.Transparent), Offset(cx, cy), max(w, h) * 0.75f))

    // cielo de destellos
    val skyA = seg(t, 0.05f, 0.8f)
    for (q in m.sky) {
        val tw = 0.5f + 0.5f * sin(t * q[4] * 2 + q[3])
        sparkle(q[0] * w, q[1] * h, q[2] * u * 0.004f, GoldLight, skyA * tw * 0.6f)
    }

    val mark = u * 0.62f
    // 1. esfera de puntos que parpadea
    val sphere = seg(t, 0.1f, 0.5f) * (1 - seg(t, 0.75f, 1.0f))
    if (sphere > 0f) for ((i, d) in m.dots.withIndex()) {
        if (i % 3 != 0) continue
        val r = u * 0.05f * d[4]
        val blink = 0.5f + 0.5f * sin(t * 18 + d[3] * 3)
        drawCircle(GoldWhite.a(sphere * blink), u * 0.003f, Offset(cx + cos(d[3]) * r, cy + sin(d[3]) * r))
    }

    // 2. marco con forma de ícono y doble borde
    val frame = easeOut(seg(t, 0.55f, 1.15f))
    val frameFade = 1f - seg(t, 2.7f, 3.2f) * 0.6f
    if (frame > 0f) {
        val side = mark * 1.25f * frame
        val corner = side * 0.24f
        val tl = Offset(cx - side / 2, cy - side / 2)
        drawRoundRect(Gold.a(0.85f * frame * frameFade), tl, Size(side, side), CornerRadius(corner), style = Stroke(u * 0.006f))
        val in2 = side * 0.06f
        drawRoundRect(
            GoldLight.a(0.45f * frame * frameFade), Offset(tl.x + in2, tl.y + in2), Size(side - 2 * in2, side - 2 * in2),
            CornerRadius(corner * 0.8f), style = Stroke(u * 0.0025f)
        )
        drawRoundRect(
            Brush.radialGradient(listOf(Gold.a(0.12f * frame), Color.Transparent), Offset(cx, cy), side * 0.7f),
            tl, Size(side, side), CornerRadius(corner)
        )
    }

    // 3–4. los puntos dibujan la marca y vibran como una onda
    val form = seg(t, 0.85f, 1.75f)
    val solid = easeOut(seg(t, 1.95f, 2.35f))
    val wave = bell(t, 1.6f, 1.8f, 2.0f)
    if (form > 0f && solid < 1f) for (d in m.dots) {
        val k = easeInOut(clamp01((form - d[2] * 0.3f) / 0.7f))
        val far = u * 0.06f * d[4]
        val sx = cx + cos(d[3]) * far
        val sy = cy + sin(d[3]) * far
        val ripple = wave * u * 0.012f * sin(d[1] * 40f + t * 40f)
        val x = sx * (1 - k) + (cx + d[0] * mark) * k
        val y = sy * (1 - k) + (cy + d[1] * mark) * k + ripple
        val col = if (d[5] == 2f) Cream else if (d[4] > 0.7f) GoldWhite else Gold
        drawCircle(col.a((0.45f + 0.55f * d[4]) * (1 - solid)), u * 0.0034f * (0.6f + d[2]), Offset(x, y))
    }

    // 5. estallido
    val flash = bell(t, 1.85f, 1.98f, 2.45f)
    if (flash > 0f) {
        for (ray in m.rays) {
            val len = u * ray[1] * (0.3f + flash)
            drawLine(
                GoldLight.a(0.55f * flash * ray[2] / 1.5f), Offset(cx, cy),
                Offset(cx + cos(ray[0]) * len, cy + sin(ray[0]) * len), strokeWidth = u * 0.004f * ray[2]
            )
        }
        drawRect(
            Brush.radialGradient(
                0f to GoldWhite.a(flash), 0.3f to Gold.a(0.55f * flash), 1f to GoldDeep.a(0f),
                center = Offset(cx, cy), radius = u * 0.6f * (0.4f + flash)
            )
        )
        sparkle(cx, cy, u * 0.05f * flash, GoldWhite, flash)
    }
    val rings = seg(t, 1.95f, 2.9f)
    if (rings > 0f && rings < 1f) for (k in 0..2) {
        val p = clamp01(rings * 1.3f - k * 0.15f)
        if (p <= 0f) continue
        drawCircle(GoldLight.a(0.5f * (1 - p)), u * (0.15f + 0.6f * easeOut(p)), Offset(cx, cy), style = Stroke(u * 0.003f))
    }
    val fly = seg(t, 2.0f, 3.2f)
    if (fly > 0f) for (s in m.sparks) {
        val dist = easeOut(fly) * u * s[1] * 0.8f
        val tw = 0.6f + 0.4f * abs(cos(t * 9 + s[3]))
        sparkle(cx + cos(s[0]) * dist, cy + sin(s[0]) * dist, u * 0.009f * s[2] * tw, GoldWhite, min(1f, fly * 3) * (1 - fly))
    }

    // marca sólida con resplandor
    if (solid > 0f) {
        val pulse = 1 + 0.035f * sin((t - 1.95f) * 8) * (1 - seg(t, 2.4f, 2.9f))
        val s = mark * (0.95f + 0.05f * solid) * pulse
        drawCircle(Brush.radialGradient(listOf(Gold.a(0.35f * solid), Color.Transparent), Offset(cx, cy), s * 0.75f), s * 0.75f, Offset(cx, cy))
        val gold = Brush.linearGradient(
            0f to GoldDeep.a(solid), 0.5f to GoldLight.a(solid), 1f to GoldDeep.a(solid),
            start = Offset(cx - s * 0.5f, cy), end = Offset(cx + s * 0.5f, cy + s * 0.4f)
        )
        drawPath(polyPath(LEFT_PAGE, cx, cy, s), gold)
        drawPath(polyPath(RIGHT_PAGE, cx, cy, s), gold)
        drawLine(GoldDeep.a(solid), Offset(cx, cy + s * 0.10f), Offset(cx, cy + s * 0.39f), strokeWidth = s * 0.012f)
        for (i in 1..3) {
            val yy = cy + s * (0.13f + i * 0.055f)
            drawLine(GoldDeep.a(0.6f * solid), Offset(cx - s * 0.38f, yy), Offset(cx - s * 0.08f, yy + s * 0.012f), strokeWidth = s * 0.006f)
            drawLine(GoldDeep.a(0.6f * solid), Offset(cx + s * 0.38f, yy), Offset(cx + s * 0.08f, yy + s * 0.012f), strokeWidth = s * 0.006f)
        }
        drawPath(polyPath(DOVE, cx, cy, s), Cream.a(solid))
        // rama de olivo en el pico
        val leaf = Color(0xFF9CC06E).a(solid)
        val x0 = cx - s * 0.33f; val y0 = cy - s * 0.16f
        val x1 = cx - s * 0.41f; val y1 = cy - s * 0.05f
        drawLine(leaf, Offset(x0, y0), Offset(x1, y1), strokeWidth = s * 0.012f)
        for (k in 0..2) {
            val f = 0.3f + k * 0.25f
            val lx = x0 + (x1 - x0) * f
            val ly = y0 + (y1 - y0) * f
            val side = if (k % 2 == 0) 1f else -1f
            drawOval(leaf, Offset(lx + (if (side > 0) 0f else -s * 0.035f), ly - s * 0.008f), Size(s * 0.035f, s * 0.016f))
        }
    }

    // 6. el nombre, con temblor en capas y un brillo que lo recorre
    val name = seg(t, 2.45f, 2.95f)
    if (name > 0f) {
        val fs = u * 0.16f
        val style = TextStyle(
            fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = fs.toSp(),
            letterSpacing = 0.14.em, shadow = Shadow(Gold.a(0.6f), Offset.Zero, u * 0.03f)
        )
        val lay = measurer.measure("LOGOS", style)
        val tw = lay.size.width - fs * 0.14f
        val left = cx - tw / 2
        val top = cy + mark * 0.62f + u * 0.06f
        val glitch = (1 - seg(t, 2.55f, 3.05f)) * name
        if (glitch > 0.02f) {
            val j = u * 0.012f * glitch
            drawText(lay, color = Color(0xFF7FB2FF).a(0.5f * glitch), topLeft = Offset(left - j * sin(t * 61), top + j * 0.3f))
            drawText(lay, color = Color(0xFFFF9C7A).a(0.45f * glitch), topLeft = Offset(left + j * cos(t * 53), top - j * 0.3f))
        }
        val sh = -0.4f + 1.8f * seg(t, 2.85f, 3.5f)
        clipRect(left - fs * 0.2f, top - fs * 0.3f, left - fs * 0.2f + (tw + fs * 0.4f) * easeInOut(name), top + lay.size.height + fs * 0.3f) {
            drawText(
                lay, topLeft = Offset(left, top), brush = Brush.linearGradient(
                    0f to GoldDeep, clamp01(sh - 0.14f) to Gold, clamp01(sh) to GoldWhite,
                    clamp01(sh + 0.14f) to Gold, 1f to GoldDeep,
                    start = Offset(left, top), end = Offset(left + tw, top + fs)
                )
            )
        }
        val sub = seg(t, 2.9f, 3.3f)
        if (sub > 0f) {
            val ss = u * 0.032f
            val sl = measurer.measure("LA PALABRA, SIEMPRE CONTIGO", TextStyle(fontWeight = FontWeight.SemiBold, fontSize = ss.toSp(), letterSpacing = 0.3.em, color = GoldLight))
            drawText(sl, topLeft = Offset(cx - (sl.size.width - ss * 0.3f) / 2, top + lay.size.height + u * 0.02f), alpha = 0.85f * sub)
        }
    }
}

@Suppress("unused")
private const val PI_F = PI.toFloat()
