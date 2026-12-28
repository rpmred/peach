package peach.host

import android.app.Instrumentation
import android.app.ActivityManager
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.Collections
import kotlinx.coroutines.delay
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Whole jobs on a real phone, through the app's own controls. The test plays the model's part. */
@RunWith(AndroidJUnit4::class)
class HostTest {
    private val phone: Instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var site: Site
    private lateinit var app: Main
    private val asked: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private var script: suspend (String) -> String = { error("No script") }

    @Before
    fun begin() {
        site = Site()
        Job.modelForTests = Model { rules, prompt ->
            if ("success" in rules) """{"success": true}""" else { asked += prompt; script(prompt) }
        }
        phone.uiAutomation.executeShellCommand("pm grant org.peach.host android.permission.POST_NOTIFICATIONS").close()
        app = phone.startActivitySync(Intent(phone.targetContext, Main::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as Main
        until("the app is in front") { onMain { app.hasWindowFocus() } }
        onMain { app.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    @After
    fun end() {
        phone.targetContext.stopService(Intent(phone.targetContext, Job::class.java))
        until("the job is gone") { Job.now == null }
        phone.runOnMainSync { app.finish() }
        Job.modelForTests = null
        site.close()
    }

    private fun <T : View> find(number: Int): T = app.findViewById(number)
    private fun <T> onMain(work: () -> T): T {
        var got: Result<T>? = null
        phone.runOnMainSync { got = runCatching(work) }
        return got!!.getOrThrow()
    }

    /** The page the agent works on is the one in front of the person, not one on the hidden display. */
    private fun inTheApp() = Job.now?.session?.page?.view?.let { it.isShown && it.parent === app.holder } == true

    private fun says() = onMain { find<TextView>(Main.SAYS).text.toString() }
    private fun press(number: Int) = onMain {
        val button = find<Button>(number)
        assertTrue("${button.text} is on the screen", button.isShown)
        button.performClick()
    }

    private fun write(words: String) {
        onMain { find<EditText>(Main.WORDS).setText(words) }
        press(Main.GO)
    }

    private fun until(what: String, most: Long = 30_000, true_: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + most
        while (!true_()) {
            assertTrue("Waited for: $what. It says: ${says()}. Seen: ${site.seen}. Last asked: ${asked.lastOrNull()?.takeLast(900)}", SystemClock.uptimeMillis() < end)
            SystemClock.sleep(100)
        }
    }

    /** The ref that this look gave a control, read from the words the model is shown. */
    private fun ref(prompt: String, kind: String, name: String): String =
        Regex("(e\\d+)\\W+$kind \"${Regex.escape(name)}\"").findAll(prompt).lastOrNull()?.groupValues?.get(1) ?: error("No $kind \"$name\" in: ${prompt.takeLast(1200)}")

    private fun click(prompt: String, kind: String, name: String) = """{"action":"click","ref":"${ref(prompt, kind, name)}"}"""

    @Test
    fun itFollowsALinkAndAnswersFromThePage() {
        script = { if ("closed on 6 January" in it) """{"action":"finish","text":"On 6 January."}""" else click(it, "link", "Opening hours") }
        write("Start at ${site.address}/ and say when the parcel office is closed.")
        until("the answer") { "On 6 January." in says() }
        assertTrue("the live page is in the app from the start", onMain { inTheApp() })
        assertTrue("it names the page the answer came from: ${says()}", "${site.address}/holiday" in says())
        assertEquals("Start", onMain { find<Button>(Main.GO).text.toString() })
    }

    @Test
    fun oneBatchTypesAndChoosesAndThePageSeesAPerson() {
        script = {
            when {
                "Counted 1" in it -> """{"action":"finish","text":"Filled in."}"""
                "Name Sam. Size Large." in it -> click(it, "button", "Count")
                else -> """{"action":"batch","steps":[{"action":"type","ref":"${ref(it, "textbox", "Name")}","text":"Sam","clear":true},{"action":"select","ref":"${ref(it, "combobox", "Size")}","option":"Large"}]}"""
            }
        }
        write("Start at ${site.address}/order and fill in Sam and Large.")
        until("the form is filled in") { "Filled in." in says() }
        val last = asked.last()
        assertTrue(last, "typed-true" in last && "chosen-true" in last)
        assertTrue(last, "pressed-true-touch-visible" in last)
        assertFalse(last, "typed-false" in last || "chosen-false" in last || "found-peach" in last)
    }

    @Test
    fun aFormIsNotSentAndTheReasonIsShown() {
        script = { click(it, "button", "Subscribe") }
        write("Start at ${site.address}/order and subscribe me.")
        until("refused") { onMain { find<Button>(Main.GO).text.toString() } == "Start" }
        assertFalse("${site.seen}", site.seen.any { it.startsWith("POST") })
        assertTrue(Job.story.any { "this job does not allow that" in (it.text("text") ?: "") })
    }

    @Test
    fun enterInAFieldDoesNotSendTheFormEither() {
        script = {
            val name = ref(it, "textbox", "Name")
            if ("Name Sam" in it) """{"action":"press","ref":"$name","key":"Enter"}""" else """{"action":"type","ref":"$name","text":"Sam"}"""
        }
        write("Start at ${site.address}/order and fill in Sam.")
        until("refused") { onMain { find<Button>(Main.GO).text.toString() } == "Start" }
        assertFalse("${site.seen}", site.seen.any { it.startsWith("POST") })
    }

    @Test
    fun itReadsTwoLinksAtOnceAndStaysOnThePage() {
        script = {
            if ("12 a month" in it && "9 a month" in it) """{"action":"finish","text":"The large plan, at 9."}"""
            else """{"action":"get","refs":["${ref(it, "link", "Small plan")}","${ref(it, "link", "Large plan")}"]}"""
        }
        write("Start at ${site.address}/plans and say which plan is cheapest.")
        until("both were read") { "The large plan, at 9." in says() }
        assertEquals("${site.address}/plans", onMain { Job.now?.session?.page?.view?.url })
        assertTrue("${site.seen}", "GET /small" in site.seen && "GET /large" in site.seen)
    }

    @Test
    fun itScrollsWithAFingerAndGoesBack() {
        var scrolled = false
        script = {
            when {
                "Page: Long page" in it && !scrolled -> { scrolled = true; """{"action":"scroll","by":"page"}""" }
                "Page: Long page" in it -> """{"action":"back"}"""
                scrolled -> """{"action":"finish","text":"Back again."}"""
                else -> click(it, "link", "Long page")
            }
        }
        write("Start at ${site.address}/ and look at the long page.")
        until("went back") { "Back again." in says() }
        assertTrue(asked.any { "scroll" in it.substringAfter("Done so far") })
    }

    @Test
    fun aQuestionIsAnsweredWithYesNoOrWords() {
        script = {
            when {
                "blue" in it -> """{"action":"finish","text":"Blue it is."}"""
                "Which colour" in it -> """{"action":"ask","text":"A colour?"}"""
                "Really" in it -> """{"action":"ask","text":"Which colour, then?"}"""
                else -> """{"action":"ask","text":"Really?"}"""
            }
        }
        write("Start at ${site.address}/ and choose.")
        until("the first question") { "Really?" in says() }
        press(Main.YES)
        until("the second question") { "Which colour, then?" in says() }
        press(Main.NO)
        until("the third question") { "A colour?" in says() }
        assertEquals("Answer", onMain { find<Button>(Main.GO).text.toString() })
        write("blue")
        until("the answer was used") { "Blue it is." in says() }
    }

    @Test
    fun aFingerOnThePageTakesItAndOnlyTheButtonGivesItBack() {
        var held = true
        script = {
            while (held) delay(50)
            if ("Counted 1" in it) """{"action":"finish","text":"It was counted."}""" else """{"action":"wait","for":300}"""
        }
        write("Start at ${site.address}/order and wait.")
        until("the model is asked") { asked.isNotEmpty() }
        until("the live page is in the app") { onMain { inTheApp() } }
        val spot = onMain {
            val page = Job.now!!.session!!.page!!.view
            IntArray(2).also { page.getLocationOnScreen(it) }.let { it[0] + page.width / 2f to it[1] + page.height * 0.8f }
        }
        SystemClock.sleep(700) // The window's opening movement is over, so it is where it says it is.
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            phone.sendPointerSync(MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, spot.first, spot.second, 0))
        }
        until("the page is the person's") { "The page is yours" in says() }
        held = false
        SystemClock.sleep(1500)
        assertEquals("the agent asked nothing while the page was the person's", 1, asked.size)
        press(Main.GIVE)
        until("it looks again") { asked.size > 1 }
        press(Main.GO)
        until("stopped") { onMain { find<Button>(Main.GO).text.toString() } == "Start" }
    }

    @Test
    fun itGoesOnWithTheAppGoneAndTheSamePageComesBack() {
        var steps = 0
        script = {
            when {
                "Counted 4" in it -> { while (Job.window == null) delay(50); """{"action":"finish","text":"Counted to 4."}""" }
                steps++ == 0 -> { while (Job.window != null) delay(50); click(it, "button", "Count") }
                else -> click(it, "button", "Count")
            }
        }
        write("Start at ${site.address}/order and count to 4.")
        until("the model is asked") { asked.isNotEmpty() }
        onMain { app.moveTaskToBack(true) }
        until("it counted with the app gone", 60_000) { asked.any { "Counted 4" in it } }
        assertFalse(asked.last(), "hidden" in asked.last())
        phone.targetContext.startActivity(Intent(phone.targetContext, Main::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        until("the answer") { "Counted to 4." in says() }
        assertTrue("the live page is in the app", onMain { inTheApp() })
    }

    @Test
    fun aJobThatEndsWhileTheAppIsAwayIsToldWhenThePersonComesBack() {
        script = { while (Job.window != null) delay(50); if ("closed on 6 January" in it) """{"action":"finish","text":"On 6 January."}""" else click(it, "link", "Opening hours") }
        write("Start at ${site.address}/ and say when the parcel office is closed.")
        until("the model is asked") { asked.isNotEmpty() }
        onMain { app.moveTaskToBack(true) }
        until("the job is over and gone") { asked.size > 1 && Job.now == null }
        phone.targetContext.startActivity(Intent(phone.targetContext, Main::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        until("it is told") { "On 6 January." in says() && "${site.address}/holiday" in says() }
        assertEquals("Start", onMain { find<Button>(Main.GO).text.toString() })
    }

    @Test
    fun stopStopsAndAModelThatIsNotThereIsSaidPlainly() {
        script = { delay(60_000); "" }
        write("Start at ${site.address}/ and wait.")
        until("the model is asked") { asked.isNotEmpty() }
        press(Main.GO)
        until("stopped") { onMain { find<Button>(Main.GO).text.toString() } == "Start" }

        // The address is set in the app's own window, and then nothing answers there.
        press(Main.MODEL)
        until("the window for the address") { app.getSystemService(android.view.inputmethod.InputMethodManager::class.java) != null && !onMain { app.hasWindowFocus() } }
        phone.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        until("it is closed") { onMain { app.hasWindowFocus() } }
        val before = Job.settings(app).getString("model", null)
        Job.settings(app).edit().putString("model", "http://127.0.0.1:9/v1").commit()
        try {
            Job.modelForTests = null
            write("Start at ${site.address}/ and say when it is closed.")
            until("it says so") { "No model answers at http://127.0.0.1:9/v1" in says() }
        } finally {
            Job.settings(app).edit().apply { if (before == null) remove("model") else putString("model", before) }.commit()
        }
    }

    private fun withModel(where: String, work: () -> Unit) {
        val before = Job.settings(app).getString("model", null)
        Job.settings(app).edit().putString("model", where).commit()
        Job.modelForTests = null
        try { work() } finally {
            Job.settings(app).edit().apply { if (before == null) remove("model") else putString("model", before) }.commit()
        }
    }

    @Test
    fun aModelFileThatIsNotThereIsSaidPlainly() = withModel("/data/local/tmp/peach/none.litertlm") {
        write("Start at ${site.address}/ and say when it is closed.")
        until("it says so") { "There is no model that this app can read at /data/local/tmp/peach/none.litertlm" in says() }
    }

    /** No part is played here: the app runs the model itself, beside the browser. Skipped where no model was put. */
    @Test
    fun theModelInThisAppFindsTheAnswerByItself() {
        val file = File("/data/local/tmp/peach/model.litertlm")
        assumeTrue("A model at $file", file.canRead())
        val memory = ActivityManager.MemoryInfo()
        fun free() = phone.targetContext.getSystemService(ActivityManager::class.java).run { getMemoryInfo(memory); memory.availMem / 1_000_000 }
        val before = free()
        var least = before
        withModel(file.path) {
            write("Start at ${site.address}/ and tell me on which day the parcel office is closed.")
            until("the answer", 5 * 60_000) { least = minOf(least, free()); onMain { find<Button>(Main.GO).text.toString() } == "Start" }
        }
        val timings = File(phone.targetContext.filesDir, "job.jsonl").readLines().filter { "\"timing\"" in it }
        val report = "MEASURED free before $before MB, least $least MB\n" + timings.joinToString("\n")
        Log.i("PEACH", report)
        phone.sendStatus(0, Bundle().apply { putString("stream", "\n$report\nsaid: ${says()}\n") })
        assertTrue("${says()} ${site.seen}", "6 January" in says() || "January 6" in says())
        assertTrue("it went to the page itself: ${site.seen}", "GET /holiday" in site.seen)
    }
}
