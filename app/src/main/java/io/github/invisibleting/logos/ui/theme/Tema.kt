package io.github.invisibleting.logos.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import io.github.invisibleting.logos.R
import io.github.invisibleting.logos.data.Prefs

/** Serif de los títulos (Crimson Pro, licencia OFL), incluida en la app. */
val SerifTitulos = FontFamily(Font(R.font.crimson_bold, FontWeight.Bold))

/** Serif de lectura (Lora, licencia OFL). */
val SerifLectura = FontFamily(
    Font(R.font.lora_regular, FontWeight.Normal),
    Font(R.font.lora_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.lora_bold, FontWeight.Bold),
)

/** Oro del ícono: se usa en detalles (números de versículo, bordes, la marca). */
val Oro = Color(0xFFC9A253)
val OroClaro = Color(0xFFF2DDA4)
val MarinoNoche = Color(0xFF081333)

data class Paleta(
    val nombre: String,
    val muestra: Color,
    val dia: Color, val diaCont: Color, val diaOnCont: Color,
    val noche: Color, val nocheOn: Color, val nocheCont: Color, val nocheOnCont: Color,
)

val Paletas = listOf(
    Paleta("Logos", Color(0xFF1F3A75),
        Color(0xFF1F3A75), Color(0xFFDCE4FA), Color(0xFF0A1D45),
        Color(0xFFB5C7F5), Color(0xFF0B214F), Color(0xFF243E78), Color(0xFFDCE4FA)),
    Paleta("Pergamino", Color(0xFF7A4E22),
        Color(0xFF7A4E22), Color(0xFFF5DFC4), Color(0xFF2C1600),
        Color(0xFFE8BE8C), Color(0xFF452B0C), Color(0xFF5C3A15), Color(0xFFF5DFC4)),
    Paleta("Quetzal", Color(0xFF0E7A66),
        Color(0xFF0E7A66), Color(0xFFBDEFE2), Color(0xFF00201A),
        Color(0xFF7FD8C3), Color(0xFF00382E), Color(0xFF005143), Color(0xFFBDEFE2)),
    Paleta("Rubí", Color(0xFFA3284A),
        Color(0xFFA3284A), Color(0xFFFFD9DF), Color(0xFF3F0016),
        Color(0xFFFFB1C0), Color(0xFF5F0A24), Color(0xFF7A1233), Color(0xFFFFD9DF)),
    Paleta("Lavanda", Color(0xFF6750A4),
        Color(0xFF6750A4), Color(0xFFEADDFF), Color(0xFF21005D),
        Color(0xFFCFBCFF), Color(0xFF381E72), Color(0xFF4F378B), Color(0xFFEADDFF)),
    Paleta("Medianoche", Color(0xFF3A56C8),
        Color(0xFF3A56C8), Color(0xFFDDE1FF), Color(0xFF00105C),
        Color(0xFFB8C4FF), Color(0xFF00218F), Color(0xFF1F3AA8), Color(0xFFDDE1FF)),
)

private fun esquemaDia(p: Paleta): ColorScheme = lightColorScheme(
    primary = p.dia,
    onPrimary = Color.White,
    primaryContainer = p.diaCont,
    onPrimaryContainer = p.diaOnCont,
    secondary = Color(0xFF85652A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E3BF),
    onSecondaryContainer = Color(0xFF2E2205),
    tertiary = Color(0xFF5B6478),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDFE3F0),
    onTertiaryContainer = Color(0xFF181C28),
    background = Color(0xFFFBF8F0),
    onBackground = Color(0xFF1C1B1A),
    surface = Color(0xFFFBF8F0),
    onSurface = Color(0xFF1C1B1A),
    surfaceVariant = Color(0xFFEDE6D6),
    onSurfaceVariant = Color(0xFF4D473C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F1E5),
    surfaceContainer = Color(0xFFF1EBDD),
    surfaceContainerHigh = Color(0xFFEBE4D4),
    surfaceContainerHighest = Color(0xFFE5DDCB),
    outline = Color(0xFF8A8270),
    outlineVariant = Color(0xFFD8CFBA),
)

/** Quetzal: la noche es violeta casi negro, nunca negro puro. */
private fun esquemaNoche(p: Paleta): ColorScheme = darkColorScheme(
    primary = p.noche,
    onPrimary = p.nocheOn,
    primaryContainer = p.nocheCont,
    onPrimaryContainer = p.nocheOnCont,
    secondary = Color(0xFFE2C07A),
    onSecondary = Color(0xFF3F2E05),
    secondaryContainer = Color(0xFF574316),
    onSecondaryContainer = Color(0xFFF3E3BF),
    tertiary = Color(0xFFC2C7DA),
    onTertiary = Color(0xFF2B3040),
    tertiaryContainer = Color(0xFF414658),
    onTertiaryContainer = Color(0xFFDFE3F0),
    background = Color(0xFF0F0E17),
    onBackground = Color(0xFFE7E3EE),
    surface = Color(0xFF0F0E17),
    onSurface = Color(0xFFE7E3EE),
    surfaceVariant = Color(0xFF2A2836),
    onSurfaceVariant = Color(0xFFC9C4D4),
    surfaceContainerLowest = Color(0xFF0A0911),
    surfaceContainerLow = Color(0xFF15141F),
    surfaceContainer = Color(0xFF1B1A27),
    surfaceContainerHigh = Color(0xFF23212F),
    surfaceContainerHighest = Color(0xFF2B2938),
    outline = Color(0xFF8E899B),
    outlineVariant = Color(0xFF3A3747),
)

private val tipografia = Typography().run {
    fun TextStyle.serif() = copy(fontFamily = SerifTitulos, fontWeight = FontWeight.Bold)
    copy(
        displayLarge = displayLarge.serif(),
        displayMedium = displayMedium.serif(),
        displaySmall = displaySmall.serif(),
        headlineLarge = headlineLarge.serif(),
        headlineMedium = headlineMedium.serif(),
        headlineSmall = headlineSmall.serif(),
        titleLarge = titleLarge.serif(),
    )
}

@Composable
fun temaOscuro(): Boolean = when (Prefs.tema) {
    Prefs.TEMA_CLARO -> false
    Prefs.TEMA_OSCURO -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun LogosTema(content: @Composable () -> Unit) {
    val oscuro = temaOscuro()
    val p = Paletas.getOrElse(Prefs.paleta) { Paletas[0] }
    val esquema = if (oscuro) esquemaNoche(p) else esquemaDia(p)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !oscuro
                isAppearanceLightNavigationBars = !oscuro
            }
        }
    }
    MaterialTheme(colorScheme = esquema, typography = tipografia, content = content)
}

/** Colores de subrayado: 1 amarillo, 2 verde, 3 azul, 4 rosa, 5 naranja. */
fun colorSubrayado(n: Int, oscuro: Boolean): Color = when (n) {
    1 -> if (oscuro) Color(0x66E9C64A) else Color(0x80FFE27A)
    2 -> if (oscuro) Color(0x6656B884) else Color(0x80A8E6B8)
    3 -> if (oscuro) Color(0x665E8EE0) else Color(0x80A9C8FF)
    4 -> if (oscuro) Color(0x66D9709C) else Color(0x80FFB8D2)
    5 -> if (oscuro) Color(0x66E08A4A) else Color(0x80FFC79A)
    else -> Color.Transparent
}

val NombresColores = listOf("Amarillo", "Verde", "Azul", "Rosa", "Naranja")
