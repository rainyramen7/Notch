package com.notch.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.notch.app.data.model.BiologicalSex
import com.notch.app.data.model.ChildEntity
import com.notch.app.domain.UnitFormatter
import com.notch.app.ui.theme.NotchTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChildProfileDialog(
    existingChild: ChildEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, birthDateIso: String, sex: BiologicalSex) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val colors = NotchTheme.colors
    var name by remember(existingChild) { mutableStateOf(existingChild?.name ?: "") }
    var birthDate by remember(existingChild) {
        mutableStateOf(
            existingChild?.birthDateIso
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: LocalDate.now().minusYears(2)
        )
    }
    var sex by remember(existingChild) {
        mutableStateOf(existingChild?.biologicalSex ?: BiologicalSex.UNSPECIFIED)
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val initialMillis = birthDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            birthDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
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

    if (confirmDelete && existingChild != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.card,
            title = { Text("Remove ${existingChild.name}?") },
            text = {
                Text(
                    "This marks the profile as removed locally and across synced devices. A local backup is kept before sync.",
                    color = colors.sepia
                )
            },
            confirmButton = {
                TextButton(onClick = onDelete) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = {
            Text(
                text = if (existingChild == null) "Add child profile" else "Edit profile",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.ink
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("First name or nickname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    color = colors.parchment.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, colors.hairline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Birthdate",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.sepia
                            )
                            Text(
                                text = UnitFormatter.formatReadableDate(birthDate.toString()),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.ink
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = "Choose birthdate",
                            tint = colors.terracotta
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Percentile reference curve (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.sepia
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            BiologicalSex.UNSPECIFIED to "Combined",
                            BiologicalSex.FEMALE to "Girl",
                            BiologicalSex.MALE to "Boy"
                        ).forEach { (option, label) ->
                            FilterChip(
                                selected = sex == option,
                                onClick = { sex = option },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colors.terracottaSoft,
                                    selectedLabelColor = colors.terracotta
                                )
                            )
                        }
                    }
                    Text(
                        text = "Only used to refine offline WHO/CDC approximate percentiles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.sepia
                    )
                }

                if (existingChild != null && onDelete != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    TextButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("Remove profile", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), birthDate.toString(), sex) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.terracotta)
            ) {
                Text(if (existingChild == null) "Create" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
