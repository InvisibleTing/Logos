package io.github.invisibleting.logos.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import io.github.invisibleting.logos.R
import java.io.File

object Compartir {

    fun copiar(context: Context, texto: String, aviso: String = "Copiado") {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Logos", texto))
        Toast.makeText(context, aviso, Toast.LENGTH_SHORT).show()
    }

    /** Abre un enlace en YouVersion, si está instalada, o en el navegador. */
    fun abrir(context: Context, url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Toast.makeText(context, "No encontré una app para abrir el enlace", Toast.LENGTH_SHORT).show() }
    }

    fun texto(context: Context, texto: String) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
        context.startActivity(Intent.createChooser(i, "Compartir").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Arma una imagen 1080×1350 con el versículo, al estilo del ícono, y la comparte. */
    fun imagen(context: Context, texto: String, referencia: String, version: String) {
        val archivo = runCatching { crearImagen(context, texto, referencia, version) }.getOrElse {
            Toast.makeText(context, "No se pudo crear la imagen", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.archivos", archivo)
        val i = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "$referencia ($version)")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(i, "Compartir imagen").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun crearImagen(context: Context, texto: String, referencia: String, version: String): File {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val oro = 0xFFD9B36A.toInt()
        val oroClaro = 0xFFF2DDA4.toInt()
        val crema = 0xFFFFF4DC.toInt()

        // fondo azul marino con luz arriba, como el ícono
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFF0E2A63.toInt(), 0xFF040E2B.toInt(), Shader.TileMode.CLAMP)
        })
        c.drawCircle(w / 2f, h * 0.18f, w * 0.75f, Paint().apply {
            shader = RadialGradient(w / 2f, h * 0.18f, w * 0.75f, 0x332F5BB0, 0x002F5BB0, Shader.TileMode.CLAMP)
        })
        // marco dorado doble
        val borde = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = oro; strokeWidth = 3f }
        c.drawRoundRect(RectF(48f, 48f, w - 48f, h - 48f), 36f, 36f, borde)
        borde.alpha = 110; borde.strokeWidth = 1.5f
        c.drawRoundRect(RectF(64f, 64f, w - 64f, h - 64f), 28f, 28f, borde)

        // marca
        val opts = BitmapFactory.Options().apply { inScaled = false }
        BitmapFactory.decodeResource(context.resources, R.drawable.marca_logos, opts)?.let { marca ->
            val mw = 300
            val mh = (mw * marca.height / marca.width.toFloat()).toInt()
            c.drawBitmap(marca, Rect(0, 0, marca.width, marca.height), Rect((w - mw) / 2, 120, (w + mw) / 2, 120 + mh), Paint(Paint.FILTER_BITMAP_FLAG))
        }

        // texto del versículo, ajustando el tamaño para que quepa
        val italica = ResourcesCompat.getFont(context, R.font.lora_italic) ?: Typeface.SERIF
        val titulos = ResourcesCompat.getFont(context, R.font.crimson_bold) ?: Typeface.SERIF
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = crema; typeface = italica }
        val anchoTexto = w - 200
        var tam = 64f
        var layout: StaticLayout
        val cuerpo = "“${texto.trim()}”"
        while (true) {
            tp.textSize = tam
            layout = StaticLayout.Builder.obtain(cuerpo, 0, cuerpo.length, tp, anchoTexto)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.25f)
                .build()
            if (layout.height <= 640 || tam <= 30f) break
            tam -= 3f
        }
        val zonaArriba = 380f
        val zonaAbajo = h - 300f
        val y0 = zonaArriba + ((zonaAbajo - zonaArriba) - layout.height) / 2f
        c.save()
        c.translate(100f, y0)
        layout.draw(c)
        c.restore()

        // referencia
        val ref = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = oroClaro; typeface = titulos; textSize = 58f; textAlign = Paint.Align.CENTER
        }
        val yRef = y0 + layout.height + 110f
        c.drawText(referencia, w / 2f, yRef, ref)
        val linea = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = oro; strokeWidth = 2f }
        c.drawLine(w / 2f - 160f, yRef + 36f, w / 2f - 30f, yRef + 36f, linea)
        c.drawLine(w / 2f + 30f, yRef + 36f, w / 2f + 160f, yRef + 36f, linea)
        c.drawCircle(w / 2f, yRef + 36f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = oro })

        // pie
        val pie = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = oro; typeface = titulos; textSize = 34f; textAlign = Paint.Align.CENTER; letterSpacing = 0.12f
        }
        c.drawText("Logos · $version", w / 2f, h - 96f, pie)

        val dir = File(context.cacheDir, "compartir").apply { mkdirs() }
        val f = File(dir, "versiculo.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return f
    }
}
