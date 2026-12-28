package peach.smoke

import android.app.Application
import peach.agent.PageContext

class Consumer : Application() {
    override fun onCreate() {
        super.onCreate()
        val page = PageContext()
        check(page.observe("""{"version":1,"id":"a","kind":"live","headings":[{"ref":"h","text":"Heading"}],"capabilities":["scrollToHeading"]}"""))
        check(page.checkHeading("a", "h") == "ready")
        page.invalidate()
        check(page.checkHeading("a", "h") == "stale")
    }
}
