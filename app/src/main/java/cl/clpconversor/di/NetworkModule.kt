package cl.clpconversor.di

import cl.clpconversor.BuildConfig
import cl.clpconversor.data.remote.ChileIndicatorsApi
import cl.clpconversor.data.remote.ChileIndicatorsSource
import cl.clpconversor.data.remote.CryptoApi
import cl.clpconversor.data.remote.ExchangeRatesApi
import cl.clpconversor.data.remote.MetalsApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true   // las APIs agregan campos sin aviso
        coerceInputValues = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideOkHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            }
        }
        .build()

    private fun retrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    @Named(ChileIndicatorsSource.PRIMARY)
    fun provideMindicador(client: OkHttpClient, json: Json): ChileIndicatorsApi {
        // mindicador.cl a veces deja la conexión colgada sin responder: se corta a los
        // 8 s para pasar pronto a findic.cl en vez de esperar el timeout general.
        val fast = client.newBuilder().callTimeout(8, TimeUnit.SECONDS).build()
        return retrofit("https://mindicador.cl/", fast, json).create(ChileIndicatorsApi::class.java)
    }

    @Provides
    @Singleton
    @Named(ChileIndicatorsSource.FALLBACK)
    fun provideFindic(client: OkHttpClient, json: Json): ChileIndicatorsApi =
        retrofit("https://findic.cl/", client, json).create(ChileIndicatorsApi::class.java)

    @Provides
    @Singleton
    fun provideExchangeRates(client: OkHttpClient, json: Json): ExchangeRatesApi =
        retrofit("https://open.er-api.com/", client, json).create(ExchangeRatesApi::class.java)

    @Provides
    @Singleton
    fun provideMetals(client: OkHttpClient, json: Json): MetalsApi =
        retrofit("https://api.gold-api.com/", client, json).create(MetalsApi::class.java)

    @Provides
    @Singleton
    fun provideCrypto(client: OkHttpClient, json: Json): CryptoApi =
        retrofit("https://api.coingecko.com/", client, json).create(CryptoApi::class.java)
}
