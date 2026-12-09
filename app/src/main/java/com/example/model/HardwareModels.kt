package com.example.model

enum class StbConnectionMode(
    val displayName: String,
    val protocolLabel: String,
    val description: String
) {
    NONE(
        displayName = "Tidak Terhubung",
        protocolLabel = "NO LINK",
        description = "Belum ada perangkat STB yang terdeteksi di port USB OTG."
    ),
    AMLOGIC_WORLDCUP(
        displayName = "Amlogic WorldCup / MaskROM",
        protocolLabel = "AML-USB 0x1B8E",
        description = "STB B860H v5 siap menerima bootloader UBL & full ROM image (.img)."
    ),
    FASTBOOT(
        displayName = "Android Fastboot Mode",
        protocolLabel = "FASTBOOT",
        description = "Siap untuk perintah fastboot flashing unlock & flash partisi."
    ),
    ADB(
        displayName = "Android Debug Bridge (ADB)",
        protocolLabel = "ADB-OTG",
        description = "Terkoneksi via ADB, siap reboot ke bootloader / fastboot."
    ),
    USB_TTL_UART(
        displayName = "USB-to-TTL Serial (UART)",
        protocolLabel = "UART 115200",
        description = "Adaptor serial TTL terdeteksi untuk debugging console bootloader."
    ),
    UNKNOWN_USB(
        displayName = "Perangkat USB Tidak Dikenal",
        protocolLabel = "UNKNOWN VID/PID",
        description = "Perangkat USB terdeteksi tetapi bukan mode standar STB B860H v5."
    )
}

enum class HardwareLinkStatus {
    DISCONNECTED,
    PERMISSION_REQUIRED,
    CONNECTED,
    TRANSFERRING,
    HARDWARE_FAULT
}

enum class HardwareFaultCode(
    val title: String,
    val cause: String,
    val recommendation: String
) {
    HOST_OTG_UNSUPPORTED(
        title = "HP Tidak Mendukung USB Host (OTG)",
        cause = "Perangkat Android ini tidak memiliki fitur hardware android.hardware.usb.host.",
        recommendation = "Gunakan HP Android lain yang mendukung USB OTG untuk melakukan UBL dan flashing STB."
    ),
    NO_USB_DEVICE(
        title = "Koneksi STB / Kabel OTG Tidak Terdeteksi",
        cause = "Bus USB OTG kosong. Kabel OTG belum terpasang, port STB salah, atau STB belum masuk mode Burning/Fastboot.",
        recommendation = "Pastikan kabel USB Male-to-Male terpasang di Port USB-1 STB B860H v5 dan aktifkan OTG di Pengaturan HP."
    ),
    PERMISSION_DENIED(
        title = "Izin Akses USB OTG Ditolak",
        cause = "Sistem Android tidak diberi izin untuk mengakses perangkat USB yang terhubung.",
        recommendation = "Tekan 'Minta Izin USB', lalu pilih 'OK / Izinkan' pada dialog sistem Android."
    ),
    UNSUPPORTED_MODE(
        title = "Mode Perangkat USB Tidak Sesuai",
        cause = "Perangkat USB yang terbaca bukan mode Amlogic WorldCup (0x1B8E) maupun Fastboot (0x18D1).",
        recommendation = "Cabut daya STB, tahan tombol Reset atau hubungkan pin MaskROM, lalu colok kembali kabel OTG."
    ),
    ENDPOINT_NOT_FOUND(
        title = "Endpoint Bulk USB Tidak Ditemukan",
        cause = "Interface komunikasi data Bulk IN/OUT gagal diklaim. Kemungkinan kabel hanya mendukung charging atau port longgar.",
        recommendation = "Ganti kabel USB dengan kabel data penuh (4-wire) berkualitas baik dan bersihkan port USB."
    ),
    LOW_BATTERY(
        title = "Baterai HP Terlalu Rendah (< 25%)",
        cause = "Daya baterai HP tidak aman untuk mensuplai sinyal USB OTG selama proses penulisan eMMC.",
        recommendation = "Isi daya HP minimal 50% terlebih dahulu atau gunakan OTG hub dengan power delivery sebelum flashing."
    ),
    IO_TRANSFER_FAILURE(
        title = "Kegagalan Transfer Data Hardware (USB I/O Error)",
        cause = "Koneksi USB terputus mendadak saat transfer paket atau STB tidak merespons handshake.",
        recommendation = "Jangan gerakkan kabel selama proses. Periksa adaptor 12V STB, lepas lalu hubungkan ulang ke mode WorldCup."
    ),
    INVALID_ROM_IMAGE(
        title = "File Firmware / Bootloader Tidak Valid",
        cause = "File tidak dapat dibaca oleh ContentResolver atau format/ukurannya tidak sesuai untuk B860H v5.",
        recommendation = "Pilih file .img / .bin / .zip resmi khusus ZTE B860H v5 (S905X2) yang tidak korup."
    )
}

data class UsbDeviceSummary(
    val deviceId: Int,
    val deviceName: String,
    val vendorId: Int,
    val productId: Int,
    val manufacturerName: String,
    val productName: String,
    val interfaceCount: Int,
    val hasBulkEndpoints: Boolean,
    val hasPermission: Boolean,
    val detectedMode: StbConnectionMode
) {
    val vidPidHex: String
        get() = "0x%04X:0x%04X".format(vendorId, productId)
}

data class PhoneDiagnostics(
    val supportsUsbHost: Boolean = true,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val freeStorageBytes: Long = 0L,
    val androidVersionLabel: String = ""
) {
    val isBatterySafe: Boolean get() = batteryPercent >= 25
    val isBatteryRecommended: Boolean get() = batteryPercent >= 50
}

enum class FirmwareFormat(val label: String) {
    AMLOGIC_BURN_IMG("Amlogic Burn Package (.img)"),
    PARTITION_IMG("Partition Image (.img)"),
    BOOTLOADER_BIN("Bootloader Payload (.bin)"),
    UPDATE_ZIP("Flashable ROM (.zip)"),
    UNKNOWN("Format Tidak Dikenal")
}

data class SelectedFirmwareFile(
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val sha256Short: String,
    val format: FirmwareFormat,
    val isReadable: Boolean
)

enum class StbOperationType(val label: String) {
    HARDWARE_PING("Uji Handshake Hardware"),
    UNLOCK_BOOTLOADER("Unlock Bootloader (UBL)"),
    FLASH_ROM("Flashing ROM B860H v5"),
    REBOOT_BOOTLOADER("Reboot ke Bootloader / STB")
}

sealed interface OperationStatus {
    data object Idle : OperationStatus

    data class Running(
        val operation: StbOperationType,
        val stageTitle: String,
        val progress: Float,
        val bytesTransferred: Long,
        val totalBytes: Long
    ) : OperationStatus

    data class Success(
        val operation: StbOperationType,
        val title: String,
        val detail: String,
        val durationMs: Long,
        val verifiedInfo: String
    ) : OperationStatus

    data class Failure(
        val operation: StbOperationType,
        val title: String,
        val detail: String,
        val faultCode: HardwareFaultCode
    ) : OperationStatus
}

enum class LogLevel {
    INFO,
    SUCCESS,
    WARN,
    ERROR,
    USB_RAW
}

data class TerminalLogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String
)

data class SafetyChecklistItem(
    val id: String,
    val title: String,
    val detail: String,
    val isCritical: Boolean
)

data class GuideStep(
    val stepNumber: Int,
    val title: String,
    val description: String,
    val hardwareTip: String
)

data class TroubleshootingItem(
    val symptom: String,
    val cause: String,
    val solution: String
)
