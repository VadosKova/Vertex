package com.example.vertex.feature.passwordreset

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.vertex.R
import com.example.vertex.core.designsystem.theme.VertexTheme
import com.example.vertex.domain.validation.FieldError
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PasswordResetScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun str(@StringRes id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private var submits = 0; private var verifies = 0; private var resends = 0
    private var saves = 0; private var backs = 0; private var logins = 0

    private fun showForgot(state: PasswordResetUiState, dark: Boolean = false) = rule.setContent {
        VertexTheme(dark) {
            ForgotScreen(state, onEmailChange = {}, onSubmit = { submits++ }, onLoginClick = { logins++ })
        }
    }

    @Test fun forgot_showsContentAndHandlesClicks() {
        showForgot(PasswordResetUiState())
        listOf(R.string.forgot_title, R.string.forgot_subtitle, R.string.field_email, R.string.forgot_button,
            R.string.forgot_remember, R.string.forgot_login)
            .forEach { rule.onNodeWithText(str(it)).assertIsDisplayed() }
        rule.onNodeWithText(str(R.string.forgot_button)).performClick()
        rule.onNodeWithText(str(R.string.forgot_login)).performClick()
        assertEquals(1, submits); assertEquals(1, logins)
    }

    @Test fun forgot_showsEmailErrorAndBanner() {
        showForgot(PasswordResetUiState(emailError = FieldError.INVALID_EMAIL, formError = ResetFormError.NETWORK), dark = true)
        rule.onNodeWithText(str(R.string.field_error_email_invalid)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.error_network_title)).assertIsDisplayed()
    }

    private fun showOtp(state: PasswordResetUiState) = rule.setContent {
        VertexTheme(false) {
            OtpScreen(state, onCodeChange = {}, onVerify = { verifies++ }, onResend = { resends++ }, onBackClick = { backs++ })
        }
    }

    @Test fun otp_showsMaskedEmailDigitsAndTimer() {
        showOtp(PasswordResetUiState(maskedEmail = "v***@example.com", code = "4829", resendSecondsLeft = 45))
        rule.onNodeWithText(str(R.string.otp_subtitle, "v***@example.com")).assertIsDisplayed()
        listOf("4", "8", "2", "9").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.onNodeWithText("(0:45)", substring = true).assertIsDisplayed()
    }

    @Test fun otp_resendIsClickableOnlyWhenTimerIsOver() {
        showOtp(PasswordResetUiState(resendSecondsLeft = 30))
        rule.onNodeWithText(str(R.string.otp_resend), substring = true).performClick()
        assertEquals(0, resends)
    }

    @Test fun otp_resendWorksAfterCountdown_verifyAndBackWork() {
        showOtp(PasswordResetUiState(resendSecondsLeft = 0))
        rule.onNodeWithText(str(R.string.otp_resend)).performClick()
        rule.onNodeWithText(str(R.string.otp_button)).performClick()
        rule.onNodeWithContentDescription(str(R.string.action_back)).performClick()
        assertEquals(1, resends); assertEquals(1, verifies); assertEquals(1, backs)
    }

    @Test fun otp_typingFillsTheBoxes() {
        var code = ""
        rule.setContent {
            VertexTheme(false) {
                var s by remember { mutableStateOf(PasswordResetUiState()) }
                OtpScreen(
                    s, onCodeChange = { code = it; s = s.copy(code = it) },
                    onVerify = {}, onResend = {}, onBackClick = {},
                )
            }
        }
        rule.onNodeWithTag(ResetTestTags.OTP).performTextInput("123456")
        assertEquals("123456", code)
        listOf("1", "2", "3", "4", "5", "6").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test fun otp_showsInvalidCodeError() {
        showOtp(PasswordResetUiState(code = "000000", codeError = CodeError.INVALID))
        rule.onNodeWithText(str(R.string.field_error_code_invalid)).assertIsDisplayed()
    }

    private fun showNewPassword(state: PasswordResetUiState, dark: Boolean = false) = rule.setContent {
        VertexTheme(dark) {
            NewPasswordScreen(
                state, onNewPasswordChange = {}, onConfirmPasswordChange = {},
                onToggleNewVisibility = {}, onToggleConfirmVisibility = {}, onSave = { saves++ },
            )
        }
    }

    @Test fun newPassword_showsFieldsRulesAndSaves() {
        showNewPassword(PasswordResetUiState())
        listOf(R.string.newpass_title, R.string.newpass_field_new, R.string.newpass_field_confirm,
            R.string.newpass_rule_length, R.string.newpass_rule_chars)
            .forEach { rule.onNodeWithText(str(it)).assertIsDisplayed() }
        rule.onNodeWithText(str(R.string.newpass_button)).performScrollTo().performClick()
        assertEquals(1, saves)
    }

    @Test fun newPassword_showsErrors() {
        showNewPassword(
            PasswordResetUiState(passwordError = NewPasswordError.SAME, confirmMismatch = true),
            dark = true,
        )
        rule.onNodeWithText(str(R.string.field_error_password_same)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.field_error_password_mismatch)).assertIsDisplayed()
    }
}
