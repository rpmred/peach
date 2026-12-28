package peach.mobile

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.window.OnBackInvokedDispatcher
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebRequestError

/**
 * A browser for one person, on the engine inside Firefox for Android. Nothing about the engine is
 * changed, so a site sees the browser the person is really using.
 */
class MainActivity : Activity() {
    /** One page, with what is needed to bring it back if Android closes its process. */
    private class Page(val session: GeckoSession) {
        var url = ""
        var canGoBack = false
        var state: GeckoSession.SessionState? = null
    }

    /** The page on screen is last. A page opened by another page sits on top of it. */
    private val pages = ArrayDeque<Page>()
    private lateinit var view: GeckoView
    private lateinit var bar: EditText
    private lateinit var progress: ProgressBar

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        bar = EditText(this).apply {
            id = R.id.address
            hint = getString(R.string.address_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO
            isSingleLine = true
            setSelectAllOnFocus(true)
            setOnEditorActionListener { _, action, _ -> (action == EditorInfo.IME_ACTION_GO).also { if (it) go() } }
        }
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.INVISIBLE
        }
        view = GeckoView(this).apply { id = R.id.page }
        val wide = LinearLayout.LayoutParams.MATCH_PARENT
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(bar, LinearLayout.LayoutParams(wide, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(progress, LinearLayout.LayoutParams(wide, (3 * resources.displayMetrics.density).toInt()))
            addView(view, LinearLayout.LayoutParams(wide, 0, 1f))
            setOnApplyWindowInsetsListener { root, insets ->
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    val edge = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime() or WindowInsets.Type.displayCutout())
                    root.setPadding(edge.left, edge.top, edge.right, edge.bottom)
                }
                insets
            }
        })
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { back() }
        }
        val before = saved?.getString(STATE)?.let { GeckoSession.SessionState.fromString(it) }
        val first = open(GeckoSession())
        if (before != null) first.session.restoreState(before) else follow(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        follow(intent)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        pages.lastOrNull()?.state?.let { out.putString(STATE, it.toString()) }
    }

    override fun onDestroy() {
        pages.forEach { it.session.close() }
        super.onDestroy()
    }

    @Deprecated("Used before Android 13")
    override fun onBackPressed() = back()

    private fun follow(intent: Intent) {
        val url = intent.dataString?.takeIf { intent.action == Intent.ACTION_VIEW }?.let(::address)
        if (url != null) pages.last().session.loadUri(url) else bar.requestFocus()
    }

    private fun go() {
        val url = address(bar.text.toString())
        if (url == null) {
            bar.error = getString(R.string.not_an_address)
            return
        }
        bar.error = null
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(bar.windowToken, 0)
        view.requestFocus()
        pages.last().session.loadUri(url)
    }

    private fun back() {
        val page = pages.last()
        when {
            page.canGoBack -> page.session.goBack()
            pages.size > 1 -> drop(page)
            else -> moveTaskToBack(true)
        }
    }

    /** Puts a session on screen. One that a page asked for is opened by the engine, not here. */
    private fun open(session: GeckoSession, byPage: Boolean = false): Page {
        val page = Page(session)
        pages.lastOrNull()?.session?.setActive(false)
        pages.addLast(page)
        listen(page)
        if (!byPage) session.open(runtime(this))
        show(page)
        return page
    }

    private fun show(page: Page) {
        view.releaseSession()
        view.setSession(page.session)
        page.session.setActive(true)
        if (!bar.hasFocus()) bar.setText(page.url)
        progress.visibility = View.INVISIBLE
    }

    private fun drop(page: Page) {
        if (pages.size == 1) return
        val onScreen = page === pages.last()
        pages.remove(page)
        if (onScreen) show(pages.last())
        page.session.close()
    }

    private fun listen(page: Page) {
        page.session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession, url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>, hasUserGesture: Boolean,
            ) {
                page.url = url.orEmpty().takeUnless { it == "about:blank" }.orEmpty()
                if (page === pages.last() && !bar.hasFocus()) bar.setText(page.url)
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                page.canGoBack = canGoBack
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession> {
                val opened = GeckoSession()
                // The engine opens it first. It goes on screen once that has happened.
                view.post { open(opened, byPage = true) }
                return GeckoResult.fromValue(opened)
            }

            override fun onLoadError(session: GeckoSession, uri: String?, error: WebRequestError): GeckoResult<String>? {
                val text = android.text.Html.escapeHtml(getString(R.string.could_not_open, uri.orEmpty(), error.code))
                val html = "<meta name=viewport content='width=device-width'><body style='font:16px sans-serif;margin:24px'>$text"
                return GeckoResult.fromValue("data:text/html;charset=utf-8," + android.net.Uri.encode(html))
            }
        }
        page.session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onProgressChange(session: GeckoSession, percent: Int) {
                if (page !== pages.last()) return
                progress.progress = percent
                progress.visibility = if (percent in 1..99) View.VISIBLE else View.INVISIBLE
            }

            override fun onSessionStateChange(session: GeckoSession, state: GeckoSession.SessionState) {
                page.state = state
            }
        }
        page.session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onCloseRequest(session: GeckoSession) = drop(page)
            override fun onCrash(session: GeckoSession) = bringBack(page)
            override fun onKill(session: GeckoSession) = bringBack(page)
        }
    }

    private fun bringBack(page: Page) {
        page.session.open(runtime(this))
        page.state?.let { page.session.restoreState(it) }
    }

    companion object {
        private const val STATE = "state"
        private var engine: GeckoRuntime? = null

        /** The engine allows one of itself for each process. */
        private fun runtime(activity: Activity): GeckoRuntime =
            engine ?: GeckoRuntime.create(activity.applicationContext).also { engine = it }
    }
}
