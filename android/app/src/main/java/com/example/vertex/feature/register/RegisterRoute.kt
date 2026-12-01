package com.example.vertex.feature.register

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vertex.R
import com.example.vertex.VertexApp
import com.example.vertex.domain.validation.RegistrationValidator
import kotlinx.coroutines.launch

@Composable
fun RegisterRoute(
    onRegistered: () -> Unit,
    onSignedIn: () -> Unit,
    onBackClick: () -> Unit,
    viewModel: RegisterViewModel = viewModel(factory = RegisterViewModel.Factory),
    googleViewModel: GoogleSignInViewModel = viewModel(factory = GoogleSignInViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val google by googleViewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val tokenProvider = remember { (context.applicationContext as VertexApp).container.googleIdTokenProvider }
    val scope = rememberCoroutineScope()
    var pickerOpen by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                RegisterEvent.Registered -> onRegistered()
            }
        }
    }
    LaunchedEffect(googleViewModel) {
        googleViewModel.events.collect { event ->
            when (event) {
                is GoogleSignInEvent.SignedIn -> if (event.isNewUser) onRegistered() else onSignedIn()
                is GoogleSignInEvent.Failed ->
                    Toast.makeText(context, event.error.messageRes(), Toast.LENGTH_LONG).show()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        RegisterScreen(
            state = state,
            onUsernameChange = viewModel::onUsernameChange,
            onEmailChange = viewModel::onEmailChange,
            onPasswordChange = viewModel::onPasswordChange,
            onGenderSelected = viewModel::onGenderSelected,
            onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
            onSubmit = viewModel::onSubmit,
            onBackClick = onBackClick,
            onGoogleClick = {
                if (!pickerOpen && !state.isLoading && !google.isLoading) {
                    pickerOpen = true
                    scope.launch {
                        val token = tokenProvider.getIdToken(context)
                        pickerOpen = false
                        val form = viewModel.state.value
                        val name = RegistrationValidator.normalizeUsername(form.username)
                            .takeIf { RegistrationValidator.validateUsername(form.username) == null }
                        googleViewModel.onTokenResult(token, name, form.gender)
                    }
                }
            },
        )
        if (google.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f))
                    .pointerInput(Unit) { detectTapGestures { } },
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
        }
    }
}

private fun GoogleFormError.messageRes(): Int = when (this) {
    GoogleFormError.NO_ACCOUNT -> R.string.google_error_no_account
    GoogleFormError.FAILED -> R.string.google_error_failed
    GoogleFormError.NETWORK -> R.string.error_network_title
    GoogleFormError.TOO_MANY_REQUESTS -> R.string.google_error_too_many
    GoogleFormError.SERVER -> R.string.error_server_title
    GoogleFormError.NOT_CONFIGURED -> R.string.google_error_not_configured
    GoogleFormError.ACCOUNT_DISABLED -> R.string.google_error_account_disabled
    GoogleFormError.UNKNOWN -> R.string.error_unknown_title
}
