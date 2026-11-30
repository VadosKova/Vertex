package com.example.vertex.feature.passwordreset

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.vertex.R
import com.example.vertex.core.designsystem.component.ErrorBanner
import com.example.vertex.core.designsystem.component.OtpInput
import com.example.vertex.core.designsystem.component.VertexBackButton
import com.example.vertex.core.designsystem.component.VertexPrimaryButton
import com.example.vertex.core.designsystem.component.VertexTextField
import com.example.vertex.core.designsystem.component.screenGlow
import com.example.vertex.core.designsystem.theme.VertexTheme
import com.example.vertex.domain.validation.FieldError

object ResetTestTags {
    const val EMAIL = "reset_email"
    const val OTP = "reset_otp"
    const val NEW_PASSWORD = "reset_new_password"
    const val CONFIRM_PASSWORD = "reset_confirm_password"
}

@Composable
fun ForgotRoute(
    viewModel: PasswordResetViewModel,
    onCodeSent: () -> Unit,
    onLoginClick: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { if (it == PasswordResetEvent.CodeSent) onCodeSent() }
    }
    ForgotScreen(
        state = state,
        onEmailChange = viewModel::onEmailChange,
        onSubmit = viewModel::onSubmitEmail,
        onLoginClick = onLoginClick,
    )
}

@Composable
fun OtpRoute(
    viewModel: PasswordResetViewModel,
    onCodeVerified: () -> Unit,
    onBackClick: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { if (it == PasswordResetEvent.CodeVerified) onCodeVerified() }
    }
    OtpScreen(
        state = state,
        onCodeChange = viewModel::onCodeChange,
        onVerify = viewModel::onVerify,
        onResend = viewModel::onResend,
        onBackClick = { viewModel.onLeaveCodeScreen(); onBackClick() },
    )
}

@Composable
fun NewPasswordRoute(
    viewModel: PasswordResetViewModel,
    onPasswordChanged: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                PasswordResetEvent.PasswordChanged -> {
                    Toast.makeText(context, R.string.reset_success_toast, Toast.LENGTH_LONG).show()
                    onPasswordChanged()
                }
                PasswordResetEvent.SessionExpired -> {
                    Toast.makeText(context, R.string.reset_session_expired_toast, Toast.LENGTH_LONG).show()
                    onSessionExpired()
                }
                else -> Unit
            }
        }
    }
    NewPasswordScreen(
        state = state,
        onNewPasswordChange = viewModel::onNewPasswordChange,
        onConfirmPasswordChange = viewModel::onConfirmPasswordChange,
        onToggleNewVisibility = viewModel::onToggleNewPasswordVisibility,
        onToggleConfirmVisibility = viewModel::onToggleConfirmVisibility,
        onSave = viewModel::onSave,
    )
}

@Composable
fun ForgotScreen(
    state: PasswordResetUiState,
    onEmailChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onLoginClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    ResetScaffold(
        glowFromEnd = 106.dp,
        bottomPadding = 18.dp,
        modifier = modifier,
        header = {
            Header(
                title = stringResource(R.string.forgot_title),
                subtitle = stringResource(R.string.forgot_subtitle),
                titleSize = 26.sp, titleLine = 33.sp, subtitleSize = 14.sp, subtitleLine = 20.sp,
            )
        },
        body = {
            state.formError?.let { error ->
                val (title, hint) = error.texts()
                ErrorBanner(title = title, message = hint)
                Spacer(Modifier.height(20.dp))
            }
            VertexTextField(
                label = stringResource(R.string.field_email),
                value = state.email,
                onValueChange = onEmailChange,
                modifier = Modifier.testTag(ResetTestTags.EMAIL),
                errorText = state.emailError?.let { emailErrorText(it) },
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus(); onSubmit() }),
            )
        },
        bottom = {
            VertexPrimaryButton(
                text = stringResource(R.string.forgot_button),
                onClick = { focusManager.clearFocus(); onSubmit() },
                isLoading = state.isLoading,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.forgot_remember),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.forgot_login),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onLoginClick)
                        .padding(vertical = 14.dp),
                )
            }
        },
    )
}

@Composable
fun OtpScreen(
    state: PasswordResetUiState,
    onCodeChange: (String) -> Unit,
    onVerify: () -> Unit,
    onResend: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val otpFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { otpFocus.requestFocus() }
    ResetScaffold(
        glowFromEnd = 70.dp,
        modifier = modifier,
        top = { VertexBackButton(onClick = onBackClick) },
        header = {
            Header(
                title = stringResource(R.string.otp_title),
                subtitle = stringResource(R.string.otp_subtitle, state.maskedEmail),
                titleSize = 24.sp, titleLine = 30.sp, subtitleSize = 13.sp, subtitleLine = 19.sp,
            )
        },
        body = {
            state.formError?.let { error ->
                val (title, hint) = error.texts()
                ErrorBanner(title = title, message = hint)
                Spacer(Modifier.height(24.dp))
            }
            OtpInput(
                value = state.code,
                onValueChange = onCodeChange,
                modifier = Modifier.testTag(ResetTestTags.OTP).focusRequester(otpFocus),
                length = OTP_LENGTH,
                isError = state.codeError != null,
                enabled = !state.isLoading,
                onDone = { focusManager.clearFocus(); onVerify() },
            )
            state.codeError?.let {
                Text(
                    text = stringResource(
                        if (it == CodeError.INCOMPLETE) R.string.field_error_code_incomplete else R.string.field_error_code_invalid,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            ResendRow(secondsLeft = state.resendSecondsLeft, enabled = !state.isLoading, onResend = onResend)
        },
        bottom = {
            VertexPrimaryButton(
                text = stringResource(R.string.otp_button),
                onClick = { focusManager.clearFocus(); onVerify() },
                isLoading = state.isLoading,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

@Composable
fun NewPasswordScreen(
    state: PasswordResetUiState,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onToggleNewVisibility: () -> Unit,
    onToggleConfirmVisibility: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    ResetScaffold(
        glowFromEnd = 70.dp,
        modifier = modifier,
        header = {
            Header(
                title = stringResource(R.string.newpass_title),
                subtitle = stringResource(R.string.newpass_subtitle),
                titleSize = 26.sp, titleLine = 33.sp, subtitleSize = 13.sp, subtitleLine = 19.sp,
            )
        },
        body = {
            state.formError?.let { error ->
                val (title, hint) = error.texts()
                ErrorBanner(title = title, message = hint)
                Spacer(Modifier.height(20.dp))
            }
            PasswordField(
                label = stringResource(R.string.newpass_field_new),
                value = state.newPassword,
                onValueChange = onNewPasswordChange,
                visible = state.isNewPasswordVisible,
                onToggleVisibility = onToggleNewVisibility,
                errorText = state.passwordError?.let { passwordErrorText(it) },
                enabled = !state.isLoading,
                imeAction = ImeAction.Next,
                tag = ResetTestTags.NEW_PASSWORD,
            )
            Spacer(Modifier.height(20.dp))
            PasswordField(
                label = stringResource(R.string.newpass_field_confirm),
                value = state.confirmPassword,
                onValueChange = onConfirmPasswordChange,
                visible = state.isConfirmVisible,
                onToggleVisibility = onToggleConfirmVisibility,
                errorText = if (state.confirmMismatch) stringResource(R.string.field_error_password_mismatch) else null,
                enabled = !state.isLoading,
                imeAction = ImeAction.Done,
                onDone = { focusManager.clearFocus(); onSave() },
                tag = ResetTestTags.CONFIRM_PASSWORD,
            )
            Spacer(Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.newpass_rule_length),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal, lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.newpass_rule_chars),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal, lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        bottom = {
            VertexPrimaryButton(
                text = stringResource(R.string.newpass_button),
                onClick = { focusManager.clearFocus(); onSave() },
                isLoading = state.isLoading,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

@Composable
private fun ResetScaffold(
    glowFromEnd: Dp,
    header: @Composable () -> Unit,
    body: @Composable ColumnScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 32.dp,
    top: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .screenGlow(VertexTheme.extraColors.screenGlow, fromEnd = glowFromEnd),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = bottomPadding),
            ) {
                top?.let { it(); Spacer(Modifier.height(24.dp)) }
                header()
                Spacer(Modifier.height(24.dp))
                Column(content = body)
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth(), content = bottom)
            }
        }
    }
}

@Composable
private fun Header(
    title: String,
    subtitle: String,
    titleSize: TextUnit,
    titleLine: TextUnit,
    subtitleSize: TextUnit,
    subtitleLine: TextUnit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = titleSize, lineHeight = titleLine),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = subtitleSize, lineHeight = subtitleLine),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    errorText: String?,
    enabled: Boolean,
    imeAction: ImeAction,
    tag: String,
    onDone: () -> Unit = {},
) {
    VertexTextField(
        label = label,
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.testTag(tag),
        errorText = errorText,
        enabled = enabled,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation('•'),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailingContent = {
            Icon(
                painter = painterResource(if (visible) R.drawable.ic_eye_off else R.drawable.ic_eye),
                contentDescription = stringResource(if (visible) R.string.password_hide else R.string.password_show),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp).clickable(role = Role.Button, onClick = onToggleVisibility),
            )
        },
    )
}

@Composable
private fun ResendRow(secondsLeft: Int, enabled: Boolean, onResend: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val canResend = secondsLeft == 0 && enabled
    val link = stringResource(R.string.otp_resend)
    val timer = if (secondsLeft > 0) " (%d:%02d)".format(secondsLeft / 60, secondsLeft % 60) else ""

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.otp_no_code),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal, lineHeight = 18.sp),
            color = secondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = if (canResend) primary else primary.copy(alpha = 0.5f), fontWeight = FontWeight.SemiBold)) {
                    append(link)
                }
                withStyle(SpanStyle(color = secondary)) { append(timer) }
            },
            style = MaterialTheme.typography.labelMedium.copy(lineHeight = 18.sp),
            modifier = Modifier
                .clickable(enabled = canResend, role = Role.Button, onClick = onResend)
                .padding(vertical = 14.dp),
        )
    }
}

@Composable
private fun emailErrorText(e: FieldError) = stringResource(
    if (e == FieldError.EMPTY) R.string.field_error_email_empty else R.string.field_error_email_invalid,
)

@Composable
private fun passwordErrorText(e: NewPasswordError) = stringResource(
    when (e) {
        NewPasswordError.EMPTY -> R.string.field_error_password_empty
        NewPasswordError.TOO_SHORT -> R.string.field_error_password_short
        NewPasswordError.TOO_LONG -> R.string.field_error_password_long
        NewPasswordError.NO_DIGIT -> R.string.field_error_password_no_digit
        NewPasswordError.NO_SPECIAL -> R.string.field_error_password_no_special
        NewPasswordError.REJECTED -> R.string.field_error_password_rejected
        NewPasswordError.SAME -> R.string.field_error_password_same
    },
)

@Composable
private fun ResetFormError.texts(): Pair<String, String> = when (this) {
    ResetFormError.NETWORK ->
        stringResource(R.string.error_network_title) to stringResource(R.string.error_network_hint)
    ResetFormError.TOO_MANY_REQUESTS ->
        stringResource(R.string.error_too_many_reset_title) to stringResource(R.string.error_too_many_hint)
    ResetFormError.SERVER ->
        stringResource(R.string.error_server_title) to stringResource(R.string.error_server_hint)
    ResetFormError.UNKNOWN ->
        stringResource(R.string.error_unknown_title) to stringResource(R.string.error_unknown_hint)
}

@Preview(showBackground = true, widthDp = 412, heightDp = 917, name = "Forgot / Light")
@Composable
private fun ForgotPreview() = VertexTheme(false) {
    ForgotScreen(PasswordResetUiState(email = "john.doe@example.com"), {}, {}, {})
}

@Preview(showBackground = true, widthDp = 412, heightDp = 917, name = "OTP / Dark")
@Composable
private fun OtpPreview() = VertexTheme(true) {
    OtpScreen(PasswordResetUiState(maskedEmail = "v***@example.com", code = "4829", resendSecondsLeft = 45), {}, {}, {}, {})
}

@Preview(showBackground = true, widthDp = 412, heightDp = 917, name = "NewPassword / Light")
@Composable
private fun NewPasswordPreview() = VertexTheme(false) {
    NewPasswordScreen(PasswordResetUiState(newPassword = "Secret123!", confirmPassword = "Secret123!"), {}, {}, {}, {}, {})
}
