package com.example.vertex.feature.avatar

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.vertex.R
import com.example.vertex.core.designsystem.theme.VertexTheme
import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.BodyType
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.LocalizedList
import com.example.vertex.domain.model.LocalizedText
import com.example.vertex.domain.model.MeasurementField
import com.example.vertex.domain.model.MeasurementGroup
import com.example.vertex.domain.model.MeasurementSpec
import com.example.vertex.domain.model.MeasurementUnit
import com.example.vertex.domain.repository.DraftSource
import com.example.vertex.domain.repository.RestorableDraft
import com.example.vertex.domain.validation.GeneralField
import com.example.vertex.feature.avatar.wizard.AvatarWizardScreen
import com.example.vertex.feature.avatar.wizard.AvatarWizardUiState
import com.example.vertex.feature.avatar.wizard.WizardActions
import com.example.vertex.feature.avatar.wizard.WizardDefaults
import com.example.vertex.feature.avatar.wizard.WizardPhase
import com.example.vertex.feature.avatar.wizard.WizardTestTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AvatarWizardScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun str(@StringRes id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun field(key: String, step: Int, order: Int, advanced: Boolean = false, min: Double = 40.0, max: Double = 160.0,
                      unit: MeasurementUnit = MeasurementUnit.CM, group: MeasurementGroup = MeasurementGroup.TORSO) =
        MeasurementField(key, group, min, max, unit, step, advanced, order,
            hint = LocalizedText("Підказка $key", "Hint $key"),
            guide = LocalizedList(listOf("Крок А $key", "Крок Б $key", "Крок В $key"), listOf("A", "B", "C")))

    private val spec = MeasurementSpec(listOf(
        field("shoulder_width", 2, 1, min = 30.0, max = 60.0),
        field("chest_circumference", 2, 2, min = 60.0, max = 160.0),
        field("waist_circumference", 2, 4, min = 45.0, max = 160.0),
        field("bicep_flexed", 2, 9, advanced = true, min = 20.0, max = 55.0, group = MeasurementGroup.ARMS),
        field("hip_circumference", 3, 11, min = 70.0, max = 170.0, group = MeasurementGroup.LOWER),
        field("foot_size_eu", 3, 15, min = 34.0, max = 50.0, unit = MeasurementUnit.EU, group = MeasurementGroup.FOOT),
    ))

    private val calls = mutableListOf<String>()
    private val actions = WizardActions(
        onHeightChange = { calls += "height=$it" },
        onWeightChange = { calls += "weight=$it" },
        onAgeChange = { calls += "age=$it" },
        onBodyTypeSelect = { calls += "body=$it" },
        onMeasurementChange = { k, v -> calls += "m:$k=$v" },
        onToggleAdvanced = { calls += "advanced=$it" },
        onShowHelp = { calls += "help=$it" },
        onNext = { calls += "next" },
        onBack = { calls += "back" },
    )

    private fun ready(
        step: Int = 1,
        draft: AvatarDraft = WizardDefaults.draftFor(Gender.MALE),
        advancedOpen: Set<Int> = emptySet(),
        touched: Set<String> = emptySet(),
        help: String? = null,
        restore: RestorableDraft? = null,
        phase: WizardPhase = WizardPhase.READY,
    ) = AvatarWizardUiState(
        phase = phase, loadError = if (phase == WizardPhase.FAILED) ApiError.NetworkUnavailable else null,
        spec = spec, draft = draft.copy(currentStep = step), advancedOpen = advancedOpen,
        touched = touched, helpFieldKey = help, restorePrompt = restore,
    )

    private fun show(state: AvatarWizardUiState, dark: Boolean = false) = rule.setContent {
        VertexTheme(dark) {
            AvatarWizardScreen(
                state, actions,
                onDismissHelp = { calls += "dismissHelp" }, onRestoreAccept = { calls += "restoreAccept" },
                onRestoreDecline = { calls += "restoreDecline" }, onRetryLoad = { calls += "retry" },
            )
        }
    }

    @Test fun step1_showsContentWithoutBackArrow() {
        show(ready())
        listOf(R.string.step1_title, R.string.field_height, R.string.field_weight, R.string.field_age,
            R.string.body_type_label, R.string.body_mesomorph)
            .forEach { rule.onNodeWithText(str(it)).assertIsDisplayed() }
        rule.onNodeWithText(str(R.string.wizard_step_counter, 1)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.wizard_percent, 25)).assertIsDisplayed()
        rule.onNodeWithContentDescription(str(R.string.action_back)).assertDoesNotExist()
        rule.onNodeWithTag(WizardTestTags.NEXT).assertIsEnabled()
    }

    @Test fun step1_invalidHeightDisablesNextAndExplainsWhy() {
        val draft = WizardDefaults.draftFor(Gender.MALE).copy(heightCm = 300.0)
        show(ready(draft = draft, touched = setOf(GeneralField.HEIGHT)), dark = true)
        rule.onNodeWithTag(WizardTestTags.NEXT).assertIsNotEnabled()
        rule.onNodeWithText(str(R.string.issue_range, "100", "250", str(R.string.unit_cm))).assertIsDisplayed()
    }

    @Test fun step1_typingAndBodyTypeAndNextReachTheViewModel() {
        show(ready())
        rule.onNodeWithTag(WizardTestTags.HEIGHT).performTextReplacement("190")
        rule.onNodeWithText(str(R.string.body_endomorph)).performClick()
        rule.onNodeWithTag(WizardTestTags.NEXT).performClick()
        assertEquals(listOf("height=190.0", "body=${BodyType.ENDOMORPH}", "next"), calls)
    }

    @Test fun step2_showsBasicCardsBackButtonAndRequiredHint() {
        show(ready(step = 2))
        listOf(R.string.measure_shoulder_width, R.string.measure_chest, R.string.measure_waist)
            .forEach { rule.onNodeWithText(str(it)).assertIsDisplayed() }
        rule.onNodeWithText(str(R.string.measure_bicep_flexed)).assertDoesNotExist()
        rule.onNodeWithContentDescription(str(R.string.action_back)).performClick()
        rule.onNodeWithText(str(R.string.required_hint, str(R.string.measure_chest) + ", " + str(R.string.measure_waist)))
            .assertIsDisplayed()
        rule.onNodeWithTag(WizardTestTags.NEXT).assertIsNotEnabled()
        assertEquals(listOf("back"), calls)
    }

    @Test fun step2_infoIconOpensHelpForThatField() {
        show(ready(step = 2))
        rule.onNodeWithContentDescription(str(R.string.info_cd, str(R.string.measure_chest))).performClick()
        assertEquals(listOf("help=chest_circumference"), calls)
    }

    @Test fun step2_accordionShowsCountAndRevealsAdvancedFields() {
        show(ready(step = 2))
        rule.onNodeWithText(str(R.string.advanced_title)).performScrollTo().performClick()
        rule.onNodeWithText(str(R.string.advanced_count, 1)).assertExists()
        assertEquals(listOf("advanced=2"), calls)
    }

    @Test fun step2_expandedAccordionShowsAdvancedCard() {
        show(ready(step = 2, advancedOpen = setOf(2)))
        rule.onNodeWithText(str(R.string.measure_bicep_flexed)).performScrollTo().assertIsDisplayed()
    }

    @Test fun step2_typingAMeasurementReportsTheNumber() {
        show(ready(step = 2))
        rule.onNodeWithTag(WizardTestTags.measurement("chest_circumference")).performTextReplacement("98")
        assertEquals(listOf("m:chest_circumference=98.0"), calls)
    }

    @Test fun step2_requiredMeasurementsEnableNext() {
        val draft = WizardDefaults.draftFor(Gender.MALE)
            .copy(measurements = mapOf("chest_circumference" to 100.0, "waist_circumference" to 80.0))
        show(ready(step = 2, draft = draft))
        rule.onNodeWithTag(WizardTestTags.NEXT).assertIsEnabled().performClick()
        assertEquals(listOf("next"), calls)
    }

    @Test fun step2_outOfRangeValueShowsALabelledError() {
        val draft = WizardDefaults.draftFor(Gender.MALE)
            .copy(measurements = mapOf("chest_circumference" to 10.0, "waist_circumference" to 80.0))
        show(ready(step = 2, draft = draft, touched = setOf("chest_circumference")))
        val message = str(R.string.issue_range, "60", "160", str(R.string.unit_cm))
        rule.onNodeWithText("${str(R.string.measure_chest)}: $message").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag(WizardTestTags.NEXT).assertIsNotEnabled()
    }

    @Test fun step3_showsTapeBannerAndShoeSize() {
        show(ready(step = 3))
        rule.onNodeWithText(str(R.string.tape_banner_title)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.measure_foot_size)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.wizard_step_counter, 3)).assertIsDisplayed()
    }

    @Test fun helpSheet_showsTitleStepsAndCloses() {
        show(ready(step = 2, help = "chest_circumference"))
        rule.onNodeWithText(str(R.string.help_title, str(R.string.measure_chest))).assertIsDisplayed()
        listOf("Крок А chest_circumference", "Крок Б chest_circumference", "Крок В chest_circumference")
            .forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.onNodeWithText(str(R.string.help_got_it)).performClick()
        assertEquals(listOf("dismissHelp"), calls)
    }

    @Test fun draftDialog_showsAndBothButtonsWork() {
        val draft = AvatarDraft(gender = Gender.MALE, age = 30, currentStep = 3, updatedAtMillis = 0)
        show(ready(restore = RestorableDraft(draft, DraftSource.LOCAL)))
        rule.onNodeWithText(str(R.string.draft_title)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.draft_saved_unknown, 3)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.draft_continue)).performClick()
        rule.onNodeWithText(str(R.string.draft_restart)).performClick()
        assertEquals(listOf("restoreAccept", "restoreDecline"), calls)
    }

    @Test fun loadFailure_offersRetry() {
        show(ready(phase = WizardPhase.FAILED))
        rule.onNodeWithText(str(R.string.wizard_load_error_title)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.wizard_retry)).performClick()
        assertEquals(listOf("retry"), calls)
    }
}
