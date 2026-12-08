package com.example.vertex.feature.postauth

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.vertex.R
import com.example.vertex.core.designsystem.theme.VertexTheme
import com.example.vertex.domain.model.ApiError
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PostAuthScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun errorShowsMessageAndRetry() {
        var retries = 0
        rule.setContent {
            VertexTheme(false) { PostAuthScreen(PostAuthUiState(isLoading = false, error = ApiError.NetworkUnavailable), { retries++ }) }
        }
        rule.onNodeWithText(rule.activity.getString(R.string.postauth_error_title)).assertIsDisplayed()
        rule.onNodeWithText(rule.activity.getString(R.string.wizard_retry)).performClick()
        assertEquals(1, retries)
    }

    @Test fun loadingShowsNoErrorText() {
        rule.setContent { VertexTheme(false) { PostAuthScreen(PostAuthUiState(), {}) } }
        rule.onNodeWithText(rule.activity.getString(R.string.postauth_error_title)).assertDoesNotExist()
    }
}
