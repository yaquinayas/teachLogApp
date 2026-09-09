package co.edu.unicauca.teachlog.core.network

import co.edu.unicauca.teachlog.BuildConfig
import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit


object ApiClient {
    lateinit var tokenStore : TokenDataStore


    fun init(tokenDataStore: TokenDataStore){
        tokenStore = tokenDataStore
    }
/*//se deja de usar porque okhttp no soporte suspend directamente
    private val client = OkHttpClient.Builder()
        .addInterceptor(loggin)
        .build()*/
    private val json = Json {
        ignoreUnknownKeys = true
    }

    private val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val publicClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .build()
    }

    private val authenticatedClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenStore))
            .authenticator(
                TokenAuthenticator(tokenStore) {
                    authRetrofit.create(co.edu.unicauca.teachlog.data.remote.api.AuthApi::class.java)
                }
            )
            .addInterceptor(logging)
            .build()
    }

    private val healthAuthenticatedClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenStore))
            .authenticator(
                TokenAuthenticator(tokenStore) {
                    authRetrofit.create(co.edu.unicauca.teachlog.data.remote.api.AuthApi::class.java)
                }
            )
            .build()
    }


    val authRetrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.AUTH_BASE_URL)
            .client(publicClient)
            .addConverterFactory(
                json.asConverterFactory("application/json".toMediaType())
            )
            .build()
    }

    val formsRetrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.FORMS_BASE_URL)
            .client(authenticatedClient)
            .addConverterFactory(
                json.asConverterFactory("application/json".toMediaType())
            )
            .build()
    }

    val trackingRetrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.TRACKING_BASE_URL)
            .client(authenticatedClient)
            .addConverterFactory(
                json.asConverterFactory("application/json".toMediaType())
            )
            .build()
    }

    val healthRetrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BuildConfig.WEARABLE_BASE_URL)
            .client(healthAuthenticatedClient)
            .addConverterFactory(
                json.asConverterFactory("application/json".toMediaType())
            )
            .build()
    }

}
