package com.kodraliu.localrock.ui.devices

import com.kodraliu.localrock.ui.adaptive.awayFromFold
import com.kodraliu.localrock.ui.adaptive.AppTopBar
import com.kodraliu.localrock.ui.exceptBottom
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import com.kodraliu.localrock.ui.adaptive.hingeInWindowPx
import com.kodraliu.localrock.ui.adaptive.isVerticalFold
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kodraliu.localrock.shared.device.Reachability
import com.kodraliu.localrock.shared.model.Device
import com.kodraliu.localrock.shared.vacuum.productDisplayName
import com.kodraliu.localrock.shared.onboarding.vacuumPairingSupported
import com.kodraliu.localrock.shared.notify.RobotProblem
import com.kodraliu.localrock.ui.AppColors
import com.kodraliu.localrock.ui.icons.RobotVacuum

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceListScreen(
    viewModel: DeviceListViewModel,
    onSettings: () -> Unit,
    onDeviceClick: (Device) -> Unit,
    onAddVacuum: () -> Unit,
    onPairDevice: (String) -> Unit = {},
) {
    val devices by viewModel.devices.collectAsState()
    val unpaired by viewModel.unpaired.collectAsState()
    val products by viewModel.productsByDuid.collectAsState()
    val reachability by viewModel.reachability.collectAsState()
    val problems by viewModel.problems.collectAsState()
    val refreshing by viewModel.refreshing.collectAsState()
    val error by viewModel.error.collectAsState()
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            AppTopBar(
                title = { Text("My vacuums") },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                    // Refresh moved to pull-to-refresh, so the bar keeps only two actions.
                    Box {
                        IconButton(onClick = { showOverflow = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                            DropdownMenuItem(
                                text = { Text("Sign out") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
                                onClick = {
                                    showOverflow = false
                                    showLogoutDialog = true
                                },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (vacuumPairingSupported && devices.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onAddVacuum,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Add vacuum") },
                )
            }
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize().padding(padding.exceptBottom()),
        ) {
            when {
                refreshing && devices.isEmpty() && error == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                devices.isEmpty() -> {
                    EmptyState(
                        modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
                        error = error,
                        canPair = vacuumPairingSupported,
                        onAddVacuum = onAddVacuum,
                        onRetry = viewModel::refresh,
                    )
                }

                else -> {
                    val hinge = hingeInWindowPx()?.takeIf { it.isVerticalFold }
                    val density = LocalDensity.current
                    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                    var gridLeft by remember { mutableStateOf(0f) }
                    val gap = with(density) { if (hinge == null) 10.dp else hinge.width.toDp() + 16.dp }
                    val columns = remember(hinge, gridLeft, rtl) {
                        if (hinge == null) GridCells.Adaptive(minSize = 320.dp)
                        else HingeColumns(hinge.left - gridLeft, rtl)
                    }
                    LazyVerticalGrid(
                        columns = columns,
                        modifier = Modifier.fillMaxSize().onGloballyPositioned { gridLeft = it.positionInWindow().x },
                        // Edge to edge: the grid scrolls behind the navigation bar and ends above it.
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 16.dp,
                            end = 16.dp,
                            bottom = 16.dp + padding.calculateBottomPadding(),
                        ),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        error?.let { msg ->
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                ErrorCard(message = msg, onRetry = viewModel::refresh)
                            }
                        }
                        items(devices, key = { it.duid }) { device ->
                            DeviceCard(
                                device = device,
                                model = productDisplayName(products[device.duid]).orEmpty(),
                                reachability = reachability[device.duid],
                                problem = problems[device.duid],
                                unpaired = device.duid in unpaired && vacuumPairingSupported,
                                onClick = { if (device.duid in unpaired && vacuumPairingSupported) onPairDevice(device.duid) else onDeviceClick(device) },
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(80.dp)) }
                    }
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Sign out?") },
            text = { Text("This clears saved pairing passwords and camera PINs from this app. You’ll need an email code to sign in again.") },
            confirmButton = {
                TextButton(onClick = { showLogoutDialog = false; viewModel.logout() }) {
                    Text("Sign out", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("Cancel") }
            }, modifier = Modifier.awayFromFold()
        )
    }
}

/** One empty screen that also carries the error case, so the list is never blank without a reason. */
@Composable
private fun EmptyState(
    modifier: Modifier,
    error: String?,
    canPair: Boolean,
    onAddVacuum: () -> Unit,
    onRetry: () -> Unit,
) {
    Box(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                if (error != null) Icons.Default.ErrorOutline else RobotVacuum,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = if (error != null) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (error != null) "Can't reach your server" else "No robots yet",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                error ?: if (canPair) "Add your first vacuum or refresh the list."
                else "Pair a vacuum with your server, then refresh the list.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            if (error == null && canPair) {
                Button(onClick = onAddVacuum) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add vacuum")
                }
            }
            TextButton(onClick = onRetry) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (error == null) "Refresh" else "Try again")
            }
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                message,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = onRetry) { Text("Retry") }
        }
    }
}

@Composable
private fun DeviceCard(
    device: Device,
    model: String,
    reachability: Reachability?,
    unpaired: Boolean,
    /** What is wrong with the robot right now, or null. */
    problem: RobotProblem?,
    onClick: () -> Unit,
) {
    // Without a local key there is nothing to talk to, so say that instead of silently ignoring taps.
    val notPaired = device.localKey == null
    // The robot's own answer wins; the server's flag is only used when the robot could not be asked.
    val online = when (reachability) {
        Reachability.ONLINE -> true
        Reachability.OFFLINE, Reachability.CHECKING -> false
        null -> device.online
    }
    val statusColor = when {
        unpaired -> MaterialTheme.colorScheme.tertiary
        notPaired -> MaterialTheme.colorScheme.error
        online -> AppColors.Good
        else -> MaterialTheme.colorScheme.outline
    }
    val statusText = when {
        unpaired -> "Not paired yet"
        notPaired -> "Setup incomplete"
        reachability == Reachability.CHECKING -> "Checking…"
        online -> "Online"
        else -> "Offline"
    }

    Surface(
        onClick = onClick,
        enabled = !notPaired || unpaired,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // A per-robot state badge is more useful here than repeating the app icon on every row.
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = when {
                    problem?.urgent == true -> MaterialTheme.colorScheme.errorContainer
                    problem != null -> UPKEEP_CONTAINER
                    online && !notPaired && !unpaired -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                },
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        RobotVacuum,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = when {
                            problem?.urgent == true -> MaterialTheme.colorScheme.onErrorContainer
                            problem != null -> ON_UPKEEP_CONTAINER
                            online && !notPaired && !unpaired -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    device.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (model.isNotEmpty()) {
                    Text(
                        model,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(top = 3.dp),
                ) {
                    Surface(shape = CircleShape, color = statusColor, modifier = Modifier.size(7.dp)) {}
                    Text(
                        statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (notPaired || unpaired) statusColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (problem != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            if (problem.urgent) Icons.Default.ErrorOutline else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (problem.urgent) MaterialTheme.colorScheme.error else AppColors.Warn,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            problem.text,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            // Orange text is hard to read on the card, so only the icon carries it.
                            color = if (problem.urgent) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (unpaired) {
                    Text(
                        "This robot has never connected to your server. Tap to pair it.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (notPaired) {
                    Text(
                        "This robot has no local key yet. Re-run pairing on your server to control it.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!notPaired || unpaired) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The same amber as a warning banner, so a dock that needs upkeep reads the same in both places. */
private val UPKEEP_CONTAINER = Color(0xFFFFE0B2)
private val ON_UPKEEP_CONTAINER = Color(0xFF5C3A00)

/** The side rail and safe insets can make the two usable regions different widths. */
private data class HingeColumns(val hingeLeft: Float, val rtl: Boolean) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val usable = (availableSize - spacing).coerceAtLeast(0)
        // 16 dp grid padding and 8 dp clearance on each side of the hinge.
        val left = (hingeLeft.toInt() - 24.dp.roundToPx()).coerceIn(0, usable)
        return if (rtl) listOf(usable - left, left) else listOf(left, usable - left)
    }
}
