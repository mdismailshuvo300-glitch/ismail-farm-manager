package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Egg
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.UserProfile
import com.example.i18n.LocalStrings
import com.example.ui.components.FarmKpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.Formatters
import com.example.viewmodel.FarmUiState
import java.io.File

@Composable
fun DashboardScreen(
    user: UserProfile,
    uiState: FarmUiState,
    maskBalances: Boolean,
    onOpenNotifications: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenMedicine: () -> Unit,
    onQuickCollectEggs: () -> Unit,
    onQuickNewSale: () -> Unit,
    onQuickUseFeed: () -> Unit,
    onQuickAddExpense: () -> Unit
) {
    val s = LocalStrings.current
    val isProfit = uiState.totalProfitOrLoss >= 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Farm Header Card
        item {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_farm_banner),
                        contentDescription = user.farmName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xCC081C15),
                                        Color(0x991B4332),
                                        Color(0xE6081C15)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val logoPath = user.farmLogoPath
                            if (!logoPath.isNullOrBlank() && File(logoPath).exists()) {
                                AsyncImage(
                                    model = File(logoPath),
                                    contentDescription = user.farmName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_farm_crest),
                                    contentDescription = user.farmName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.farmName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = user.fullName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD8F3DC),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onOpenNotifications,
                                modifier = Modifier.testTag("dashboard_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (uiState.unreadNotificationsCount > 0) {
                                            Badge {
                                                Text("${uiState.unreadNotificationsCount}")
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Notifications,
                                        contentDescription = s.notifications,
                                        tint = Color(0xFFE6B84C)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (uiState.isOnline) Color(0x3374C69D) else Color(0x33E6B84C),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (uiState.isOnline) Icons.Default.CloudQueue else Icons.Default.CloudOff,
                                        contentDescription = null,
                                        tint = if (uiState.isOnline) Color(0xFF74C69D) else Color(0xFFE6B84C),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (uiState.isOnline) s.onlineLabel else s.offlineLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                            Surface(
                                color = Color(0x33FFFFFF),
                                shape = MaterialTheme.shapes.small
                            ) {
                                val syncLabel = if (uiState.isOnline && uiState.pendingSyncCount == 0) {
                                    s.cloudSyncedNotice
                                } else {
                                    "${s.cloudOfflineQueuedNotice} (${uiState.pendingSyncCount})"
                                }
                                Text(
                                    text = syncLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD8F3DC),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Alert Banner when actionable items exist
        if (uiState.lowStockItems.isNotEmpty() || uiState.upcomingVaccinesCount > 0 || uiState.totalDueReceivable > 0.0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WarningAmberContainer),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenNotifications() }
                        .testTag("dashboard_alert_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = WarningAmber)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.alertsCenter,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF451A03)
                            )
                            val parts = buildList {
                                if (uiState.lowStockItems.isNotEmpty()) add("${s.lowStockAlert} (${uiState.lowStockItems.size})")
                                if (uiState.upcomingVaccinesCount > 0) add("${s.upcomingReminders} (${uiState.upcomingVaccinesCount})")
                                if (uiState.totalDueReceivable > 0.0) add("${s.duePayments}: ${Formatters.formatTaka(uiState.totalDueReceivable, maskBalances)}")
                            }
                            Text(
                                text = parts.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF78350F)
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Strip
        item {
            SectionHeader(title = s.quickActions)
            Spacer(Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    QuickActionChip(s.collectEggs, Icons.Default.Egg, "quick_collect_eggs", onQuickCollectEggs)
                }
                item {
                    QuickActionChip(s.newSale, Icons.Default.PointOfSale, "quick_new_sale", onQuickNewSale)
                }
                item {
                    QuickActionChip(s.useFeed, Icons.Default.Grain, "quick_use_feed", onQuickUseFeed)
                }
                item {
                    QuickActionChip(s.addExpense, Icons.Default.ReceiptLong, "quick_add_expense", onQuickAddExpense)
                }
                item {
                    QuickActionChip(s.medicineAndVaccination, Icons.Default.MedicalServices, "quick_medicine", onOpenMedicine)
                }
                item {
                    QuickActionChip(s.reports, Icons.Default.Assessment, "quick_reports", onOpenReports)
                }
            }
        }

        // 8 Required KPI Cards in Adaptive Grid
        item {
            SectionHeader(title = s.dashboard)
            Spacer(Modifier.height(10.dp))
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = if (maxWidth >= 600.dp) 4 else 2
                val items = listOf(
                    KpiSpec(
                        title = s.totalChickens,
                        value = Formatters.formatInt(uiState.totalChickens),
                        subtitle = s.chickens,
                        icon = Icons.Default.Pets,
                        accent = MaterialTheme.colorScheme.primary
                    ),
                    KpiSpec(
                        title = s.totalDucks,
                        value = Formatters.formatInt(uiState.totalDucks),
                        subtitle = s.ducks,
                        icon = Icons.Default.Pets,
                        accent = MaterialTheme.colorScheme.secondary
                    ),
                    KpiSpec(
                        title = s.totalEggsToday,
                        value = Formatters.formatInt(uiState.totalEggsToday),
                        subtitle = "${uiState.chickenEggsToday} / ${uiState.duckEggsToday}",
                        icon = Icons.Default.Egg,
                        accent = MaterialTheme.colorScheme.secondary
                    ),
                    KpiSpec(
                        title = s.totalFeedUsed,
                        value = Formatters.formatKg(uiState.totalFeedUsedKg),
                        subtitle = "${s.feedStockBalance}: ${Formatters.formatKg(uiState.totalFeedStockKg)}",
                        icon = Icons.Default.Grain,
                        accent = MaterialTheme.colorScheme.tertiary
                    ),
                    KpiSpec(
                        title = s.totalSales,
                        value = Formatters.formatTaka(uiState.totalSalesAmount, maskBalances),
                        subtitle = "${s.dueAmount}: ${Formatters.formatTaka(uiState.totalDueReceivable, maskBalances)}",
                        icon = Icons.Default.PointOfSale,
                        accent = MaterialTheme.colorScheme.primary
                    ),
                    KpiSpec(
                        title = s.todayIncome,
                        value = Formatters.formatTaka(uiState.todayIncome, maskBalances),
                        subtitle = s.today,
                        icon = Icons.Default.AccountBalanceWallet,
                        accent = ProfitGreen,
                        valueColor = ProfitGreen
                    ),
                    KpiSpec(
                        title = s.todayExpenses,
                        value = Formatters.formatTaka(uiState.todayExpenses, maskBalances),
                        subtitle = s.today,
                        icon = Icons.Default.ReceiptLong,
                        accent = LossRed,
                        valueColor = LossRed
                    ),
                    KpiSpec(
                        title = s.totalProfitLoss,
                        value = Formatters.formatTaka(uiState.totalProfitOrLoss, maskBalances),
                        subtitle = if (isProfit) s.netProfit else s.netLoss,
                        icon = if (isProfit) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                        accent = if (isProfit) ProfitGreen else LossRed,
                        valueColor = if (isProfit) ProfitGreen else LossRed
                    )
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items.chunked(columns).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { spec ->
                                FarmKpiCard(
                                    title = spec.title,
                                    value = spec.value,
                                    subtitle = spec.subtitle,
                                    icon = spec.icon,
                                    accentColor = spec.accent,
                                    valueColor = spec.valueColor ?: MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class KpiSpec(
    val title: String,
    val value: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val valueColor: Color? = null
)

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp)) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            leadingIconContentColor = MaterialTheme.colorScheme.primary
        ),
        modifier = Modifier.testTag(tag)
    )
}
