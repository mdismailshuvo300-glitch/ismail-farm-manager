package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Egg
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.FarmNotification
import com.example.data.model.NotificationType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.i18n.LocalStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FarmKpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen
import com.example.util.Formatters
import com.example.viewmodel.FarmUiState

@Composable
fun MoreMenuScreen(
    user: UserProfile,
    isVerifiedAdmin: Boolean,
    unreadNotifications: Int,
    onOpenMedicine: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit
) {
    val s = LocalStrings.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.farmName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            listOf(user.fullName, user.phone, user.email).filter { it.isNotBlank() }.distinct().joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = if (isVerifiedAdmin && user.parsedRole == UserRole.ADMIN) s.roleAdmin else s.roleFarmer,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        item {
            MoreMenuRow(s.medicineAndVaccination, Icons.Default.MedicalServices, null, "menu_medicine", onOpenMedicine)
        }
        item {
            MoreMenuRow(s.reports, Icons.Default.Assessment, null, "menu_reports", onOpenReports)
        }
        item {
            MoreMenuRow(
                title = s.notifications,
                icon = Icons.Default.Notifications,
                badgeCount = unreadNotifications.takeIf { it > 0 },
                tag = "menu_notifications",
                onClick = onOpenNotifications
            )
        }
        if (isVerifiedAdmin) {
            item {
                MoreMenuRow(s.adminDashboard, Icons.Default.AdminPanelSettings, null, "menu_admin", onOpenAdmin)
            }
        }
        item {
            MoreMenuRow(s.settings, Icons.Default.Settings, null, "menu_settings", onOpenSettings)
        }
        item {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("logout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(s.logout)
            }
        }
    }
}

@Composable
private fun MoreMenuRow(
    title: String,
    icon: ImageVector,
    badgeCount: Int?,
    tag: String,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (badgeCount != null) {
                Badge { Text("$badgeCount") }
                Spacer(Modifier.width(8.dp))
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
fun NotificationsScreen(
    uiState: FarmUiState,
    notificationsEnabled: Boolean,
    onRunAlertCheck: (Boolean) -> Unit,
    onMarkAllRead: () -> Unit,
    onMarkRead: (String) -> Unit
) {
    val s = LocalStrings.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRunAlertCheck(granted)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = s.notifications)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (notificationsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onRunAlertCheck(notificationsEnabled)
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("run_alert_check_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(s.runAlertCheck, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onMarkAllRead,
                    enabled = uiState.unreadNotificationsCount > 0,
                    modifier = Modifier.testTag("mark_all_read_btn")
                ) {
                    Text(s.markAllRead)
                }
            }
        }

        if (uiState.notifications.isEmpty()) {
            item { EmptyStateCard(icon = Icons.Default.CheckCircle, message = s.noNotifications) }
        } else {
            items(uiState.notifications, key = { it.id }) { notif ->
                NotificationRow(notif = notif, onClick = { onMarkRead(notif.id) })
            }
        }
    }
}

@Composable
private fun NotificationRow(notif: FarmNotification, onClick: () -> Unit) {
    val icon = when (notif.parsedType) {
        NotificationType.EGG_REMINDER -> Icons.Default.Egg
        NotificationType.LOW_FEED -> Icons.Default.Grain
        NotificationType.MEDICINE -> Icons.Default.MedicalServices
        NotificationType.VACCINATION -> Icons.Default.Vaccines
        NotificationType.DUE_PAYMENT -> Icons.Default.Payments
    }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (notif.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(notif.message, style = MaterialTheme.typography.bodySmall)
                Text(
                    Formatters.formatDateTime(notif.eventTimestampMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AdminDashboardScreen(
    currentUser: UserProfile,
    allUsers: List<UserProfile>,
    onToggleActive: (String, Boolean) -> Unit,
    onDeleteUser: (String) -> Unit
) {
    val s = LocalStrings.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = s.adminDashboard)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FarmKpiCard(
                    title = s.totalFarmers,
                    value = "${allUsers.size}",
                    icon = Icons.Default.Person,
                    modifier = Modifier.weight(1f)
                )
                FarmKpiCard(
                    title = s.activeAccounts,
                    value = "${allUsers.count { it.active }}",
                    icon = Icons.Default.CheckCircle,
                    accentColor = ProfitGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        items(allUsers, key = { it.userId }) { u ->
            val isSelf = u.userId == currentUser.userId
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${u.fullName} (${u.farmName})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                listOf(u.phone, u.email).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = if (u.active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = if (u.active) s.active else s.disabled,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${s.chickens}: ${u.summaryTotalChickens} • ${s.ducks}: ${u.summaryTotalDucks} • ${s.totalSales}: ${Formatters.formatTaka(u.summaryTotalSalesBdt)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = if (u.parsedRole == UserRole.ADMIN) s.roleAdmin else s.roleFarmer,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (!isSelf) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onToggleActive(u.userId, !u.active) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(s.toggleStatus, maxLines = 1)
                            }
                            IconButton(onClick = { onDeleteUser(u.userId) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = s.deleteUser, tint = LossRed)
                            }
                        }
                    }
                }
            }
        }
    }
}
