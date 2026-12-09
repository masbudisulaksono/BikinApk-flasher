package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SafetyChecklistRepository
import com.example.model.GuideStep
import com.example.model.SafetyChecklistItem
import com.example.model.TroubleshootingItem
import com.example.ui.theme.LocalHardwareStatusColors
import com.example.viewmodel.FlasherUiState

@Composable
fun GuideAndSafetyScreen(
    state: FlasherUiState,
    onToggleChecklist: (String, Boolean) -> Unit,
    onResetChecklist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalHardwareStatusColors.current
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }
    val sectionTitles = listOf("Koneksi STB", "Rekomendasi Aman", "Solusi Error")

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("guide_and_safety_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Connection Diagram Card
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column {
                        Image(
                            painter = painterResource(id = R.drawable.img_stb_connection_guide),
                            contentDescription = "Ilustrasi koneksi kabel OTG HP Android ke STB ZTE B860H v5",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(185.dp)
                                .clip(MaterialTheme.shapes.large)
                        )
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Panduan Koneksi & Keamanan STB B860H v5",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Ikuti skema koneksi kabel OTG ke Port USB-1 STB dan verifikasi seluruh rekomendasi keselamatan sebelum memulai UBL atau Flashing ROM.",
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.mutedText
                            )
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guide_section_switcher")
                ) {
                    sectionTitles.forEachIndexed { index, title ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = sectionTitles.size
                            ),
                            onClick = { selectedSection = index },
                            selected = selectedSection == index,
                            label = {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            }
        }

        when (selectedSection) {
            0 -> {
                item {
                    OutlinedCard(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth(),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cable,
                                    contentDescription = "Kebutuhan Hardware",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Peralatan & Hardware yang Dibutuhkan",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            SafetyChecklistRepository.hardwareRequirements.forEach { req ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = statusColors.connected,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(16.dp)
                                    )
                                    Text(
                                        text = req,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }

                items(
                    SafetyChecklistRepository.connectionGuideSteps,
                    key = { it.stepNumber }
                ) { step ->
                    ConnectionStepCard(
                        step = step,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }

            1 -> {
                item {
                    OutlinedCard(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .testTag("safety_checklist_card"),
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(
                            1.dp,
                            if (state.criticalChecklistDone) statusColors.success.copy(alpha = 0.6f)
                            else statusColors.warning.copy(alpha = 0.6f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = "Rekomendasi Keamanan",
                                        tint = if (state.criticalChecklistDone) statusColors.success else statusColors.warning
                                    )
                                    Text(
                                        text = "Checklist Kesiapan UBL & Flashing",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                IconButton(
                                    onClick = onResetChecklist,
                                    modifier = Modifier.testTag("reset_checklist_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Reset checklist"
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { state.checklistProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = if (state.criticalChecklistDone) statusColors.success else statusColors.warning
                            )

                            Text(
                                text = if (state.criticalChecklistDone) {
                                    "Semua poin kritis telah diverifikasi. Proses UBL & Flashing berada pada kondisi aman."
                                } else {
                                    "Centang semua item KRITIS (${state.checkedChecklistIds.size}/${state.checklistItems.size}) sebelum menjalankan UBL atau Flash ROM."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColors.mutedText
                            )
                        }
                    }
                }

                items(state.checklistItems, key = { it.id }) { item ->
                    val checked = state.checkedChecklistIds.contains(item.id)
                    SafetyChecklistRowCard(
                        item = item,
                        checked = checked,
                        onToggle = { onToggleChecklist(item.id, !checked) },
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }

                item {
                    OutlinedCard(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = statusColors.connectedContainer.copy(alpha = 0.35f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "Tips keamanan",
                                tint = statusColors.connected
                            )
                            Text(
                                text = "Rekomendasi Utama: Gunakan kabel USB pendek (≤50cm), pastikan STB benar-benar varian B860H v5 (Amlogic S905X2), dan jangan pernah mencabut adaptor 12V saat progres flashing sedang menulis partisi eMMC.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            else -> {
                items(
                    SafetyChecklistRepository.troubleshootingItems,
                    key = { it.symptom }
                ) { item ->
                    TroubleshootingCard(
                        item = item,
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectionStepCard(
    step: GuideStep,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalHardwareStatusColors.current
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = step.stepNumber.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = step.description,
                style = MaterialTheme.typography.bodyMedium
            )

            Surface(
                color = statusColors.connectedContainer.copy(alpha = 0.4f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TipsAndUpdates,
                        contentDescription = "Tip Hardware",
                        tint = statusColors.connected,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = step.hardwareTip,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun SafetyChecklistRowCard(
    item: SafetyChecklistItem,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalHardwareStatusColors.current
    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .testTag("checklist_item_${item.id}"),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            1.dp,
            if (checked) statusColors.success.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() }
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.isCritical) {
                        Surface(
                            color = statusColors.faultContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "KRITIS",
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColors.fault,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColors.mutedText
                )
            }
        }
    }
}

@Composable
private fun TroubleshootingCard(
    item: TroubleshootingItem,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalHardwareStatusColors.current
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Build,
                    contentDescription = "Troubleshooting",
                    tint = statusColors.warning,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = item.symptom,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Penyebab: ${item.cause}",
                style = MaterialTheme.typography.bodySmall,
                color = statusColors.mutedText
            )
            Surface(
                color = statusColors.successContainer.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Solusi: ${item.solution}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}
