package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.UsbOff
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.HardwareLinkStatus
import com.example.model.OperationStatus
import com.example.model.UsbDeviceSummary
import com.example.ui.components.HardwareAndOperationIndicatorSection
import com.example.ui.theme.LocalHardwareStatusColors
import com.example.viewmodel.FlasherUiState
import com.example.viewmodel.formatBytes

@Composable
fun DiagnosticsScreen(
    state: FlasherUiState,
    onScanUsb: () -> Unit,
    onRequestPermission: () -> Unit,
    onRunPing: () -> Unit,
    onDismissOperation: () -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalHardwareStatusColors.current
    val isRunning = state.operationStatus is OperationStatus.Running

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("diagnostics_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                HardwareAndOperationIndicatorSection(
                    linkStatus = state.linkStatus,
                    activeFault = state.activeFault,
                    operationStatus = state.operationStatus,
                    onRetryScan = onScanUsb,
                    onRequestPermission = onRequestPermission,
                    onOpenGuide = onOpenGuide,
                    onDismissOperation = onDismissOperation
                )

                // Phone USB Host Capabilities Card
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Diagnosa Hardware HP Android (Host OTG)",
                            style = MaterialTheme.typography.titleMedium
                        )

                        DiagnosticMetricRow(
                            icon = Icons.Rounded.Usb,
                            label = "Dukungan USB Host / OTG",
                            value = if (state.phoneDiagnostics.supportsUsbHost) "Tersedia & Aktif" else "Tidak Didukung",
                            isHealthy = state.phoneDiagnostics.supportsUsbHost
                        )

                        DiagnosticMetricRow(
                            icon = Icons.Rounded.BatteryChargingFull,
                            label = "Kapasitas Daya Baterai HP",
                            value = "${state.phoneDiagnostics.batteryPercent}% " +
                                if (state.phoneDiagnostics.isCharging) "(Sedang Mengisi)" else "(Minimum aman 25%)",
                            isHealthy = state.phoneDiagnostics.isBatterySafe
                        )

                        DiagnosticMetricRow(
                            icon = Icons.Rounded.SdStorage,
                            label = "Ruang Penyimpanan Tersedia",
                            value = formatBytes(state.phoneDiagnostics.freeStorageBytes),
                            isHealthy = state.phoneDiagnostics.freeStorageBytes > 512L * 1024L * 1024L
                        )

                        DiagnosticMetricRow(
                            icon = Icons.Rounded.DeveloperBoard,
                            label = "Sistem Operasi Host",
                            value = state.phoneDiagnostics.androidVersionLabel,
                            isHealthy = true
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onScanUsb,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("diag_scan_usb_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scan Bus USB")
                            }

                            Button(
                                onClick = onRunPing,
                                enabled = !isRunning,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("diag_ping_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Uji Handshake")
                            }
                        }
                    }
                }

                Text(
                    text = "Perangkat USB Terdeteksi (${state.attachedDevices.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        if (state.attachedDevices.isEmpty()) {
            item {
                OutlinedCard(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .testTag("usb_empty_state_card"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.UsbOff,
                            contentDescription = "Tidak ada perangkat USB",
                            tint = statusColors.mutedText,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Bus USB OTG Kosong",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Belum ada STB B860H v5 yang terbaca. Pastikan adapter OTG aktif, kabel tercolok ke Port USB-1 STB, dan STB berada di mode WorldCup/Fastboot.",
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColors.mutedText
                        )
                        FilledTonalButton(onClick = onOpenGuide) {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lihat Panduan Koneksi")
                        }
                    }
                }
            }
        } else {
            items(state.attachedDevices, key = { it.deviceId }) { device ->
                UsbDeviceDetailCard(
                    device = device,
                    onRequestPermission = onRequestPermission,
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            }
        }
    }
}

@Composable
private fun DiagnosticMetricRow(
    icon: ImageVector,
    label: String,
    value: String,
    isHealthy: Boolean
) {
    val statusColors = LocalHardwareStatusColors.current
    val tint = if (isHealthy) statusColors.success else statusColors.fault
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColors.mutedText
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Icon(
                imageVector = if (isHealthy) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = if (isHealthy) "Sehat" else "Bermasalah",
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun UsbDeviceDetailCard(
    device: UsbDeviceSummary,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalHardwareStatusColors.current
    val ready = device.hasPermission && device.hasBulkEndpoints

    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            1.dp,
            if (ready) statusColors.connected.copy(alpha = 0.6f)
            else statusColors.warning.copy(alpha = 0.6f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.productName,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${device.manufacturerName} • ${device.vidPidHex}",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColors.connected
                    )
                }
                Surface(
                    color = if (ready) statusColors.successContainer else statusColors.warningContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = device.detectedMode.protocolLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ready) statusColors.success else statusColors.warning,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Path: ${device.deviceName} • Interfaces: ${device.interfaceCount} • " +
                    "Bulk Endpoints: ${if (device.hasBulkEndpoints) "Siap" else "Tidak Ada"} • " +
                    "Izin USB: ${if (device.hasPermission) "Diizinkan" else "Belum"}",
                style = MaterialTheme.typography.bodySmall,
                color = statusColors.mutedText
            )

            if (!device.hasPermission) {
                FilledTonalButton(onClick = onRequestPermission) {
                    Text("Berikan Izin Akses USB")
                }
            }
        }
    }
}
