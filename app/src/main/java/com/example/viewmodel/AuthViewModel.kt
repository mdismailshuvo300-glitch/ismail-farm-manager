package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.UserProfile
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.authStateFlow
import com.example.data.repository.AuthRepository
import com.example.i18n.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthUiState(
    val isReady: Boolean = false,
    val firebaseUser: FirebaseUser? = null,
    val currentUser: UserProfile? = null,
    val isVerifiedAdmin: Boolean = false,
    val preferences: AppPreferences = AppPreferences(),
    val isAuthenticating: Boolean = false,
    val profileLoading: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val prefsRepository: UserPreferencesRepository
) : ViewModel() {

    private val _isAuthenticating = MutableStateFlow(false)
    private val _profileLoading = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _statusMessage = MutableStateFlow<String?>(null)

    private val authUserFlow = Firebase.auth.authStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val currentProfileFlow = authUserFlow.flatMapLatest { user ->
        if (user == null) {
            flowOf(null)
        } else {
            authRepository.observeUserProfile(user.uid).catch { err ->
                val fsErr = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && err is CancellationException) throw err
                _errorMessage.value = fsErr?.localizedMessage ?: err.localizedMessage
                emit(null)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val allUsers: StateFlow<List<UserProfile>> = authUserFlow.flatMapLatest { user ->
        if (!AuthRepository.isVerifiedAdminUser(user)) {
            flowOf(emptyList())
        } else {
            authRepository.observeAllUsersForAdmin().catch { err ->
                val fsErr = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && err is CancellationException) throw err
                _errorMessage.value = fsErr?.localizedMessage ?: err.localizedMessage
                emit(emptyList())
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    private val statusFlags = combine(
        _isAuthenticating,
        _profileLoading,
        _errorMessage,
        _statusMessage
    ) { authBusy, profBusy, err, status ->
        Quad(authBusy, profBusy, err, status)
    }

    val uiState: StateFlow<AuthUiState> = combine(
        prefsRepository.preferencesFlow,
        authUserFlow,
        currentProfileFlow,
        statusFlags
    ) { prefs, fbUser, profile, flags ->
        val isVerifiedAdmin = AuthRepository.isVerifiedAdminUser(fbUser)
        AuthUiState(
            isReady = true,
            firebaseUser = fbUser,
            currentUser = profile,
            isVerifiedAdmin = isVerifiedAdmin,
            preferences = prefs,
            isAuthenticating = flags.first,
            profileLoading = flags.second,
            errorMessage = flags.third,
            statusMessage = flags.fourth
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = AuthUiState(isReady = false, firebaseUser = Firebase.auth.currentUser)
    )

    fun setAuthenticating(active: Boolean) {
        _isAuthenticating.value = active
        if (active) _errorMessage.value = null
    }

    fun setAuthError(message: String) {
        _isAuthenticating.value = false
        _errorMessage.value = message
    }

    fun clearFeedback() {
        _errorMessage.value = null
        _statusMessage.value = null
    }

    fun ensureProfileFor(firebaseUser: FirebaseUser) {
        viewModelScope.launch {
            _profileLoading.value = true
            authRepository.ensureUserProfile(firebaseUser)
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to load profile"
                }
            _profileLoading.value = false
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefsRepository.setLanguage(language) }
    }

    fun updateProfile(
        userId: String,
        fullName: String,
        phone: String,
        farmName: String,
        logoPath: String?
    ) {
        viewModelScope.launch {
            authRepository.updateProfile(userId, fullName, phone, farmName, logoPath)
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to update profile"
                }
        }
    }

    fun updatePrivacyAndPrefs(
        maskBalances: Boolean? = null,
        notificationsEnabled: Boolean? = null,
        lowFeedThresholdKg: Double? = null
    ) {
        viewModelScope.launch {
            maskBalances?.let { prefsRepository.setMaskBalances(it) }
            notificationsEnabled?.let { prefsRepository.setNotificationsEnabled(it) }
            lowFeedThresholdKg?.let { prefsRepository.setLowFeedThresholdKg(it) }
        }
    }

    fun toggleUserActive(targetUserId: String, newActive: Boolean) {
        viewModelScope.launch {
            authRepository.toggleUserActive(targetUserId, newActive)
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to update account status"
                }
        }
    }

    fun deleteUser(targetUserId: String) {
        viewModelScope.launch {
            authRepository.deleteUserAndData(targetUserId)
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to delete farmer"
                }
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
