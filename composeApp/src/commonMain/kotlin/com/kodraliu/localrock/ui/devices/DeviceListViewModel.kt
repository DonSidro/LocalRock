package com.kodraliu.localrock.ui.devices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kodraliu.localrock.shared.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DeviceListViewModel(
    private val container: AppContainer,
) : ViewModel() {

    val devices = container.deviceRepository.devices
    val productsByDuid = container.deviceRepository.productsByDuid
    val reachability = container.deviceRepository.reachability
    val problems = container.robotProblems
    val unpaired = container.deviceRepository.unpaired

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init { refresh() }

    fun refresh() {
        if (!_refreshing.compareAndSet(false, true)) return
        viewModelScope.launch {
            _error.value = null
            try {
                container.deviceRepository.refresh()
                container.deviceRepository.probeReachability()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to load devices"
            } finally {
                _refreshing.value = false
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            container.consumePendingOpen()
            container.deviceRepository.logout()
        }
    }
}
