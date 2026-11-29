package com.placeverify

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.placeverify.ui.screens.ScamTipsScreen
import com.placeverify.ui.theme.PlaceVerifyTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScamTipsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun scamTipsScreen_displaysAllSevenTipsAndSupportsBackNavigation() {
        var navigatedUp = false

        composeTestRule.setContent {
            PlaceVerifyTheme {
                ScamTipsScreen(onNavigateUp = { navigatedUp = true })
            }
        }

        composeTestRule.onNodeWithText("Spot a Scam").assertIsDisplayed()
        composeTestRule.onNodeWithText("1. Real companies never ask for money").assertIsDisplayed()
        composeTestRule.onNodeWithText("2. Check the email domain").assertIsDisplayed()

        // Scroll LazyColumn to later tips and verify they render
        val listNode = composeTestRule.onNodeWithTag("scam_tips_list")
        listNode.performScrollToNode(hasText("5. Be suspicious of urgency"))
        composeTestRule.onNodeWithText("5. Be suspicious of urgency").assertIsDisplayed()

        listNode.performScrollToNode(hasText("7. Never share Aadhaar, PAN, bank or OTP early"))
        composeTestRule.onNodeWithText("7. Never share Aadhaar, PAN, bank or OTP early").assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Navigate back").performClick()
        assertTrue(navigatedUp)
    }
}
