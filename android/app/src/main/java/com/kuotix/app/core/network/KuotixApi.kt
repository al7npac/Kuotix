package com.kuotix.app.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface KuotixApi {
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    @POST("auth/logout")
    suspend fun logout(): Response<Map<String, String>>

    @GET("rates")
    suspend fun getRates(): Response<RatesResponse>

    @POST("devices/register")
    suspend fun registerDevice(@Body request: Map<String, String?>): Response<AuthResponse>

    @POST("devices/heartbeat")
    suspend fun heartbeat(@Body request: Map<String, String?>): Response<AuthResponse>
}