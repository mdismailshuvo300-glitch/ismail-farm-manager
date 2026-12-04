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
import androidx.compose.material.icons.filled.Egg
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BirdType
import com.example.data.model.EggRecord
import com.example.data.model.FeedActionType
import com.example.data.model.FeedLog
import com.example.data.model.FeedStock
import com.example.i18n.LocalStrings
import com.example.ui.components.BarChartEntry
import com.example.ui.components.BirdTypeSelector
import com.example.ui.components.DualBarChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FarmKpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.Formatters
import com.example.viewmodel.FarmUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun EggsAndFeedScreen(
    uiState: FarmUiState,
    lowFeedThresholdKg: Double,
    initialTab: Int = 0,
    onAddEggRecord: (BirdType, Int, Int, String) -> Unit,
    onDeleteEggRecord: (String) -> Unit,
    onBuyFeed: (String, Double, Double, String) -> Unit,
    onUseFeed: (String, Double, BirdType, String) -> Unit,
    onNavigateToSales: () -> Unit
) {
    val s = LocalStrings.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var showCollectEggDialog by remember { mutableStateOf(false) }
    var showBuyFeedDialog by remember { mutableStateOf(false) }
    var showUseFeedDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) showCollectEggDialog = true else showBuyFeedDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("eggs_feed_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("tab_eggs")
                ) {
                    Text(s.eggProduction)
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("tab_feed")
                ) {
                    Text(s.feedManagement)
                }
            }

            if (selectedTab == 0) {
                EggProductionTab(
                    uiState = uiState,
                    onOpenCollectDialog = { showCollectEggDialog = true },
                    onDeleteEggRecord = onDeleteEggRecord,
                    onSellEggs = onNavigateToSales
                )
            } else {
                FeedManagementTab(
                    uiState = uiState,
                    lowFeedThresholdKg = lowFeedThresholdKg,
                    onOpenBuyDialog = { showBuyFeedDialog = true },
                    onOpenUseDialog = { showUseFeedDialog = true }
                )
            }
        }
    }

    if (showCollectEggDialog) {
        CollectEggsDialog(
            onDismiss = { showCollectEggDialog = false },
            onSave = { bird, good, damaged, notes ->
                onAddEggRecord(bird, good, damaged, notes)
                showCollectEggDialog = false
            }
        )
    }

    if (showBuyFeedDialog) {
        BuyFeedDialog(
            onDismiss = { showBuyFeedDialog = false },
            onSave = { name, kg, price, supplier ->
                onBuyFeed(name, kg, price, supplier)
                showBuyFeedDialog = false
            }
        )
    }

    if (showUseFeedDialog) {
        UseFeedDialog(
            stocks = uiState.feedStocks,
            onDismiss = { showUseFeedDialog = false },
            onSave = { stockId, kg, bird, notes ->
                onUseFeed(stockId, kg, bird, notes)
                showUseFeedDialog = false
            }
        )
    }
}

@Composable
private fun EggProductionTab(
    uiState: FarmUiState,
    onOpenCollectDialog: () -> Unit,
    onDeleteEggRecord: (String) -> Unit,
    onSellEggs: () -> Unit
) {
    val s = LocalStrings.current
    var showMonthly by remember { mutableStateOf(false) }

    val chartEntries = remember(uiState.eggRecords, showMonthly, s.weekPrefix, s.localeTag) {
        buildEggChartEntries(uiState.eggRecords, showMonthly, s.weekPrefix, s.localeTag)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FarmKpiCard(
                    title = s.chickenEggs,
                    value = Formatters.formatInt(uiState.chickenEggsToday),
                    subtitle = s.today,
                    icon = Icons.Default.Egg,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                FarmKpiCard(
                    title = s.duckEggs,
                    value = Formatters.formatInt(uiState.duckEggsToday),
                    subtitle = s.today,
                    icon = Icons.Default.Egg,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpenCollectDialog,
                    modifier = Modifier.weight(1f).testTag("collect_eggs_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(s.collectEggs, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onSellEggs,
                    modifier = Modifier.testTag("egg_sell_btn")
                ) {
                    Icon(Icons.Default.PointOfSale, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(s.eggSalesLink)
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (showMonthly) s.monthlyReport else s.weeklyReport,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = !showMonthly,
                                onClick = { showMonthly = false },
                                label = { Text(s.weeklyReport) }
                            )
                            FilterChip(
                                selected = showMonthly,
                                onClick = { showMonthly = true },
                                label = { Text(s.monthlyReport) }
                            )
                        }
                    }
                    DualBarChart(
                        entries = chartEntries,
                        primaryLabel = s.chickenEggs,
                        secondaryLabel = s.duckEggs
                    )
                }
            }
        }

        if (uiState.eggRecords.isEmpty()) {
            item {
                EmptyStateCard(icon = Icons.Default.Egg, message = s.noEggRecords)
            }
        } else {
            items(uiState.eggRecords, key = { it.id }) { rec ->
                EggRecordRow(rec = rec, onDelete = { onDeleteEggRecord(rec.id) })
            }
        }
    }
}

@Composable
private fun EggRecordRow(rec: EggRecord, onDelete: () -> Unit) {
    val s = LocalStrings.current
    val birdLabel = if (rec.parsedBirdType == BirdType.CHICKEN) s.chickenEggs else s.duckEggs
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(birdLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${s.goodEggs}: ${rec.goodCount}  •  ${s.damagedEggs}: ${rec.damagedCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = Formatters.formatDate(rec.eventTimestampMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${rec.totalCount}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = s.delete)
            }
        }
    }
}

@Composable
private fun FeedManagementTab(
    uiState: FarmUiState,
    lowFeedThresholdKg: Double,
    onOpenBuyDialog: () -> Unit,
    onOpenUseDialog: () -> Unit
) {
    val s = LocalStrings.current
    val totalFeedExpense = remember(uiState.feedLogs) {
        uiState.feedLogs.filter { it.parsedActionType == FeedActionType.PURCHASE }.sumOf { it.totalCost }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (uiState.lowStockItems.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = WarningAmberContainer)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = WarningAmber)
                        Text(
                            text = "${s.lowStockAlert} (${uiState.lowStockItems.joinToString { "${it.feedName}: ${Formatters.formatKg(it.remainingKg)}" }})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF78350F)
                        )
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FarmKpiCard(
                    title = s.feedStockBalance,
                    value = Formatters.formatKg(uiState.totalFeedStockKg),
                    subtitle = "${uiState.feedStocks.size} ${s.feedTypesSuffix}",
                    icon = Icons.Default.Grain,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                FarmKpiCard(
                    title = s.feedExpenses,
                    value = Formatters.formatTaka(totalFeedExpense),
                    subtitle = "${s.totalFeedUsed}: ${Formatters.formatKg(uiState.totalFeedUsedKg)}",
                    icon = Icons.Default.ShoppingCart,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onOpenBuyDialog,
                    modifier = Modifier.weight(1f).testTag("buy_feed_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(s.buyFeed)
                }
                FilledTonalButton(
                    onClick = onOpenUseDialog,
                    enabled = uiState.feedStocks.any { it.remainingKg > 0.0 },
                    modifier = Modifier.weight(1f).testTag("use_feed_btn")
                ) {
                    Icon(Icons.Default.Grain, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(s.useFeed)
                }
            }
        }

        if (uiState.feedStocks.isNotEmpty()) {
            item { SectionHeader(title = s.feedStockBalance) }
            items(uiState.feedStocks, key = { "stock_${it.id}" }) { stock ->
                FeedStockRow(stock = stock, threshold = lowFeedThresholdKg)
            }
        }

        if (uiState.feedLogs.isEmpty()) {
            item { EmptyStateCard(icon = Icons.Default.Grain, message = s.noFeedRecords) }
        } else {
            item { SectionHeader(title = s.feedManagement) }
            items(uiState.feedLogs, key = { "log_${it.id}" }) { log ->
                FeedLogRow(log = log)
            }
        }
    }
}

@Composable
private fun FeedStockRow(stock: FeedStock, threshold: Double) {
    val s = LocalStrings.current
    val isLow = stock.remainingKg <= threshold
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stock.feedName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (stock.lastPricePerKg > 0.0) {
                    Text(
                        text = "${s.pricePerKg}: ${Formatters.formatTaka(stock.lastPricePerKg)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                color = if (isLow) WarningAmberContainer else MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = Formatters.formatKg(stock.remainingKg),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isLow) WarningAmber else MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun FeedLogRow(log: FeedLog) {
    val s = LocalStrings.current
    val isPurchase = log.parsedActionType == FeedActionType.PURCHASE
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "${if (isPurchase) s.buyFeed else s.useFeed} • ${log.feedName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (log.supplierOrNotes.isNotBlank()) {
                    Text(
                        text = log.supplierOrNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = Formatters.formatDate(log.eventTimestampMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (isPurchase) "+" else "-"}${Formatters.formatKg(log.quantityKg)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isPurchase) ProfitGreen else LossRed
                )
                if (log.totalCost > 0.0) {
                    Text(
                        text = Formatters.formatTaka(log.totalCost),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun CollectEggsDialog(
    onDismiss: () -> Unit,
    onSave: (BirdType, Int, Int, String) -> Unit
) {
    val s = LocalStrings.current
    var birdType by remember { mutableStateOf(BirdType.CHICKEN) }
    var goodText by remember { mutableStateOf("") }
    var damagedText by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }

    val good = goodText.toIntOrNull() ?: 0
    val damaged = damagedText.toIntOrNull() ?: 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.collectEggs) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BirdTypeSelector(selected = birdType, onSelect = { birdType = it })
                OutlinedTextField(
                    value = goodText,
                    onValueChange = { goodText = it.filter { c -> c.isDigit() } },
                    label = { Text(s.goodEggs) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("egg_good_input")
                )
                OutlinedTextField(
                    value = damagedText,
                    onValueChange = { damagedText = it.filter { c -> c.isDigit() } },
                    label = { Text(s.damagedEggs) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("egg_damaged_input")
                )
                Text(
                    text = "${s.totalEggs}: ${good + damaged}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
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
                onClick = { if (good + damaged > 0) onSave(birdType, good, damaged, notes) },
                enabled = good + damaged > 0,
                modifier = Modifier.testTag("egg_save_btn")
            ) {
                Text(s.save)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

@Composable
private fun BuyFeedDialog(
    onDismiss: () -> Unit,
    onSave: (String, Double, Double, String) -> Unit
) {
    val s = LocalStrings.current
    var feedName by remember { mutableStateOf(s.defaultFeedName) }
    var kgText by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var supplier by remember { mutableStateOf("") }

    val kg = kgText.toDoubleOrNull() ?: 0.0
    val price = priceText.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.buyFeed) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = feedName,
                    onValueChange = { feedName = it },
                    label = { Text(s.feedName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("feed_name_input")
                )
                OutlinedTextField(
                    value = kgText,
                    onValueChange = { kgText = it },
                    label = { Text(s.quantityKg) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("feed_kg_input")
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text(s.pricePerKg) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("feed_price_input")
                )
                Text(
                    text = "${s.totalCost}: ${Formatters.formatTaka(kg * price)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = supplier,
                    onValueChange = { supplier = it },
                    label = { Text(s.supplier) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (feedName.isNotBlank() && kg > 0.0) onSave(feedName, kg, price, supplier) },
                enabled = feedName.isNotBlank() && kg > 0.0,
                modifier = Modifier.testTag("feed_buy_save_btn")
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UseFeedDialog(
    stocks: List<FeedStock>,
    onDismiss: () -> Unit,
    onSave: (String, Double, BirdType, String) -> Unit
) {
    val s = LocalStrings.current
    var expanded by remember { mutableStateOf(false) }
    var selectedStock by remember(stocks) { mutableStateOf(stocks.firstOrNull { it.remainingKg > 0 } ?: stocks.firstOrNull()) }
    var kgText by remember { mutableStateOf("") }
    var birdType by remember { mutableStateOf(BirdType.CHICKEN) }
    var notes by remember { mutableStateOf("") }
    val kg = kgText.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.useFeed) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(
                        value = selectedStock?.let { "${it.feedName} (${Formatters.formatKg(it.remainingKg)})" } ?: "-",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(s.feedName) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        stocks.forEach { st ->
                            DropdownMenuItem(
                                text = { Text("${st.feedName} (${Formatters.formatKg(st.remainingKg)})") },
                                onClick = {
                                    selectedStock = st
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                BirdTypeSelector(selected = birdType, onSelect = { birdType = it })
                OutlinedTextField(
                    value = kgText,
                    onValueChange = { kgText = it },
                    label = { Text(s.quantityKg) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("use_feed_kg_input")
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
                onClick = { selectedStock?.let { if (kg > 0.0) onSave(it.id, kg, birdType, notes) } },
                enabled = selectedStock != null && kg > 0.0,
                modifier = Modifier.testTag("use_feed_save_btn")
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

private fun buildEggChartEntries(
    records: List<EggRecord>,
    monthly: Boolean,
    weekPrefix: String = "W",
    localeTag: String = "en"
): List<BarChartEntry> {
    val cal = Calendar.getInstance()
    return if (!monthly) {
        val dayFmt = SimpleDateFormat("EEE", Locale.forLanguageTag(localeTag))
        (6 downTo 0).map { daysAgo ->
            cal.timeInMillis = System.currentTimeMillis()
            cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
            val targetMillis = cal.timeInMillis
            val dayEggs = records.filter { Formatters.isSameDay(it.eventTimestampMs, targetMillis) }
            val cEggs = dayEggs.filter { it.parsedBirdType == BirdType.CHICKEN }.sumOf { it.totalCount }.toFloat()
            val dEggs = dayEggs.filter { it.parsedBirdType == BirdType.DUCK }.sumOf { it.totalCount }.toFloat()
            BarChartEntry(dayFmt.format(Date(targetMillis)), cEggs, dEggs)
        }
    } else {
        (3 downTo 0).map { weekOffset ->
            val end = Formatters.daysAgoMillis(weekOffset * 7 - 1)
            val start = Formatters.daysAgoMillis((weekOffset + 1) * 7 - 1)
            val weekEggs = records.filter { it.eventTimestampMs in start..end }
            val cEggs = weekEggs.filter { it.parsedBirdType == BirdType.CHICKEN }.sumOf { it.totalCount }.toFloat()
            val dEggs = weekEggs.filter { it.parsedBirdType == BirdType.DUCK }.sumOf { it.totalCount }.toFloat()
            BarChartEntry("$weekPrefix${4 - weekOffset}", cEggs, dEggs)
        }
    }
}
