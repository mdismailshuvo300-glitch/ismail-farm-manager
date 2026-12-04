package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BirdType
import com.example.data.model.MedicineRecordType
import com.example.data.model.MedicineVaccine
import com.example.i18n.LocalStrings
import com.example.ui.components.BirdTypeSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.Formatters
import com.example.viewmodel.FarmUiState

@Composable
fun MedicineScreen(
    uiState: FarmUiState,
    onAddRecord: (MedicineRecordType, String, BirdType, Double, Long?, String) -> Unit,
    onToggleCompleted: (String, Boolean) -> Unit,
    onDeleteRecord: (String) -> Unit
) {
    val s = LocalStrings.current
    var dialogType by remember { mutableStateOf<MedicineRecordType?>(null) }
    var filterType by remember { mutableStateOf<MedicineRecordType?>(null) }

    val filtered = remember(uiState.medicineRecords, filterType) {
        if (filterType == null) uiState.medicineRecords else uiState.medicineRecords.filter { it.parsedRecordType == filterType }
    }
    val upcomingVaccines = remember(uiState.medicineRecords) {
        uiState.medicineRecords.filter { it.parsedRecordType == MedicineRecordType.VACCINATION && !it.completed }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { dialogType = MedicineRecordType.VACCINATION },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("medicine_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = s.scheduleVaccine)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(title = s.medicineAndVaccination)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { dialogType = MedicineRecordType.PURCHASE },
                        modifier = Modifier.weight(1f).testTag("med_buy_btn")
                    ) {
                        Text(s.addMedicinePurchase, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { dialogType = MedicineRecordType.VACCINATION },
                        modifier = Modifier.weight(1f).testTag("med_vaccine_btn")
                    ) {
                        Text(s.scheduleVaccine, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { dialogType = MedicineRecordType.TREATMENT },
                        modifier = Modifier.weight(1f).testTag("med_treatment_btn")
                    ) {
                        Text(s.recordTreatment, maxLines = 1)
                    }
                }
            }

            if (upcomingVaccines.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = WarningAmberContainer)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = WarningAmber)
                            Text(
                                text = "${s.upcomingReminders}: ${upcomingVaccines.size}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = filterType == null, onClick = { filterType = null }, label = { Text(s.allBirds) })
                    FilterChip(selected = filterType == MedicineRecordType.VACCINATION, onClick = { filterType = MedicineRecordType.VACCINATION }, label = { Text(s.upcoming) })
                    FilterChip(selected = filterType == MedicineRecordType.TREATMENT, onClick = { filterType = MedicineRecordType.TREATMENT }, label = { Text(s.recordTreatment) })
                }
            }

            if (filtered.isEmpty()) {
                item { EmptyStateCard(icon = Icons.Default.MedicalServices, message = s.noMedicineRecords) }
            } else {
                items(filtered, key = { it.id }) { item ->
                    MedicineRecordRow(
                        item = item,
                        onToggleCompleted = { onToggleCompleted(item.id, !item.completed) },
                        onDelete = { onDeleteRecord(item.id) }
                    )
                }
            }
        }
    }

    dialogType?.let { type ->
        AddMedicineDialog(
            type = type,
            onDismiss = { dialogType = null },
            onSave = { name, bird, cost, sched, notes ->
                onAddRecord(type, name, bird, cost, sched, notes)
                dialogType = null
            }
        )
    }
}

@Composable
private fun MedicineRecordRow(
    item: MedicineVaccine,
    onToggleCompleted: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStrings.current
    val birdLabel = if (item.parsedTargetBirdType == BirdType.CHICKEN) s.chickens else s.ducks
    val typeLabel = when (item.parsedRecordType) {
        MedicineRecordType.PURCHASE -> s.addMedicinePurchase
        MedicineRecordType.VACCINATION -> s.scheduleVaccine
        MedicineRecordType.TREATMENT -> s.recordTreatment
    }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    imageVector = if (item.parsedRecordType == MedicineRecordType.VACCINATION) Icons.Default.Vaccines else Icons.Default.MedicalServices,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "$typeLabel • $birdLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (item.cost > 0.0) {
                    Text(
                        text = Formatters.formatTaka(item.cost),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = s.delete)
                }
            }
            if (item.dosageOrNotes.isNotBlank()) {
                Text(item.dosageOrNotes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val dateTxt = item.scheduledDateMs?.let { "${s.scheduledDate}: ${Formatters.formatDate(it)}" }
                    ?: Formatters.formatDate(item.eventTimestampMs)
                Text(dateTxt, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                if (item.parsedRecordType != MedicineRecordType.PURCHASE) {
                    if (item.completed) {
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ProfitGreen)
                                Spacer(Modifier.width(4.dp))
                                Text(s.completed, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    } else {
                        Button(
                            onClick = onToggleCompleted,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text(s.markCompleted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddMedicineDialog(
    type: MedicineRecordType,
    onDismiss: () -> Unit,
    onSave: (String, BirdType, Double, Long?, String) -> Unit
) {
    val s = LocalStrings.current
    var name by remember { mutableStateOf("") }
    var birdType by remember { mutableStateOf(BirdType.CHICKEN) }
    var costText by remember { mutableStateOf("") }
    var daysAhead by remember { mutableIntStateOf(3) }
    var notes by remember { mutableStateOf("") }
    val cost = costText.toDoubleOrNull() ?: 0.0

    val title = when (type) {
        MedicineRecordType.PURCHASE -> s.addMedicinePurchase
        MedicineRecordType.VACCINATION -> s.scheduleVaccine
        MedicineRecordType.TREATMENT -> s.recordTreatment
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BirdTypeSelector(selected = birdType, onSelect = { birdType = it })
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (type == MedicineRecordType.VACCINATION) s.vaccineName else s.medicineName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("med_name_input")
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text(s.costBdt) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (type == MedicineRecordType.VACCINATION) {
                    Text(s.scheduledDate, style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            0 to s.today,
                            3 to s.daysLaterFormat.format(3),
                            7 to s.daysLaterFormat.format(7),
                            14 to s.daysLaterFormat.format(14)
                        ).forEach { (d, lbl) ->
                            FilterChip(
                                selected = daysAhead == d,
                                onClick = { daysAhead = d },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(s.dosageNotes) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sched = if (type == MedicineRecordType.VACCINATION) {
                        Formatters.daysAheadMillis(daysAhead)
                    } else null
                    onSave(name, birdType, cost, sched, notes)
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("med_save_btn")
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
