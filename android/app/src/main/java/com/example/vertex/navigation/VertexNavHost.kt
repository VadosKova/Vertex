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
import com.example.vertex.feature.intro.IntroRoute
import com.example.vertex.feature.login.LoginRoute
import com.example.vertex.feature.passwordreset.ForgotRoute
import com.example.vertex.feature.passwordreset.NewPasswordRoute
import com.example.vertex.feature.passwordreset.OtpRoute
import com.example.vertex.feature.passwordreset.PasswordResetViewModel
import com.example.vertex.feature.register.RegisterRoute
import com.example.vertex.feature.status.NoNetworkRoute
import com.example.vertex.feature.status.NotFoundRoute

object Routes {
    const val INTRO = "intro"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HOME = "home"
    const val AVATAR_SETUP = "avatar_setup"
    const val NOT_FOUND = "not_found"
    const val NO_NETWORK = "no_network"

    // Відновлення пароля: вкладений граф із трьох екранів і спільним ViewModel
    const val RESET_GRAPH = "reset"
    const val FORGOT = "forgot"
    const val OTP = "reset_otp"
    const val NEW_PASSWORD = "reset_new_password"
}

@Composable
fun VertexNavHost() {
    val navController = rememberNavController()
    // Один екземпляр на весь застосунок: його використовують і «шлюз» (показати/сховати екран),
    // і сам екран «Немає з'єднання» (кнопки). Якщо створити окремо в кожному місці, стани розійдуться.
    val connectivity: ConnectivityViewModel = viewModel(factory = ConnectivityViewModel.Factory)
    ConnectivityGate(navController, connectivity)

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
                // Існуючий користувач, що увійшов через Google, одразу потрапляє на головний екран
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
                // Код уже використано: «Назад» повертає на початок потоку, а не на екран коду.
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

        // Заглушки — замінимо на реальні екрани на наступних етапах.
        composable(Routes.HOME) { Placeholder(R.string.placeholder_home) }
        composable(Routes.AVATAR_SETUP) { Placeholder(R.string.placeholder_avatar) }
    }
}

/**
 * Показує екран «Немає з'єднання» поверх поточного, коли мережі немає довше за поріг,
 * і прибирає його, щойно мережа повернулась або користувач обрав «Продовжити офлайн».
 * На Intro екран не показується: цьому екрану мережа не потрібна.
 */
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

/** Для екранів, що отримали «не знайдено» (наприклад, 404 від сервера на видалений товар). */
fun NavController.navigateToNotFound() = navigate(Routes.NOT_FOUND) { launchSingleTop = true }

/** ViewModel належить графу відновлення, тому спільний для Forgot, OTP і NewPassword. */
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
