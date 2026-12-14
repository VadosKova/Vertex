package com.example.vertex.feature.avatar

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.vertex.R
import com.example.vertex.core.designsystem.theme.VertexTheme
import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.MeasurementSpec
import com.example.vertex.domain.model.PhotoIssue
import com.example.vertex.domain.model.PhotoKind
import com.example.vertex.domain.model.PhotoSlot
import com.example.vertex.feature.avatar.wizard.AvatarWizardScreen
import com.example.vertex.feature.avatar.wizard.AvatarWizardUiState
import com.example.vertex.feature.avatar.wizard.PhotoActions
import com.example.vertex.feature.avatar.wizard.PhotoTestTags
import com.example.vertex.feature.avatar.wizard.WizardActions
import com.example.vertex.feature.avatar.wizard.WizardPhase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PhotoStepTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun str(@StringRes id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private val calls = mutableListOf<String>()
    private val photo = PhotoActions(
        onCamera = { calls += "camera:${it.apiValue}" },
        onGallery = { calls += "gallery:${it.apiValue}" },
        onRemove = { calls += "remove:${it.apiValue}" },
        onGenerate = { calls += "generate" },
    )

    private fun state(slots: Map<PhotoKind, PhotoSlot> = emptyMap(), paths: Map<PhotoKind, String> = emptyMap()) =
        AvatarWizardUiState(
            phase = WizardPhase.READY, spec = MeasurementSpec(emptyList()),
            draft = AvatarDraft(gender = Gender.MALE, currentStep = 4, photoPaths = paths), photoSlots = slots,
        )

    private fun show(state: AvatarWizardUiState, dark: Boolean = false) = rule.setContent {
        VertexTheme(dark) {
            AvatarWizardScreen(
                state, WizardActions(onBack = { calls += "back" }),
                onDismissHelp = {}, onRestoreAccept = {}, onRestoreDecline = {}, onRetryLoad = {},
                photoActions = photo,
            )
        }
    }

    @Test fun empty_showsAllCardsAndDisabledGenerate() {
        show(state())
        rule.onNodeWithText(str(R.string.step4_title)).assertIsDisplayed()
        listOf(R.string.photo_front_title, R.string.photo_front_hint, R.string.photo_left_title,
            R.string.photo_right_title, R.string.photo_banner_title)
            .forEach { rule.onNodeWithText(str(it)).performScrollTo().assertIsDisplayed() }
        rule.onNodeWithText(str(R.string.wizard_step_counter, 4)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.wizard_percent, 100)).assertIsDisplayed()
        rule.onNodeWithTag(PhotoTestTags.GENERATE).assertIsNotEnabled()
        rule.onNodeWithContentDescription(str(R.string.action_back)).performClick()
        assertEquals(listOf("back"), calls)
    }

    @Test fun sourceChipsReportTheSlot() {
        show(state(), dark = true)
        rule.onNodeWithTag(PhotoTestTags.camera(PhotoKind.FRONT)).performClick()
        rule.onNodeWithTag(PhotoTestTags.gallery(PhotoKind.FRONT)).performClick()
        rule.onNodeWithTag(PhotoTestTags.camera(PhotoKind.PROFILE_LEFT)).performScrollTo().performClick()
        rule.onNodeWithTag(PhotoTestTags.gallery(PhotoKind.PROFILE_RIGHT)).performScrollTo().performClick()
        assertEquals(
            listOf("camera:front", "gallery:front", "camera:profile_left", "gallery:profile_right"),
            calls,
        )
    }

    @Test fun processing_hidesChipsAndShowsProgressText() {
        show(state(slots = mapOf(PhotoKind.FRONT to PhotoSlot.Processing)))
        rule.onNodeWithText(str(R.string.photo_front_checking)).assertIsDisplayed()
        rule.onNodeWithTag(PhotoTestTags.camera(PhotoKind.FRONT)).assertDoesNotExist()
        rule.onNodeWithTag(PhotoTestTags.GENERATE).assertIsNotEnabled()
    }

    @Test fun accepted_enablesGenerate() {
        val path = "/data/none/front.jpg"
        show(state(slots = mapOf(PhotoKind.FRONT to PhotoSlot.Accepted(path)), paths = mapOf(PhotoKind.FRONT to path)))
        rule.onNodeWithText(str(R.string.photo_front_accepted_title)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.photo_front_accepted_hint)).assertIsDisplayed()
        rule.onNodeWithTag(PhotoTestTags.GENERATE).assertIsEnabled().performClick()
        assertEquals(listOf("generate"), calls)
    }

    @Test fun rejected_showsReasonsAndAdviceBanner() {
        val issues = linkedSetOf(PhotoIssue.BLURRY, PhotoIssue.TOO_DARK)
        show(state(slots = mapOf(PhotoKind.FRONT to PhotoSlot.Rejected(issues, previewPath = null))))
        rule.onNodeWithText(str(R.string.photo_front_rejected_title)).assertIsDisplayed()
        rule.onNodeWithText("${str(R.string.photo_issue_short_blurry)} • ${str(R.string.photo_issue_short_too_dark)}").assertIsDisplayed()
        rule.onNodeWithText(str(R.string.photo_banner_error_title)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("${str(R.string.photo_issue_blurry)} ${str(R.string.photo_issue_too_dark)}").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(PhotoTestTags.GENERATE).assertIsNotEnabled()
    }

    @Test fun optionalPhoto_canBeRemoved() {
        val path = "/data/none/left.jpg"
        show(state(slots = mapOf(PhotoKind.PROFILE_LEFT to PhotoSlot.Accepted(path)), paths = mapOf(PhotoKind.PROFILE_LEFT to path)))
        rule.onNodeWithText(str(R.string.photo_added)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(PhotoTestTags.remove(PhotoKind.PROFILE_LEFT)).performScrollTo().performClick()
        assertEquals(listOf("remove:profile_left"), calls)
    }
}
