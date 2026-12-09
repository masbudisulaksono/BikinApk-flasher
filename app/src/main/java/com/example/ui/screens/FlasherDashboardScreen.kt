package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.HardwareLinkStatus
import com.example.model.OperationStatus
import com.example.model.SelectedFirmwareFile
import com.example.model.StbOperationType
import com.example.ui.components.HardwareAndOperationIndicatorSection
import com.example.ui.components.HardwareTopologyCard
import com.example.ui.components.TerminalLogPanel
import com.example.ui.theme.LocalHardwareStatusColors
import com.example.viewmodel.FlasherUiState
import com.example.viewmodel.formatBytes

private val PARTITION_TARGETS = listOf(
    "Full Image (WorldCup)",
    "boot",
    "system",
    "vendor",
    "dtbo",
    "recovery"
)

@Composable
fun FlasherDashboardScreen(
    state: FlasherUiState,
    onScanUsb: () -> Unit,
    onRequestUsbPermission: () -> Unit,
    onBootloaderFilePicked: (Uri) -> Unit,
    onRomFilePicked: (Uri) -> Unit,
    onSelectPartition: (String) -> Unit,
    onRunPing: () -> Unit,
    onRunUbl: () -> Unit,
    onRunFlashRom: () -> Unit,
    onRunReboot: () -> Unit,
    onDismissOperation: () -> Unit,
    onClearLogs: () -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalHardwareStatusColors.current
    var showUblConfirmDialog by remember { mutableStateOf(false) }
    var showFlashConfirmDialog by remember { mutableStateOf(false) }

    val bootloaderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let(onBootloaderFilePicked)
    }

    val romPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let(onRomFilePicked)
    }

    val isRunning = state.operationStatus is OperationStatus.Running
    val isSuccess = state.operationStatus is OperationStatus.Success

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("flasher_dashboard_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                HardwareTopologyCard(
                    linkStatus = state.linkStatus,
                    activeDevice = state.activeDevice,
                    phoneDiagnostics = state.phoneDiagnostics,
                    isSuccessActive = isSuccess,
                    onScanClick = onScanUsb,
                    onRequestPermissionClick = onRequestUsbPermission
                )

                HardwareAndOperationIndicatorSection(
                    linkStatus = state.linkStatus,
                    activeFault = state.activeFault,
                    operationStatus = state.operationStatus,
                    onRetryScan = onScanUsb,
                    onRequestPermission = onRequestUsbPermission,
                    onOpenGuide = onOpenGuide,
                    onDismissOperation = onDismissOperation
                )

                // Quick Pre-Flight Readiness Strip
                PreFlightStrip(
                    state = state,
                    onOpenGuide = onOpenGuide
                )

                if (state.isInspectingFile) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                // UBL Card
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ubl_action_card"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = "Unlock Bootloader",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "1. Unlock Bootloader (UBL) B860H v5",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Buka kunci bootloader Amlogic S905X2 via WorldCup / Fastboot.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = statusColors.mutedText
                                )
                            }
                        }

                        SelectedFileBox(
                            label = "Payload U-Boot / UBL (.bin / .img — Wajib untuk mode WorldCup)",
                            file = state.bootloaderFile,
                            emptyHint = "Opsional untuk Fastboot, wajib untuk Amlogic WorldCup",
                            onPickClick = {
                                bootloaderPickerLauncher.launch(arrayOf("*/*"))
                            },
                            buttonTag = "pick_bootloader_button"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onRunPing,
                                enabled = !isRunning,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ping_hardware_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Uji Handshake", maxLines = 1)
                            }

                            Button(
                                onClick = { showUblConfirmDialog = true },
                                enabled = !isRunning,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("unlock_bootloader_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Mulai UBL", maxLines = 1)
                            }
                        }
                    }
                }

                // Flashing ROM Card
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flash_rom_card"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdateAlt,
                                contentDescription = "Flashing ROM",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "2. Flashing ROM STB B860H v5",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Pilih firmware custom / stock Android TV khusus B860H v5 (.img / .zip).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = statusColors.mutedText
                                )
                            }
                        }

                        SelectedFileBox(
                            label = "File ROM Firmware B860H v5 (.img / .zip)",
                            file = state.romFile,
                            emptyHint = "Belum ada file ROM dipilih",
                            onPickClick = {
                                romPickerLauncher.launch(arrayOf("*/*"))
                            },
                            buttonTag = "pick_rom_button"
                        )

                        Text(
                            text = "Target Partisi / Mode Penulisan:",
                            style = MaterialTheme.typography.titleSmall
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PARTITION_TARGETS.forEach { target ->
                                FilterChip(
                                    selected = state.selectedPartition == target,
                                    onClick = { onSelectPartition(target) },
                                    label = {
                                        Text(
                                            text = target,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onRunReboot,
                                enabled = !isRunning && state.linkStatus == HardwareLinkStatus.CONNECTED,
                                modifier = Modifier.testTag("reboot_stb_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Reboot STB",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reboot")
                            }

                            Button(
                                onClick = { showFlashConfirmDialog = true },
                                enabled = !isRunning,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("flash_rom_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdateAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Flash ROM Sekarang", maxLines = 1)
                            }
                        }
                    }
                }

                TerminalLogPanel(
                    logs = state.logs,
                    onClearLogs = onClearLogs
                )
            }
        }
    }

    if (showUblConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showUblConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = "Peringatan UBL",
                    tint = statusColors.warning
                )
            },
            title = { Text("Konfirmasi Unlock Bootloader (UBL)") },
            text = {
                Text(
                    "Pastikan unit STB Anda adalah ZTE B860H v5 (Amlogic S905X2), kabel OTG terpasang rapat di Port USB-1, dan tidak melepas kabel/adaptor saat proses berlangsung. Lanjutkan UBL?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUblConfirmDialog = false
                        onRunUbl()
                    },
                    modifier = Modifier.testTag("confirm_ubl_dialog_button")
                ) {
                    Text("Jalankan UBL")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUblConfirmDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showFlashConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showFlashConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = "Konfirmasi Flash ROM",
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Konfirmasi Flashing ROM") },
            text = {
                val romName = state.romFile?.displayName ?: "(Belum dipilih)"
                Text(
                    "File: $romName\nTarget: ${state.selectedPartition}\n\nJangan sentuh kabel OTG atau mematikan adaptor 12V STB selama proses penulisan eMMC. Mulai flashing?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFlashConfirmDialog = false
                        onRunFlashRom()
                    },
                    modifier = Modifier.testTag("confirm_flash_dialog_button")
                ) {
                    Text("Mulai Flash")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFlashConfirmDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun PreFlightStrip(
    state: FlasherUiState,
    onOpenGuide: () -> Unit
) {
    val statusColors = LocalHardwareStatusColors.current
    val checklistCount = "${state.checkedChecklistIds.size}/${state.checklistItems.size}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = onOpenGuide,
            shape = MaterialTheme.shapes.small,
            color = if (state.criticalChecklistDone) {
                statusColors.successContainer
            } else {
                statusColors.warningContainer
            },
            border = BorderStroke(
                1.dp,
                if (state.criticalChecklistDone) statusColors.success.copy(alpha = 0.5f)
                else statusColors.warning.copy(alpha = 0.5f)
            ),
            modifier = Modifier.testTag("preflight_checklist_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (state.criticalChecklistDone) Icons.Rounded.CheckCircle else Icons.Rounded.VerifiedUser,
                    contentDescription = "Checklist keamanan",
                    tint = if (state.criticalChecklistDone) statusColors.success else statusColors.warning,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Checklist Aman $checklistCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.criticalChecklistDone) statusColors.success else statusColors.warning
                )
            }
        }

        val batteryOk = state.phoneDiagnostics.isBatteryRecommended
        val batterySafe = state.phoneDiagnostics.isBatterySafe
        val batteryColor = when {
            batteryOk -> statusColors.success
            batterySafe -> statusColors.warning
            else -> statusColors.fault
        }
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, batteryColor.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (batterySafe) Icons.Rounded.BatteryStd else Icons.Rounded.BatteryAlert,
                    contentDescription = "Baterai HP",
                    tint = batteryColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Baterai HP ${state.phoneDiagnostics.batteryPercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = batteryColor
                )
            }
        }
    }
}

@Composable
private fun SelectedFileBox(
    label: String,
    file: SelectedFirmwareFile?,
    emptyHint: String,
    onPickClick: () -> Unit,
    buttonTag: String
) {
    val statusColors = LocalHardwareStatusColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            1.dp,
            if (file != null) statusColors.connected.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColors.mutedText
                )
                if (file != null) {
                    Text(
                        text = file.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatBytes(file.sizeBytes)} • ${file.format.label} • SHA256: ${file.sha256Short}...",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColors.connected,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = emptyHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FilledTonalButton(
                onClick = onPickClick,
                modifier = Modifier.testTag(buttonTag)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileOpen,
                    contentDescription = "Pilih file",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pilih")
            }
        }
    }
}
