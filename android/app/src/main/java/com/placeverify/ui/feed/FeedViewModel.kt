package com.placeverify.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.placeverify.common.Resource
import com.placeverify.domain.models.Post
import com.placeverify.domain.repository.PostRepository
import com.placeverify.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class FeedTab(val title: String) {
    VERIFIED("Verified"),
    ALL("All Drives"),
    SAVED("Saved")
}

data class FeedFilter(
    val branch: String? = null,
    val batch: Int? = null,
    val minCgpa: Double? = null,
    val employmentType: String? = null
)

data class FeedUiState(
    val selectedTab: FeedTab = FeedTab.VERIFIED,
    val posts: List<Post> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val searchQuery: String = "",
    val activeFilter: FeedFilter = FeedFilter(),
    val notificationPermissionAsked: Boolean = true,
    val actionMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class FeedViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FeedUiState())
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    private var fetchJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val prefs = userRepository.getPreferences().first()
            _uiState.update { it.copy(notificationPermissionAsked = prefs.notificationPermissionAsked) }
        }
        loadFeed(forceRefresh = false)
    }

    fun markNotificationPermissionAsked() {
        _uiState.update { it.copy(notificationPermissionAsked = true) }
        viewModelScope.launch {
            userRepository.markNotificationPermissionAsked()
        }
    }

    fun onTabSelected(tab: FeedTab) {
        if (_uiState.value.selectedTab == tab) return
        _uiState.update { it.copy(selectedTab = tab) }
        loadFeed(forceRefresh = false)
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(350) // Debounce search
            loadFeed(forceRefresh = false)
        }
    }

    fun onFilterApplied(filter: FeedFilter) {
        _uiState.update { it.copy(activeFilter = filter) }
        loadFeed(forceRefresh = false)
    }

    fun clearFilters() {
        _uiState.update { it.copy(activeFilter = FeedFilter(), searchQuery = "") }
        loadFeed(forceRefresh = false)
    }

    fun refresh() {
        _uiState.update { it.copy(isRefreshing = true) }
        loadFeed(forceRefresh = true)
    }

    fun toggleBookmark(post: Post) {
        viewModelScope.launch {
            // Optimistic UI update
            val currentList = _uiState.value.posts.toMutableList()
            val index = currentList.indexOfFirst { it.id == post.id }
            if (index != -1) {
                currentList[index] = post.copy(isBookmarked = !post.isBookmarked)
                _uiState.update { it.copy(posts = currentList) }
            }
            postRepository.toggleBookmark(post.id, post.isBookmarked)
        }
    }

    fun reportPost(post: Post) {
        viewModelScope.launch {
            val res = postRepository.votePost(post.id, "report")
            if (res is Resource.Success && res.data != null) {
                val (newConfirm, newReport) = res.data
                val updated = _uiState.value.posts.map { item ->
                    if (item.id == post.id) {
                        item.copy(
                            userVote = "report",
                            confirmCount = newConfirm,
                            reportCount = newReport
                        )
                    } else {
                        item
                    }
                }
                _uiState.update {
                    it.copy(
                        posts = updated,
                        actionMessage = "Reported as scam. Thank you for alerting the campus."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(errorMessage = res.message ?: "Failed to report post.")
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(actionMessage = null, errorMessage = null) }
    }

    private fun loadFeed(forceRefresh: Boolean) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            val state = _uiState.value
            val isSavedTab = state.selectedTab == FeedTab.SAVED
            val isVerifiedTab = state.selectedTab == FeedTab.VERIFIED

            val verdictParam = if (isVerifiedTab) "officially_verified,likely_genuine" else null

            postRepository.getPosts(
                verdict = verdictParam,
                branch = state.activeFilter.branch,
                batch = state.activeFilter.batch,
                minCgpa = state.activeFilter.minCgpa,
                type = state.activeFilter.employmentType,
                query = state.searchQuery.ifBlank { null },
                bookmarkedOnly = isSavedTab,
                forceRefresh = forceRefresh
            ).collect { res ->
                when (res) {
                    is Resource.Loading -> {
                        _uiState.update {
                            it.copy(
                                isLoading = !it.isRefreshing && (res.data?.isEmpty() != false),
                                posts = res.data ?: it.posts,
                                errorMessage = null
                            )
                        }
                    }
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                posts = res.data ?: emptyList(),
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
                                posts = res.data ?: it.posts,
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

