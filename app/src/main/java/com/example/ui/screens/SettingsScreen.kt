package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.UserEntity
import com.example.data.preferences.AppPreferences
import com.example.data.repository.AuthErrorReason
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.ui.components.SectionHeader
import com.example.util.Formatters
import com.example.viewmodel.FarmUiState
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

@Composable
fun SettingsScreen(
    user: UserEntity,
    preferences: AppPreferences,
    farmState: FarmUiState,
    snackbarHostState: SnackbarHostState,
    onChangeLanguage: (AppLanguage) -> Unit,
    onUpdateProfile: (String, String, String, String?) -> Unit,
    onChangePassword: (String, String, String, (Boolean, AuthErrorReason?) -> Unit) -> Unit,
    onUpdatePrivacy: (maskBalances: Boolean?, requireLogin: Boolean?, notifications: Boolean?, thresholdKg: Double?) -> Unit,
    onSaveLocalSnapshot: () -> Unit,
    onExportBackupJson: suspend () -> String,
    onRestoreBackupJson: suspend (String) -> Result<Int>,
    onClearAllFarmData: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by remember(user.id) { mutableStateOf(user.fullName) }
    var phone by remember(user.id) { mutableStateOf(user.phone) }
    var farmName by remember(user.id) { mutableStateOf(user.farmName) }
    var logoPath by remember(user.id, user.farmLogoPath) { mutableStateOf(user.farmLogoPath) }
    var thresholdText by remember(preferences.lowFeedThresholdKg) { mutableStateOf(preferences.lowFeedThresholdKg.toInt().toString()) }

    var showPasswordDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    // Zero-permission Photo Picker for Farm Logo
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val destFile = File(context.filesDir, "farm_logo_${user.id}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(destFile).use { output -> input.copyTo(output) }
                    }
                    logoPath = destFile.absolutePath
                    onUpdateProfile(fullName, phone, farmName, destFile.absolutePath)
                    snackbarHostState.showSnackbar(s.successSaved)
                }
            }
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onExportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    onSaveLocalSnapshot()
                }.onSuccess {
                    snackbarHostState.showSnackbar(s.successSaved)
                }
            }
        }
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                    onRestoreBackupJson(json).getOrThrow()
                }.onSuccess { count ->
                    snackbarHostState.showSnackbar("${s.successSaved} ($count)")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar(err.localizedMessage ?: s.restoreFailed)
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { SectionHeader(title = s.settings) }

        // Language Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(s.language, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppLanguage.entries.forEachIndexed { idx, lang ->
                            SegmentedButton(
                                selected = preferences.language == lang,
                                onClick = { onChangeLanguage(lang) },
                                shape = SegmentedButtonDefaults.itemShape(idx, AppLanguage.entries.size),
                                modifier = Modifier.testTag("settings_lang_${lang.code}")
                            ) {
                                Text(lang.displayName)
                            }
                        }
                    }
                }
            }
        }

        // Farm Logo & Profile Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.manageProfile, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (!logoPath.isNullOrBlank() && File(logoPath!!).exists()) {
                            AsyncImage(
                                model = File(logoPath!!),
                                contentDescription = s.changeFarmLogo,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(CircleShape)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_farm_crest),
                                contentDescription = s.changeFarmLogo,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(CircleShape)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.testTag("pick_farm_logo_btn")
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(s.changeFarmLogo)
                            }
                            if (logoPath != null) {
                                TextButton(onClick = {
                                    logoPath = null
                                    onUpdateProfile(fullName, phone, farmName, null)
                                }) {
                                    Text(s.resetLogo)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = farmName,
                        onValueChange = { farmName = it },
                        label = { Text(s.changeFarmName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_farm_name_input")
                    )
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text(s.fullName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(s.phone) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onUpdateProfile(fullName, phone, farmName, logoPath)
                                scope.launch { snackbarHostState.showSnackbar(s.successSaved) }
                            },
                            modifier = Modifier.weight(1f).testTag("settings_save_profile_btn")
                        ) {
                            Text(s.save)
                        }
                        OutlinedButton(
                            onClick = { showPasswordDialog = true },
                            modifier = Modifier.weight(1f).testTag("settings_change_password_btn")
                        ) {
                            Icon(Icons.Default.LockReset, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(s.changePassword, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Offline Storage, Sync & Backup Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.backupAndRestore, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${s.syncStatusTitle}: ${if (farmState.isOnline) s.onlineLabel else s.offlineLabel} • ${s.pendingSyncCount}: ${farmState.pendingSyncCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    preferences.lastLocalSnapshotAt?.let { ts ->
                        Text(
                            text = "${s.localSavedNotice}: ${Formatters.formatDateTime(ts)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            onSaveLocalSnapshot()
                            scope.launch { snackbarHostState.showSnackbar(s.successSaved) }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("sync_snapshot_btn")
                    ) {
                        Icon(Icons.Default.CloudDone, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(s.syncNowLocal)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { backupExportLauncher.launch("IsmailFarm_Backup_${System.currentTimeMillis()}.json") },
                            modifier = Modifier.weight(1f).testTag("export_backup_btn")
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(s.exportBackupJson, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { backupRestoreLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f).testTag("restore_backup_btn")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(s.restoreBackupJson, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Privacy & Alert Threshold Settings
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.privacySettings, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    SettingsToggleRow(
                        label = s.maskBalances,
                        checked = preferences.maskBalances,
                        onCheckedChange = { onUpdatePrivacy(it, null, null, null) }
                    )
                    SettingsToggleRow(
                        label = s.requireLoginOnLaunch,
                        checked = preferences.requireLoginOnLaunch,
                        onCheckedChange = { onUpdatePrivacy(null, it, null, null) }
                    )
                    SettingsToggleRow(
                        label = s.enableSystemNotifications,
                        checked = preferences.notificationsEnabled,
                        onCheckedChange = { onUpdatePrivacy(null, null, it, null) }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = thresholdText,
                            onValueChange = { thresholdText = it.filter { c -> c.isDigit() } },
                            label = { Text(s.lowFeedThreshold) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            val valKg = thresholdText.toDoubleOrNull() ?: 25.0
                            onUpdatePrivacy(null, null, null, valKg)
                            scope.launch { snackbarHostState.showSnackbar(s.successSaved) }
                        }) { Text(s.save) }
                    }
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().testTag("clear_farm_data_btn")
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(s.deleteMyData)
                    }
                }
            }
        }
    }

    if (showPasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showPasswordDialog = false },
            onSubmit = { curr, newP, conf ->
                onChangePassword(curr, newP, conf) { ok, err ->
                    if (ok) {
                        showPasswordDialog = false
                        scope.launch { snackbarHostState.showSnackbar(s.passwordResetSuccess) }
                    } else {
                        val msg = when (err) {
                            AuthErrorReason.PASSWORD_MISMATCH -> s.passwordMismatch
                            AuthErrorReason.FIELDS_REQUIRED -> s.fieldRequired
                            else -> s.invalidCredentials
                        }
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(s.deleteMyData) },
            text = { Text("${user.farmName}: ${s.deleteMyData}?") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllFarmData()
                        showClearConfirm = false
                        scope.launch { snackbarHostState.showSnackbar(s.successSaved) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(s.confirm) }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text(s.cancel) } }
        )
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, String) -> Unit
) {
    val s = LocalStrings.current
    var curr by remember { mutableStateOf("") }
    var newP by remember { mutableStateOf("") }
    var conf by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.changePassword) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = curr,
                    onValueChange = { curr = it },
                    label = { Text(s.currentPassword) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newP,
                    onValueChange = { newP = it },
                    label = { Text(s.newPassword) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = conf,
                    onValueChange = { conf = it },
                    label = { Text(s.confirmPassword) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(curr, newP, conf) }) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
