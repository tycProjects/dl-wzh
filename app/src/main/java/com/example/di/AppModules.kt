package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.BuildConfig
import com.example.core.config.AppConfig
import com.example.core.security.CryptoManager
import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.SecureTokenStorage
import com.example.core.security.TokenStorage
import com.example.data.local.PendingChangeDao
import com.example.data.local.ProjectDao
import com.example.data.local.ZipExplorerDatabase
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubAuthInterceptor
import com.example.data.remote.OAuthBackendService
import com.example.data.repository.AuthRepositoryImpl
import com.example.data.repository.GitHubProjectRepositoryImpl
import com.example.data.repository.PendingChangesRepositoryImpl
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.GitHubProjectRepository
import com.example.domain.repository.PendingChangesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class GitHubClient

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class BackendClient

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

  @Provides
  @Singleton
  fun provideJson(): Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
  }

  @Provides
  @Singleton
  fun provideLoggingInterceptor(): HttpLoggingInterceptor =
    HttpLoggingInterceptor().apply {
      level =
        if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
        else HttpLoggingInterceptor.Level.NONE
      redactHeader("Authorization")
      redactHeader("Cookie")
    }

  @Provides
  @Singleton
  @GitHubClient
  fun provideGitHubOkHttp(
    authInterceptor: GitHubAuthInterceptor,
    loggingInterceptor: HttpLoggingInterceptor,
  ): OkHttpClient =
    OkHttpClient.Builder()
      .addInterceptor(authInterceptor)
      .addInterceptor(loggingInterceptor)
      .connectTimeout(30, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .writeTimeout(60, TimeUnit.SECONDS)
      .build()

  @Provides
  @Singleton
  @BackendClient
  fun provideBackendOkHttp(
    loggingInterceptor: HttpLoggingInterceptor,
  ): OkHttpClient =
    OkHttpClient.Builder()
      .addInterceptor(loggingInterceptor)
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .build()

  @Provides
  @Singleton
  fun provideGitHubApiService(
    @GitHubClient client: OkHttpClient,
    json: Json,
  ): GitHubApiService =
    Retrofit.Builder()
      .baseUrl(AppConfig.GITHUB_API_BASE_URL)
      .client(client)
      .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
      .build()
      .create(GitHubApiService::class.java)

  @Provides
  @Singleton
  fun provideOAuthBackendService(
    @BackendClient client: OkHttpClient,
    json: Json,
  ): OAuthBackendService =
    Retrofit.Builder()
      .baseUrl(AppConfig.oauthBackendBaseUrl)
      .client(client)
      .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
      .build()
      .create(OAuthBackendService::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

  @Provides
  @Singleton
  fun provideDatabase(@ApplicationContext context: Context): ZipExplorerDatabase =
    Room.databaseBuilder(context, ZipExplorerDatabase::class.java, "zipexplorer.db").build()

  @Provides
  fun provideProjectDao(db: ZipExplorerDatabase): ProjectDao = db.projectDao()

  @Provides
  fun providePendingChangeDao(db: ZipExplorerDatabase): PendingChangeDao = db.pendingChangeDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

  @Binds
  @Singleton
  abstract fun bindCryptoManager(impl: KeystoreCryptoManager): CryptoManager

  @Binds
  @Singleton
  abstract fun bindTokenStorage(impl: SecureTokenStorage): TokenStorage

  @Binds
  @Singleton
  abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

  @Binds
  @Singleton
  abstract fun bindGitHubProjectRepository(
    impl: GitHubProjectRepositoryImpl
  ): GitHubProjectRepository

  @Binds
  @Singleton
  abstract fun bindPendingChangesRepository(
    impl: PendingChangesRepositoryImpl
  ): PendingChangesRepository
}
