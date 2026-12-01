package com.example.vertex

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.vertex.core.network.AndroidConnectivityObserver
import com.example.vertex.core.network.ApiClient
import com.example.vertex.core.network.ConnectivityObserver
import com.example.vertex.core.security.KeystoreTokenCipher
import com.example.vertex.data.auth.AuthApi
import com.example.vertex.data.auth.RemoteAuthRepository
import com.example.vertex.data.google.CredentialManagerGoogleTokenProvider
import com.example.vertex.data.google.GoogleAuthApi
import com.example.vertex.data.google.GoogleIdTokenProvider
import com.example.vertex.data.google.RemoteGoogleAuthRepository
import com.example.vertex.data.passwordreset.PasswordResetApi
import com.example.vertex.data.passwordreset.RemotePasswordResetRepository
import com.example.vertex.data.session.DataStoreSessionStorage
import com.example.vertex.data.settings.DataStoreSettingsRepository
import com.example.vertex.domain.repository.AuthRepository
import com.example.vertex.domain.repository.GoogleAuthRepository
import com.example.vertex.domain.repository.PasswordResetRepository
import com.example.vertex.domain.repository.SessionStorage
import com.example.vertex.domain.repository.SettingsRepository
import com.example.vertex.domain.usecase.ConfirmPasswordResetUseCase
import com.example.vertex.domain.usecase.GoogleSignInUseCase
import com.example.vertex.domain.usecase.LoginUseCase
import com.example.vertex.domain.usecase.ObserveThemeModeUseCase
import com.example.vertex.domain.usecase.RegisterUseCase
import com.example.vertex.domain.usecase.RequestPasswordResetUseCase
import com.example.vertex.domain.usecase.SetThemeModeUseCase
import com.example.vertex.domain.usecase.VerifyResetCodeUseCase
import java.util.Locale
import retrofit2.Retrofit

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "vertex_settings")
private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "vertex_session")


class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val settingsRepository: SettingsRepository =
        DataStoreSettingsRepository(appContext.settingsDataStore)
    val observeThemeMode = ObserveThemeModeUseCase(settingsRepository)
    val setThemeMode = SetThemeModeUseCase(settingsRepository)

    val connectivityObserver: ConnectivityObserver by lazy { AndroidConnectivityObserver(appContext) }
    private val retrofit: Retrofit by lazy { ApiClient.createRetrofit(BuildConfig.API_BASE_URL) }
    private val sessionStorage: SessionStorage by lazy {
        DataStoreSessionStorage(appContext.sessionDataStore, KeystoreTokenCipher())
    }

    private val authRepository: AuthRepository by lazy {
        RemoteAuthRepository(retrofit.create(AuthApi::class.java))
    }
    val loginUseCase: LoginUseCase by lazy { LoginUseCase(authRepository, sessionStorage) }
    val registerUseCase: RegisterUseCase by lazy {
        RegisterUseCase(authRepository, sessionStorage) {
            if (Locale.getDefault().language == "uk") "uk" else "en"
        }
    }

    private val googleAuthRepository: GoogleAuthRepository by lazy {
        RemoteGoogleAuthRepository(retrofit.create(GoogleAuthApi::class.java))
    }
    val googleSignInUseCase: GoogleSignInUseCase by lazy { GoogleSignInUseCase(googleAuthRepository, sessionStorage) }
    val googleIdTokenProvider: GoogleIdTokenProvider by lazy {
        CredentialManagerGoogleTokenProvider(BuildConfig.GOOGLE_WEB_CLIENT_ID)
    }

    private val passwordResetRepository: PasswordResetRepository by lazy {
        RemotePasswordResetRepository(retrofit.create(PasswordResetApi::class.java))
    }
    val requestPasswordResetUseCase by lazy { RequestPasswordResetUseCase(passwordResetRepository) }
    val verifyResetCodeUseCase by lazy { VerifyResetCodeUseCase(passwordResetRepository) }
    val confirmPasswordResetUseCase by lazy { ConfirmPasswordResetUseCase(passwordResetRepository) }
}
