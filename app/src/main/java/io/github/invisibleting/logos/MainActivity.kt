@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.invisibleting.logos

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import io.github.invisibleting.logos.ui.ArtBackground
import io.github.invisibleting.logos.ui.GlassScope
import io.github.invisibleting.logos.ui.PlayerScreen
import io.github.invisibleting.logos.ui.glass
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.invisibleting.logos.data.Bible
import io.github.invisibleting.logos.data.CrashLog
import io.github.invisibleting.logos.data.Db
import io.github.invisibleting.logos.data.ImportJob
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.data.Updater
import io.github.invisibleting.logos.ui.AppState
import io.github.invisibleting.logos.ui.DictionaryScreen
import io.github.invisibleting.logos.ui.HomeScreen
import io.github.invisibleting.logos.ui.LogosIntro
import io.github.invisibleting.logos.ui.LogosTheme
import io.github.invisibleting.logos.ui.NotesScreen
import io.github.invisibleting.logos.ui.ReaderScreen
import io.github.invisibleting.logos.ui.SearchScreen
import io.github.invisibleting.logos.ui.SettingsScreen
import io.github.invisibleting.logos.ui.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LogosApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        CrashLog.install(this)
        Db.init(this)
        io.github.invisibleting.logos.audio.Speech.init(this)
    }
}

class MainActivity : ComponentActivity() {
    /** Se pidió abrir «Escuchando» (desde la notificación). */
    private val openPlayer = androidx.compose.runtime.mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // La entrada solo aparece al abrir desde el ícono.
        val fromLauncher = savedInstanceState == null &&
            intent?.action == Intent.ACTION_MAIN && intent?.hasCategory(Intent.CATEGORY_LAUNCHER) == true
        if (intent?.getBooleanExtra("openPlayer", false) == true) openPlayer.intValue++
        setContent { LogosRoot(showIntro = fromLauncher && Prefs.intro, openPlayer = openPlayer.intValue) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("openPlayer", false)) openPlayer.intValue++
    }
}

@Composable
fun LogosRoot(showIntro: Boolean, openPlayer: Int = 0) {
    val state = remember { AppState() }
    LaunchedEffect(openPlayer) { if (openPlayer > 0 && io.github.invisibleting.logos.audio.Speech.active) state.showPlayer = true }
    val importState by ImportJob.state.collectAsState()
    var intro by remember { mutableStateOf(showIntro) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { runCatching { Bible.versions() } } // abre la base de datos fuera del hilo principal
        state.refreshVersions()
    }
    LaunchedEffect(importState.finished) { if (importState.finished > 0) state.refreshVersions() }

    LogosTheme(mode = state.themeMode, paletteId = state.palette) {
        GlassScope {
        Box(Modifier.fillMaxSize()) {
            ArtBackground()
            MainScaffold(state)
            androidx.compose.animation.AnimatedVisibility(
                state.showPlayer, enter = androidx.compose.animation.fadeIn(tween(300)) + androidx.compose.animation.slideInVertically(tween(350)) { it / 6 },
                exit = androidx.compose.animation.fadeOut(tween(250))
            ) { PlayerScreen(state) }
            if (!intro) UpdateCheck()
            if (intro) LogosIntro(onFinished = { intro = false })
        }
        }
    }
}

private data class TabItem(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val TABS = listOf(
    TabItem("Inicio", Icons.Outlined.Home),
    TabItem("Leer", Icons.AutoMirrored.Outlined.MenuBook),
    TabItem("Buscar", Icons.Outlined.Search),
    TabItem("Diccionario", Icons.Outlined.LocalLibrary),
    TabItem("Notas", Icons.Outlined.Bookmarks),
)

@Composable
private fun MainScaffold(state: AppState) {
    BackHandler(enabled = !state.showPlayer && (state.showSettings || state.tab != 0)) {
        if (state.showSettings) state.showSettings = false else state.tab = 0
    }
    if (state.showSettings) {
        SettingsScreen(state)
        return
    }
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        bottomBar = {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                MiniPlayer(state)
                Row(
                    Modifier.fillMaxWidth().glass(corner = 30, frost = 12).padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    TABS.forEachIndexed { i, t ->
                        val on = state.tab == i
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
                                .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent)
                                .clickable { state.tab = i }.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(t.icon, contentDescription = t.label,
                                tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(t.label, maxLines = 1, style = MaterialTheme.typography.labelSmall,
                                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
            Crossfade(targetState = state.tab, animationSpec = tween(220), label = "tabs") { tab ->
                when (tab) {
                    0 -> HomeScreen(state)
                    1 -> ReaderScreen(state)
                    2 -> SearchScreen(state)
                    3 -> DictionaryScreen(state)
                    else -> NotesScreen(state)
                }
            }
        }
    }
}

/** Barra pequeña mientras escucha: libro, versículo, pausa y abrir «Escuchando». */
@Composable
private fun MiniPlayer(state: AppState) {
    val sp = io.github.invisibleting.logos.audio.Speech
    if (!sp.active) return
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).glass(corner = 26, frost = 12).clickable { state.showPlayer = true }
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(R.drawable.ic_n_headphones), null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(sp.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            val line = sp.current
            Text(if (line == null || line.heading) sp.version else "Versículo ${line.label} · ${sp.version}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        IconButton(onClick = { sp.toggle() }) {
            Icon(painterResource(if (sp.playing) R.drawable.ic_n_pause else R.drawable.ic_n_play), "Reproducir o pausar")
        }
        IconButton(onClick = { sp.stop() }) { Icon(painterResource(R.drawable.ic_n_stop), "Detener") }
    }
}

/** Al abrir y al volver a la app: busca una versión nueva en GitHub y ofrece instalarla con sus novedades. */
@Composable
private fun UpdateCheck() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current

    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_START && Prefs.autoUpdate) scope.launch { Updater.check() }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val r = Updater.offer ?: return
    AlertDialog(
        onDismissRequest = { if (!downloading) Updater.offer = null },
        title = { Text("Logos v${r.version} disponible") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Novedades", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                Text(r.notes.ifBlank { "Mejoras y correcciones." }.replace("#", "").trim())
                if (downloading) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(enabled = !downloading, onClick = {
                downloading = true
                scope.launch {
                    val file = runCatching { Updater.download(context, r.apkUrl!!) { progress = it } }
                        .onFailure { CrashLog.record("Descargar actualización", it) }.getOrNull()
                    downloading = false
                    if (file == null) toast(context, "No se pudo descargar la actualización.")
                    else if (!Updater.install(context, file)) toast(context, "Permite instalar apps de Logos y vuelve a tocar Actualizar.")
                    else Updater.offer = null
                }
            }) { Text(if (downloading) "Descargando…" else "Actualizar") }
        },
        dismissButton = { TextButton(enabled = !downloading, onClick = { Updater.offer = null }) { Text("Después") } }
    )
}
