package peach.desktop

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** What every engine of the test bed is asked to do. See ../../../../../../README.md. */
class JcefPageTest {
    // What a page can tell: whether a click was real, and its own height at load and at each change.
    private val report = """
        <script>addEventListener('click', e => navigator.sendBeacon('/clicked?trusted=' + e.isTrusted + '&on=' + location.pathname), true);
        navigator.sendBeacon('/height?at=load&is=' + innerHeight + '&on=' + location.pathname);
        addEventListener('resize', () => navigator.sendBeacon('/height?at=resize&is=' + innerHeight + '&on=' + location.pathname));
        window.found = typeof collect + ' ' + typeof peachPage;</script>
    """.trimIndent()
    private val pages = mapOf(
        "/" to "<!doctype html><meta charset=utf-8><title>Parcel office</title><h1>Parcel office</h1>" +
            "<p>We keep your parcels safe.</p><a href='/hours'>Opening hours</a>$report",
        "/hours" to "<!doctype html><meta charset=utf-8><title>Opening hours</title><h1>Opening hours</h1>" +
            "<p>Weekdays 9 to 5.</p>$report",
    )

    @Test
    fun thePageIsReadFromAWorldOfItsOwnAndALinkIsPressedWithRealInput() {
        val seen = CopyOnWriteArrayList<String>()
        val site = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        site.createContext("/") { exchange ->
            seen += "${exchange.requestMethod} ${exchange.requestURI}"
            exchange.requestBody.readAllBytes()
            val body = pages[exchange.requestURI.toString()]?.toByteArray()
            if (body == null) {
                exchange.sendResponseHeaders(204, -1)
            } else {
                exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            exchange.close()
        }
        site.start()
        val address = "http://127.0.0.1:${site.address.port}"

        JcefPage(File("../../../src/peach/extension/page.js").readText()).use { page ->
            assertNull(page.open("$address/"))
            assertEquals(200, page.status)

            // The same page.js that the Chrome host uses reads this page.
            val world = page.world()
            val read = page.run(world, "collect(\"o-1\")")!!.jsonObject
            assertEquals("Parcel office", read.getValue("title").jsonPrimitive.content)
            val link = read.getValue("elements").jsonArray.map { it.jsonObject }
                .single { it.getValue("name").jsonPrimitive.content == "Opening hours" }
            assertEquals("link", link.getValue("role").jsonPrimitive.content)
            assertEquals("no", link.getValue("submits").jsonPrimitive.content)
            assertTrue(read.getValue("text").jsonArray.any { it.jsonObject.getValue("text").jsonPrimitive.content == "We keep your parcels safe." })

            // The page's own scripts cannot see the reader or what it keeps.
            val found = page.asThePage("window.found + ' ' + typeof collect + ' ' + typeof peachPage")
            assertEquals("undefined undefined undefined undefined", found!!.jsonPrimitive.content)

            // A press at the place the reader names is real input to the page, and the link is followed.
            val spot = page.run(world, "locate(\"o-1\", \"${link.getValue("ref").jsonPrimitive.content}\")")!!.jsonObject
            page.press(spot.getValue("x").jsonPrimitive.double, spot.getValue("y").jsonPrimitive.double)
            repeat(100) { if ("GET /hours" !in seen) Thread.sleep(100) }
            Thread.sleep(1000)
            assertTrue("GET /hours" in seen, "$seen")
            assertTrue("POST /clicked?trusted=true&on=/" in seen, "$seen")

            // Rule 11: the page saw no change of its own height while it was read and pressed.
            assertFalse(seen.any { "at=resize" in it }, "$seen")

            // Not pass or fail: what this engine tells a page about itself, for the test bed's record.
            println("ENGINE REPORT " + buildJsonObject {
                put("engine", "jcef")
                put("userAgent", page.asThePage("navigator.userAgent")!!.jsonPrimitive.content)
                put("webdriver", page.asThePage("String(navigator.webdriver)")!!.jsonPrimitive.content)
                put("heights", seen.filter { "/height?" in it }.joinToString(" "))
            })
        }
        site.stop(0)
    }
}
