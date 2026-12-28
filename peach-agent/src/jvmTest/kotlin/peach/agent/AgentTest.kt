package peach.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** The loop of spec v2 section 16, one event at a time. */
class AgentTest {
    private fun json(text: String) = Json.parseToJsonElement(text).jsonObject
    private fun JsonObject.str(key: String) = getValue(key).jsonPrimitive.content
    private val JsonObject.kind get() = str("type")

    private val hello = json(
        """{"type":"hello","spec":2,"host":"test","actions":["click","type","select","scroll","back","wait"],
        "background":true,"handoff":"live","get":false,"scan":"none","picture":false,"adaptation":false,
        "presence":"none","passkeys":false}"""
    )

    private fun page(id: String, barrier: String = """{"kind":"none"}""", title: String = "Track a parcel") = json(
        """{"type":"observation","spec":2,"id":"$id","surface":"s-1","url":"https://parcels.example/track",
        "title":"$title","load":"settled","barrier":$barrier,
        "text":[{"ref":"t0","role":"heading","level":1,"text":"$title"}],
        "elements":[{"ref":"e0","role":"searchbox","name":"Tracking number","enabled":true,"filled":false},
                    {"ref":"e1","role":"button","name":"Track","enabled":true,"submits":"unsure"},
                    {"ref":"e2","role":"textbox","name":"Password","enabled":true,"secret":true}],
        "complete":{"text":true,"elements":true,"frames":true}}"""
    )

    private fun task(steps: Int = 10, surface: Boolean = true) = json(
        """{"type":"task","id":"k-1","text":"When will my parcel arrive?",""" +
            (if (surface) """"surface":"s-1",""" else "") + """"limits":{"steps":$steps,"minutes":5}}"""
    )

    private fun answer(observation: String, text: String) = buildJsonObject {
        put("type", "modelAnswer"); put("observation", observation); put("text", text)
    }

    private fun decision(proposal: String, decision: String) = json("""{"type":"decision","proposal":"$proposal","decision":"$decision"}""")
    private fun receipt(proposal: String, result: String, effect: String = "changed") =
        json("""{"type":"receipt","proposal":"$proposal","result":"$result","effect":"$effect"}""")

    /** An agent that has been shown its first page and has asked the model about it. */
    private fun started(steps: Int = 10): Agent {
        val agent = Agent()
        assertEquals(emptyList(), agent.on(hello))
        assertEquals("observe", agent.on(task(steps)).single().kind)
        assertEquals("askModel", agent.on(page("o-1")).single().kind)
        return agent
    }

    private fun click(agent: Agent, observation: String = "o-1"): String {
        val proposal = agent.on(answer(observation, """{"action":"click","ref":"e1"}""")).single()
        assertEquals("proposal", proposal.kind)
        return proposal.str("id")
    }

    @Test
    fun aTaskRunsFromLookingToAnAnswerThatNamesItsPage() {
        val agent = Agent()
        agent.on(hello)
        val observe = agent.on(task()).single()
        assertEquals(json("""{"type":"observe","surface":"s-1","limit":6000,"picture":false}"""), observe)

        val first = page("o-1")
        val ask = agent.on(first).single()
        assertEquals("askModel", ask.kind)
        assertEquals("o-1", ask.str("observation"))
        assertEquals(rules(false), ask.str("rules"))
        assertEquals(writePrompt("When will my parcel arrive?", emptyList(), first, 6000), ask.str("prompt"))

        val proposal = agent.on(answer("o-1", """{"action":"type","ref":"e0","text":"4471","expect":"the number shows"}""")).single()
        assertEquals(json("""{"type":"proposal","id":"p-1","observation":"o-1","action":"type","ref":"e0","text":"4471"}"""), proposal)
        assertEquals(emptyList(), agent.on(decision("p-1", "ready")))
        assertEquals("observe", agent.on(receipt("p-1", "applied")).single().kind)

        val second = agent.on(page("o-2", title = "Parcel 4471 arrives Friday")).single()
        assertEquals(listOf("type \"Tracking number\": 4471"), second.getValue("done").jsonArray.map { it.jsonPrimitive.content })

        val finished = agent.on(answer("o-2", """{"action":"finish","text":"On Friday."}""")).single()
        assertEquals(json("""{"type":"finished","task":"k-1","outcome":"done","text":"On Friday.","from":["o-2"]}"""), finished)
        assertEquals(emptyList(), agent.on(page("o-3")))
    }

    @Test
    fun anAnswerAboutAnOlderPageIsDropped() {
        val agent = started()
        assertEquals(emptyList(), agent.on(answer("o-0", """{"action":"click","ref":"e1"}""")))
        assertEquals("proposal", agent.on(answer("o-1", """{"action":"click","ref":"e1"}""")).single().kind)
    }

    @Test
    fun anUnusableAnswerIsAskedForOnceMoreAndThenTheTaskFails() {
        val agent = started()
        val again = agent.on(answer("o-1", "I would click the search box.")).single()
        assertEquals("askModel", again.kind)
        assertTrue("again" in again)
        val finished = agent.on(answer("o-1", """{"action":"click","ref":"e99"}""")).single()
        assertEquals("failed", finished.str("outcome"))
    }

    @Test
    fun anActionTheHostDidNotOfferIsNeverProposed() {
        val agent = started()
        val again = agent.on(answer("o-1", """{"action":"navigate","url":"https://elsewhere.example/"}""")).single()
        assertEquals("askModel", again.kind)
        assertTrue("cannot do" in again.str("again"))
    }

    @Test
    fun whenThePersonTakesThePageTheAgentDoesNothingUntilItIsGivenBack() {
        val agent = started()
        assertEquals(emptyList(), agent.on(json("""{"type":"control","surface":"s-1","holder":"user","reason":"input"}""")))
        assertEquals(emptyList(), agent.on(answer("o-1", """{"action":"click","ref":"e1"}""")))
        assertEquals(emptyList(), agent.on(page("o-2")))
        val observe = agent.on(json("""{"type":"control","surface":"s-1","holder":"agent","reason":"returned"}""")).single()
        assertEquals("observe", observe.kind)
    }

    @Test
    fun aStepThatMayHaveBeenSentIsNeverRepeated() {
        val agent = started()
        val id = click(agent)
        agent.on(decision(id, "ready"))
        val question = agent.on(receipt(id, "outcome_unknown", "none")).single()
        assertEquals("ask", question.kind)
        assertEquals("observe", agent.on(json("""{"type":"reply","to":"${question.str("id")}","answer":"yes"}""")).single().kind)
        val shown = agent.on(page("o-2", title = "Something else")).single()
        assertTrue(shown.getValue("done").jsonArray.single().jsonPrimitive.content.endsWith("(may or may not have been sent)"))
        val refused = agent.on(answer("o-2", """{"action":"click","ref":"e1"}""")).single()
        assertEquals("askModel", refused.kind)
        assertTrue("not repeated" in refused.str("again"))
    }

    @Test
    fun theSameStepOnAnUnchangedPageIsACircle() {
        val agent = started()
        val id = click(agent)
        agent.on(decision(id, "ready"))
        agent.on(receipt(id, "applied", "none"))
        agent.on(page("o-2"))
        val nudge = agent.on(answer("o-2", """{"action":"click","ref":"e1"}""")).single()
        assertEquals("askModel", nudge.kind)
        val question = agent.on(answer("o-2", """{"action":"click","ref":"e1"}""")).single()
        assertEquals("ask", question.kind)
    }

    @Test
    fun reachingTheLimitOnStepsStopsTheTask() {
        val agent = started(steps = 1)
        val id = click(agent)
        agent.on(decision(id, "ready"))
        val finished = agent.on(receipt(id, "applied")).single()
        assertEquals("stopped", finished.str("outcome"))
        assertTrue("limit" in finished.str("text"))
    }

    @Test
    fun aWallGoesToThePersonAndTheAgentWaitsForThePageBack() {
        val agent = Agent()
        agent.on(hello)
        agent.on(task())
        val question = agent.on(page("o-1", barrier = """{"kind":"captcha"}""")).single()
        assertEquals("ask", question.kind)
        assertEquals("handoff", question.str("wants"))
        assertEquals(emptyList(), agent.on(json("""{"type":"reply","to":"${question.str("id")}","answer":"yes"}""")))
        assertEquals("observe", agent.on(json("""{"type":"control","surface":"s-1","holder":"agent","reason":"returned"}""")).single().kind)
    }

    @Test
    fun aRefusalByTheSiteEndsTheTaskAsBlockedWithWhatCameBack() {
        val agent = Agent()
        agent.on(hello)
        agent.on(task())
        val finished = agent.on(page("o-1", barrier = """{"kind":"denied","status":403}""")).single()
        assertEquals("blocked", finished.str("outcome"))
        assertTrue("403" in finished.str("text"))
    }

    @Test
    fun stoppingWhileAStepIsOnItsWaySaysItsOutcomeIsNotKnown() {
        val agent = started()
        val id = click(agent)
        agent.on(decision(id, "ready"))
        val finished = agent.on(json("""{"type":"stop","task":"k-1","reason":"person"}""")).single()
        assertEquals("stopped", finished.str("outcome"))
        assertTrue("not known" in finished.str("text"))
        assertEquals(emptyList(), agent.on(receipt(id, "applied")))
    }

    @Test
    fun aSecondTaskIsRefusedWhileOneIsRunning() {
        val agent = started()
        assertEquals("busy", agent.on(task()).single().str("code"))
    }

    @Test
    fun whatIsTypedIntoAPasswordFieldIsNeverWrittenDown() {
        val agent = started()
        val proposal = agent.on(answer("o-1", """{"action":"type","ref":"e2","text":"hunter2"}""")).single()
        agent.on(decision(proposal.str("id"), "ready"))
        agent.on(receipt(proposal.str("id"), "applied"))
        val shown = agent.on(page("o-2", title = "Signed in")).single()
        assertEquals(listOf("type \"Password\""), shown.getValue("done").jsonArray.map { it.jsonPrimitive.content })
        assertFalse("hunter2" in shown.str("prompt"))
    }

    @Test
    fun withNoPageSharedThePersonNamesTheFirstOne() {
        val agent = Agent()
        agent.on(hello)
        val question = agent.on(task(surface = false)).single()
        assertEquals("ask", question.kind)
        val open = agent.on(json("""{"type":"reply","to":"${question.str("id")}","answer":"text","text":"https://parcels.example/track"}""")).single()
        assertEquals(json("""{"type":"open","id":"p-2","task":"k-1","url":"https://parcels.example/track"}"""), open)
        assertEquals(emptyList(), agent.on(decision("p-2", "ready")))
        assertEquals(emptyList(), agent.on(receipt("p-2", "applied", "navigated")))
        val observe = agent.on(json("""{"type":"surface","surface":"s-1","owner":"agent","visible":false}""")).single()
        assertEquals("observe", observe.kind)
        assertEquals("askModel", agent.on(page("o-1")).single().kind)
    }
}
