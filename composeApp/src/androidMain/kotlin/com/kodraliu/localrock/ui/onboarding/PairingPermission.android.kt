package com.kodraliu.localrock.ui.onboarding

import androidx.compose.runtime.Composable
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberPairingPermission(onResult: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val nearby = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val permissions = if (nearby) {
        arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
    } else {
        arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val denial = when {
            permissions.all { grants[it] == true } -> null
            nearby -> "Allow Nearby devices in app settings so LocalRock can join your robot’s Wi-Fi."
            else -> "Android needs precise location permission to join your robot’s Wi-Fi. Allow it in app settings and retry."
        }
        onResult(denial)
    }
    return {
        if (permissions.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) {
            onResult(null)
        } else {
            launcher.launch(permissions)
        }
    }
}
