package org.peach.mobile.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.peach.mobile.agent.HostSession
import org.peach.mobile.agent.PendingGate
import org.peach.mobile.agent.SessionUpdate
import org.peach.mobile.browser.WebViewSurface
import org.peach.mobile.model.LiteRtLmAdapter
import org.peach.mobile.model.ModelRouterFactory
import org.peach.mobile.service.AgentForegroundService
import org.peach.mobile.service.BackgroundStage
import peach.agent.GrantMessage
import peach.agent.ModelRouter
import peach.agent.RemoteBackendConfig
import peach.agent.RemoteEgressConsent
import peach.agent.RemoteProvider

data class BrowserTab(
    val id: String,
    val surface: WebViewSurface,
    val url: String = DEFAULT_HOME,
    val title: String = "New Tab",
    val loading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
) {
    companion object { const val DEFAULT_HOME = "https://example.com/" }
}

/**
 * Stateful browser & agent host controller managing live [WebViewSurface] tabs, persisted remote
 * model consent settings, and real [HostSession] orchestration with [AgentForegroundService].
 */
class BrowserController(
    private val appContext: Context,
    initialUrl: String = BrowserTab.DEFAULT_HOME,
) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val script: String by lazy { WebViewSurface.loadExtractorScript(appContext) }
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var tabSeq = 0
    private var stage: BackgroundStage? = null

    val tabs = mutableStateListOf<BrowserTab>()
    var activeTabId by mutableStateOf("")
        private set
    var omniboxText by mutableStateOf(initialUrl)
    var foregroundTick by mutableStateOf(0)
        private set

    // Real persisted model configuration (never fabricated; zero unbacked toggles)
    val installedLocalModel: File? = LiteRtLmAdapter.discoverInstalledModel(
        listOf(File(appContext.filesDir, "models"), appContext.filesDir, File(appContext.getExternalFilesDir(null), "models")),
    )
    var remoteEndpoint by mutableStateOf(prefs.getString(KEY_ENDPOINT, "").orEmpty())
        private set
    var remoteModel by mutableStateOf(prefs.getString(KEY_MODEL, "").orEmpty())
        private set
    var remoteApiKey by mutableStateOf(prefs.getString(KEY_API_KEY, "").orEmpty())
        private set
    var remoteConsentGranted by mutableStateOf(prefs.getBoolean(KEY_CONSENT, false))
        private set

    // Live agent session state driving the passive §8b follow bar & Agent Sheet
    var session: HostSession? by mutableStateOf(null)
        private set
    var agentActive by mutableStateOf(false)
        private set
    var personHolds by mutableStateOf(false)
        private set
    var agentHeadline by mutableStateOf("")
        private set
    var agentDetail by mutableStateOf("")
        private set
    var pendingGate by mutableStateOf<PendingGate?>(null)
        private set
    var pendingAsk by mutableStateOf<SessionUpdate.Ask?>(null)
        private set
    val stepLog = mutableStateListOf<String>()

    val activeTab: BrowserTab? get() = tabs.firstOrNull { it.id == activeTabId }

    init { createTab(initialUrl) }

    fun createTab(initialUrl: String = BrowserTab.DEFAULT_HOME): BrowserTab {
        val id = "s-${++tabSeq}"
        val surface = WebViewSurface(appContext, id, script, signedOut = false)
        val tab = BrowserTab(id = id, surface = surface, url = initialUrl)
        surface.onNavigationChanged = { url, title, loading ->
            val idx = tabs.indexOfFirst { it.id == id }
            if (idx >= 0) {
                val updated = tabs[idx].copy(
                    url = url.ifBlank { tabs[idx].url },
                    title = title.ifBlank { url.ifBlank { "New Tab" } },
                    loading = loading,
                    canGoBack = surface.canGoBack,
                    canGoForward = surface.canGoForward,
                )
                tabs[idx] = updated
                if (activeTabId == id && url.isNotBlank()) omniboxText = url
            }
        }
        tabs += tab
        activeTabId = id
        omniboxText = initialUrl
        scope.launch { surface.open(initialUrl) }
        return tab
    }

    fun switchTab(tabId: String) {
        val target = tabs.firstOrNull { it.id == tabId } ?: return
        activeTabId = target.id
        omniboxText = target.url
    }

    fun closeTab(tabId: String) {
        val idx = tabs.indexOfFirst { it.id == tabId }
        if (idx < 0) return
        val removed = tabs.removeAt(idx)
        if (session?.surface === removed.surface) stopAgent()
        removed.surface.close()
        if (tabs.isEmpty()) { createTab(); return }
        if (activeTabId == tabId) switchTab(tabs[idx.coerceAtMost(tabs.lastIndex)].id)
    }

    fun navigate(rawInput: String) {
        val target = normalizeUrl(rawInput)
        val tab = activeTab ?: return
        omniboxText = target
        scope.launch { tab.surface.open(target) }
    }

    fun goBack() { activeTab?.let { scope.launch { it.surface.goBack() } } }
    fun goForward() { activeTab?.let { scope.launch { it.surface.goForward() } } }
    fun reload() { activeTab?.let { scope.launch { it.surface.reload() } } }

    fun updateRemoteSettings(endpoint: String, model: String, apiKey: String, consentGranted: Boolean) {
        remoteEndpoint = endpoint.trim()
        remoteModel = model.trim()
        remoteApiKey = apiKey.trim()
        remoteConsentGranted = consentGranted
        prefs.edit()
            .putString(KEY_ENDPOINT, remoteEndpoint)
            .putString(KEY_MODEL, remoteModel)
            .putString(KEY_API_KEY, remoteApiKey)
            .putBoolean(KEY_CONSENT, remoteConsentGranted)
            .apply()
    }

    fun startAgent(taskText: String, grant: GrantMessage? = null, routerOverride: ModelRouter? = null) {
        val trimmed = taskText.trim()
        if (trimmed.isEmpty()) return
        val tab = activeTab ?: return
        val router = routerOverride ?: buildConfiguredRouter()
        if (router == null) {
            agentHeadline = "Model required"
            agentDetail = "Install a local .litertlm model file or authorize a remote endpoint."
            stepLog.add(0, agentDetail)
            return
        }
        stopAgent()
        stepLog.clear()
        pendingGate = null
        pendingAsk = null
        personHolds = false
        agentActive = true
        agentHeadline = "Peach working"
        agentDetail = trimmed

        val newSession = HostSession(
            taskText = trimmed,
            router = router,
            scope = scope,
            openSurface = { signedOut, mayOpen ->
                WebViewSurface(appContext, "s-${++tabSeq}", script, signedOut).also { s ->
                    s.onMayOpen = mayOpen
                    if (signedOut) ensureStage().attach(s.webView, behind = true)
                }
            },
            onUpdate = ::handleSessionUpdate,
            existingSurface = tab.surface,
            initialGrant = grant,
            presenceMode = "biometric",
        )
        session = newSession
        AgentForegroundService.activeSession = newSession
        newSession.start()
        AgentForegroundService.notifyUpdate(appContext, SessionUpdate.Status("working", trimmed))
    }

    fun takeOver() { session?.takeControl("person") }
    fun giveBack() { session?.giveBack() }
    fun replyToAsk(answer: String, text: String? = null) {
        val ask = pendingAsk ?: return
        pendingAsk = null
        session?.reply(ask.questionId, answer, text)
    }

    fun approvePendingGate(presenceVerified: Boolean) {
        pendingGate = null
        session?.approveGate(presenceVerified)
    }

    fun denyPendingGate(reason: String? = null) {
        pendingGate = null
        if (!reason.isNullOrBlank()) {
            agentDetail = reason
            stepLog.add(0, "Denied: $reason")
        }
        session?.denyGate()
    }

    fun stopAgent() {
        releaseSurfaceCallbacks(session)
        session?.stop()
        session?.end()
        session = null
        AgentForegroundService.activeSession = null
        agentActive = false
        personHolds = false
        pendingGate = null
        pendingAsk = null
        AgentForegroundService.notifyUpdate(appContext, SessionUpdate.Status("stopped", "Stopped"))
    }

    private fun releaseSurfaceCallbacks(s: HostSession?) {
        (s?.surface as? WebViewSurface)?.let { it.onUserTouch = {}; it.onMayOpen = { true } }
    }

    fun moveToBackground() {
        val activeSurface = (session?.surface as? WebViewSurface) ?: return
        if (!agentActive) return
        ensureStage().attach(activeSurface.webView)
        session?.let { AgentForegroundService.persistCheckpoint(appContext, it.encodeCheckpoint()) }
    }

    fun restoreToForeground(activityContext: Context) {
        tabs.forEach { it.surface.contextWrapper.baseContext = activityContext }
        foregroundTick++
    }

    fun destroy() {
        stopAgent()
        tabs.forEach { it.surface.close() }
        tabs.clear()
        stage?.close(); stage = null
        scope.cancel()
    }

    private fun ensureStage(): BackgroundStage = stage ?: BackgroundStage(appContext).also { stage = it }

    private fun buildConfiguredRouter(): ModelRouter? {
        val hasLocal = installedLocalModel != null
        val remoteCfg = if (remoteEndpoint.isNotBlank() && remoteModel.isNotBlank()) {
            RemoteBackendConfig(RemoteProvider.OPENAI_COMPATIBLE, remoteEndpoint, remoteModel, remoteApiKey)
        } else null
        if (!hasLocal && (remoteCfg == null || !remoteConsentGranted)) return null
        val consent = RemoteEgressConsent(granted = remoteConsentGranted, consentId = if (remoteConsentGranted) "android-owner" else "")
        return ModelRouterFactory.build(installedLocalModel, File(appContext.cacheDir, "litertlm"), remoteCfg, consent)
    }

    private fun handleSessionUpdate(update: SessionUpdate) {
        when (update) {
            is SessionUpdate.Step -> {
                agentDetail = update.text
                stepLog.add(0, update.text)
            }
            is SessionUpdate.Status -> {
                agentHeadline = if (update.state == "working") "Peach working" else "Peach paused"
                update.reason?.let { agentDetail = it }
            }
            is SessionUpdate.Ask -> {
                pendingAsk = update
                agentHeadline = "Question for you"
                agentDetail = update.text
                stepLog.add(0, "Ask: ${update.text}")
            }
            is SessionUpdate.GateRequested -> {
                pendingGate = update.gate
                agentHeadline = if (update.gate.decision == "needs_presence") "Confirm action" else "Approval required"
                agentDetail = update.gate.description
                stepLog.add(0, "Gate (${update.gate.decision}): ${update.gate.description}")
            }
            is SessionUpdate.ControlChanged -> {
                personHolds = update.control.holder == "user"
                agentHeadline = if (personHolds) "You have control" else "Peach working"
                agentDetail = if (personHolds) "Tap Resume to continue." else "Peach resumed control."
                stepLog.add(0, agentHeadline)
            }
            is SessionUpdate.Finished -> {
                releaseSurfaceCallbacks(session)
                agentActive = false; personHolds = false; pendingGate = null; pendingAsk = null
                agentHeadline = "Finished (${update.message.outcome})"
                agentDetail = update.message.text
                stepLog.add(0, "Finished: ${update.message.text}")
            }
            is SessionUpdate.Failed -> {
                releaseSurfaceCallbacks(session)
                agentActive = false; personHolds = false; pendingGate = null; pendingAsk = null
                agentHeadline = "Stopped"
                agentDetail = update.text
                stepLog.add(0, "Error: ${update.text}")
            }
        }
        AgentForegroundService.notifyUpdate(appContext, update)
    }

    companion object {
        private const val PREFS_NAME = "peach_browser_prefs"
        private const val KEY_ENDPOINT = "remote_endpoint"
        private const val KEY_MODEL = "remote_model"
        private const val KEY_API_KEY = "remote_api_key"
        private const val KEY_CONSENT = "remote_consent"

        fun normalizeUrl(raw: String): String {
            val s = raw.trim()
            return when {
                s.isEmpty() -> BrowserTab.DEFAULT_HOME
                s.startsWith("http://") || s.startsWith("https://") -> s
                s.startsWith("127.0.0.1") || s.startsWith("localhost") -> "http://$s"
                "." in s && " " !in s -> "https://$s"
                else -> "https://duckduckgo.com/?q=${android.net.Uri.encode(s)}"
            }
        }
    }
}
