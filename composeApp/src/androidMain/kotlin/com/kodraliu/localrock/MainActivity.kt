package com.kodraliu.localrock

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.kodraliu.localrock.shared.AppContainer
import com.kodraliu.localrock.shared.notify.RobotNotifications
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var container: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        // A recreated activity keeps its view models only across a configuration change. After process
        // death the robot screens would be restored with no robots loaded and crash, so start afresh:
        // the launch goes back into the last opened robot by itself.
        super.onCreate(savedInstanceState.takeIf { lastNonConfigurationInstance != null })

        container = (application as LocalRockApp).container
        openRobotFrom(intent)

        // Android only allows a foreground service to be started while the app is on screen, so
        // the background watch is brought in line with the setting here rather than from the setting.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                container.backgroundWatchWanted.collect { wanted ->
                    RobotMonitorService.sync(this@MainActivity, wanted)
                }
            }
        }

        // Routine shortcuts follow the robot opened last, which is the one the static shortcuts act on.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                container.appSettings.lastOpenedDuid.collectLatest {
                    try {
                        publishRoutineShortcuts(this@MainActivity, container.quickActions.routines(null))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        println("[VacLocal] routine shortcuts not updated: ${e.message}")
                    }
                }
            }
        }

        setContent { App(container) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRobotFrom(intent)
    }

    /** A tapped robot notification carries the robot it is about. */
    private fun openRobotFrom(intent: Intent?) {
        val duid = intent?.getStringExtra(RobotNotifications.EXTRA_OPEN_DUID) ?: return
        intent.removeExtra(RobotNotifications.EXTRA_OPEN_DUID)
        container.requestOpenDevice(duid)
    }
}
