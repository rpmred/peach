package org.peach.chromium

/**
 * Thin Android OS bridge between Chromium Android (`enable_glic = true`,
 * `is_desktop_android = true`) and `peach-core/service-mesh`.
 */
interface AndroidOsBridge {
    suspend fun confirmPresence(reason: String): Boolean
    fun startForegroundTask(taskId: String, summary: String)
    fun stopForegroundTask(taskId: String)
}
