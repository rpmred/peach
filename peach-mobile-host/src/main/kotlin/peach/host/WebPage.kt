package peach.host

import android.annotation.SuppressLint
import android.content.Context
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.JavaScriptExecutionException
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.ProfileStore
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.webkit.WebViewOutcomeReceiver
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/** The page has moved on, so what the host knew about it is no longer true. */
class PageGone(message: String) : Exception(message)

/**
 * One web page in Android's WebView. This is the only file that knows which engine it is.
 *
 * The shared script runs in a world of its own, which the page's scripts cannot see. Touches, keys
 * and text enter the way a finger and a keyboard do, so the page gets the same events from them.
 */
@SuppressLint("SetJavaScriptEnabled")
class WebPage(context: Context, script: String, signedOut: Boolean = false, private val mayOpen: (String) -> Boolean) {
    /** The view's context can change, so the same page can move from a hidden display to the app's window. */
    val around = MutableContextWrapper(context)
    val view = WebView(around)

    /** Called when a finger, and not this class, touches the page. */
    var onTouched: () -> Unit = {}

    var status = 0
        private set
    var challenge = false
        private set
    private var failed: String? = null

    /** The document that is open now, as our own world sees it. */
    private var document: JavaScriptReplyProxy? = null
    private var loading = CompletableDeferred<Unit>()
    private var acting = false

    init {
        check(WebViewFeature.isFeatureSupported(WebViewFeature.JS_INJECTION_IN_FRAME_AND_WORLD)) {
            "This phone's WebView is too old: it cannot keep Peach's script apart from the page's own."
        }
        if (signedOut) {
            check(WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) { "This WebView has no separate profiles." }
            ProfileStore.getInstance().getOrCreateProfile("signed-out")
            WebViewCompat.setProfile(view, "signed-out")
        }
        view.settings.javaScriptEnabled = true
        view.settings.domStorageEnabled = true
        view.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
        val world = WebViewCompat.getExecutionWorld(view, "peach")
        val everywhere = setOf("*")
        WebViewCompat.addWebMessageListener(view, "peachPort", everywhere, world, object : WebViewCompat.WebMessageListener {
            override fun onPostMessage(view: WebView, message: WebMessageCompat, origin: Uri, isMainFrame: Boolean, reply: JavaScriptReplyProxy) {
                if (isMainFrame) document = reply
            }
        })
        val functions = script.replace(Regex("(?m)^export "), "")
        WebViewCompat.addJavaScriptOnEvent(
            view,
            "$functions\nglobalThis.peachScript = {collect, locate, watch, watched};\npeachPort.postMessage('here');",
            WebViewCompat.INJECTION_EVENT_DOCUMENT_START, everywhere, world,
        )
        view.webViewClient = Client()
        view.setOnTouchListener { _, event ->
            if (!acting && event.actionMasked == MotionEvent.ACTION_DOWN) onTouched()
            false
        }
    }

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
            request.isForMainFrame && !mayOpen(request.url.toString())

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            status = 0
            challenge = false
            failed = null
            if (loading.isCompleted) loading = CompletableDeferred()
        }

        override fun onPageFinished(view: WebView, url: String) {
            loading.complete(Unit)
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
            if (!request.isForMainFrame) return
            status = response.statusCode
            challenge = response.responseHeaders.orEmpty().any { it.key.equals("cf-mitigated", true) && it.value == "challenge" }
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) failed = error.description.toString()
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            document = null
            failed = "The page's process ended."
            loading.complete(Unit)
            return true
        }
    }

    /** Open an address. Returns what went wrong, or nothing. */
    suspend fun open(url: String): String? {
        failed = null
        loading = CompletableDeferred()
        view.loadUrl(url)
        loaded()
        return failed
    }

    /** Wait until the page has loaded, for at most [most] milliseconds. A slow page is used as it is. */
    suspend fun loaded(most: Long = 15_000) {
        withTimeoutOrNull(most) { loading.await() }
    }

    /** Run one of the shared script's functions in our own world and return what it returns. */
    suspend fun run(expression: String): JsonElement {
        val here = document ?: throw PageGone("There is no page to read.")
        val text = withTimeout(5_000) {
            suspendCancellableCoroutine<String?> { waiting ->
                here.executeJavaScript(
                    "JSON.stringify($expression ?? null)",
                    object : WebViewOutcomeReceiver<String, JavaScriptExecutionException> {
                        override fun onResult(result: String?) { if (waiting.isActive) waiting.resume(result) }
                        override fun onError(error: JavaScriptExecutionException) {
                            if (waiting.isActive) waiting.resumeWithException(PageGone(error.message ?: "The page script failed."))
                        }
                    },
                )
            }
        } ?: return JsonPrimitive(null as String?)
        // The answer may come as the text itself or as that text written as JSON once more.
        val value = Json.parseToJsonElement(text)
        return if (value is JsonPrimitive && value.isString) Json.parseToJsonElement(value.content) else value
    }

    /** A finger down and up at a point, in the page's own pixels. [width] is how wide the page says it is. */
    suspend fun tap(x: Double, y: Double, width: Double) {
        val down = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, down, x, y, width)
        delay(85)
        touch(MotionEvent.ACTION_UP, down, x, y, width)
    }

    /** A finger that drags the page up or down by most of its height. */
    suspend fun swipe(forward: Boolean, width: Double, height: Double) {
        val from = if (forward) height * 0.8 else height * 0.2
        val to = height - from
        val down = SystemClock.uptimeMillis()
        val x = width * 0.5
        touch(MotionEvent.ACTION_DOWN, down, x, from, width)
        for (part in 1..16) {
            delay(16)
            touch(MotionEvent.ACTION_MOVE, down, x, from + (to - from) * part / 16, width)
        }
        // Resting before it lifts, the finger does not throw the page on.
        delay(120)
        touch(MotionEvent.ACTION_MOVE, down, x, to, width)
        touch(MotionEvent.ACTION_UP, down, x, to, width)
    }

    private fun touch(action: Int, down: Long, x: Double, y: Double, width: Double) {
        val scale = view.width / width
        val who = arrayOf(MotionEvent.PointerProperties().apply { toolType = MotionEvent.TOOL_TYPE_FINGER })
        val at = arrayOf(MotionEvent.PointerCoords().apply {
            this.x = (x * scale).toFloat()
            this.y = (y * scale).toFloat()
            pressure = 0.6f
            size = 0.1f
            touchMajor = 90f
            touchMinor = 80f
        })
        val event = MotionEvent.obtain(
            down, SystemClock.uptimeMillis(), action, 1, who, at, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0,
        )
        acting = true
        try {
            view.dispatchTouchEvent(event)
        } finally {
            acting = false
            event.recycle()
        }
    }

    /** Put text into the field that has the focus, as a keyboard on the screen does. */
    fun write(text: String, clear: Boolean): Boolean {
        val keyboard = view.onCreateInputConnection(EditorInfo()) ?: return false
        if (clear) keyboard.performContextMenuAction(android.R.id.selectAll)
        return keyboard.commitText(text, 1)
    }

    /** Press a key by the name that web pages use for it. Returns false for a key this host does not have. */
    fun key(name: String): Boolean {
        val code = when (name.lowercase()) {
            "enter", "return" -> KeyEvent.KEYCODE_ENTER
            "escape" -> KeyEvent.KEYCODE_ESCAPE
            "tab" -> KeyEvent.KEYCODE_TAB
            "space", " " -> KeyEvent.KEYCODE_SPACE
            "backspace" -> KeyEvent.KEYCODE_DEL
            "arrowdown" -> KeyEvent.KEYCODE_DPAD_DOWN
            "arrowup" -> KeyEvent.KEYCODE_DPAD_UP
            "arrowleft" -> KeyEvent.KEYCODE_DPAD_LEFT
            "arrowright" -> KeyEvent.KEYCODE_DPAD_RIGHT
            "pagedown" -> KeyEvent.KEYCODE_PAGE_DOWN
            "pageup" -> KeyEvent.KEYCODE_PAGE_UP
            else -> return false
        }
        view.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        view.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        return true
    }

    /** Spell a word key by key. A list with the focus jumps to the option that begins with it. */
    fun spell(word: String): Boolean {
        val events = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(word.toCharArray()) ?: return false
        events.forEach { view.dispatchKeyEvent(it) }
        return true
    }

    fun close() {
        onTouched = {}
        document = null
        (view.parent as? android.view.ViewGroup)?.removeView(view)
        view.destroy()
    }
}
