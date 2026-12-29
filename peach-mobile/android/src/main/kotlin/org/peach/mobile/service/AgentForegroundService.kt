package org.peach.mobile.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.peach.mobile.agent.HostSession
import org.peach.mobile.agent.SessionUpdate

/**
 * Android ForegroundService maintaining live task notifications, WakeLock discipline, and
 * versioned [peach.agent.AgentCheckpoint] persistence across background pauses or OS kills.
 */
class AgentForegroundService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                activeSession?.let { persistCheckpoint(this, it.encodeCheckpoint()); it.stop() }
                releaseResources()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Peach Agent"
                val detail = intent.getStringExtra(EXTRA_DETAIL) ?: "Working..."
                val active = intent.getBooleanExtra(EXTRA_ACTIVE, true)
                startForeground(NOTIF_ID, buildNotification(title, detail, active), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
                if (active) acquireWakeLock() else releaseWakeLock()
                activeSession?.let { persistCheckpoint(this, it.encodeCheckpoint()) }
                return START_NOT_STICKY
            }
            else -> {
                val detail = intent?.getStringExtra(EXTRA_DETAIL) ?: "Agent task active"
                startForeground(NOTIF_ID, buildNotification("Peach Agent", detail, true), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
                acquireWakeLock()
                return START_NOT_STICKY
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        activeSession?.let { persistCheckpoint(this, it.encodeCheckpoint()); it.stop() }
        releaseResources()
        stopSelf()
    }

    override fun onDestroy() {
        activeSession?.let { persistCheckpoint(this, it.encodeCheckpoint()) }
        releaseResources()
        scope.cancel()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "peach:agent-task").apply { acquire(15 * 60_000L) }
    }

    private fun releaseWakeLock() { wakeLock?.let { if (it.isHeld) it.release() }; wakeLock = null }

    private fun releaseResources() {
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun buildNotification(title: String, detail: String, showStop: Boolean): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Peach Agent", NotificationManager.IMPORTANCE_LOW))
        val stopPending = PendingIntent.getService(
            this, 1, Intent(this, AgentForegroundService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle(title)
            .setContentText(detail)
            .setOngoing(showStop)
            .apply { if (showStop) addAction(Notification.Action.Builder(null, "Stop", stopPending).build()) }
            .build()
    }

    companion object {
        const val CHANNEL_ID = "peach_agent_live"
        const val ACTION_UPDATE = "org.peach.mobile.AGENT_UPDATE"
        const val ACTION_STOP = "org.peach.mobile.AGENT_STOP"
        const val EXTRA_TITLE = "title"
        const val EXTRA_DETAIL = "detail"
        const val EXTRA_ACTIVE = "active"
        private const val NOTIF_ID = 1001
        private const val NOTIF_STATUS_ID = 1002
        private const val PREFS = "peach_agent_checkpoint"
        private const val KEY_CHECKPOINT = "checkpoint_json"

        @Volatile var activeSession: HostSession? = null

        fun persistCheckpoint(context: Context, json: String) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_CHECKPOINT, json).apply()
        }

        fun loadCheckpoint(context: Context): String? =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_CHECKPOINT, null)

        fun clearCheckpoint(context: Context) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_CHECKPOINT).apply()
        }

        fun notifyUpdate(context: Context, update: SessionUpdate) {
            val (title, detail, active) = when (update) {
                is SessionUpdate.Step -> Triple("Peach Agent", update.text, true)
                is SessionUpdate.Status -> Triple("Peach Agent", update.reason ?: update.state, update.state == "working")
                is SessionUpdate.Ask -> Triple("Peach needs your input", update.text, false)
                is SessionUpdate.GateRequested -> Triple("Approval required", update.gate.description, false)
                is SessionUpdate.ControlChanged -> Triple("Peach Agent", if (update.control.holder == "user") "Paused (you have control)" else "Resumed", update.control.holder != "user")
                is SessionUpdate.Finished -> Triple("Peach finished", update.message.text, false)
                is SessionUpdate.Failed -> Triple("Peach stopped", update.text, false)
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Peach Agent", NotificationManager.IMPORTANCE_LOW))
            if (active) {
                nm.cancel(NOTIF_STATUS_ID)
                val intent = Intent(context, AgentForegroundService::class.java).setAction(ACTION_UPDATE)
                    .putExtra(EXTRA_TITLE, title).putExtra(EXTRA_DETAIL, detail.take(200)).putExtra(EXTRA_ACTIVE, true)
                context.startForegroundService(intent)
            } else {
                context.stopService(Intent(context, AgentForegroundService::class.java))
                val notice = Notification.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_menu_compass)
                    .setContentTitle(title)
                    .setContentText(detail.take(200))
                    .setOngoing(false)
                    .setAutoCancel(true)
                    .build()
                nm.notify(NOTIF_STATUS_ID, notice)
            }
        }
    }
}
