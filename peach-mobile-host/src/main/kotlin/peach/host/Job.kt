package peach.host

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.PowerManager
import android.util.Log
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Keeps a job going while the person is in another app or the phone is locked. */
class Job : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val log by lazy { File(filesDir, "job.jsonl") }
    private var wake: PowerManager.WakeLock? = null
    private var stage: Stage? = null
    private var model: Model? = null

    var session: Session? = null
        private set

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val words = intent?.getStringExtra("words")
        if (intent?.action == STOP) {
            session?.stop() ?: stopSelf()
            return START_NOT_STICKY
        }
        if (words == null) {
            // Android ended the app during a job and has started this service again. The page and what was
            // typed into it are gone, and nobody knows how far it got. So it is told, and not carried on.
            notes().notify(ENDED, note("The phone ended the job", "Tap to see what it was. Nothing was carried on.", stop = false))
            stopSelf()
            return START_NOT_STICKY
        }
        if (session != null) return START_STICKY
        now = this
        startForeground(RUNNING, note("Peach is working", words, stop = true), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        settings(this).edit().putString("running", words).commit()
        wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "peach:job").apply {
            acquire(MINUTES * 60_000L)
        }
        log.delete()
        val stage = Stage(this).also { stage = it }
        val script = assets.open("page.js").bufferedReader().use { it.readText() }
        val timed = { timing: JsonObject -> write(buildJsonObject { put("type", "timing"); put("timing", timing) }) }
        val where = settings(this).getString("model", null) ?: MODEL
        val chosen = modelForTests ?: if (where.startsWith("/")) FileModel(File(where), File(cacheDir, "model").apply { mkdirs() }, timed) else LocalModel(where, timed)
        model = chosen
        session = Session(
            words,
            chosen,
            scope,
            newPage = { signedOut, mayOpen ->
                WebPage(this, script, signedOut, mayOpen).also { stage.put(it.view, behind = signedOut); if (!signedOut) place(it) }
            },
            show = ::happened,
            // Longer only to measure what a phone allows (README): nothing in the app sets it.
            steps = settings(this).getInt("steps", STEPS),
            minutes = MINUTES,
        ).also { it.start() }
        (chosen as? FileModel)?.warmUp(scope)
        return START_STICKY
    }

    /** The page goes where the person can see it when the app is in front, and to the stage when it is not. */
    private fun place(made: WebPage) {
        val window = window ?: return
        // By the time this runs the session knows its new page.
        made.view.post { if (Job.window === window && session?.page === made) front(window) }
    }

    /** Bring the live page to the person: the same page, with all that is in it. */
    fun front(window: Main) {
        val page = session?.page ?: return
        if (page.view.parent === window.holder) return
        page.around.baseContext = window
        window.put(page.view)
    }

    /** The person left the app. The page goes on where nobody has to look at it. */
    fun back() {
        val page = session?.page ?: return
        val stage = stage ?: return
        page.around.baseContext = this
        stage.put(page.view)
    }

    private fun happened(message: JsonObject) {
        write(message)
        val type = (message["type"] as? JsonPrimitive)?.content
        story += message
        // Before the window hears of it: its button says Start again only once the job is over.
        if (type == "finished" || type == "broken") finished = true
        window?.show(message)
        if (type == "ask" && window == null) {
            notes().notify(ASKS, note("Peach has a question", message.text("text") ?: "", stop = false))
        }
        if (type == "finished" || type == "broken") {
            if (window == null) {
                // The page and this service go now, and the phone may end the app too. What came out of it is kept.
                settings(this).edit().putString("result", Main.told(message)).commit()
                notes().notify(ENDED, note("Peach is done", message.text("text") ?: "", stop = false))
            }
            (model as? AutoCloseable)?.close()
            settings(this).edit().remove("running").commit()
            wake?.let { if (it.isHeld) it.release() }
            stopForeground(STOP_FOREGROUND_REMOVE)
            // The page stays in the app for the person. Without the app there is nobody to keep it for.
            if (window == null) stopSelf()
        }
    }

    var finished = false
        private set

    /** How many pictures the hidden display has drawn, for measuring. */
    val pictures get() = stage?.pictures ?: 0

    private fun write(message: JsonObject) {
        val line = buildJsonObject {
            put("at", System.currentTimeMillis())
            // What the person or a page wrote is not kept, only what kind of thing happened.
            for ((key, value) in message) if (key !in setOf("text", "rules", "prompt") && value !is JsonArray) put(key, value)
        }
        log.appendText("$line\n")
        Log.i("PEACH", line.toString())
    }

    private fun notes(): NotificationManager = getSystemService(NotificationManager::class.java).apply {
        createNotificationChannel(NotificationChannel("job", "Jobs", NotificationManager.IMPORTANCE_LOW))
    }

    private fun note(title: String, text: String, stop: Boolean): Notification {
        notes()
        val look = PendingIntent.getActivity(this, 1, Intent(this, Main::class.java), PendingIntent.FLAG_IMMUTABLE)
        val end = PendingIntent.getService(this, 2, Intent(this, Job::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, "job")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(look)
            .setAutoCancel(!stop)
            .apply { if (stop) addAction(Notification.Action.Builder(null, "Stop", end).build()) }
            .build()
    }

    override fun onTimeout(startId: Int, type: Int) {
        session?.stop()
        stopSelf()
    }

    override fun onDestroy() {
        session?.end()
        session?.page?.close()
        scope.cancel()
        (model as? AutoCloseable)?.close()
        stage?.close()
        wake?.let { if (it.isHeld) it.release() }
        if (now === this) {
            now = null
            story.clear()
        }
        super.onDestroy()
    }

    companion object {
        const val STOP = "peach.host.STOP"
        const val MODEL = "http://127.0.0.1:8080/v1"
        private const val STEPS = 15
        private const val MINUTES = 30
        private const val RUNNING = 1
        private const val ENDED = 2
        private const val ASKS = 3

        var now: Job? = null
            private set

        /** The app's window while it is in front of the person. */
        var window: Main? = null

        /** What has happened in this job, so that a window opened later can show it. */
        val story = mutableListOf<JsonObject>()

        /** Set by the instrumented tests only, which play the model's part. The app never sets it. */
        var modelForTests: Model? = null

        fun settings(context: Context) = context.getSharedPreferences("peach", Context.MODE_PRIVATE)
    }
}
