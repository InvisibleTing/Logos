package io.github.invisibleting.logos.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.invisibleting.logos.MainActivity
import io.github.invisibleting.logos.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Estado de la importación, visible desde las pantallas. */
object ImportJob {
    data class State(
        val running: Boolean = false,
        val progress: Float = 0f,
        val label: String = "",
        val error: String? = null,
        val finished: Int = 0,
    )

    val state = MutableStateFlow(State())
    @Volatile var pending: List<Found> = emptyList()

    fun start(context: Context, chosen: List<Found>) {
        if (state.value.running || chosen.isEmpty()) return
        pending = chosen
        state.value = state.value.copy(running = true, progress = 0f, label = "Preparando…", error = null)
        ContextCompat.startForegroundService(context, Intent(context, ImportService::class.java))
    }
}

/** Servicio en primer plano: la importación sigue aunque salgas de la app. */
class ImportService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastNotified = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, NOTIF_ID, notification("Importando Biblias…", 0f), type)
        val chosen = ImportJob.pending
        scope.launch {
            try {
                Importer.import(applicationContext, chosen) { p, label ->
                    ImportJob.state.value = ImportJob.state.value.copy(progress = p, label = label)
                    val now = System.currentTimeMillis()
                    if (now - lastNotified > 700) {
                        lastNotified = now
                        notify(notification(label, p))
                    }
                }
                ImportJob.state.value = ImportJob.State(
                    running = false, progress = 1f, label = "Listo",
                    finished = ImportJob.state.value.finished + 1
                )
                notifyDone("Biblias listas para leer sin conexión")
            } catch (e: Throwable) {
                CrashLog.record("Importar Biblias", e)
                ImportJob.state.value = ImportJob.state.value.copy(
                    running = false, error = e.message ?: e.javaClass.simpleName
                )
                notifyDone("No se pudo importar. Revisa Ajustes → Copiar informe de errores.")
            } finally {
                Importer.cleanup(applicationContext)
                ServiceCompat.stopForeground(this@ImportService, ServiceCompat.STOP_FOREGROUND_DETACH)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Importación", NotificationManager.IMPORTANCE_LOW))
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun notification(text: String, p: Float) = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle("Logos")
        .setContentText(text)
        .setOnlyAlertOnce(true)
        .setOngoing(true)
        .setContentIntent(openApp())
        .setProgress(100, (p * 100).toInt(), false)
        .build()

    private fun notify(n: android.app.Notification) = runCatching {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, n)
    }

    private fun notifyDone(text: String) = notify(
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Logos")
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .build()
    )

    companion object {
        private const val CHANNEL = "import"
        private const val NOTIF_ID = 41
    }
}
