package com.example.vertex.feature.avatar.wizard

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vertex.R
import com.example.vertex.core.designsystem.component.VertexPrimaryButton
import com.example.vertex.core.designsystem.component.WizardTopBar
import com.example.vertex.core.designsystem.theme.VertexTheme
import com.example.vertex.core.util.NumberText

@Composable
fun AvatarWizardRoute(
    viewModel: AvatarWizardViewModel = viewModel(factory = AvatarWizardViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    BackHandler(enabled = state.phase == WizardPhase.READY && state.step > 1 && state.restorePrompt == null) {
        viewModel.onBack()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.flush() }

    AvatarWizardScreen(
        state = state,
        actions = WizardActions(
            onHeightChange = viewModel::onHeightChange,
            onWeightChange = viewModel::onWeightChange,
            onAgeChange = viewModel::onAgeChange,
            onBodyTypeSelect = viewModel::onBodyTypeSelect,
            onMeasurementChange = viewModel::onMeasurementChange,
            onToggleAdvanced = viewModel::onToggleAdvanced,
            onShowHelp = viewModel::onShowHelp,
            onNext = viewModel::onNext,
            onBack = viewModel::onBack,
        ),
        onDismissHelp = viewModel::onDismissHelp,
        onRestoreAccept = viewModel::onRestoreAccept,
        onRestoreDecline = viewModel::onRestoreDecline,
        onRetryLoad = viewModel::onRetryLoad,
    )
}

@Composable
fun AvatarWizardScreen(
    state: AvatarWizardUiState,
    actions: WizardActions,
    onDismissHelp: () -> Unit,
    onRestoreAccept: () -> Unit,
    onRestoreDecline: () -> Unit,
    onRetryLoad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (state.phase) {
            WizardPhase.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            WizardPhase.FAILED -> LoadFailed(onRetryLoad)
            WizardPhase.READY -> {
                AnimatedContent(
                    targetState = state.step,
                    transitionSpec = {
                        val forward = targetState > initialState
                        (slideInHorizontally { if (forward) it else -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { if (forward) -it / 3 else it } + fadeOut())
                    },
                    label = "wizardStep",
                ) { step ->
                    when (step) {
                        1 -> GeneralStep(state, actions)
                        2, 3 -> MeasurementsStep(step, state, actions)
                        else -> PhotoStepPlaceholder(actions.onBack)
                    }
                }
            }
        }

        val helpKey = state.helpFieldKey
        val spec = state.spec
        val helpField = if (helpKey != null && spec != null) spec.field(helpKey) else null
        if (helpField != null && spec != null) {
            val valueText = state.draft.measurements[helpField.key]?.let {
                "${NumberText.format(it)} ${unitLabel(helpField.unit)}"
            }
            MeasureHelpSheet(helpField, spec, state.language, valueText, onDismissHelp)
        }

        state.restorePrompt?.let { prompt ->
            DraftRestoreDialog(
                savedAtMillis = prompt.draft.updatedAtMillis,
                step = prompt.draft.currentStep,
                onContinue = onRestoreAccept,
                onRestart = onRestoreDecline,
            )
        }
    }
}

@Composable
private fun LoadFailed(onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(stringResource(R.string.wizard_load_error_title), style = MaterialTheme.typography.headlineMedium.copy(fontSize = 20.sp, lineHeight = 26.sp), color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
        Text(stringResource(R.string.wizard_load_error_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        VertexPrimaryButton(stringResource(R.string.wizard_retry), onRetry, Modifier.padding(top = 12.dp).fillMaxWidth())
    }
}

@Composable
private fun PhotoStepPlaceholder(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        WizardTopBar(title = stringResource(R.string.wizard_step_counter, 4), onBack = onBack)
        Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.step4_placeholder), color = MaterialTheme.colorScheme.onBackground)
        }
    }
}
