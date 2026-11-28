package com.example.vertex.feature.register

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.vertex.R
import com.example.vertex.core.designsystem.theme.VertexTheme
import com.example.vertex.domain.model.Gender
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RegisterScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun str(@StringRes id: Int) = rule.activity.getString(id)

    private var submits = 0; private var backs = 0; private var googles = 0; private var toggles = 0
    private var selectedGender: Gender? = null

    private fun show(state: RegisterUiState = RegisterUiState(), dark: Boolean = false) = rule.setContent {
        VertexTheme(darkTheme = dark) {
            RegisterScreen(
                state = state,
                onUsernameChange = {}, onEmailChange = {}, onPasswordChange = {},
                onGenderSelected = { selectedGender = it },
                onTogglePasswordVisibility = { toggles++ },
                onSubmit = { submits++ }, onBackClick = { backs++ }, onGoogleClick = { googles++ },
            )
        }
    }

    @Test fun showsAllElements() {
        show()
        listOf(
            R.string.register_title, R.string.register_subtitle, R.string.field_username, R.string.field_email,
            R.string.field_password, R.string.register_gender_label, R.string.register_button, R.string.register_or_with,
        ).forEach { rule.onNodeWithText(str(it)).performScrollTo().assertIsDisplayed() }
        rule.onNodeWithContentDescription(str(R.string.gender_male)).assertIsDisplayed()
        rule.onNodeWithContentDescription(str(R.string.gender_female)).assertIsDisplayed()
        rule.onNodeWithContentDescription(str(R.string.register_google_cd)).performScrollTo().assertIsDisplayed()
    }

    @Test fun typingUpdatesAllFields() {
        var email = ""; var username = ""; var password = ""
        rule.setContent {
            VertexTheme(darkTheme = false) {
                var s by remember { mutableStateOf(RegisterUiState()) }
                RegisterScreen(
                    state = s,
                    onUsernameChange = { username = it; s = s.copy(username = it) },
                    onEmailChange = { email = it; s = s.copy(email = it) },
                    onPasswordChange = { password = it; s = s.copy(password = it) },
                    onGenderSelected = {}, onTogglePasswordVisibility = {}, onSubmit = {},
                    onBackClick = {}, onGoogleClick = {},
                )
            }
        }
        rule.onNodeWithTag(RegisterTestTags.USERNAME).performTextInput("Anna")
        rule.onNodeWithTag(RegisterTestTags.EMAIL).performTextInput("anna@example.com")
        rule.onNodeWithTag(RegisterTestTags.PASSWORD).performTextInput("Secret123!")
        assertEquals("Anna", username); assertEquals("anna@example.com", email); assertEquals("Secret123!", password)
    }

    @Test fun genderButtonsReflectSelectionAndReportClicks() {
        show(RegisterUiState(gender = Gender.MALE))
        rule.onNodeWithContentDescription(str(R.string.gender_male)).assertIsSelected()
        rule.onNodeWithContentDescription(str(R.string.gender_female)).assertIsNotSelected()
        rule.onNodeWithContentDescription(str(R.string.gender_female)).performClick()
        assertEquals(Gender.FEMALE, selectedGender)
    }

    @Test fun buttonsInvokeCallbacks() {
        show()
        rule.onNodeWithContentDescription(str(R.string.action_back)).performClick()
        rule.onNodeWithText(str(R.string.register_button)).performScrollTo().performClick()
        rule.onNodeWithContentDescription(str(R.string.register_google_cd)).performScrollTo().performClick()
        rule.onNodeWithContentDescription(str(R.string.password_show)).performClick()
        assertEquals(1, backs); assertEquals(1, submits); assertEquals(1, googles); assertEquals(1, toggles)
    }

    @Test fun fieldErrorsAreShownAsHelperText() {
        show(
            RegisterUiState(
                usernameError = UsernameFieldError.TOO_SHORT,
                emailError = EmailFieldError.TAKEN,
                passwordError = PasswordFieldError.NO_SPECIAL,
            ),
            dark = true,
        )
        rule.onNodeWithText(str(R.string.field_error_username_short)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.field_error_email_taken)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.field_error_password_no_special)).assertIsDisplayed()
    }

    @Test fun networkErrorShowsBanner() {
        show(RegisterUiState(formError = RegisterFormError.NETWORK))
        rule.onNodeWithText(str(R.string.error_network_title)).assertIsDisplayed()
    }

    @Test fun loadingReplacesButtonText() {
        show(RegisterUiState(isLoading = true))
        rule.onNodeWithText(str(R.string.register_button)).assertDoesNotExist()
    }
}
