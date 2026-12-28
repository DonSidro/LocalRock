package com.kodraliu.localrock

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.kodraliu.localrock.shared.notify.RobotNotifications
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Keeps the network open for a launcher shortcut when the user leaves before the robot answers:
 * Android 15 cuts it off a few seconds after an app goes to the background. The command itself runs
 * in [LocalRockApp]; this only lasts as long as it does.
 */
class QuickActionService : Service() {

    private val scope = MainScope()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        RobotNotifications.ensureChannels(this)
        val notification = NotificationCompat.Builder(this, RobotNotifications.CHANNEL_WATCHING)
            .setSmallIcon(R.drawable.ic_stat_robot)
            .setContentTitle(getString(R.string.quick_action_sending))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            // Most commands are done long before the 10 s after which Android shows it.
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_DEFERRED)
            .build()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
        } catch (e: Exception) {
            println("[VacLocal] quick action service could not go foreground: ${e.message}")
        }
        scope.launch {
            (application as LocalRockApp).quickActionsRunning.first { it == 0 }
            // Does nothing when another shortcut was tapped meanwhile; that start stops the service.
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 2

        /** Call while the app is on screen; the command runs without the service too, only less surely. */
        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, QuickActionService::class.java)) }
                .onFailure { println("[VacLocal] quick action service not started: ${it.message}") }
        }
    }
}
