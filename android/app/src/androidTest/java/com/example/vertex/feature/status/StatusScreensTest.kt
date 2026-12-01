package com.example.vertex.feature.status

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.vertex.R
import com.example.vertex.core.designsystem.theme.VertexTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class StatusScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun str(@StringRes id: Int) = rule.activity.getString(id)

    private var homes = 0; private var backs = 0; private var retries = 0; private var offlines = 0

    @Test fun notFound_showsContentAndHandlesClicks() {
        rule.setContent { VertexTheme(false) { NotFoundScreen(onHomeClick = { homes++ }, onBackClick = { backs++ }) } }
        listOf(R.string.not_found_title, R.string.not_found_message, R.string.not_found_home, R.string.not_found_back)
            .forEach { rule.onNodeWithText(str(it)).assertIsDisplayed() }
        assertEquals(2, rule.onAllNodesWithText("4").fetchSemanticsNodes().size)
        rule.onNodeWithText(str(R.string.not_found_home)).performClick()
        rule.onNodeWithText(str(R.string.not_found_back)).performClick()
        assertEquals(1, homes); assertEquals(1, backs)
    }

    @Test fun noNetwork_showsContentAndHandlesClicks() {
        rule.setContent {
            VertexTheme(true) { NoNetworkScreen(onRetryClick = { retries++ }, onContinueOfflineClick = { offlines++ }) }
        }
        listOf(R.string.no_network_title, R.string.no_network_message, R.string.no_network_retry, R.string.no_network_offline)
            .forEach { rule.onNodeWithText(str(it)).assertIsDisplayed() }
        rule.onNodeWithText(str(R.string.no_network_retry)).performClick()
        rule.onNodeWithText(str(R.string.no_network_offline)).performScrollTo().performClick()
        assertEquals(1, retries); assertEquals(1, offlines)
    }
}
