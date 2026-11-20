package com.placeverify

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.placeverify.domain.models.EmploymentType
import com.placeverify.domain.models.ExtractedDetails
import com.placeverify.domain.models.Post
import com.placeverify.domain.models.PostStatus
import com.placeverify.domain.models.Verdict
import com.placeverify.domain.repository.PostRepository
import com.placeverify.ui.analyze.AnalyzeViewModel
import com.placeverify.ui.screens.AnalyzeScreen
import com.placeverify.ui.theme.PlaceVerifyTheme
import io.mockk.mockk
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AnalyzeScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val mockPostRepository = mockk<PostRepository>(relaxed = true)

    @Test
    fun analyzeScreen_rendersInputAndButtonsProperly() {
        val viewModel = AnalyzeViewModel(mockPostRepository)

        composeTestRule.setContent {
            PlaceVerifyTheme {
                AnalyzeScreen(
                    sharedText = null,
                    onNavigateToPost = {},
                    onNavigateUp = {},
                    viewModel = viewModel
                )
            }
        }

        // Verify title and prompt are displayed
        composeTestRule.onNodeWithText("Analyze Placement Post").assertIsDisplayed()
        composeTestRule.onNodeWithText("Paste Forward or Scan Screenshot").assertIsDisplayed()

        // Verify text input field is displayed
        val inputNode = composeTestRule.onNodeWithContentDescription("Placement message input field")
        inputNode.assertIsDisplayed()

        // Input text
        inputNode.performTextInput("Google Software Engineer 2025 batch CTC 25 LPA")

        // Verify character count updates
        composeTestRule.onNodeWithText("47 characters (source: paste)").assertIsDisplayed()

        // Verify buttons
        composeTestRule.onNodeWithContentDescription("Pick screenshot from gallery for ML Kit OCR").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Verify placement notice with AI").assertIsDisplayed()
    }

    @Test
    fun analyzeScreen_handlesSharedTextAutomatically() {
        val viewModel = AnalyzeViewModel(mockPostRepository)
        val sampleShare = "Microsoft Campus Drive: Eligible branches CSE/IT"

        composeTestRule.setContent {
            PlaceVerifyTheme {
                AnalyzeScreen(
                    sharedText = sampleShare,
                    onNavigateToPost = {},
                    onNavigateUp = {},
                    viewModel = viewModel
                )
            }
        }

        // Input should contain shared text automatically
        composeTestRule.onNodeWithText(sampleShare, substring = true).assertIsDisplayed()
    }
}

