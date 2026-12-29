package org.peach.mobile.browser

import peach.agent.ObservationMessage
import peach.agent.ToolSpec

/** Thrown when the page navigated, closed, or its render process died mid-operation. */
class PageGoneException(message: String) : Exception(message)

data class SurfaceLook(
    val observation: ObservationMessage,
    val searchRefs: Set<String>,
    val width: Double,
    val height: Double,
)

data class ElementSpot(val x: Double = 0.0, val y: Double = 0.0, val gone: String? = null)

data class WatchState(
    val changes: Int,
    val quietMs: Double,
    val ready: String,
    val moved: Boolean,
    val elsewhere: Boolean,
)

/** Narrow ADR-0001 browser seam decoupling host orchestration from the concrete WebView engine. */
interface BrowserSurface {
    val surfaceId: String
    val currentUrl: String?
    val canGoBack: Boolean
    val canGoForward: Boolean
    val progress: Int
    var onUserTouch: () -> Unit
    var onMayOpen: (String) -> Boolean
    var onNavigationChanged: (url: String, title: String, loading: Boolean) -> Unit

    suspend fun open(url: String): String?
    suspend fun waitForLoad(timeoutMs: Long = 15_000L)
    suspend fun collectObservation(observationId: String, hostTools: List<ToolSpec> = emptyList()): SurfaceLook
    suspend fun locate(observationId: String, ref: String): ElementSpot
    suspend fun resolveLink(observationId: String, ref: String): String?
    suspend fun startWatch(): Boolean
    suspend fun readWatch(): WatchState?
    suspend fun tap(x: Double, y: Double, pageWidth: Double)
    suspend fun swipe(forward: Boolean, pageWidth: Double, pageHeight: Double)
    suspend fun typeText(text: String, clear: Boolean): Boolean
    suspend fun readFieldValue(observationId: String, ref: String): String?
    suspend fun focusControl(observationId: String, ref: String): Boolean
    suspend fun selectOption(observationId: String, ref: String, option: String): Boolean
    suspend fun pressKey(key: String): Boolean
    suspend fun goBack(): Boolean
    suspend fun goForward(): Boolean
    suspend fun reload()
    suspend fun invokeSiteTool(name: String, argumentsJson: String): String
    fun close()
}
