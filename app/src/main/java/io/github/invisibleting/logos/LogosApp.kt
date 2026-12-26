package io.github.invisibleting.logos

import android.app.Application
import io.github.invisibleting.logos.data.Biblia
import io.github.invisibleting.logos.data.DatosUsuario
import io.github.invisibleting.logos.data.Diccionario
import io.github.invisibleting.logos.data.Errores
import io.github.invisibleting.logos.data.Prefs

class LogosApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Errores.init(this)
        Prefs.init(this)
        usuario = DatosUsuario(this)
        biblia = Biblia(this, usuario)
        diccionario = Diccionario(this, usuario)
    }

    companion object {
        lateinit var usuario: DatosUsuario
            private set
        lateinit var biblia: Biblia
            private set
        lateinit var diccionario: Diccionario
            private set
    }
}
