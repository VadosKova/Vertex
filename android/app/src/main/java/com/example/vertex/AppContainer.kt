package com.example.vertex

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.vertex.core.network.AndroidConnectivityObserver
import com.example.vertex.core.network.ApiClient
import com.example.vertex.core.util.AppLanguage
import com.example.vertex.core.network.AuthInterceptor
import com.example.vertex.core.network.ConnectivityObserver
import com.example.vertex.core.network.RetrofitTokenRefresher
import com.example.vertex.core.network.SessionTokenStore
import com.example.vertex.core.network.TokenAuthenticator
import com.example.vertex.core.network.TokenRefreshApi
import com.example.vertex.core.security.KeystoreTokenCipher
import com.example.vertex.data.auth.AuthApi
import com.example.vertex.data.auth.RemoteAuthRepository
import com.example.vertex.data.avatar.AvatarRepositoryImpl
import com.example.vertex.data.avatar.AvatarsApi
import com.example.vertex.data.draft.AvatarDraftApi
import com.example.vertex.data.draft.AvatarDraftRepositoryImpl
import com.example.vertex.data.draft.DataStoreAvatarDraftStore
import com.example.vertex.data.google.CredentialManagerGoogleTokenProvider
import com.example.vertex.data.google.GoogleAuthApi
import com.example.vertex.data.google.GoogleIdTokenProvider
import com.example.vertex.data.google.RemoteGoogleAuthRepository
import com.example.vertex.data.measurements.CachingMeasurementSpecRepository
import com.example.vertex.data.measurements.DataStoreMeasurementSpecCache
import com.example.vertex.data.measurements.MeasurementApi
import com.example.vertex.data.passwordreset.PasswordResetApi
import com.example.vertex.data.passwordreset.RemotePasswordResetRepository
import com.example.vertex.data.photo.AndroidPhotoProcessor
import com.example.vertex.data.photo.AvatarPhotoApi
import com.example.vertex.data.photo.AvatarPhotoRepositoryImpl
import com.example.vertex.data.session.DataStoreSessionStorage
import com.example.vertex.data.settings.DataStoreSettingsRepository
import com.example.vertex.domain.repository.AuthRepository
import com.example.vertex.domain.repository.AvatarPhotoRepository
import com.example.vertex.domain.repository.AvatarRepository
import com.example.vertex.domain.repository.PhotoProcessor
import com.example.vertex.domain.repository.AvatarDraftRepository
import com.example.vertex.domain.repository.MeasurementSpecRepository
import com.example.vertex.domain.repository.GoogleAuthRepository
import com.example.vertex.domain.repository.PasswordResetRepository
import com.example.vertex.domain.repository.SessionStorage
import com.example.vertex.domain.repository.SettingsRepository
import com.example.vertex.domain.usecase.ConfirmPasswordResetUseCase
import com.example.vertex.domain.usecase.GoogleSignInUseCase
import com.example.vertex.domain.usecase.LoginUseCase
import com.example.vertex.domain.usecase.ObserveThemeModeUseCase
import com.example.vertex.domain.usecase.RegisterUseCase
import com.example.vertex.domain.usecase.ResolvePostAuthDestinationUseCase
import com.example.vertex.domain.usecase.ResolveStartDestinationUseCase
import com.example.vertex.domain.usecase.RequestPasswordResetUseCase
import com.example.vertex.domain.usecase.SetThemeModeUseCase
import com.example.vertex.domain.usecase.VerifyResetCodeUseCase
import retrofit2.Retrofit

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "vertex_settings")
private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "vertex_session")
private val Context.avatarDataStore: DataStore<Preferences> by preferencesDataStore(name = "vertex_avatar")

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val settingsRepository: SettingsRepository =
        DataStoreSettingsRepository(appContext.settingsDataStore)
    val observeThemeMode = ObserveThemeModeUseCase(settingsRepository)
    val setThemeMode = SetThemeModeUseCase(settingsRepository)

    val connectivityObserver: ConnectivityObserver by lazy { AndroidConnectivityObserver(appContext) }
    private val retrofit: Retrofit by lazy { ApiClient.createRetrofit(BuildConfig.API_BASE_URL) }
    val sessionStorage: SessionStorage by lazy {
        DataStoreSessionStorage(appContext.sessionDataStore, KeystoreTokenCipher())
    }

    private val authRetrofit: Retrofit by lazy {
        val tokens = SessionTokenStore(sessionStorage)
        val refresher = RetrofitTokenRefresher(retrofit.create(TokenRefreshApi::class.java))
        val client = ApiClient.createClient {
            addInterceptor(AuthInterceptor(tokens))
            authenticator(TokenAuthenticator(tokens, refresher))
        }
        ApiClient.createRetrofit(BuildConfig.API_BASE_URL, client)
    }

    private val authRepository: AuthRepository by lazy {
        RemoteAuthRepository(retrofit.create(AuthApi::class.java))
    }
    val loginUseCase: LoginUseCase by lazy { LoginUseCase(authRepository, sessionStorage) }
    val registerUseCase: RegisterUseCase by lazy {
        RegisterUseCase(authRepository, sessionStorage) { AppLanguage.fromSystem() }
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
    val measurementSpecRepository: MeasurementSpecRepository by lazy {
        CachingMeasurementSpecRepository(
            api = retrofit.create(MeasurementApi::class.java),
            cache = DataStoreMeasurementSpecCache(appContext.avatarDataStore),
        )
    }
    val avatarDraftRepository: AvatarDraftRepository by lazy {
        AvatarDraftRepositoryImpl(
            store = DataStoreAvatarDraftStore(appContext.avatarDataStore),
            api = authRetrofit.create(AvatarDraftApi::class.java),
        )
    }

    val resolveStartDestination: ResolveStartDestinationUseCase by lazy { ResolveStartDestinationUseCase(sessionStorage) }
    private val avatarRepository: AvatarRepository by lazy {
        AvatarRepositoryImpl(authRetrofit.create(AvatarsApi::class.java))
    }
    val resolvePostAuthDestination: ResolvePostAuthDestinationUseCase by lazy {
        ResolvePostAuthDestinationUseCase(avatarRepository)
    }

    val photoProcessor: PhotoProcessor by lazy { AndroidPhotoProcessor(appContext) }
    val avatarPhotoRepository: AvatarPhotoRepository by lazy {
        AvatarPhotoRepositoryImpl(authRetrofit.create(AvatarPhotoApi::class.java))
    }
}
