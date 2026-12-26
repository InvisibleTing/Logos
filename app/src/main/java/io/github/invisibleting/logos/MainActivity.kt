package io.github.invisibleting.logos

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.invisibleting.logos.data.Prefs
import io.github.invisibleting.logos.ui.Raiz
import io.github.invisibleting.logos.ui.intro.Intro
import io.github.invisibleting.logos.ui.theme.LogosTema

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // La animación solo aparece al abrir desde el ícono, no al volver desde otra app.
        val desdeIcono = savedInstanceState == null &&
            intent?.action == Intent.ACTION_MAIN &&
            intent?.hasCategory(Intent.CATEGORY_LAUNCHER) == true
        setContent {
            LogosTema {
                var mostrarIntro by rememberSaveable { mutableStateOf(desdeIcono && Prefs.intro) }
                Box(Modifier.fillMaxSize()) {
                    Raiz()
                    AnimatedVisibility(visible = mostrarIntro, exit = fadeOut()) {
                        Intro(alTerminar = { mostrarIntro = false })
                    }
                }
            }
        }
    }
}
