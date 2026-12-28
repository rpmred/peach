package peach.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** Review of pull request 7: each test is one fault, and says what should happen instead. */
class Pr7ReviewTest {
    private fun obj(raw: String) = Json.parseToJsonElement(raw).jsonObject
    private val JsonObject.kind get() = text("type")

    private val actions = setOf("click", "type", "select", "press", "hover", "batch", "invoke_tool", "navigate", "upload", "download", "read", "scroll", "back", "wait")

    private fun page(id: String, elements: String, extra: String = "", barrier: String = "none") = obj(
        """{"type":"observation","spec":2,"id":"$id","surface":"s-1","url":"https://shop.example/basket","title":"Basket",
        "load":"settled","barrier":{"kind":"$barrier"},"text":[{"ref":"t0","role":"paragraph","text":"Page $id"}],
        "elements":[$elements],"complete":{"text":true,"elements":true,"frames":true}$extra}"""
    )

    private val field = """{"ref":"e0","role":"textbox","name":"Name","enabled":true}"""
    private fun button(ref: String, name: String, submits: String) =
        """{"ref":"$ref","role":"button","name":"$name","enabled":true,"submits":"$submits"}"""

    private fun link(ref: String, name: String) = """{"ref":"$ref","role":"link","name":"$name","enabled":true,"submits":"no"}"""

    private fun grant(allows: String = """"read","navigate","interact","submit"""", account: Boolean = false, extra: String = "", expires: String = "2099-01-01T00:00:00Z") = obj(
        """{"type":"grant","id":"g-1","task":"k-1","origins":["https://shop.example"],"allows":[$allows],"account":$account$extra,"expires":"$expires"}"""
    )

    private fun proposal(rest: String) = obj("""{"type":"proposal","id":"p-1","observation":"o-1",$rest}""")

    private fun decide(rest: String, seen: JsonObject, grant: JsonObject? = null, guard: HostGuard = HostGuard()) =
        guard.evaluate(proposal(rest), seen, actions, grant).decision

    // --- HostGuard ---

    private val shop = page("o-1", "$field,${button("e1", "Send", "yes")},${button("e2", "Close my account", "no")},${button("e3", "Next", "unsure")}")

    @Test
    fun guard01_aKeyOnAGraveControlIsAsGraveAsAClickOnIt() {
        for (key in listOf("Enter", " ", "Space"))
            assertEquals("needs_presence", decide(""""action":"press","ref":"e2","key":"$key"""", shop), key)
    }

    @Test
    fun guard02_enterDoesNotSendAFormThatTheJobMayNotSend() {
        assertEquals("denied", decide(""""action":"press","ref":"e1","key":"Enter"""", shop), "on the button that sends")
        assertNotEquals("ready", decide(""""action":"press","ref":"e0","key":"Enter"""", shop), "in a field of the form")
    }

    @Test
    fun guard03_oneBatchDoesNotSendTheSameFormTwice() {
        assertNotEquals("ready", decide(""""action":"batch","steps":[{"action":"click","ref":"e1"},{"action":"click","ref":"e1"}]""", shop, grant()))
    }

    @Test
    fun guard04_afterAnUnclearSendAnUnsureButtonIsAskedAboutToo() {
        val guard = HostGuard()
        guard.recordReceipt(proposal(""""action":"click","ref":"e1""""), shop, obj("""{"type":"receipt","proposal":"p-1","result":"outcome_unknown","effect":"none"}"""), grant())
        // Section 7: before anything else is sent to that site in that job, whatever the next button is called.
        assertEquals("needs_presence", decide(""""action":"click","ref":"e3"""", shop, grant(), guard))
    }

    @Test
    fun guard05_aGrantThatHasEndedAllowsNothing() {
        assertNotEquals("ready", decide(""""action":"click","ref":"e1"""", shop, grant(expires = "2020-01-01T00:00:00Z")))
    }

    @Test
    fun guard06_aGrantOnlyToReadDoesNotAllowPressingAndTyping() {
        val readOnly = grant(allows = """"read"""", account = true)
        assertNotEquals("ready", decide(""""action":"click","ref":"e3"""", shop, readOnly), "click")
        assertNotEquals("ready", decide(""""action":"type","ref":"e0","text":"Sam"""", shop, readOnly), "type")
        assertNotEquals("ready", decide(""""action":"navigate","url":"https://shop.example/x"""", shop, readOnly), "navigate")
    }

    @Test
    fun guard07_ordinarySitesWhoseNamesBeginWithFcOrFdMayOpen() {
        for (site in listOf("www.fda.gov", "fda.gov", "fcbarcelona.com", "fdic.gov"))
            assertEquals("ready", decide(""""action":"navigate","url":"https://$site/"""", shop), site)
    }

    @Test
    fun guard08_otherSpellingsOfThisDeviceStayClosed() {
        for (host in listOf("0.0.0.0", "localhost.", "app.localhost", "[::ffff:127.0.0.1]", "2130706433", "0x7f000001", "[::]"))
            assertEquals("denied", decide(""""action":"navigate","url":"http://$host:8080/"""", shop), host)
    }

    private fun tool(submits: String, url: String = "https://shop.example/basket") = JsonObject(
        page("o-1", field, ""","tools":[{"name":"finish_basket","description":"Finishes the basket"$submits}]""") +
            ("url" to kotlinx.serialization.json.JsonPrimitive(url))
    )

    @Test
    fun guard09_aToolOnASiteOutsideTheGrantNeedsApproval() {
        assertNotEquals("ready", decide(""""action":"invoke_tool","tool":"finish_basket"""", tool(""","submits":"no"""", "https://other.example/"), grant(account = true)))
    }

    @Test
    fun guard10_aBatchWithTwoStepsForThePersonNamesBothOrIsRefused() {
        val two = page("o-1", "${button("e1", "Pay now", "yes")},${button("e2", "Close my account", "no")}")
        val answer = HostGuard().evaluate(proposal(""""action":"batch","steps":[{"action":"click","ref":"e1"},{"action":"click","ref":"e2"}]"""), two, actions, grant(extra = ""","spend":{"max":"50.00","currency":"USD"}"""))
        assertTrue(answer.decision in setOf("denied", "unavailable") || ("Pay now" in answer.reason && "Close my account" in answer.reason), "${answer.decision}: ${answer.reason}")
    }

    // --- Agent ---

    private fun hello(presence: String = "biometric", extra: String = "") = obj(
        """{"type":"hello","spec":2,"host":"test","actions":["click","type","select","press","batch","invoke_tool","scroll","back","wait"],
        "background":true,"handoff":"live","get":true,"parallel_get":4,"scan":"none","picture":false,"adaptation":false,
        "presence":"$presence","passkeys":false,"status":true,"follow":true$extra}"""
    )

    private fun agent(first: JsonObject, grant: JsonObject? = null, presence: String = "biometric", task: String = "Which is cheapest?"): Agent {
        val agent = Agent()
        agent.on(hello(presence))
        grant?.let { agent.on(it) }
        agent.on(obj("""{"type":"task","id":"k-1","text":"$task","surface":"s-1","limits":{"steps":20,"minutes":5}}"""))
        agent.on(first)
        return agent
    }

    private fun answer(on: String, text: String) = JsonObject(mapOf(
        "type" to kotlinx.serialization.json.JsonPrimitive("modelAnswer"),
        "observation" to kotlinx.serialization.json.JsonPrimitive(on),
        "text" to kotlinx.serialization.json.JsonPrimitive(text),
    ))

    private fun pressed(name: String, submitted: Boolean = false) =
        obj("""{"type":"user_action","surface":"s-1","action":"click","role":"button","name":"$name","submitted":$submitted}""")

    @Test
    fun agent11_thePersonsClickOnASignInPageDoesNotTakeThePageBackFromThem() {
        val agent = agent(page("o-1", button("e0", "Next", "yes"), barrier = "login"))
        agent.on(obj("""{"type":"handoff","surface":"s-1","to":"user","result":"live"}"""))
        // They press Next to get to the password. Only the host says when the page is the agent's again.
        assertFalse(agent.on(pressed("Next")).any { it.kind == "observe" })
    }

    @Test
    fun agent12_whenItIsUnsureItCarriesOnAfterThePersonsPress() {
        val agent = agent(page("o-1", button("e0", "More", "no")))
        var said = listOf<JsonObject>()
        // The same step over and over until the agent says that it is unsure.
        for (n in 1..12) {
            said = agent.on(answer("o-1", """{"action":"click","ref":"e0"}"""))
            if (said.any { it.kind == "status" && it.text("state") == "unsure" }) break
            val p = said.firstOrNull { it.kind == "proposal" } ?: continue
            agent.on(obj("""{"type":"decision","proposal":"${p.text("id")}","decision":"ready"}"""))
            agent.on(obj("""{"type":"receipt","proposal":"${p.text("id")}","result":"applied","effect":"none"}"""))
            agent.on(page("o-1", button("e0", "More", "no")))
        }
        assertTrue(said.any { it.text("state") == "unsure" }, "never became unsure: $said")
        assertTrue(agent.on(pressed("Large")).any { it.kind == "observe" }, "section 8b, step 4")
    }

    @Test
    fun agent13_whatThePersonSentIsNotSentAgain() {
        val agent = agent(page("o-1", button("e0", "Send", "yes")), grant())
        agent.on(pressed("Send", submitted = true))
        val next = agent.on(answer("o-1", """{"action":"click","ref":"e0"}"""))
        assertFalse(next.any { it.kind == "proposal" }, "$next")
    }

    @Test
    fun agent14_aPageThatWasFetchedIsReadAsTheSchemaSendsIt() {
        val agent = agent(page("o-1", link("e1", "Small plan")))
        val asked = agent.on(answer("o-1", """{"action":"get","refs":["e1"]}""")).single { it.kind == "get" }
        // Only fields that messages-v2.schema.json has for get_result.
        val next = agent.on(obj("""{"type":"get_result","id":"${asked.text("id")}","url":"https://shop.example/small","outcome":"usable","adjustments":[],"text":"The small plan is 12 a month."}""")).single { it.kind == "askModel" }
        assertTrue("12 a month" in (next.text("prompt") ?: ""), next.text("prompt"))
    }

    @Test
    fun agent15_aBatchThatStoppedHalfwayIsNotCalledNotDone() {
        val agent = agent(page("o-1", "$field,${button("e1", "Send", "yes")}"), grant())
        val p = agent.on(answer("o-1", """{"action":"batch","steps":[{"action":"click","ref":"e1"},{"action":"type","ref":"e0","text":"Sam"}]}""")).single { it.kind == "proposal" }
        agent.on(obj("""{"type":"decision","proposal":"${p.text("id")}","decision":"ready"}"""))
        agent.on(obj("""{"type":"receipt","proposal":"${p.text("id")}","result":"failed","effect":"changed","steps":[{"index":0,"result":"applied","effect":"changed"},{"index":1,"result":"failed","effect":"none"}]}"""))
        val ask = agent.on(page("o-2", "$field,${button("e1", "Send", "yes")}")).single { it.kind == "askModel" }
        assertFalse("it did not reach the page" in (ask.text("prompt") ?: ""), ask.text("prompt")?.take(400))
    }

    @Test
    fun agent16_aStepOfAnUnclearBatchIsNotRepeatedAlone() {
        val agent = agent(page("o-1", "$field,${button("e1", "Next", "unsure")}"))
        val p = agent.on(answer("o-1", """{"action":"batch","steps":[{"action":"type","ref":"e0","text":"Sam"},{"action":"click","ref":"e1"}]}""")).single { it.kind == "proposal" }
        agent.on(obj("""{"type":"decision","proposal":"${p.text("id")}","decision":"ready"}"""))
        val asked = agent.on(obj("""{"type":"receipt","proposal":"${p.text("id")}","result":"outcome_unknown","effect":"none","steps":[{"index":0,"result":"applied","effect":"changed"},{"index":1,"result":"outcome_unknown","effect":"none"}]}""")).single { it.kind == "ask" }
        agent.on(obj("""{"type":"reply","to":"${asked.text("id")}","answer":"yes"}"""))
        agent.on(page("o-2", "$field,${button("e1", "Next", "unsure")}"))
        val next = agent.on(answer("o-2", """{"action":"click","ref":"e1"}"""))
        assertFalse(next.any { it.kind == "proposal" }, "$next")
    }

    @Test
    fun agent17_aBatchNamesEveryStepThatIsHardToTakeBack() {
        val agent = agent(page("o-1", "${button("e0", "Pay now", "yes")},${button("e1", "Close my account", "no")}"), grant())
        val asked = agent.on(answer("o-1", """{"action":"batch","steps":[{"action":"click","ref":"e0"},{"action":"click","ref":"e1"}]}""")).firstOrNull { it.kind == "ask" }
        val text = asked?.text("text") ?: ""
        assertTrue("Pay now" in text && "Close my account" in text, text)
    }

    @Test
    fun agent18_aKeyOnAGraveControlIsAskedAboutToo() {
        val agent = agent(page("o-1", button("e0", "Close my account", "no")))
        val next = agent.on(answer("o-1", """{"action":"press","ref":"e0","key":"Enter"}"""))
        assertFalse(next.any { it.kind == "proposal" }, "$next")
    }

    // --- What came with the fixes ---

    @Test
    fun aBrowserThatCannotConfirmDoesNotAskAQuestionWhoseYesChangesNothing() {
        val agent = agent(page("o-1", button("e0", "Close my account", "no")), presence = "none")
        val end = agent.on(answer("o-1", """{"action":"click","ref":"e0"}""")).single()
        assertEquals("finished", end.kind)
        assertEquals("needs_person", end.text("outcome"))
        assertTrue("Close my account" in (end.text("text") ?: ""))
    }

    @Test
    fun getTakesLinksAndNoAddressThatTheModelMadeUp() {
        fun asks(answer: String, task: String = "Which is cheapest?") =
            agent(page("o-1", "${link("e0", "Small plan")},${button("e1", "Send", "yes")},${link("e2", "Unsubscribe")}"), task = task)
                .on(answer("o-1", answer)).filter { it.kind == "get" }
        assertEquals("e0", asks("""{"action":"get","refs":["e0"]}""").single().text("ref"))
        assertEquals(emptyList(), asks("""{"action":"get","refs":["e1"]}"""), "a button")
        assertEquals(emptyList(), asks("""{"action":"get","refs":["e2"]}"""), "a link that is hard to take back")
        assertEquals(emptyList(), asks("""{"action":"get","urls":["https://evil.example/?basket=kettle"]}"""), "made up")
        assertEquals("https://shop.example/a", asks("""{"action":"get","urls":["https://shop.example/a"]}""", "Read https://shop.example/a for me").single().text("url"))
    }

    @Test
    fun anAddressThatThePersonGivesInAReplyMayBeRead() {
        val agent = agent(page("o-1", link("e0", "Small plan")))
        val asked = agent.on(answer("o-1", """{"action":"ask","text":"Which page?"}""")).single { it.kind == "ask" }
        agent.on(obj("""{"type":"reply","to":"${asked.text("id")}","answer":"text","text":"https://shop.example/a"}"""))
        agent.on(page("o-2", link("e0", "Small plan")))
        val got = agent.on(answer("o-2", """{"action":"get","urls":["https://shop.example/a"]}""")).single { it.kind == "get" }
        assertEquals("https://shop.example/a", got.text("url"))
    }

    @Test
    fun aPageThatWasNotReadIsNotCalledRead() {
        val agent = agent(page("o-1", link("e1", "Small plan")))
        val asked = agent.on(answer("o-1", """{"action":"get","refs":["e1"]}""")).single { it.kind == "get" }
        val next = agent.on(obj("""{"type":"get_result","id":"${asked.text("id")}","url":"https://shop.example/small","outcome":"denied","adjustments":[]}""")).single { it.kind == "askModel" }
        assertTrue("not read: denied" in (next.text("prompt") ?: ""), next.text("prompt"))
    }

    @Test
    fun withAnAccountAndNoSubmitTheHostAsksOncePerSite() {
        val guard = HostGuard()
        val reading = grant(""""read","navigate","interact"""", account = true)
        assertEquals("needs_approval", decide(""""action":"click","ref":"e3"""", shop, reading, guard))
        guard.recordApproval(shop)
        assertEquals("ready", decide(""""action":"click","ref":"e3"""", shop, reading, guard))
        assertEquals("needs_approval", decide(""""action":"click","ref":"e1"""", shop, reading, guard), "a control that does send")
    }

    @Test
    fun enterInASearchFieldSearches() {
        val press = proposal(""""action":"press","ref":"e0","key":"Enter"""")
        assertEquals("ready", HostGuard().evaluate(press, shop, actions, searchRefs = setOf("e0")).decision)
        assertEquals("denied", HostGuard().evaluate(press, shop, actions).decision)
    }

    @Test
    fun theGuardRemembersWhatThePersonSent() {
        val guard = HostGuard()
        assertEquals("ready", decide(""""action":"click","ref":"e1"""", shop, grant(), guard))
        guard.recordUserAction(pressed("Send", submitted = true), shop)
        assertEquals("needs_presence", decide(""""action":"click","ref":"e1"""", shop, grant(), guard))
        assertEquals("needs_presence", decide(""""action":"press","ref":"e1","key":"Enter"""", shop, grant(), guard))
    }

    @Test
    fun aToolIsHarmlessOnlyWhenTheHostSaysSo() {
        val reading = grant(""""read","navigate"""")
        val call = """"action":"invoke_tool","tool":"finish_basket""""
        assertEquals("needs_approval", decide(call, tool(""","submits":"no","source":"site""""), reading))
        assertEquals("ready", decide(call, tool(""","submits":"no","source":"host""""), reading))
    }

    @Test
    fun anAddressIsCheckedBeforeAnythingOpensIt() {
        val guard = HostGuard()
        assertEquals("ready", guard.address("https://fda.gov/drugs").decision)
        assertEquals("denied", guard.address("http://192.168.1.1/").decision)
        assertEquals("ready", guard.address("http://192.168.1.1/", allowLocalNetwork = true).decision)
        assertEquals("denied", guard.address("file:///etc/hosts", allowLocalNetwork = true).decision)
    }

    // --- Found by the desktop side's review of the same pull request ---

    private val drawn = page("o-1", button("e1", "Send", "yes"), ""","boxes":{"e1":[0,0,100,40]}""")

    @Test
    fun aPointWithNoKnownControlIsThePersonsToConfirmInTheirAccountOrWithMoney() {
        val nowhere = """"action":"click","at":[300,300]"""
        // Nobody can say what is there, so it could be the button that closes the account or pays.
        assertEquals("needs_presence", decide(nowhere, drawn, grant(account = true)))
        assertEquals("needs_presence", decide(nowhere, drawn, grant(extra = ""","spend":{"max":"50.00","currency":"USD"}""")))
        assertEquals("needs_presence", decide(""""action":"batch","steps":[{"action":"click","at":[300,300]}]""", drawn, grant(account = true)))
        // Signed out and without money there is nothing to take back.
        assertEquals("ready", decide(nowhere, drawn))
        // A point on a known control is a click on that control.
        assertEquals("ready", decide(""""action":"click","at":[10,10]""", drawn, grant(account = true)))
    }

    @Test
    fun aClickThatNamesNothingIsNotAClick() {
        assertEquals("unavailable", decide(""""action":"click"""", shop))
        assertEquals("unavailable", decide(""""action":"click","at":[5]""", shop))
    }

    private fun holder(who: String) = obj("""{"type":"control","surface":"s-1","holder":"$who"}""")

    private fun readPage(asked: JsonObject) =
        obj("""{"type":"get_result","id":"${asked.text("id")}","url":"https://shop.example/small","outcome":"usable","adjustments":[],"text":"The small plan is 12 a month."}""")

    @Test
    fun aPersonWhoTakesThePageWhileALinkIsReadKeepsIt() {
        val agent = agent(page("o-1", link("e1", "Small plan")))
        val asked = agent.on(answer("o-1", """{"action":"get","refs":["e1"]}""")).single { it.kind == "get" }
        agent.on(holder("user"))
        assertEquals(emptyList(), agent.on(readPage(asked)).filter { it.kind in setOf("askModel", "observe", "proposal") })
        assertEquals(listOf("observe"), agent.on(holder("agent")).map { it.kind }.filter { it != "status" })
        // What was read in the meantime is not lost.
        val next = agent.on(page("o-2", link("e1", "Small plan"))).single { it.kind == "askModel" }
        assertTrue("12 a month" in (next.text("prompt") ?: ""), next.text("prompt"))
    }

    @Test
    fun aPageThatWasTakenAndGivenBackWhileALinkIsReadIsLookedAtAgain() {
        val agent = agent(page("o-1", link("e1", "Small plan")))
        val asked = agent.on(answer("o-1", """{"action":"get","refs":["e1"]}""")).single { it.kind == "get" }
        agent.on(holder("user"))
        agent.on(holder("agent"))
        assertEquals(listOf("observe"), agent.on(readPage(asked)).map { it.kind }.filter { it != "status" })
    }
}
