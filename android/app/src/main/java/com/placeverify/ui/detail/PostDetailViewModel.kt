package com.placeverify.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.placeverify.common.Resource
import com.placeverify.domain.models.ApplicationEntry
import com.placeverify.domain.models.ApplicationStatus
import com.placeverify.domain.models.Post
import com.placeverify.domain.models.UserProfile
import com.placeverify.domain.repository.ApplicationRepository
import com.placeverify.domain.repository.PostRepository
import com.placeverify.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PostDetailUiState(
    val post: Post? = null,
    val userProfile: UserProfile? = null,
    val applicationEntry: ApplicationEntry? = null,
    val isLoading: Boolean = false,
    val isVoting: Boolean = false,
    val isSavingTracker: Boolean = false,
    val voteFeedbackType: String? = null,
    val trackerFeedbackMessage: String? = null,
    val isEligible: Boolean? = null,
    val eligibilityReasons: List<String> = emptyList(),
    val errorMessage: String? = null
)

@HiltViewModel
class PostDetailViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val userRepository: UserRepository,
    private val applicationRepository: ApplicationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PostDetailUiState())
    val uiState: StateFlow<PostDetailUiState> = _uiState.asStateFlow()

    private var trackerObserverJob: Job? = null

    init {
        loadUserProfile()
    }

    private fun loadUserProfile() {
        viewModelScope.launch {
            userRepository.getUserProfile().collect { res ->
                if (res is Resource.Success && res.data != null) {
                    _uiState.update { it.copy(userProfile = res.data) }
                    evaluateEligibility()
                }
            }
        }
    }

    fun loadPost(postId: String) {
        trackerObserverJob?.cancel()
        trackerObserverJob = viewModelScope.launch {
            applicationRepository.observeApplicationForPost(postId).collect { entry ->
                _uiState.update { it.copy(applicationEntry = entry) }
            }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            postRepository.getPostById(postId).collect { res ->
                when (res) {
                    is Resource.Loading -> {
                        _uiState.update { it.copy(isLoading = true, post = res.data ?: it.post) }
                    }
                    is Resource.Success -> {
                        _uiState.update { it.copy(isLoading = false, post = res.data) }
                        evaluateEligibility()
                    }
                    is Resource.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                post = res.data ?: it.post,
                                errorMessage = res.message
                            )
                        }
                    }
                }
            }
        }
    }

    fun vote(type: String) {
        val currentPost = _uiState.value.post ?: return
        if (currentPost.userVote == type || _uiState.value.isVoting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isVoting = true, errorMessage = null, voteFeedbackType = null) }
            val res = postRepository.votePost(currentPost.id, type)
            if (res is Resource.Success && res.data != null) {
                val (newConfirm, newReport) = res.data
                _uiState.update {
                    it.copy(
                        isVoting = false,
                        voteFeedbackType = type,
                        post = currentPost.copy(
                            userVote = type,
                            confirmCount = newConfirm,
                            reportCount = newReport
                        )
                    )
                }
            } else {
                _uiState.update { it.copy(isVoting = false, errorMessage = res.message) }
            }
        }
    }

    fun clearVoteFeedback() {
        _uiState.update { it.copy(voteFeedbackType = null) }
    }

    fun clearTrackerFeedback() {
        _uiState.update { it.copy(trackerFeedbackMessage = null) }
    }

    fun clearErrorMessage() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun saveApplicationStatus(status: ApplicationStatus, note: String) {
        val currentPost = _uiState.value.post ?: return
        if (_uiState.value.isSavingTracker) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingTracker = true, errorMessage = null, trackerFeedbackMessage = null) }
            val res = applicationRepository.upsertApplication(currentPost, status, note)
            when (res) {
                is Resource.Success -> {
                    val msg = if (res.isOffline) {
                        "Status saved offline. Will sync automatically when online."
                    } else {
                        "Saved as ${status.label} in Application Tracker."
                    }
                    _uiState.update {
                        it.copy(
                            isSavingTracker = false,
                            applicationEntry = res.data,
                            post = currentPost.copy(isBookmarked = true),
                            trackerFeedbackMessage = msg
                        )
                    }
                }
                is Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            isSavingTracker = false,
                            errorMessage = res.message ?: "Failed to save application status."
                        )
                    }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun removeApplicationStatus() {
        val currentPost = _uiState.value.post ?: return
        if (_uiState.value.isSavingTracker) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingTracker = true, errorMessage = null, trackerFeedbackMessage = null) }
            val res = applicationRepository.deleteApplication(currentPost.id)
            when (res) {
                is Resource.Success -> {
                    val msg = if (res.isOffline) {
                        "Removed locally. Will sync when online."
                    } else {
                        "Removed from Application Tracker."
                    }
                    _uiState.update {
                        it.copy(
                            isSavingTracker = false,
                            applicationEntry = null,
                            post = currentPost.copy(isBookmarked = false),
                            trackerFeedbackMessage = msg
                        )
                    }
                }
                is Resource.Error -> {
                    _uiState.update {
                        it.copy(
                            isSavingTracker = false,
                            errorMessage = res.message ?: "Failed to remove from tracker."
                        )
                    }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun toggleBookmark() {
        val currentPost = _uiState.value.post ?: return
        viewModelScope.launch {
            val target = !currentPost.isBookmarked
            _uiState.update {
                it.copy(post = currentPost.copy(isBookmarked = target))
            }
            postRepository.toggleBookmark(currentPost.id, currentPost.isBookmarked)
        }
    }

    private fun evaluateEligibility() {
        val post = _uiState.value.post ?: return
        val user = _uiState.value.userProfile ?: return
        val elig = post.extracted.eligibility

        if (elig == null) {
            _uiState.update { it.copy(isEligible = true, eligibilityReasons = listOf("Open to all students.")) }
            return
        }

        val reasons = mutableListOf<String>()
        var eligible = true

        // CGPA check
        if (elig.minCgpa != null) {
            if (user.cgpa != null) {
                if (user.cgpa >= elig.minCgpa) {
                    reasons.add("Your CGPA (${user.cgpa}) meets minimum (${elig.minCgpa}).")
                } else {
                    eligible = false
                    reasons.add("Your CGPA (${user.cgpa}) is below minimum (${elig.minCgpa}).")
                }
            } else {
                reasons.add("Minimum CGPA required: ${elig.minCgpa} (Update your profile to verify).")
            }
        }

        // Batch check
        if (!elig.batches.isNullOrEmpty()) {
            if (user.batch != null) {
                if (elig.batches.contains(user.batch)) {
                    reasons.add("Your graduating batch (${user.batch}) is eligible.")
                } else {
                    eligible = false
                    reasons.add("Graduating batch (${user.batch}) not in target batches (${elig.batches.joinToString()}).")
                }
            }
        }

        // Branch check
        if (!elig.branches.isNullOrEmpty()) {
            if (user.branch.isNotBlank()) {
                val match = elig.branches.any {
                    user.branch.contains(it, ignoreCase = true) || it.contains(user.branch, ignoreCase = true)
                }
                if (match) {
                    reasons.add("Your branch (${user.branch}) is eligible.")
                } else {
                    eligible = false
                    reasons.add("Branch (${user.branch}) not listed in eligible branches (${elig.branches.joinToString()}).")
                }
            }
        }

        _uiState.update { it.copy(isEligible = eligible, eligibilityReasons = reasons) }
    }
}

