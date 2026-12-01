package com.placeverify.ui.tracker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.placeverify.common.Resource
import com.placeverify.domain.models.ApplicationEntry
import com.placeverify.domain.models.ApplicationStatus
import com.placeverify.domain.repository.ApplicationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrackerUiState(
    val selectedStatus: ApplicationStatus? = null,
    val entries: List<ApplicationEntry> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class TrackerViewModel @Inject constructor(
    private val applicationRepository: ApplicationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrackerUiState())
    val uiState: StateFlow<TrackerUiState> = _uiState.asStateFlow()

    private var fetchJob: Job? = null

    init {
        loadApplications(forceRefresh = false)
    }

    fun onStatusFilterSelected(status: ApplicationStatus?) {
        if (_uiState.value.selectedStatus == status) return
        _uiState.update { it.copy(selectedStatus = status) }
        loadApplications(forceRefresh = false)
    }

    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        loadApplications(forceRefresh = true)
    }

    private fun loadApplications(forceRefresh: Boolean) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            val statusFilter = _uiState.value.selectedStatus
            applicationRepository.getApplications(
                statusFilter = statusFilter,
                forceRefresh = forceRefresh
            ).collect { res ->
                when (res) {
                    is Resource.Loading -> {
                        _uiState.update {
                            it.copy(
                                isLoading = !it.isRefreshing && (res.data?.isEmpty() != false),
                                entries = res.data ?: it.entries,
                                errorMessage = null
                            )
                        }
                    }
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                entries = res.data ?: emptyList(),
                                isOffline = res.isOffline,
                                errorMessage = null
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                entries = res.data ?: it.entries,
                                isOffline = res.isOffline,
                                errorMessage = res.message
                            )
                        }
                    }
                }
            }
        }
    }
}
