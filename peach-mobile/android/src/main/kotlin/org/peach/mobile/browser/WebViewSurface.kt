package org.peach.mobile.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.MutableContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.*
import androidx.webkit.*
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import peach.agent.DialogInfo
import peach.agent.ToolSpec

/** Android system [WebView] implementation of [BrowserSurface] using isolated-world JS injection. */
@SuppressLint("SetJavaScriptEnabled")
class WebViewSurface(
    context: Context,
    override val surfaceId: String,
    script: String,
    signedOut: Boolean = false,
) : BrowserSurface {
    val contextWrapper = MutableContextWrapper(context)
    val webView = WebView(contextWrapper)

    override var onUserTouch: () -> Unit = {}
    override var onMayOpen: (String) -> Boolean = { true }
    override var onNavigationChanged: (url: String, title: String, loading: Boolean) -> Unit = { _, _, _ -> }
    var onDialog: ((DialogInfo, JsResult) -> Boolean)? = null

    override val currentUrl: String? get() = webView.url
    override val canGoBack: Boolean get() = webView.canGoBack()
    override val canGoForward: Boolean get() = webView.canGoForward()
    override val progress: Int get() = webView.progress

    private var httpStatus = 0
    private var challenge = false
    private var loadError: String? = null
    private val isolatedWorld = WebViewFeature.isFeatureSupported(WebViewFeature.JS_INJECTION_IN_FRAME_AND_WORLD)
    private val extractorScript = script
    @Volatile private var documentProxy: JavaScriptReplyProxy? = null
    private var proxyReady = CompletableDeferred<Unit>()
    private var loading = CompletableDeferred<Unit>().apply { complete(Unit) }
    private var injectingTouch = false
    private val pendingDialogs = CopyOnWriteArrayList<DialogInfo>()
    private val pendingToolCalls = ConcurrentHashMap<String, CancellableContinuation<String>>()

    init {
        if (signedOut && WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            ProfileStore.getInstance().getOrCreateProfile("peach-signed-out")
            WebViewCompat.setProfile(webView, "peach-signed-out")
        }
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
        val allOrigins = setOf("*")
        if (isolatedWorld) {
            val world = WebViewCompat.getExecutionWorld(webView, "peach")
            WebViewCompat.addWebMessageListener(webView, "peachPort", allOrigins, world) { _, _: WebMessageCompat, _: Uri, isMainFrame, reply ->
                if (isMainFrame) { documentProxy = reply; proxyReady.complete(Unit) }
            }
            WebViewCompat.addJavaScriptOnEvent(
                webView, "$script\npeachPort.postMessage('ready');",
                WebViewCompat.INJECTION_EVENT_DOCUMENT_START, allOrigins, world,
            )
        } else if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(webView, script, allOrigins)
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(webView, "peachToolBridge", allOrigins) { _, msg: WebMessageCompat, _: Uri, isMainFrame, _ ->
                if (!isMainFrame) return@addWebMessageListener
                val obj = runCatching { Json.parseToJsonElement(msg.data.orEmpty()).jsonObject }.getOrNull() ?: return@addWebMessageListener
                val id = obj.str("id") ?: return@addWebMessageListener
                pendingToolCalls.remove(id)?.let { cont -> if (cont.isActive) cont.resume(obj.str("res").orEmpty()) }
            }
        }
        webView.webViewClient = Client()
        webView.webChromeClient = Chrome()
        webView.setOnTouchListener { _, event ->
            if (!injectingTouch && event.actionMasked == MotionEvent.ACTION_DOWN) onUserTouch()
            false
        }
    }

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
            request.isForMainFrame && !onMayOpen(request.url.toString())

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            httpStatus = 0; challenge = false; loadError = null; pendingDialogs.clear()
            failPendingToolCalls("Page navigated during site tool call.")
            documentProxy = null
            if (proxyReady.isCompleted) proxyReady = CompletableDeferred()
            if (loading.isCompleted) loading = CompletableDeferred()
            onNavigationChanged(url, view.title.orEmpty(), true)
        }

        override fun onPageFinished(view: WebView, url: String) {
            loading.complete(Unit)
            onNavigationChanged(url, view.title.orEmpty(), false)
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
            if (!request.isForMainFrame) return
            httpStatus = response.statusCode
            challenge = response.responseHeaders.orEmpty().any { it.key.equals("cf-mitigated", true) && it.value == "challenge" }
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) loadError = error.description.toString()
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            documentProxy = null; loadError = "Render process ended."
            failPendingToolCalls("Render process ended.")
            proxyReady.complete(Unit); loading.complete(Unit); return true
        }
    }

    private inner class Chrome : WebChromeClient() {
        override fun onReceivedTitle(v: WebView, t: String?) = onNavigationChanged(v.url.orEmpty(), t.orEmpty(), v.progress < 100)
        override fun onProgressChanged(v: WebView, p: Int) = onNavigationChanged(v.url.orEmpty(), v.title.orEmpty(), p < 100)
        private fun handleDialog(kind: String, msg: String?, result: JsResult): Boolean {
            val info = DialogInfo(kind, msg.orEmpty().take(500))
            if (onDialog?.invoke(info, result) == true) return true
            pendingDialogs.add(info); result.cancel(); return true
        }
        override fun onJsAlert(v: WebView, u: String?, m: String?, r: JsResult) = handleDialog("alert", m, r)
        override fun onJsConfirm(v: WebView, u: String?, m: String?, r: JsResult) = handleDialog("confirm", m, r)
        override fun onJsPrompt(v: WebView, u: String?, m: String?, d: String?, r: JsPromptResult) = handleDialog("prompt", m, r)
        override fun onJsBeforeUnload(v: WebView, u: String?, m: String?, r: JsResult) = handleDialog("beforeunload", m, r)
    }

    override suspend fun open(url: String): String? = withContext(Dispatchers.Main.immediate) {
        loadError = null; loading.complete(Unit); loading = CompletableDeferred()
        webView.loadUrl(url); waitForLoad(); loadError
    }

    override suspend fun waitForLoad(timeoutMs: Long) { withTimeoutOrNull(timeoutMs) { loading.await() } }

    override suspend fun collectObservation(observationId: String, hostTools: List<ToolSpec>): SurfaceLook {
        val seen = runIsolated("peachScript.collect(${quote(observationId)})") as? JsonObject
            ?: throw PageGoneException("Observation returned no object.")
        val dialogs = pendingDialogs.toList(); pendingDialogs.clear()
        return ObservationParser.parse(observationId, surfaceId, seen, httpStatus, challenge, dialogs, hostTools)
    }

    override suspend fun locate(observationId: String, ref: String): ElementSpot {
        val obj = runIsolated("peachScript.locate(${quote(observationId)}, ${quote(ref)})") as? JsonObject ?: return ElementSpot(gone = "stale")
        return ElementSpot(obj.num("x"), obj.num("y"), obj.str("gone"))
    }

    override suspend fun resolveLink(observationId: String, ref: String): String? =
        (runIsolated("peachScript.leads(${quote(observationId)}, ${quote(ref)})") as? JsonObject)?.str("url")

    override suspend fun startWatch(): Boolean = (runIsolated("peachScript.watch()") as? JsonPrimitive)?.content == "true"

    override suspend fun readWatch(): WatchState? {
        val obj = runIsolated("peachScript.watched()") as? JsonObject ?: return null
        return WatchState(obj.num("changes").toInt(), obj.num("quiet"), obj.str("ready").orEmpty(), obj.flag("moved"), obj.flag("elsewhere"))
    }

    override suspend fun tap(x: Double, y: Double, pageWidth: Double) = withContext(Dispatchers.Main.immediate) {
        val down = SystemClock.uptimeMillis()
        dispatchTouch(MotionEvent.ACTION_DOWN, down, x, y, pageWidth)
        delay(80)
        dispatchTouch(MotionEvent.ACTION_UP, down, x, y, pageWidth)
    }

    override suspend fun swipe(forward: Boolean, pageWidth: Double, pageHeight: Double) = withContext(Dispatchers.Main.immediate) {
        val from = if (forward) pageHeight * 0.8 else pageHeight * 0.2
        val to = pageHeight - from
        val down = SystemClock.uptimeMillis()
        dispatchTouch(MotionEvent.ACTION_DOWN, down, pageWidth * 0.5, from, pageWidth)
        for (step in 1..12) { delay(16); dispatchTouch(MotionEvent.ACTION_MOVE, down, pageWidth * 0.5, from + (to - from) * step / 12, pageWidth) }
        delay(100); dispatchTouch(MotionEvent.ACTION_UP, down, pageWidth * 0.5, to, pageWidth)
    }

    private fun dispatchTouch(action: Int, downTime: Long, x: Double, y: Double, pageWidth: Double) {
        val scale = if (pageWidth > 0.0) webView.width / pageWidth else 1.0
        val props = arrayOf(MotionEvent.PointerProperties().apply { toolType = MotionEvent.TOOL_TYPE_FINGER })
        val coords = arrayOf(MotionEvent.PointerCoords().apply { this.x = (x * scale).toFloat(); this.y = (y * scale).toFloat(); pressure = 0.6f; size = 0.1f })
        val ev = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, 1, props, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        injectingTouch = true
        try { webView.dispatchTouchEvent(ev) } finally { injectingTouch = false; ev.recycle() }
    }

    override suspend fun typeText(text: String, clear: Boolean): Boolean = withContext(Dispatchers.Main.immediate) {
        webView.requestFocus()
        if (clear) {
            val now = SystemClock.uptimeMillis()
            webView.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A, 0, KeyEvent.META_CTRL_ON))
            webView.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_A, 0, KeyEvent.META_CTRL_ON))
            webView.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL, 0))
            webView.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL, 0))
        }
        val ic = webView.onCreateInputConnection(EditorInfo())
        if (ic != null) {
            if (clear) ic.performContextMenuAction(android.R.id.selectAll)
            if (ic.commitText(text, 1)) return@withContext true
        }
        val events = android.view.KeyCharacterMap.load(android.view.KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(text.toCharArray())
            ?: return@withContext false
        events.forEach { webView.dispatchKeyEvent(it) }
        true
    }

    override suspend fun readFieldValue(observationId: String, ref: String): String? =
        (runIsolated("peachScript.holds(${quote(observationId)}, ${quote(ref)})") as? JsonObject)?.str("value")

    override suspend fun focusControl(observationId: String, ref: String): Boolean =
        (runIsolated("peachScript.focus(${quote(observationId)}, ${quote(ref)})") as? JsonObject)?.str("gone") == null

    override suspend fun selectOption(observationId: String, ref: String, option: String): Boolean =
        (runIsolated("peachScript.choose(${quote(observationId)}, ${quote(ref)}, ${quote(option)})") as? JsonObject)?.flag("chosen") == true

    override suspend fun pressKey(key: String): Boolean = withContext(Dispatchers.Main.immediate) {
        val code = when (key.lowercase()) {
            "enter", "return" -> KeyEvent.KEYCODE_ENTER; "escape" -> KeyEvent.KEYCODE_ESCAPE
            "tab" -> KeyEvent.KEYCODE_TAB; "space", " " -> KeyEvent.KEYCODE_SPACE
            "backspace" -> KeyEvent.KEYCODE_DEL; "arrowdown" -> KeyEvent.KEYCODE_DPAD_DOWN
            "arrowup" -> KeyEvent.KEYCODE_DPAD_UP; "arrowleft" -> KeyEvent.KEYCODE_DPAD_LEFT
            "arrowright" -> KeyEvent.KEYCODE_DPAD_RIGHT; "pagedown" -> KeyEvent.KEYCODE_PAGE_DOWN
            "pageup" -> KeyEvent.KEYCODE_PAGE_UP; else -> return@withContext false
        }
        webView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        webView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        true
    }

    override suspend fun goBack(): Boolean = withContext(Dispatchers.Main.immediate) { if (webView.canGoBack()) { webView.goBack(); true } else false }
    override suspend fun goForward(): Boolean = withContext(Dispatchers.Main.immediate) { if (webView.canGoForward()) { webView.goForward(); true } else false }
    override suspend fun reload() = withContext(Dispatchers.Main.immediate) { webView.reload() }

    override suspend fun invokeSiteTool(name: String, argumentsJson: String): String = withContext(Dispatchers.Main.immediate) {
        val safeArgs = runCatching { Json.parseToJsonElement(argumentsJson).toString() }.getOrElse { "{}" }
        val callId = UUID.randomUUID().toString()
        withTimeout(10_000) {
            suspendCancellableCoroutine { cont ->
                pendingToolCalls[callId] = cont
                cont.invokeOnCancellation { pendingToolCalls.remove(callId) }
                val js = """(async()=>{const id=${quote(callId)};try{if(typeof window.peachInvokeSiteTool!=='function'){peachToolBridge.postMessage(JSON.stringify({id,res:JSON.stringify({error:'site tool handler unavailable'})}));return;}const out=await window.peachInvokeSiteTool(${quote(name)},JSON.parse(${quote(safeArgs)}));peachToolBridge.postMessage(JSON.stringify({id,res:typeof out==='string'?out:JSON.stringify(out)}));}catch(e){peachToolBridge.postMessage(JSON.stringify({id,res:JSON.stringify({error:String(e)})}));}})()"""
                webView.evaluateJavascript(js, null)
            }
        }
    }

    private suspend fun runIsolated(expression: String): JsonElement = withContext(Dispatchers.Main.immediate) {
        val raw = if (isolatedWorld) {
            if (documentProxy == null) withTimeoutOrNull(3_000) { proxyReady.await() }
            val proxy = documentProxy ?: throw PageGoneException("No active document proxy.")
            withTimeout(5_000) {
                suspendCancellableCoroutine<String?> { cont ->
                    proxy.executeJavaScript("JSON.stringify($expression ?? null)", object : WebViewOutcomeReceiver<String, JavaScriptExecutionException> {
                        override fun onResult(result: String?) { if (cont.isActive) cont.resume(result) }
                        override fun onError(error: JavaScriptExecutionException) {
                            if (cont.isActive) cont.resumeWithException(PageGoneException(error.message ?: "JS execution failed."))
                        }
                    })
                }
            }
        } else {
            val wrapped = "(() => { if (!globalThis.peachScript) { $extractorScript } return JSON.stringify($expression ?? null); })()"
            withTimeout(5_000) {
                suspendCancellableCoroutine<String?> { cont ->
                    webView.evaluateJavascript(wrapped) { result -> if (cont.isActive) cont.resume(result) }
                }
            }
        } ?: return@withContext JsonPrimitive(null as String?)
        val el = Json.parseToJsonElement(raw)
        if (el is JsonPrimitive && el.isString) Json.parseToJsonElement(el.content) else el
    }

    private fun failPendingToolCalls(reason: String) {
        pendingToolCalls.values.forEach { if (it.isActive) it.resumeWithException(PageGoneException(reason)) }
        pendingToolCalls.clear()
    }

    override fun close() {
        onUserTouch = {}; documentProxy = null
        pendingToolCalls.values.forEach { if (it.isActive) it.cancel() }; pendingToolCalls.clear()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
    }

    companion object {
        private fun quote(text: String): String = JsonPrimitive(text).toString()
        fun loadExtractorScript(context: Context): String = context.assets.open("peach_page.js").bufferedReader().use { it.readText() }
    }
}
