package com.placeverify

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.placeverify.common.Resource
import com.placeverify.domain.models.ApplicationEntry
import com.placeverify.domain.models.ApplicationStatus
import com.placeverify.domain.models.Post
import com.placeverify.domain.models.Verdict
import com.placeverify.domain.repository.ApplicationRepository
import com.placeverify.ui.screens.TrackerScreen
import com.placeverify.ui.theme.PlaceVerifyTheme
import com.placeverify.ui.tracker.TrackerViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrackerScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeUiApplicationRepo : ApplicationRepository {
        private val entries = listOf(
            ApplicationEntry(
                id = "1",
                postId = "post-google-1",
                status = ApplicationStatus.APPLIED,
                note = "Applied via college portal",
                company = "Google",
                role = "Software Engineer Intern",
                deadline = "2026-12-30",
                verdict = Verdict.OFFICIALLY_VERIFIED,
                score = 100,
                updatedAt = "2026-12-01T12:00:00Z",
                createdAt = "2026-12-01T12:00:00Z"
            )
        )

        override fun getApplications(
            statusFilter: ApplicationStatus?,
            forceRefresh: Boolean
        ): Flow<Resource<List<ApplicationEntry>>> {
            val filtered = if (statusFilter == null) entries else entries.filter { it.status == statusFilter }
            return flowOf(Resource.Success(filtered))
        }

        override fun observeApplicationForPost(postId: String): Flow<ApplicationEntry?> =
            flowOf(entries.firstOrNull { it.postId == postId })

        override suspend fun upsertApplication(
            post: Post,
            status: ApplicationStatus,
            note: String
        ): Resource<ApplicationEntry> = Resource.Success(entries.first())

        override suspend fun deleteApplication(postId: String): Resource<Unit> = Resource.Success(Unit)

        override suspend fun syncPendingChanges(): Boolean = true
    }

    @Test
    fun trackerScreen_displaysFilterChipsEntriesAndHandlesCardTap() {
        var clickedPostId: String? = null
        val viewModel = TrackerViewModel(FakeUiApplicationRepo())

        composeTestRule.setContent {
            PlaceVerifyTheme {
                TrackerScreen(
                    onNavigateToFeed = {},
                    onNavigateToPost = { clickedPostId = it },
                    onNavigateToProfile = {},
                    viewModel = viewModel
                )
            }
        }

        composeTestRule.onNodeWithText("Application Tracker").assertIsDisplayed()
        composeTestRule.onNodeWithText("All").assertIsDisplayed()
        composeTestRule.onNodeWithText("Saved").assertIsDisplayed()
        composeTestRule.onNodeWithText("Applied").assertIsDisplayed()
        composeTestRule.onNodeWithText("Google").assertIsDisplayed()
        composeTestRule.onNodeWithText("Software Engineer Intern").assertIsDisplayed()

        composeTestRule.onNodeWithText("Google").performClick()
        assertEquals("post-google-1", clickedPostId)
    }
}
