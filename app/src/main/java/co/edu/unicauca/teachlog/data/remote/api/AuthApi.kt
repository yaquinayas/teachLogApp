package co.edu.unicauca.teachlog.data.remote.api


import retrofit2.http.POST
import retrofit2.http.Body

import co.edu.unicauca.teachlog.data.remote.dto.LoginRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.LoginResponseDto


interface AuthApi {

    @POST("auth/api/login")

    suspend fun login(
        @Body request: LoginRequestDto
    ): LoginResponseDto
}