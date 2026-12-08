package com.example.vertex.feature.postauth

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vertex.R
import com.example.vertex.core.designsystem.component.VertexPrimaryButton
import com.example.vertex.domain.model.PostAuthDestination

@Composable
fun PostAuthRoute(
    onHome: () -> Unit,
    onAvatarSetup: () -> Unit,
    onSessionExpired: () -> Unit,
    viewModel: PostAuthViewModel = viewModel(factory = PostAuthViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is PostAuthEvent.Go -> when (event.destination) {
                    PostAuthDestination.HOME -> onHome()
                    PostAuthDestination.AVATAR_SETUP -> onAvatarSetup()
                }
                PostAuthEvent.SessionExpired -> onSessionExpired()
            }
        }
    }
    PostAuthScreen(state = state, onRetry = viewModel::onRetry)
}

@Composable
fun PostAuthScreen(state: PostAuthUiState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        if (state.error == null) {
            CircularProgressIndicator()
        } else {
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                Text(
                    stringResource(R.string.postauth_error_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 20.sp, lineHeight = 26.sp),
                    color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(R.string.wizard_load_error_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                )
                VertexPrimaryButton(stringResource(R.string.wizard_retry), onRetry, Modifier.padding(top = 12.dp).fillMaxWidth())
            }
        }
    }
}
