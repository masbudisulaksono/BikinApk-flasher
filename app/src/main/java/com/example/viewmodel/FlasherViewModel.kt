package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SafetyChecklistRepository
import com.example.hardware.UsbHardwareController
import com.example.model.HardwareFaultCode
import com.example.model.HardwareLinkStatus
import com.example.model.LogLevel
import com.example.model.OperationStatus
import com.example.model.PhoneDiagnostics
import com.example.model.SafetyChecklistItem
import com.example.model.SelectedFirmwareFile
import com.example.model.StbOperationType
import com.example.model.TerminalLogEntry
import com.example.model.UsbDeviceSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FlasherUiState(
    val linkStatus: HardwareLinkStatus = HardwareLinkStatus.DISCONNECTED,
    val attachedDevices: List<UsbDeviceSummary> = emptyList(),
    val activeDevice: UsbDeviceSummary? = null,
    val activeFault: HardwareFaultCode? = null,
    val phoneDiagnostics: PhoneDiagnostics = PhoneDiagnostics(),
    val bootloaderFile: SelectedFirmwareFile? = null,
    val romFile: SelectedFirmwareFile? = null,
    val selectedPartition: String = "Full Image (WorldCup)",
    val operationStatus: OperationStatus = OperationStatus.Idle,
    val logs: List<TerminalLogEntry> = emptyList(),
    val checkedChecklistIds: Set<String> = emptySet(),
    val isDarkTheme: Boolean? = null,
    val isInspectingFile: Boolean = false
) {
    val checklistItems: List<SafetyChecklistItem>
        get() = SafetyChecklistRepository.defaultSafetyChecklist

    val criticalChecklistDone: Boolean
        get() = checklistItems
            .filter { it.isCritical }
            .all { checkedChecklistIds.contains(it.id) }

    val checklistProgress: Float
        get() = if (checklistItems.isEmpty()) 1f
        else checkedChecklistIds.size.toFloat() / checklistItems.size.toFloat()
}

class FlasherViewModel(application: Application) : AndroidViewModel(application) {

    private val checklistRepository = SafetyChecklistRepository(application.applicationContext)
    private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private var logCounter = 1L

    private val _logs = MutableStateFlow<List<TerminalLogEntry>>(
        listOf(
            TerminalLogEntry(
                id = 0L,
                timestamp = timeFormatter.format(Date()),
                level = LogLevel.INFO,
                message = "B860H v5 Flasher siap. Hubungkan STB via kabel USB OTG untuk mendeteksi hardware."
            )
        )
    )
    private val _bootloaderFile = MutableStateFlow<SelectedFirmwareFile?>(null)
    private val _romFile = MutableStateFlow<SelectedFirmwareFile?>(null)
    private val _selectedPartition = MutableStateFlow("Full Image (WorldCup)")
    private val _operationStatus = MutableStateFlow<OperationStatus>(OperationStatus.Idle)
    private val _isInspectingFile = MutableStateFlow(false)

    private val usbController = UsbHardwareController(
        context = application.applicationContext,
        onLog = { level, message -> appendLog(level, message) }
    )

    private val hardwareFlow = combine(
        usbController.linkStatus,
        usbController.attachedDevices,
        usbController.activeDevice,
        usbController.activeFault,
        usbController.phoneDiagnostics
    ) { linkStatus, devices, active, fault, phoneDiag ->
        HardwareSnapshot(linkStatus, devices, active, fault, phoneDiag)
    }

    private val filesAndOperationFlow = combine(
        _bootloaderFile,
        _romFile,
        _selectedPartition,
        _operationStatus,
        _isInspectingFile
    ) { boot, rom, part, op, inspecting ->
        FileOperationSnapshot(boot, rom, part, op, inspecting)
    }

    val uiState: StateFlow<FlasherUiState> = combine(
        hardwareFlow,
        filesAndOperationFlow,
        _logs,
        checklistRepository.checkedChecklistIdsFlow,
        checklistRepository.isDarkThemeFlow
    ) { hw, fo, logs, checkedIds, darkThemePref ->
        FlasherUiState(
            linkStatus = hw.linkStatus,
            attachedDevices = hw.devices,
            activeDevice = hw.activeDevice,
            activeFault = hw.activeFault,
            phoneDiagnostics = hw.phoneDiagnostics,
            bootloaderFile = fo.bootloaderFile,
            romFile = fo.romFile,
            selectedPartition = fo.selectedPartition,
            operationStatus = fo.operationStatus,
            logs = logs,
            checkedChecklistIds = checkedIds,
            isDarkTheme = darkThemePref,
            isInspectingFile = fo.isInspectingFile
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FlasherUiState()
    )

    init {
        usbController.startMonitoring()
    }

    override fun onCleared() {
        super.onCleared()
        usbController.stopMonitoring()
    }

    fun scanHardwareBus() {
        appendLog(LogLevel.INFO, "Memindai bus USB OTG & status hardware HP...")
        usbController.scanHardwareBus()
        val active = usbController.activeDevice.value
        val fault = usbController.activeFault.value
        if (active != null) {
            appendLog(
                LogLevel.SUCCESS,
                "Terdeteksi: ${active.productName} (${active.vidPidHex}) • Mode: ${active.detectedMode.displayName}"
            )
        } else if (fault != null) {
            appendLog(LogLevel.ERROR, "Masalah hardware: ${fault.title}")
        } else {
            appendLog(LogLevel.WARN, "Belum ada perangkat STB terdeteksi di port USB OTG.")
        }
    }

    fun requestUsbPermission() {
        val triggered = usbController.requestUsbPermissionForActiveDevice()
        if (!triggered) {
            appendLog(LogLevel.WARN, "Tidak ada perangkat USB aktif untuk diminta izin.")
        }
    }

    fun selectPartition(partition: String) {
        _selectedPartition.value = partition
        appendLog(LogLevel.INFO, "Target partisi flashing diatur ke: $partition")
    }

    fun onBootloaderFilePicked(uri: Uri) {
        viewModelScope.launch {
            _isInspectingFile.value = true
            appendLog(LogLevel.INFO, "Membaca & menghitung SHA-256 payload UBL...")
            val inspected = usbController.inspectFirmwareFile(uri)
            _isInspectingFile.value = false
            if (inspected != null && inspected.isReadable) {
                _bootloaderFile.value = inspected
                appendLog(
                    LogLevel.SUCCESS,
                    "Payload UBL siap: ${inspected.displayName} (${formatBytes(inspected.sizeBytes)}, SHA256: ${inspected.sha256Short}...)"
                )
            } else {
                appendLog(LogLevel.ERROR, "Gagal membaca file payload bootloader yang dipilih.")
                _operationStatus.value = OperationStatus.Failure(
                    operation = StbOperationType.UNLOCK_BOOTLOADER,
                    title = HardwareFaultCode.INVALID_ROM_IMAGE.title,
                    detail = HardwareFaultCode.INVALID_ROM_IMAGE.cause,
                    faultCode = HardwareFaultCode.INVALID_ROM_IMAGE
                )
            }
        }
    }

    fun onRomFilePicked(uri: Uri) {
        viewModelScope.launch {
            _isInspectingFile.value = true
            appendLog(LogLevel.INFO, "Memeriksa integritas & SHA-256 file ROM B860H v5...")
            val inspected = usbController.inspectFirmwareFile(uri)
            _isInspectingFile.value = false
            if (inspected != null && inspected.isReadable) {
                _romFile.value = inspected
                appendLog(
                    LogLevel.SUCCESS,
                    "ROM siap: ${inspected.displayName} (${formatBytes(inspected.sizeBytes)}, SHA256: ${inspected.sha256Short}...)"
                )
            } else {
                appendLog(LogLevel.ERROR, "Gagal membaca file ROM yang dipilih.")
                _operationStatus.value = OperationStatus.Failure(
                    operation = StbOperationType.FLASH_ROM,
                    title = HardwareFaultCode.INVALID_ROM_IMAGE.title,
                    detail = HardwareFaultCode.INVALID_ROM_IMAGE.cause,
                    faultCode = HardwareFaultCode.INVALID_ROM_IMAGE
                )
            }
        }
    }

    fun runHardwarePing() {
        if (_operationStatus.value is OperationStatus.Running) return
        viewModelScope.launch {
            _operationStatus.value = OperationStatus.Running(
                operation = StbOperationType.HARDWARE_PING,
                stageTitle = "Menguji handshake USB dengan STB B860H v5...",
                progress = 0.45f,
                bytesTransferred = 0L,
                totalBytes = 0L
            )
            appendLog(LogLevel.INFO, "Menjalankan uji handshake & pembacaan chip info STB...")
            val result = usbController.pingHardwareAndReadChipInfo()
            _operationStatus.value = result
            logOperationOutcome(result)
        }
    }

    fun runUnlockBootloader() {
        if (_operationStatus.value is OperationStatus.Running) return
        viewModelScope.launch {
            _operationStatus.value = OperationStatus.Running(
                operation = StbOperationType.UNLOCK_BOOTLOADER,
                stageTitle = "Memulai prosedur Unlock Bootloader (UBL)...",
                progress = 0.08f,
                bytesTransferred = 0L,
                totalBytes = _bootloaderFile.value?.sizeBytes ?: 100L
            )
            appendLog(LogLevel.INFO, "=== MEMULAI UNLOCK BOOTLOADER B860H v5 ===")
            val result = usbController.executeUnlockBootloader(
                bootloaderFile = _bootloaderFile.value
            ) { stage, progress, written, total ->
                _operationStatus.value = OperationStatus.Running(
                    operation = StbOperationType.UNLOCK_BOOTLOADER,
                    stageTitle = stage,
                    progress = progress,
                    bytesTransferred = written,
                    totalBytes = total
                )
            }
            _operationStatus.value = result
            logOperationOutcome(result)
        }
    }

    fun runFlashRom() {
        if (_operationStatus.value is OperationStatus.Running) return
        viewModelScope.launch {
            val rom = _romFile.value
            val target = _selectedPartition.value
            _operationStatus.value = OperationStatus.Running(
                operation = StbOperationType.FLASH_ROM,
                stageTitle = "Mempersiapkan transfer ROM ke $target...",
                progress = 0.05f,
                bytesTransferred = 0L,
                totalBytes = rom?.sizeBytes ?: 0L
            )
            appendLog(LogLevel.INFO, "=== MEMULAI FLASHING ROM ($target) ===")
            val result = usbController.executeFlashRom(
                romFile = rom,
                targetPartition = target
            ) { stage, progress, written, total ->
                _operationStatus.value = OperationStatus.Running(
                    operation = StbOperationType.FLASH_ROM,
                    stageTitle = stage,
                    progress = progress,
                    bytesTransferred = written,
                    totalBytes = total
                )
            }
            _operationStatus.value = result
            logOperationOutcome(result)
        }
    }

    fun runRebootStb() {
        if (_operationStatus.value is OperationStatus.Running) return
        viewModelScope.launch {
            _operationStatus.value = OperationStatus.Running(
                operation = StbOperationType.REBOOT_BOOTLOADER,
                stageTitle = "Mengirim perintah restart ke STB B860H v5...",
                progress = 0.6f,
                bytesTransferred = 0L,
                totalBytes = 0L
            )
            val result = usbController.executeRebootStb()
            _operationStatus.value = result
            logOperationOutcome(result)
        }
    }

    fun dismissOperationStatus() {
        _operationStatus.value = OperationStatus.Idle
    }

    fun clearLogs() {
        _logs.value = listOf(
            TerminalLogEntry(
                id = logCounter++,
                timestamp = timeFormatter.format(Date()),
                level = LogLevel.INFO,
                message = "Log konsol dibersihkan."
            )
        )
    }

    fun toggleChecklistItem(id: String, checked: Boolean) {
        viewModelScope.launch {
            checklistRepository.toggleChecklistItem(id, checked)
        }
    }

    fun resetChecklist() {
        viewModelScope.launch {
            checklistRepository.resetChecklist()
        }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        viewModelScope.launch {
            checklistRepository.setDarkTheme(!currentlyDark)
        }
    }

    private fun logOperationOutcome(result: OperationStatus) {
        when (result) {
            is OperationStatus.Success -> {
                appendLog(LogLevel.SUCCESS, "${result.title}: ${result.detail} (${result.durationMs} ms)")
            }
            is OperationStatus.Failure -> {
                appendLog(LogLevel.ERROR, "${result.title}: ${result.detail}")
            }
            else -> Unit
        }
    }

    private fun appendLog(level: LogLevel, message: String) {
        val entry = TerminalLogEntry(
            id = logCounter++,
            timestamp = timeFormatter.format(Date()),
            level = level,
            message = message
        )
        _logs.value = (_logs.value + entry).takeLast(120)
    }

    private data class HardwareSnapshot(
        val linkStatus: HardwareLinkStatus,
        val devices: List<UsbDeviceSummary>,
        val activeDevice: UsbDeviceSummary?,
        val activeFault: HardwareFaultCode?,
        val phoneDiagnostics: PhoneDiagnostics
    )

    private data class FileOperationSnapshot(
        val bootloaderFile: SelectedFirmwareFile?,
        val romFile: SelectedFirmwareFile?,
        val selectedPartition: String,
        val operationStatus: OperationStatus,
        val isInspectingFile: Boolean
    )
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}
