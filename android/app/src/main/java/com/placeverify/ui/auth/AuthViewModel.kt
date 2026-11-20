package com.placeverify.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.messaging.FirebaseMessaging
import com.placeverify.common.Resource
import com.placeverify.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import kotlin.coroutines.resume

data class AuthUiState(
    val isAuthenticated: Boolean = false,
    val isLoading: Boolean = false,
    val needsOnboarding: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        checkSession()
    }

    private fun checkSession() {
        viewModelScope.launch {
            val prefs = userRepository.getPreferences().first()
            if (!prefs.authToken.isNullOrBlank()) {
                val needsOnboarding = prefs.branch.isBlank() || prefs.batch == null
                _uiState.update {
                    it.copy(
                        isAuthenticated = true,
                        needsOnboarding = needsOnboarding,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun onGoogleSignInSuccess(idToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            userRepository.saveAuthToken(idToken)

            // Fetch profile to verify if onboarding was completed previously
            userRepository.getUserProfile(forceRefresh = true).collect { res ->
                when (res) {
                    is Resource.Success -> {
                        val profile = res.data
                        val needsOnboarding = profile?.branch.isNullOrBlank() || profile?.batch == null
                        syncFcmTokenAfterLogin()
                        _uiState.update {
                            it.copy(
                                isAuthenticated = true,
                                isLoading = false,
                                needsOnboarding = needsOnboarding,
                                errorMessage = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        syncFcmTokenAfterLogin()
                        _uiState.update {
                            it.copy(
                                isAuthenticated = true,
                                isLoading = false,
                                needsOnboarding = true,
                                errorMessage = null
                            )
                        }
                    }
                    is Resource.Loading -> Unit
                }
            }
        }
    }

    private fun syncFcmTokenAfterLogin() {
        viewModelScope.launch {
            val token = fetchCurrentFcmTokenSafely()
            if (!token.isNullOrBlank()) {
                userRepository.updateFcmToken(token)
            } else {
                val cachedToken = userRepository.getPreferences().first().fcmToken
                if (cachedToken.isNotBlank()) {
                    userRepository.updateFcmToken(cachedToken)
                }
            }
        }
    }

    private suspend fun fetchCurrentFcmTokenSafely(): String? {
        return try {
            suspendCancellableCoroutine { cont ->
                FirebaseMessaging.getInstance().token
                    .addOnSuccessListener { token ->
                        if (cont.isActive) cont.resume(token)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun onSignInError(message: String) {
        _uiState.update { it.copy(isLoading = false, errorMessage = message) }
    }

    fun completeOnboarding() {
        _uiState.update { it.copy(needsOnboarding = false) }
    }

    fun signOut() {
        viewModelScope.launch {
            userRepository.signOut()
            _uiState.update { AuthUiState(isAuthenticated = false) }
        }
    }
}

