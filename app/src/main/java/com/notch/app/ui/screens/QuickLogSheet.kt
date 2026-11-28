package com.notch.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.notch.app.data.model.EntryEntity
import com.notch.app.data.model.UnitSystem
import com.notch.app.domain.ChildSnapshot
import com.notch.app.domain.ClothingSizeEstimator
import com.notch.app.domain.GrowthPercentileCalculator
import com.notch.app.domain.UnitFormatter
import com.notch.app.ui.components.InfoPill
import com.notch.app.ui.theme.NotchTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickLogSheet(
    snapshot: ChildSnapshot,
    existingEntry: EntryEntity?,
    unitSystem: UnitSystem,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        childId: String,
        dateIso: String,
        heightIn: Double?,
        weightLb: Double?,
        inseamIn: Double?,
        clothingSize: String?,
        clothingSizeAuto: Boolean,
        shoeSize: String?,
        note: String?,
        nextPurchaseSpec: String?,
        nextPurchaseCompleted: Boolean
    ) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val colors = NotchTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val birthDate = remember(snapshot.child.birthDateIso) {
        runCatching { LocalDate.parse(snapshot.child.birthDateIso) }.getOrNull() ?: LocalDate.now()
    }

    var date by remember(existingEntry) {
        mutableStateOf(
            existingEntry?.dateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: LocalDate.now()
        )
    }
    var heightText by remember(existingEntry, unitSystem) {
        mutableStateOf(
            existingEntry?.heightIn?.let {
                UnitFormatter.formatNumber(UnitFormatter.toDisplayLength(it, unitSystem))
            } ?: ""
        )
    }
    var weightText by remember(existingEntry, unitSystem) {
        mutableStateOf(
            existingEntry?.weightLb?.let {
                UnitFormatter.formatNumber(UnitFormatter.toDisplayWeight(it, unitSystem))
            } ?: ""
        )
    }
    var inseamText by remember(existingEntry, unitSystem) {
        mutableStateOf(
            existingEntry?.inseamIn?.let {
                UnitFormatter.formatNumber(UnitFormatter.toDisplayLength(it, unitSystem))
            } ?: ""
        )
    }
    var clothingText by remember(existingEntry) {
        mutableStateOf(existingEntry?.clothingSize ?: "")
    }
    var clothingAutoFilled by remember(existingEntry) {
        mutableStateOf(existingEntry?.clothingSizeAuto ?: false)
    }
    var clothingManuallyEdited by remember(existingEntry) {
        mutableStateOf(existingEntry != null && !existingEntry.clothingSizeAuto && !existingEntry.clothingSize.isNullOrBlank())
    }
    var shoeText by remember(existingEntry) { mutableStateOf(existingEntry?.shoeSize ?: "") }
    var nextBuyText by remember(existingEntry) { mutableStateOf(existingEntry?.nextPurchaseSpec ?: "") }
    var noteText by remember(existingEntry) { mutableStateOf(existingEntry?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedHeightIn = heightText.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
        ?.let { UnitFormatter.fromInputLength(it, unitSystem) }
    val parsedWeightLb = weightText.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
        ?.let { UnitFormatter.fromInputWeight(it, unitSystem) }
    val parsedInseamIn = inseamText.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
        ?.let { UnitFormatter.fromInputLength(it, unitSystem) }

    // Live recommended clothing size from typed height/weight (fallback to latest known if only one entered)
    val effectiveHeightForRec = parsedHeightIn ?: if (parsedWeightLb != null) snapshot.latestHeight?.value else null
    val effectiveWeightForRec = parsedWeightLb ?: if (parsedHeightIn != null) snapshot.latestWeight?.value else null
    val liveRecommendation = remember(effectiveHeightForRec, effectiveWeightForRec) {
        ClothingSizeEstimator.estimate(effectiveHeightForRec, effectiveWeightForRec)
    }

    // Auto-populate clothing size whenever height/weight yields a recommendation and user hasn't manually overridden
    LaunchedEffect(liveRecommendation) {
        if (!clothingManuallyEdited) {
            if (liveRecommendation != null) {
                clothingText = liveRecommendation.recommendedSize
                clothingAutoFilled = true
            } else if (clothingAutoFilled) {
                clothingText = ""
                clothingAutoFilled = false
            }
        }
    }

    val liveHeightPct = remember(parsedHeightIn, date, birthDate, snapshot.child.sex) {
        parsedHeightIn?.let {
            GrowthPercentileCalculator.calculateHeightPercentile(it, birthDate, date, snapshot.child.biologicalSex)
        }
    }
    val liveWeightPct = remember(parsedWeightLb, date, birthDate, snapshot.child.sex) {
        parsedWeightLb?.let {
            GrowthPercentileCalculator.calculateWeightPercentile(it, birthDate, date, snapshot.child.biologicalSex)
        }
    }

    val hasAnyContent = parsedHeightIn != null ||
        parsedWeightLb != null ||
        parsedInseamIn != null ||
        clothingText.isNotBlank() ||
        shoeText.isNotBlank() ||
        nextBuyText.isNotBlank() ||
        noteText.isNotBlank()

    if (showDatePicker) {
        val initialMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    val lenUnit = UnitFormatter.lengthUnitLabel(unitSystem)
    val wtUnit = UnitFormatter.weightUnitLabel(unitSystem)

    val prevHeightHint = snapshot.latestHeight?.let {
        "prev ${UnitFormatter.formatNumber(UnitFormatter.toDisplayLength(it.value, unitSystem))}"
    } ?: ""
    val prevWeightHint = snapshot.latestWeight?.let {
        "prev ${UnitFormatter.formatNumber(UnitFormatter.toDisplayWeight(it.value, unitSystem))}"
    } ?: ""
    val prevInseamHint = snapshot.latestInseam?.let {
        "prev ${UnitFormatter.formatNumber(UnitFormatter.toDisplayLength(it.value, unitSystem))}"
    } ?: ""

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar: Child name + Date chip + optional Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (existingEntry == null) "Log for ${snapshot.child.name}" else "Edit entry",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.ink
                    )
                    Text(
                        text = "Fill only what changed — all fields optional",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.sepia
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (existingEntry != null && onDelete != null) {
                        IconButton(onClick = { onDelete(existingEntry.id) }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete entry",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.clickable { showDatePicker = true },
                        shape = RoundedCornerShape(999.dp),
                        color = colors.parchment,
                        border = BorderStroke(1.dp, colors.hairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = "Change date",
                                tint = colors.terracotta,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (date == LocalDate.now()) "Today" else UnitFormatter.formatCompactDate(date.toString()),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.ink
                            )
                        }
                    }
                }
            }

            // Compact measurement trio: Height, Weight, Inseam
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { heightText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Height ($lenUnit)") },
                    placeholder = { if (prevHeightHint.isNotEmpty()) Text(prevHeightHint) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Weight ($wtUnit)") },
                    placeholder = { if (prevWeightHint.isNotEmpty()) Text(prevWeightHint) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = inseamText,
                    onValueChange = { inseamText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Inseam ($lenUnit)") },
                    placeholder = { if (prevInseamHint.isNotEmpty()) Text(prevInseamHint) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Live Percentile + Auto-Recommended Size preview strip
            if (liveHeightPct != null || liveWeightPct != null || liveRecommendation != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.parchment.copy(alpha = 0.75f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (liveHeightPct != null || liveWeightPct != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            liveHeightPct?.let {
                                InfoPill(
                                    text = "Height ${it.formatted()}",
                                    containerColor = colors.terracottaSoft,
                                    contentColor = colors.terracotta
                                )
                            }
                            liveWeightPct?.let {
                                InfoPill(
                                    text = "Weight ${it.formatted()}",
                                    containerColor = colors.sageContainer,
                                    contentColor = colors.sage
                                )
                            }
                        }
                    }
                    liveRecommendation?.let { rec ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = colors.terracotta,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Est. clothing: ${rec.recommendedSize} · ${rec.basis}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.ink
                            )
                        }
                    }
                }
            }

            // Clothing size field (auto-generated from height/weight, editable anytime)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = clothingText,
                    onValueChange = {
                        clothingText = it
                        clothingManuallyEdited = it.isNotBlank()
                        clothingAutoFilled = false
                    },
                    label = {
                        Text(
                            if (clothingAutoFilled) "Clothing size (auto-recommended)"
                            else "Clothing size"
                        )
                    },
                    placeholder = {
                        Text(snapshot.latestClothing?.value?.let { "prev $it" } ?: "e.g. 4T, S (6-7)")
                    },
                    trailingIcon = {
                        if (clothingAutoFilled) {
                            InfoPill(
                                text = "Auto",
                                containerColor = colors.terracottaSoft,
                                contentColor = colors.terracotta,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        } else if (liveRecommendation != null && clothingText != liveRecommendation.recommendedSize) {
                            TextButton(
                                onClick = {
                                    clothingText = liveRecommendation.recommendedSize
                                    clothingAutoFilled = true
                                    clothingManuallyEdited = false
                                }
                            ) {
                                Text("Use ${liveRecommendation.recommendedSize}", color = colors.terracotta)
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ClothingSizeEstimator.quickClothingChips.forEach { chip ->
                        FilterChip(
                            selected = clothingText.equals(chip, ignoreCase = true),
                            onClick = {
                                clothingText = chip
                                clothingManuallyEdited = true
                                clothingAutoFilled = false
                            },
                            label = { Text(chip, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.terracottaSoft,
                                selectedLabelColor = colors.terracotta
                            )
                        )
                    }
                }
            }

            // Shoe size field + quick chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = shoeText,
                    onValueChange = { shoeText = it },
                    label = { Text("Shoe size") },
                    placeholder = { Text(snapshot.latestShoe?.value?.let { "prev $it" } ?: "e.g. 10C, 1Y") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ClothingSizeEstimator.quickShoeChips.forEach { chip ->
                        FilterChip(
                            selected = shoeText.equals(chip, ignoreCase = true),
                            onClick = { shoeText = chip },
                            label = { Text(chip, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.terracottaSoft,
                                selectedLabelColor = colors.terracotta
                            )
                        )
                    }
                }
            }

            // Next purchase spec (pinned on Home card)
            OutlinedTextField(
                value = nextBuyText,
                onValueChange = { nextBuyText = it },
                label = { Text("Next purchase spec (pins to home)") },
                placeholder = { Text("e.g. next: rain boots size 11C, max \$35") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Free-text note
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Note") },
                placeholder = { Text("Doctor checkup, brand fit note, etc.") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    onSave(
                        existingEntry?.id,
                        snapshot.child.id,
                        date.toString(),
                        parsedHeightIn,
                        parsedWeightLb,
                        parsedInseamIn,
                        clothingText.trim().takeIf { it.isNotEmpty() },
                        clothingAutoFilled,
                        shoeText.trim().takeIf { it.isNotEmpty() },
                        noteText.trim().takeIf { it.isNotEmpty() },
                        nextBuyText.trim().takeIf { it.isNotEmpty() },
                        existingEntry?.nextPurchaseCompleted ?: false
                    )
                },
                enabled = hasAnyContent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.terracotta)
            ) {
                Text(
                    text = if (existingEntry == null) "Save entry" else "Update entry",
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
