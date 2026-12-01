package com.placeverify

import com.placeverify.common.Resource
import com.placeverify.domain.models.ApplicationEntry
import com.placeverify.domain.models.ApplicationStatus
import com.placeverify.domain.models.Post
import com.placeverify.domain.models.Verdict
import com.placeverify.domain.repository.ApplicationRepository
import com.placeverify.ui.tracker.TrackerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrackerViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeApplicationRepository(
        private val seedEntries: List<ApplicationEntry>,
        var shouldFailLoad: Boolean = false
    ) : ApplicationRepository {

        private val entriesFlow = MutableStateFlow(seedEntries)

        override fun getApplications(
            statusFilter: ApplicationStatus?,
            forceRefresh: Boolean
        ): Flow<Resource<List<ApplicationEntry>>> = flow {
            val filtered = if (statusFilter == null) {
                entriesFlow.value
            } else {
                entriesFlow.value.filter { it.status == statusFilter }
            }
            emit(Resource.Loading(data = filtered))
            if (shouldFailLoad) {
                emit(Resource.Error("Offline error", data = filtered, isOffline = true))
            } else {
                emit(Resource.Success(filtered, isOffline = false))
            }
        }

        override fun observeApplicationForPost(postId: String): Flow<ApplicationEntry?> =
            entriesFlow.map { list -> list.firstOrNull { it.postId == postId } }

        override suspend fun upsertApplication(
            post: Post,
            status: ApplicationStatus,
            note: String
        ): Resource<ApplicationEntry> {
            val entry = ApplicationEntry(
                id = post.id,
                postId = post.id,
                status = status,
                note = note,
                company = post.extracted.company,
                role = post.extracted.role,
                deadline = post.deadline,
                verdict = post.verdict,
                score = post.score,
                updatedAt = "2026-12-01T10:00:00Z",
                createdAt = "2026-12-01T10:00:00Z"
            )
            entriesFlow.value = entriesFlow.value.filterNot { it.postId == post.id } + entry
            return Resource.Success(entry)
        }

        override suspend fun deleteApplication(postId: String): Resource<Unit> {
            entriesFlow.value = entriesFlow.value.filterNot { it.postId == postId }
            return Resource.Success(Unit)
        }

        override suspend fun syncPendingChanges(): Boolean = true
    }

    private val sampleEntries = listOf(
        ApplicationEntry(
            id = "app-1",
            postId = "post-1",
            status = ApplicationStatus.SAVED,
            note = "Need to update resume",
            company = "Google",
            role = "SWE Intern",
            deadline = "2026-12-20",
            verdict = Verdict.OFFICIALLY_VERIFIED,
            score = 100,
            updatedAt = "2026-12-01T10:00:00Z",
            createdAt = "2026-12-01T10:00:00Z"
        ),
        ApplicationEntry(
            id = "app-2",
            postId = "post-2",
            status = ApplicationStatus.INTERVIEW,
            note = "Round 1 on Monday",
            company = "Microsoft",
            role = "SDE-1",
            deadline = "2026-12-25",
            verdict = Verdict.LIKELY_GENUINE,
            score = 90,
            updatedAt = "2026-12-01T11:00:00Z",
            createdAt = "2026-12-01T11:00:00Z"
        )
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialLoad_populatesAllApplications() = runTest {
        val repo = FakeApplicationRepository(sampleEntries)
        val viewModel = TrackerViewModel(repo)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.selectedStatus)
        assertFalse(state.isLoading)
        assertEquals(2, state.entries.size)
        assertNull(state.errorMessage)
    }

    @Test
    fun selectingStatusChip_filtersEntriesCorrectly() = runTest {
        val repo = FakeApplicationRepository(sampleEntries)
        val viewModel = TrackerViewModel(repo)
        advanceUntilIdle()

        viewModel.onStatusFilterSelected(ApplicationStatus.INTERVIEW)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(ApplicationStatus.INTERVIEW, state.selectedStatus)
        assertEquals(1, state.entries.size)
        assertEquals("Microsoft", state.entries.first().company)
    }

    @Test
    fun repositoryError_preservesCachedDataAndSetsOfflineError() = runTest {
        val repo = FakeApplicationRepository(sampleEntries, shouldFailLoad = true)
        val viewModel = TrackerViewModel(repo)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isOffline)
        assertEquals("Offline error", state.errorMessage)
        assertEquals(2, state.entries.size)
    }
}
