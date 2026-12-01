package com.example.vertex.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.BackHandler
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.example.vertex.R
import com.example.vertex.feature.intro.IntroRoute
import com.example.vertex.feature.login.LoginRoute
import com.example.vertex.feature.passwordreset.ForgotRoute
import com.example.vertex.feature.passwordreset.NewPasswordRoute
import com.example.vertex.feature.passwordreset.OtpRoute
import com.example.vertex.feature.passwordreset.PasswordResetViewModel
import com.example.vertex.feature.register.RegisterRoute

object Routes {
    const val INTRO = "intro"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HOME = "home"
    const val AVATAR_SETUP = "avatar_setup"

    const val RESET_GRAPH = "reset"
    const val FORGOT = "forgot"
    const val OTP = "reset_otp"
    const val NEW_PASSWORD = "reset_new_password"
}

@Composable
fun VertexNavHost() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.INTRO) {
        composable(Routes.INTRO) {
            IntroRoute(
                onStartClick = { navController.navigate(Routes.REGISTER) },
                onLoginClick = { navController.navigate(Routes.LOGIN) },
            )
        }
        composable(Routes.LOGIN) {
            LoginRoute(
                onLoggedIn = {
                    navController.navigate(Routes.HOME) { popUpTo(Routes.INTRO) { inclusive = true } }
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
                    navController.navigate(Routes.HOME) { popUpTo(Routes.INTRO) { inclusive = true } }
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

        composable(Routes.HOME) { Placeholder(R.string.placeholder_home) }
        composable(Routes.AVATAR_SETUP) { Placeholder(R.string.placeholder_avatar) }
    }
}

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
