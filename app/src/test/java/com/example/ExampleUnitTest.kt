package com.example

import com.example.data.SafetyChecklistRepository
import com.example.model.HardwareFaultCode
import com.example.model.PhoneDiagnostics
import com.example.model.StbConnectionMode
import com.example.model.UsbDeviceSummary
import com.example.viewmodel.formatBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun formatBytes_formatsUnitsAccurately() {
        assertEquals("0 B", formatBytes(0L))
        assertEquals("512 B", formatBytes(512L))
        assertEquals("10 KB", formatBytes(10L * 1024L))
        assertEquals("2.5 MB", formatBytes((2.5 * 1024.0 * 1024.0).toLong()))
        assertEquals("1.50 GB", formatBytes((1.5 * 1024.0 * 1024.0 * 1024.0).toLong()))
    }

    @Test
    fun usbDeviceSummary_formatsHexVidPidCorrectly() {
        val summary = UsbDeviceSummary(
            deviceId = 1,
            deviceName = "/dev/bus/usb/001/002",
            vendorId = 0x1B8E,
            productId = 0xC003,
            manufacturerName = "Amlogic",
            productName = "GX-CHIP WorldCup",
            interfaceCount = 1,
            hasBulkEndpoints = true,
            hasPermission = true,
            detectedMode = StbConnectionMode.AMLOGIC_WORLDCUP
        )
        assertEquals("0x1B8E:0xC003", summary.vidPidHex)
    }

    @Test
    fun phoneDiagnostics_enforcesBatteryThresholds() {
        val low = PhoneDiagnostics(supportsUsbHost = true, batteryPercent = 20)
        assertFalse(low.isBatterySafe)
        assertFalse(low.isBatteryRecommended)

        val moderate = PhoneDiagnostics(supportsUsbHost = true, batteryPercent = 35)
        assertTrue(moderate.isBatterySafe)
        assertFalse(moderate.isBatteryRecommended)

        val optimal = PhoneDiagnostics(supportsUsbHost = true, batteryPercent = 80)
        assertTrue(optimal.isBatterySafe)
        assertTrue(optimal.isBatteryRecommended)
    }

    @Test
    fun safetyChecklistAndGuide_arePopulatedWithCriticalChecks() {
        assertTrue(SafetyChecklistRepository.connectionGuideSteps.size >= 5)
        assertTrue(SafetyChecklistRepository.defaultSafetyChecklist.any { it.isCritical })
        assertTrue(SafetyChecklistRepository.troubleshootingItems.isNotEmpty())
        assertTrue(HardwareFaultCode.entries.all { it.title.isNotBlank() && it.recommendation.isNotBlank() })
    }
}
