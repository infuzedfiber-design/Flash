package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FirmwareInspector
import com.example.data.VaultPreferencesRepository
import com.example.hardware.UsbHostInspector
import com.example.model.AppTab
import com.example.model.FirmwareImageInfo
import com.example.model.LanAddressInfo
import com.example.model.OntBackupProfile
import com.example.model.PortProbeResult
import com.example.model.ServerRuntimeState
import com.example.model.UsbSerialDeviceInfo
import com.example.network.LanFirmwareServer
import com.example.network.TelnetAndProbeClient
import com.example.network.TelnetUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OntFlashUiState(
    val selectedTab: AppTab = AppTab.FIRMWARE,
    val isInspectingFirmware: Boolean = false,
    val firmwareInfo: FirmwareImageInfo? = null,
    val firmwareError: String? = null,
    val lanAddresses: List<LanAddressInfo> = emptyList(),
    val targetRouterIpInput: String = "192.168.1.1",
    val httpPortInput: String = "8080",
    val tftpPortInput: String = "6969",
    val telnetPortInput: String = "23",
    val isProbingPorts: Boolean = false,
    val probeResults: List<PortProbeResult> = emptyList(),
    val usbDevices: List<UsbSerialDeviceInfo> = emptyList(),
    val selectedGuideId: String = "telnet_tftp",
    val statusBannerMessage: String? = null
)

class OntFlashViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = VaultPreferencesRepository(application)
    private val lanServer = LanFirmwareServer(application, viewModelScope)
    private val telnetClient = TelnetAndProbeClient(viewModelScope)

    private val _uiState = MutableStateFlow(OntFlashUiState())
    val uiState: StateFlow<OntFlashUiState> = _uiState.asStateFlow()

    val serverState: StateFlow<ServerRuntimeState> = lanServer.state
    val telnetState: StateFlow<TelnetUiState> = telnetClient.telnetState
    val backupProfile: StateFlow<OntBackupProfile> = repository.profileFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OntBackupProfile()
    )

    init {
        refreshNetworkInterfaces()
        refreshUsbDevices()
        viewModelScope.launch {
            repository.profileFlow.collect { profile ->
                _uiState.update { state ->
                    if (state.targetRouterIpInput == "192.168.1.1" && profile.targetRouterIp.isNotBlank()) {
                        state.copy(
                            targetRouterIpInput = profile.targetRouterIp,
                            httpPortInput = profile.httpPort.toString(),
                            tftpPortInput = profile.tftpPort.toString()
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBannerMessage = null, firmwareError = null) }
    }

    fun inspectFirmwareUri(uri: Uri) {
        val ctx = getApplication<Application>()
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        _uiState.update { it.copy(isInspectingFirmware = true, firmwareError = null) }
        viewModelScope.launch {
            val result = FirmwareInspector.inspectUri(ctx, uri)
            result.onSuccess { info ->
                lanServer.updateFirmwareTarget(uri, info.fileName, info.sizeBytes)
                _uiState.update {
                    it.copy(
                        isInspectingFirmware = false,
                        firmwareInfo = info,
                        firmwareError = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isInspectingFirmware = false,
                        firmwareError = err.message ?: "Failed to inspect .bin file."
                    )
                }
            }
        }
    }

    fun clearFirmware() {
        lanServer.updateFirmwareTarget(null, "", 0L)
        _uiState.update { it.copy(firmwareInfo = null, firmwareError = null) }
    }

    fun refreshNetworkInterfaces() {
        val addresses = LanFirmwareServer.getLocalLanIpv4Addresses()
        _uiState.update { it.copy(lanAddresses = addresses) }
    }

    fun updateHttpPortInput(value: String) {
        val filtered = value.filter { it.isDigit() }.take(5)
        _uiState.update { it.copy(httpPortInput = filtered) }
    }

    fun updateTftpPortInput(value: String) {
        val filtered = value.filter { it.isDigit() }.take(5)
        _uiState.update { it.copy(tftpPortInput = filtered) }
    }

    fun toggleHttpServer() {
        if (serverState.value.httpRunning) {
            lanServer.stopHttpServer()
        } else {
            val port = _uiState.value.httpPortInput.toIntOrNull()?.coerceIn(1024, 65535) ?: 8080
            _uiState.update { it.copy(httpPortInput = port.toString()) }
            persistNetworkPrefs()
            lanServer.startHttpServer(port)
        }
    }

    fun toggleTftpServer() {
        if (serverState.value.tftpRunning) {
            lanServer.stopTftpServer()
        } else {
            val port = _uiState.value.tftpPortInput.toIntOrNull()?.coerceIn(1, 65535) ?: 6969
            _uiState.update { it.copy(tftpPortInput = port.toString()) }
            persistNetworkPrefs()
            lanServer.startTftpServer(port)
        }
    }

    fun clearServerLogs() {
        lanServer.clearLogs()
    }

    fun updateTargetRouterIp(ip: String) {
        _uiState.update { it.copy(targetRouterIpInput = ip.trim()) }
    }

    fun updateTelnetPort(port: String) {
        _uiState.update { it.copy(telnetPortInput = port.filter { c -> c.isDigit() }.take(5)) }
    }

    fun probeRouterPorts() {
        val host = _uiState.value.targetRouterIpInput.ifBlank { "192.168.1.1" }
        persistNetworkPrefs()
        _uiState.update { it.copy(isProbingPorts = true) }
        viewModelScope.launch {
            val results = telnetClient.probeRouterPorts(host)
            _uiState.update { it.copy(isProbingPorts = false, probeResults = results) }
        }
    }

    fun toggleTelnetConnection() {
        if (telnetState.value.isConnected || telnetState.value.isConnecting) {
            telnetClient.disconnect()
        } else {
            val host = _uiState.value.targetRouterIpInput.ifBlank { "192.168.1.1" }
            val port = _uiState.value.telnetPortInput.toIntOrNull()?.coerceIn(1, 65535) ?: 23
            persistNetworkPrefs()
            telnetClient.connect(host, port)
        }
    }

    fun sendTelnetCommand(command: String) {
        if (command.isBlank()) return
        telnetClient.sendCommand(command)
    }

    fun clearTelnetOutput() {
        telnetClient.clearOutput()
    }

    fun refreshUsbDevices() {
        val devices = UsbHostInspector.scanAttachedDevices(getApplication())
        _uiState.update { it.copy(usbDevices = devices) }
    }

    fun toggleChecklistItem(itemId: String, checked: Boolean) {
        viewModelScope.launch {
            repository.updateChecklistItem(itemId, checked)
        }
    }

    fun saveBackupProfile(updated: OntBackupProfile) {
        viewModelScope.launch {
            repository.saveProfile(
                updated.copy(
                    targetRouterIp = _uiState.value.targetRouterIpInput.ifBlank { updated.targetRouterIp },
                    httpPort = _uiState.value.httpPortInput.toIntOrNull() ?: updated.httpPort,
                    tftpPort = _uiState.value.tftpPortInput.toIntOrNull() ?: updated.tftpPort
                )
            )
            _uiState.update { it.copy(statusBannerMessage = "Backup vault saved offline.") }
        }
    }

    fun selectGuide(guideId: String) {
        _uiState.update { it.copy(selectedGuideId = guideId) }
    }

    fun formatBackupExportText(profile: OntBackupProfile): String {
        val fw = _uiState.value.firmwareInfo
        return buildString {
            appendLine("=== ONT FLASH · HG6245D BACKUP VAULT ===")
            appendLine("Target Router IP : ${profile.targetRouterIp}")
            appendLine("PON Serial (GPON): ${profile.ponSerial.ifBlank { "(not recorded)" }}")
            appendLine("LOID             : ${profile.loid.ifBlank { "(not recorded)" }}")
            appendLine("PLOAM Password   : ${profile.ploamPassword.ifBlank { "(not recorded)" }}")
            appendLine("WAN VLAN ID      : ${profile.wanVlanId.ifBlank { "(not recorded)" }}")
            appendLine("MAC Address      : ${profile.macAddress.ifBlank { "(not recorded)" }}")
            appendLine("SuperAdmin User  : ${profile.superAdminUser.ifBlank { "(not recorded)" }}")
            appendLine("Notes            : ${profile.notes.ifBlank { "-" }}")
            if (fw != null) {
                appendLine()
                appendLine("--- Loaded Firmware Image ---")
                appendLine("File   : ${fw.fileName}")
                appendLine("Size   : ${fw.sizeBytes} bytes")
                appendLine("Format : ${fw.detectedFormat}")
                appendLine("SHA-256: ${fw.sha256}")
                appendLine("MD5    : ${fw.md5}")
            }
        }
    }

    private fun persistNetworkPrefs() {
        val routerIp = _uiState.value.targetRouterIpInput.ifBlank { "192.168.1.1" }
        val httpPort = _uiState.value.httpPortInput.toIntOrNull() ?: 8080
        val tftpPort = _uiState.value.tftpPortInput.toIntOrNull() ?: 6969
        viewModelScope.launch {
            repository.updateNetworkPrefs(routerIp, httpPort, tftpPort)
        }
    }

    override fun onCleared() {
        super.onCleared()
        lanServer.stopAll()
        telnetClient.disconnect()
    }
}
