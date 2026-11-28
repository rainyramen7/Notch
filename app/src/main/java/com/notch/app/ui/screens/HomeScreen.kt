package com.notch.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notch.app.data.SyncState
import com.notch.app.data.model.UnitSystem
import com.notch.app.domain.AlertCategory
import com.notch.app.domain.ChildSnapshot
import com.notch.app.domain.OutgrownAlert
import com.notch.app.domain.UnitFormatter
import com.notch.app.ui.components.EditorialCard
import com.notch.app.ui.components.InfoPill
import com.notch.app.ui.components.NotchRulerDivider
import com.notch.app.ui.components.SectionEyebrow
import com.notch.app.ui.components.SyncStatusBadge
import com.notch.app.ui.theme.NotchTheme

@Composable
fun HomeScreen(
    snapshots: List<ChildSnapshot>,
    unitSystem: UnitSystem,
    syncState: SyncState,
    onAddChild: () -> Unit,
    onQuickLog: (ChildSnapshot) -> Unit,
    onOpenChild: (String) -> Unit,
    onSnoozeAlert: (String, AlertCategory) -> Unit,
    onMarkNextPurchaseDone: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onImportJson: () -> Unit,
    onConnectDrive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NotchTheme.colors

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Notch",
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.ink
                        )
                        Text(
                            text = "Growth & gear notebook",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.sepia
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SyncStatusBadge(
                            syncState = syncState,
                            onClick = onOpenSettings
                        )
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings and sync",
                                tint = colors.ink
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                NotchRulerDivider(accentTickIndex = 10)
            }
        }

        if (snapshots.isEmpty()) {
            item(key = "empty") {
                EmptyWelcomeCard(
                    onAddChild = onAddChild,
                    onImportJson = onImportJson,
                    onConnectDrive = onConnectDrive
                )
            }
        } else {
            items(snapshots, key = { it.child.id }) { snapshot ->
                ChildSummaryCard(
                    snapshot = snapshot,
                    unitSystem = unitSystem,
                    onOpenDetail = { onOpenChild(snapshot.child.id) },
                    onQuickLog = { onQuickLog(snapshot) },
                    onSnoozeAlert = { cat -> onSnoozeAlert(snapshot.child.id, cat) },
                    onMarkNextPurchaseDone = onMarkNextPurchaseDone
                )
            }

            item(key = "add_another") {
                OutlinedButton(
                    onClick = onAddChild,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.hairline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.card,
                        contentColor = colors.ink
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add another child")
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun EmptyWelcomeCard(
    onAddChild: () -> Unit,
    onImportJson: () -> Unit,
    onConnectDrive: () -> Unit
) {
    val colors = NotchTheme.colors
    EditorialCard {
        SectionEyebrow("Private & local-first")
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Keep every growth mark and size in one quiet place.",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.ink
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Add a child profile to log height, weight, approximate percentiles, auto-recommended clothing sizes, shoe sizes, and next-buy specs in under 10 seconds. Everything stays on your device unless you connect Google Drive.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.sepia
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onAddChild,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.terracotta)
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add your first child")
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onConnectDrive,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.hairline)
            ) {
                Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sync Drive", maxLines = 1)
            }
            OutlinedButton(
                onClick = onImportJson,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.hairline)
            ) {
                Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Import JSON", maxLines = 1)
            }
        }
    }
}

@Composable
private fun ChildSummaryCard(
    snapshot: ChildSnapshot,
    unitSystem: UnitSystem,
    onOpenDetail: () -> Unit,
    onQuickLog: () -> Unit,
    onSnoozeAlert: (AlertCategory) -> Unit,
    onMarkNextPurchaseDone: (String) -> Unit
) {
    val colors = NotchTheme.colors
    EditorialCard(onClick = onOpenDetail) {
        // Header row: Name + Age + Quick Log pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = snapshot.child.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${snapshot.ageDisplay}  ·  Born ${UnitFormatter.formatReadableDate(snapshot.child.birthDateIso)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.sepia
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onQuickLog,
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.terracotta)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Log", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Outgrown alerts
        if (snapshot.alerts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                snapshot.alerts.forEach { alert ->
                    OutgrownAlertBanner(
                        alert = alert,
                        onSnooze = { onSnoozeAlert(alert.category) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Current sizes & growth metrics grid
        val clothingValue = snapshot.latestClothing?.value
            ?: snapshot.recommendedClothing?.let { "Rec ${it.recommendedSize}" }
            ?: "—"
        val clothingSub = when {
            snapshot.latestClothing != null && snapshot.recommendedClothing != null &&
                snapshot.latestClothing.value != snapshot.recommendedClothing.recommendedSize ->
                "Rec: ${snapshot.recommendedClothing.recommendedSize} · ${UnitFormatter.formatRelativeDate(snapshot.latestClothing.dateIso)}"
            snapshot.latestClothing != null ->
                UnitFormatter.formatRelativeDate(snapshot.latestClothing.dateIso)
            snapshot.recommendedClothing != null ->
                "Est. ${snapshot.recommendedClothing.basis.lowercase()}"
            else -> "Not logged"
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "Height",
                    value = snapshot.latestHeight?.let { UnitFormatter.formatHeight(it.value, unitSystem) } ?: "—",
                    subtext = snapshot.latestHeight?.let { UnitFormatter.formatRelativeDate(it.dateIso) } ?: "Not logged",
                    badge = snapshot.latestHeight?.percentile?.formatted(),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Weight",
                    value = snapshot.latestWeight?.let { UnitFormatter.formatWeight(it.value, unitSystem) } ?: "—",
                    subtext = snapshot.latestWeight?.let { UnitFormatter.formatRelativeDate(it.dateIso) } ?: "Not logged",
                    badge = snapshot.latestWeight?.percentile?.formatted(),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "Clothing",
                    value = clothingValue,
                    subtext = clothingSub,
                    badge = null,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Shoes",
                    value = snapshot.latestShoe?.value ?: "—",
                    subtext = snapshot.latestShoe?.let { UnitFormatter.formatRelativeDate(it.dateIso) } ?: "Not logged",
                    badge = null,
                    modifier = Modifier.weight(1f)
                )
            }
            if (snapshot.latestInseam != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.parchment.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "INSEAM",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.sepia
                    )
                    Text(
                        text = "${UnitFormatter.formatInseam(snapshot.latestInseam.value, unitSystem)}  ·  ${UnitFormatter.formatRelativeDate(snapshot.latestInseam.dateIso)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink
                    )
                }
            }
        }

        // Pinned next purchase spec
        snapshot.activeNextPurchase?.let { nextBuy ->
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.parchment,
                border = BorderStroke(1.dp, colors.hairline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ShoppingBag,
                        contentDescription = null,
                        tint = colors.terracotta,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NEXT TO BUY",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.sepia
                        )
                        Text(
                            text = nextBuy.spec,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.ink
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onMarkNextPurchaseDone(nextBuy.entryId) },
                        color = colors.card,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, colors.hairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Mark bought",
                                tint = colors.sage,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Bought",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.sage
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = colors.hairline)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (snapshot.entryCount == 1) "Growth chart & 1 entry"
                else "Growth chart & ${snapshot.entryCount} entries",
                style = MaterialTheme.typography.labelMedium,
                color = colors.sepia
            )
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "Open child details",
                tint = colors.sepia,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    subtext: String,
    badge: String?,
    modifier: Modifier = Modifier
) {
    val colors = NotchTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.parchment.copy(alpha = 0.6f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = colors.sepia
            )
            if (badge != null) {
                InfoPill(
                    text = badge,
                    containerColor = colors.terracottaSoft,
                    contentColor = colors.terracotta
                )
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtext,
            style = MaterialTheme.typography.bodySmall,
            color = colors.sepia,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OutgrownAlertBanner(
    alert: OutgrownAlert,
    onSnooze: () -> Unit
) {
    val colors = NotchTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.ochreContainer)
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = colors.ochre,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = alert.title,
                style = MaterialTheme.typography.labelLarge,
                color = colors.ochre
            )
            Text(
                text = alert.detail,
                style = MaterialTheme.typography.bodySmall,
                color = colors.ink
            )
        }
        TextButton(
            onClick = onSnooze,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = "Still fits",
                style = MaterialTheme.typography.labelSmall,
                color = colors.ochre
            )
        }
    }
}
