package com.example.vertex.feature.avatar.wizard

import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.PhotoKind
import com.example.vertex.domain.model.PhotoSlot
import com.example.vertex.domain.model.MeasurementSpec
import com.example.vertex.domain.repository.RestorableDraft
import com.example.vertex.domain.validation.AvatarValidator
import com.example.vertex.domain.validation.GeneralField
import com.example.vertex.domain.validation.Issue

const val WIZARD_STEPS = 4

private val GENERAL_FIELDS = setOf(GeneralField.AGE, GeneralField.HEIGHT, GeneralField.WEIGHT)

enum class WizardPhase { LOADING, READY, FAILED }

data class AvatarWizardUiState(
    val phase: WizardPhase = WizardPhase.LOADING,
    val loadError: ApiError? = null,
    val spec: MeasurementSpec? = null,
    val draft: AvatarDraft = AvatarDraft(),
    val language: String = "uk",
    val advancedOpen: Set<Int> = emptySet(),
    val touched: Set<String> = emptySet(),
    val restorePrompt: RestorableDraft? = null,
    val helpFieldKey: String? = null,
    val photoSlots: Map<PhotoKind, PhotoSlot> = emptyMap(),
) {
    val step: Int get() = draft.currentStep

    fun stepIssues(step: Int = this.step): Map<String, Issue> =
        spec?.let { AvatarValidator.validateStep(it, draft, step).issues } ?: emptyMap()

    fun canProceed(step: Int = this.step): Boolean =
        spec != null && stepIssues(step).isEmpty() &&
            !(step == WIZARD_STEPS && photoSlots.values.any { it is PhotoSlot.Processing })

    fun visibleIssues(step: Int = this.step): Map<String, Issue> =
        stepIssues(step).filter { (key, issue) ->
            key in touched && (issue != Issue.Required || key in GENERAL_FIELDS)
        }

    fun missingRequired(step: Int = this.step): List<String> =
        stepIssues(step).filterValues { it == Issue.Required }.keys.filter { it != GeneralField.FRONT_PHOTO }
            .filter { it in AvatarValidator.REQUIRED_MEASUREMENTS }
}

object WizardDefaults {
    fun draftFor(gender: Gender?): AvatarDraft = when (gender) {
        Gender.FEMALE -> AvatarDraft(gender = gender, age = 25, heightCm = 165.0, weightKg = 60.0)
        else -> AvatarDraft(gender = gender ?: Gender.MALE, age = 25, heightCm = 178.0, weightKg = 75.0)
    }
}
