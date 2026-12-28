package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CommandHistoryEntity
import com.example.data.CommandSource
import com.example.data.CommandStatus
import com.example.ui.HistoryFilter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FrostedGlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.GlassBorderEdge
import com.example.ui.theme.GlassFillStrong
import com.example.ui.theme.GlassFillSubtle
import com.example.ui.theme.MutedCaption
import com.example.ui.theme.SlateInk
import com.example.ui.theme.SteelSecondary
import com.example.ui.theme.VelaAmber
import com.example.ui.theme.VelaAzure
import com.example.ui.theme.VelaAzureSoft
import com.example.ui.theme.VelaIris
import com.example.ui.theme.VelaIrisSoft
import com.example.ui.theme.VelaRose
import com.example.ui.theme.VelaTeal
import com.example.ui.theme.VelaTealSoft
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    history: List<CommandHistoryEntity>,
    onRerunCommand: (String) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var showClearDialog by remember { mutableStateOf(false) }

    val timeFormat = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

    val filteredHistory by remember(history, searchQuery, activeFilter) {
        derivedStateOf {
            history.filter { entry ->
                val matchesFilter = when (activeFilter) {
                    HistoryFilter.ALL -> true
                    HistoryFilter.OFFLINE -> entry.sourceEnum == CommandSource.LOCAL_COMMAND ||
                        entry.sourceEnum == CommandSource.OFFLINE_NOTICE ||
                        entry.sourceEnum == CommandSource.WAKE_TRIGGER
                    HistoryFilter.ROUTINES -> entry.sourceEnum == CommandSource.ROUTINE
                    HistoryFilter.AI -> entry.sourceEnum == CommandSource.ONLINE_AI
                }
                val q = searchQuery.trim().lowercase()
                val matchesSearch = q.isEmpty() ||
                    entry.transcript.lowercase().contains(q) ||
                    entry.responseSummary.lowercase().contains(q)
                matchesFilter && matchesSearch
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "History",
                            style = MaterialTheme.typography.headlineMedium,
                            color = SlateInk
                        )
                        Text(
                            text = "Saved privately on this device",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedCaption
                        )
                    }
                    if (history.isNotEmpty()) {
                        TextButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Text("Clear All", color = VelaRose)
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search commands or replies…") },
                    singleLine = true,
                    shape = CircleShape,
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = MutedCaption)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = GlassFillStrong,
                        unfocusedContainerColor = GlassFillSubtle,
                        focusedBorderColor = VelaAzure,
                        unfocusedBorderColor = GlassBorderEdge
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryFilter.entries.forEach { filter ->
                        val selected = filter == activeFilter
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(
                                    1.dp,
                                    if (selected) VelaAzure.copy(alpha = 0.35f) else Color.White,
                                    CircleShape
                                )
                                .clickable { activeFilter = filter }
                                .testTag("history_filter_${filter.name.lowercase()}"),
                            shape = CircleShape,
                            color = if (selected) VelaAzureSoft else GlassFillSubtle
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) VelaAzure else SteelSecondary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        if (filteredHistory.isEmpty()) {
            item {
                Box(modifier = Modifier.widthIn(max = 600.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = if (history.isEmpty()) "No commands yet" else "No matching commands",
                        subtitle = if (history.isEmpty()) {
                            "Speak to Vela or tap a quick control and your private history will appear here."
                        } else {
                            "Try clearing your search or switching the filter chip."
                        }
                    )
                }
            }
        } else {
            items(filteredHistory, key = { it.id }) { item ->
                FrostedGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .testTag("history_item_${item.id}"),
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(14.dp),
                    onClick = { onRerunCommand(item.transcript) }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val (accent, bg, icon) = when (item.sourceEnum) {
                                CommandSource.ONLINE_AI -> Triple(VelaIris, VelaIrisSoft, Icons.Rounded.AutoAwesome)
                                CommandSource.ROUTINE -> Triple(VelaAzure, VelaAzureSoft, Icons.Rounded.AutoFixHigh)
                                CommandSource.WAKE_TRIGGER -> Triple(VelaAzure, VelaAzureSoft, Icons.Rounded.GraphicEq)
                                else -> Triple(VelaTeal, VelaTealSoft, Icons.Rounded.Bolt)
                            }
                            StatusPill(
                                label = item.sourceEnum.label,
                                accentColor = accent,
                                backgroundColor = bg,
                                icon = icon
                            )
                            Text(
                                text = timeFormat.format(Date(item.timestamp)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedCaption
                            )
                        }

                        Text(
                            text = "\"${item.transcript}\"",
                            style = MaterialTheme.typography.titleSmall,
                            color = SlateInk,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.responseSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = when (item.statusEnum) {
                                CommandStatus.ERROR -> VelaRose
                                CommandStatus.NEEDS_SETUP -> VelaAmber
                                CommandStatus.SUCCESS -> SteelSecondary
                            },
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onRerunCommand(item.transcript) },
                                modifier = Modifier.testTag("rerun_history_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = "Run command again",
                                    tint = VelaAzure,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(2.dp))
                            IconButton(
                                onClick = { onDeleteItem(item.id) },
                                modifier = Modifier.testTag("delete_history_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete entry",
                                    tint = MutedCaption,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear all history?") },
            text = { Text("This removes all saved voice commands from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAll()
                    }
                ) {
                    Text("Clear", color = VelaRose)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }
}
