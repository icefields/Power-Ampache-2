package luci.sixsixsix.powerampache2.di

import android.app.Application
import android.content.Context
import android.content.Context.MODE_PRIVATE
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.room.Room
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import okio.Path.Companion.toOkioPath
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import luci.sixsixsix.powerampache2.data.SleepTimerEventBusImpl
import luci.sixsixsix.powerampache2.data.common.Constants.DB_LOCAL_NAME
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.mapping.AmpacheDateMapper
import luci.sixsixsix.powerampache2.data.remote.AmpacheOkHttpClientBuilder
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.data.remote.StreamAuthResolver
import luci.sixsixsix.powerampache2.data.remote.MainNetwork.Companion.BASE_URL
import luci.sixsixsix.powerampache2.domain.SleepTimerEventBus
import luci.sixsixsix.powerampache2.domain.common.Constants.TIMEOUT_CONNECTION_S
import luci.sixsixsix.powerampache2.domain.common.Constants.TIMEOUT_READ_S
import luci.sixsixsix.powerampache2.domain.common.Constants.TIMEOUT_WRITE_S
import luci.sixsixsix.powerampache2.domain.common.WeakContext
import luci.sixsixsix.powerampache2.domain.mappers.DateMapper
import luci.sixsixsix.powerampache2.domain.utils.ConfigProvider
import luci.sixsixsix.powerampache2.domain.utils.SharedPreferencesManager
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    /**
     * Provides application managed coroutine scope for usage in data layer.
     */
    @Provides
    @Singleton
    fun provideApplicationScope() = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideOkHttp(
        interceptor: Interceptor,
        ampacheOkHttpClientBuilder: AmpacheOkHttpClientBuilder
    ) = ampacheOkHttpClientBuilder(false)
        .retryOnConnectionFailure(true)
        .connectTimeout(TIMEOUT_CONNECTION_S, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_READ_S, TimeUnit.SECONDS)
        .writeTimeout(TIMEOUT_WRITE_S, TimeUnit.SECONDS)
        .addInterceptor(interceptor)
        .build()

    @Provides
    fun provideAmpacheOkHttpClientBuilder(
        sharedPreferencesManager: SharedPreferencesManager,
        configProvider: ConfigProvider
    ): AmpacheOkHttpClientBuilder =
        AmpacheOkHttpClientBuilder(sharedPreferencesManager, configProvider)

    @Provides
    fun provideDateMapper(): DateMapper =
        AmpacheDateMapper()

    @Provides
    @Singleton
    fun provideAmpacheApi(retrofit: Retrofit): MainNetwork =
        retrofit.create(MainNetwork::class.java)

    @Provides
    @Singleton
    fun provideWeakApplicationContext(application: Application) =
        WeakContext(application.applicationContext)

    @Provides
    @Singleton
    fun provideSleepTimerEventBus(): SleepTimerEventBus = SleepTimerEventBusImpl()

    @Provides
    @Singleton
    fun provideMusicDatabase(application: Application): MusicDatabase =
        Room.databaseBuilder(
            application,
            MusicDatabase::class.java,
            DB_LOCAL_NAME
        )
            //.fallbackToDestructiveMigration()
            //.addMigrations(MIGRATION_73_74())
            .build()

    @Provides
    fun provideDataSourceFactory(
        @ApplicationContext context: Context,
        sharedPreferencesManager: SharedPreferencesManager,
        ampacheOkHttpClientBuilder: AmpacheOkHttpClientBuilder,
        musicDatabase: MusicDatabase
    ): DataSource.Factory = ResolvingDataSource.Factory(
        upstreamDataSourceFactory(context, sharedPreferencesManager, ampacheOkHttpClientBuilder),
        // a queued stream link can outlive its session: its token is renewed when it is opened
        StreamAuthResolver(musicDatabase)
    )

    /** the data source of the player, before the session token renewal */
    private fun upstreamDataSourceFactory(
        context: Context,
        sharedPreferencesManager: SharedPreferencesManager,
        ampacheOkHttpClientBuilder: AmpacheOkHttpClientBuilder
    ) = if (sharedPreferencesManager.useOkHttpForExoPlayer) {
        OkHttpDataSource.Factory(
            ampacheOkHttpClientBuilder(addDefaultHeaderInterceptor = true)
                .retryOnConnectionFailure(true)
                .followRedirects(true)
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(90, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build()
        ).let { okHttpFactory ->
            DefaultDataSource.Factory(context, okHttpFactory)
        }
    } else {
        DefaultDataSource.Factory(context)
    }

    @Provides
    @Singleton
    fun provideImageLoaderBuilder(
        @ApplicationContext context: Context,
        imageLoaderOkHttpClient: AmpacheOkHttpClientBuilder
    ): ImageLoader.Builder = ImageLoader.Builder(context)
        .diskCachePolicy(CachePolicy.ENABLED)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .networkCachePolicy(CachePolicy.ENABLED)
        //.logger(DebugLogger())
        .components {
            add(
                OkHttpNetworkFetcherFactory(
                    callFactory = imageLoaderOkHttpClient(true)
                        //.retryOnConnectionFailure(true)
                        .connectTimeout(TIMEOUT_CONNECTION_S, TimeUnit.SECONDS)
                        .readTimeout(TIMEOUT_READ_S, TimeUnit.SECONDS)
                        .writeTimeout(TIMEOUT_WRITE_S, TimeUnit.SECONDS)
                        .build()
                )
            )
        }
        //.respectCacheHeaders(false)
        .memoryCache {
            MemoryCache.Builder()
                .maxSizePercent(context, 0.08)
                .strongReferencesEnabled(false)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .maxSizePercent(0.10)
                .directory(context.getDir("paimages", MODE_PRIVATE).toOkioPath())
                .build()

        }
}
