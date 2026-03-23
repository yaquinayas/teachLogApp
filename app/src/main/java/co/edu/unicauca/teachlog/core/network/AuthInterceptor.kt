package co.edu.unicauca.teachlog.core.network

import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor (
    private val tokenStore: TokenDataStore
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {

        val token = runBlocking {
            tokenStore.getTokenOnce()
        }

        val request = chain.request().newBuilder().apply {

            if (!token.isNullOrEmpty()){
                addHeader("Authorization", "Bearer $token")
            }
        }.build()

        return chain.proceed(request)
    }
}