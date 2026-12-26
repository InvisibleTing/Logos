package io.github.invisibleting.logos.ui.inicio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.invisibleting.logos.LogosApp
import io.github.invisibleting.logos.data.Libros
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.data.Referencia
import io.github.invisibleting.logos.data.VersiculoDelDia
import io.github.invisibleting.logos.ui.Nav
import io.github.invisibleting.logos.ui.Seccion
import io.github.invisibleting.logos.ui.comun.MarcaLogos
import io.github.invisibleting.logos.ui.theme.Oro
import io.github.invisibleting.logos.ui.theme.OroClaro
import io.github.invisibleting.logos.ui.theme.SerifLectura
import io.github.invisibleting.logos.ui.theme.SerifTitulos
import io.github.invisibleting.logos.util.Compartir
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun Inicio() {
    val context = LocalContext.current
    val ref = VersiculoDelDia.hoy()
    val version = Prefs.version
    val texto by produceState("", version, ref) {
        value = withContext(Dispatchers.IO) { LogosApp.biblia.texto(version, ref) }
        if (value.isBlank()) value = withContext(Dispatchers.IO) { LogosApp.biblia.texto(Prefs.VERSION_BASE, ref) }
    }
    val nombreVersion by produceState(version, version) {
        value = withContext(Dispatchers.IO) { LogosApp.biblia.nombreVersion(version) }
    }
    val hoy = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es")))
        .replaceFirstChar { it.uppercase() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 18.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            MarcaLogos(Modifier.size(width = 52.dp, height = 36.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Logos", fontFamily = SerifTitulos, fontSize = 30.sp, color = MaterialTheme.colorScheme.primary)
                Text(hoy, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { Nav.ajustes = true }) { Icon(Icons.Outlined.Settings, "Ajustes") }
        }
        Spacer(Modifier.height(18.dp))

        // Versículo del día, con los colores del ícono
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(0.dp)
                    .background(Brush.verticalGradient(listOf(Color(0xFF14336F), Color(0xFF071637))))
                    .padding(22.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "VERSÍCULO DEL DÍA", color = Oro, style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 2.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        if (texto.isBlank()) "…" else "“$texto”",
                        fontFamily = SerifLectura, fontStyle = FontStyle.Italic, fontSize = 20.sp, lineHeight = 30.sp,
                        color = Color(0xFFFFF4DC), textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(ref.texto, fontFamily = SerifTitulos, fontSize = 20.sp, color = OroClaro)
                    Text(nombreVersion, style = MaterialTheme.typography.labelSmall, color = Oro.copy(alpha = 0.8f))
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        BotonDia(Icons.Outlined.ContentCopy, "Copiar") {
                            Compartir.copiar(context, "“$texto”\n— ${ref.texto} ($version)")
                        }
                        BotonDia(Icons.Outlined.Share, "Texto") {
                            Compartir.texto(context, "“$texto”\n— ${ref.texto} ($version)\n\nCompartido con Logos")
                        }
                        BotonDia(Icons.Outlined.Image, "Imagen") {
                            Compartir.imagen(context, texto, ref.texto, version)
                        }
                        BotonDia(Icons.AutoMirrored.Outlined.MenuBook, "Leer") {
                            Nav.irA(ref)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        val libro = Libros.porNumero(Prefs.libro)
        OutlinedCard(
            onClick = { Nav.irA(Referencia(Prefs.libro, Prefs.capitulo)) },
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Continuar leyendo", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${libro?.nombre ?: ""} ${Prefs.capitulo}", fontFamily = SerifTitulos, fontSize = 22.sp)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Acceso(Icons.Outlined.Search, "Buscar", Modifier.weight(1f)) { Nav.seccion = Seccion.BUSCAR }
            Acceso(Icons.Outlined.LocalLibrary, "Diccionario", Modifier.weight(1f)) { Nav.termino = null; Nav.seccion = Seccion.DICCIONARIO }
            Acceso(Icons.Outlined.BookmarkBorder, "Mis notas", Modifier.weight(1f)) { Nav.seccion = Seccion.NOTAS }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BotonDia(icono: ImageVector, texto: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(70.dp)) {
        IconButton(onClick = onClick) { Icon(icono, texto, tint = OroClaro) }
        Text(texto, style = MaterialTheme.typography.labelSmall, color = OroClaro)
    }
}

@Composable
private fun Acceso(icono: ImageVector, texto: String, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = modifier.height(76.dp), shape = RoundedCornerShape(18.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icono, null)
            Spacer(Modifier.height(4.dp))
            Text(texto, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
