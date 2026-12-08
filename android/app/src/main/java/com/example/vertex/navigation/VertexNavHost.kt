package com.example.vertex.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.vertex.R
import com.example.vertex.core.network.ConnectivityViewModel
import com.example.vertex.feature.avatar.wizard.AvatarWizardRoute
import com.example.vertex.feature.intro.IntroRoute
import com.example.vertex.feature.login.LoginRoute
import com.example.vertex.feature.passwordreset.ForgotRoute
import com.example.vertex.feature.passwordreset.NewPasswordRoute
import com.example.vertex.feature.passwordreset.OtpRoute
import com.example.vertex.feature.passwordreset.PasswordResetViewModel
import com.example.vertex.domain.model.StartDestination
import com.example.vertex.feature.postauth.PostAuthRoute
import com.example.vertex.feature.register.RegisterRoute
import com.example.vertex.feature.status.NoNetworkRoute
import com.example.vertex.feature.status.NotFoundRoute

object Routes {
    const val INTRO = "intro"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HOME = "home"
    const val AVATAR_SETUP = "avatar_setup"
    const val POST_AUTH = "post_auth"
    const val NOT_FOUND = "not_found"
    const val NO_NETWORK = "no_network"

    const val RESET_GRAPH = "reset"
    const val FORGOT = "forgot"
    const val OTP = "reset_otp"
    const val NEW_PASSWORD = "reset_new_password"
}

@Composable
fun VertexNavHost(startDestination: StartDestination) {
    val navController = rememberNavController()
    val connectivity: ConnectivityViewModel = viewModel(factory = ConnectivityViewModel.Factory)
    ConnectivityGate(navController, connectivity)

    val start = when (startDestination) {
        StartDestination.INTRO -> Routes.INTRO
        StartDestination.POST_AUTH -> Routes.POST_AUTH
    }

    NavHost(navController = navController, startDestination = start) {
        composable(Routes.INTRO) {
            IntroRoute(
                onStartClick = { navController.navigate(Routes.REGISTER) },
                onLoginClick = { navController.navigate(Routes.LOGIN) },
            )
        }
        composable(Routes.LOGIN) {
            LoginRoute(
                onLoggedIn = {
                    navController.navigate(Routes.POST_AUTH) { popUpTo(Routes.INTRO) { inclusive = true } }
                },
                onForgotPasswordClick = { navController.navigate(Routes.RESET_GRAPH) },
                onRegisterClick = {
                    navController.navigate(Routes.REGISTER) { popUpTo(Routes.LOGIN) { inclusive = true } }
                },
            )
        }
        composable(Routes.REGISTER) {
            RegisterRoute(
                onRegistered = {
                    navController.navigate(Routes.AVATAR_SETUP) { popUpTo(Routes.INTRO) { inclusive = true } }
                },
                onSignedIn = {
                    navController.navigate(Routes.POST_AUTH) { popUpTo(Routes.INTRO) { inclusive = true } }
                },
                onBackClick = { navController.popBackStack() },
            )
        }

        navigation(route = Routes.RESET_GRAPH, startDestination = Routes.FORGOT) {
            composable(Routes.FORGOT) { entry ->
                ForgotRoute(
                    viewModel = entry.resetViewModel(navController),
                    onCodeSent = { navController.navigate(Routes.OTP) },
                    onLoginClick = { navController.popBackStack(Routes.LOGIN, inclusive = false) },
                )
            }
            composable(Routes.OTP) { entry ->
                OtpRoute(
                    viewModel = entry.resetViewModel(navController),
                    onCodeVerified = { navController.navigate(Routes.NEW_PASSWORD) },
                    onBackClick = { navController.popBackStack() },
                )
            }
            composable(Routes.NEW_PASSWORD) { entry ->
                val viewModel = entry.resetViewModel(navController)
                BackHandler {
                    viewModel.restart()
                    navController.popBackStack(Routes.FORGOT, inclusive = false)
                }
                NewPasswordRoute(
                    viewModel = viewModel,
                    onPasswordChanged = { navController.popBackStack(Routes.LOGIN, inclusive = false) },
                    onSessionExpired = { navController.popBackStack(Routes.FORGOT, inclusive = false) },
                )
            }
        }

        composable(Routes.NOT_FOUND) {
            NotFoundRoute(
                onHomeClick = {
                    navController.navigate(Routes.HOME) { popUpTo(Routes.INTRO) { inclusive = true } }
                },
                onBackClick = { navController.popBackStack() },
            )
        }
        composable(Routes.NO_NETWORK) {
            NoNetworkRoute(viewModel = connectivity)
        }

        composable(Routes.POST_AUTH) {
            PostAuthRoute(
                onHome = { navController.navigate(Routes.HOME) { popUpTo(Routes.POST_AUTH) { inclusive = true } } },
                onAvatarSetup = {
                    navController.navigate(Routes.AVATAR_SETUP) { popUpTo(Routes.POST_AUTH) { inclusive = true } }
                },
                onSessionExpired = {
                    navController.navigate(Routes.INTRO) { popUpTo(Routes.POST_AUTH) { inclusive = true } }
                },
            )
        }

        composable(Routes.HOME) { Placeholder(R.string.placeholder_home) }
        composable(Routes.AVATAR_SETUP) { AvatarWizardRoute() }
    }
}

@Composable
private fun ConnectivityGate(navController: NavController, connectivity: ConnectivityViewModel) {
    val showNoNetwork by connectivity.showNoNetwork.collectAsStateWithLifecycle()
    val route = navController.currentBackStackEntryAsState().value?.destination?.route

    LaunchedEffect(showNoNetwork, route) {
        when {
            showNoNetwork && route != null && route != Routes.NO_NETWORK && route != Routes.INTRO ->
                navController.navigate(Routes.NO_NETWORK) { launchSingleTop = true }
            !showNoNetwork && route == Routes.NO_NETWORK -> navController.popBackStack()
        }
    }
}

fun NavController.navigateToNotFound() = navigate(Routes.NOT_FOUND) { launchSingleTop = true }

@Composable
private fun NavBackStackEntry.resetViewModel(navController: NavController): PasswordResetViewModel {
    val graphEntry = remember(this) { navController.getBackStackEntry(Routes.RESET_GRAPH) }
    return viewModel(viewModelStoreOwner = graphEntry, factory = PasswordResetViewModel.Factory)
}

@Composable
private fun Placeholder(textRes: Int) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(stringResource(textRes))
    }
}
