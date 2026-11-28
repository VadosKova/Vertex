package com.example.vertex.feature.register

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vertex.R
import com.example.vertex.core.designsystem.component.ErrorBanner
import com.example.vertex.core.designsystem.component.RoundOptionButton
import com.example.vertex.core.designsystem.component.VertexBackButton
import com.example.vertex.core.designsystem.component.VertexPrimaryButton
import com.example.vertex.core.designsystem.component.VertexTextField
import com.example.vertex.core.designsystem.component.screenGlow
import com.example.vertex.core.designsystem.theme.VertexTheme
import com.example.vertex.domain.model.Gender

object RegisterTestTags {
    const val USERNAME = "register_username"
    const val EMAIL = "register_email"
    const val PASSWORD = "register_password"
}

@Composable
fun RegisterRoute(
    onRegistered: () -> Unit,
    onBackClick: () -> Unit,
    viewModel: RegisterViewModel = viewModel(factory = RegisterViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                RegisterEvent.Registered -> onRegistered()
            }
        }
    }

    RegisterScreen(
        state = state,
        onUsernameChange = viewModel::onUsernameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onGenderSelected = viewModel::onGenderSelected,
        onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
        onSubmit = viewModel::onSubmit,
        onBackClick = onBackClick,
        onGoogleClick = { Toast.makeText(context, R.string.register_google_soon, Toast.LENGTH_SHORT).show() },
    )
}

@Composable
fun RegisterScreen(
    state: RegisterUiState,
    onUsernameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onGenderSelected: (Gender) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onSubmit: () -> Unit,
    onBackClick: () -> Unit,
    onGoogleClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .screenGlow(VertexTheme.extraColors.screenGlow, fromEnd = 70.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            VertexBackButton(onClick = onBackClick)
            Header()
            Fields(
                state = state,
                onUsernameChange = onUsernameChange,
                onEmailChange = onEmailChange,
                onPasswordChange = onPasswordChange,
                onTogglePasswordVisibility = onTogglePasswordVisibility,
                onSubmit = { focusManager.clearFocus(); onSubmit() },
            )
            GenderPicker(selected = state.gender, onSelected = onGenderSelected)
            Actions(
                isLoading = state.isLoading,
                onSubmit = { focusManager.clearFocus(); onSubmit() },
                onGoogleClick = onGoogleClick,
            )
        }
    }
}

@Composable
private fun Header() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.register_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, lineHeight = 32.sp),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.register_subtitle),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Fields(
    state: RegisterUiState,
    onUsernameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onSubmit: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        state.formError?.let { error ->
            val (title, hint) = error.texts()
            ErrorBanner(title = title, message = hint)
        }

        VertexTextField(
            label = stringResource(R.string.field_username),
            value = state.username,
            onValueChange = onUsernameChange,
            modifier = Modifier.testTag(RegisterTestTags.USERNAME),
            errorText = state.usernameError?.let { usernameErrorText(it) },
            enabled = !state.isLoading,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )

        VertexTextField(
            label = stringResource(R.string.field_email),
            value = state.email,
            onValueChange = onEmailChange,
            modifier = Modifier.testTag(RegisterTestTags.EMAIL),
            errorText = state.emailError?.let { emailErrorText(it) },
            enabled = !state.isLoading,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )

        VertexTextField(
            label = stringResource(R.string.field_password),
            value = state.password,
            onValueChange = onPasswordChange,
            modifier = Modifier.testTag(RegisterTestTags.PASSWORD),
            errorText = state.passwordError?.let { passwordErrorText(it) },
            enabled = !state.isLoading,
            visualTransformation = if (state.isPasswordVisible) VisualTransformation.None
            else PasswordVisualTransformation('•'),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            trailingContent = {
                Icon(
                    painter = painterResource(if (state.isPasswordVisible) R.drawable.ic_eye_off else R.drawable.ic_eye),
                    contentDescription = stringResource(
                        if (state.isPasswordVisible) R.string.password_hide else R.string.password_show,
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(role = Role.Button, onClick = onTogglePasswordVisibility),
                )
            },
        )
    }
}

@Composable
private fun GenderPicker(selected: Gender, onSelected: (Gender) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.register_gender_label),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Row(modifier = Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            RoundOptionButton(
                iconRes = R.drawable.ic_male,
                contentDescription = stringResource(R.string.gender_male),
                selected = selected == Gender.MALE,
                onClick = { onSelected(Gender.MALE) },
            )
            RoundOptionButton(
                iconRes = R.drawable.ic_female,
                contentDescription = stringResource(R.string.gender_female),
                selected = selected == Gender.FEMALE,
                onClick = { onSelected(Gender.FEMALE) },
            )
        }
    }
}

@Composable
private fun Actions(isLoading: Boolean, onSubmit: () -> Unit, onGoogleClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        VertexPrimaryButton(
            text = stringResource(R.string.register_button),
            onClick = onSubmit,
            isLoading = isLoading,
            modifier = Modifier.fillMaxWidth(),
        )
        OrDivider()
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, VertexTheme.extraColors.inputBorder, CircleShape)
                .clickable(role = Role.Button, onClick = onGoogleClick),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_google),
                contentDescription = stringResource(R.string.register_google_cd),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun OrDivider() {
    val line = VertexTheme.extraColors.inputBorder
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(line))
        Text(
            text = stringResource(R.string.register_or_with),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, letterSpacing = 0.88.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(Modifier.weight(1f).height(1.dp).background(line))
    }
}

@Composable
private fun usernameErrorText(e: UsernameFieldError) = stringResource(
    when (e) {
        UsernameFieldError.EMPTY -> R.string.field_error_username_empty
        UsernameFieldError.TOO_SHORT -> R.string.field_error_username_short
        UsernameFieldError.TOO_LONG -> R.string.field_error_username_long
        UsernameFieldError.INVALID -> R.string.field_error_username_invalid
    },
)

@Composable
private fun emailErrorText(e: EmailFieldError) = stringResource(
    when (e) {
        EmailFieldError.EMPTY -> R.string.field_error_email_empty
        EmailFieldError.INVALID -> R.string.field_error_email_invalid
        EmailFieldError.TAKEN -> R.string.field_error_email_taken
    },
)

@Composable
private fun passwordErrorText(e: PasswordFieldError) = stringResource(
    when (e) {
        PasswordFieldError.EMPTY -> R.string.field_error_password_empty
        PasswordFieldError.TOO_SHORT -> R.string.field_error_password_short
        PasswordFieldError.TOO_LONG -> R.string.field_error_password_long
        PasswordFieldError.NO_DIGIT -> R.string.field_error_password_no_digit
        PasswordFieldError.NO_SPECIAL -> R.string.field_error_password_no_special
        PasswordFieldError.REJECTED -> R.string.field_error_password_rejected
    },
)

@Composable
private fun RegisterFormError.texts(): Pair<String, String> = when (this) {
    RegisterFormError.NETWORK ->
        stringResource(R.string.error_network_title) to stringResource(R.string.error_network_hint)
    RegisterFormError.TOO_MANY_REQUESTS ->
        stringResource(R.string.error_too_many_register_title) to stringResource(R.string.error_too_many_hint)
    RegisterFormError.SERVER ->
        stringResource(R.string.error_server_title) to stringResource(R.string.error_server_hint)
    RegisterFormError.UNKNOWN ->
        stringResource(R.string.error_unknown_title) to stringResource(R.string.error_unknown_hint)
}

@Preview(showBackground = true, widthDp = 412, heightDp = 917, name = "Register / Light")
@Composable
private fun RegisterLightPreview() = VertexTheme(darkTheme = false) {
    RegisterScreen(
        state = RegisterUiState(username = "User", email = "john.doe@example.com", password = "password123!"),
        onUsernameChange = {}, onEmailChange = {}, onPasswordChange = {}, onGenderSelected = {},
        onTogglePasswordVisibility = {}, onSubmit = {}, onBackClick = {}, onGoogleClick = {},
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 917, name = "Register Errors / Dark")
@Composable
private fun RegisterErrorsDarkPreview() = VertexTheme(darkTheme = true) {
    RegisterScreen(
        state = RegisterUiState(
            username = "U", email = "john@", password = "abc",
            usernameError = UsernameFieldError.TOO_SHORT, emailError = EmailFieldError.INVALID,
            passwordError = PasswordFieldError.TOO_SHORT, gender = Gender.FEMALE,
        ),
        onUsernameChange = {}, onEmailChange = {}, onPasswordChange = {}, onGenderSelected = {},
        onTogglePasswordVisibility = {}, onSubmit = {}, onBackClick = {}, onGoogleClick = {},
    )
}
