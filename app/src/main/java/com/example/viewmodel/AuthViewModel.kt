package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserEntity
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AdminUserSummary
import com.example.data.repository.AuthErrorReason
import com.example.data.repository.AuthRepository
import com.example.data.repository.AuthResult
import com.example.i18n.AppLanguage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthUiState(
    val isReady: Boolean = false,
    val currentUser: UserEntity? = null,
    val preferences: AppPreferences = AppPreferences(),
    val isLoading: Boolean = false,
    val errorReason: AuthErrorReason? = null,
    val statusMessage: String? = null,
    val forgotPasswordQuestion: String? = null,
    val forgotPasswordEmail: String = "",
    val adminSummaries: List<AdminUserSummary> = emptyList()
)

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val prefsRepository: UserPreferencesRepository
) : ViewModel() {

    private val _transientError = MutableStateFlow<AuthErrorReason?>(null)
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val _isLoading = MutableStateFlow(false)
    private val _forgotQuestion = MutableStateFlow<String?>(null)
    private val _forgotEmail = MutableStateFlow("")
    private val _sessionUnlocked = MutableStateFlow(false)
    private val _adminSummaries = MutableStateFlow<List<AdminUserSummary>>(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeUserFlow = prefsRepository.preferencesFlow
        .flatMapLatest { prefs ->
            val uid = prefs.loggedInUserId
            if (uid == null) {
                flowOf(null)
            } else if (prefs.requireLoginOnLaunch && !_sessionUnlocked.value) {
                flowOf(null)
            } else {
                authRepository.observeUser(uid)
            }
        }

    private val internalFlags = combine(
        _isLoading,
        _transientError,
        _statusMessage,
        _forgotQuestion,
        _forgotEmail
    ) { loading, err, status, question, email ->
        listOf(loading, err, status, question, email)
    }

    val uiState: StateFlow<AuthUiState> = combine(
        prefsRepository.preferencesFlow,
        activeUserFlow,
        internalFlags,
        _adminSummaries,
        _sessionUnlocked
    ) { prefs, user, flags, summaries, _ ->
        val activeUser = if (user != null && user.isActive) user else null
        AuthUiState(
            isReady = true,
            currentUser = activeUser,
            preferences = prefs,
            isLoading = flags[0] as Boolean,
            errorReason = flags[1] as AuthErrorReason?,
            statusMessage = flags[2] as String?,
            forgotPasswordQuestion = flags[3] as String?,
            forgotPasswordEmail = flags[4] as String,
            adminSummaries = summaries
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = AuthUiState(isReady = false)
    )

    val allUsers = authRepository.observeAllUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun clearFeedback() {
        _transientError.value = null
        _statusMessage.value = null
    }

    fun clearForgotPasswordState() {
        _forgotQuestion.value = null
        _forgotEmail.value = ""
        _transientError.value = null
        _statusMessage.value = null
    }

    fun loginWithPhone(phone: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _transientError.value = null
            when (val res = authRepository.loginOrCreateWithPhone(phone)) {
                is AuthResult.Success -> {
                    _sessionUnlocked.value = true
                    _transientError.value = null
                }
                is AuthResult.Error -> {
                    _transientError.value = res.reason
                }
            }
            _isLoading.value = false
        }
    }

    fun registerWithPhone(fullName: String, phone: String, farmName: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _transientError.value = null
            when (val res = authRepository.registerWithPhone(fullName, phone, farmName)) {
                is AuthResult.Success -> {
                    _sessionUnlocked.value = true
                    _transientError.value = null
                }
                is AuthResult.Error -> {
                    _transientError.value = res.reason
                }
            }
            _isLoading.value = false
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _transientError.value = null
            when (val res = authRepository.login(email, password)) {
                is AuthResult.Success -> {
                    _sessionUnlocked.value = true
                    _transientError.value = null
                }
                is AuthResult.Error -> {
                    _transientError.value = res.reason
                }
            }
            _isLoading.value = false
        }
    }

    fun register(
        fullName: String,
        email: String,
        phone: String,
        farmName: String,
        password: String,
        confirmPassword: String,
        securityQuestion: String,
        securityAnswer: String
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            _transientError.value = null
            when (val res = authRepository.registerUser(
                fullName, email, phone, farmName, password, confirmPassword, securityQuestion, securityAnswer
            )) {
                is AuthResult.Success -> {
                    _sessionUnlocked.value = true
                    _transientError.value = null
                }
                is AuthResult.Error -> {
                    _transientError.value = res.reason
                }
            }
            _isLoading.value = false
        }
    }

    fun loadSecurityQuestion(email: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _transientError.value = null
            val res = authRepository.getSecurityQuestion(email)
            res.onSuccess { q ->
                _forgotEmail.value = email.trim().lowercase()
                _forgotQuestion.value = q
            }.onFailure {
                _transientError.value = AuthErrorReason.ACCOUNT_NOT_FOUND
            }
            _isLoading.value = false
        }
    }

    fun resetPassword(answer: String, newPassword: String, confirmPassword: String, successMsg: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _transientError.value = null
            when (val res = authRepository.resetPasswordWithSecurityAnswer(
                _forgotEmail.value, answer, newPassword, confirmPassword
            )) {
                is AuthResult.Success -> {
                    _forgotQuestion.value = null
                    _forgotEmail.value = ""
                    _statusMessage.value = successMsg
                }
                is AuthResult.Error -> {
                    _transientError.value = res.reason
                }
            }
            _isLoading.value = false
        }
    }

    fun logout() {
        viewModelScope.launch {
            _sessionUnlocked.value = false
            authRepository.logout()
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsRepository.setLanguage(language) }
    }

    fun updateProfile(userId: Long, fullName: String, phone: String, farmName: String, logoPath: String?) {
        viewModelScope.launch {
            authRepository.updateProfile(userId, fullName, phone, farmName, logoPath)
        }
    }

    fun changePassword(
        userId: Long,
        currentPassword: String,
        newPassword: String,
        confirmPassword: String,
        onResult: (Boolean, AuthErrorReason?) -> Unit
    ) {
        viewModelScope.launch {
            when (val res = authRepository.changePassword(userId, currentPassword, newPassword, confirmPassword)) {
                is AuthResult.Success -> onResult(true, null)
                is AuthResult.Error -> onResult(false, res.reason)
            }
        }
    }

    fun updatePrivacyAndPrefs(
        maskBalances: Boolean? = null,
        requireLoginOnLaunch: Boolean? = null,
        notificationsEnabled: Boolean? = null,
        lowFeedThresholdKg: Double? = null
    ) {
        viewModelScope.launch {
            maskBalances?.let { prefsRepository.setMaskBalances(it) }
            requireLoginOnLaunch?.let { prefsRepository.setRequireLoginOnLaunch(it) }
            notificationsEnabled?.let { prefsRepository.setNotificationsEnabled(it) }
            lowFeedThresholdKg?.let { prefsRepository.setLowFeedThresholdKg(it) }
        }
    }

    fun refreshAdminSummaries(users: List<UserEntity>) {
        viewModelScope.launch {
            val list = users.map { authRepository.computeUserSummary(it) }
            _adminSummaries.value = list
        }
    }

    fun toggleUserActive(adminId: Long, targetUserId: Long, users: List<UserEntity>) {
        viewModelScope.launch {
            if (authRepository.toggleUserActive(adminId, targetUserId)) {
                refreshAdminSummaries(users)
            }
        }
    }

    fun toggleUserRole(adminId: Long, targetUserId: Long, users: List<UserEntity>) {
        viewModelScope.launch {
            if (authRepository.toggleUserRole(adminId, targetUserId)) {
                refreshAdminSummaries(users)
            }
        }
    }

    fun deleteUser(adminId: Long, targetUserId: Long) {
        viewModelScope.launch {
            authRepository.deleteUserAndData(adminId, targetUserId)
        }
    }
}
