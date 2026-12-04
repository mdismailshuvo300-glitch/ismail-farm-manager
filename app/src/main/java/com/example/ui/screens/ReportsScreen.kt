package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.UserEntity
import com.example.i18n.LocalStrings
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen
import com.example.util.BackupAndExportManager
import com.example.util.Formatters
import com.example.util.ReportSummaryData
import com.example.viewmodel.FarmUiState
import com.example.viewmodel.ReportPeriod
import kotlinx.coroutines.launch

@Composable
fun ReportsScreen(
    user: UserEntity,
    uiState: FarmUiState,
    snackbarHostState: SnackbarHostState,
    computeSummary: (ReportPeriod, String) -> ReportSummaryData
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var period by remember { mutableStateOf(ReportPeriod.MONTHLY) }

    val periodTitle = when (period) {
        ReportPeriod.DAILY -> s.daily
        ReportPeriod.WEEKLY -> s.weekly
        ReportPeriod.MONTHLY -> s.monthly
        ReportPeriod.YEARLY -> s.yearly
    }

    val summary = remember(period, uiState, periodTitle) {
        computeSummary(period, periodTitle)
    }

    val pdfSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        BackupAndExportManager.writePdfReportToStream(
                            outStream = out,
                            farmName = user.farmName,
                            farmerName = user.fullName,
                            summary = summary,
                            sales = uiState.sales,
                            finance = uiState.financeRecords
                        )
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar(s.reportSaved)
                }
            }
        }
    }

    val csvSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val csv = BackupAndExportManager.generateCsvReportString(
                        farmName = user.farmName,
                        farmerName = user.fullName,
                        summary = summary,
                        sales = uiState.sales,
                        finance = uiState.financeRecords,
                        eggs = uiState.eggRecords
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar(s.reportSaved)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = s.reports)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    ReportPeriod.DAILY to s.daily,
                    ReportPeriod.WEEKLY to s.weekly,
                    ReportPeriod.MONTHLY to s.monthly,
                    ReportPeriod.YEARLY to s.yearly
                ).forEach { (p, label) ->
                    FilterChip(
                        selected = period == p,
                        onClick = { period = p },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier.weight(1f).testTag("report_period_${p.name.lowercase()}")
                    )
                }
            }
        }

        // Export Actions
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { pdfSaver.launch("IsmailFarm_${period.name.lowercase()}_report.pdf") },
                    modifier = Modifier.weight(1f).testTag("export_pdf_btn")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(s.exportPdf, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = { csvSaver.launch("IsmailFarm_${period.name.lowercase()}_report.csv") },
                    modifier = Modifier.weight(1f).testTag("export_excel_btn")
                ) {
                    Icon(Icons.Default.TableView, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(s.exportExcel, maxLines = 1)
                }
                IconButton(
                    onClick = {
                        BackupAndExportManager.exportTempFileAndShare(
                            context = context,
                            fileName = "IsmailFarm_${period.name.lowercase()}_report.pdf",
                            mimeType = "application/pdf"
                        ) { out ->
                            BackupAndExportManager.writePdfReportToStream(
                                out, user.farmName, user.fullName, summary, uiState.sales, uiState.financeRecords
                            )
                        }
                    },
                    modifier = Modifier.testTag("share_pdf_btn")
                ) {
                    Icon(Icons.Default.Share, contentDescription = s.exportPdf)
                }
            }
        }

        // Profit & Loss Report Card
        item {
            ReportCard(title = "${s.profitLossSummary} ($periodTitle)") {
                ReportRow(s.totalSales, Formatters.formatTaka(summary.totalSalesAmount))
                ReportRow(s.amountPaid, Formatters.formatTaka(summary.totalCashCollected))
                ReportRow(s.dueAmount, Formatters.formatTaka(summary.totalDueAmount))
                ReportRow(s.extraIncome, Formatters.formatTaka(summary.extraIncomeAmount))
                ReportRow(s.totalIncome, Formatters.formatTaka(summary.totalIncome), ProfitGreen)
                ReportRow(s.totalExpenses, Formatters.formatTaka(summary.totalExpenses), LossRed)
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                val netColor = if (summary.netProfitOrLoss >= 0) ProfitGreen else LossRed
                ReportRow(s.totalProfitLoss, Formatters.formatTaka(summary.netProfitOrLoss), netColor, bold = true)
            }
        }

        // Egg Production Report Card
        item {
            ReportCard(title = "${s.eggSummary} ($periodTitle)") {
                ReportRow(s.chickenEggs, "${summary.chickenEggs}")
                ReportRow(s.duckEggs, "${summary.duckEggs}")
                ReportRow(s.goodEggs, "${summary.goodEggs}", ProfitGreen)
                ReportRow(s.damagedEggs, "${summary.damagedEggs}", LossRed)
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                ReportRow(s.totalEggs, "${summary.chickenEggs + summary.duckEggs}", bold = true)
            }
        }

        // Expense Breakdown Card
        item {
            ReportCard(title = "${s.expenseBreakdown} ($periodTitle)") {
                ReportRow(s.catFeed, Formatters.formatTaka(summary.feedExpense))
                ReportRow(s.catMedicine, Formatters.formatTaka(summary.medicineExpense))
                ReportRow(s.catSalary, Formatters.formatTaka(summary.salaryExpense))
                ReportRow(s.catPoultryPurchase, Formatters.formatTaka(summary.poultryPurchaseExpense))
                ReportRow(s.catOther, Formatters.formatTaka(summary.otherExpense))
            }
        }
    }
}

@Composable
private fun ReportCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun ReportRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}
