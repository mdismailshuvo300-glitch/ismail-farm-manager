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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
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
import com.example.data.model.PoultryEvent
import com.example.data.model.PoultryEventType
import com.example.i18n.LocalStrings
import com.example.ui.components.BirdTypeSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FarmKpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen
import com.example.util.Formatters
import com.example.viewmodel.FarmUiState

@Composable
fun PoultryScreen(
    uiState: FarmUiState,
    onAddEvent: (BirdType, PoultryEventType, Int, Double, String, String) -> Unit,
    onDeleteEvent: (String) -> Unit
) {
    val s = LocalStrings.current
    var filterBird by remember { mutableStateOf<BirdType?>(null) }
    var dialogType by remember { mutableStateOf<PoultryEventType?>(null) }

    val filteredEvents = remember(uiState.poultryEvents, filterBird) {
        if (filterBird == null) uiState.poultryEvents else uiState.poultryEvents.filter { it.parsedBirdType == filterBird }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { dialogType = PoultryEventType.PURCHASE },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("poultry_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = s.addPurchase)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(title = s.poultryManagement)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FarmKpiCard(
                        title = s.totalChickens,
                        value = Formatters.formatInt(uiState.totalChickens),
                        subtitle = s.currentFlock,
                        icon = Icons.Default.Pets,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    FarmKpiCard(
                        title = s.totalDucks,
                        value = Formatters.formatInt(uiState.totalDucks),
                        subtitle = s.currentFlock,
                        icon = Icons.Default.Pets,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { dialogType = PoultryEventType.PURCHASE },
                        modifier = Modifier.weight(1f).testTag("poultry_purchase_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(s.purchase, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { dialogType = PoultryEventType.DEATH_LOSS },
                        modifier = Modifier.weight(1f).testTag("poultry_loss_btn")
                    ) {
                        Icon(Icons.Default.RemoveCircleOutline, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(s.deathLoss, maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { dialogType = PoultryEventType.SALE },
                        modifier = Modifier.weight(1f).testTag("poultry_sale_btn")
                    ) {
                        Icon(Icons.Default.Sell, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(s.sold, maxLines = 1)
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterBird == null,
                        onClick = { filterBird = null },
                        label = { Text(s.allBirds) }
                    )
                    FilterChip(
                        selected = filterBird == BirdType.CHICKEN,
                        onClick = { filterBird = BirdType.CHICKEN },
                        label = { Text(s.chickens) }
                    )
                    FilterChip(
                        selected = filterBird == BirdType.DUCK,
                        onClick = { filterBird = BirdType.DUCK },
                        label = { Text(s.ducks) }
                    )
                }
            }

            if (filteredEvents.isEmpty()) {
                item {
                    EmptyStateCard(icon = Icons.Default.Pets, message = s.noPoultryRecords)
                }
            } else {
                items(filteredEvents, key = { it.id }) { event ->
                    PoultryEventRow(event = event, onDelete = { onDeleteEvent(event.id) })
                }
            }
        }
    }

    val activeDialog = dialogType
    if (activeDialog != null) {
        PoultryEventDialog(
            eventType = activeDialog,
            onDismiss = { dialogType = null },
            onSave = { bird, qty, unitCost, batch, notes ->
                onAddEvent(bird, activeDialog, qty, unitCost, batch, notes)
                dialogType = null
            }
        )
    }
}

@Composable
private fun PoultryEventRow(event: PoultryEvent, onDelete: () -> Unit) {
    val s = LocalStrings.current
    val birdLabel = if (event.parsedBirdType == BirdType.CHICKEN) s.chickens else s.ducks
    val typeLabel = when (event.parsedEventType) {
        PoultryEventType.PURCHASE -> s.purchase
        PoultryEventType.DEATH_LOSS -> s.deathLoss
        PoultryEventType.SALE -> s.sold
    }
    val deltaColor = when (event.parsedEventType) {
        PoultryEventType.PURCHASE -> ProfitGreen
        PoultryEventType.DEATH_LOSS -> LossRed
        PoultryEventType.SALE -> MaterialTheme.colorScheme.secondary
    }
    val sign = if (event.parsedEventType == PoultryEventType.PURCHASE) "+" else "-"

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = birdLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (event.breedOrBatch.isNotBlank() || event.notes.isNotBlank()) {
                    Text(
                        text = listOf(event.breedOrBatch, event.notes).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = Formatters.formatDate(event.eventTimestampMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$sign${event.quantity}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = deltaColor
                )
                if (event.totalAmount > 0.0) {
                    Text(
                        text = Formatters.formatTaka(event.totalAmount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = s.delete)
            }
        }
    }
}

@Composable
private fun PoultryEventDialog(
    eventType: PoultryEventType,
    onDismiss: () -> Unit,
    onSave: (BirdType, Int, Double, String, String) -> Unit
) {
    val s = LocalStrings.current
    var birdType by remember { mutableStateOf(BirdType.CHICKEN) }
    var quantityText by remember { mutableStateOf("") }
    var unitCostText by remember { mutableStateOf("") }
    var batchText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }

    val qty = quantityText.toIntOrNull() ?: 0
    val unit = unitCostText.toDoubleOrNull() ?: 0.0
    val total = qty * unit

    val title = when (eventType) {
        PoultryEventType.PURCHASE -> s.addPurchase
        PoultryEventType.DEATH_LOSS -> s.recordLoss
        PoultryEventType.SALE -> s.recordSale
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BirdTypeSelector(selected = birdType, onSelect = { birdType = it })
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it.filter { c -> c.isDigit() } },
                    label = { Text(s.quantity) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("poultry_qty_input")
                )
                if (eventType != PoultryEventType.DEATH_LOSS) {
                    OutlinedTextField(
                        value = unitCostText,
                        onValueChange = { unitCostText = it },
                        label = { Text(s.unitCost) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("poultry_unit_cost_input")
                    )
                    Text(
                        text = "${s.totalCost}: ${Formatters.formatTaka(total)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedTextField(
                    value = batchText,
                    onValueChange = { batchText = it },
                    label = { Text(s.breedOrBatch) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text(s.reasonOrNotes) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (qty > 0) onSave(birdType, qty, unit, batchText, notesText) },
                enabled = qty > 0,
                modifier = Modifier.testTag("poultry_save_button")
            ) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
