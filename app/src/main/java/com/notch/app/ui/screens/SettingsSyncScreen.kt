package com.notch.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.notch.app.data.SyncState
import com.notch.app.data.model.UnitSystem
import com.notch.app.data.prefs.UserSettings
import com.notch.app.ui.components.EditorialCard
import com.notch.app.ui.components.InfoPill
import com.notch.app.ui.components.NotchRulerDivider
import com.notch.app.ui.components.SectionEyebrow
import com.notch.app.ui.theme.NotchTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsSyncScreen(
    settings: UserSettings,
    syncState: SyncState,
    backupCount: Int,
    onBack: () -> Unit,
    onSyncDrive: (explicitFileId: String?) -> Unit,
    onDisconnectDrive: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onChangeUnits: (UnitSystem) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NotchTheme.colors
    var showAdvancedFileId by remember { mutableStateOf(false) }
    var customFileId by remember(settings.driveFileId) { mutableStateOf(settings.driveFileId ?: "") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "topbar") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.ink
                        )
                    }
                    Text(
                        text = "Sync & Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.ink
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                NotchRulerDivider(accentTickIndex = 6)
            }
        }

        // Google Drive Sync Card
        item(key = "drive_sync") {
            EditorialCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionEyebrow("Google Drive sync")
                    InfoPill(
                        text = if (settings.driveConnected) "Connected" else "Not connected",
                        containerColor = if (settings.driveConnected) colors.sageContainer else colors.parchment,
                        contentColor = if (settings.driveConnected) colors.sage else colors.sepia
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Syncs a single human-readable Notch/notch.json file using only the least-privilege drive.file scope. Notch cannot see or access any other files in Google Drive.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.sepia
                )

                Spacer(modifier = Modifier.height(10.dp))

                val statusLine = when (syncState) {
                    is SyncState.NotConnected -> "Sign in with your shared Google account on both phones to create or link Notch/notch.json."
                    is SyncState.Idle -> "Ready to sync ${settings.driveFileName}."
                    is SyncState.Syncing -> "Syncing with Google Drive…"
                    is SyncState.Synced -> "${syncState.summary} · ${formatTimestamp(syncState.epochMs)}"
                    is SyncState.Error -> "Sync error: ${syncState.message}"
                }
                Text(
                    text = statusLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (syncState is SyncState.Error) colors.ochre else colors.ink
                )

                if (settings.lastSyncedAtEpochMs != null && syncState !is SyncState.Synced) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Last synced: ${formatTimestamp(settings.lastSyncedAtEpochMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.sepia
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = { onSyncDrive(null) },
                    enabled = syncState !is SyncState.Syncing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.terracotta)
                ) {
                    Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (settings.driveConnected) "Sync now" else "Connect Google Drive & sync"
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = colors.hairline)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auto-sync on change",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.ink
                        )
                        Text(
                            text = "Upload merged notch.json shortly after logging",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.sepia
                        )
                    }
                    Switch(
                        checked = settings.autoSyncOnChange,
                        onCheckedChange = onToggleAutoSync
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showAdvancedFileId = !showAdvancedFileId }) {
                        Text(
                            if (showAdvancedFileId) "Hide file ID options" else "Link specific Drive file ID",
                            color = colors.sepia
                        )
                    }
                    if (settings.driveConnected) {
                        TextButton(onClick = onDisconnectDrive) {
                            Text("Disconnect", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                if (showAdvancedFileId) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = customFileId,
                        onValueChange = { customFileId = it },
                        label = { Text("Drive File ID (optional)") },
                        placeholder = { Text("Paste Drive file ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onSyncDrive(customFileId.trim()) },
                        enabled = customFileId.isNotBlank() && syncState !is SyncState.Syncing,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.hairline)
                    ) {
                        Text("Sync with this File ID")
                    }
                }
            }
        }

        // Manual JSON Export / Import + Backups
        item(key = "backup_io") {
            EditorialCard {
                SectionEyebrow("Readable JSON & local backups")
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Export or import plain notch.json directly. Before every remote sync or import, Notch automatically saves a local backup snapshot on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.sepia
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportJson,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.hairline)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = onImportJson,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.hairline)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import JSON")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Automatic local pre-sync backups saved on device: $backupCount (rolling last 15)",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.sepia
                )
            }
        }

        // Display Units
        item(key = "units") {
            EditorialCard {
                SectionEyebrow("Units")
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnitSystem.entries.forEach { option ->
                        FilterChip(
                            selected = settings.unitSystem == option,
                            onClick = { onChangeUnits(option) },
                            label = { Text(option.displayLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.terracottaSoft,
                                selectedLabelColor = colors.terracotta
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Stored canonically in Imperial inside notch.json so it stays readable in Google Drive and converts cleanly on macOS or in Metric display.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.sepia
                )
            }
        }

        // Privacy note
        item(key = "privacy") {
            EditorialCard {
                SectionEyebrow("Privacy & architecture")
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "No proprietary backend, no Firebase, no analytics, and no ads. Room/SQLite on this phone is the source of truth, and conflict resolution merges per record (last-write-wins) so two parents can log offline safely.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.sepia
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

private fun formatTimestamp(epochMs: Long): String {
    val formatter = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US)
        .withZone(ZoneId.systemDefault())
    return formatter.format(Instant.ofEpochMilli(epochMs))
}
