package co.edu.unicauca.teachlog.core.network

import co.edu.unicauca.teachlog.data.remote.api.AuthApi

object ServiceFactory {

    val authApi: AuthApi =
        ApiClient.retrofit.create(AuthApi::class.java)
}