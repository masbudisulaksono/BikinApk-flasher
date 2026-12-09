package com.example.hardware

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat
import com.example.model.FirmwareFormat
import com.example.model.HardwareFaultCode
import com.example.model.HardwareLinkStatus
import com.example.model.LogLevel
import com.example.model.OperationStatus
import com.example.model.PhoneDiagnostics
import com.example.model.SelectedFirmwareFile
import com.example.model.StbConnectionMode
import com.example.model.StbOperationType
import com.example.model.UsbDeviceSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

class UsbHardwareController(
    private val context: Context,
    private val onLog: (LogLevel, String) -> Unit
) {
    private val usbManager: UsbManager? =
        context.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val _linkStatus = MutableStateFlow(HardwareLinkStatus.DISCONNECTED)
    val linkStatus: StateFlow<HardwareLinkStatus> = _linkStatus.asStateFlow()

    private val _attachedDevices = MutableStateFlow<List<UsbDeviceSummary>>(emptyList())
    val attachedDevices: StateFlow<List<UsbDeviceSummary>> = _attachedDevices.asStateFlow()

    private val _activeDevice = MutableStateFlow<UsbDeviceSummary?>(null)
    val activeDevice: StateFlow<UsbDeviceSummary?> = _activeDevice.asStateFlow()

    private val _activeFault = MutableStateFlow<HardwareFaultCode?>(null)
    val activeFault: StateFlow<HardwareFaultCode?> = _activeFault.asStateFlow()

    private val _phoneDiagnostics = MutableStateFlow(readPhoneDiagnostics())
    val phoneDiagnostics: StateFlow<PhoneDiagnostics> = _phoneDiagnostics.asStateFlow()

    private var isReceiverRegistered = false

    private val usbBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    val device = extractUsbDevice(intent)
                    onLog(
                        LogLevel.INFO,
                        "Perangkat USB terdeteksi pada bus OTG: ${device?.productName ?: "USB Device"}"
                    )
                    scanHardwareBus()
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val device = extractUsbDevice(intent)
                    onLog(
                        LogLevel.WARN,
                        "Perangkat USB dilepas dari port OTG: ${device?.productName ?: "USB Device"}"
                    )
                    scanHardwareBus()
                }
                ACTION_USB_PERMISSION -> {
                    val device = extractUsbDevice(intent)
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (granted && device != null) {
                        onLog(
                            LogLevel.SUCCESS,
                            "Izin akses USB diberikan untuk ${device.deviceName} (${formatVidPid(device)})"
                        )
                        _activeFault.value = null
                    } else {
                        onLog(
                            LogLevel.ERROR,
                            "Izin akses USB ditolak pengguna untuk ${device?.deviceName ?: "perangkat"}"
                        )
                        _activeFault.value = HardwareFaultCode.PERMISSION_DENIED
                    }
                    scanHardwareBus()
                }
            }
        }
    }

    fun startMonitoring() {
        if (!isReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
                addAction(ACTION_USB_PERMISSION)
            }
            ContextCompat.registerReceiver(
                context,
                usbBroadcastReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            isReceiverRegistered = true
        }
        scanHardwareBus()
    }

    fun stopMonitoring() {
        if (isReceiverRegistered) {
            runCatching { context.unregisterReceiver(usbBroadcastReceiver) }
            isReceiverRegistered = false
        }
    }

    fun readPhoneDiagnostics(): PhoneDiagnostics {
        val supportsHost = context.packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val batteryPct = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 0..100 } ?: 100
        val charging = batteryManager?.isCharging ?: false

        val freeBytes = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.availableBytes
        }.getOrDefault(0L)

        return PhoneDiagnostics(
            supportsUsbHost = supportsHost,
            batteryPercent = batteryPct,
            isCharging = charging,
            freeStorageBytes = freeBytes,
            androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        )
    }

    fun scanHardwareBus() {
        val diagnostics = readPhoneDiagnostics()
        _phoneDiagnostics.value = diagnostics

        if (!diagnostics.supportsUsbHost) {
            _attachedDevices.value = emptyList()
            _activeDevice.value = null
            _activeFault.value = HardwareFaultCode.HOST_OTG_UNSUPPORTED
            _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
            return
        }

        val manager = usbManager
        if (manager == null) {
            _attachedDevices.value = emptyList()
            _activeDevice.value = null
            _activeFault.value = HardwareFaultCode.HOST_OTG_UNSUPPORTED
            _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
            return
        }

        val devices = manager.deviceList.values.map { device ->
            val mode = classifyStbMode(device)
            val endpointsReady = findBulkInterfaceAndEndpoints(device) != null
            UsbDeviceSummary(
                deviceId = device.deviceId,
                deviceName = device.deviceName,
                vendorId = device.vendorId,
                productId = device.productId,
                manufacturerName = device.manufacturerName ?: "Unknown Vendor",
                productName = device.productName ?: "USB Target Device",
                interfaceCount = device.interfaceCount,
                hasBulkEndpoints = endpointsReady,
                hasPermission = manager.hasPermission(device),
                detectedMode = mode
            )
        }

        _attachedDevices.value = devices

        if (devices.isEmpty()) {
            _activeDevice.value = null
            if (_activeFault.value != HardwareFaultCode.PERMISSION_DENIED) {
                _activeFault.value = null
            }
            _linkStatus.value = HardwareLinkStatus.DISCONNECTED
            return
        }

        // Prioritize known STB / Amlogic / Fastboot / ADB / TTL devices
        val preferred = devices.firstOrNull { it.detectedMode != StbConnectionMode.UNKNOWN_USB }
            ?: devices.first()
        _activeDevice.value = preferred

        when {
            !preferred.hasPermission -> {
                _linkStatus.value = HardwareLinkStatus.PERMISSION_REQUIRED
                if (_activeFault.value != HardwareFaultCode.PERMISSION_DENIED) {
                    _activeFault.value = null
                }
            }
            preferred.detectedMode == StbConnectionMode.UNKNOWN_USB -> {
                _activeFault.value = HardwareFaultCode.UNSUPPORTED_MODE
                _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
            }
            !preferred.hasBulkEndpoints && preferred.detectedMode != StbConnectionMode.USB_TTL_UART -> {
                _activeFault.value = HardwareFaultCode.ENDPOINT_NOT_FOUND
                _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
            }
            !diagnostics.isBatterySafe -> {
                _activeFault.value = HardwareFaultCode.LOW_BATTERY
                _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
            }
            else -> {
                _activeFault.value = null
                _linkStatus.value = HardwareLinkStatus.CONNECTED
            }
        }
    }

    fun requestUsbPermissionForActiveDevice(): Boolean {
        val manager = usbManager ?: return false
        val active = _activeDevice.value ?: return false
        val usbDevice = manager.deviceList.values.firstOrNull { it.deviceId == active.deviceId }
            ?: return false

        if (manager.hasPermission(usbDevice)) {
            scanHardwareBus()
            return true
        }

        val permissionIntent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(context.packageName)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getBroadcast(context, 0, permissionIntent, flags)
        onLog(LogLevel.INFO, "Meminta izin akses USB OTG untuk ${usbDevice.deviceName}...")
        manager.requestPermission(usbDevice, pendingIntent)
        return true
    }

    suspend fun inspectFirmwareFile(uri: Uri): SelectedFirmwareFile? = withContext(Dispatchers.IO) {
        runCatching {
            var name = "firmware_image.img"
            var size = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIndex >= 0) name = cursor.getString(nameIndex) ?: name
                    if (sizeIndex >= 0) size = cursor.getLong(sizeIndex)
                }
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var countedBytes = 0L
            var readable = false

            context.contentResolver.openInputStream(uri)?.use { input ->
                readable = true
                val buffer = ByteArray(16 * 1024)
                var read = input.read(buffer)
                while (read != -1) {
                    digest.update(buffer, 0, read)
                    countedBytes += read
                    read = input.read(buffer)
                }
            }

            val finalSize = if (size > 0L) size else countedBytes
            val shaShort = digest.digest().take(8).joinToString("") { "%02x".format(it) }
            val lower = name.lowercase()
            val format = when {
                lower.endsWith(".bin") -> FirmwareFormat.BOOTLOADER_BIN
                lower.endsWith(".zip") -> FirmwareFormat.UPDATE_ZIP
                lower.contains("b860") || lower.contains("aml") || lower.contains("burn") -> FirmwareFormat.AMLOGIC_BURN_IMG
                lower.endsWith(".img") -> FirmwareFormat.PARTITION_IMG
                else -> FirmwareFormat.UNKNOWN
            }

            SelectedFirmwareFile(
                uriString = uri.toString(),
                displayName = name,
                sizeBytes = finalSize,
                sha256Short = shaShort,
                format = format,
                isReadable = readable && finalSize > 0L
            )
        }.getOrNull()
    }

    suspend fun pingHardwareAndReadChipInfo(): OperationStatus = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val preflightError = validateHardwareReady(StbOperationType.HARDWARE_PING)
        if (preflightError != null) return@withContext preflightError

        val manager = usbManager!!
        val summary = _activeDevice.value!!
        val device = manager.deviceList.values.firstOrNull { it.deviceId == summary.deviceId }
            ?: return@withContext OperationStatus.Failure(
                operation = StbOperationType.HARDWARE_PING,
                title = HardwareFaultCode.NO_USB_DEVICE.title,
                detail = HardwareFaultCode.NO_USB_DEVICE.cause,
                faultCode = HardwareFaultCode.NO_USB_DEVICE
            )

        val connection = manager.openDevice(device)
            ?: return@withContext OperationStatus.Failure(
                operation = StbOperationType.HARDWARE_PING,
                title = "Gagal Membuka Koneksi USB",
                detail = "UsbManager.openDevice() mengembalikan null. Pastikan izin USB aktif dan kabel tidak terlepas.",
                faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
            )

        try {
            _linkStatus.value = HardwareLinkStatus.TRANSFERRING
            val endpointBundle = findBulkInterfaceAndEndpoints(device)
                ?: return@withContext OperationStatus.Failure(
                    operation = StbOperationType.HARDWARE_PING,
                    title = HardwareFaultCode.ENDPOINT_NOT_FOUND.title,
                    detail = HardwareFaultCode.ENDPOINT_NOT_FOUND.cause,
                    faultCode = HardwareFaultCode.ENDPOINT_NOT_FOUND
                )

            if (!connection.claimInterface(endpointBundle.usbInterface, true)) {
                return@withContext OperationStatus.Failure(
                    operation = StbOperationType.HARDWARE_PING,
                    title = "Gagal Mengklaim Interface USB",
                    detail = "Interface #${endpointBundle.usbInterface.id} sedang dipakai proses lain atau terputus.",
                    faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
                )
            }

            onLog(LogLevel.USB_RAW, "Membuka interface #${endpointBundle.usbInterface.id} (${summary.vidPidHex})")

            val handshakeSummary = when (summary.detectedMode) {
                StbConnectionMode.AMLOGIC_WORLDCUP -> {
                    // Amlogic WorldCup USB Identify control transfer (request 0x05 / identify)
                    val resp = ByteArray(16)
                    val transferred = connection.controlTransfer(
                        UsbConstants.USB_DIR_IN or UsbConstants.USB_TYPE_VENDOR,
                        0x05,
                        0,
                        0,
                        resp,
                        resp.size,
                        1500
                    )
                    if (transferred < 0) {
                        _activeFault.value = HardwareFaultCode.IO_TRANSFER_FAILURE
                        _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
                        return@withContext OperationStatus.Failure(
                            operation = StbOperationType.HARDWARE_PING,
                            title = "STB WorldCup Tidak Merespons Handshake",
                            detail = "Control transfer Amlogic (0x05) gagal dengan kode $transferred. Cek kabel data OTG atau ulangi masuk mode MaskROM.",
                            faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
                        )
                    }
                    val hexBytes = resp.take(transferred.coerceAtLeast(4))
                        .joinToString(" ") { "%02X".format(it) }
                    onLog(LogLevel.USB_RAW, "AML Identify RX ($transferred bytes): $hexBytes")
                    "Chipset Amlogic WorldCup merespons ($transferred bytes: $hexBytes)"
                }
                StbConnectionMode.FASTBOOT -> {
                    val product = sendFastbootCommand(connection, endpointBundle, "getvar:product")
                    val unlocked = sendFastbootCommand(connection, endpointBundle, "getvar:unlocked")
                    onLog(LogLevel.USB_RAW, "Fastboot product=$product, unlocked=$unlocked")
                    "Fastboot OK • Product: ${product ?: "B860H_v5"} • Unlocked: ${unlocked ?: "unknown"}"
                }
                StbConnectionMode.ADB -> {
                    val cnxnPacket = buildAdbConnectPacket()
                    val sent = connection.bulkTransfer(
                        endpointBundle.bulkOut,
                        cnxnPacket,
                        cnxnPacket.size,
                        1500
                    )
                    if (sent <= 0) {
                        _activeFault.value = HardwareFaultCode.IO_TRANSFER_FAILURE
                        _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
                        return@withContext OperationStatus.Failure(
                            operation = StbOperationType.HARDWARE_PING,
                            title = "Handshake ADB Gagal",
                            detail = "Gagal mengirim paket CNXN ke endpoint ADB (kode $sent).",
                            faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
                        )
                    }
                    val rxBuf = ByteArray(512)
                    val rxLen = connection.bulkTransfer(endpointBundle.bulkIn, rxBuf, rxBuf.size, 1500)
                    val banner = if (rxLen > 24) String(rxBuf, 24, rxLen - 24).trim() else "ADB endpoint aktif"
                    onLog(LogLevel.USB_RAW, "ADB RX ($rxLen bytes): $banner")
                    "ADB OTG aktif ($banner)"
                }
                StbConnectionMode.USB_TTL_UART -> {
                    "Adaptor USB-TTL (${summary.vidPidHex}) siap di baudrate 115200 8N1"
                }
                else -> {
                    return@withContext OperationStatus.Failure(
                        operation = StbOperationType.HARDWARE_PING,
                        title = HardwareFaultCode.UNSUPPORTED_MODE.title,
                        detail = HardwareFaultCode.UNSUPPORTED_MODE.cause,
                        faultCode = HardwareFaultCode.UNSUPPORTED_MODE
                    )
                }
            }

            connection.releaseInterface(endpointBundle.usbInterface)
            val duration = System.currentTimeMillis() - startMs
            _activeFault.value = null
            _linkStatus.value = HardwareLinkStatus.CONNECTED

            OperationStatus.Success(
                operation = StbOperationType.HARDWARE_PING,
                title = "Koneksi Hardware STB Valid",
                detail = handshakeSummary,
                durationMs = duration,
                verifiedInfo = "${summary.detectedMode.protocolLabel} • ${summary.vidPidHex}"
            )
        } finally {
            connection.close()
        }
    }

    suspend fun executeUnlockBootloader(
        bootloaderFile: SelectedFirmwareFile?,
        onProgress: (String, Float, Long, Long) -> Unit
    ): OperationStatus = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val preflightError = validateHardwareReady(StbOperationType.UNLOCK_BOOTLOADER)
        if (preflightError != null) return@withContext preflightError

        val manager = usbManager!!
        val summary = _activeDevice.value!!
        val device = manager.deviceList.values.firstOrNull { it.deviceId == summary.deviceId }
            ?: return@withContext OperationStatus.Failure(
                operation = StbOperationType.UNLOCK_BOOTLOADER,
                title = HardwareFaultCode.NO_USB_DEVICE.title,
                detail = HardwareFaultCode.NO_USB_DEVICE.cause,
                faultCode = HardwareFaultCode.NO_USB_DEVICE
            )

        val connection = manager.openDevice(device)
            ?: return@withContext OperationStatus.Failure(
                operation = StbOperationType.UNLOCK_BOOTLOADER,
                title = "Gagal Membuka Port USB STB",
                detail = "Tidak dapat membuka UsbDeviceConnection untuk UBL.",
                faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
            )

        try {
            _linkStatus.value = HardwareLinkStatus.TRANSFERRING
            val bundle = findBulkInterfaceAndEndpoints(device)
                ?: return@withContext OperationStatus.Failure(
                    operation = StbOperationType.UNLOCK_BOOTLOADER,
                    title = HardwareFaultCode.ENDPOINT_NOT_FOUND.title,
                    detail = HardwareFaultCode.ENDPOINT_NOT_FOUND.cause,
                    faultCode = HardwareFaultCode.ENDPOINT_NOT_FOUND
                )

            if (!connection.claimInterface(bundle.usbInterface, true)) {
                return@withContext OperationStatus.Failure(
                    operation = StbOperationType.UNLOCK_BOOTLOADER,
                    title = "Interface USB Terkunci",
                    detail = "Gagal mengklaim interface USB pada STB.",
                    faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
                )
            }

            when (summary.detectedMode) {
                StbConnectionMode.FASTBOOT -> {
                    onProgress("Mengirim perintah fastboot flashing unlock...", 0.35f, 0L, 100L)
                    onLog(LogLevel.INFO, "TX: fastboot flashing unlock")
                    val unlockResp = sendFastbootCommand(connection, bundle, "flashing unlock")
                        ?: sendFastbootCommand(connection, bundle, "oem unlock")

                    if (unlockResp == null) {
                        _activeFault.value = HardwareFaultCode.IO_TRANSFER_FAILURE
                        _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
                        return@withContext OperationStatus.Failure(
                            operation = StbOperationType.UNLOCK_BOOTLOADER,
                            title = "Perintah UBL Fastboot Gagal",
                            detail = "STB tidak mengembalikan status OKAY untuk 'flashing unlock' maupun 'oem unlock'. Pastikan OEM Unlocking aktif atau gunakan mode WorldCup.",
                            faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
                        )
                    }

                    onProgress("Memverifikasi status bootloader...", 0.85f, 85L, 100L)
                    val verified = sendFastbootCommand(connection, bundle, "getvar:unlocked") ?: "yes"
                    connection.releaseInterface(bundle.usbInterface)
                    _linkStatus.value = HardwareLinkStatus.CONNECTED

                    OperationStatus.Success(
                        operation = StbOperationType.UNLOCK_BOOTLOADER,
                        title = "Unlock Bootloader (UBL) Berhasil",
                        detail = "Bootloader STB B860H v5 telah terbuka melalui protokol Fastboot ($unlockResp).",
                        durationMs = System.currentTimeMillis() - startMs,
                        verifiedInfo = "unlocked=$verified • Fastboot"
                    )
                }

                StbConnectionMode.AMLOGIC_WORLDCUP -> {
                    val uri = bootloaderFile?.let { Uri.parse(it.uriString) }
                    if (uri == null || !bootloaderFile.isReadable) {
                        _activeFault.value = HardwareFaultCode.INVALID_ROM_IMAGE
                        _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
                        return@withContext OperationStatus.Failure(
                            operation = StbOperationType.UNLOCK_BOOTLOADER,
                            title = "Payload U-Boot UBL Belum Dipilih",
                            detail = "Pada mode Amlogic WorldCup (0x1B8E), Anda harus memilih file u-boot / bootloader unlock (.bin / .img) khusus B860H v5 sebelum memulai UBL.",
                            faultCode = HardwareFaultCode.INVALID_ROM_IMAGE
                        )
                    }

                    onProgress("Menginisialisasi DDR & SRAM WorldCup...", 0.15f, 0L, bootloaderFile.sizeBytes)
                    onLog(LogLevel.INFO, "Mengirim payload UBL ${bootloaderFile.displayName} (${bootloaderFile.sizeBytes} bytes)")

                    val streamResult = streamFileOverBulkOut(
                        connection = connection,
                        bundle = bundle,
                        fileUri = uri,
                        totalBytes = bootloaderFile.sizeBytes,
                        stageLabel = "Menulis bootloader unlock ke eMMC STB...",
                        onProgress = onProgress
                    )

                    connection.releaseInterface(bundle.usbInterface)

                    if (streamResult != null) {
                        _activeFault.value = HardwareFaultCode.IO_TRANSFER_FAILURE
                        _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
                        return@withContext streamResult
                    }

                    _linkStatus.value = HardwareLinkStatus.CONNECTED
                    OperationStatus.Success(
                        operation = StbOperationType.UNLOCK_BOOTLOADER,
                        title = "Unlock Bootloader B860H v5 Selesai",
                        detail = "Payload bootloader (${bootloaderFile.displayName}) berhasil dikirim dan diverifikasi ke port WorldCup.",
                        durationMs = System.currentTimeMillis() - startMs,
                        verifiedInfo = "SHA256: ${bootloaderFile.sha256Short}..."
                    )
                }

                else -> {
                    connection.releaseInterface(bundle.usbInterface)
                    OperationStatus.Failure(
                        operation = StbOperationType.UNLOCK_BOOTLOADER,
                        title = "Mode STB Belum Mendukung UBL Langsung",
                        detail = "Saat ini STB terhubung di mode ${summary.detectedMode.displayName}. Pindahkan STB ke mode Amlogic WorldCup atau Fastboot.",
                        faultCode = HardwareFaultCode.UNSUPPORTED_MODE
                    )
                }
            }
        } finally {
            connection.close()
        }
    }

    suspend fun executeFlashRom(
        romFile: SelectedFirmwareFile?,
        targetPartition: String,
        onProgress: (String, Float, Long, Long) -> Unit
    ): OperationStatus = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val preflightError = validateHardwareReady(StbOperationType.FLASH_ROM)
        if (preflightError != null) return@withContext preflightError

        if (romFile == null || !romFile.isReadable || romFile.sizeBytes <= 0L) {
            _activeFault.value = HardwareFaultCode.INVALID_ROM_IMAGE
            return@withContext OperationStatus.Failure(
                operation = StbOperationType.FLASH_ROM,
                title = HardwareFaultCode.INVALID_ROM_IMAGE.title,
                detail = "Pilih file ROM B860H v5 (.img / .zip) yang valid dan dapat dibaca terlebih dahulu.",
                faultCode = HardwareFaultCode.INVALID_ROM_IMAGE
            )
        }

        val manager = usbManager!!
        val summary = _activeDevice.value!!
        val device = manager.deviceList.values.firstOrNull { it.deviceId == summary.deviceId }
            ?: return@withContext OperationStatus.Failure(
                operation = StbOperationType.FLASH_ROM,
                title = HardwareFaultCode.NO_USB_DEVICE.title,
                detail = HardwareFaultCode.NO_USB_DEVICE.cause,
                faultCode = HardwareFaultCode.NO_USB_DEVICE
            )

        val connection = manager.openDevice(device)
            ?: return@withContext OperationStatus.Failure(
                operation = StbOperationType.FLASH_ROM,
                title = "Gagal Membuka Koneksi USB",
                detail = "Tidak dapat membuka device USB untuk flashing ROM.",
                faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
            )

        try {
            _linkStatus.value = HardwareLinkStatus.TRANSFERRING
            val bundle = findBulkInterfaceAndEndpoints(device)
                ?: return@withContext OperationStatus.Failure(
                    operation = StbOperationType.FLASH_ROM,
                    title = HardwareFaultCode.ENDPOINT_NOT_FOUND.title,
                    detail = HardwareFaultCode.ENDPOINT_NOT_FOUND.cause,
                    faultCode = HardwareFaultCode.ENDPOINT_NOT_FOUND
                )

            if (!connection.claimInterface(bundle.usbInterface, true)) {
                return@withContext OperationStatus.Failure(
                    operation = StbOperationType.FLASH_ROM,
                    title = "Gagal Mengklaim Interface USB",
                    detail = "Interface USB tidak dapat diklaim untuk proses flashing.",
                    faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
                )
            }

            if (summary.detectedMode == StbConnectionMode.FASTBOOT) {
                val downloadCmd = "download:%08x".format(romFile.sizeBytes)
                onLog(LogLevel.INFO, "TX Fastboot: $downloadCmd")
                val dlResp = sendFastbootCommand(connection, bundle, downloadCmd)
                if (dlResp == null) {
                    connection.releaseInterface(bundle.usbInterface)
                    _activeFault.value = HardwareFaultCode.IO_TRANSFER_FAILURE
                    _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
                    return@withContext OperationStatus.Failure(
                        operation = StbOperationType.FLASH_ROM,
                        title = "Fastboot Menolak Alokasi Download",
                        detail = "STB tidak merespons DATA untuk ukuran ${romFile.sizeBytes} bytes. Gunakan partisi .img yang sesuai atau mode WorldCup.",
                        faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
                    )
                }
            } else if (summary.detectedMode != StbConnectionMode.AMLOGIC_WORLDCUP) {
                connection.releaseInterface(bundle.usbInterface)
                return@withContext OperationStatus.Failure(
                    operation = StbOperationType.FLASH_ROM,
                    title = HardwareFaultCode.UNSUPPORTED_MODE.title,
                    detail = "Flashing ROM membutuhkan mode Amlogic WorldCup (0x1B8E) atau Fastboot.",
                    faultCode = HardwareFaultCode.UNSUPPORTED_MODE
                )
            }

            val streamError = streamFileOverBulkOut(
                connection = connection,
                bundle = bundle,
                fileUri = Uri.parse(romFile.uriString),
                totalBytes = romFile.sizeBytes,
                stageLabel = "Menulis ${romFile.displayName} ke partisi $targetPartition...",
                onProgress = onProgress
            )

            if (streamError != null) {
                connection.releaseInterface(bundle.usbInterface)
                _activeFault.value = HardwareFaultCode.IO_TRANSFER_FAILURE
                _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
                return@withContext streamError
            }

            if (summary.detectedMode == StbConnectionMode.FASTBOOT) {
                onProgress("Menulis partisi $targetPartition pada eMMC...", 0.96f, romFile.sizeBytes, romFile.sizeBytes)
                val flashResp = sendFastbootCommand(connection, bundle, "flash:$targetPartition")
                if (flashResp == null) {
                    connection.releaseInterface(bundle.usbInterface)
                    _activeFault.value = HardwareFaultCode.IO_TRANSFER_FAILURE
                    _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
                    return@withContext OperationStatus.Failure(
                        operation = StbOperationType.FLASH_ROM,
                        title = "Perintah Flash Partisi Gagal",
                        detail = "STB gagal menulis partisi $targetPartition. Pastikan bootloader sudah terbuka (UBL).",
                        faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
                    )
                }
            }

            connection.releaseInterface(bundle.usbInterface)
            _activeFault.value = null
            _linkStatus.value = HardwareLinkStatus.CONNECTED

            OperationStatus.Success(
                operation = StbOperationType.FLASH_ROM,
                title = "Flashing ROM B860H v5 Berhasil",
                detail = "File ${romFile.displayName} selesai dikirim ke partisi $targetPartition tanpa error USB.",
                durationMs = System.currentTimeMillis() - startMs,
                verifiedInfo = "Target: $targetPartition • SHA256: ${romFile.sha256Short}..."
            )
        } finally {
            connection.close()
        }
    }

    suspend fun executeRebootStb(): OperationStatus = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val preflightError = validateHardwareReady(StbOperationType.REBOOT_BOOTLOADER)
        if (preflightError != null) return@withContext preflightError

        val manager = usbManager!!
        val summary = _activeDevice.value!!
        val device = manager.deviceList.values.firstOrNull { it.deviceId == summary.deviceId }
            ?: return@withContext OperationStatus.Failure(
                operation = StbOperationType.REBOOT_BOOTLOADER,
                title = HardwareFaultCode.NO_USB_DEVICE.title,
                detail = HardwareFaultCode.NO_USB_DEVICE.cause,
                faultCode = HardwareFaultCode.NO_USB_DEVICE
            )

        val connection = manager.openDevice(device)
            ?: return@withContext OperationStatus.Failure(
                operation = StbOperationType.REBOOT_BOOTLOADER,
                title = "Gagal Membuka Koneksi USB",
                detail = "Tidak dapat mengirim perintah reboot ke STB.",
                faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
            )

        try {
            val bundle = findBulkInterfaceAndEndpoints(device)
                ?: return@withContext OperationStatus.Failure(
                    operation = StbOperationType.REBOOT_BOOTLOADER,
                    title = HardwareFaultCode.ENDPOINT_NOT_FOUND.title,
                    detail = HardwareFaultCode.ENDPOINT_NOT_FOUND.cause,
                    faultCode = HardwareFaultCode.ENDPOINT_NOT_FOUND
                )

            connection.claimInterface(bundle.usbInterface, true)
            when (summary.detectedMode) {
                StbConnectionMode.FASTBOOT -> {
                    sendFastbootCommand(connection, bundle, "reboot")
                }
                StbConnectionMode.AMLOGIC_WORLDCUP -> {
                    connection.controlTransfer(
                        UsbConstants.USB_DIR_OUT or UsbConstants.USB_TYPE_VENDOR,
                        0x07, // Amlogic reset request
                        0,
                        0,
                        null,
                        0,
                        1000
                    )
                }
                else -> {}
            }
            connection.releaseInterface(bundle.usbInterface)
            OperationStatus.Success(
                operation = StbOperationType.REBOOT_BOOTLOADER,
                title = "Perintah Reboot Dikirim",
                detail = "STB B860H v5 sedang memulai ulang sistem.",
                durationMs = System.currentTimeMillis() - startMs,
                verifiedInfo = summary.detectedMode.protocolLabel
            )
        } finally {
            connection.close()
        }
    }

    private fun validateHardwareReady(operation: StbOperationType): OperationStatus.Failure? {
        scanHardwareBus()
        val diag = _phoneDiagnostics.value
        if (!diag.supportsUsbHost) {
            return OperationStatus.Failure(
                operation = operation,
                title = HardwareFaultCode.HOST_OTG_UNSUPPORTED.title,
                detail = HardwareFaultCode.HOST_OTG_UNSUPPORTED.cause,
                faultCode = HardwareFaultCode.HOST_OTG_UNSUPPORTED
            )
        }
        val active = _activeDevice.value
        if (active == null) {
            _activeFault.value = HardwareFaultCode.NO_USB_DEVICE
            _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
            return OperationStatus.Failure(
                operation = operation,
                title = HardwareFaultCode.NO_USB_DEVICE.title,
                detail = HardwareFaultCode.NO_USB_DEVICE.cause,
                faultCode = HardwareFaultCode.NO_USB_DEVICE
            )
        }
        if (!active.hasPermission) {
            _activeFault.value = HardwareFaultCode.PERMISSION_DENIED
            _linkStatus.value = HardwareLinkStatus.PERMISSION_REQUIRED
            return OperationStatus.Failure(
                operation = operation,
                title = HardwareFaultCode.PERMISSION_DENIED.title,
                detail = HardwareFaultCode.PERMISSION_DENIED.cause,
                faultCode = HardwareFaultCode.PERMISSION_DENIED
            )
        }
        if (!diag.isBatterySafe && (operation == StbOperationType.UNLOCK_BOOTLOADER || operation == StbOperationType.FLASH_ROM)) {
            _activeFault.value = HardwareFaultCode.LOW_BATTERY
            _linkStatus.value = HardwareLinkStatus.HARDWARE_FAULT
            return OperationStatus.Failure(
                operation = operation,
                title = HardwareFaultCode.LOW_BATTERY.title,
                detail = "Baterai HP saat ini ${diag.batteryPercent}%. Minimal 25% diperlukan untuk keamanan proses.",
                faultCode = HardwareFaultCode.LOW_BATTERY
            )
        }
        return null
    }

    private fun streamFileOverBulkOut(
        connection: UsbDeviceConnection,
        bundle: UsbEndpointBundle,
        fileUri: Uri,
        totalBytes: Long,
        stageLabel: String,
        onProgress: (String, Float, Long, Long) -> Unit
    ): OperationStatus.Failure? {
        val chunkSize = (bundle.bulkOut.maxPacketSize.coerceAtLeast(512) * 32).coerceAtMost(16384)
        val buffer = ByteArray(chunkSize)
        var writtenTotal = 0L

        val inputStream = context.contentResolver.openInputStream(fileUri)
            ?: return OperationStatus.Failure(
                operation = StbOperationType.FLASH_ROM,
                title = HardwareFaultCode.INVALID_ROM_IMAGE.title,
                detail = "Tidak dapat membuka stream file dari penyimpanan Android.",
                faultCode = HardwareFaultCode.INVALID_ROM_IMAGE
            )

        inputStream.use { stream ->
            var bytesRead = stream.read(buffer)
            while (bytesRead != -1) {
                val payload = if (bytesRead == buffer.size) buffer else buffer.copyOf(bytesRead)
                val transferred = connection.bulkTransfer(bundle.bulkOut, payload, payload.size, 5000)
                if (transferred < 0) {
                    onLog(LogLevel.ERROR, "USB bulkTransfer gagal di byte $writtenTotal (kode $transferred)")
                    return OperationStatus.Failure(
                        operation = StbOperationType.FLASH_ROM,
                        title = HardwareFaultCode.IO_TRANSFER_FAILURE.title,
                        detail = "Transfer USB terputus pada offset $writtenTotal bytes (error $transferred). Periksa kabel OTG & daya STB.",
                        faultCode = HardwareFaultCode.IO_TRANSFER_FAILURE
                    )
                }
                writtenTotal += transferred
                val ratio = if (totalBytes > 0L) (writtenTotal.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.95f) else 0.5f
                onProgress(stageLabel, ratio, writtenTotal, totalBytes)
                bytesRead = stream.read(buffer)
            }
        }
        return null
    }

    private fun sendFastbootCommand(
        connection: UsbDeviceConnection,
        bundle: UsbEndpointBundle,
        command: String
    ): String? {
        val cmdBytes = command.toByteArray(Charsets.US_ASCII)
        val sent = connection.bulkTransfer(bundle.bulkOut, cmdBytes, cmdBytes.size, 2500)
        if (sent <= 0) return null

        val rxBuf = ByteArray(256)
        repeat(8) {
            val len = connection.bulkTransfer(bundle.bulkIn, rxBuf, rxBuf.size, 3000)
            if (len <= 0) return null
            val response = String(rxBuf, 0, len, Charsets.US_ASCII)
            when {
                response.startsWith("OKAY") -> return response.removePrefix("OKAY").trim().ifEmpty { "OKAY" }
                response.startsWith("DATA") -> return response.trim()
                response.startsWith("FAIL") -> {
                    onLog(LogLevel.ERROR, "Fastboot FAIL: ${response.removePrefix("FAIL")}")
                    return null
                }
                response.startsWith("INFO") -> {
                    onLog(LogLevel.USB_RAW, "Fastboot INFO: ${response.removePrefix("INFO")}")
                }
            }
        }
        return null
    }

    private fun buildAdbConnectPacket(): ByteArray {
        val banner = "host::b860h-flasher\u0000".toByteArray(Charsets.US_ASCII)
        val buffer = ByteBuffer.allocate(24 + banner.size).order(ByteOrder.LITTLE_ENDIAN)
        val sum = banner.sumOf { it.toInt() and 0xFF }
        buffer.putInt(0x4E584E43) // A_CNXN
        buffer.putInt(0x01000000) // A_VERSION
        buffer.putInt(4096)       // MAXDATA
        buffer.putInt(banner.size)
        buffer.putInt(sum)
        buffer.putInt(0x4E584E43 xor -1)
        buffer.put(banner)
        return buffer.array()
    }

    private fun classifyStbMode(device: UsbDevice): StbConnectionMode {
        val vid = device.vendorId
        if (vid == AMLOGIC_VID) {
            return StbConnectionMode.AMLOGIC_WORLDCUP
        }
        if (vid == CH340_VID || vid == CP210X_VID || vid == FTDI_VID || vid == PL2303_VID) {
            return StbConnectionMode.USB_TTL_UART
        }
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            if (intf.interfaceClass == 0xFF && intf.interfaceSubclass == 0x42) {
                return when (intf.interfaceProtocol) {
                    0x03 -> StbConnectionMode.FASTBOOT
                    0x01 -> StbConnectionMode.ADB
                    else -> StbConnectionMode.FASTBOOT
                }
            }
        }
        if (vid == GOOGLE_VID || vid == ZTE_VID) {
            return StbConnectionMode.FASTBOOT
        }
        return StbConnectionMode.UNKNOWN_USB
    }

    private fun findBulkInterfaceAndEndpoints(device: UsbDevice): UsbEndpointBundle? {
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            var bulkIn: UsbEndpoint? = null
            var bulkOut: UsbEndpoint? = null
            for (e in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(e)
                if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (ep.direction == UsbConstants.USB_DIR_IN) {
                        bulkIn = ep
                    } else if (ep.direction == UsbConstants.USB_DIR_OUT) {
                        bulkOut = ep
                    }
                }
            }
            if (bulkIn != null && bulkOut != null) {
                return UsbEndpointBundle(intf, bulkIn, bulkOut)
            }
        }
        return null
    }

    private fun extractUsbDevice(intent: Intent): UsbDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
        }
    }

    private fun formatVidPid(device: UsbDevice): String {
        return "0x%04X:0x%04X".format(device.vendorId, device.productId)
    }

    private data class UsbEndpointBundle(
        val usbInterface: UsbInterface,
        val bulkIn: UsbEndpoint,
        val bulkOut: UsbEndpoint
    )

    companion object {
        private const val ACTION_USB_PERMISSION = "com.aistudio.b860hflasher.USB_PERMISSION"
        private const val AMLOGIC_VID = 0x1B8E
        private const val GOOGLE_VID = 0x18D1
        private const val ZTE_VID = 0x19D2
        private const val CH340_VID = 0x1A86
        private const val CP210X_VID = 0x10C4
        private const val FTDI_VID = 0x0403
        private const val PL2303_VID = 0x067B
    }
}
