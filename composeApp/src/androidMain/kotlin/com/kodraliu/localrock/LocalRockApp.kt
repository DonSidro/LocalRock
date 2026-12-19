package com.kodraliu.localrock

import android.app.Application
import android.widget.Toast
import com.kodraliu.localrock.shared.AppContainer
import com.kodraliu.localrock.shared.protocol.initVacLocalAndroidContext
import com.kodraliu.localrock.shared.quick.QuickActionRequest
import com.russhwolf.settings.SharedPreferencesSettings
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/**
 * Owns the [AppContainer] so it belongs to the process rather than to the activity: the
 * background-alerts service has to reach the same connection and monitor after the activity is gone.
 */
class LocalRockApp : Application() {

    val container: AppContainer by lazy {
        AppContainer(SharedPreferencesSettings(getSharedPreferences("vaclocal", MODE_PRIVATE)))
    }

    /** Outlives the activity that asked: a launcher shortcut closes its activity before the robot answers. */
    private val scope = MainScope()

    override fun onCreate() {
        super.onCreate()
        initVacLocalAndroidContext(this)
    }

    fun runQuickAction(request: QuickActionRequest) {
        Toast.makeText(this, R.string.quick_action_sending, Toast.LENGTH_SHORT).show()
        scope.launch {
            val result = container.quickActions.run(request)
            Toast.makeText(this@LocalRockApp, result.message, Toast.LENGTH_LONG).show()
        }
    }
}
