package co.edu.unicauca.teachlog.core.network

import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit


object ApiClient {//http://10.0.2.2
    private const val BASE_URL = "http://10.0.2.2"
    private const val PORT_FORM = "8081"
    private const val PORT_AUTH = "8080"
    private const val PORT_TRACKING = "8082"
    lateinit var tokenStore : TokenDataStore

    private fun getBaseUrl(): String {
        return if (isEmulator()){
            "http://10.0.2.2"
        } else {//"http://192.168.1.8"
            "http://10.0.2.2"
        }
    }
    private fun isEmulator():Boolean {
        return (android.os.Build.FINGERPRINT.startsWith("generic")
                || android.os.Build.FINGERPRINT.contains("vbox")
                || android.os.Build.MODEL.contains("Emulator")
                || android.os.Build.MODEL.contains("Android SDK built for x86")
                || android.os.Build.MANUFACTURER.contains("Genymotion")
                || android.os.Build.BRAND.startsWith("generic")
                || android.os.Build.DEVICE.startsWith("generic")
                || "google_sdk" == android.os.Build.PRODUCT)

    }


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


    val authRetrofit: Retrofit by lazy {
        Retrofit.Builder()//cambiar getBaseUrl por baseURL
            .baseUrl(getBaseUrl()+":"+PORT_AUTH+"/")
            .client(publicClient)
            .addConverterFactory(
                json.asConverterFactory("application/json".toMediaType())
            )
            .build()
    }

    val formsRetrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(getBaseUrl()+":"+PORT_FORM+"/")
            .client(authenticatedClient)
            .addConverterFactory(
                json.asConverterFactory("application/json".toMediaType())
            )
            .build()
    }

    val trackingRetrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(getBaseUrl()+":"+PORT_TRACKING+"/")
            .client(authenticatedClient)
            .addConverterFactory(
                json.asConverterFactory("application/json".toMediaType())
            )
            .build()
    }

}
