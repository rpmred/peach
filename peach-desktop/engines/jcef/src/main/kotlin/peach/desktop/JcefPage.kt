package peach.desktop

import java.awt.BorderLayout
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.swing.JFrame
import javax.swing.SwingUtilities
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import me.friwi.jcefmaven.CefAppBuilder
import org.cef.CefApp
import org.cef.CefClient
import org.cef.browser.CefBrowser
import org.cef.browser.CefFrame
import org.cef.handler.CefLoadHandler
import org.cef.handler.CefLoadHandlerAdapter

/**
 * One page in Chromium Embedded Framework, with the same few methods that `chrome.js` gives
 * the host. The browser is part of this program, so its DevTools commands are called from
 * inside: no port is open, and no other program can drive it.
 *
 * [reader] is the text of `page.js`, the same file every engine uses.
 */
class JcefPage(reader: String) : AutoCloseable {
    private val functions = reader.replace("export function", "function")
    private val client: CefClient = app.createClient()
    private val loads = LinkedBlockingQueue<String>()
    private lateinit var browser: CefBrowser
    private lateinit var window: JFrame

    /** How the site answered the last page that finished loading. */
    @Volatile
    var status = 0
        private set

    /** Load an address in a window of its own. Returns what went wrong, or null when it has loaded. */
    fun open(url: String): String? {
        client.addLoadHandler(object : CefLoadHandlerAdapter() {
            override fun onLoadEnd(browser: CefBrowser, frame: CefFrame, httpStatusCode: Int) {
                if (!frame.isMain) return
                status = httpStatusCode
                loads.offer("")
            }

            override fun onLoadError(
                browser: CefBrowser, frame: CefFrame, errorCode: CefLoadHandler.ErrorCode, errorText: String, failedUrl: String,
            ) {
                if (frame.isMain) loads.offer(errorText.ifEmpty { errorCode.name })
            }
        })
        browser = client.createBrowser(url, false, false)
        SwingUtilities.invokeAndWait {
            window = JFrame("Peach")
            window.contentPane.add(browser.uiComponent, BorderLayout.CENTER)
            window.setSize(1280, 800)
            window.isVisible = true
        }
        val problem = loads.poll(90, TimeUnit.SECONDS) ?: return "The page did not load in time"
        return problem.ifEmpty { null }
    }

    /** One DevTools command, sent from inside the program. */
    fun command(method: String, parameters: JsonObject = JsonObject(emptyMap())): JsonObject {
        val client = browser.devToolsClient ?: error("This browser has no DevTools client yet")
        val asked = if (parameters.isEmpty()) client.executeDevToolsMethod(method) else client.executeDevToolsMethod(method, parameters.toString())
        val answer = asked.get(30, TimeUnit.SECONDS)
        return Json.parseToJsonElement(answer).jsonObject
    }

    /** A fresh world in the page that the page's own scripts cannot see into, holding the reader. */
    fun world(): Int {
        val frame = command("Page.getFrameTree").getValue("frameTree").jsonObject.getValue("frame").jsonObject
        val made = command("Page.createIsolatedWorld", buildJsonObject { put("frameId", frame.getValue("id").jsonPrimitive.content) })
        val world = made.getValue("executionContextId").jsonPrimitive.int
        evaluate(functions + "\ntrue", world)
        return world
    }

    /** Run one call of `page.js`, such as `collect("o-1")`, in a world and return what it returns. */
    fun run(world: Int, call: String): JsonElement? = evaluate(call, world)

    /** Evaluate in the page's own world, as the page's scripts would. Only tests need this. */
    fun asThePage(expression: String): JsonElement? = evaluate(expression, null)

    private fun evaluate(expression: String, world: Int?): JsonElement? {
        val answer = command("Runtime.evaluate", buildJsonObject {
            put("expression", expression)
            put("returnByValue", true)
            world?.let { put("contextId", it) }
        })
        answer["exceptionDetails"]?.let { error("The page script failed: $it") }
        return answer.getValue("result").jsonObject["value"]
    }

    /** A real press and release of the mouse at a point in the page. */
    fun press(x: Double, y: Double) {
        fun mouse(type: String, pressed: Boolean) = command("Input.dispatchMouseEvent", buildJsonObject {
            put("type", type); put("x", x); put("y", y)
            if (pressed) { put("button", "left"); put("clickCount", 1) }
        })
        mouse("mouseMoved", false)
        mouse("mousePressed", true)
        mouse("mouseReleased", true)
    }

    override fun close() {
        browser.close(true)
        client.dispose()
        SwingUtilities.invokeLater { window.dispose() }
    }

    companion object {
        /** The engine, started once for the whole program. Its files are kept in `build/jcef`. */
        val app: CefApp by lazy {
            CefAppBuilder().apply {
                setInstallDir(File(System.getProperty("peach.jcef", "build/jcef")))
                cefSettings.windowless_rendering_enabled = false
                // GitHub's Linux machines do not allow Chromium's sandbox.
                if (System.getenv("PEACH_NO_SANDBOX") != null) addJcefArgs("--no-sandbox")
            }.build()
        }
    }
}
