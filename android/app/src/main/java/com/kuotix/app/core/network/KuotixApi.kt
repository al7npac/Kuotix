package com.kuotix.app.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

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

    @POST("sync/push")
    suspend fun syncPush(@Body request: SyncPushRequest): Response<SyncPushResponse>

    @GET("sync/pull")
    suspend fun syncPull(@Query("since") since: String? = null): Response<SyncPullResponse>

    @GET("debts")
    suspend fun getDebts(): Response<DebtsResponse>

    @POST("debts")
    suspend fun createDebt(@Body request: CreateDebtRequest): Response<DebtResponse>

    @GET("debts/{uuid}")
    suspend fun getDebt(@Path("uuid") uuid: String): Response<DebtResponse>

    @POST("debts/{uuid}/installments/{installmentUuid}/pay")
    suspend fun payDebtInstallment(
        @Path("uuid") uuid: String,
        @Path("installmentUuid") installmentUuid: String,
        @Body request: PayInstallmentRequest = PayInstallmentRequest()
    ): Response<PayInstallmentResponse>
}