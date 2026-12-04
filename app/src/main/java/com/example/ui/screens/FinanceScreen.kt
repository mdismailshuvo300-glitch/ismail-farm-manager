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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.data.model.ExpenseCategory
import com.example.data.model.FinanceRecord
import com.example.i18n.AppStrings
import com.example.i18n.LocalStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FarmKpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen
import com.example.util.Formatters
import com.example.viewmodel.FarmUiState
import kotlin.math.max

@Composable
fun FinanceScreen(
    uiState: FarmUiState,
    maskBalances: Boolean,
    onAddFinance: (Boolean, ExpenseCategory, String, Double, String) -> Unit,
    onDeleteFinance: (String) -> Unit
) {
    val s = LocalStrings.current
    var showDialogIsIncome by remember { mutableStateOf<Boolean?>(null) }
    val isProfit = uiState.totalProfitOrLoss >= 0.0

    val categoryTotals = remember(uiState.financeRecords) {
        ExpenseCategory.entries.associateWith { cat ->
            uiState.financeRecords.filter { !it.income && it.parsedCategory == cat }.sumOf { it.amount }
        }
    }
    val maxCategoryExpense = max(1.0, categoryTotals.values.maxOrNull() ?: 1.0)

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showDialogIsIncome = false },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("finance_add_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = s.addExpense)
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
                SectionHeader(title = s.incomeAndExpense)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FarmKpiCard(
                        title = s.totalIncome,
                        value = Formatters.formatTaka(uiState.totalIncome, maskBalances),
                        subtitle = "${s.todayIncome}: ${Formatters.formatTaka(uiState.todayIncome, maskBalances)}",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = ProfitGreen,
                        valueColor = ProfitGreen,
                        modifier = Modifier.weight(1f)
                    )
                    FarmKpiCard(
                        title = s.totalExpenses,
                        value = Formatters.formatTaka(uiState.totalExpenses, maskBalances),
                        subtitle = "${s.todayExpenses}: ${Formatters.formatTaka(uiState.todayExpenses, maskBalances)}",
                        icon = Icons.Default.ReceiptLong,
                        accentColor = LossRed,
                        valueColor = LossRed,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                FarmKpiCard(
                    title = s.totalProfitLoss,
                    value = Formatters.formatTaka(uiState.totalProfitOrLoss, maskBalances),
                    subtitle = if (isProfit) s.netProfit else s.netLoss,
                    icon = if (isProfit) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                    accentColor = if (isProfit) ProfitGreen else LossRed,
                    valueColor = if (isProfit) ProfitGreen else LossRed,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { showDialogIsIncome = false },
                        modifier = Modifier.weight(1f).testTag("finance_add_expense_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(s.addExpense)
                    }
                    FilledTonalButton(
                        onClick = { showDialogIsIncome = true },
                        modifier = Modifier.weight(1f).testTag("finance_add_income_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(s.addIncome)
                    }
                }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.expenseBreakdown, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        ExpenseCategory.entries.forEach { cat ->
                            val amt = categoryTotals[cat] ?: 0.0
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(categoryLabel(cat, s), style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        Formatters.formatTaka(amt, maskBalances),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (amt / maxCategoryExpense).toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(6.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.financeRecords.isEmpty()) {
                item { EmptyStateCard(icon = Icons.Default.ReceiptLong, message = s.noFinanceRecords) }
            } else {
                items(uiState.financeRecords, key = { it.id }) { rec ->
                    FinanceRow(rec = rec, maskBalances = maskBalances, onDelete = { onDeleteFinance(rec.id) })
                }
            }
        }
    }

    showDialogIsIncome?.let { isIncome ->
        AddFinanceDialog(
            isIncome = isIncome,
            onDismiss = { showDialogIsIncome = null },
            onSave = { cat, title, amt, notes ->
                onAddFinance(isIncome, cat, title, amt, notes)
                showDialogIsIncome = null
            }
        )
    }
}

@Composable
private fun FinanceRow(rec: FinanceRecord, maskBalances: Boolean, onDelete: () -> Unit) {
    val s = LocalStrings.current
    val label = if (rec.income) s.extraIncome else categoryLabel(rec.parsedCategory, s)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(rec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "$label • ${Formatters.formatDate(rec.eventTimestampMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${if (rec.income) "+" else "-"}${Formatters.formatTaka(rec.amount, maskBalances)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (rec.income) ProfitGreen else LossRed
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = s.delete)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFinanceDialog(
    isIncome: Boolean,
    onDismiss: () -> Unit,
    onSave: (ExpenseCategory, String, Double, String) -> Unit
) {
    val s = LocalStrings.current
    var category by remember { mutableStateOf(ExpenseCategory.OTHER) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val amount = amountText.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isIncome) s.addIncome else s.addExpense) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isIncome) {
                    Text(s.expenseCategory, style = MaterialTheme.typography.labelMedium)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ExpenseCategory.entries.chunked(2).forEach { rowCats ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                rowCats.forEach { cat ->
                                    FilterChip(
                                        selected = category == cat,
                                        onClick = { category = cat },
                                        label = { Text(categoryLabel(cat, s), maxLines = 1) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (isIncome) s.extraIncome else s.reasonOrNotes) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("finance_title_input")
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(s.costBdt) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("finance_amount_input")
                )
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
                onClick = { if (title.isNotBlank() && amount > 0.0) onSave(category, title, amount, notes) },
                enabled = title.isNotBlank() && amount > 0.0,
                modifier = Modifier.testTag("finance_save_btn")
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

fun categoryLabel(category: ExpenseCategory, s: AppStrings): String = when (category) {
    ExpenseCategory.FEED -> s.catFeed
    ExpenseCategory.MEDICINE -> s.catMedicine
    ExpenseCategory.SALARY -> s.catSalary
    ExpenseCategory.POULTRY_PURCHASE -> s.catPoultryPurchase
    ExpenseCategory.OTHER -> s.catOther
}
