package com.mayaai.assistant.di

import android.content.Context
import com.mayaai.assistant.database.MayaDatabase
import com.mayaai.assistant.elevenlabs.ElevenLabsApiService
import com.mayaai.assistant.elevenlabs.ElevenLabsRepository
import com.mayaai.assistant.gemini.GeminiApiService
import com.mayaai.assistant.gemini.GeminiRepository
import com.mayaai.assistant.memory.MemoryRepository
import com.mayaai.assistant.network.NetworkModule
import com.mayaai.assistant.network.NetworkMonitor
import com.mayaai.assistant.security.CredentialsRepository
import com.mayaai.assistant.security.SecureStore
import com.mayaai.assistant.settings.AppSettings
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import okhttp3.OkHttpClient

/**
 * Hilt wiring for the classes that are plain Kotlin (no @Inject constructor) so they stay unit-testable.
 * To add a new service: write the class, then add one @Provides function here.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun networkMonitor(@ApplicationContext context: Context): NetworkMonitor = NetworkMonitor(context)

    @Provides @Singleton
    fun secureStore(@ApplicationContext context: Context): SecureStore = SecureStore(context)

    @Provides @Singleton
    fun credentials(store: SecureStore): CredentialsRepository = CredentialsRepository(store)

    @Provides @Singleton
    fun appSettings(@ApplicationContext context: Context): AppSettings = AppSettings(context)

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): MayaDatabase = MayaDatabase.create(context)

    @Provides @Singleton
    fun okHttp(): OkHttpClient = NetworkModule.okHttpClient()

    @Provides @Singleton
    fun geminiApi(client: OkHttpClient): GeminiApiService = NetworkModule.geminiService(client)

    @Provides @Singleton
    fun elevenLabsApi(client: OkHttpClient): ElevenLabsApiService = NetworkModule.elevenLabsService(client)

    @Provides @Singleton
    fun geminiRepository(
        api: GeminiApiService,
        credentials: CredentialsRepository,
        settings: AppSettings,
        network: NetworkMonitor,
    ): GeminiRepository = GeminiRepository(api, credentials, settings, network)

    @Provides @Singleton
    fun elevenLabsRepository(
        api: ElevenLabsApiService,
        credentials: CredentialsRepository,
        settings: AppSettings,
        network: NetworkMonitor,
        @ApplicationContext context: Context,
    ): ElevenLabsRepository = ElevenLabsRepository(api, credentials, settings, network, context.cacheDir)

    @Provides @Singleton
    fun memoryRepository(db: MayaDatabase, settings: AppSettings): MemoryRepository = MemoryRepository(db, settings)
}
