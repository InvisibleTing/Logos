package io.github.invisibleting.logos.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Temas como datos (Quetzal Design System): cada paleta cambia solo los colores de marca;
 * el resto se deriva. «Logos» combina con el ícono: azul marino, dorado y crema.
 */
data class Pal(
    val id: String, val name: String,
    val primaryL: Color, val primaryD: Color,
    val accentL: Color, val accentD: Color,
    val bgL: Color, val bgD: Color, val surfaceD: Color,
    val outlineL: Color, val outlineD: Color,
)

val Palettes = listOf(
    Pal("logos", "Logos", Color(0xFF1F3A68), Color(0xFFE8C46A), Color(0xFFB38600), Color(0xFFF2C14E),
        Color(0xFFFBF8F0), Color(0xFF0B1024), Color(0xFF151C3A), Color(0xFFDDD5C0), Color(0xFF2B3566)),
    Pal("quetzal", "Quetzal", Color(0xFF0E8A75), Color(0xFF4FD8B0), Color(0xFFB38600), Color(0xFFF2C14E),
        Color(0xFFF2FBF8), Color(0xFF080722), Color(0xFF121040), Color(0xFFBFDDD6), Color(0xFF2D2F78)),
    Pal("sepia", "Sepia", Color(0xFF8A5A2B), Color(0xFFD9B98C), Color(0xFF9C6B30), Color(0xFFE0B97A),
        Color(0xFFF7F0E4), Color(0xFF17120C), Color(0xFF241C13), Color(0xFFE0D3BD), Color(0xFF3D3222)),
    Pal("bosque", "Bosque", Color(0xFF2E7D4F), Color(0xFFA8DDB8), Color(0xFFB8860B), Color(0xFFE0B84C),
        Color(0xFFF1F8F3), Color(0xFF101713), Color(0xFF1A241E), Color(0xFFC8DFCF), Color(0xFF2C3D33)),
    Pal("rubi", "Rubí", Color(0xFFB3304F), Color(0xFFFF9DB0), Color(0xFFB8860B), Color(0xFFF2C14E),
        Color(0xFFFCF3F5), Color(0xFF1A1013), Color(0xFF281A1F), Color(0xFFEDCDD5), Color(0xFF432A31)),
    Pal("medianoche", "Medianoche", Color(0xFF3A56C8), Color(0xFF8FA8FF), Color(0xFF5B6FD0), Color(0xFFA5B4FF),
        Color(0xFFF3F5FD), Color(0xFF000000), Color(0xFF10131F), Color(0xFFCCD3F2), Color(0xFF262C45)),
)

fun palette(id: String) = Palettes.firstOrNull { it.id == id } ?: Palettes.first()

fun scheme(p: Pal, dark: Boolean): ColorScheme = if (dark) {
    val ink = Color(0xFFEDEBE4)
    darkColorScheme(
        primary = p.primaryD, onPrimary = Color(0xFF111111),
        primaryContainer = lerp(p.primaryD, p.bgD, 0.72f), onPrimaryContainer = Color(0xFFF4EFE2),
        secondary = p.accentD, onSecondary = Color(0xFF111111),
        secondaryContainer = lerp(p.primaryD, p.surfaceD, 0.82f), onSecondaryContainer = Color(0xFFEDEAF5),
        tertiary = p.accentD, onTertiary = Color(0xFF111111),
        background = p.bgD, onBackground = ink,
        surface = p.bgD, onSurface = ink,
        surfaceVariant = p.surfaceD, onSurfaceVariant = Color(0xFFB9B7C2),
        surfaceContainerLowest = p.bgD,
        surfaceContainerLow = lerp(p.bgD, p.surfaceD, 0.5f),
        surfaceContainer = p.surfaceD,
        surfaceContainerHigh = lerp(p.surfaceD, Color.White, 0.05f),
        surfaceContainerHighest = lerp(p.surfaceD, Color.White, 0.09f),
        outline = p.outlineD, outlineVariant = p.outlineD,
        error = Color(0xFFFFB4AB), onError = Color(0xFF111111),
    )
} else {
    val ink = Color(0xFF1B1E28)
    lightColorScheme(
        primary = p.primaryL, onPrimary = Color.White,
        primaryContainer = lerp(p.primaryL, Color.White, 0.86f), onPrimaryContainer = lerp(p.primaryL, Color.Black, 0.45f),
        secondary = p.accentL, onSecondary = Color.White,
        secondaryContainer = lerp(p.primaryL, Color.White, 0.9f), onSecondaryContainer = lerp(p.primaryL, Color.Black, 0.5f),
        tertiary = p.accentL, onTertiary = Color.White,
        background = p.bgL, onBackground = ink,
        surface = p.bgL, onSurface = ink,
        surfaceVariant = lerp(p.bgL, p.primaryL, 0.06f), onSurfaceVariant = Color(0xFF4D5260),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = lerp(p.bgL, Color.White, 0.4f),
        surfaceContainer = lerp(p.bgL, Color.White, 0.65f),
        surfaceContainerHigh = lerp(p.bgL, p.primaryL, 0.04f),
        surfaceContainerHighest = lerp(p.bgL, p.primaryL, 0.08f),
        outline = p.outlineL, outlineVariant = p.outlineL,
        error = Color(0xFFB3261E), onError = Color.White,
    )
}

val Serif = FontFamily.Serif

private val base = Typography()
val LogosType = Typography(
    displaySmall = base.displaySmall.copy(fontFamily = Serif, fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontFamily = Serif, fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontFamily = Serif, fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontFamily = Serif, fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontFamily = Serif, fontWeight = FontWeight.Bold),
)

/** Encabezado de grupo: mayúsculas con 2 sp de tracking. */
val GroupStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)

@Composable
fun LogosTheme(mode: Int, paletteId: String, content: @Composable () -> Unit) {
    val dark = when (mode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = scheme(palette(paletteId), dark), typography = LogosType, content = content)
}

/** Colores de subrayado (1..5). */
val HighlightColors = listOf(
    Color(0xFFF2C14E), Color(0xFF7FD3A0), Color(0xFF8DB8F2), Color(0xFFF29BB8), Color(0xFFC3A6F2)
)
