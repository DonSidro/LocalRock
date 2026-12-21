package com.kodraliu.localrock.ui.onboarding

import androidx.compose.runtime.Composable

@Composable
internal actual fun rememberPairingPermission(onResult: (String?) -> Unit): () -> Unit = { onResult(null) }
