package com.placeverify.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.placeverify.common.Resource
import com.placeverify.domain.models.UserProfile
import com.placeverify.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val profile: UserProfile = UserProfile(
        id = "",
        firebaseUid = "",
        email = "",
        branch = "",
        batch = null,
        cgpa = null,
        skills = emptyList(),
        isModerator = false,
        fcmToken = ""
    ),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val isDarkTheme: Boolean? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        loadProfile()
        observePreferences()
    }

    private fun loadProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            userRepository.getUserProfile(forceRefresh = true).collect { res ->
                when (res) {
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                profile = res.data ?: it.profile,
                                errorMessage = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                profile = res.data ?: it.profile,
                                errorMessage = res.message
                            )
                        }
                    }
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isLoading = true) }
                    }
                }
            }
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            userRepository.getPreferences().collect { prefs ->
                _uiState.update { it.copy(isDarkTheme = prefs.isDarkTheme) }
            }
        }
    }

    fun onBranchChanged(branch: String) {
        _uiState.update { it.copy(profile = it.profile.copy(branch = branch), saveSuccess = false) }
    }

    fun onBatchChanged(batch: Int?) {
        _uiState.update { it.copy(profile = it.profile.copy(batch = batch), saveSuccess = false) }
    }

    fun onCgpaChanged(cgpa: Double?) {
        _uiState.update { it.copy(profile = it.profile.copy(cgpa = cgpa), saveSuccess = false) }
    }

    fun onSkillsChanged(skillsString: String) {
        val list = skillsString.split(",").map { it.trim() }.filter { it.isNotBlank() }
        _uiState.update { it.copy(profile = it.profile.copy(skills = list), saveSuccess = false) }
    }

    fun saveProfile() {
        val current = _uiState.value.profile
        if (current.cgpa != null && (current.cgpa < 0.0 || current.cgpa > 10.0)) {
            _uiState.update { it.copy(errorMessage = "CGPA must be between 0.0 and 10.0") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, saveSuccess = false) }
            val res = userRepository.updateUserProfile(current)
            when (res) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            saveSuccess = true,
                            profile = res.data ?: current,
                            errorMessage = null
                        )
                    }
                }
                is Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            saveSuccess = false,
                            errorMessage = res.message ?: "Failed to save profile."
                        )
                    }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun setDarkTheme(enabled: Boolean?) {
        viewModelScope.launch {
            userRepository.setDarkTheme(enabled)
        }
    }

    fun setNotifyNewDrives(enabled: Boolean) {
        _uiState.update { it.copy(profile = it.profile.copy(notifyNewDrives = enabled), errorMessage = null) }
        viewModelScope.launch {
            val res = userRepository.setNotifyNewDrives(enabled)
            if (res is Resource.Error) {
                _uiState.update {
                    it.copy(
                        profile = it.profile.copy(notifyNewDrives = !enabled),
                        errorMessage = res.message ?: "Failed to update notification preference."
                    )
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            userRepository.signOut()
        }
    }
}

