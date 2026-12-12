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
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.notch.app.data.SyncState
import com.notch.app.data.model.UnitSystem
import com.notch.app.data.prefs.UserSettings
import com.notch.app.sync.PairingLinkCodec
import com.notch.app.ui.components.EditorialCard
import com.notch.app.ui.components.InfoPill
import com.notch.app.ui.components.NotchRulerDivider
import com.notch.app.ui.components.PairingQrDialog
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
    onSyncSheet: (url: String?, secret: String?) -> Unit,
    onDisconnectSheet: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onChangeUnits: (UnitSystem) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NotchTheme.colors
    val clipboard = LocalClipboardManager.current

    var webAppUrl by remember(settings.sheetWebAppUrl) { mutableStateOf(settings.sheetWebAppUrl ?: "") }
    var passphrase by remember(settings.sheetSyncSecret) { mutableStateOf(settings.sheetSyncSecret ?: "") }
    var showSecret by remember { mutableStateOf(false) }
    var editingCredentials by remember(settings.sheetConnected) { mutableStateOf(!settings.sheetConnected) }
    var showPairingQr by remember { mutableStateOf(false) }

    if (showPairingQr && !settings.sheetWebAppUrl.isNullOrBlank() && !settings.sheetSyncSecret.isNullOrBlank()) {
        PairingQrDialog(
            webAppUrl = settings.sheetWebAppUrl,
            secret = settings.sheetSyncSecret,
            onCopied = { onShowMessage("Copied pairing link to clipboard") },
            onDismiss = { showPairingQr = false }
        )
    }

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

        // Google Sheets Sync Card (Zero OAuth / Zero Cloud Console)
        item(key = "sheet_sync") {
            EditorialCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionEyebrow("Google Sheets sync")
                    InfoPill(
                        text = if (settings.sheetConnected) "Connected" else "Not connected",
                        containerColor = if (settings.sheetConnected) colors.sageContainer else colors.parchment,
                        contentColor = if (settings.sheetConnected) colors.sage else colors.sepia
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Syncs with one shared Google Sheet via a tiny Apps Script Web App — no Google Cloud project, no OAuth, and you can paste your kids' history straight into the spreadsheet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.sepia
                )

                Spacer(modifier = Modifier.height(10.dp))

                val statusLine = when (syncState) {
                    is SyncState.NotConnected -> "Paste your Apps Script Web App URL + passphrase below (or scan the pairing QR from Phone 1)."
                    is SyncState.Idle -> "Ready to sync with ${settings.sheetName}."
                    is SyncState.Syncing -> "Syncing with Google Sheet…"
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

                if (editingCredentials) {
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = webAppUrl,
                        onValueChange = { webAppUrl = it },
                        label = { Text("Apps Script Web App URL") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Sync passphrase") },
                        placeholder = { Text("Matches NOTCH_SECRET in Apps Script") },
                        singleLine = true,
                        visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showSecret = !showSecret }) {
                                Icon(
                                    imageVector = if (showSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showSecret) "Hide passphrase" else "Show passphrase"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            editingCredentials = false
                            onSyncSheet(webAppUrl.trim(), passphrase.trim())
                        },
                        enabled = webAppUrl.isNotBlank() && passphrase.isNotBlank() && syncState !is SyncState.Syncing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.terracotta)
                    ) {
                        Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Connect & sync Sheet")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            val clipText = clipboard.getText()?.text.orEmpty()
                            val parsed = PairingLinkCodec.decode(clipText)
                            if (parsed != null) {
                                webAppUrl = parsed.webAppUrl
                                passphrase = parsed.secret
                                editingCredentials = false
                                onSyncSheet(parsed.webAppUrl, parsed.secret)
                            } else {
                                onShowMessage("No notch://pair link found on clipboard")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.hairline)
                    ) {
                        Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Paste pairing link from Phone 1")
                    }
                } else {
                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = { onSyncSheet(null, null) },
                        enabled = syncState !is SyncState.Syncing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.terracotta)
                    ) {
                        Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sync now")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = { showPairingQr = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.hairline)
                    ) {
                        Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pair second phone (QR / link)")
                    }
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
                            text = "Update your Google Sheet shortly after logging",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.sepia
                        )
                    }
                    Switch(
                        checked = settings.autoSyncOnChange,
                        onCheckedChange = onToggleAutoSync
                    )
                }

                if (settings.sheetConnected) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { editingCredentials = !editingCredentials }) {
                            Text(
                                if (editingCredentials) "Cancel edit" else "Edit URL / passphrase",
                                color = colors.sepia
                            )
                        }
                        TextButton(
                            onClick = {
                                editingCredentials = true
                                webAppUrl = ""
                                passphrase = ""
                                onDisconnectSheet()
                            }
                        ) {
                            Text("Disconnect", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Manual JSON Export / Import + Backups
        item(key = "backup_io") {
            EditorialCard {
                SectionEyebrow("Offline JSON & local backups")
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Export or import plain notch.json directly anytime. Before every remote sync or import, Notch automatically saves a local backup snapshot on this device.",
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
                    text = "Stored canonically in Imperial inside your Google Sheet and notch.json so it's readable at a glance and converts cleanly to Metric.",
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
                    text = "No proprietary backend, no Firebase, no analytics, and no ads. Room/SQLite on this phone is the source of truth, and conflict resolution merges per record (last-write-wins) so both parents can log offline safely.",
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
