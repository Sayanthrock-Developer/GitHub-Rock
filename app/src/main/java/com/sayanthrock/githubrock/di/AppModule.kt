package com.sayanthrock.githubrock.di

import android.content.Context
import androidx.room.Room
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.sayanthrock.githubrock.BuildConfig
import com.sayanthrock.githubrock.core.download.MirrorSafeDownloadInterceptor
import com.sayanthrock.githubrock.core.forge.ForgeApiClient
import com.sayanthrock.githubrock.core.forge.ForgeCredentialStore
import com.sayanthrock.githubrock.core.forge.KeystoreForgeCredentialStore
import com.sayanthrock.githubrock.core.network.AuthInterceptor
import com.sayanthrock.githubrock.core.network.GitHubAuthApi
import com.sayanthrock.githubrock.core.network.GitHubGraphQlApi
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.core.network.NetworkRetryInterceptor
import com.sayanthrock.githubrock.core.network.RepositoryCreationApi
import com.sayanthrock.githubrock.core.security.KeystoreTokenStore
import com.sayanthrock.githubrock.core.security.TokenStore
import com.sayanthrock.githubrock.data.local.AppDatabase
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.local.DownloadDao
import com.sayanthrock.githubrock.data.local.MIGRATION_1_4
import com.sayanthrock.githubrock.data.local.MIGRATION_4_5
import com.sayanthrock.githubrock.data.local.MIGRATION_5_6
import com.sayanthrock.githubrock.data.local.MIGRATION_6_7
import com.sayanthrock.githubrock.data.local.MIGRATION_7_8
import com.sayanthrock.githubrock.data.local.MIGRATION_8_9
import com.sayanthrock.githubrock.data.local.MIGRATION_9_10
import com.sayanthrock.githubrock.data.local.MIGRATION_10_11
import com.sayanthrock.githubrock.data.local.MIGRATION_11_12
import com.sayanthrock.githubrock.data.local.MIGRATION_12_13
import com.sayanthrock.githubrock.data.local.MIGRATION_13_14
import com.sayanthrock.githubrock.data.local.MIGRATION_14_15
import com.sayanthrock.githubrock.data.local.MIGRATION_15_16
import com.sayanthrock.githubrock.data.local.RepositoryDao
import com.sayanthrock.githubrock.data.local.UpdateHistoryDao
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SecurityModule {
    @Binds
    @Singleton
    abstract fun bindTokenStore(implementation: KeystoreTokenStore): TokenStore

    /** Per-host forge PATs, encrypted separately from GitHub tokens. */
    @Binds
    @Singleton
    abstract fun bindForgeCredentialStore(implementation: KeystoreForgeCredentialStore): ForgeCredentialStore
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    /** Forge client with per-host PATs attached only on exact host match. */
    @Provides
    @Singleton
    fun forgeApiClient(credentials: ForgeCredentialStore): ForgeApiClient = ForgeApiClient(credentials)

    @Provides
    @Singleton
    fun json(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun githubClient(@ApplicationContext context: Context, authInterceptor: AuthInterceptor): OkHttpClient {
        val logger = HttpLoggingInterceptor().apply {
            redactHeader("Authorization")
            redactHeader("Cookie")
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        return OkHttpClient.Builder()
            // HTTP cache: GitHub returns ETag; OkHttp revalidates with
            // If-None-Match, so unchanged releases answer fast 304s and
            // authenticated 304s do not count against the primary limit.
            .cache(Cache(File(context.cacheDir, "github-http-cache"), 10L * 1024 * 1024))
            .addInterceptor(authInterceptor)
            .addInterceptor(NetworkRetryInterceptor())
            .addInterceptor(logger)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    @Provides
    @Singleton
    @Named("downloadClient")
    fun downloadClient(authInterceptor: AuthInterceptor): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(authInterceptor)
        .addInterceptor(NetworkRetryInterceptor())
        // Network interceptor: runs per redirect hop, strips GitHub credentials for
        // mirror/forge hosts and blocks unsafe (http/credential/private) redirects.
        // AuthInterceptor already only attaches the token on GitHub hosts; this is
        // defence in depth so a token can never reach a mirror.
        .addNetworkInterceptor(MirrorSafeDownloadInterceptor())
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        // No callTimeout: it caps the whole transfer, so a large APK on a
        // slow connection was killed at 10 minutes however steadily it was
        // progressing (and the retries burned the same budget). The read
        // timeout above still catches a genuinely stalled connection.
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    @Provides
    @Singleton
    @Named("authClient")
    fun authClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    @Provides
    @Singleton
    fun githubRetrofit(json: Json, client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun githubApi(retrofit: Retrofit): GitHubRestApi = retrofit.create(GitHubRestApi::class.java)

    @Provides
    @Singleton
    fun repositoryCreationApi(retrofit: Retrofit): RepositoryCreationApi = retrofit.create(RepositoryCreationApi::class.java)

    @Provides
    @Singleton
    fun githubGraphQlApi(retrofit: Retrofit): GitHubGraphQlApi = retrofit.create(GitHubGraphQlApi::class.java)

    @Provides
    @Singleton
    fun authApi(json: Json, @Named("authClient") client: OkHttpClient): GitHubAuthApi = Retrofit.Builder()
        .baseUrl("https://github.com/")
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(GitHubAuthApi::class.java)

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase = Room.databaseBuilder(
        context,
        AppDatabase::class.java,
        "github-rock.db"
    )
        .addMigrations(MIGRATION_1_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16)
        .fallbackToDestructiveMigration()
        .build()

    @Provides fun repositoryDao(database: AppDatabase): RepositoryDao = database.repositoryDao()
    @Provides fun downloadDao(database: AppDatabase): DownloadDao = database.downloadDao()
    @Provides fun trackedAppDao(database: AppDatabase): TrackedAppDao = database.trackedAppDao()
    @Provides fun updateHistoryDao(database: AppDatabase): UpdateHistoryDao = database.updateHistoryDao()
}
