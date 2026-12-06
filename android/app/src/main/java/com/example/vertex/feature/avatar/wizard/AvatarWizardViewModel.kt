package com.example.vertex.feature.avatar.wizard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.vertex.VertexApp
import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.BodyType
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.repository.AvatarDraftRepository
import com.example.vertex.domain.repository.MeasurementSpecRepository
import com.example.vertex.domain.repository.SessionStorage
import com.example.vertex.domain.validation.GeneralField
import java.util.Locale
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch


@OptIn(FlowPreview::class)
class AvatarWizardViewModel(
    private val specRepository: MeasurementSpecRepository,
    private val draftRepository: AvatarDraftRepository,
    private val sessionStorage: SessionStorage,
    private val language: String,
    private val autosaveDelayMs: Long = 400,
    private val remoteSyncDelayMs: Long = 3_000,
) : ViewModel() {

    private val _state = MutableStateFlow(AvatarWizardUiState(language = language))
    val state: StateFlow<AvatarWizardUiState> = _state.asStateFlow()

    private var userId: Int = 0
    private var sessionGender: Gender? = null
    private var userEdited = false

    init {
        load()
        startAutosave()
    }

    fun onRetryLoad() = load()

    private fun load() {
        _state.update { it.copy(phase = WizardPhase.LOADING, loadError = null) }
        viewModelScope.launch {
            val session = sessionStorage.session.first()
            if (session == null) {
                _state.update { it.copy(phase = WizardPhase.FAILED, loadError = ApiError.Unauthorized) }
                return@launch
            }
            userId = session.user.id
            sessionGender = Gender.entries.firstOrNull { it.apiValue == session.user.gender }

            val specJob = async { specRepository.getSpec() }
            val restoreJob = async { draftRepository.restore(userId) }

            when (val spec = specJob.await()) {
                is ApiResult.Failure ->
                    _state.update { it.copy(phase = WizardPhase.FAILED, loadError = spec.error) }
                is ApiResult.Success -> {
                    val restorable = restoreJob.await()
                    _state.update {
                        it.copy(
                            phase = WizardPhase.READY,
                            spec = spec.value,
                            draft = WizardDefaults.draftFor(sessionGender),
                            restorePrompt = restorable,
                        )
                    }
                }
            }
        }
    }

    fun onRestoreAccept() {
        val restorable = _state.value.restorePrompt ?: return
        val restored = restorable.draft.let { d ->
            if (d.gender == null) d.copy(gender = sessionGender ?: Gender.MALE) else d
        }
        _state.update {
            it.copy(
                draft = restored,
                restorePrompt = null,
                touched = restored.measurements.keys + touchedGeneral(restored),
            )
        }
    }

    fun onRestoreDecline() {
        _state.update { it.copy(restorePrompt = null) }
        viewModelScope.launch { draftRepository.discard(userId) }
    }

    private fun touchedGeneral(d: AvatarDraft): Set<String> = buildSet {
        if (d.age != null) add(GeneralField.AGE)
        if (d.heightCm != null) add(GeneralField.HEIGHT)
        if (d.weightKg != null) add(GeneralField.WEIGHT)
    }

    fun onHeightChange(value: Double?) = edit(GeneralField.HEIGHT) { it.copy(heightCm = value) }
    fun onWeightChange(value: Double?) = edit(GeneralField.WEIGHT) { it.copy(weightKg = value) }
    fun onAgeChange(value: Double?) = edit(GeneralField.AGE) { it.copy(age = value?.toInt()) }
    fun onBodyTypeSelect(type: BodyType) = edit(null) { it.copy(bodyType = type) }

    fun onMeasurementChange(key: String, value: Double?) = edit(key) { d ->
        d.copy(measurements = if (value == null) d.measurements - key else d.measurements + (key to value))
    }

    private fun edit(touchedKey: String?, transform: (AvatarDraft) -> AvatarDraft) {
        userEdited = true
        _state.update {
            it.copy(
                draft = transform(it.draft),
                touched = if (touchedKey != null) it.touched + touchedKey else it.touched,
            )
        }
    }

    fun onToggleAdvanced(step: Int) = _state.update {
        it.copy(advancedOpen = if (step in it.advancedOpen) it.advancedOpen - step else it.advancedOpen + step)
    }

    fun onShowHelp(key: String) = _state.update { it.copy(helpFieldKey = key) }
    fun onDismissHelp() = _state.update { it.copy(helpFieldKey = null) }

    fun onNext() {
        val current = _state.value
        if (!current.canProceed()) {
            _state.update { it.copy(touched = it.touched + it.stepIssues().keys) }
            return
        }
        if (current.step >= WIZARD_STEPS) return
        userEdited = true
        _state.update { it.copy(draft = it.draft.copy(currentStep = it.step + 1)) }
        flush()
    }
    fun onBack() {
        if (_state.value.step <= 1) return
        userEdited = true
        _state.update { it.copy(draft = it.draft.copy(currentStep = it.step - 1)) }
        flush()
    }
    fun flush() {
        if (!userEdited) return
        val draft = _state.value.draft
        viewModelScope.launch {
            draftRepository.saveLocal(userId, draft)
            draftRepository.syncRemote(draft)
        }
    }

    private fun startAutosave() {
        val drafts = _state.map { it.draft }.distinctUntilChanged().drop(1)
        viewModelScope.launch {
            drafts.debounce(autosaveDelayMs).collect { draft ->
                if (userEdited) draftRepository.saveLocal(userId, draft)
            }
        }
        viewModelScope.launch {
            drafts.debounce(remoteSyncDelayMs).collect { draft ->
                if (userEdited) draftRepository.syncRemote(draft)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as VertexApp
                val container = app.container
                AvatarWizardViewModel(
                    specRepository = container.measurementSpecRepository,
                    draftRepository = container.avatarDraftRepository,
                    sessionStorage = container.sessionStorage,
                    language = if (Locale.getDefault().language == "uk") "uk" else "en",
                )
            }
        }
    }
}
