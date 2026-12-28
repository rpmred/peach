package peach.host

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The app's one window: what to do, what is happening, and the live page. */
class Main : Activity() {
    lateinit var holder: FrameLayout
        private set
    private lateinit var says: TextView
    private lateinit var choices: LinearLayout
    private lateinit var yes: Button
    private lateinit var no: Button
    private lateinit var give: Button
    private lateinit var words: EditText
    private lateinit var go: Button
    private lateinit var model: Button
    private var question: String? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val gap = (12 * resources.displayMetrics.density).toInt()
        says = TextView(this).apply { textSize = 16f; id = SAYS }
        yes = button("Yes", YES) { answer("yes") }
        no = button("No", NO) { answer("no") }
        give = button("Let Peach go on", GIVE) { Job.now?.session?.giveBack() }
        choices = LinearLayout(this).apply { addView(yes); addView(no); addView(give) }
        holder = FrameLayout(this).apply { id = PAGE }
        words = EditText(this).apply { id = WORDS; maxLines = 4 }
        go = button("Start", GO) { pressed() }
        model = button("Model", MODEL) { chooseModel() }
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(words, LinearLayout.LayoutParams(0, -2, 1f))
            addView(go)
            addView(model)
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setPadding(gap, gap, gap, gap)
            addView(ScrollView(context).apply { addView(says) }, LinearLayout.LayoutParams(-1, (110 * resources.displayMetrics.density).toInt()))
            addView(choices)
            addView(holder, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(row)
        })
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        refresh()
    }

    private fun button(name: String, number: Int, press: () -> Unit) =
        Button(this).apply { text = name; id = number; isAllCaps = false; setOnClickListener { press() } }

    /** The one button beside the words: it starts a job, answers a question, or stops the job. */
    private fun pressed() {
        val job = Job.now?.takeIf { !it.finished }
        val typed = words.text.toString().trim()
        when {
            job == null && typed.isNotEmpty() -> start(typed)
            job != null && question != null && typed.isNotEmpty() -> answer("text", typed)
            job != null -> job.session?.stop()
        }
        words.text.clear()
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(words.windowToken, 0)
    }

    private fun start(typed: String) {
        // The last job's page was kept for the person. A new job begins with a new one.
        if (Job.now != null) stopService(Intent(this, Job::class.java))
        holder.removeAllViews()
        Job.story.clear()
        says.text = ""
        startForegroundService(Intent(this, Job::class.java).putExtra("words", typed))
        go.text = "Stop"
    }

    private fun answer(kind: String, typed: String? = null) {
        val to = question ?: return
        question = null
        refresh()
        Job.now?.session?.reply(to, kind, typed)
    }

    private fun chooseModel() {
        val field = EditText(this).apply { id = ADDRESS; setText(Job.settings(context).getString("model", null) ?: Job.MODEL) }
        AlertDialog.Builder(this)
            .setTitle("The model on this phone: its file, or the address where it answers")
            .setView(field)
            .setPositiveButton("Save") { _, _ -> Job.settings(this).edit().putString("model", field.text.toString().trim().trimEnd('/')).apply() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /** Show one thing that happened. */
    fun show(message: JsonObject) {
        fun text(key: String) = (message[key] as? JsonPrimitive)?.content ?: ""
        when (text("type")) {
            "step", "say", "broken" -> says.text = text("text")
            "ask" -> { question = text("id"); says.text = text("text") }
            "status" -> if (text("state") != "working" && text("reason").isNotEmpty() && question == null) says.text = text("reason")
            "holder" -> says.text = if (text("holder") == "user") "The page is yours. Peach waits." else "Peach goes on."
            "finished" -> { question = null; says.text = told(message) }
        }
        refresh()
    }

    private fun refresh() {
        val job = Job.now?.takeIf { !it.finished }
        fun View.only(shown: Boolean) { visibility = if (shown) View.VISIBLE else View.GONE }
        yes.only(question != null)
        no.only(question != null)
        give.only(job?.session?.personHolds == true)
        choices.only(question != null || job?.session?.personHolds == true)
        words.hint = if (question != null) "Your answer" else if (job == null) "What should Peach do?" else ""
        go.text = if (job == null) "Start" else if (question != null) "Answer" else "Stop"
    }

    fun put(view: View) {
        (view.parent as? ViewGroup)?.removeView(view)
        holder.removeAllViews()
        holder.addView(view, FrameLayout.LayoutParams(-1, -1))
    }

    override fun onStart() {
        super.onStart()
        Job.window = this
        val job = Job.now
        if (job != null) {
            job.front(this)
            Job.story.toList().forEach { show(it) }
        } else {
            // A job that was running, and no service any more: Android ended it.
            val ended = Job.settings(this).getString("running", null)
            if (ended != null) {
                says.text = "The phone ended this job before it was done, and nothing was carried on: $ended"
                Job.settings(this).edit().remove("running").apply()
            }
            // Or it ended while the person was elsewhere, and nobody has seen yet what came out of it.
            Job.settings(this).getString("result", null)?.let { says.text = it }
        }
        Job.settings(this).edit().remove("result").apply()
        refresh()
    }

    override fun onStop() {
        // A window that another has replaced already has no say over the job any more.
        if (Job.window === this) {
            Job.window = null
            val job = Job.now
            if (job != null) if (job.finished) stopService(Intent(this, Job::class.java)) else job.back()
        }
        super.onStop()
    }

    companion object {
        /** What came out of a job, and the pages it came from. */
        fun told(message: JsonObject): String {
            val pages = (message["addresses"] as? JsonArray).orEmpty().map { (it as JsonPrimitive).content }
            return (listOf((message["text"] as? JsonPrimitive)?.content ?: "") + pages).filter { it.isNotEmpty() }.joinToString("\n")
        }

        const val SAYS = 101
        const val YES = 102
        const val NO = 103
        const val GIVE = 104
        const val WORDS = 105
        const val GO = 106
        const val MODEL = 107
        const val PAGE = 108
        const val ADDRESS = 109
    }
}
