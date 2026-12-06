package com.example.vertex.feature.avatar.wizard

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vertex.R
import com.example.vertex.core.designsystem.component.AccordionHeader
import com.example.vertex.core.designsystem.component.FieldErrorRow
import com.example.vertex.core.designsystem.component.InfoBanner
import com.example.vertex.core.designsystem.component.NumberInput
import com.example.vertex.core.designsystem.component.SegmentedCard
import com.example.vertex.core.designsystem.component.VertexPrimaryButton
import com.example.vertex.core.designsystem.component.VertexSlider
import com.example.vertex.core.designsystem.component.WizardProgress
import com.example.vertex.core.designsystem.component.WizardTopBar
import com.example.vertex.core.designsystem.theme.Inter
import com.example.vertex.core.designsystem.theme.Outfit
import com.example.vertex.core.designsystem.theme.VertexTheme
import com.example.vertex.domain.model.BodyType
import com.example.vertex.domain.model.MeasurementField
import com.example.vertex.domain.validation.AvatarValidator
import com.example.vertex.domain.validation.GeneralField
import com.example.vertex.domain.validation.Issue

object WizardTestTags {
    const val HEIGHT = "wizard_height"
    const val WEIGHT = "wizard_weight"
    const val AGE = "wizard_age"
    const val NEXT = "wizard_next"
    fun measurement(key: String) = "wizard_m_$key"
}

data class WizardActions(
    val onHeightChange: (Double?) -> Unit = {},
    val onWeightChange: (Double?) -> Unit = {},
    val onAgeChange: (Double?) -> Unit = {},
    val onBodyTypeSelect: (BodyType) -> Unit = {},
    val onMeasurementChange: (String, Double?) -> Unit = { _, _ -> },
    val onToggleAdvanced: (Int) -> Unit = {},
    val onShowHelp: (String) -> Unit = {},
    val onNext: () -> Unit = {},
    val onBack: () -> Unit = {},
)

@Composable
fun StepScaffold(
    step: Int,
    title: String,
    subtitle: String,
    canProceed: Boolean,
    onNext: () -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    footerHint: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WizardTopBar(title = stringResource(R.string.wizard_step_counter, step), onBack = onBack)
        WizardProgress(
            fraction = step / WIZARD_STEPS.toFloat(),
            percentLabel = stringResource(R.string.wizard_percent, step * 100 / WIZARD_STEPS),
        )
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp, lineHeight = 30.sp),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
        if (footerHint != null) {
            Text(footerHint, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        VertexPrimaryButton(
            text = stringResource(R.string.wizard_next),
            onClick = onNext,
            enabled = canProceed,
            iconRes = R.drawable.ic_arrow_right,
            modifier = Modifier.fillMaxWidth().testTag(WizardTestTags.NEXT),
        )
    }
}

@Composable
fun GeneralStep(state: AvatarWizardUiState, actions: WizardActions, modifier: Modifier = Modifier) {
    val draft = state.draft
    val issues = state.visibleIssues(1)
    StepScaffold(
        step = 1,
        title = stringResource(R.string.step1_title),
        subtitle = stringResource(R.string.step1_subtitle),
        canProceed = state.canProceed(1),
        onNext = actions.onNext,
        onBack = null,
        modifier = modifier,
    ) {
        GeneralFieldBlock(
            label = stringResource(R.string.field_height), unit = stringResource(R.string.unit_cm),
            value = draft.heightCm, onChange = actions.onHeightChange,
            range = AvatarValidator.HEIGHT_RANGE.start.toFloat()..AvatarValidator.HEIGHT_RANGE.endInclusive.toFloat(),
            issue = issues[GeneralField.HEIGHT], field = GeneralField.HEIGHT, tag = WizardTestTags.HEIGHT,
        )
        GeneralFieldBlock(
            label = stringResource(R.string.field_weight), unit = stringResource(R.string.unit_kg),
            value = draft.weightKg, onChange = actions.onWeightChange,
            range = AvatarValidator.WEIGHT_RANGE.start.toFloat()..AvatarValidator.WEIGHT_RANGE.endInclusive.toFloat(),
            issue = issues[GeneralField.WEIGHT], field = GeneralField.WEIGHT, tag = WizardTestTags.WEIGHT,
        )
        GeneralFieldBlock(
            label = stringResource(R.string.field_age), unit = stringResource(R.string.unit_years),
            value = draft.age?.toDouble(), onChange = actions.onAgeChange, allowDecimal = false,
            range = AvatarValidator.AGE_RANGE.first.toFloat()..AvatarValidator.AGE_RANGE.last.toFloat(),
            issue = issues[GeneralField.AGE], field = GeneralField.AGE, tag = WizardTestTags.AGE,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.body_type_label), style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, lineHeight = 18.sp), color = MaterialTheme.colorScheme.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BodyTypeOption(BodyType.ECTOMORPH, R.string.body_ectomorph, R.string.body_ectomorph_caption, draft.bodyType, actions.onBodyTypeSelect, Modifier.weight(1f))
                BodyTypeOption(BodyType.MESOMORPH, R.string.body_mesomorph, R.string.body_mesomorph_caption, draft.bodyType, actions.onBodyTypeSelect, Modifier.weight(1f))
                BodyTypeOption(BodyType.ENDOMORPH, R.string.body_endomorph, R.string.body_endomorph_caption, draft.bodyType, actions.onBodyTypeSelect, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BodyTypeOption(
    type: BodyType, titleRes: Int, captionRes: Int, selected: BodyType,
    onSelect: (BodyType) -> Unit, modifier: Modifier,
) {
    SegmentedCard(stringResource(titleRes), stringResource(captionRes), selected == type, { onSelect(type) }, modifier)
}

@Composable
private fun GeneralFieldBlock(
    label: String,
    unit: String,
    value: Double?,
    onChange: (Double?) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    issue: Issue?,
    field: String,
    tag: String,
    allowDecimal: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val isError = issue != null
    val shape = RoundedCornerShape(12.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, lineHeight = 18.sp), color = colors.onSurface)
        Box(
            Modifier.fillMaxWidth().height(52.dp)
                .background(colors.surface, shape)
                .border(if (isError) 1.5.dp else 1.dp, if (isError) colors.error else VertexTheme.extraColors.inputBorder, shape)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            NumberInput(
                value = value, onValueChange = onChange, expand = true, allowDecimal = allowDecimal,
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
                unit = unit, unitStyle = MaterialTheme.typography.bodyMedium,
                textColor = if (isError) colors.error else colors.onSurface,
                modifier = Modifier.testTag(tag),
            )
        }
        VertexSlider(
            value = value?.toFloat(), onValueChange = { onChange(it.toDouble()) },
            min = range.start, max = range.endInclusive, isError = isError,
            description = stringResource(R.string.slider_cd, label),
        )
        if (issue != null) FieldErrorRow(issueMessage(field, issue, unit))
    }
}

@Composable
fun MeasurementsStep(
    step: Int,
    state: AvatarWizardUiState,
    actions: WizardActions,
    modifier: Modifier = Modifier,
) {
    val spec = state.spec ?: return
    val basic = spec.fieldsForStep(step, includeAdvanced = false)
    val advanced = spec.fieldsForStep(step, includeAdvanced = true).filter { it.isAdvanced }
    val expanded = step in state.advancedOpen
    val visible = state.visibleIssues(step)
    val missing = state.missingRequired(step)

    val missingLabels = missing.map { key ->
        MeasurementLabels.labelRes(key)?.let { stringResource(it) } ?: MeasurementLabels.prettify(key)
    }

    StepScaffold(
        step = step,
        title = stringResource(if (step == 2) R.string.step2_title else R.string.step3_title),
        subtitle = stringResource(if (step == 2) R.string.step2_subtitle else R.string.step3_subtitle),
        canProceed = state.canProceed(step),
        onNext = actions.onNext,
        onBack = actions.onBack,
        footerHint = if (missing.isNotEmpty() && visible.isEmpty()) {
            stringResource(R.string.required_hint, missingLabels.joinToString(", "))
        } else null,
        modifier = modifier,
    ) {
        if (step == 3) InfoBanner(stringResource(R.string.tape_banner_title), stringResource(R.string.tape_banner_text))

        MeasurementGrid(basic, state, visible, actions)

        if (visible.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                visible.forEach { (key, issue) ->
                    val field = spec.field(key)
                    val unit = field?.let { unitLabel(it.unit) }.orEmpty()
                    val message = issueMessage(key, issue, unit)
                    FieldErrorRow(if (issue is Issue.Relation) message else "${measurementLabel(key)}: $message")
                }
            }
        }

        if (advanced.isNotEmpty()) {
            AccordionHeader(
                title = stringResource(R.string.advanced_title),
                countLabel = stringResource(R.string.advanced_count, advanced.size),
                expanded = expanded,
                onToggle = { actions.onToggleAdvanced(step) },
            )
            Column(Modifier.animateContentSize()) {
                if (expanded) MeasurementGrid(advanced, state, visible, actions)
            }
        }
    }
}

@Composable
private fun MeasurementGrid(
    fields: List<MeasurementField>,
    state: AvatarWizardUiState,
    visibleIssues: Map<String, Issue>,
    actions: WizardActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        fields.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { field ->
                    MeasurementCard(
                        field = field,
                        value = state.draft.measurements[field.key],
                        isError = field.key in visibleIssues,
                        onChange = { actions.onMeasurementChange(field.key, it) },
                        onInfo = { actions.onShowHelp(field.key) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun MeasurementCard(
    field: MeasurementField,
    value: Double?,
    isError: Boolean,
    onChange: (Double?) -> Unit,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val label = measurementLabel(field.key)
    val unit = unitLabel(field.unit)
    Column(
        modifier = modifier.height(96.dp)
            .background(colors.surface, shape)
            .border(if (isError) 1.5.dp else 1.dp, if (isError) colors.error else VertexTheme.extraColors.inputBorder, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 14.sp), color = colors.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Icon(
                painter = painterResource(R.drawable.ic_info),
                contentDescription = stringResource(R.string.info_cd, label),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(16.dp).clickable(role = Role.Button, onClick = onInfo),
            )
        }
        NumberInput(
            value = value, onValueChange = onChange, unit = unit,
            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = Outfit, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
            unitStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
            textColor = if (isError) colors.error else colors.onSurface,
            modifier = Modifier.testTag(WizardTestTags.measurement(field.key)),
        )
        VertexSlider(
            value = value?.toFloat(), onValueChange = { onChange(it.toDouble()) },
            min = field.min.toFloat(), max = field.max.toFloat(), isError = isError,
            description = stringResource(R.string.slider_cd, label),
        )
    }
}

