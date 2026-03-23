package co.edu.unicauca.teachlog.core.network

import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit


object ApiClient {
    private const val BASE_URL = "http://10.0.2.2:8080"
    lateinit var tokenStore : TokenDataStore

    fun init(tokenDataStore: TokenDataStore){
        tokenStore = tokenDataStore
    }
/*//se deja de usar porque okhttp no soporte suspend directamente
    private val client = OkHttpClient.Builder()
        .addInterceptor(loggin)
        .build()*/
    private val client by lazy{
    OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(tokenStore))
        .addInterceptor(logging)
        .build()
    }
    private val json = Json {
        ignoreUnknownKeys = true
    }

    private val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }


    val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(
            json.asConverterFactory("application/json".toMediaType())
        )
        .build()
}