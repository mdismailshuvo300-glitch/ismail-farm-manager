package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.AuthErrorReason
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.viewmodel.AuthUiState

private enum class AuthMode { MOBILE_LOGIN, REGISTER }

@Composable
fun AuthScreen(
    uiState: AuthUiState,
    onLoginWithPhone: (String) -> Unit,
    onRegisterWithPhone: (String, String, String) -> Unit,
    onClearFeedback: () -> Unit,
    onSwitchLanguage: (AppLanguage) -> Unit
) {
    val s = LocalStrings.current
    val currentLang = uiState.preferences.language
    var mode by remember { mutableStateOf(AuthMode.MOBILE_LOGIN) }

    val errorMessage = when (uiState.errorReason) {
        AuthErrorReason.FIELDS_REQUIRED -> s.fieldRequired
        AuthErrorReason.EMAIL_EXISTS -> s.emailAlreadyExists
        AuthErrorReason.PASSWORD_MISMATCH -> s.passwordMismatch
        AuthErrorReason.INVALID_CREDENTIALS -> s.invalidCredentials
        AuthErrorReason.ACCOUNT_DISABLED -> s.accountDisabled
        AuthErrorReason.ACCOUNT_NOT_FOUND -> s.accountNotFound
        AuthErrorReason.WRONG_SECURITY_ANSWER -> s.wrongSecurityAnswer
        AuthErrorReason.WRONG_CURRENT_PASSWORD -> s.invalidCredentials
        AuthErrorReason.INVALID_PHONE -> s.invalidPhoneNumber
        null -> null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.tertiary,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .systemBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                FilledTonalButton(
                    onClick = {
                        val next = if (currentLang == AppLanguage.ENGLISH) AppLanguage.BENGALI else AppLanguage.ENGLISH
                        onSwitchLanguage(next)
                    },
                    modifier = Modifier.testTag("auth_language_toggle")
                ) {
                    Icon(Icons.Default.Language, contentDescription = s.language, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(if (currentLang == AppLanguage.ENGLISH) "বাংলা" else "English")
                }
            }

            Spacer(Modifier.height(14.dp))

            Image(
                painter = painterResource(id = R.drawable.img_farm_crest),
                contentDescription = s.appTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = s.appTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Text(
                text = s.tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
            )

            Spacer(Modifier.height(22.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = mode == AuthMode.MOBILE_LOGIN,
                            onClick = {
                                mode = AuthMode.MOBILE_LOGIN
                                onClearFeedback()
                            },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("tab_login")
                        ) {
                            Text(s.login)
                        }
                        SegmentedButton(
                            selected = mode == AuthMode.REGISTER,
                            onClick = {
                                mode = AuthMode.REGISTER
                                onClearFeedback()
                            },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("tab_register")
                        ) {
                            Text(s.register)
                        }
                    }

                    if (errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    AnimatedContent(targetState = mode, label = "auth_mode") { currentMode ->
                        when (currentMode) {
                            AuthMode.MOBILE_LOGIN -> MobileOnlyLoginForm(
                                isLoading = uiState.isLoading,
                                onLoginWithPhone = onLoginWithPhone
                            )
                            AuthMode.REGISTER -> MobileRegisterForm(
                                isLoading = uiState.isLoading,
                                onRegisterWithPhone = onRegisterWithPhone
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MobileOnlyLoginForm(
    isLoading: Boolean,
    onLoginWithPhone: (String) -> Unit
) {
    val s = LocalStrings.current
    var phone by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = s.mobileLoginHint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text(s.phone) },
            placeholder = { Text("017XXXXXXXX") },
            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("login_phone_input")
        )
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = s.firstUserAdminHint,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(10.dp)
            )
        }
        Button(
            onClick = { onLoginWithPhone(phone) },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("login_submit_button"),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(s.loginWithMobile, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MobileRegisterForm(
    isLoading: Boolean,
    onRegisterWithPhone: (String, String, String) -> Unit
) {
    val s = LocalStrings.current
    var fullName by remember { mutableStateOf("") }
    var farmName by remember { mutableStateOf("ইসমাইল পোল্ট্রি ফার্ম") }
    var phone by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text(s.phone) },
            placeholder = { Text("017XXXXXXXX") },
            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("reg_phone_input")
        )
        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text(s.fullName) },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("reg_name_input")
        )
        OutlinedTextField(
            value = farmName,
            onValueChange = { farmName = it },
            label = { Text(s.farmName) },
            leadingIcon = { Icon(Icons.Default.Agriculture, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("reg_farm_input")
        )
        Button(
            onClick = { onRegisterWithPhone(fullName, phone, farmName) },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("reg_submit_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(s.createAccount, fontWeight = FontWeight.Bold)
            }
        }
    }
}
