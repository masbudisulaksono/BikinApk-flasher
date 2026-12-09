package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.UsbOff
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.HardwareLinkStatus
import com.example.model.PhoneDiagnostics
import com.example.model.StbConnectionMode
import com.example.model.UsbDeviceSummary
import com.example.ui.theme.LocalHardwareStatusColors

@Composable
fun HardwareTopologyCard(
    linkStatus: HardwareLinkStatus,
    activeDevice: UsbDeviceSummary?,
    phoneDiagnostics: PhoneDiagnostics,
    isSuccessActive: Boolean,
    onScanClick: () -> Unit,
    onRequestPermissionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalHardwareStatusColors.current

    val accentColor by animateColorAsState(
        targetValue = when {
            isSuccessActive -> statusColors.success
            linkStatus == HardwareLinkStatus.HARDWARE_FAULT -> statusColors.fault
            linkStatus == HardwareLinkStatus.CONNECTED -> statusColors.connected
            linkStatus == HardwareLinkStatus.TRANSFERRING -> statusColors.connected
            linkStatus == HardwareLinkStatus.PERMISSION_REQUIRED -> statusColors.warning
            else -> MaterialTheme.colorScheme.outline
        },
        label = "topology_accent"
    )

    val statusBadgeText = when {
        isSuccessActive -> "PROSES SUKSES"
        linkStatus == HardwareLinkStatus.HARDWARE_FAULT -> "MASALAH HARDWARE"
        linkStatus == HardwareLinkStatus.TRANSFERRING -> "TRANSFER DATA AKTIF"
        linkStatus == HardwareLinkStatus.CONNECTED -> "HARDWARE TERHUBUNG"
        linkStatus == HardwareLinkStatus.PERMISSION_REQUIRED -> "IZIN USB DIPERLUKAN"
        else -> "MENUNGGU OTG"
    }

    val statusContainerColor = when {
        isSuccessActive -> statusColors.successContainer
        linkStatus == HardwareLinkStatus.HARDWARE_FAULT -> statusColors.faultContainer
        linkStatus == HardwareLinkStatus.CONNECTED || linkStatus == HardwareLinkStatus.TRANSFERRING ->
            statusColors.connectedContainer
        linkStatus == HardwareLinkStatus.PERMISSION_REQUIRED -> statusColors.warningContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hardware_topology_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = statusContainerColor,
                    shape = CircleShape,
                    modifier = Modifier.testTag("hardware_status_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isSuccessActive -> Icons.Rounded.CheckCircle
                                linkStatus == HardwareLinkStatus.HARDWARE_FAULT -> Icons.Rounded.ErrorOutline
                                linkStatus == HardwareLinkStatus.CONNECTED ||
                                    linkStatus == HardwareLinkStatus.TRANSFERRING -> Icons.Rounded.Usb
                                linkStatus == HardwareLinkStatus.PERMISSION_REQUIRED -> Icons.Rounded.VerifiedUser
                                else -> Icons.Rounded.UsbOff
                            },
                            contentDescription = statusBadgeText,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = statusBadgeText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }

                IconButton(
                    onClick = onScanClick,
                    modifier = Modifier.testTag("scan_usb_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Scan ulang bus USB OTG",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Visual Hardware-to-Hardware Bridge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HardwareNodeBox(
                    icon = Icons.Rounded.Smartphone,
                    title = "HP Android",
                    subtitle = if (phoneDiagnostics.supportsUsbHost) {
                        "USB Host • ${phoneDiagnostics.batteryPercent}%"
                    } else {
                        "OTG Tidak Didukung"
                    },
                    tint = if (phoneDiagnostics.supportsUsbHost) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        statusColors.fault
                    },
                    isActive = phoneDiagnostics.supportsUsbHost,
                    modifier = Modifier.weight(1f)
                )

                AnimatedUsbLinkBridge(
                    linkStatus = linkStatus,
                    isSuccessActive = isSuccessActive,
                    linkColor = accentColor,
                    modifier = Modifier
                        .weight(0.9f)
                        .padding(horizontal = 4.dp)
                )

                val stbConnected = activeDevice != null &&
                    (linkStatus == HardwareLinkStatus.CONNECTED ||
                        linkStatus == HardwareLinkStatus.TRANSFERRING ||
                        isSuccessActive)
                HardwareNodeBox(
                    icon = Icons.Rounded.Tv,
                    title = "STB B860H v5",
                    subtitle = activeDevice?.detectedMode?.protocolLabel ?: "S905X2 • Menunggu",
                    tint = when {
                        stbConnected -> accentColor
                        linkStatus == HardwareLinkStatus.PERMISSION_REQUIRED -> statusColors.warning
                        linkStatus == HardwareLinkStatus.HARDWARE_FAULT -> statusColors.fault
                        else -> statusColors.mutedText
                    },
                    isActive = stbConnected,
                    modifier = Modifier.weight(1f)
                )
            }

            // Bottom telemetry strip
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
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = "Info perangkat target",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = activeDevice?.let {
                                    "${it.productName} (${it.vidPidHex})"
                                } ?: "Belum ada perangkat STB di port USB OTG",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeDevice?.detectedMode?.description
                                    ?: StbConnectionMode.NONE.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.mutedText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (linkStatus == HardwareLinkStatus.PERMISSION_REQUIRED) {
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onRequestPermissionClick,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = statusColors.warningContainer,
                                contentColor = statusColors.warning
                            ),
                            modifier = Modifier.testTag("grant_usb_permission_button")
                        ) {
                            Text("Izinkan USB", style = MaterialTheme.typography.labelLarge)
                        }
                    } else if (phoneDiagnostics.isCharging) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = "HP sedang mengisi daya",
                            tint = statusColors.success,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HardwareNodeBox(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (isActive) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) tint.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = tint.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AnimatedUsbLinkBridge(
    linkStatus: HardwareLinkStatus,
    isSuccessActive: Boolean,
    linkColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "usb_pulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (linkStatus == HardwareLinkStatus.TRANSFERRING) 700 else 1600,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "usb_packet_progress"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Cable,
                contentDescription = "Kabel OTG",
                tint = linkColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = when {
                    isSuccessActive -> "OK"
                    linkStatus == HardwareLinkStatus.TRANSFERRING -> "TX/RX"
                    linkStatus == HardwareLinkStatus.CONNECTED -> "OTG LINK"
                    linkStatus == HardwareLinkStatus.HARDWARE_FAULT -> "FAULT"
                    linkStatus == HardwareLinkStatus.PERMISSION_REQUIRED -> "AUTH"
                    else -> "IDLE"
                },
                style = MaterialTheme.typography.labelSmall,
                color = linkColor,
                fontWeight = FontWeight.Bold
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
        ) {
            val y = size.height / 2f
            val isLive = linkStatus == HardwareLinkStatus.CONNECTED ||
                linkStatus == HardwareLinkStatus.TRANSFERRING ||
                isSuccessActive

            drawLine(
                color = linkColor.copy(alpha = if (isLive) 0.45f else 0.35f),
                start = Offset(4f, y),
                end = Offset(size.width - 4f, y),
                strokeWidth = 5f,
                cap = StrokeCap.Round,
                pathEffect = if (isLive) null else PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            )

            if (isLive) {
                val packetX = 8f + (size.width - 16f) * pulseProgress
                drawCircle(
                    color = linkColor,
                    radius = 7f,
                    center = Offset(packetX, y)
                )
            } else if (linkStatus == HardwareLinkStatus.HARDWARE_FAULT) {
                val mid = size.width / 2f
                drawLine(
                    color = linkColor,
                    start = Offset(mid - 8f, y - 8f),
                    end = Offset(mid + 8f, y + 8f),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = linkColor,
                    start = Offset(mid + 8f, y - 8f),
                    end = Offset(mid - 8f, y + 8f),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
