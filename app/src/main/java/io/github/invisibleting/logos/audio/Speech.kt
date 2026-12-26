package io.github.invisibleting.logos.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.IBinder
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.invisibleting.logos.MainActivity
import io.github.invisibleting.logos.R
import io.github.invisibleting.logos.data.Bible
import io.github.invisibleting.logos.data.CrashLog
import io.github.invisibleting.logos.data.Prefs
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Una frase para leer: un versículo, un título o el anuncio del capítulo. */
data class Line(val verse: Int, val label: String, val text: String, val heading: Boolean)

/**
 * Lectura en voz alta con la voz del teléfono, como en Shorekeeper: lee el capítulo versículo por versículo,
 * avisa qué palabra va diciendo (para la vista de constelaciones), sigue con el capítulo siguiente,
 * tiene temporizador y se controla desde la notificación y la pantalla de bloqueo.
 */
object Speech {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var app: Context

    fun init(context: Context) { app = context.applicationContext }

    var active by mutableStateOf(false); private set
    var playing by mutableStateOf(false); private set
    var loading by mutableStateOf(false); private set
    var version by mutableStateOf(""); private set
    var book by mutableStateOf(""); private set
    var bookName by mutableStateOf(""); private set
    var chapter by mutableIntStateOf(0); private set
    var lines by mutableStateOf<List<Line>>(emptyList()); private set
    var idx by mutableIntStateOf(0); private set
    var wordStart by mutableIntStateOf(-1); private set
    var wordEnd by mutableIntStateOf(-1); private set
    var status by mutableStateOf(""); private set
    var sleepAt by mutableLongStateOf(0L)
    var sleepEndChapter by mutableStateOf(false)
    /** Sube cada vez que empieza una frase (para la vista de constelaciones). */
    var lineKey by mutableLongStateOf(0L); private set

    val current: Line? get() = lines.getOrNull(idx)
    val title: String get() = "$bookName $chapter"

    private var job: Job? = null
    private var tts: TextToSpeech? = null
    private var ready = CompletableDeferred<Boolean>()
    @Volatile private var ttsOk = false
    private val pending = ConcurrentHashMap<String, CancellableContinuation<Unit>>()
    private var seq = 0
    private var fails = 0
    private var resumeOnGain = false

    /** Empieza a leer [book] [chapter] de [version] desde el versículo [fromVerse] (0 = desde el principio). */
    fun play(version: String, book: String, chapter: Int, fromVerse: Int = 0) {
        job?.cancel()
        status = ""
        this.version = version
        active = true
        playing = true
        job = scope.launch {
            load(book, chapter, fromVerse)
            loop()
        }
    }

    fun pause() {
        if (!active) return
        halt()
        abandonFocus()
        SpeechService.update()
    }

    /** Se detiene sin soltar el foco de audio (por ejemplo, durante una llamada corta). */
    private fun halt() {
        job?.cancel(); job = null
        runCatching { tts?.stop() }
        playing = false
        wordStart = -1; wordEnd = -1
    }

    fun resume() {
        if (!active || playing) return
        playing = true
        status = ""
        job = scope.launch { loop() }
    }

    fun toggle() = if (playing) pause() else resume()

    fun stop() {
        halt()
        abandonFocus()
        active = false
        sleepAt = 0L; sleepEndChapter = false
        SpeechService.stop(app)
    }

    fun skip(delta: Int) {
        if (lines.isEmpty()) return
        val was = playing
        halt()
        idx = (idx + delta).coerceIn(0, lines.lastIndex)
        lineKey++
        if (was) resume() else SpeechService.update()
    }

    fun seek(i: Int) = skip(i - idx)

    /** Salta al versículo [verse] del capítulo que está leyendo. */
    fun seekVerse(verse: Int) {
        val i = lines.indexOfFirst { !it.heading && it.verse >= verse }
        if (i >= 0) seek(i)
    }

    fun chapterSkip(delta: Int) {
        if (!active) return
        val target = neighbor(delta) ?: return
        val was = playing
        halt()
        job = scope.launch {
            load(target.first, target.second, 0)
            if (was) { playing = true; loop() } else SpeechService.update()
        }
    }

    /** Cambió la velocidad, el tono o la voz: se aplica desde la frase actual. */
    fun settingsChanged() {
        if (playing) { halt(); resume() }
    }

    fun setSleep(minutes: Int) {
        sleepAt = if (minutes <= 0) 0L else System.currentTimeMillis() + minutes * 60_000L
        sleepEndChapter = false
    }

    // ── Carga del capítulo ──

    private fun neighbor(delta: Int): Pair<String, Int>? {
        val books = Bible.books(version)
        val bi = books.indexOfFirst { it.usfm == book }
        if (bi < 0) return null
        val b = books[bi]
        val next = chapter + delta
        return when {
            next in 1..b.chapters -> b.usfm to next
            delta > 0 && bi < books.lastIndex -> books[bi + 1].usfm to 1
            delta < 0 && bi > 0 -> books[bi - 1].let { it.usfm to it.chapters }
            else -> null
        }
    }

    private suspend fun load(book: String, chapter: Int, fromVerse: Int) {
        loading = true
        val (name, verses) = withContext(Dispatchers.IO) {
            Bible.bookName(version, book) to Bible.chapter(version, book, chapter)
        }
        val out = ArrayList<Line>()
        out += Line(0, "", "$name, capítulo $chapter.", true)
        for (v in verses) {
            if (Prefs.ttsHeadings && v.heading.isNotBlank()) {
                v.heading.split('\n').map { it.removePrefix("~").trim() }.filter { it.isNotEmpty() }
                    .forEach { out += Line(v.verse, "", it, true) }
            }
            out += Line(v.verse, v.label, v.text.replace('\n', ' ').trim(), false)
        }
        this.book = book
        this.bookName = name
        this.chapter = chapter
        lines = out
        idx = if (fromVerse > 0) out.indexOfFirst { !it.heading && it.verse >= fromVerse }.coerceAtLeast(0) else 0
        lineKey++
        loading = false
        Prefs.book = book
        Prefs.chapter = chapter
        SpeechService.update()
    }

    // ── Bucle ──

    private suspend fun loop() {
        requestFocus()
        SpeechService.start(app)
        while (coroutineContext.isActive) {
            if (idx >= lines.size) {
                if (!advance()) { pause(); return }
                continue
            }
            if (sleepAt > 0 && System.currentTimeMillis() >= sleepAt) {
                sleepAt = 0L
                status = "Temporizador: lectura detenida"
                pause(); return
            }
            wordStart = -1; wordEnd = -1
            lineKey++
            SpeechService.update()
            val line = lines[idx]
            try {
                speak(line.text)
                fails = 0
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                fails++
                status = "La voz del teléfono falló: ${e.message ?: ""}"
                if (fails >= 3) { fails = 0; CrashLog.record("Voz del teléfono", e); pause(); return }
                delay(500)
                continue
            }
            delay(if (line.heading) 350 else 150)
            idx++
        }
    }

    private suspend fun advance(): Boolean {
        if (sleepEndChapter) {
            sleepEndChapter = false
            status = "Fin del capítulo: lectura detenida"
            return false
        }
        if (!Prefs.ttsContinue) return false
        val next = neighbor(1) ?: return false
        load(next.first, next.second, 0)
        return true
    }

    // ── Voz del teléfono ──

    private suspend fun ensureTts(): TextToSpeech {
        tts?.let { if (ttsOk) return it }
        if (tts == null) {
            ready = CompletableDeferred()
            tts = TextToSpeech(app) { st -> ready.complete(st == TextToSpeech.SUCCESS) }
            tts!!.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) {
                    id?.let { pending.remove(it)?.let { c -> if (c.isActive) c.resume(Unit) } }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    id?.let { pending.remove(it)?.let { c -> if (c.isActive) c.resumeWithException(IllegalStateException("voz")) } }
                }
                override fun onError(id: String?, code: Int) {
                    id?.let { pending.remove(it)?.let { c -> if (c.isActive) c.resumeWithException(IllegalStateException("voz $code")) } }
                }
                override fun onRangeStart(id: String?, start: Int, end: Int, frame: Int) {
                    scope.launch { wordStart = start; wordEnd = end }
                }
            })
        }
        val ok = withTimeoutOrNull(10_000) { ready.await() } ?: false
        ttsOk = ok
        if (!ok) {
            runCatching { tts?.shutdown() }
            tts = null
            error("La voz del teléfono no está disponible")
        }
        return tts!!
    }

    /** Voces en español instaladas en el teléfono. */
    suspend fun voices(): List<Voice> = runCatching {
        ensureTts().voices.orEmpty()
            .filter { it.locale.language == "es" && !it.isNetworkConnectionRequired }
            .sortedWith(compareBy({ it.locale.country != "MX" && it.locale.country != "US" }, { it.name }))
    }.getOrDefault(emptyList())

    private suspend fun speak(text: String) {
        val t = ensureTts()
        val chosen = Prefs.ttsVoice
        val voice = if (chosen.isNotBlank()) t.voices?.firstOrNull { it.name == chosen } else null
        if (voice != null) t.setVoice(voice)
        else t.setLanguage(Locale("es", "MX").takeIf { t.isLanguageAvailable(it) >= 0 } ?: Locale("es"))
        t.setSpeechRate(Prefs.ttsRate)
        t.setPitch((1f + Prefs.ttsPitch / 100f).coerceIn(0.5f, 1.5f))
        val id = "l${seq++}"
        suspendCancellableCoroutine<Unit> { cont ->
            pending[id] = cont
            if (t.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id) != TextToSpeech.SUCCESS) {
                pending.remove(id)
                if (cont.isActive) cont.resumeWithException(IllegalStateException("no se pudo leer"))
            }
            cont.invokeOnCancellation { runCatching { t.stop() } }
        }
    }

    /** Escuchar cómo suena la voz elegida. */
    fun preview() {
        scope.launch {
            runCatching {
                if (playing) return@launch
                speak("En el principio era el Verbo, y el Verbo era con Dios, y el Verbo era Dios.")
            }
        }
    }

    // ── Foco de audio ──

    private var focus: AudioFocusRequest? = null

    private fun requestFocus() {
        if (focus != null) return
        val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setOnAudioFocusChangeListener { change ->
                scope.launch {
                    when (change) {
                        AudioManager.AUDIOFOCUS_LOSS -> if (playing) pause() else { resumeOnGain = false; abandonFocus() }
                        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> if (playing) { halt(); resumeOnGain = true; SpeechService.update() }
                        AudioManager.AUDIOFOCUS_GAIN -> if (resumeOnGain) { resumeOnGain = false; if (active && !playing) resume() }
                    }
                }
            }.build()
        am.requestAudioFocus(req)
        focus = req
    }

    private fun abandonFocus() {
        focus?.let { (app.getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(it) }
        focus = null
    }
}

/** Servicio en primer plano con controles en la notificación y en la pantalla de bloqueo. */
class SpeechService : Service() {
    companion object {
        private const val CH = "lectura_voz"
        private const val ID = 81
        const val ACT_TOGGLE = "logos.toggle"
        const val ACT_NEXT = "logos.next"
        const val ACT_PREV = "logos.prev"
        const val ACT_STOP = "logos.stop"
        @Volatile private var instance: SpeechService? = null
        @Volatile private var shown = false

        fun start(c: Context) {
            if (instance == null) runCatching { ContextCompat.startForegroundService(c, Intent(c, SpeechService::class.java)) }
                .onFailure { CrashLog.record("Iniciar lectura", it) }
            else update()
        }

        fun update() { instance?.refresh() }

        fun stop(c: Context) { if (shown) runCatching { c.stopService(Intent(c, SpeechService::class.java)) } }
    }

    private lateinit var session: MediaSessionCompat
    private val art by lazy { runCatching { BitmapFactory.decodeResource(resources, R.drawable.marca_logos) }.getOrNull() }

    override fun onBind(intent: Intent?): IBinder? = null

    /** Al desconectar los audífonos se pausa. */
    private val noisy = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && Speech.playing) Speech.pause()
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        runCatching {
            ContextCompat.registerReceiver(this, noisy, android.content.IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        session = MediaSessionCompat(this, "Logos").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = Speech.resume()
                override fun onPause() = Speech.pause()
                override fun onSkipToNext() = Speech.skip(1)
                override fun onSkipToPrevious() = Speech.skip(-1)
                override fun onStop() = Speech.stop()
            })
            isActive = true
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CH, "Lectura en voz alta", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACT_TOGGLE -> Speech.toggle()
            ACT_NEXT -> Speech.skip(1)
            ACT_PREV -> Speech.skip(-1)
            ACT_STOP -> { Speech.stop(); return START_NOT_STICKY }
        }
        runCatching {
            ServiceCompat.startForeground(this, ID, build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            shown = true
        }.onFailure { CrashLog.record("Notificación de lectura", it); stopSelf() }
        if (!Speech.active) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        instance = null; shown = false
        runCatching { unregisterReceiver(noisy) }
        session.release()
        super.onDestroy()
    }

    private fun action(act: String, icon: Int, title: String) = NotificationCompat.Action(
        icon, title,
        PendingIntent.getService(this, act.hashCode(), Intent(this, SpeechService::class.java).setAction(act), PendingIntent.FLAG_IMMUTABLE)
    )

    private fun build(): android.app.Notification {
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java).putExtra("openPlayer", true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val playing = Speech.playing
        val line = Speech.current
        val sub = when {
            Speech.status.isNotBlank() -> Speech.status
            line != null && !line.heading -> "Versículo ${line.label} · ${Speech.version}"
            else -> Speech.version
        }
        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, Speech.title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, sub)
                .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "Logos")
                .apply { art?.let { putBitmap(MediaMetadataCompat.METADATA_KEY_ART, it) } }
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, Speech.lines.size.toLong() * 1000L)
                .build()
        )
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or PlaybackStateCompat.ACTION_PLAY_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or PlaybackStateCompat.ACTION_STOP
                )
                .setState(if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED, Speech.idx * 1000L, if (playing) 1f else 0f)
                .build()
        )
        return NotificationCompat.Builder(this, CH)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(art)
            .setContentTitle(Speech.title)
            .setContentText(sub)
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setOngoing(playing)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(action(ACT_PREV, R.drawable.ic_n_rew, "Anterior"))
            .addAction(action(ACT_TOGGLE, if (playing) R.drawable.ic_n_pause else R.drawable.ic_n_play, if (playing) "Pausa" else "Leer"))
            .addAction(action(ACT_NEXT, R.drawable.ic_n_ff, "Siguiente"))
            .addAction(action(ACT_STOP, R.drawable.ic_n_stop, "Detener"))
            .setStyle(androidx.media.app.NotificationCompat.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    fun refresh() {
        runCatching { getSystemService(NotificationManager::class.java).notify(ID, build()) }
    }
}
