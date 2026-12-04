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
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.SaleItemType
import com.example.data.local.SaleRecordEntity
import com.example.i18n.LocalStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FarmKpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen
import com.example.util.Formatters
import com.example.viewmodel.FarmUiState

@Composable
fun SalesScreen(
    uiState: FarmUiState,
    maskBalances: Boolean,
    onAddSale: (SaleItemType, String, String, Int, Double, Double, String) -> Unit,
    onCollectDue: (Long, Double) -> Unit,
    onDeleteSale: (Long) -> Unit
) {
    val s = LocalStrings.current
    var showDueOnly by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showNewSaleDialog by remember { mutableStateOf(false) }
    var collectDueSale by remember { mutableStateOf<SaleRecordEntity?>(null) }

    val filteredSales = remember(uiState.sales, showDueOnly, query) {
        uiState.sales.filter { sale ->
            val matchesDue = !showDueOnly || sale.dueAmount > 0.01
            val q = query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                sale.customerName.lowercase().contains(q) ||
                sale.customerPhone.lowercase().contains(q)
            matchesDue && matchesQuery
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewSaleDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("sales_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = s.newSale)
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
                SectionHeader(title = s.salesManagement)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FarmKpiCard(
                        title = s.totalSales,
                        value = Formatters.formatTaka(uiState.totalSalesAmount, maskBalances),
                        subtitle = "${uiState.sales.size}",
                        icon = Icons.Default.PointOfSale,
                        accentColor = ProfitGreen,
                        modifier = Modifier.weight(1f)
                    )
                    FarmKpiCard(
                        title = s.duePayments,
                        value = Formatters.formatTaka(uiState.totalDueReceivable, maskBalances),
                        subtitle = "${uiState.sales.count { it.dueAmount > 0.01 }}",
                        icon = Icons.Default.Payments,
                        accentColor = LossRed,
                        valueColor = if (uiState.totalDueReceivable > 0) LossRed else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(s.searchCustomer) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = s.search) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showDueOnly,
                        onClick = { showDueOnly = false },
                        label = { Text(s.allSales) }
                    )
                    FilterChip(
                        selected = showDueOnly,
                        onClick = { showDueOnly = true },
                        label = { Text(s.duePayments) }
                    )
                }
            }

            if (filteredSales.isEmpty()) {
                item { EmptyStateCard(icon = Icons.Default.PointOfSale, message = s.noSalesRecords) }
            } else {
                items(filteredSales, key = { it.id }) { sale ->
                    SaleRecordRow(
                        sale = sale,
                        maskBalances = maskBalances,
                        onCollectDue = { collectDueSale = sale },
                        onDelete = { onDeleteSale(sale.id) }
                    )
                }
            }
        }
    }

    if (showNewSaleDialog) {
        NewSaleDialog(
            onDismiss = { showNewSaleDialog = false },
            onSave = { itemType, name, phone, qty, unitPrice, paid, notes ->
                onAddSale(itemType, name, phone, qty, unitPrice, paid, notes)
                showNewSaleDialog = false
            }
        )
    }

    collectDueSale?.let { target ->
        CollectDueDialog(
            sale = target,
            onDismiss = { collectDueSale = null },
            onConfirm = { amount ->
                onCollectDue(target.id, amount)
                collectDueSale = null
            }
        )
    }
}

@Composable
private fun SaleRecordRow(
    sale: SaleRecordEntity,
    maskBalances: Boolean,
    onCollectDue: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalStrings.current
    val itemLabel = when (sale.itemType) {
        SaleItemType.CHICKEN_EGG -> s.chickenEggs
        SaleItemType.DUCK_EGG -> s.duckEggs
        SaleItemType.CHICKEN -> s.chickens
        SaleItemType.DUCK -> s.ducks
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$itemLabel × ${sale.quantity}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = listOf(sale.customerName, sale.customerPhone).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = Formatters.formatTaka(sale.totalAmount, maskBalances),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ProfitGreen
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = s.delete)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${Formatters.formatDate(sale.timestamp)} • ${s.amountPaid}: ${Formatters.formatTaka(sale.paidAmount, maskBalances)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (sale.dueAmount > 0.01) {
                    Button(
                        onClick = onCollectDue,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("${s.collectDue} (${Formatters.formatTaka(sale.dueAmount)})", style = MaterialTheme.typography.labelSmall)
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = s.paidInFull,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NewSaleDialog(
    onDismiss: () -> Unit,
    onSave: (SaleItemType, String, String, Int, Double, Double, String) -> Unit
) {
    val s = LocalStrings.current
    var itemType by remember { mutableStateOf(SaleItemType.CHICKEN_EGG) }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("") }
    var unitPriceText by remember { mutableStateOf("") }
    var paidText by remember { mutableStateOf("") }
    var paidEditedManually by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    val qty = qtyText.toIntOrNull() ?: 0
    val unitPrice = unitPriceText.toDoubleOrNull() ?: 0.0
    val total = qty * unitPrice
    val paid = if (paidEditedManually) (paidText.toDoubleOrNull() ?: 0.0) else total
    val due = (total - paid).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.newSale) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(SaleItemType.CHICKEN_EGG to s.chickenEggs, SaleItemType.DUCK_EGG to s.duckEggs).forEach { (type, label) ->
                        FilterChip(
                            selected = itemType == type,
                            onClick = { itemType = type },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(SaleItemType.CHICKEN to s.chickens, SaleItemType.DUCK to s.ducks).forEach { (type, label) ->
                        FilterChip(
                            selected = itemType == type,
                            onClick = { itemType = type },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text(s.customerName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sale_customer_name")
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text(s.customerPhone) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sale_customer_phone")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { c -> c.isDigit() } },
                        label = { Text(s.quantity) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("sale_qty_input")
                    )
                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = { unitPriceText = it },
                        label = { Text(s.unitPrice) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("sale_unit_price_input")
                    )
                }
                OutlinedTextField(
                    value = if (paidEditedManually) paidText else if (total > 0) total.toString() else "",
                    onValueChange = {
                        paidEditedManually = true
                        paidText = it
                    },
                    label = { Text(s.amountPaid) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sale_paid_input")
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${s.totalAmount}: ${Formatters.formatTaka(total)}", fontWeight = FontWeight.Bold)
                        Text(
                            "${s.dueAmount}: ${Formatters.formatTaka(due)}",
                            fontWeight = FontWeight.Bold,
                            color = if (due > 0) LossRed else ProfitGreen
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(s.reasonOrNotes) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (qty > 0) onSave(itemType, customerName, customerPhone, qty, unitPrice, paid, notes) },
                enabled = qty > 0,
                modifier = Modifier.testTag("sale_save_btn")
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

@Composable
private fun CollectDueDialog(
    sale: SaleRecordEntity,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    val s = LocalStrings.current
    var amountText by remember(sale) { mutableStateOf(sale.dueAmount.toString()) }
    val amount = amountText.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.collectDue) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${sale.customerName} • ${s.dueAmount}: ${Formatters.formatTaka(sale.dueAmount)}")
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(s.amountPaid) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { if (amount > 0.0) onConfirm(amount) }, enabled = amount > 0.0) {
                Text(s.confirm)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
