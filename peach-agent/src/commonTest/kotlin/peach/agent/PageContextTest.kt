package peach.agent

import kotlin.test.*

class PageContextTest {
    private val live = """{"version":1,"id":"a","kind":"live","capabilities":["scrollToHeading"],
        "headings":[{"ref":"h","text":"Title"}]}"""

    @Test
    fun revocationAndReplacement() {
        val page = PageContext()
        assertTrue(page.observe(live))
        assertEquals("ready", page.checkHeading("a", "h"))
        page.invalidate()
        assertEquals("stale", page.checkHeading("a", "h"))
        assertTrue(page.observe(live.replace("\"a\"", "\"b\"")))
        assertEquals("stale", page.checkHeading("a", "h"))
        assertEquals("ready", page.checkHeading("b", "h"))
    }

    @Test
    fun incompatibleReplacementRevokesAccess() {
        val page = PageContext()
        for (bad in listOf(
            "{", live.replace(":1,", ":2,"), live.replace("live", "preview"),
            live.replace("Title", "🍑".repeat(121)), live.replace("scrollToHeading", "click"),
            live.replace("[{", """[{"ref":"h","text":"Other"},{""")
        )) {
            assertTrue(page.observe(live.replace("Title", "🍑".repeat(120))))
            assertFalse(page.observe(bad))
            assertEquals("stale", page.checkHeading("a", "h"))
        }
    }
}
