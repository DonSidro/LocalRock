package com.kodraliu.localrock.ui.messages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.kodraliu.localrock.ui.adaptive.LocalWindowLayout
import com.kodraliu.localrock.ui.adaptive.awayFromFold
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import com.kodraliu.localrock.ui.adaptive.LocalBannerTop
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kodraliu.localrock.shared.messages.AppMessage
import com.kodraliu.localrock.shared.messages.MessageCenter
import com.kodraliu.localrock.shared.messages.MessageSeverity
import kotlinx.coroutines.delay

private data class SeverityVisuals(val container: Color, val content: Color, val icon: ImageVector)

@Composable
private fun visualsFor(severity: MessageSeverity): SeverityVisuals {
    val scheme = MaterialTheme.colorScheme
    return when (severity) {
        MessageSeverity.ERROR -> SeverityVisuals(scheme.errorContainer, scheme.onErrorContainer, Icons.Default.Error)
        MessageSeverity.WARNING -> SeverityVisuals(Color(0xFFFFE0B2), Color(0xFF5C3A00), Icons.Default.Warning)
        MessageSeverity.SUCCESS -> SeverityVisuals(Color(0xFFC8E6C9), Color(0xFF1B5E20), Icons.Default.CheckCircle)
        MessageSeverity.INFO -> SeverityVisuals(scheme.secondaryContainer, scheme.onSecondaryContainer, Icons.Default.Info)
    }
}


/** One floating row, regardless of how many robots need attention. */
@Composable
fun BoxScope.MessageBannerArea(
    center: MessageCenter,
    modifier: Modifier = Modifier,
    onOpenDevice: (String) -> Unit = {},
) {
    val banners by center.banners.collectAsState()
    val alerts = remember(banners) {
        banners.sortedByDescending { it.severity == MessageSeverity.ERROR }
            .distinctBy { it.text }
    }
    val first = alerts.firstOrNull() ?: return
    var details by remember { mutableStateOf(false) }
    val visuals = visualsFor(first.severity)
    val rail = LocalWindowLayout.current.sideBars
    var compact by remember(first.key, first.text, alerts.size) { mutableStateOf(false) }
    LaunchedEffect(first.key, first.text, alerts.size) {
        delay(6000)
        compact = true
    }
    fun dismiss(text: String) {
        banners.filter { it.dismissible && it.text == text }.forEach { center.dismissBanner(it.key) }
    }

    Surface(
        modifier = modifier.align(if (rail && compact) Alignment.TopEnd else Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                .union(WindowInsets(top = LocalBannerTop.current.dp)))
            .padding(horizontal = if (rail) 12.dp else 56.dp, vertical = 8.dp)
            .widthIn(max = if (compact) { if (alerts.size > 1) 88.dp else 48.dp } else 360.dp)
            .fillMaxWidth().height(48.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = 4.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).height(48.dp).clickable(onClickLabel = "Show alerts") { details = true }
                    .padding(start = if (compact) 0.dp else 14.dp, end = if (compact) 0.dp else 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(visuals.icon, if (compact) first.text else first.severity.name.lowercase(), Modifier.size(18.dp))
                if (!compact) Text(first.text, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge)
                if (alerts.size > 1) Text("+${alerts.size - 1}", style = MaterialTheme.typography.labelMedium)
            }
            if (first.dismissible && !compact) {
                IconButton(onClick = { dismiss(first.text) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, "Dismiss", Modifier.size(20.dp))
                }
            }
        }
    }

    if (details) AlertDialog(
        modifier = Modifier.awayFromFold(),
        onDismissRequest = { details = false },
        title = { Text("Alerts") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                alerts.forEach { alert ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(alert.text)
                            alert.openDuid?.let { id ->
                                TextButton(onClick = { details = false; onOpenDevice(id) }) { Text("Open robot") }
                            }
                        }
                        if (alert.dismissible) IconButton(onClick = { dismiss(alert.text) }) {
                            Icon(Icons.Default.Close, "Dismiss")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { details = false }) { Text("Done") } },
    )
}


@Composable
fun BoxScope.TransientMessageHost(center: MessageCenter) {
    var current by remember { mutableStateOf<AppMessage?>(null) }
    LaunchedEffect(center) {
        center.transient.collect { msg ->
            current = msg
            delay(if (msg.severity == MessageSeverity.ERROR) 5000 else 3000)
            if (current?.id == msg.id) current = null
        }
    }
    AnimatedVisibility(
        visible = current != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
        current?.let { msg ->
            val v = visualsFor(msg.severity)
            Surface(
                color = v.container,
                contentColor = v.content,
                shape = MaterialTheme.shapes.medium,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                // The app draws behind the navigation bar, so keep the toast above it (#51);
                // cap the width so it stays readable (not stretched) on two-pane windows.
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(v.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(msg.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { current = null }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
