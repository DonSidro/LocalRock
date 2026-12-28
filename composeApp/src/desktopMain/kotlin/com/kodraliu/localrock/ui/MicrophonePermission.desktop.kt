package com.kodraliu.localrock.ui

import androidx.compose.runtime.Composable

/** The desktop has no camera voice calls (camera live view is off there), so nothing asks for the microphone. */
@Composable
actual fun MicrophonePermissionHost() {}
