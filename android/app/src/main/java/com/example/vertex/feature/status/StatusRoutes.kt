package com.example.vertex.feature.status

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.example.vertex.R
import com.example.vertex.core.network.ConnectivityEvent
import com.example.vertex.core.network.ConnectivityViewModel

@Composable
fun NotFoundRoute(onHomeClick: () -> Unit, onBackClick: () -> Unit) {
    NotFoundScreen(onHomeClick = onHomeClick, onBackClick = onBackClick)
}

@Composable
fun NoNetworkRoute(viewModel: ConnectivityViewModel) {
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ConnectivityEvent.StillOffline ->
                    Toast.makeText(context, R.string.no_network_still_offline, Toast.LENGTH_SHORT).show()
            }
        }
    }
    // «Назад» на цьому екрані = «Продовжити офлайн»: інакше екран одразу з'явився б знову, поки мережі немає.
    BackHandler { viewModel.onContinueOffline() }
    NoNetworkScreen(
        onRetryClick = viewModel::onRetry,
        onContinueOfflineClick = viewModel::onContinueOffline,
    )
}
