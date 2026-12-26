package io.github.invisibleting.logos.ui.intro

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.em
import io.github.invisibleting.logos.R
import io.github.invisibleting.logos.ui.theme.SerifLectura
import io.github.invisibleting.logos.ui.theme.SerifTitulos
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Logos · animación de entrada (3,9 s, toque para saltar). Misma matemática que tools/intro_preview.html:
 * 1. en la oscuridad aparece una esfera de puntos dorados que parpadean;
 * 2. crece y se vuelve el marco del ícono, con doble borde luminoso;
 * 3. los puntos dibujan la paloma y el libro;
 * 4. vibran como una onda y la marca se vuelve sólida con resplandor;
 * 5. estallido: estrella, rayos, anillos, chispas y destellos;
 * 6. la marca sube y aparece «Logos» con un temblor en capas; luego un brillo lo recorre.
 */

private const val TOTAL = 3.9f
private const val N_PUNTOS = 700

private val NocheDentro = Color(14, 30, 70)
private val NocheFuera = Color(3, 8, 26)
private val Oro = Color(217, 179, 106)
private val OroClaro = Color(242, 221, 164)
private val Crema = Color(255, 244, 220)
private val OroOscuro = Color(150, 112, 52)
private val Blanco = Color(255, 255, 248)

private fun clamp01(x: Float) = x.coerceIn(0f, 1f)
private fun Color.a(alpha: Float) = copy(alpha = clamp01(alpha))
private fun seg(t: Float, a: Float, b: Float) = clamp01((t - a) / (b - a))
private fun easeOut(x: Float) = 1f - (1f - x).pow(3)
private fun easeInOut(x: Float) = if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f
private fun bell(t: Float, a: Float, m: Float, b: Float) =
    if (t < a || t > b) 0f else if (t < m) (t - a) / (m - a) else 1f - (t - m) / (b - m)

/** Generador repetible, el mismo que en la vista previa. */
private class Lcg(seed: Long) {
    private var s = seed and 0xFFFFFFFFL
    fun next(): Float {
        s = (s * 1664525L + 1013904223L) and 0xFFFFFFFFL
        return (s.toDouble() / 4294967296.0).toFloat()
    }
}

private class Punto(
    val mx: Float, val my: Float, val th: Float, val ph: Float,
    val p: Float, val d: Float, val b: Float, val tw: Float,
)

private class Modelo(bmp: Bitmap) {
    val imagen: ImageBitmap = bmp.asImageBitmap()
    val aspecto = bmp.width.toFloat() / bmp.height
    val puntos: List<Punto>
    val rayos: List<FloatArray>
    val chispas: List<FloatArray>
    val destellos: List<FloatArray>
    val cielo: List<FloatArray>

    init {
        val r = Lcg(2024)
        val lista = ArrayList<Punto>(N_PUNTOS)
        var guardia = 0
        while (lista.size < N_PUNTOS && guardia++ < 400_000) {
            val px = floor(r.next() * bmp.width).toInt().coerceIn(0, bmp.width - 1)
            val py = floor(r.next() * bmp.height).toInt().coerceIn(0, bmp.height - 1)
            if ((bmp.getPixel(px, py) ushr 24) > 140) {
                lista += Punto(
                    mx = (px.toFloat() / bmp.width - 0.5f) * aspecto,
                    my = py.toFloat() / bmp.height - 0.5f,
                    th = r.next() * 6.283f,
                    ph = acos(2f * r.next() - 1f),
                    p = r.next(), d = r.next(), b = r.next(), tw = r.next() * 6.28f,
                )
            }
        }
        puntos = lista
        val r2 = Lcg(77)
        rayos = List(48) { floatArrayOf(r2.next() * 6.283f, 0.35f + r2.next() * 0.7f, 0.5f + r2.next()) }
        val r3 = Lcg(31)
        chispas = List(36) { floatArrayOf(r3.next() * 6.283f, 0.3f + r3.next() * 0.55f, 0.5f + r3.next(), r3.next() * 6.28f) }
        val r4 = Lcg(9)
        destellos = List(30) { floatArrayOf(r4.next() * 2 - 1, r4.next() * 2 - 1, 0.5f + r4.next(), r4.next() * 6.28f, r4.next() * 0.5f) }
        val r5 = Lcg(5)
        cielo = List(60) { floatArrayOf(r5.next(), r5.next(), 0.4f + r5.next(), r5.next() * 6.28f, 0.6f + r5.next() * 1.6f) }
    }
}

@OptIn(ExperimentalTextApi::class)
@Composable
fun Intro(alTerminar: () -> Unit) {
    val context = LocalContext.current
    val modelo = remember {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        Modelo(BitmapFactory.decodeResource(context.resources, R.drawable.marca_logos, opts))
    }
    val tiempo = remember { Animatable(0f) }
    val medidor = rememberTextMeasurer()

    LaunchedEffect(Unit) {
        tiempo.animateTo(TOTAL, tween((TOTAL * 1000).toInt(), easing = LinearEasing))
        alTerminar()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - seg(tiempo.value, 3.6f, TOTAL) }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = alTerminar,
            )
    ) {
        Canvas(Modifier.fillMaxSize()) { dibujar(tiempo.value, modelo, medidor) }
    }
}

private fun DrawScope.destello(x: Float, y: Float, r: Float, col: Color, a: Float) {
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

private fun marco(cx: Float, cy: Float, f: Float): Path = Path().apply {
    val h = f / 2
    addRoundRect(RoundRect(cx - h, cy - h, cx + h, cy + h, CornerRadius(f * 0.22f)))
}

@OptIn(ExperimentalTextApi::class)
private fun DrawScope.dibujar(t: Float, m: Modelo, medidor: TextMeasurer) {
    val w = size.width
    val h = size.height
    val u = min(w, h * 0.6f)
    val cx = w / 2
    val cy = h * 0.44f

    // fondo
    drawRect(Brush.radialGradient(listOf(NocheDentro, NocheFuera), Offset(cx, cy), max(w, h) * 0.75f))

    val cieloA = seg(t, 0.1f, 1.0f) * (1 - 0.5f * seg(t, 2.4f, 3.2f))
    for (q in m.cielo) {
        destello(q[0] * w, q[1] * h, q[2] * u * 0.004f, OroClaro, cieloA * (0.5f + 0.5f * sin(t * q[4] * 2 + q[3])) * 0.6f)
    }

    val f = u * 0.78f
    val altoMarca = f * 0.60f
    val sube = easeInOut(seg(t, 2.75f, 3.35f))
    val by = cy - u * 0.16f * sube
    val marcoPath = marco(cx, cy, f)
    val medida = PathMeasure().apply { setPath(marcoPath, false) }
    val largo = medida.length

    // 1-3. puntos: esfera → marco → marca; 4. resonancia
    val aparece = easeOut(seg(t, 0.0f, 0.45f))
    val crece = easeInOut(seg(t, 0.45f, 0.85f))
    val aMarco = easeInOut(seg(t, 0.75f, 1.25f))
    val solida = easeOut(seg(t, 2.15f, 2.5f))
    val radioEsfera = u * (0.035f + 0.08f * crece) * aparece
    val giro = t * 1.6f
    if (solida < 1f) for (d in m.puntos) {
        val sx = cx + radioEsfera * sin(d.ph) * cos(d.th + giro)
        val sy = cy + radioEsfera * cos(d.ph)
        val prof = 0.55f + 0.45f * sin(d.ph) * sin(d.th + giro)
        val fp = medida.getPosition(((d.p + t * 0.04f) % 1f) * largo)
        val k = easeInOut(clamp01((seg(t, 1.2f, 2.0f) - d.d * 0.3f) / 0.7f))
        val mx = cx + d.mx * altoMarca
        val my = cy + d.my * altoMarca
        var x = sx + (fp.x - sx) * aMarco
        var y = sy + (fp.y - sy) * aMarco
        x += (mx - x) * k
        y += (my - y) * k
        val res = bell(t, 1.85f, 2.15f, 2.5f)
        y += sin(d.mx * 16 - t * 22) * u * 0.012f * res
        x += cos(d.my * 14 - t * 18) * u * 0.004f * res
        val tw = 0.55f + 0.45f * sin(t * 9 + d.tw)
        val alfa = (0.4f + 0.6f * d.b) * tw * aparece * (1 - solida) * (if (aMarco > 0f) 1f else prof)
        drawCircle(if (d.b > 0.75f) Crema.a(alfa) else Oro.a(alfa), u * 0.0032f * (0.6f + d.b), Offset(x, y))
    }

    // 2. doble borde luminoso
    val borde = easeInOut(seg(t, 0.95f, 1.5f))
    val marcoFuera = 1 - seg(t, 2.7f, 3.1f)
    if (borde > 0f && marcoFuera > 0f) {
        val capas = listOf(
            floatArrayOf(0f, 0.022f, 0.08f), floatArrayOf(0f, 0.012f, 0.18f), floatArrayOf(0f, 0.0045f, 0.95f),
            floatArrayOf(-0.045f, 0.016f, 0.06f), floatArrayOf(-0.045f, 0.008f, 0.14f), floatArrayOf(-0.045f, 0.0028f, 0.75f),
        )
        for (c in capas) {
            val path = marco(cx, cy, f * (1 + c[0]))
            val pm = PathMeasure().apply { setPath(path, false) }
            val trozo = Path()
            pm.getSegment(0f, pm.length * borde, trozo, true)
            drawPath(
                trozo, (if (c[0] == 0f) OroClaro else Oro).a(c[2] * marcoFuera),
                style = Stroke(width = u * c[1], cap = StrokeCap.Round)
            )
        }
        if (borde < 1f) {
            val p = medida.getPosition(largo * borde * 0.999f)
            destello(p.x, p.y, u * 0.016f, Crema, 1f)
        }
    }

    // 4. la marca se vuelve sólida con resplandor
    if (solida > 0f) {
        val pulso = 1 + 0.035f * sin((t - 2.15f) * 9) * (1 - seg(t, 2.6f, 3.2f))
        val mh = altoMarca * (0.96f + 0.04f * solida) * pulso
        val mw = mh * m.aspecto
        val c = Offset(cx, by)
        drawCircle(
            Brush.radialGradient(
                0f to Oro.a(0.40f * solida), 0.5f to Oro.a(0.14f * solida), 1f to Oro.a(0f),
                center = c, radius = mw * 0.75f
            ), mw * 0.75f, c
        )
        drawImage(
            m.imagen,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(m.imagen.width, m.imagen.height),
            dstOffset = IntOffset((cx - mw / 2).roundToInt(), (by - mh / 2).roundToInt()),
            dstSize = IntSize(mw.roundToInt(), mh.roundToInt()),
            alpha = solida,
        )
    }

    // 5. estallido
    val flash = bell(t, 2.3f, 2.45f, 2.95f)
    if (flash > 0f) {
        for (r in m.rayos) {
            val len = u * r[1] * (0.25f + flash)
            drawLine(
                OroClaro.a(0.5f * flash * r[2] / 1.5f), Offset(cx, by),
                Offset(cx + cos(r[0]) * len, by + sin(r[0]) * len), strokeWidth = u * 0.0035f * r[2]
            )
        }
        drawRect(
            Brush.radialGradient(
                0f to Crema.a(0.95f * flash), 0.3f to Oro.a(0.5f * flash), 1f to OroOscuro.a(0f),
                center = Offset(cx, by), radius = u * 0.55f * (0.4f + flash)
            )
        )
        destello(cx, by, u * 0.09f * flash, Crema, flash)
    }
    for (i in 0 until 3) {
        val q = seg(t, 2.38f + i * 0.12f, 3.15f + i * 0.12f)
        if (q > 0f && q < 1f) {
            drawCircle(
                OroClaro.a(0.55f * (1 - q)), u * (0.12f + 0.75f * easeOut(q)), Offset(cx, by),
                style = Stroke(u * 0.004f * (1 - q) + 0.5f)
            )
        }
    }
    val vuelo = seg(t, 2.4f, 3.4f)
    if (vuelo > 0f && vuelo < 1f) for (s in m.chispas) {
        val dist = easeOut(vuelo) * u * s[1] * 1.1f
        val x = cx + cos(s[0]) * dist
        val y = by + sin(s[0]) * dist + vuelo * vuelo * u * 0.05f
        val cola = u * 0.05f * (1 - vuelo)
        drawLine(OroClaro.a(0.6f * (1 - vuelo)), Offset(x, y), Offset(x - cos(s[0]) * cola, y - sin(s[0]) * cola), strokeWidth = u * 0.003f)
        destello(x, y, u * 0.008f * s[2] * (0.6f + 0.4f * abs(cos(t * 9 + s[3]))), Crema, 1 - vuelo)
    }
    val brillos = seg(t, 2.45f, 2.7f) * (1 - seg(t, 3.3f, 3.75f))
    if (brillos > 0f) for (q in m.destellos) {
        val a = brillos * max(0f, sin((t - 2.45f - q[4]) * 7 + q[3]))
        destello(cx + q[0] * u * 0.55f, by + q[1] * u * 0.45f, u * 0.012f * q[2], Crema, a)
    }

    // 6. el nombre con temblor de distorsión en capas y un brillo que lo recorre
    val nombre = seg(t, 2.95f, 3.25f)
    if (nombre > 0f) {
        val fs = u * 0.22f
        val estilo = TextStyle(fontFamily = SerifTitulos, fontWeight = FontWeight.Bold, fontSize = fs.toSp())
        val lay: TextLayoutResult = medidor.measure("Logos", estilo)
        val ty = by + altoMarca * 0.5f + u * 0.27f
        val izq = cx - lay.size.width / 2f
        val arriba = ty - lay.firstBaseline
        val temblor = 1 - seg(t, 3.05f, 3.4f)
        if (temblor > 0f) {
            val r = Lcg(floor(t * 30).toLong() + 7)
            val capas = listOf(OroOscuro to -1f, OroClaro to 1f, Oro to 0f)
            for ((col, dir) in capas) {
                val dx = (r.next() * 2 - 1) * u * 0.03f * temblor + dir * u * 0.012f * temblor
                val dy = (r.next() * 2 - 1) * u * 0.006f * temblor
                drawText(lay, color = col, topLeft = Offset(izq + dx, arriba + dy), alpha = clamp01(0.55f * nombre * temblor))
            }
        }
        val sh = -0.4f + 1.8f * seg(t, 3.25f, 3.75f)
        val conSombra = medidor.measure(
            "Logos", estilo.copy(shadow = Shadow(Oro.a(0.7f), Offset.Zero, u * 0.035f))
        )
        drawText(
            conSombra,
            brush = Brush.linearGradient(
                0f to OroClaro,
                clamp01(sh - 0.14f) to OroClaro,
                clamp01(sh) to Blanco,
                clamp01(sh + 0.14f) to OroClaro,
                1f to OroClaro,
                start = Offset(izq, arriba), end = Offset(izq + lay.size.width, arriba + lay.size.height),
            ),
            topLeft = Offset(izq, arriba),
            alpha = clamp01(nombre * (1 - 0.6f * temblor)),
        )
        val sub = seg(t, 3.2f, 3.55f)
        if (sub > 0f) {
            val ss = u * 0.034f
            val sl = medidor.measure(
                "BIBLIA Y DICCIONARIO",
                TextStyle(fontFamily = SerifLectura, fontWeight = FontWeight.Bold, fontSize = ss.toSp(), letterSpacing = 0.35.em)
            )
            drawText(
                sl, color = OroClaro,
                topLeft = Offset(cx - (sl.size.width - ss * 0.35f) / 2, ty + u * 0.085f - sl.firstBaseline),
                alpha = 0.8f * sub,
            )
        }
    }
}

