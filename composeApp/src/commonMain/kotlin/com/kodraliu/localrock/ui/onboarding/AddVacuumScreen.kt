package com.kodraliu.localrock.ui.onboarding

import com.kodraliu.localrock.ui.exceptBottom
import com.kodraliu.localrock.ui.adaptive.CenteredContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.kodraliu.localrock.shared.AppContainer
import com.kodraliu.localrock.shared.onboarding.OnboardingDevice
import com.kodraliu.localrock.shared.onboarding.OnboardingInput
import com.kodraliu.localrock.shared.onboarding.OnboardingSession
import com.kodraliu.localrock.shared.onboarding.VacuumOnboarder
import com.kodraliu.localrock.shared.onboarding.countryDomainFromIana
import com.kodraliu.localrock.shared.onboarding.deviceIanaTimezone
import com.kodraliu.localrock.shared.onboarding.formatOnboardingServerStatus
import com.kodraliu.localrock.shared.onboarding.onboardingTimedOutText
import com.kodraliu.localrock.shared.onboarding.posixTzFromIana
import com.kodraliu.localrock.shared.onboarding.sanitizeStackServer
import com.kodraliu.localrock.shared.onboarding.supportedIanaTimezones
import com.kodraliu.localrock.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private class AddVacuumModel(
    private val container: AppContainer,
    private val scope: CoroutineScope,
) {
    val onboarder = VacuumOnboarder()
    val step: StateFlow<VacuumOnboarder.Step> = onboarder.step
    private val adminApi = container.onboardingAdminApi

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _loadingDevices = MutableStateFlow(false)
    val loadingDevices: StateFlow<Boolean> = _loadingDevices.asStateFlow()

    private val _devices = MutableStateFlow<List<OnboardingDevice>>(emptyList())
    val devices: StateFlow<List<OnboardingDevice>> = _devices.asStateFlow()

    private val _devicesLoaded = MutableStateFlow(false)
    val devicesLoaded: StateFlow<Boolean> = _devicesLoaded.asStateFlow()

    private val _selectedDuid = MutableStateFlow<String?>(null)
    val selectedDuid: StateFlow<String?> = _selectedDuid.asStateFlow()

    private val _serverStatus = MutableStateFlow<String?>(null)
    val serverStatus: StateFlow<String?> = _serverStatus.asStateFlow()

    private val _result = MutableStateFlow<String?>(null)
    val result: StateFlow<String?> = _result.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun selectDuid(duid: String) { _selectedDuid.value = duid }

    fun loadDevices(adminPassword: String) {
        if (_loadingDevices.value || _running.value) return
        scope.launch {
            _loadingDevices.value = true
            _error.value = null
            try {
                container.appSettings.setAdminPassword(adminPassword)
                adminApi.login(adminPassword)
                val list = adminApi.listDevices()
                _devices.value = list
                _devicesLoaded.value = true
                if (
                    _selectedDuid.value == null ||
                    (_selectedDuid.value != NEW_VACUUM_SELECTION && _selectedDuid.value !in list.map { it.duid })
                ) {
                    _selectedDuid.value = list.firstOrNull()?.duid ?: NEW_VACUUM_SELECTION
                }
            } catch (e: Throwable) {
                _error.value = describe(e)
            } finally {
                _loadingDevices.value = false
            }
        }
    }

    fun start(
        adminPassword: String,
        ssid: String,
        password: String,
        timezone: String,
        newVacuumName: String = "",
    ) {
        if (_running.value) return
        val duid = _selectedDuid.value
        scope.launch {
            _running.value = true
            _error.value = null
            _result.value = null
            _serverStatus.value = null
            try {
                val baseUrl = container.appSettings.serverBaseUrl.value
                    ?: error("Server URL not set")
                if (duid == null) error("Load and select a vacuum to onboard first")

                container.appSettings.setAdminPassword(adminPassword)
                // 1. Register a server-side onboarding session so the server recovers the
                //    vacuum's public key while we provision it.
                adminApi.login(adminPassword)
                // Checked before the phone leaves the home network, where a broken stack is still easy to report.
                val problems = adminApi.stackProblems()
                if (problems.isNotEmpty()) error("The server is not ready for a vacuum: " + problems.joinToString("; "))
                container.appSettings.setWifiCredentials(ssid, password)
                val session = if (duid == NEW_VACUUM_SELECTION) {
                    adminApi.startNewVacuumSession(name = newVacuumName)
                } else {
                    adminApi.startSession(duid)
                }
                val sessionId = session.sessionId
                    ?: error("Server did not return a session id")

                // 2. Push Wi-Fi credentials + server URL to the vacuum over the local UDP handshake.
                onboarder.run(
                    OnboardingInput(
                        serverBaseUrl = baseUrl,
                        timezone = timezone,
                        homeSsid = ssid,
                        homePassword = password,
                    )
                )

                // 3. Poll the session until the vacuum reports in.
                _serverStatus.value = "Wi-Fi sent. Waiting for the vacuum to reach the server…"
                when (val outcome = pollSession(sessionId)) {
                    PairOutcome.Complete -> _result.value =
                        "Vacuum connected and its public key was recovered. " +
                            "It should now appear in your device list."
                    is PairOutcome.ConnectedNoKey -> _error.value =
                        "The vacuum reached the server, but its public key was never recovered, so " +
                            "it will appear in the list with no data. Factory-reset the vacuum and " +
                            "run onboarding again, keeping it next to the dock." + outcome.guidance.asSuffix()
                    is PairOutcome.Conflict -> _error.value =
                        "The server reported an identity conflict — this vacuum is already registered " +
                            "under different credentials. Remove it on the server, then retry." +
                            outcome.guidance.asSuffix()
                    is PairOutcome.TimedOut -> _result.value =
                        onboardingTimedOutText(outcome.samples, outcome.hasPublicKey, outcome.guidance)
                }
                // The device list only reloads when it opens or is pulled, so without this it keeps
                // showing "Not paired yet" for a vacuum that has just paired.
                refreshDeviceList()
            } catch (e: Throwable) {
                _error.value = describe(e)
            } finally {
                _running.value = false
            }
        }
    }

    private suspend fun refreshDeviceList() {
        try {
            container.deviceRepository.refresh()
            container.deviceRepository.probeReachability()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Pairing itself is done; the list still reloads on its own when pulled.
            println("[VacLocal] device list refresh after pairing failed: ${e.message}")
        }
    }

    private suspend fun pollSession(sessionId: String): PairOutcome {
        var last: OnboardingSession? = null
        repeat(POLL_ATTEMPTS) {
            val snap = runCatching { adminApi.getSession(sessionId) }.getOrNull()
            if (snap != null) {
                last = snap
                _serverStatus.value = formatOnboardingServerStatus(snap)
                if (snap.status == STATUS_CONFLICT) return PairOutcome.Conflict(snap.guidance)
                // The server defines success as connected AND the public key recovered. Without the
                // key the MQTT bridge cannot work, which surfaces later as "paired but no data".
                if (snap.complete || (snap.connected && snap.hasPublicKey)) return PairOutcome.Complete
            }
            delay(POLL_INTERVAL_MS)
        }
        return if (last?.connected == true) {
            PairOutcome.ConnectedNoKey(last?.guidance)
        } else {
            PairOutcome.TimedOut(last?.totalSamples ?: 0, last?.hasPublicKey == true, last?.guidance)
        }
    }

    private companion object {
        const val POLL_INTERVAL_MS = 5_000L
        const val POLL_ATTEMPTS = 60 // ~5 minutes
        const val STATUS_CONFLICT = "conflict"
    }
}

private sealed interface PairOutcome {
    /** Connected and the public key was recovered — the vacuum is usable. */
    data object Complete : PairOutcome
    /** Reached the server, but no public key: it will show up with no data. */
    data class ConnectedNoKey(val guidance: String?) : PairOutcome
    /** Server reports the vacuum is already registered under other credentials. */
    data class Conflict(val guidance: String?) : PairOutcome
    /** Not connected within the wait window; [samples] and [hasPublicKey] say how far it got. */
    data class TimedOut(val samples: Int, val hasPublicKey: Boolean, val guidance: String?) : PairOutcome
}

private const val CAMERA_NAME_LIMIT = 15
private const val NEW_VACUUM_SELECTION = "__new__"

private fun String?.asSuffix(): String = this?.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""

private fun describe(e: Throwable): String = "${e::class.simpleName}: ${e.message ?: "Unknown error"}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddVacuumScreen(onBack: () -> Unit, initialDuid: String? = null) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val model = remember { AddVacuumModel(container, scope).also { m -> initialDuid?.let(m::selectDuid) } }
    // Coming from a robot that is not paired yet: list the vacuums with the saved admin password, so it is already picked.
    androidx.compose.runtime.LaunchedEffect(initialDuid) {
        val saved = container.appSettings.adminPassword.value
        if (initialDuid != null && !saved.isNullOrBlank()) model.loadDevices(saved.trim())
    }

    val step by model.step.collectAsState()
    val running by model.running.collectAsState()
    val loadingDevices by model.loadingDevices.collectAsState()
    val devices by model.devices.collectAsState()
    val devicesLoaded by model.devicesLoaded.collectAsState()
    val selectedDuid by model.selectedDuid.collectAsState()
    val serverStatus by model.serverStatus.collectAsState()
    val result by model.result.collectAsState()
    val error by model.error.collectAsState()

    var adminPassword by remember { mutableStateOf(container.appSettings.adminPassword.value.orEmpty()) }
    var newVacuumName by remember { mutableStateOf("") }
    var ssid by remember { mutableStateOf(container.appSettings.wifiSsid.value.orEmpty()) }
    var password by remember { mutableStateOf(container.appSettings.wifiPassword.value.orEmpty()) }
    var timezone by remember { mutableStateOf(deviceIanaTimezone()) }

    val canStartPairing = !running && !loadingDevices &&
        selectedDuid != null && ssid.isNotBlank() && password.isNotBlank() && timezone.isNotBlank()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Vacuum") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        CenteredContent {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding.exceptBottom())
                    .verticalScroll(rememberScrollState())
                    // Edge to edge: the content scrolls behind the navigation bar and ends above it.
                    .padding(bottom = padding.calculateBottomPadding())
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    "Put the robot in pairing mode, then connect it to your home Wi-Fi.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                ServerVacuumCard(
                    adminPassword = adminPassword,
                    onAdminPasswordChange = { adminPassword = it },
                    devices = devices,
                    devicesLoaded = devicesLoaded,
                    selectedDuid = selectedDuid,
                    newVacuumName = newVacuumName,
                    onNewVacuumNameChange = { newVacuumName = it },
                    loadingDevices = loadingDevices,
                    enabled = !running,
                    onLoadDevices = { model.loadDevices(adminPassword.trim()) },
                    onSelectDevice = { model.selectDuid(it) },
                )

                NetworkDetailsCard(
                    ssid = ssid,
                    password = password,
                    timezone = timezone,
                    running = running,
                    canStartPairing = canStartPairing,
                    onSsidChange = { ssid = it },
                    onPasswordChange = { password = it },
                    onTimezoneChange = { timezone = it },
                    onStartPairing = {
                        model.start(
                            adminPassword = adminPassword.trim(),
                            ssid = ssid.trim(),
                            password = password,
                            timezone = timezone.trim(),
                            newVacuumName = newVacuumName.trim(),
                        )
                    },
                )

                val serverUrl by container.appSettings.serverBaseUrl.collectAsState()
                val robotName = remember(serverUrl) { runCatching { sanitizeStackServer(serverUrl.orEmpty()) }.getOrNull() }
                if (robotName != null && robotName.length > CAMERA_NAME_LIMIT) {
                    Text(
                        "The robot will remember this server as \"$robotName\". Pairing works with that name, but the robot's camera " +
                            "and Matter requests are limited to $CAMERA_NAME_LIMIT characters including the trailing slash, " +
                            "with no port. A name like api-r.example.com on port 443 fits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SetupProgressCard(step = step, running = running, serverStatus = serverStatus)

                error?.let { message ->
                    SetupMessageCard(
                        title = "Pairing failed",
                        message = message,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }

                result?.let { message ->
                    SetupMessageCard(
                        title = "Robot connected",
                        message = message,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }

                SetupLogsCard(step = step, running = running, error = error, result = result)

                Text(
                    "After the robot joins your network, it will appear in the device list. " +
                        "This can take around 30 seconds.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NetworkDetailsCard(
    ssid: String,
    password: String,
    timezone: String,
    running: Boolean,
    canStartPairing: Boolean,
    onSsidChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTimezoneChange: (String) -> Unit,
    onStartPairing: () -> Unit,
) {
    var passwordVisible by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Network details", style = MaterialTheme.typography.titleLarge)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            OutlinedTextField(
                value = ssid,
                onValueChange = onSsidChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !running,
                singleLine = true,
                label = { Text("Home Wi-Fi network") },
                placeholder = { Text("HomeNetwork_5G") },
                supportingText = { Text("Use the network your robot should join.") },
            )

            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !running,
                singleLine = true,
                label = { Text("Wi-Fi password") },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    FilledTonalIconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        )
                    }
                },
            )

            TimezonePicker(selected = timezone, onSelect = onTimezoneChange, enabled = !running)

            Button(
                onClick = onStartPairing,
                enabled = canStartPairing,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                if (running) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = if (running) "Pairing robot…" else "Start pairing",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimezonePicker(selected: String, onSelect: (String) -> Unit, enabled: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    // Keep the device's detected zone selectable even when it is outside the curated list, so the
    // pre-selected value always appears in the dropdown.
    val options = remember(selected) {
        val supported = supportedIanaTimezones()
        if (selected in supported) supported else supported + selected
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { if (enabled) expanded = !expanded },
        ) {
            OutlinedTextField(
                value = selected,
                onValueChange = {},
                readOnly = true,
                enabled = enabled,
                singleLine = true,
                label = { Text("Timezone") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth(),
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { tz ->
                    DropdownMenuItem(
                        text = { Text(tz) },
                        onClick = { onSelect(tz); expanded = false },
                    )
                }
            }
        }
        Text(
            "Country: ${countryDomainFromIana(selected)} • POSIX: ${posixTzFromIana(selected)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SetupProgressCard(step: VacuumOnboarder.Step, running: Boolean, serverStatus: String?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Pairing status", style = MaterialTheme.typography.titleMedium)
            Text(
                text = stepLabel(step),
                style = MaterialTheme.typography.bodyLarge,
                color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            serverStatus?.let {
                Text(
                    text = "Server: $it",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServerVacuumCard(
    adminPassword: String,
    onAdminPasswordChange: (String) -> Unit,
    devices: List<OnboardingDevice>,
    devicesLoaded: Boolean,
    selectedDuid: String?,
    newVacuumName: String,
    onNewVacuumNameChange: (String) -> Unit,
    loadingDevices: Boolean,
    enabled: Boolean,
    onLoadDevices: () -> Unit,
    onSelectDevice: (String) -> Unit,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Server & vacuum", style = MaterialTheme.typography.titleLarge)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                "Sign in to your server's admin panel and pick an imported vacuum, " +
                    "or choose New vacuum if it has never been on the cloud.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = adminPassword,
                onValueChange = onAdminPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled && !loadingDevices,
                singleLine = true,
                label = { Text("Admin password") },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    FilledTonalIconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        )
                    }
                },
            )

            Button(
                onClick = onLoadDevices,
                enabled = enabled && !loadingDevices && adminPassword.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                if (loadingDevices) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(if (loadingDevices) "Loading vacuums…" else "Load vacuums")
            }

            if (devicesLoaded) {
                val isNewVacuum = selectedDuid == NEW_VACUUM_SELECTION
                val selected = devices.firstOrNull { it.duid == selectedDuid }
                val selectedLabel = when {
                    isNewVacuum -> "New vacuum (never on the cloud)"
                    selected != null -> selected.displayName
                    else -> "Select a vacuum"
                }
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { if (enabled) expanded = !expanded },
                ) {
                    OutlinedTextField(
                        value = selectedLabel,
                        onValueChange = {},
                        readOnly = true,
                        enabled = enabled,
                        singleLine = true,
                        label = { Text("Vacuum to onboard") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        devices.forEach { device ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(device.displayName)
                                        val hint = buildString {
                                            append(if (device.connected) "connected" else "not connected")
                                            if (device.onboarding?.hasPublicKey == true) append(" • key ready")
                                            if (device.onboarding?.unsupported == true) append(" • unsupported")
                                        }
                                        Text(
                                            hint,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                onClick = { onSelectDevice(device.duid); expanded = false },
                            )
                        }
                        if (devices.isNotEmpty()) HorizontalDivider()
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text("New vacuum")
                                    Text(
                                        "Not imported yet / never used with Roborock cloud",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            onClick = { onSelectDevice(NEW_VACUUM_SELECTION); expanded = false },
                        )
                    }
                }
                if (isNewVacuum) {
                    OutlinedTextField(
                        value = newVacuumName,
                        onValueChange = onNewVacuumNameChange,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = enabled,
                        singleLine = true,
                        label = { Text("Vacuum name (optional)") },
                        supportingText = {
                            Text("Optional name shown in your device list once it connects.")
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupMessageCard(title: String, message: String, containerColor: Color, contentColor: Color) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SetupLogsCard(step: VacuumOnboarder.Step, running: Boolean, error: String?, result: String?) {
    val logs = buildList {
        add("[setup] Ready to begin robot provisioning.")
        if (running) add("[setup] ${stepLabel(step)}")
        when {
            error != null -> add("[error] $error")
            result != null -> add("[success] $result")
            !running -> add("[setup] Enter Wi-Fi details and start pairing.")
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Terminal, contentDescription = null)
                Text("Setup logs", style = MaterialTheme.typography.titleMedium)
            }
            Surface(
                modifier = Modifier.fillMaxWidth().height(172.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.large,
            ) {
                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        logs.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = logColor(line),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun logColor(line: String): Color = when {
    line.startsWith("[error]") -> MaterialTheme.colorScheme.error
    line.startsWith("[success]") -> MaterialTheme.colorScheme.primary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun stepLabel(step: VacuumOnboarder.Step): String = when (step) {
    VacuumOnboarder.Step.Idle -> "Waiting to start"
    VacuumOnboarder.Step.JoiningWifi -> "Connecting to the robot Wi-Fi…"
    VacuumOnboarder.Step.SendingHello -> "Starting pairing session…"
    VacuumOnboarder.Step.AwaitingHello -> "Waiting for the robot to respond…"
    VacuumOnboarder.Step.SendingWifiConfig -> "Sending Wi-Fi credentials…"
    VacuumOnboarder.Step.AwaitingAck -> "Waiting for the robot to join your network…"
    VacuumOnboarder.Step.Done -> "Pairing completed"
}
