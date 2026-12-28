package peach.agent

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The words a model is shown and the reading of its answers, held to the shared examples. */
class FormatTest {
    private val format = Json.parseToJsonElement(File("steps/format.examples.json").readText()).jsonObject
    private val own = Json.parseToJsonElement(File("steps/own.json").readText()).jsonArray
        .associateBy { it.jsonObject.getValue("id").jsonPrimitive.content }

    @Test
    fun theFixedWordsAreTheSharedOnes() {
        assertEquals(format.getValue("rules").jsonPrimitive.content, rules(picture = false))
        assertEquals(format.getValue("rules_with_picture").jsonPrimitive.content, rules(picture = true))
    }

    @Test
    fun everyPageIsWrittenAsTheSharedExamplesWriteIt() {
        val limit = format.getValue("limit").jsonPrimitive.int
        val prompts = format.getValue("prompts").jsonArray
        assertEquals(own.size, prompts.size)
        for (prompt in prompts) {
            val step = own.getValue(prompt.jsonObject.getValue("step").jsonPrimitive.content).jsonObject
            val written = writePrompt(
                step.getValue("task").jsonPrimitive.content,
                step.getValue("history").jsonArray.map { it.jsonPrimitive.content },
                step.getValue("observation").jsonObject,
                limit,
            )
            assertEquals(prompt.jsonObject.getValue("page").jsonPrimitive.content, written)
        }
    }

    @Test
    fun everyAnswerIsReadAsTheSharedExamplesReadIt() {
        for (answer in format.getValue("answers").jsonArray) {
            val expected = answer.jsonObject.getValue("read").takeIf { it !is JsonNull } as JsonObject?
            val name = answer.jsonObject.getValue("name").jsonPrimitive.content
            assertEquals(expected, readAnswer(answer.jsonObject.getValue("text").jsonPrimitive.content), name)
        }
    }

    @Test
    fun aPageLongerThanTheLimitSaysSo() {
        val page = own.values.first().jsonObject.getValue("observation").jsonObject
        assertEquals("(the rest of the page did not fit)", writePage(page, 10).lines().last())
    }

    @Test
    fun theSiteIsTheHostOfTheAddress() {
        assertEquals("shop.example", site("https://user@Shop.Example:8443/orders?x=1#top"))
        assertEquals("shop.example", site("https://shop.example"))
    }
}
