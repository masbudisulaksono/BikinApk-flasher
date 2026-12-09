package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.HardwareFaultCode
import com.example.model.HardwareLinkStatus
import com.example.model.OperationStatus
import com.example.ui.theme.LocalHardwareStatusColors
import com.example.viewmodel.formatBytes

@Composable
fun HardwareAndOperationIndicatorSection(
    linkStatus: HardwareLinkStatus,
    activeFault: HardwareFaultCode?,
    operationStatus: OperationStatus,
    onRetryScan: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenGuide: () -> Unit,
    onDismissOperation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalHardwareStatusColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (operationStatus) {
            is OperationStatus.Running -> {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("operation_running_indicator"),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, statusColors.connected.copy(alpha = 0.6f)),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = statusColors.connectedContainer.copy(alpha = 0.45f)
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
                            Text(
                                text = operationStatus.operation.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = statusColors.connected
                            )
                            Text(
                                text = "${(operationStatus.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColors.connected
                            )
                        }
                        Text(
                            text = operationStatus.stageTitle,
                            style = MaterialTheme.typography.bodySmall
                        )
                        LinearProgressIndicator(
                            progress = { operationStatus.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = statusColors.connected
                        )
                        if (operationStatus.totalBytes > 0L) {
                            Text(
                                text = "${formatBytes(operationStatus.bytesTransferred)} / ${formatBytes(operationStatus.totalBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColors.mutedText
                            )
                        }
                    }
                }
            }

            is OperationStatus.Success -> {
                SuccessIndicatorCard(
                    title = operationStatus.title,
                    detail = operationStatus.detail,
                    verifiedInfo = "${operationStatus.verifiedInfo} • ${operationStatus.durationMs} ms",
                    onDismiss = onDismissOperation
                )
            }

            is OperationStatus.Failure -> {
                HardwareFaultIndicatorCard(
                    title = operationStatus.title,
                    cause = operationStatus.detail,
                    recommendation = operationStatus.faultCode.recommendation,
                    faultCode = operationStatus.faultCode,
                    onRetryScan = onRetryScan,
                    onRequestPermission = onRequestPermission,
                    onOpenGuide = onOpenGuide,
                    onDismiss = onDismissOperation
                )
            }

            OperationStatus.Idle -> {
                if (activeFault != null || linkStatus == HardwareLinkStatus.HARDWARE_FAULT) {
                    val fault = activeFault ?: HardwareFaultCode.IO_TRANSFER_FAILURE
                    HardwareFaultIndicatorCard(
                        title = fault.title,
                        cause = fault.cause,
                        recommendation = fault.recommendation,
                        faultCode = fault,
                        onRetryScan = onRetryScan,
                        onRequestPermission = onRequestPermission,
                        onOpenGuide = onOpenGuide,
                        onDismiss = null
                    )
                } else if (linkStatus == HardwareLinkStatus.CONNECTED) {
                    Surface(
                        color = statusColors.successContainer.copy(alpha = 0.65f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, statusColors.success.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hardware_ready_indicator")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Hardware siap",
                                tint = statusColors.success,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Indikator Hardware: Siap & Stabil",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = statusColors.success,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Izin USB OTG aktif, endpoint komunikasi siap. Anda dapat menjalankan Uji Handshake, UBL, atau Flash ROM.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SuccessIndicatorCard(
    title: String,
    detail: String,
    verifiedInfo: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalHardwareStatusColors.current
    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("success_indicator_card"),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.5.dp, statusColors.success),
        colors = CardDefaults.outlinedCardColors(
            containerColor = statusColors.successContainer.copy(alpha = 0.72f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Indikator sukses",
                tint = statusColors.success,
                modifier = Modifier.size(28.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = statusColors.success,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = verifiedInfo,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColors.success,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_success_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Tutup indikator sukses"
                )
            }
        }
    }
}

@Composable
fun HardwareFaultIndicatorCard(
    title: String,
    cause: String,
    recommendation: String,
    faultCode: HardwareFaultCode,
    onRetryScan: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenGuide: () -> Unit,
    onDismiss: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalHardwareStatusColors.current
    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hardware_fault_indicator_card"),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.5.dp, statusColors.fault),
        colors = CardDefaults.outlinedCardColors(
            containerColor = statusColors.faultContainer.copy(alpha = 0.75f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ReportProblem,
                    contentDescription = "Indikator masalah hardware",
                    tint = statusColors.fault,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MASALAH HARDWARE: $title",
                        style = MaterialTheme.typography.titleSmall,
                        color = statusColors.fault,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = cause,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (onDismiss != null) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup peringatan"
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Solusi: $recommendation",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (faultCode == HardwareFaultCode.PERMISSION_DENIED) {
                    FilledTonalButton(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = statusColors.warningContainer,
                            contentColor = statusColors.warning
                        )
                    ) {
                        Text("Minta Izin USB")
                    }
                } else {
                    FilledTonalButton(
                        onClick = onRetryScan,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("  Scan Ulang", style = MaterialTheme.typography.labelLarge)
                    }
                }

                OutlinedButton(onClick = onOpenGuide) {
                    Icon(
                        imageVector = Icons.Rounded.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("  Panduan Koneksi", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
