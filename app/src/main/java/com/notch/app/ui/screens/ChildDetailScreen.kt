package com.notch.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.notch.app.data.model.ChildEntity
import com.notch.app.data.model.EntryEntity
import com.notch.app.data.model.UnitSystem
import com.notch.app.domain.ChildSnapshot
import com.notch.app.domain.GrowthPercentileCalculator
import com.notch.app.domain.UnitFormatter
import com.notch.app.ui.components.EditorialCard
import com.notch.app.ui.components.GrowthChartCard
import com.notch.app.ui.components.InfoPill
import com.notch.app.ui.components.NotchRulerDivider
import com.notch.app.ui.components.SectionEyebrow
import com.notch.app.ui.theme.NotchTheme
import java.time.LocalDate

@Composable
fun ChildDetailScreen(
    snapshot: ChildSnapshot,
    entries: List<EntryEntity>,
    unitSystem: UnitSystem,
    onBack: () -> Unit,
    onEditChild: (ChildEntity) -> Unit,
    onQuickLog: () -> Unit,
    onEditEntry: (EntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NotchTheme.colors
    val birthDate = remember(snapshot.child.birthDateIso) {
        runCatching { LocalDate.parse(snapshot.child.birthDateIso) }.getOrNull() ?: LocalDate.now()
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = snapshot.child.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.ink
                        )
                        Text(
                            text = "${snapshot.ageDisplay}  ·  ${snapshot.child.biologicalSex.displayLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.sepia
                        )
                    }
                    IconButton(onClick = { onEditChild(snapshot.child) }) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit child profile",
                            tint = colors.sepia
                        )
                    }
                    Button(
                        onClick = onQuickLog,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.terracotta)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Log", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                NotchRulerDivider(accentTickIndex = 15)
            }
        }

        item(key = "chart") {
            GrowthChartCard(
                child = snapshot.child,
                entries = entries,
                unitSystem = unitSystem
            )
        }

        // Recommended clothing size + percentile breakdown card
        if (snapshot.recommendedClothing != null || snapshot.latestHeight != null || snapshot.latestWeight != null) {
            item(key = "sizing_summary") {
                val rec = snapshot.recommendedClothing
                EditorialCard {
                    SectionEyebrow("Sizing & approximate percentiles")
                    Spacer(modifier = Modifier.height(10.dp))

                    if (rec != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Recommended clothing: ${rec.recommendedSize}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.ink
                                )
                                Text(
                                    text = rec.basis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.sepia
                                )
                            }
                            snapshot.latestClothing?.let { logged ->
                                InfoPill(
                                    text = "Logged: ${logged.value}",
                                    containerColor = colors.parchment,
                                    contentColor = colors.ink
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { rec.bandProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (rec.bandProgress >= 0.85f) colors.ochre else colors.terracotta,
                            trackColor = colors.parchment
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Band progress (${(rec.bandProgress * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.sepia
                            )
                            rec.nextSize?.let { next ->
                                Text(
                                    text = "Next: $next",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.sepia
                                )
                            }
                        }
                    }

                    if (snapshot.latestHeight?.percentile != null || snapshot.latestWeight?.percentile != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            snapshot.latestHeight?.let { h ->
                                h.percentile?.let { pct ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.parchment.copy(alpha = 0.65f))
                                            .padding(10.dp)
                                    ) {
                                        Column {
                                            Text("HEIGHT %ILE", style = MaterialTheme.typography.labelSmall, color = colors.sepia)
                                            Text(pct.formatted(), style = MaterialTheme.typography.titleMedium, color = colors.terracotta)
                                            Text(UnitFormatter.formatHeightCompact(h.value, unitSystem), style = MaterialTheme.typography.bodySmall, color = colors.sepia)
                                        }
                                    }
                                }
                            }
                            snapshot.latestWeight?.let { w ->
                                w.percentile?.let { pct ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.parchment.copy(alpha = 0.65f))
                                            .padding(10.dp)
                                    ) {
                                        Column {
                                            Text("WEIGHT %ILE", style = MaterialTheme.typography.labelSmall, color = colors.sepia)
                                            Text(pct.formatted(), style = MaterialTheme.typography.titleMedium, color = colors.sage)
                                            Text(UnitFormatter.formatWeight(w.value, unitSystem), style = MaterialTheme.typography.bodySmall, color = colors.sepia)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "history_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionEyebrow("History (${entries.size})")
                Text(
                    text = "Tap any entry to edit",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.sepia
                )
            }
        }

        if (entries.isEmpty()) {
            item(key = "no_entries") {
                EditorialCard {
                    Text(
                        text = "No entries yet. Tap + Log above to record ${snapshot.child.name}'s first measurement or size.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.sepia
                    )
                }
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                HistoryEntryCard(
                    entry = entry,
                    child = snapshot.child,
                    birthDate = birthDate,
                    unitSystem = unitSystem,
                    onClick = { onEditEntry(entry) }
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun HistoryEntryCard(
    entry: EntryEntity,
    child: ChildEntity,
    birthDate: LocalDate,
    unitSystem: UnitSystem,
    onClick: () -> Unit
) {
    val colors = NotchTheme.colors
    val entryDate = remember(entry.dateIso) {
        runCatching { LocalDate.parse(entry.dateIso) }.getOrNull() ?: LocalDate.now()
    }
    val ageAtEntry = remember(birthDate, entryDate) { UnitFormatter.formatAge(birthDate, entryDate) }
    val heightPct = remember(entry.heightIn, birthDate, entryDate, child.sex) {
        entry.heightIn?.let {
            GrowthPercentileCalculator.calculateHeightPercentile(it, birthDate, entryDate, child.biologicalSex)
        }
    }
    val weightPct = remember(entry.weightLb, birthDate, entryDate, child.sex) {
        entry.weightLb?.let {
            GrowthPercentileCalculator.calculateWeightPercentile(it, birthDate, entryDate, child.biologicalSex)
        }
    }

    EditorialCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = UnitFormatter.formatReadableDate(entry.dateIso),
                style = MaterialTheme.typography.titleMedium,
                color = colors.ink
            )
            InfoPill(text = "Age $ageAtEntry")
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Measurement summary lines
        val items = buildList {
            entry.heightIn?.let { h ->
                val pctStr = heightPct?.let { " (${it.formatted()})" } ?: ""
                add("Height: ${UnitFormatter.formatHeight(h, unitSystem)}$pctStr")
            }
            entry.weightLb?.let { w ->
                val pctStr = weightPct?.let { " (${it.formatted()})" } ?: ""
                add("Weight: ${UnitFormatter.formatWeight(w, unitSystem)}$pctStr")
            }
            entry.inseamIn?.let { ins ->
                add("Inseam: ${UnitFormatter.formatInseam(ins, unitSystem)}")
            }
            entry.clothingSize?.takeIf { it.isNotBlank() }?.let { cs ->
                val tag = if (entry.clothingSizeAuto) " (auto)" else ""
                add("Clothing: $cs$tag")
            }
            entry.shoeSize?.takeIf { it.isNotBlank() }?.let { ss ->
                add("Shoes: $ss")
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            items.forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.ink
                )
            }
        }

        entry.nextPurchaseSpec?.takeIf { it.isNotBlank() }?.let { spec ->
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.parchment)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ShoppingBag,
                    contentDescription = null,
                    tint = if (entry.nextPurchaseCompleted) colors.sage else colors.terracotta,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (entry.nextPurchaseCompleted) "Bought: $spec" else "Next: $spec",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (entry.nextPurchaseCompleted) colors.sepia else colors.ink,
                    textDecoration = if (entry.nextPurchaseCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
            }
        }

        entry.note?.takeIf { it.isNotBlank() }?.let { note ->
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = note,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.sepia
            )
        }
    }
}
