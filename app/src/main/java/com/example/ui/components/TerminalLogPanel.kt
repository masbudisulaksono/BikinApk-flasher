package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.LogLevel
import com.example.model.TerminalLogEntry
import com.example.ui.theme.LocalHardwareStatusColors

@Composable
fun TerminalLogPanel(
    logs: List<TerminalLogEntry>,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalHardwareStatusColors.current
    val listState = rememberLazyListState()

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    OutlinedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("terminal_log_panel"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = statusColors.terminalSurface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = "Konsol USB & Flashing",
                        tint = statusColors.connected,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "KONSOL HARDWARE & LOG PROSES",
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColors.terminalText
                    )
                }
                IconButton(
                    onClick = onClearLogs,
                    modifier = Modifier.testTag("clear_logs_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Bersihkan log konsol",
                        tint = statusColors.mutedText
                    )
                }
            }

            Surface(
                color = statusColors.terminalSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 210.dp)
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(logs, key = { it.id }) { entry ->
                        val color = when (entry.level) {
                            LogLevel.SUCCESS -> statusColors.success
                            LogLevel.WARN -> statusColors.warning
                            LogLevel.ERROR -> statusColors.fault
                            LogLevel.USB_RAW -> statusColors.connected
                            LogLevel.INFO -> statusColors.terminalText.copy(alpha = 0.85f)
                        }
                        Text(
                            text = "[${entry.timestamp}] ${entry.message}",
                            style = MaterialTheme.typography.labelSmall,
                            color = color
                        )
                    }
                }
            }
        }
    }
}
