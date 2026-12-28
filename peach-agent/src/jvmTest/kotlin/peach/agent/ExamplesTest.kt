package peach.agent

import java.io.File
import kotlin.test.*
import kotlinx.serialization.json.*

class ExamplesTest {
    @Test
    fun desktopExamples() {
        val page = PageContext()
        val examples = Json.parseToJsonElement(File("../peach-code/examples.json").readText())
        for (example in examples.jsonArray) {
            assertTrue(page.observe(example.jsonObject.getValue("observation").toString()))
            for (request in example.jsonObject.getValue("requests").jsonArray) {
                fun value(key: String) = request.jsonObject.getValue(key).jsonPrimitive.content
                assertEquals(value("decision"), page.checkHeading(value("id"), value("ref")))
            }
        }
    }
}
